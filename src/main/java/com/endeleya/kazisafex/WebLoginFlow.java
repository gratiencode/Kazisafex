package com.endeleya.kazisafex;

import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import tools.SyncLogger;

/**
 * Parcours de connexion desktop via l'interface web Kazisafe.
 *
 * <p>L'utilisateur ne saisit plus ses identifiants dans l'application : il est
 * redirigé vers la page web {@code /login} (compte Endeleya / Keycloak), puis
 * choisit son espace de travail sur {@code /select-tenant}. La page web échange
 * ensuite le jeton Keycloak contre le JWT applicatif et le persiste dans son
 * {@code localStorage} sous la clé {@code token}.</p>
 *
 * <p>La WebView surveille ce {@code localStorage}. Dès que le JWT et le cache
 * utilisateur ({@code kazisafe.user}) sont disponibles, elle affiche le message
 * « Connexion réussie » puis se ferme en rendant la session à l'application.</p>
 */
public final class WebLoginFlow {

    /** URL de connexion web (surchargeable pour les tests / préproduction). */
    public static final String DEFAULT_LOGIN_URL = System.getProperty(
            "kazisafe.web.login.url", "https://cloud.kazisafe.com");

    private static final long POLL_MILLIS = 700;
    private static final Duration SUCCESS_DISPLAY = Duration.seconds(1.6);

    private WebLoginFlow() {
    }

    /** Session capturée depuis la page web. */
    public record Session(String token, String userJson, long expiresAtEpochSeconds) {

        public boolean hasToken() {
            return token != null && !token.isBlank();
        }
    }

    /** Callbacks exécutés sur le thread JavaFX. */
    public interface Callback {
        void onSuccess(Session session);

        void onCancel();

        void onError(Throwable error);
    }

    public static void open(Window owner, Callback callback) {
        Stage stage = new Stage();
        stage.setTitle("Connexion Kazisafe — compte Endeleya");
        if (owner != null) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        } else {
            stage.initModality(Modality.APPLICATION_MODAL);
        }

        WebView webView = new WebView();
        WebEngine engine = webView.getEngine();
        engine.setJavaScriptEnabled(true);
        try {
            engine.setUserAgent(engine.getUserAgent() + " KazisafeDesktop/JavaFX");
        } catch (RuntimeException ignored) {
            // User-Agent par défaut si le moteur ne l'expose pas.
        }

        Label hint = new Label(
                "Connectez-vous avec votre compte Endeleya, choisissez votre espace de travail, "
                        + "puis revenez dans Kazisafe.");
        hint.setWrapText(true);
        hint.setFont(Font.font(14));
        hint.setPadding(new Insets(12, 16, 12, 16));
        hint.setStyle("-fx-background-color: #e8f7fd; -fx-text-fill: #0b4a5c;");

        BorderPane root = new BorderPane(webView);
        root.setTop(hint);
        Scene scene = new Scene(root, 1100, 760);
        stage.setScene(scene);

        final Timeline poll = new Timeline();
        poll.setCycleCount(Timeline.INDEFINITE);
        poll.getKeyFrames().add(new KeyFrame(Duration.millis(POLL_MILLIS), event -> {
            if (stage.isShowing() && readSession(engine, stage, poll, callback)) {
                poll.stop();
            }
        }));

        engine.locationProperty().addListener((obs, oldUrl, newUrl) -> {
            System.out.println("[WEB-LOGIN] URL = " + newUrl);
            SyncLogger.getInstance().log(null, "WebLogin URL: " + newUrl, null, null);
        });

        engine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == Worker.State.FAILED) {
                Throwable error = engine.getLoadWorker().getException();
                poll.stop();
                stage.close();
                callback.onError(error != null ? error
                        : new IllegalStateException("Chargement de la page de connexion impossible"));
            }
        });

        stage.setOnHidden(event -> {
            poll.stop();
            callback.onCancel();
        });

        engine.load(DEFAULT_LOGIN_URL);
        poll.play();
        stage.show();
    }

    private static boolean readSession(WebEngine engine, Stage stage, Timeline poll, Callback callback) {
        try {
            String token = asString(engine.executeScript("localStorage.getItem('token')"));
            if (token == null || token.isBlank()) {
                return false;
            }
            String userJson = asString(engine.executeScript("localStorage.getItem('kazisafe.user')"));
            String expiry = asString(engine.executeScript("localStorage.getItem('kazisafe.tokenExpiresAt')"));

            long expiresAt = 0L;
            if (expiry != null && !expiry.isBlank()) {
                try {
                    expiresAt = Long.parseLong(expiry.trim());
                } catch (NumberFormatException ignored) {
                    expiresAt = 0L;
                }
            }

            // Efface le stockage de la WebView : le JWT est déjà capturé et sera
            // conservé chiffré par TokenStore. Évite de laisser une session
            // exploitable dans le profil WebKit du poste.
            engine.executeScript(
                    "localStorage.removeItem('token');"
                            + "localStorage.removeItem('kazisafe.user');"
                            + "localStorage.removeItem('kazisafe.tokenExpiresAt');");
            // Session capturée : une fermeture manuelle pendant l'affichage du
            // message ne doit plus être interprétée comme une annulation.
            stage.setOnHidden(null);
            showSuccessMessage(engine);

            Session session = new Session(token, userJson == null ? "{}" : userJson, expiresAt);
            PauseTransition pause = new PauseTransition(SUCCESS_DISPLAY);
            pause.setOnFinished(event -> {
                stage.close();
                Platform.runLater(() -> callback.onSuccess(session));
            });
            pause.play();
            return true;
        } catch (RuntimeException ex) {
            // Page transitoire (redirection Keycloak, origine différente) :
            // localStorage n'est pas accessible, on réessaiera au prochain tick.
            return false;
        }
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static void showSuccessMessage(WebEngine engine) {
        try {
            engine.executeScript(
                    "(function(){"
                            + "var d=document.createElement('div');"
                            + "d.style.cssText='position:fixed;inset:0;z-index:2147483647;display:flex;"
                            + "align-items:center;justify-content:center;background:rgba(255,255,255,.97);"
                            + "font-family:system-ui,-apple-system,Segoe UI,sans-serif;text-align:center;padding:24px';"
                            + "d.innerHTML='<div><div style=\"font-size:42px;margin-bottom:12px\">&#10003;</div>"
                            + "<h2 style=\"margin:0 0 10px;color:#0b4a5c\">Connexion réussie</h2>"
                            + "<p style=\"margin:0;color:#475569\">Vous pouvez retourner dans votre application "
                            + "Kazisafe sur l\\'ordinateur.</p></div>';"
                            + "document.body.appendChild(d);"
                            + "})();");
        } catch (RuntimeException ex) {
            SyncLogger.getInstance().log(ex, "WebLoginFlow.showSuccessMessage");
        }
    }
}
