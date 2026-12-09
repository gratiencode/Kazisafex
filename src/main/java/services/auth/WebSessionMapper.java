package services.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import data.core.KazisafeServiceFactory;
import data.helpers.LoginWebResult;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;
import tools.SyncEngine;
import tools.SyncLogger;

/**
 * Construit le profil de session desktop à partir des données du login web.
 *
 * <p>Chemin nominal : appel serveur {@code GET /v1/auth/session/profile}.
 * Ce mapper sert de repli lorsque cet appel échoue ou en mode hors ligne, en
 * combinant le cache utilisateur du navigateur ({@code kazisafe.user}), les
 * préférences locales et les claims du JWT applicatif.</p>
 */
public final class WebSessionMapper {

    private WebSessionMapper() {
    }

    public static LoginWebResult fromWebCache(String token, String userJson) {
        Map<String, Object> user = parseObject(userJson);
        Map<String, Object> claims = claims(token);

        LoginWebResult result = new LoginWebResult();
        result.setToken(token);
        String userId = firstNonBlank(
                str(user.get("userId")),
                str(user.get("uid")),
                str(claims.get("engager_id")),
                str(claims.get("sub")));
        result.setUserId(userId);
        result.setUserContract(firstNonBlank(str(claims.get("engager_id")), userId));
        result.setRole(firstNonBlank(
                str(user.get("role")),
                str(user.get("privilege")),
                firstGroup(claims)));
        result.setRegion(str(user.get("region")));
        result.setEntrepriseId(firstNonBlank(
                str(user.get("entrepriseId")),
                nestedUid(user.get("entreprise"))));
        result.setNomentreprise(firstNonBlank(
                str(user.get("nomentreprise")),
                str(user.get("nomEntreprise")),
                str(user.get("entrepriseName"))));
        result.setRccm(firstNonBlank(
                str(user.get("identification")),
                str(user.get("rccm"))));
        result.setIdNat(str(user.get("idNat")));
        result.setNumeroImpot(str(user.get("numeroImpot")));
        result.setAdresseEntreprise(str(user.get("entrepriseAddress")));
        result.setEmailEntreprise(firstNonBlank(
                str(user.get("entrepriseEmail")),
                str(user.get("email"))));
        result.setPhoneEntrerprise(firstNonBlank(
                str(user.get("entreprisePhones")),
                str(user.get("phones"))));
        result.setPrenomUtilisateur(firstNonBlank(
                str(user.get("prenom")),
                str(user.get("prenomUtilisateur"))));
        result.setNomUtilisateur(firstNonBlank(
                str(user.get("nom")),
                str(user.get("nomUtilisateur"))));
        result.setPhone(firstNonBlank(
                str(user.get("phone")),
                str(user.get("username"))));
        result.setCreationTimestamp(System.currentTimeMillis());

        Object permissions = user.get("permissions");
        if (permissions instanceof List<?> list && !list.isEmpty()) {
            try {
                result.setJsonPermissions(
                        KazisafeServiceFactory.mapper().writeValueAsString(list));
            } catch (Exception ignored) {
                // Le profil serveur reste la source nominale des permissions.
            }
        }
        return result;
    }

    /** Profil reconstruit uniquement depuis le JWT et les préférences locales. */
    public static LoginWebResult fromSavedSession(String token) {
        Preferences pref = Preferences.userNodeForPackage(SyncEngine.class);
        Map<String, Object> claims = claims(token);
        LoginWebResult result = new LoginWebResult();
        result.setToken(token);
        String userId = firstNonBlank(
                pref.get("userid", null),
                str(claims.get("engager_id")),
                str(claims.get("sub")));
        result.setUserId(userId);
        result.setUserContract(firstNonBlank(
                pref.get("ucontract", null),
                str(claims.get("engager_id")),
                userId));
        result.setEntrepriseId(pref.get("eUid", null));
        result.setRegion(pref.get("region", null));
        result.setPhone(pref.get("uname", null));
        result.setRole(firstNonBlank(
                services.utils.UserRoleRegistry.getRole(pref),
                firstGroup(claims)));
        result.setNomentreprise(pref.get("ent_name", null));
        result.setRccm(pref.get("ent_ID", null));
        result.setAdresseEntreprise(pref.get("ent_adresse", null));
        result.setEmailEntreprise(pref.get("ent_email", null));
        result.setIdNat(pref.get("ent_idnat", null));
        result.setNumeroImpot(pref.get("ent_impot", null));
        result.setPhoneEntrerprise(pref.get("ent_phones", null));
        String operator = pref.get("operator", null);
        if (operator != null) {
            String[] parts = operator.trim().split("\\s+", 2);
            result.setNomUtilisateur(parts[0]);
            result.setPrenomUtilisateur(parts.length > 1 ? parts[1] : "");
        }
        result.setCreationTimestamp(System.currentTimeMillis());
        return result;
    }

    /** Vrai si le JWT n'a plus assez de validité. */
    public static boolean isExpired(String token, long marginSeconds) {
        Map<String, Object> claims = claims(token);
        Object exp = claims.get("exp");
        if (!(exp instanceof Number number)) {
            return false;
        }
        long expiryMillis = number.longValue() * 1000L;
        return expiryMillis <= System.currentTimeMillis() + marginSeconds * 1000L;
    }

    private static Map<String, Object> claims(String token) {
        if (token == null || token.isBlank()) {
            return Map.of();
        }
        String[] parts = token.split("\\.");
        if (parts.length < 2) {
            return Map.of();
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            return parseObject(new String(decoded, StandardCharsets.UTF_8));
        } catch (RuntimeException ex) {
            SyncLogger.getInstance().log(ex, "WebSessionMapper.claims");
            return Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseObject(String json) {
        if (json == null || json.isBlank() || "{}".equals(json.trim())) {
            return Map.of();
        }
        try {
            ObjectMapper mapper = KazisafeServiceFactory.mapper();
            return mapper.readValue(json, LinkedHashMap.class);
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "WebSessionMapper.parseObject");
            return Map.of();
        }
    }

    private static String nestedUid(Object value) {
        if (value instanceof Map<?, ?> map) {
            return str(map.get("uid"));
        }
        return null;
    }

    private static String firstGroup(Map<String, Object> claims) {
        Object groups = claims.get("groups");
        if (groups instanceof List<?> list && !list.isEmpty()) {
            return str(list.get(0));
        }
        return null;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
