package services.subscription;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data.Abonnement;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verrouille le stockage sécurisé et le calcul d'expiration de l'abonnement.
 */
class SubscriptionStoreTest {

    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    @BeforeAll
    static void configureDeviceKey() throws Exception {
        Path key = Files.createTempFile("kazisafe-device-key", ".txt");
        Files.deleteIfExists(key);
        System.setProperty("kazisafe.device.key.file", key.toString());
    }

    @AfterAll
    static void clearDeviceKeyProperty() {
        System.clearProperty("kazisafe.device.key.file");
    }

    @BeforeEach
    void resetStore() {
        SubscriptionStore.clear();
    }

    @Test
    @DisplayName("un abonnement Metal actif est stocké avec son échéance")
    void activeMetalSubscriptionIsStoredWithExpiry() {
        Abonnement ab = subscription("Metal", LocalDateTime.now().minusDays(1), 30 * DAY_MS, "En consommation");

        SubscriptionStore.save(List.of(ab));

        SubscriptionStore.State state = SubscriptionStore.get();
        assertNotNull(state);
        assertTrue(state.hasTimeExpiry());
        assertFalse(state.isExpired());
        assertTrue(state.remainingMillis() > 0);
        assertTrue(state.expiryEpochMillis() > System.currentTimeMillis());
    }

    @Test
    @DisplayName("un abonnement Metal échu est détecté comme expiré")
    void expiredMetalSubscriptionIsDetected() {
        Abonnement ab = subscription("Metal", LocalDateTime.now().minusDays(40), 30 * DAY_MS, "Expiree");

        SubscriptionStore.save(List.of(ab));

        SubscriptionStore.State state = SubscriptionStore.get();
        assertNotNull(state);
        assertTrue(state.isExpired());
        assertTrue(SubscriptionStore.isExpired());
    }

    @Test
    @DisplayName("un abonnement Gold expiré par opérations est détecté")
    void goldSubscriptionExpiresWhenOperationsAreExhausted() {
        SubscriptionStore.saveRaw("Gold", "Expiree", 0L, 0d, 20d, "USD");

        SubscriptionStore.State state = SubscriptionStore.get();
        assertNotNull(state);
        assertTrue(state.isOperationsBased());
        assertTrue(state.isExpired());
    }

    private Abonnement subscription(
            String type, LocalDateTime start, double operations, String etat) {
        Abonnement ab = new Abonnement("ab-" + type);
        ab.setTypeAbonnement(type);
        ab.setDateAbonnement(start);
        ab.setNombreOperation(operations);
        ab.setMontant(20d);
        ab.setDevise("USD");
        ab.setAgent("Gratien");
        ab.setEtat(etat);
        ab.setUpdatedAt(start);
        return ab;
    }
}
