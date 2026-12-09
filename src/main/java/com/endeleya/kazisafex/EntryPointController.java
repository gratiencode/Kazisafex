/*
 * Point d'entrée de l'application desktop.
 *
 * L'utilisateur ne saisit plus ses identifiants dans JavaFX : il clique sur
 * « Commencer », s'authentifie sur la page web Kazisafe (compte Endeleya),
 * choisit son espace de travail, puis revient dans l'application. La session
 * (JWT applicatif + profil + abonnement) est ensuite chargée depuis le serveur.
 */
package com.endeleya.kazisafex;

import com.fasterxml.jackson.databind.ObjectMapper;
import data.core.KazisafeServiceFactory;
import data.core.TokenStore;
import data.helpers.LoginWebResult;
import data.network.Kazisafe;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.stage.Screen;
import retrofit2.Response;
import services.PlatformUtil;
import services.auth.WebSessionMapper;
import services.subscription.SubscriptionStore;
import services.utils.UserRoleRegistry;
import tools.Constants;
import tools.MainUI;
import tools.SyncEngine;
import tools.SyncLogger;
import tools.Util;

/**
 * @author eroot
 */
public class EntryPointController implements Initializable {

    private static final Logger LOG = Logger.getLogger(
            EntryPointController.class.getName());

    @FXML
    ComboBox<String> langs;

    @FXML
    ImageView flag_lang;

    @FXML
    Label txt_version, appName, lbl_status;

    @FXML
    Button btn_start;

    @FXML
    Pane portParam, pane_progress;

    @FXML
    TextField inputPort;

    private final Preferences pref;
    private final ExecutorService bootstrapExecutor = Executors.newSingleThreadExecutor(
            runnable -> {
                Thread thread = new Thread(runnable, "kazisafe-web-login-bootstrap");
                thread.setDaemon(true);
                return thread;
            });

    private ResourceBundle bundle;
    private boolean working;
    private static EntryPointController instance;

    public EntryPointController() {
        pref = Preferences.userNodeForPackage(SyncEngine.class);
        instance = this;
    }

    public static EntryPointController getInstance() {
        return instance;
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        bundle = rb;
        txt_version.setText("Version : " + Constants.APP_VERSION);
        appName.setText("Kazisafe");
        langs.setItems(FXCollections.observableArrayList("Français", "English"));
        selectLanguage(pref.get("lang", "fr"));
        langs.getSelectionModel().selectedItemProperty().addListener(
                (ObservableValue<? extends String> observable,
                        String oldValue,
                        String newValue) -> {
                    if (newValue == null) {
                        return;
                    }
                    switch (newValue) {
                        case "Français" -> applyLanguage("fr");
                        case "English" -> applyLanguage("en");
                        default -> {
                        }
                    }
                });
        setWorking(false, null);
        if (!hasSavedSession()) {
            lbl_status.setText(
                    "Connectez-vous avec votre compte Endeleya pour démarrer Kazisafe.");
        }
    }

    private void selectLanguage(String lang) {
        switch (lang) {
            case "en" -> {
                langs.getSelectionModel().select("English");
                Util.setImageResourceOn(flag_lang, "en.png");
            }
            default -> {
                langs.getSelectionModel().select("Français");
                Util.setImageResourceOn(flag_lang, "fr.png");
            }
        }
    }

    private void applyLanguage(String lang) {
        pref.put("lang", lang);
        Util.setImageResourceOn(flag_lang, lang + ".png");
    }

    /** Bouton unique « Commencer ». */
    @FXML
    public void startWebLogin(ActionEvent event) {
        if (working) {
            return;
        }
        boolean online = Util.isInternetAndBaseApiReachable();
        if (!online && hasSavedSession()) {
            resumeSavedSession(true);
            return;
        }
        if (!online) {
            setWorking(false,
                    "Aucune connexion internet. Connectez-vous une première fois pour activer le mode hors ligne.");
            return;
        }
        setWorking(true, "Ouverture de la page de connexion Endeleya...");
        WebLoginFlow.open(Kazisafex.stagex, new WebLoginFlow.Callback() {
            @Override
            public void onSuccess(WebLoginFlow.Session session) {
                setWorking(true, "Récupération de votre profil et de votre abonnement...");
                bootstrapSession(session);
            }

            @Override
            public void onCancel() {
                setWorking(false, "Connexion annulée. Cliquez sur Commencer pour réessayer.");
            }

            @Override
            public void onError(Throwable error) {
                SyncLogger.getInstance().log(error, "EntryPointController.startWebLogin");
                setWorking(false, "Connexion impossible : "
                        + (error.getMessage() == null ? error.toString() : error.getMessage()));
            }
        });
    }

    private void bootstrapSession(WebLoginFlow.Session session) {
        bootstrapExecutor.submit(() -> {
            try {
                String token = TokenStore.saveFromLogin(session.token());
                if (token == null || token.isBlank()) {
                    throw new IllegalStateException("Jeton de session absent");
                }
                Kazisafe api = KazisafeServiceFactory.createService(token);
                LoginWebResult result = fetchProfile(api, token, session.userJson());
                result.setToken(token);
                persistSessionPreferences(result);
                fetchSubscription(api);
                Platform.runLater(() -> finishLogin(result));
            } catch (Exception ex) {
                SyncLogger.getInstance().log(ex, "EntryPointController.bootstrapSession");
                Platform.runLater(() -> setWorking(false,
                        "Connexion impossible : "
                                + (ex.getMessage() == null ? ex.toString() : ex.getMessage())));
            }
        });
    }

    private LoginWebResult fetchProfile(Kazisafe api, String token, String webUserJson) {
        try {
            Response<LoginWebResult> response = api.getSessionProfile().execute();
            if (response.isSuccessful() && response.body() != null) {
                return response.body();
            }
            SyncLogger.getInstance().log(
                    null,
                    "Profil de session indisponible (HTTP " + response.code()
                            + "), repli sur le cache web",
                    null,
                    null);
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "EntryPointController.fetchProfile");
        }
        return WebSessionMapper.fromWebCache(token, webUserJson);
    }

    private void fetchSubscription(Kazisafe api) {
        try {
            Response<List<data.Abonnement>> response = api.getAbonnements().execute();
            if (response.isSuccessful() && response.body() != null) {
                SubscriptionStore.save(response.body());
            }
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "EntryPointController.fetchSubscription");
        }
    }

    private void persistSessionPreferences(LoginWebResult result) {
        if (result.getEntrepriseId() != null) {
            pref.put("eUid", result.getEntrepriseId());
        }
        if (result.getUserId() != null) {
            pref.put("userid", result.getUserId());
        }
        if (result.getPhone() != null) {
            pref.put("uname", result.getPhone());
        }
        if (result.getRegion() != null) {
            pref.put("region", result.getRegion());
        }
        if (result.getUserContract() != null) {
            pref.put("ucontract", result.getUserContract());
        }
        if (result.getRole() != null && !result.getRole().isBlank()) {
            UserRoleRegistry.saveRole(pref, result.getRole());
        }
        if (result.getNomentreprise() != null) {
            pref.put("operator", (result.getNomUtilisateur() == null ? "" : result.getNomUtilisateur())
                    + " " + (result.getPrenomUtilisateur() == null ? "" : result.getPrenomUtilisateur()));
        }
    }

    private void resumeSavedSession(boolean offline) {
        String token = TokenStore.get();
        if (token == null || token.isBlank() || WebSessionMapper.isExpired(token, 30)) {
            setWorking(false, "Session expirée. Connectez-vous avec votre compte Endeleya.");
            return;
        }
        setWorking(true, offline
                ? "Connexion hors ligne avec la session enregistrée..."
                : "Restauration de votre session...");
        bootstrapExecutor.submit(() -> {
            try {
                Kazisafe api = KazisafeServiceFactory.createService(token);
                LoginWebResult result;
                if (offline) {
                    result = WebSessionMapper.fromSavedSession(token);
                } else {
                    result = fetchProfile(api, token, "{}");
                    if (result.getEntrepriseId() == null) {
                        result = WebSessionMapper.fromSavedSession(token);
                    }
                }
                result.setToken(token);
                persistSessionPreferences(result);
                fetchSubscription(api);
                final LoginWebResult session = result;
                Platform.runLater(() -> finishLogin(session));
            } catch (Exception ex) {
                SyncLogger.getInstance().log(ex, "EntryPointController.resumeSavedSession");
                Platform.runLater(() -> setWorking(false,
                        "Impossible de restaurer la session. Reconnectez-vous."));
            }
        });
    }

    private void finishLogin(LoginWebResult result) {
        Screen screen = Screen.getPrimary();
        double height = screen.getVisualBounds().getHeight();
        double width = screen.getVisualBounds().getWidth();
        if (MainUI.loadMainView(getClass(), "mainuix.fxml", height, width, result)) {
            Kazisafex.stagex.close();
        } else {
            setWorking(false, "Impossible d'ouvrir l'interface principale.");
        }
    }

    private boolean hasSavedSession() {
        String token = TokenStore.get();
        return token != null && !token.isBlank();
    }

    private void setWorking(boolean busy, String message) {
        working = busy;
        if (pane_progress != null) {
            pane_progress.setVisible(busy);
        }
        if (btn_start != null) {
            btn_start.setDisable(busy);
        }
        if (lbl_status != null && message != null) {
            lbl_status.setText(message);
        }
    }

    @FXML
    public void showPortPane(Event event) {
        portParam.setVisible(true);
    }

    @FXML
    public void createPort(Event event) {
        try {
            pref.putInt("default_mysql_port", Integer.parseInt(inputPort.getText()));
            MainUI.notify(null, "Succès", "Port configuré avec succès", 4, "info");
        } catch (Exception ex) {
            SyncLogger.getInstance().log(ex, "EntryPointController.createPort");
            MainUI.notify(null, "Erreur", "Mettez les chiffres uniquement !", 4, "error");
        }
        portParam.setVisible(false);
    }

    @FXML
    private void exit(MouseEvent event) {
        System.exit(0);
    }

    @FXML
    private void onHoverHome(MouseEvent event) {
        if (event.getSource() instanceof ImageView image) {
            MainUI.setShadowEffect(image);
        }
    }

    @FXML
    private void onOutHome(MouseEvent event) {
        if (event.getSource() instanceof ImageView image) {
            MainUI.removeShaddowEffect(image);
        }
    }

    @FXML
    public void gotoEndeleya(Event event) {
        openBrowser("https://www.endeleya.com");
    }

    @FXML
    public void createNewAccount(Event event) {
        openBrowser("https://cloud.kazisafe.com/signup");
    }

    @FXML
    public void recoverPassword(Event event) {
        openBrowser("https://cloud.kazisafe.com/recover-password");
    }

    private void openBrowser(String url) {
        Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "kazisafe-browser");
            thread.setDaemon(true);
            return thread;
        }).execute(() -> {
            try {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(URI.create(url));
                } else {
                    String os = System.getProperty("os.name", "").toLowerCase();
                    Runtime.getRuntime().exec(
                            os.contains("win") ? new String[] { "rundll32", "url.dll,FileProtocolHandler", url }
                                    : os.contains("mac") ? new String[] { "open", url }
                                            : new String[] { "xdg-open", url });
                }
            } catch (IOException ex) {
                SyncLogger.getInstance().log(ex, "EntryPointController.openBrowser");
                Logger.getLogger(EntryPointController.class.getName()).log(Level.SEVERE, null, ex);
            }
        });
    }
}
