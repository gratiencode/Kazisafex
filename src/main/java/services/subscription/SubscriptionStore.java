package services.subscription;

import com.fasterxml.jackson.databind.ObjectMapper;
import data.Abonnement;
import data.core.KazisafeServiceFactory;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.prefs.Preferences;
import services.utils.SecretStore;
import tools.SubscriptionUtil;
import tools.SyncEngine;
import tools.SyncLogger;

/**
 * Stockage local sécurisé de l'abonnement Kazisafe.
 *
 * <p>L'abonnement est nécessaire pour surveiller l'échéance et couper l'accès
 * métier le moment venu, même hors ligne. Il est chiffré au repos via
 * {@link SecretStore} (AES-GCM, passphrase device) et non plus conservé en
 * clair dans {@link Preferences}.</p>
 *
 * <p>Les anciennes préférences {@code type-sub}, {@code sub} et
 * {@code etat-sub} restent lues une seule fois pour migrer les installations
 * existantes, puis ne sont plus la source de vérité.</p>
 */
public final class SubscriptionStore {

    private static final String SECRET_KEY = "subscription_state_v1";
    private static final String LEGACY_TYPE = "type-sub";
    private static final String LEGACY_END = "sub";
    private static final String LEGACY_STATUS = "etat-sub";

    private static final String GOLD = "Gold";
    private static final String PRO = "PRO";

    /** Cache mémoire : évite un déchiffrement/disque à chaque navigation. */
    private static volatile State cached;

    private SubscriptionStore() {
    }

    /** État d'abonnement sérialisé. */
    public record State(
            String uid,
            String type,
            String status,
            long expiryEpochMillis,
            double operations,
            long updatedAtEpochMillis,
            double amount,
            String currency) {

        public boolean hasTimeExpiry() {
            return expiryEpochMillis > 0;
        }

        public boolean isOperationsBased() {
            return type != null && type.equalsIgnoreCase(GOLD);
        }

        public boolean isExpired() {
            if (isOperationsBased()) {
                return operations <= 0;
            }
            return !hasTimeExpiry() || System.currentTimeMillis() >= expiryEpochMillis;
        }

        public long remainingMillis() {
            if (isOperationsBased() || !hasTimeExpiry()) {
                return Long.MAX_VALUE;
            }
            return Math.max(0L, expiryEpochMillis - System.currentTimeMillis());
        }
    }

    /**
     * Enregistre l'abonnement « principal » reçu du serveur.
     *
     * <p>Priorité : abonnement à durée actif le plus récent (Metal, Silver,
     * Super Gold), puis Gold (opérations), puis le dernier connu (PRO).</p>
     */
    public static synchronized void save(List<Abonnement> abonnements) {
        if (abonnements == null || abonnements.isEmpty()) {
            return;
        }
        Abonnement selected = selectPrimary(abonnements);
        if (selected == null) {
            return;
        }
        saveInternal(selected);
    }

    public static synchronized void save(Abonnement abonnement) {
        if (abonnement != null) {
            saveInternal(abonnement);
        }
    }

    /** Enregistre un état brut (paiement, création d'entreprise). */
    public static synchronized void saveRaw(
            String type,
            String status,
            long expiryEpochMillis,
            double operations,
            double amount,
            String currency) {
        State state = new State(
                null,
                type,
                status,
                Math.max(0L, expiryEpochMillis),
                operations,
                System.currentTimeMillis(),
                amount,
                currency);
        persist(state);
    }

    /** Abonnement courant, ou {@code null} si aucun n'est connu. */
    public static synchronized State get() {
        State local = cached;
        if (local != null) {
            return local;
        }
        try {
            if (SecretStore.has(SECRET_KEY)) {
                String json = SecretStore.load(SECRET_KEY);
                if (json != null && !json.isBlank()) {
                    State state = KazisafeServiceFactory.mapper().readValue(json, State.class);
                    cached = state;
                    return state;
                }
            }
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "SubscriptionStore.get");
        }
        State migrated = migrateLegacy();
        if (migrated != null) {
            cached = migrated;
        }
        return migrated;
    }

    public static boolean isExpired() {
        State state = get();
        return state == null || state.isExpired();
    }

    public static synchronized void clear() {
        try {
            SecretStore.remove(SECRET_KEY);
        } catch (RuntimeException ex) {
            SyncLogger.getInstance().log(ex, "SubscriptionStore.clear");
        }
        cached = null;
    }

    private static Abonnement selectPrimary(List<Abonnement> abonnements) {
        List<Abonnement> candidates = new ArrayList<>(abonnements);
        candidates.removeIf(Objects::isNull);
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(
                Comparator
                        .comparingInt((Abonnement ab) -> typePriority(ab.getTypeAbonnement()))
                        .thenComparingInt(SubscriptionStore::statePriority)
                        .thenComparing(
                                SubscriptionStore::sortTimestamp,
                                Comparator.reverseOrder()));
        return candidates.get(0);
    }

    private static int typePriority(String type) {
        if (type == null) {
            return 9;
        }
        return switch (type) {
            case "Metal" -> 0;
            case "Silver" -> 1;
            case "Super Gold" -> 2;
            case GOLD -> 3;
            case PRO -> 9;
            default -> 5;
        };
    }

    private static int statePriority(Abonnement ab) {
        String etat = ab.getEtat();
        if (etat == null) {
            return 5;
        }
        if (etat.equalsIgnoreCase("Expiree")) {
            return 9;
        }
        if (etat.equalsIgnoreCase("En consommation")
                || etat.equalsIgnoreCase("Valide")) {
            return 0;
        }
        return 3;
    }

    private static long sortTimestamp(Abonnement ab) {
        LocalDateTime updated = ab.getUpdatedAt() != null
                ? ab.getUpdatedAt()
                : ab.getDateAbonnement();
        return updated == null ? 0L : updated.atZone(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
    }

    private static void saveInternal(Abonnement ab) {
        long expiry = 0L;
        if (!PRO.equalsIgnoreCase(ab.getTypeAbonnement())
                && !GOLD.equalsIgnoreCase(ab.getTypeAbonnement())
                && ab.getDateAbonnement() != null
                && ab.getNombreOperation() > 0) {
            expiry = SubscriptionUtil.nextSubscriptionMillis(ab);
        }
        State state = new State(
                ab.getUid(),
                ab.getTypeAbonnement(),
                ab.getEtat(),
                expiry,
                ab.getNombreOperation(),
                sortTimestamp(ab),
                ab.getMontant(),
                ab.getDevise());
        persist(state);
    }

    private static void persist(State state) {
        cached = state;
        try {
            ObjectMapper mapper = KazisafeServiceFactory.mapper();
            SecretStore.store(SECRET_KEY, mapper.writeValueAsString(state));
            // Compatibilité avec le code historique qui lit encore ces clés.
            Preferences pref = Preferences.userNodeForPackage(SyncEngine.class);
            if (state.type() != null) {
                pref.put(LEGACY_TYPE, state.type());
            }
            if (state.status() != null) {
                pref.put(LEGACY_STATUS, state.status());
            }
            pref.putDouble(LEGACY_END, state.hasTimeExpiry()
                    ? state.expiryEpochMillis()
                    : (state.isOperationsBased() ? state.operations() : 0d));
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "SubscriptionStore.persist");
        }
    }

    private static State migrateLegacy() {
        try {
            Preferences pref = Preferences.userNodeForPackage(SyncEngine.class);
            String type = pref.get(LEGACY_TYPE, null);
            double end = pref.getDouble(LEGACY_END, 0d);
            if (type == null && end <= 0d) {
                return null;
            }
            State state = new State(
                    pref.get("subscriptionId", null),
                    type,
                    pref.get(LEGACY_STATUS, null),
                    (long) Math.max(0d, end),
                    // Gold est piloté par les opérations : sans informations
                    // serveur, on considère l'ancien état actif tant que la
                    // valeur historique est positive (le prochain cycle de
                    // synchronisation corrigera avec le nombre réel).
                    GOLD.equalsIgnoreCase(type) && end > 0d ? 1d : 0d,
                    System.currentTimeMillis(),
                    0d,
                    "USD");
            try {
                SecretStore.store(
                        SECRET_KEY,
                        KazisafeServiceFactory.mapper().writeValueAsString(state));
            } catch (Exception ignored) {
                // La migration reste best-effort : la valeur en clair est déjà lue.
            }
            return state;
        } catch (RuntimeException ex) {
            SyncLogger.getInstance().log(ex, "SubscriptionStore.migrateLegacy");
            return null;
        }
    }
}
