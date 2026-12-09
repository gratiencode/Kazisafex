package com.endeleya.kazisafex;

import data.helpers.LoginWebResult;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import services.auth.KeycloakAuthenticator;
import tools.SyncLogger;

/**
 * Connexion directe de secours (sans WebView) au compte Endeleya.
 *
 * <p>Utile lorsque la WebView ne déroule pas le parcours Keycloak. Le flux
 * reste identique : authentification Endeleya, choix de l'espace de travail,
 * échange du jeton applicatif, chargement du profil, puis retour à l'appelant.</p>
 */
public final class NativeLoginDialog {

    public interface Callback {
        void onSuccess(LoginWebResult result);

        void onError(String message);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "kazisafe-native-login");
        thread.setDaemon(true);
        return thread;
    });

    private NativeLoginDialog() {
    }

    public static void open(Window owner, Callback callback) {
        Stage stage = new Stage();
        stage.setTitle("Connexion directe — compte Endeleya");
        if (owner != null) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        } else {
            stage.initModality(Modality.APPLICATION_MODAL);
        }

        Label title = new Label("Connexion Endeleya");
        title.setFont(Font.font(20));
        Label hint = new Label(
                "Identifiez-vous avec votre compte Endeleya, puis choisissez votre espace de travail.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: #475569;");

        TextField username = new TextField();
        username.setPromptText("Identifiant Endeleya");
        PasswordField password = new PasswordField();
        password.setPromptText("Mot de passe");
        Button login = new Button("Se connecter");
        login.setDefaultButton(true);
        login.setStyle("-fx-background-color: #44cef5; -fx-text-fill: white; -fx-background-radius: 18;");
        login.setPrefWidth(180);
        Label status = new Label();
        status.setWrapText(true);
        status.setStyle("-fx-text-fill: #b91c1c;");

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.add(new Label("Identifiant"), 0, 0);
        form.add(username, 1, 0);
        form.add(new Label("Mot de passe"), 0, 1);
        form.add(password, 1, 1);

        HBox actions = new HBox(10, login);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox root = new VBox(12, title, hint, form, actions, status);
        root.setPadding(new Insets(20));
        root.setPrefWidth(460);

        login.setOnAction(event -> {
            if (login.isDisabled()) {
                return;
            }
            if (username.getText() == null || username.getText().isBlank()
                    || password.getText() == null || password.getText().isBlank()) {
                status.setText("Identifiant et mot de passe requis.");
                return;
            }
            login.setDisable(true);
            status.setStyle("-fx-text-fill: #475569;");
            status.setText("Connexion à Endeleya…");
            final String userValue = username.getText().trim();
            final String passwordValue = password.getText();
            WORKER.submit(() -> {
                try {
                    String keycloakToken = KeycloakAuthenticator.login(userValue, passwordValue);
                    Platform.runLater(() -> status.setText("Chargement de vos espaces de travail…"));
                    List<KeycloakAuthenticator.Tenant> tenants =
                            KeycloakAuthenticator.tenants(keycloakToken);
                    if (tenants.isEmpty()) {
                        throw new IllegalStateException(
                                "Aucun espace de travail n'est rattaché à ce compte.");
                    }
                    KeycloakAuthenticator.Tenant tenant = tenants.size() == 1
                            ? tenants.get(0)
                            : chooseTenant(stage, tenants);
                    if (tenant == null) {
                        Platform.runLater(() -> {
                            login.setDisable(false);
                            status.setText("Sélection annulée.");
                        });
                        return;
                    }
                    Platform.runLater(() -> status.setText("Ouverture de l'espace " + tenant.displayName() + "…"));
                    String appToken = KeycloakAuthenticator.exchange(keycloakToken, tenant.engagerId());
                    LoginWebResult profile;
                    try {
                        profile = KeycloakAuthenticator.profile(appToken);
                    } catch (Exception profileError) {
                        SyncLogger.getInstance().log(profileError, "NativeLoginDialog.profile");
                        profile = fallbackProfile(appToken, tenant);
                    }
                    if (profile == null) {
                        throw new IllegalStateException("Profil de session indisponible.");
                    }
                    profile.setToken(appToken);
                    final LoginWebResult result = profile;
                    Platform.runLater(() -> {
                        stage.close();
                        callback.onSuccess(result);
                    });
                } catch (Exception ex) {
                    SyncLogger.getInstance().log(ex, "NativeLoginDialog.login");
                    Platform.runLater(() -> {
                        login.setDisable(false);
                        status.setStyle("-fx-text-fill: #b91c1c;");
                        status.setText(ex.getMessage() == null ? ex.toString() : ex.getMessage());
                    });
                }
            });
        });

        password.setOnAction(event -> login.fire());
        stage.setOnHidden(event -> {
            if (!login.isDisabled()) {
                // fermeture manuelle avant succès
                callback.onError("Connexion annulée.");
            }
        });
        stage.setScene(new Scene(root));
        stage.show();
        username.requestFocus();
    }

    private static KeycloakAuthenticator.Tenant chooseTenant(
            Stage owner, List<KeycloakAuthenticator.Tenant> tenants) {
        CompletableFuture<KeycloakAuthenticator.Tenant> choice = new CompletableFuture<>();
        Platform.runLater(() -> {
            ChoiceDialog<KeycloakAuthenticator.Tenant> dialog =
                    new ChoiceDialog<>(tenants.get(0), tenants);
            dialog.initOwner(owner);
            dialog.setTitle("Choix de l'espace de travail");
            dialog.setHeaderText("Choisissez votre entreprise");
            dialog.setContentText("Espace :");
            Optional<KeycloakAuthenticator.Tenant> selected = dialog.showAndWait();
            choice.complete(selected.orElse(null));
        });
        try {
            return choice.get(5, TimeUnit.MINUTES);
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "NativeLoginDialog.chooseTenant");
            return null;
        }
    }

    private static LoginWebResult fallbackProfile(
            String appToken, KeycloakAuthenticator.Tenant tenant) {
        LoginWebResult result = new LoginWebResult();
        result.setToken(appToken);
        result.setEntrepriseId(tenant.entrepriseId());
        result.setNomentreprise(tenant.entrepriseName());
        result.setRccm(tenant.identification());
        result.setRegion(tenant.region());
        result.setRole(tenant.privilege());
        result.setUserContract(tenant.engagerId());
        result.setCreationTimestamp(System.currentTimeMillis());
        return result;
    }
}
