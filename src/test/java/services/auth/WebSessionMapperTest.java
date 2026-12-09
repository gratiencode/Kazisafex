package services.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data.helpers.LoginWebResult;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verrouille le repli de session desktop (cache web + claims JWT).
 */
class WebSessionMapperTest {

    @Test
    @DisplayName("le cache web et le JWT alimentent le profil de session")
    void mapsWebCacheAndJwtClaims() {
        String token = jwt(
                "{\"sub\":\"eng-1\",\"engager_id\":\"eng-1\",\"groups\":[\"Administrator\"],"
                        + "\"exp\":" + (System.currentTimeMillis() / 1000 + 3600) + "}");

        String userJson = "{\"userId\":\"user-1\",\"prenom\":\"Jean\",\"nom\":\"Dupont\","
                + "\"role\":\"Administrator\",\"region\":\"Goma\",\"entrepriseId\":\"ent-1\","
                + "\"nomentreprise\":\"ACME\",\"identification\":\"RCCM-123\","
                + "\"idNat\":\"IDNAT-1\",\"numeroImpot\":\"IMP-9\","
                + "\"entrepriseEmail\":\"contact@acme.cd\","
                + "\"entreprisePhones\":\"+243900000001\","
                + "\"entrepriseAddress\":\"Avenue du Lac, Goma\","
                + "\"email\":\"contact@acme.cd\","
                + "\"phone\":\"+243900000000\"}";

        LoginWebResult result = WebSessionMapper.fromWebCache(token, userJson);

        assertEquals(token, result.getToken());
        assertEquals("user-1", result.getUserId());
        assertEquals("eng-1", result.getUserContract());
        assertEquals("Administrator", result.getRole());
        assertEquals("Goma", result.getRegion());
        assertEquals("ent-1", result.getEntrepriseId());
        assertEquals("ACME", result.getNomentreprise());
        assertEquals("RCCM-123", result.getRccm());
        assertEquals("IDNAT-1", result.getIdNat());
        assertEquals("IMP-9", result.getNumeroImpot());
        assertEquals("Avenue du Lac, Goma", result.getAdresseEntreprise());
        assertEquals("+243900000001", result.getPhoneEntrerprise());
        assertEquals("Jean", result.getPrenomUtilisateur());
        assertEquals("Dupont", result.getNomUtilisateur());
        assertEquals("+243900000000", result.getPhone());
        assertFalse(WebSessionMapper.isExpired(token, 30));
    }

    @Test
    @DisplayName("un JWT expiré est détecté")
    void detectsExpiredToken() {
        String token = jwt("{\"sub\":\"eng-1\",\"exp\":"
                + (System.currentTimeMillis() / 1000 - 60) + "}");
        assertTrue(WebSessionMapper.isExpired(token, 30));
    }

    private String jwt(String payloadJson) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString(
                "{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".signature";
    }
}
