/*
 * Préférence utilisateur partagée entre clients d'une même région.
 *
 * Le serveur Quarkus expose USER_PREFERENCES (scope USER/GLOBAL/REGION). Le
 * client ne réplique ni ENGAGER ni ENTREPRISE, mais doit pouvoir appliquer les
 * paramètres régionaux (taux de change, devise principale...). La valeur est
 * chiffrée au repos via SecretStore (AES-GCM/PBKDF2) : le JSON transmis au
 * serveur reste le seul emplacement où la valeur circule en clair, sous TLS.
 */
package data;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import services.utils.SecretStore;
import tools.Tables;

@Entity
@Table(name = "user_preferences")
public class UserPreferences extends BaseModel implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UserPreferences.class.getName());

    /** Préfixe des clés SecretStore pour les valeurs de préférences. */
    public static final String SECRET_PREFIX = "userpref:";

    /** Marqueur de valeur chiffrée au repos (Jamais présent dans un payload réseau). */
    public static final String ENCRYPTED_MARKER = "enc:v1:";

    @Id
    @Column(name = "uid", updatable = false, nullable = false)
    private String uid;

    /** Clé logique de la préférence (getter serveur preferenceKey / colonne pref_key). */
    @Column(name = "pref_key", nullable = false)
    @JsonAlias({"preferenceKey", "prefKey"})
    private String preferenceKey;

    /**
     * Valeur chiffrée au repos. Les payloads SSE/outbox utilisent
     * {@code preferenceValue}, le snapshot /targeted utilise {@code pref_value}.
     */
    @Column(name = "pref_value", length = 4096)
    @JsonAlias({"preferenceValue", "pref_value", "prefValue"})
    private String preferenceValue;

    /** Scope serveur : USER, GLOBAL ou REGION. */
    @Column(name = "scope")
    private String scope;

    @Column(name = "region")
    private String region;

    @Column(name = "entreprise_id")
    private String entrepriseId;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "updated_at", columnDefinition = "DATETIME")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at", columnDefinition = "DATETIME")
    private LocalDateTime deletedAt;

    /** Trace interne : la valeur n'est jamais sérialisée dans un payload réseau. */
    @jakarta.persistence.Transient
    private transient boolean encryptedInMemory;

    public UserPreferences() {
        this.type = Tables.USER_PREFERENCES.name();
    }

    @PrePersist
    @PreUpdate
    protected void onDataOperation() {
        if (uid == null || uid.isBlank()) {
            uid = UUID.randomUUID().toString();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    /** Chiffre la valeur en mémoire et en base via le magasin de secrets local. */
    public void encryptValue() {
        if (preferenceValue == null || isEncrypted(preferenceValue)) {
            encryptedInMemory = true;
            return;
        }
        try {
            String plain = preferenceValue;
            SecretStore.store(secretKey(), plain);
            String ciphertext = SecretStore.load(secretKey());
            if (ciphertext == null || ciphertext.isBlank()) {
                throw new IllegalStateException("Lecture de vérification impossible après chiffrement");
            }
            preferenceValue = ENCRYPTED_MARKER + ciphertext;
            encryptedInMemory = true;
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Chiffrement USER_PREFERENCES impossible : " + preferenceKey, ex);
            throw new IllegalStateException("Valeur de préférence non chiffrée : refus de persister", ex);
        }
    }

    /** Déchiffre une valeur reçue du magasin local, sans altérer une valeur chiffrée. */
    public String decryptedValue() {
        if (preferenceValue == null) {
            return null;
        }
        if (!isEncrypted(preferenceValue)) {
            return preferenceValue;
        }
        try {
            String plain = SecretStore.load(secretKey());
            return plain != null ? plain : null;
        } catch (RuntimeException ex) {
            LOGGER.log(Level.WARNING, "Déchiffrement USER_PREFERENCES impossible : " + preferenceKey, ex);
            return null;
        }
    }

    /**
     * Valeur à exposer dans un payload réseau : jamais le ciphertext local.
     * Le chiffrement au repos ne doit pas fuir dans l'outbox ni dans le JSON.
     */
    public String networkValue() {
        if (isEncrypted(preferenceValue)) {
            return SecretStore.load(secretKey());
        }
        return preferenceValue;
    }

    private String secretKey() {
        return SECRET_PREFIX + (scope == null ? "GLOBAL" : scope) + ":"
            + (region == null ? "*" : region) + ":"
            + (preferenceKey == null ? "?" : preferenceKey);
    }

    /** Valeur chiffrée localement : marqueur + Base64(salt|iv|ciphertext). */
    private static boolean isEncrypted(String value) {
        return value != null && value.startsWith(ENCRYPTED_MARKER);
    }

    /** Filtre strict : une préférence d'un autre tenant/région ne doit jamais être appliquée. */
    public boolean matches(String allowedEnterpriseId, String allowedRegion) {
        if (entrepriseId != null && !entrepriseId.isBlank()
            && !Objects.equals(entrepriseId, allowedEnterpriseId)) {
            return false;
        }
        if ("REGION".equalsIgnoreCase(scope) && region != null && !region.isBlank()
            && !Objects.equals(region, allowedRegion)) {
            return false;
        }
        return true;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getPreferenceKey() {
        return preferenceKey;
    }

    public void setPreferenceKey(String preferenceKey) {
        this.preferenceKey = preferenceKey;
    }

    /** Alias snapshot /targeted. */
    public String getPrefKey() {
        return preferenceKey;
    }

    public void setPrefKey(String prefKey) {
        this.preferenceKey = prefKey;
    }

    /** Valeur lisible pour le réseau : jamais le ciphertext local. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getPreferenceValue() {
        return networkValue();
    }

    /** Valeur brute persistée (ciphertext local si chiffrée). */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getStoredPreferenceValue() {
        return preferenceValue;
    }

    public void setPreferenceValue(String preferenceValue) {
        this.preferenceValue = preferenceValue;
        this.encryptedInMemory = isEncrypted(preferenceValue);
    }

    /** Alias snapshot /targeted. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getPrefValue() {
        return preferenceValue;
    }

    public void setPrefValue(String prefValue) {
        setPreferenceValue(prefValue);
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getEntrepriseId() {
        return entrepriseId;
    }

    public void setEntrepriseId(String entrepriseId) {
        this.entrepriseId = entrepriseId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    @Override
    public String toString() {
        return "UserPreferences[uid=" + uid + ", key=" + preferenceKey + ", scope=" + scope + "]";
    }
}
