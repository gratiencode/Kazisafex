package services.auth;

import data.core.KazisafeServiceFactory;
import data.helpers.LoginWebResult;
import data.network.Kazisafe;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.FormBody;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Connexion directe (fallback) au compte Endeleya via Keycloak, puis échange
 * du jeton Keycloak contre le JWT applicatif et chargement du profil.
 *
 * <p>Utilisée quand la WebView ne parvient pas à dérouler le parcours web
 * (Keycloak/PKCE). Aucun mot de passe ni jeton n'est journalisé.</p>
 */
public final class KeycloakAuthenticator {

    public static final String KEYCLOAK_TOKEN_URL =
            "https://auth.kazisafe.com/realms/endeleya/protocol/openid-connect/token";
    public static final String API_BASE = "https://cloud.kazisafe.com/v1/";
    private static final String CLIENT_ID = "kazisafe-web";
    private static final MediaType FORM = MediaType.get("application/x-www-form-urlencoded");
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

    private KeycloakAuthenticator() {
    }

    /** Tenant proposé après authentification Keycloak. */
    public record Tenant(
            String engagerId,
            String entrepriseId,
            String entrepriseName,
            String identification,
            String region,
            String privilege,
            boolean hasLogo) {

        public String displayName() {
            StringBuilder sb = new StringBuilder();
            sb.append(entrepriseName == null || entrepriseName.isBlank() ? engagerId : entrepriseName);
            if (identification != null && !identification.isBlank()) {
                sb.append(" — ").append(identification);
            }
            if (region != null && !region.isBlank()) {
                sb.append(" (").append(region).append(')');
            }
            return sb.toString();
        }

        @Override
        public String toString() {
            return displayName();
        }
    }

    /** Authentifie l'utilisateur auprès de Keycloak et retourne le jeton d'accès. */
    public static String login(String username, String password) throws IOException {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IOException("Identifiant et mot de passe requis");
        }
        RequestBody body = new FormBody.Builder()
                .add("grant_type", "password")
                .add("client_id", CLIENT_ID)
                .add("username", username.trim())
                .add("password", password)
                .build();
        Request request = new Request.Builder()
                .url(KEYCLOAK_TOKEN_URL)
                .post(body)
                .build();
        try (Response response = HTTP.newCall(request).execute()) {
            String payload = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException(readError(payload, "Connexion refusée (HTTP " + response.code() + ")"));
            }
            Map<?, ?> json = KazisafeServiceFactory.mapper().readValue(payload, Map.class);
            Object token = json.get("access_token");
            if (token == null || String.valueOf(token).isBlank()) {
                throw new IOException("Keycloak n'a pas renvoyé de jeton");
            }
            return String.valueOf(token);
        }
    }

    /** Liste les espaces de travail auxquels l'identité Keycloak a accès. */
    public static List<Tenant> tenants(String keycloakToken) throws IOException {
        Request request = new Request.Builder()
                .url(API_BASE + "auth/keycloak/tenants")
                .header("Authorization", "Bearer " + keycloakToken)
                .get()
                .build();
        try (Response response = HTTP.newCall(request).execute()) {
            String payload = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException(readError(payload, "Liste des espaces indisponible (HTTP " + response.code() + ")"));
            }
            Map<?, ?> json = KazisafeServiceFactory.mapper().readValue(payload, Map.class);
            Object raw = json.get("tenants");
            List<Tenant> result = new ArrayList<>();
            if (raw instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> t) {
                        result.add(new Tenant(
                                str(t.get("engagerId")),
                                str(t.get("entrepriseId")),
                                str(t.get("entrepriseName")),
                                str(t.get("identification")),
                                str(t.get("region")),
                                str(t.get("privilege")),
                                Boolean.TRUE.equals(t.get("hasLogo"))));
                    }
                }
            }
            return result;
        }
    }

    /** Échange le jeton Keycloak contre le JWT applicatif du tenant choisi. */
    public static String exchange(String keycloakToken, String engagerId) throws IOException {
        String body = KazisafeServiceFactory.mapper()
                .writeValueAsString(Map.of("engagerId", engagerId));
        Request request = new Request.Builder()
                .url(API_BASE + "auth/keycloak/exchange")
                .header("Authorization", "Bearer " + keycloakToken)
                .post(RequestBody.create(JSON, body))
                .build();
        try (Response response = HTTP.newCall(request).execute()) {
            String payload = response.body() == null ? "" : response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException(readError(payload, "Échange de jeton refusé (HTTP " + response.code() + ")"));
            }
            Map<?, ?> json = KazisafeServiceFactory.mapper().readValue(payload, Map.class);
            Object token = json.get("token");
            if (token == null || String.valueOf(token).isBlank()) {
                throw new IOException("Aucun jeton applicatif renvoyé");
            }
            return String.valueOf(token);
        }
    }

    /** Charge le profil complet (utilisateur, entreprise, permissions). */
    public static LoginWebResult profile(String appToken) throws IOException {
        Kazisafe api = KazisafeServiceFactory.createService(appToken);
        retrofit2.Response<LoginWebResult> response = api.getSessionProfile().execute();
        if (!response.isSuccessful() || response.body() == null) {
            throw new IOException("Profil de session indisponible (HTTP " + response.code() + ")");
        }
        return response.body();
    }

    private static String readError(String payload, String fallback) {
        if (payload == null || payload.isBlank()) {
            return fallback;
        }
        try {
            Map<?, ?> json = KazisafeServiceFactory.mapper().readValue(payload, Map.class);
            Object description = json.get("error_description");
            if (description == null) {
                description = json.get("message");
            }
            if (description == null) {
                description = json.get("error");
            }
            return description == null ? fallback : String.valueOf(description);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
