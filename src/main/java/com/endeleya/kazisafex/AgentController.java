package com.endeleya.kazisafex;

import data.Affecter;
import java.net.URL;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;

import data.Employee;
import data.Entreprise;
import data.Permission;
import data.User;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import tools.Constants;
import tools.MainUI;
import tools.SyncEngine;
import tools.SyncLogger;
import data.helpers.Role;
import data.network.Kazisafe;
import delegates.PermissionDelegate;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.beans.binding.Bindings;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.AnchorPane;
import tools.DataCache;
import tools.DataId;
import data.Presence;
import delegates.PresenceDelegate;
import services.utils.RegionRegistry;
import tools.Util;
import javafx.scene.control.DatePicker;
import data.FingerprintMapping;
import data.network.dto.TenantInvitationRequest;
import data.network.dto.TenantInvitationResponse;
import data.network.dto.TenantInvitationView;
import delegates.FingerprintMappingDelegate;
import tools.FingerprintScanner;
import tools.TenantInvitationPolicy;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

/**
 * kazisafe.endeleya.core FXML Controller class
 *
 * @author eroot
 */
public class AgentController implements Initializable {

    public static AgentController getInstance() {
        return instance;
    }

    /**
     * Rebind agent tables/lists after the cached page is reattached.
     */
    public void onCachedPageShown() {
        // No longer needed — views are rebuilt fresh each time.
    }

    @FXML
    private TextField tf_nom;
    @FXML
    private TextField tf_prenom;
    @FXML
    private ComboBox<String> cbx_region_affect, cbx_roles_agents;
    @FXML
    private TextField tf_search_field_cloud;
    @FXML
    private TableView<Employee> tbl_hired_agents;
    @FXML
    private TableColumn<Employee, String> col_date;
    @FXML
    private TableColumn<Employee, String> col_nom;
    @FXML
    private TableColumn<Employee, String> col_prenom;
    @FXML
    private TableColumn<Employee, String> col_phone;
    @FXML
    private TableColumn<Employee, String> col_poste;
    @FXML
    private TableColumn<Employee, String> col_region;
    @FXML
    private ListView<User> list_agent_from_cloud;
    @FXML
    private Label txt_phone_agent;
    @FXML
    Pane pane_progress;
    @FXML
    ImageView reafect;
    ResourceBundle bundle;

    Preferences pref;
    Kazisafe kazisafe;
    Entreprise entrepise;
    ObservableList<User> users;
    ObservableList<Employee> employes;
    ObservableList<String> regions;
    String euid;

    User choosenU;
    Employee choosenE;
    data.Role choosenR;

    private static AgentController instance;
    @FXML
    private Label txt_nom_prenom;
    @FXML
    private Label txt_role_attrib;
    @FXML
    private Label txt_region;
    @FXML
    private Label txt_nb_permissions;
    @FXML
    private ListView<Permission> lst_features;
    @FXML
    private ListView<Permission> lst_allowed_features;

    ObservableList<Permission> notallowed, allowed;
    @FXML
    private TabPane tabpn_collaboperm;
    @FXML
    private Tab tab_collabo;
    @FXML
    private Tab tab_permission;

    private Set<Permission> currentUserPermissions;
    @FXML
    private TextField tf_descr_role;
    @FXML
    private AnchorPane anchpn_newrole;
    private boolean enrollmentMode = false;

    @FXML
    private DatePicker dpk_debut_presence;
    @FXML
    private DatePicker dpk_fin_presence;
    @FXML
    private TableView<Presence> tbl_presence;
    @FXML
    private TableColumn<Presence, String> col_pres_date;
    @FXML
    private TableColumn<Presence, String> col_pres_agent;
    @FXML
    private TableColumn<Presence, String> col_pres_type;
    @FXML
    private TableColumn<Presence, String> col_pres_region;

    ObservableList<Presence> presences;

    // ---------------- Invitation d'un utilisateur dans le tenant ----------------
    @FXML
    private TextField tf_invite_search;
    @FXML
    private TextField tf_invite_email;
    @FXML
    private TextField tf_inviter_email;
    @FXML
    private TextField tf_invite_perm_search;
    @FXML
    private TextArea ta_invite_message;
    @FXML
    private Label lbl_invite_selection;
    @FXML
    private Label lbl_invite_error;
    @FXML
    private Label lbl_invite_perm_count;
    @FXML
    private ComboBox<String> cbx_invite_role;
    @FXML
    private ComboBox<String> cbx_invite_region;
    @FXML
    private ListView<User> lst_invite_users;
    @FXML
    private ListView<Permission> lst_invite_permissions;
    @FXML
    private Button btn_send_invitation;
    @FXML
    private TableView<TenantInvitationView> tbl_invitations;
    @FXML
    private TableColumn<TenantInvitationView, String> col_inv_email;
    @FXML
    private TableColumn<TenantInvitationView, String> col_inv_role;
    @FXML
    private TableColumn<TenantInvitationView, String> col_inv_region;
    @FXML
    private TableColumn<TenantInvitationView, String> col_inv_status;
    @FXML
    private TableColumn<TenantInvitationView, String> col_inv_expiry;

    private ObservableList<User> inviteUsers;
    private ObservableList<Permission> invitePermissions;
    private ObservableList<TenantInvitationView> invitations;
    private User invitedUser;
    private final Set<String> selectedInvitePermissionIds = new java.util.LinkedHashSet<>();
    private boolean invitationLoading;

    public AgentController() {
        instance = this;
    }

    Permission choosenPermission;// choosenperm

    public void init(Entreprise entr, Kazisafe kazisafe) {
        this.entrepise = entr;
        this.kazisafe = kazisafe;
        currentUserPermissions = new HashSet();
        loadFingerprintMappings();
        startFingerprintScanner();
        users = FXCollections.observableArrayList();
        employes = FXCollections.observableArrayList();
        notallowed = FXCollections.observableArrayList();
        allowed = FXCollections.observableArrayList();
        regions = FXCollections.observableArrayList();
        regions = FXCollections.observableArrayList();
        presences = FXCollections.observableArrayList();
        inviteUsers = FXCollections.observableArrayList();
        invitePermissions = FXCollections.observableArrayList();
        invitations = FXCollections.observableArrayList();
        list_agent_from_cloud.setItems(users);
        list_agent_from_cloud.setPlaceholder(new Label("Aucun utilisateur trouvé."));
        tbl_hired_agents.setItems(employes);
        tbl_hired_agents.setPlaceholder(new Label("Aucun collaborateur dans cette entreprise."));
        cbx_region_affect.setItems(regions);
        tbl_presence.setItems(presences);
        tbl_presence.setPlaceholder(new Label("Aucune présence enregistrée sur cette période."));
        lst_features.setItems(notallowed);
        lst_features.setPlaceholder(new Label("Aucune ressource disponible."));
        lst_allowed_features.setItems(allowed);
        lst_allowed_features.setPlaceholder(new Label("Aucune ressource accordée."));
        cbx_roles_agents.setItems(FXCollections.observableArrayList(
                bundle.getString("cbx.fondator"),
                bundle.getString("cbx.manager"),
                bundle.getString("cbx.finance"),
                bundle.getString("cbx.magazin"),
                bundle.getString("cbx.vendor"),
                bundle.getString("cbx.magazinall"),
                bundle.getString("cbx.cashall"),
                bundle.getString("cbx.vendorall"),
                bundle.getString("cbx.managerall")));
        lst_features.setCellFactory((ListView<Permission> param) -> new ListCell<Permission>() {
            private ImageView imageView = new ImageView();

            @Override
            protected void updateItem(Permission item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(item.getPermissionname());
                    imageView.setFitHeight(12);
                    imageView.setFitWidth(12);
                    imageView.setPreserveRatio(true);
                    imageView.setImage(
                            new Image(AgentController.class.getResourceAsStream("/icons/lock-padlock.png")));
                    setGraphic(imageView);
                }
            }

        });
        lst_allowed_features.setCellFactory((ListView<Permission> param) -> new ListCell<Permission>() {
            private ImageView imageView = new ImageView();

            @Override
            protected void updateItem(Permission item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(item.getPermissionname());
                    imageView.setFitHeight(12);
                    imageView.setFitWidth(12);
                    imageView.setPreserveRatio(true);
                    imageView.setImage(
                            new Image(AgentController.class.getResourceAsStream("/icons/unlock-padlock.png")));
                    setGraphic(imageView);
                }
            }

        });

        list_agent_from_cloud.setCellFactory((ListView<User> param) -> new ListCell<User>() {
            private ImageView imageView = new ImageView();

            @Override
            protected void updateItem(User item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(item.getPrenom() + ", " + item.getNom() + " " + item.getPhone());
                    imageView.setFitHeight(30);
                    imageView.setFitWidth(30);
                    imageView.setPreserveRatio(true);
                    imageView.setImage(
                            new Image(AgentController.class.getResourceAsStream("/icons/cloud_agent.png")));
                    setGraphic(imageView);
                }
            }

        });
        list_agent_from_cloud.getSelectionModel().selectedItemProperty()
                .addListener((ObservableValue<? extends User> observable, User oldValue, User newValue) -> {
                    if (newValue != null) {
                        choosenU = newValue;
                        tf_nom.setText(choosenU.getNom());
                        tf_prenom.setText(choosenU.getPrenom());
                        txt_phone_agent.setText(choosenU.getPhone());
                    }
                });
        RegionRegistry.loadAndSync(pref, kazisafe, regions);
        RegionRegistry.bindSavedRegion(pref, cbx_region_affect, regions);
        initInvitationUi();
        refreshAgent(entr.getUid());
        refreshRoles();
        loadPresences();
        Tooltip.install(reafect, new Tooltip(bundle.getString("txt.changeaffectag")));
        txt_nb_permissions.textProperty().bind(Bindings
                .size(lst_allowed_features.getItems()).asString("%d Permissions"));
        lst_features.getSelectionModel().selectedItemProperty().addListener(new ChangeListener<Permission>() {
            @Override
            public void changed(ObservableValue<? extends Permission> ov, Permission t, Permission t1) {
                if (t1 != null) {
                    choosenPermission = t1;
                }
            }
        });
        lst_allowed_features.getSelectionModel().selectedItemProperty().addListener(new ChangeListener<Permission>() {
            @Override
            public void changed(ObservableValue<? extends Permission> ov, Permission t, Permission t1) {
                if (t1 != null) {
                    choosenPermission = t1;
                }
            }
        });

    }

    // -------------------------------------------------------------------------
    // Invitation d'un membre dans le tenant (menu Agents, onglet Invitation)
    // -------------------------------------------------------------------------

    private void initInvitationUi() {
        lst_invite_users.setItems(inviteUsers);
        lst_invite_users.setPlaceholder(new Label("Recherchez un utilisateur pour l'inviter."));
        lst_invite_users.setCellFactory((ListView<User> param) -> new ListCell<User>() {
            @Override
            protected void updateItem(User item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                String name = ((item.getPrenom() == null ? "" : item.getPrenom()) + " "
                        + (item.getNom() == null ? "" : item.getNom())).trim();
                setText(name.isEmpty() ? item.getUid() : name + " · " + item.getPhone());
                setGraphic(null);
            }
        });
        lst_invite_users.getSelectionModel().selectedItemProperty().addListener(
                (ObservableValue<? extends User> obs, User oldValue, User newValue) -> {
                    if (newValue == null) {
                        return;
                    }
                    invitedUser = newValue;
                    String name = ((newValue.getPrenom() == null ? "" : newValue.getPrenom()) + " "
                            + (newValue.getNom() == null ? "" : newValue.getNom())).trim();
                    lbl_invite_selection.setText(name.isEmpty() ? newValue.getUid() : name);
                    if (tf_invite_email.getText() == null || tf_invite_email.getText().isBlank()) {
                        tf_invite_email.setText(newValue.getEmail() == null ? "" : newValue.getEmail());
                    }
                    setInviteError("");
                });

        lst_invite_permissions.setItems(invitePermissions);
        lst_invite_permissions.setPlaceholder(new Label("Aucune ressource REST disponible."));
        lst_invite_permissions.setCellFactory((ListView<Permission> param) -> new ListCell<Permission>() {
            private final CheckBox check = new CheckBox();

            @Override
            protected void updateItem(Permission item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                check.setText(permissionDisplayName(item));
                check.setOnAction(null);
                check.setSelected(selectedInvitePermissionIds.contains(item.getUid()));
                check.setOnAction(event -> {
                    if (check.isSelected()) {
                        selectedInvitePermissionIds.add(item.getUid());
                    } else {
                        selectedInvitePermissionIds.remove(item.getUid());
                    }
                    updateInvitePermissionCount();
                });
                setGraphic(check);
            }
        });
        tf_invite_perm_search.textProperty().addListener((obs, oldValue, newValue) -> filterInvitationPermissions());

        tbl_invitations.setItems(invitations);
        tbl_invitations.setPlaceholder(new Label("Aucune invitation envoyée pour le moment."));
        col_inv_email.setCellValueFactory(cell -> new SimpleStringProperty(
                String.valueOf(cell.getValue().invitedEmail == null ? "" : cell.getValue().invitedEmail)));
        col_inv_role.setCellValueFactory(cell -> new SimpleStringProperty(
                String.valueOf(cell.getValue().roleName == null ? "" : cell.getValue().roleName)));
        col_inv_region.setCellValueFactory(cell -> new SimpleStringProperty(
                String.valueOf(cell.getValue().region == null ? "" : cell.getValue().region)));
        col_inv_status.setCellValueFactory(cell -> new SimpleStringProperty(
                String.valueOf(cell.getValue().status == null ? "" : cell.getValue().status)));
        col_inv_status.setCellFactory(column -> new TableCell<TenantInvitationView, String>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                setText(empty || status == null ? null : status);
                setStyle(empty || status == null ? "" : invitationStatusStyle(status));
            }
        });
        col_inv_expiry.setCellValueFactory(cell -> new SimpleStringProperty(formatInvitationExpiry(cell.getValue().expiresAt)));

        cbx_invite_region.setItems(regions);
        Tooltip.install(cbx_invite_region,
                new Tooltip("Choisissez une région connue ou saisissez-en une nouvelle."));
        Tooltip.install(cbx_invite_role,
                new Tooltip("Les rôles plateforme (Administrator, Agent, Supervisor…) ne sont pas invitables."));
        Tooltip.install(tf_invite_search,
                new Tooltip("Recherche parmi les comptes Kazisafe existants (3 caractères minimum)."));
        Tooltip.install(tf_invite_email, new Tooltip("Adresse à laquelle le lien d'acceptation sera envoyé."));
        Tooltip.install(tf_inviter_email, new Tooltip("Votre adresse professionnelle, affichée à l'invité."));
        Tooltip.install(tf_invite_perm_search, new Tooltip("Filtre les ressources REST par nom ou par table."));
        String savedInviterEmail = pref.get("email", pref.get("useremail", pref.get("inviterEmail", "")));
        if (savedInviterEmail != null && !savedInviterEmail.isBlank()) {
            tf_inviter_email.setText(savedInviterEmail);
        }
        loadInvitableRoles();
        loadInvitationPermissions();
        refreshInvitations();
    }

    private void loadInvitableRoles() {
        // Valeurs locales immédiatement disponibles, puis alignement sur l'enum backend.
        Platform.runLater(() -> {
            List<String> local = TenantInvitationPolicy.mergeRoles(null);
            cbx_invite_role.setItems(FXCollections.observableArrayList(local));
            int managerIndex = local.indexOf("Manager");
            cbx_invite_role.getSelectionModel().select(managerIndex >= 0 ? managerIndex : 0);
        });
        kazisafe.getInvitableRoles().enqueue(new retrofit2.Callback<List<String>>() {
            @Override
            public void onResponse(retrofit2.Call<List<String>> call, retrofit2.Response<List<String>> rspns) {
                if (!rspns.isSuccessful() || rspns.body() == null || rspns.body().isEmpty()) {
                    return;
                }
                List<String> roles = TenantInvitationPolicy.mergeRoles(rspns.body());
                Platform.runLater(() -> {
                    String current = cbx_invite_role.getValue();
                    cbx_invite_role.setItems(FXCollections.observableArrayList(roles));
                    int index = roles.indexOf(current);
                    cbx_invite_role.getSelectionModel().select(index >= 0 ? index : 0);
                });
            }

            @Override
            public void onFailure(retrofit2.Call<List<String>> call, Throwable thrwbl) {
                SyncLogger.getInstance().log(thrwbl, "AgentController.loadInvitableRoles");
            }
        });
    }

    private void loadInvitationPermissions() {
        kazisafe.loadPermissions().enqueue(new retrofit2.Callback<List<Permission>>() {
            @Override
            public void onResponse(retrofit2.Call<List<Permission>> call, retrofit2.Response<List<Permission>> rspns) {
                if (!rspns.isSuccessful() || rspns.body() == null) {
                    return;
                }
                Platform.runLater(() -> {
                    List<Permission> tenantPermissions = new ArrayList<>();
                    for (Permission permission : rspns.body()) {
                        if (TenantInvitationPolicy.isTenantPermission(permission.getPermissionname())) {
                            tenantPermissions.add(permission);
                        }
                    }
                    invitePermissions.setAll(tenantPermissions);
                    filterInvitationPermissions();
                });
            }

            @Override
            public void onFailure(retrofit2.Call<List<Permission>> call, Throwable thrwbl) {
                SyncLogger.getInstance().log(thrwbl, "AgentController.loadInvitationPermissions");
            }
        });
    }

    private void filterInvitationPermissions() {
        String query = tf_invite_perm_search.getText() == null ? "" : tf_invite_perm_search.getText().trim();
        if (query.isEmpty()) {
            lst_invite_permissions.setItems(invitePermissions);
            return;
        }
        String lower = query.toLowerCase(java.util.Locale.ROOT);
        ObservableList<Permission> filtered = FXCollections.observableArrayList();
        for (Permission permission : invitePermissions) {
            String label = permissionDisplayName(permission).toLowerCase(java.util.Locale.ROOT);
            if (label.contains(lower) || String.valueOf(permission.getUid()).toLowerCase(java.util.Locale.ROOT).contains(lower)) {
                filtered.add(permission);
            }
        }
        lst_invite_permissions.setItems(filtered);
    }

    private static String permissionDisplayName(Permission permission) {
        String name = permission.getPermissionname() == null ? "" : permission.getPermissionname();
        String table = permission.getTablename() == null ? "" : permission.getTablename();
        return table.isEmpty() ? name : name + " · " + table;
    }

    private void updateInvitePermissionCount() {
        int count = selectedInvitePermissionIds.size();
        lbl_invite_perm_count.setText(count + " ressource" + (count > 1 ? "s" : "") + " sélectionnée" + (count > 1 ? "s" : ""));
    }

    private static String formatInvitationExpiry(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            return LocalDateTime.ofInstant(Instant.parse(value), ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT));
        } catch (RuntimeException ex) {
            return value;
        }
    }

    private static String invitationStatusStyle(String status) {
        if (status == null) {
            return "";
        }
        return switch (status.toUpperCase(java.util.Locale.ROOT)) {
            case "ACCEPTED" -> "-fx-text-fill: #047857; -fx-font-weight: bold;";
            case "REFUSED", "CANCELLED" -> "-fx-text-fill: #b91c1c; -fx-font-weight: bold;";
            case "EXPIRED" -> "-fx-text-fill: #64748b;";
            default -> "-fx-text-fill: #b45309; -fx-font-weight: bold;";
        };
    }

    @FXML
    private void searchInvitationUser(ActionEvent event) {
        String term = tf_invite_search.getText() == null ? "" : tf_invite_search.getText().trim();
        if (term.length() < 3) {
            setInviteError("Saisissez au moins 3 caractères pour rechercher un utilisateur.");
            return;
        }
        setInviteError("");
        setProgressVisible(true);
        kazisafe.searchUser(term).enqueue(new retrofit2.Callback<List<User>>() {
            @Override
            public void onResponse(retrofit2.Call<List<User>> call, retrofit2.Response<List<User>> rspns) {
                Platform.runLater(() -> {
                    setProgressVisible(false);
                    if (!rspns.isSuccessful() || rspns.body() == null) {
                        setInviteError("La recherche d'utilisateurs a échoué.");
                        return;
                    }
                    inviteUsers.setAll(rspns.body());
                    if (rspns.body().isEmpty()) {
                        setInviteError("Aucun utilisateur trouvé pour cette recherche.");
                    }
                });
            }

            @Override
            public void onFailure(retrofit2.Call<List<User>> call, Throwable thrwbl) {
                Platform.runLater(() -> {
                    setProgressVisible(false);
                    setInviteError("La recherche d'utilisateurs a échoué : " + thrwbl.getMessage());
                });
            }
        });
    }

    @FXML
    private void sendInvitation(ActionEvent event) {
        if (invitationLoading) {
            return;
        }
        String userId = invitedUser == null ? null : invitedUser.getUid();
        String roleName = cbx_invite_role.getValue();
        String region = cbx_invite_region.getValue();
        String invited = tf_invite_email.getText();
        String inviter = tf_inviter_email.getText();
        String validation = TenantInvitationPolicy.validate(userId, roleName, region, invited, inviter);
        if (validation != null) {
            setInviteError(validation);
            return;
        }

        TenantInvitationRequest request = new TenantInvitationRequest();
        request.invitedUserId = userId;
        request.invitedEmail = invited.trim();
        request.inviterEmail = inviter.trim();
        request.roleName = TenantInvitationPolicy.validateRole(roleName);
        request.privilege = request.roleName;
        request.region = TenantInvitationPolicy.normalizeRegion(region);
        request.permissionIds = TenantInvitationPolicy.permissionIds(selectedInvitePermissionIds);
        request.message = ta_invite_message.getText() == null ? "" : ta_invite_message.getText().trim();

        setInvitationLoading(true);
        setInviteError("");
        kazisafe.sendTenantInvitation(request).enqueue(new retrofit2.Callback<TenantInvitationResponse>() {
            @Override
            public void onResponse(retrofit2.Call<TenantInvitationResponse> call,
                    retrofit2.Response<TenantInvitationResponse> rspns) {
                Platform.runLater(() -> {
                    setInvitationLoading(false);
                    if (!rspns.isSuccessful() || rspns.body() == null) {
                        setInviteError(errorMessage(rspns, "Impossible d'envoyer l'invitation."));
                        return;
                    }
                    showInvitationSent(rspns.body());
                    clearInvitationForm();
                    refreshInvitations();
                });
            }

            @Override
            public void onFailure(retrofit2.Call<TenantInvitationResponse> call, Throwable thrwbl) {
                Platform.runLater(() -> {
                    setInvitationLoading(false);
                    setInviteError("Impossible d'envoyer l'invitation : " + thrwbl.getMessage());
                });
            }
        });
    }

    private static final Pattern API_MESSAGE =
            Pattern.compile("\"message\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private String errorMessage(retrofit2.Response<?> response, String fallback) {
        if (response.errorBody() == null) {
            return fallback;
        }
        try {
            String body = response.errorBody().string();
            if (body == null || body.isBlank()) {
                return fallback;
            }
            Matcher matcher = API_MESSAGE.matcher(body);
            if (matcher.find()) {
                return matcher.group(1)
                        .replace("\\\"", "\"")
                        .replace("\\n", " ")
                        .replace("\\\\", "\\");
            }
            return body.length() > 200 ? body.substring(0, 200) : body;
        } catch (java.io.IOException ex) {
            SyncLogger.getInstance().log(ex, "AgentController.errorMessage");
        }
        return fallback;
    }

    private void showInvitationSent(TenantInvitationResponse response) {
        ButtonType copyLink = new ButtonType("Copier le lien");
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Invitation envoyée");
        alert.setHeaderText(null);
        alert.setContentText("L'invitation a été créée pour " + tf_invite_email.getText()
                + (response.emailSent ? " et le mail a été envoyé."
                        : " mais le mail n'a pas pu être envoyé : transmettez le lien manuellement.")
                + "\n\n" + response.invitationUrl);
        alert.getButtonTypes().setAll(copyLink, ButtonType.OK);
        alert.showAndWait().ifPresent(choice -> {
            if (choice == copyLink && response.invitationUrl != null) {
                ClipboardContent content = new ClipboardContent();
                content.putString(response.invitationUrl);
                Clipboard.getSystemClipboard().setContent(content);
            }
        });
    }

    private void clearInvitationForm() {
        invitedUser = null;
        inviteUsers.clear();
        selectedInvitePermissionIds.clear();
        tf_invite_search.clear();
        tf_invite_email.clear();
        ta_invite_message.clear();
        lbl_invite_selection.setText("Aucun utilisateur sélectionné");
        updateInvitePermissionCount();
        lst_invite_permissions.setItems(invitePermissions);
        lst_invite_permissions.refresh();
        setInviteError("");
    }

    private void setInviteError(String message) {
        lbl_invite_error.setText(message == null ? "" : message);
    }

    private void setInvitationLoading(boolean loading) {
        invitationLoading = loading;
        btn_send_invitation.setDisable(loading);
        btn_send_invitation.setText(loading ? "Envoi en cours…" : "Envoyer l'invitation");
        setProgressVisible(loading);
    }

    /**
     * L'overlay de progression est déclaré avant le TabPane dans le FXML :
     * sans {@code toFront()} il reste derrière les onglets et devient invisible.
     */
    private void setProgressVisible(boolean visible) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> setProgressVisible(visible));
            return;
        }
        pane_progress.setVisible(visible);
        if (visible) {
            pane_progress.toFront();
        }
    }

    @FXML
    private void refreshInvitations(ActionEvent event) {
        refreshInvitations();
    }

    private void refreshInvitations() {
        kazisafe.listTenantInvitations().enqueue(new retrofit2.Callback<List<TenantInvitationView>>() {
            @Override
            public void onResponse(retrofit2.Call<List<TenantInvitationView>> call,
                    retrofit2.Response<List<TenantInvitationView>> rspns) {
                if (!rspns.isSuccessful() || rspns.body() == null) {
                    Platform.runLater(() -> setInviteError(
                            errorMessage(rspns, "Impossible de charger les invitations.")));
                    return;
                }
                Platform.runLater(() -> {
                    invitations.setAll(rspns.body());
                    setInviteError("");
                });
            }

            @Override
            public void onFailure(retrofit2.Call<List<TenantInvitationView>> call, Throwable thrwbl) {
                SyncLogger.getInstance().log(thrwbl, "AgentController.refreshInvitations");
                Platform.runLater(() -> setInviteError(
                        "Impossible de charger les invitations : " + thrwbl.getMessage()));
            }
        });
    }

    private void addAllPerms() {
        allowed.addAll(notallowed);
        notallowed.clear();
    }

    private void addPerm() {
        if (choosenPermission != null) {

            try {
                String roleName = resolveSelectedRoleName();

                Response<Affecter> exec = kazisafe.createAffecter(
                        choosenPermission.getUid(),
                        roleName,
                        choosenE.getRegion(),
                        choosenE.getEngagementId()).execute();
                if (exec.isSuccessful()) {
                    System.out.println("permission " + choosenPermission + " accordee");
                }

                if (exec.code() == 409) {
                    String value = exec.errorBody().string();
                    MainUI.notify(null, "", value, 5, "error");
                }
            } catch (IOException ex) {
                SyncLogger.getInstance().log(ex, "AgentController.addPerm");
                Logger.getLogger(AgentController.class.getName()).log(Level.SEVERE, null, ex);
            }

            allowed.addAll(choosenPermission);
            notallowed.removeAll(choosenPermission);
            lst_features.getSelectionModel().clearSelection();

        } else {
            MainUI.notify(null, "", "Choisissez un utilisateur avec un role valide!", 4, "info");
        }

    }

    private void removeAllPerms() {
        notallowed.addAll(allowed);
        allowed.clear();
    }

    private void removePerm() {
        if (choosenPermission != null) {
            try {
                System.out.println("preparing - " + choosenPermission.getUid() + " *-* " + choosenE.getEngagementId());
                Response<String> exec = kazisafe
                        .changePermission(choosenPermission.getUid(), choosenE.getEngagementId()).execute();
                System.out.println("Info - " + exec.code());
                if (exec.isSuccessful()) {
                    System.out.println("permission supprimee " + exec.body());
                }
            } catch (IOException ex) {
                SyncLogger.getInstance().log(ex, "AgentController.removePerm");
                Logger.getLogger(AgentController.class.getName()).log(Level.SEVERE, null, ex);
            }
            notallowed.addAll(choosenPermission);
            allowed.removeAll(choosenPermission);
        }
    }

    public void refreshAgent(String entr) {
        setProgressVisible(true);
        kazisafe.findEmployees(entr)
                .enqueue(new Callback<List<Employee>>() {
                    @Override
                    public void onResponse(Call<List<Employee>> call, Response<List<Employee>> rspns) {
                        setProgressVisible(false);
                        System.out.println("Response cloud " + rspns.code());
                        if (rspns.isSuccessful()) {
                            List<Employee> empl = rspns.body();
                            employes.setAll(empl);
                        }
                    }

                    @Override
                    public void onFailure(Call<List<Employee>> call, Throwable thrwbl) {
                        setProgressVisible(false);
                        MainUI.notify(null, bundle.getString("error"), bundle.getString("notfinish"), 3, "error");
                    }
                });

    }

    @FXML
    public void refreshAgents(Event e) {
        refreshAgent(this.entrepise.getUid());
        refreshRoles();

    }

    @FXML
    public void searchuser(Event e) {
        if (tf_search_field_cloud.getText().isEmpty()) {
            return;
        }
        setProgressVisible(true);
        kazisafe.searchUser(tf_search_field_cloud.getText()).enqueue(new Callback<List<User>>() {
            @Override
            public void onResponse(Call<List<User>> call, Response<List<User>> rspns) {
                setProgressVisible(false);
                System.out.println("search response " + rspns.code());
                if (rspns.isSuccessful()) {
                    List<User> usez = rspns.body();
                    MainUI.notify(null, "Info", usez.size() + " " + bundle.getString("itemfound"), 3, "info");
                    Platform.runLater(new Runnable() {
                        @Override
                        public void run() {
                            users.setAll(usez);
                        }
                    });

                }
            }

            @Override
            public void onFailure(Call<List<User>> call, Throwable thrwbl) {
                setProgressVisible(false);
                System.err.println("error " + thrwbl.getMessage());
            }
        });
    }

    public void configTable() {
        col_date.setCellValueFactory((TableColumn.CellDataFeatures<Employee, String> param) -> {
            LocalDate de = param.getValue().getEngagementDate();
            return new SimpleStringProperty(de == null ? "" : de.toString());
        });
        col_nom.setCellValueFactory((TableColumn.CellDataFeatures<Employee, String> param) -> {
            return new SimpleStringProperty(param.getValue().getNom());
        });
        col_prenom.setCellValueFactory((TableColumn.CellDataFeatures<Employee, String> param) -> {
            return new SimpleStringProperty(param.getValue().getPrenom());
        });
        col_phone.setCellValueFactory((TableColumn.CellDataFeatures<Employee, String> param) -> {
            return new SimpleStringProperty(param.getValue().getPhone());
        });
        col_poste.setCellValueFactory((TableColumn.CellDataFeatures<Employee, String> param) -> {
            return new SimpleStringProperty(param.getValue().getPoste());
        });
        col_region.setCellValueFactory((TableColumn.CellDataFeatures<Employee, String> param) -> {
            return new SimpleStringProperty(param.getValue().getRegion());
        });
        tbl_hired_agents.getSelectionModel().selectedItemProperty().addListener(new ChangeListener<Employee>() {
            @Override
            public void changed(ObservableValue<? extends Employee> observable, Employee oldValue, Employee newValue) {
                if (newValue != null) {
                    choosenE = newValue;
                    Platform.runLater(new Runnable() {
                        @Override
                        public void run() {
                            tf_nom.setText(choosenE.getNom());
                            tf_prenom.setText(choosenE.getPrenom());
                            txt_phone_agent.setText(choosenE.getPhone());
                            cbx_region_affect.setValue(choosenE.getRegion());
                            selectRoleByName(choosenE.getPoste());
                        }
                    });

                }
            }
        });

        ContextMenu cmenu = new ContextMenu();
        MenuItem menuitem = new MenuItem("Revoquer cet agent");
        MenuItem menuitemperm = new MenuItem("Gerer les permissions");
        cmenu.getItems().add(menuitem);
        cmenu.getItems().add(menuitemperm);
        menuitem.setOnAction((ActionEvent event) -> {
            if (choosenE != null) {
                Alert alertdlg = new Alert(Alert.AlertType.CONFIRMATION,
                        "Voulez vous vraiment revoquer " + choosenE.getPrenom() + " " + choosenE.getNom() + " ?",
                        ButtonType.YES, ButtonType.CANCEL);
                alertdlg.setTitle("Attention!");
                alertdlg.setHeaderText(null);

                Optional<ButtonType> showAndWait = alertdlg.showAndWait();
                if (showAndWait.get() == ButtonType.YES) {
                    MainUI.notify(null, "Info", "Révocation de l'agent en cours...", 3, "info");
                    String cuser = pref.get("userid", entrepise.getUid());
                    String roleName = resolveSelectedRoleName();
                    kazisafe.affectAgent(cuser, choosenE.getUserId(),
                            entrepise.getUid(), roleName,
                            "true", cbx_region_affect.getValue(), cbx_roles_agents.getValue(),
                            "Fired", LocalDateTime.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                            .enqueue(new Callback<Employee>() {
                                @Override
                                public void onResponse(Call<Employee> call, Response<Employee> rspns) {
                                    if (rspns.isSuccessful()) {
                                        Employee fc = rspns.body();
                                        MainUI.notify(null, "Info",
                                                fc.getPrenom() + " " + fc.getNom() + " révoqué avec succès", 4, "info");
                                        employes.remove(choosenE);
                                    }
                                }

                                @Override
                                public void onFailure(Call<Employee> call, Throwable thrwbl) {

                                }
                            });
                }
            }
        });
        menuitemperm.setOnAction((ActionEvent event) -> {
            if (choosenE != null) {
                txt_nom_prenom.setText(choosenE.getPrenom() + " " + choosenE.getNom());
                txt_region.setText(choosenE.getRegion());
                txt_role_attrib.setText(choosenE.getPoste());
                tabpn_collaboperm.getSelectionModel().select(tab_permission);
                getNamedRole(choosenE.getPoste());
                allowed.clear();
                loadThisAgentPerms(choosenE.getEngagementId());

            }
        });
        tbl_hired_agents.setContextMenu(cmenu);
    }

    private void getNamedRole(String nom) {
        kazisafe.getRoleWithName(nom)
                .enqueue(new Callback<data.Role>() {
                    @Override
                    public void onResponse(Call<data.Role> call, Response<data.Role> rspns) {
                        System.out.println("role with name " + rspns.code());
                        if (rspns.isSuccessful()) {
                            choosenR = rspns.body();
                        } else {
                            data.Role role = new data.Role(DataId.generate());
                            role.setRolename(getRole(getRoleIndex(choosenE.getPoste())) == null ? nom
                                    : getRole(getRoleIndex(choosenE.getPoste())).name());
                            kazisafe.createRole(role).enqueue(new Callback<data.Role>() {
                                @Override
                                public void onResponse(Call<data.Role> call, Response<data.Role> rspns) {
                                    System.out.println("New rolenamed " + rspns.code());
                                    if (rspns.isSuccessful()) {
                                        choosenR = rspns.body();
                                    }
                                }

                                @Override
                                public void onFailure(Call<data.Role> call, Throwable thrwbl) {
                                    thrwbl.printStackTrace();
                                }
                            });

                        }
                    }

                    @Override
                    public void onFailure(Call<data.Role> call, Throwable thrwbl) {
                        throw new UnsupportedOperationException("Not supported yet."); // Generated from
                                                                                       // nbfs://nbhost/SystemFileSystem/Templates/Classes/Code/GeneratedMethodBody
                    }
                });
    }

    private void loadThisAgentPerms(String engagementId) {
        kazisafe.loadAgentPermission(engagementId).enqueue(new Callback<List<Permission>>() {
            @Override
            public void onResponse(Call<List<Permission>> call, Response<List<Permission>> rspns) {
                setProgressVisible(false);
                System.out.println("search response " + rspns.code());
                if (rspns.isSuccessful()) {
                    List<Permission> perms = rspns.body();
                    if (perms != null) {
                        currentUserPermissions.clear();
                        Platform.runLater(() -> {
                            perms.forEach((t) -> {
                                if (!allowed.contains(t)) {
                                    allowed.add(t);
                                    currentUserPermissions.add(t);
                                }
                            });
                        });
                    }
                    PermissionDelegate.renewPermissions(perms);
                }
            }

            @Override
            public void onFailure(Call<List<Permission>> call, Throwable thrwbl) {
                setProgressVisible(false);
                System.err.println("error in perms : " + thrwbl.getMessage());
            }
        });
        loadAvailablePerms();
    }

    public void loadAvailablePerms() {
        kazisafe.loadPermissions().enqueue(new Callback<List<Permission>>() {
            @Override
            public void onResponse(Call<List<Permission>> call, Response<List<Permission>> rspns) {
                setProgressVisible(false);
                System.out.println("search response " + rspns.code());
                if (rspns.isSuccessful()) {
                    List<Permission> perms = rspns.body();
                    if (perms != null) {
                        perms.forEach((t) -> {
                            if (!notallowed.contains(t)) {
                                notallowed.add(t);
                            }
                        });
                    }

                }
            }

            @Override
            public void onFailure(Call<List<Permission>> call, Throwable thrwbl) {
                setProgressVisible(false);
                System.err.println("error in perms : " + thrwbl.getMessage());
            }
        });
    }

    @FXML
    public void reaffect() {
        if (choosenE != null) {
            Alert alertdlg = new Alert(Alert.AlertType.CONFIRMATION, "Voulez vous vraiment changer l'affectation de "
                    + choosenE.getPrenom() + " " + choosenE.getNom() + " ?", ButtonType.YES, ButtonType.CANCEL);
            alertdlg.setTitle("Attention!");
            alertdlg.setHeaderText(null);
            Optional<ButtonType> showAndWait = alertdlg.showAndWait();
            if (showAndWait.get() == ButtonType.YES) {
                MainUI.notify(null, "Info", "Réaffectation de l'agent en cours...", 3, "info");
                String cuser = pref.get("userid", entrepise.getUid());
                String roleName = resolveSelectedRoleName();
                kazisafe.affectAgent(cuser, choosenE.getUserId(),
                        entrepise.getUid(), roleName,
                        "false", cbx_region_affect.getValue(), cbx_roles_agents.getValue(),
                        "Reafectation", LocalDateTime.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                        .enqueue(new Callback<Employee>() {
                            @Override
                            public void onResponse(Call<Employee> call, Response<Employee> rspns) {
                                if (rspns.isSuccessful()) {
                                    Employee fc = rspns.body();
                                    MainUI.notify(null, "Info", "L'affectation de " + fc.getPrenom() + " " + fc.getNom()
                                            + " a été changée avec succès", 4, "info");
                                    employes.remove(choosenE);
                                    refreshAgent(entrepise.getUid());
                                }
                            }

                            @Override
                            public void onFailure(Call<Employee> call, Throwable thrwbl) {
                                // To change body of generated methods, choose Tools | Templates.
                            }
                        });
            }
        } else {
            MainUI.notify(null, "Erreur", "Selectionner un agent puis reessayer ", 4, "error");
        }
    }

    @FXML
    public void hireAgent(Event e) {
        if (tf_nom.getText().isEmpty() || tf_prenom.getText().isEmpty() || cbx_region_affect.getValue().isEmpty()
                || cbx_roles_agents.getValue().isEmpty()) {
            MainUI.notify(null, "Erreur", "Completez tous les champs puis reessayer", 4, "error");
            return;
        }
        MainUI.notify(null, "Info", "Création d'agent en cours...", 3, "info");
        String cuser = pref.get("userid", entrepise.getUid());
        String roleName = resolveSelectedRoleName();
        kazisafe.affectAgent(cuser,
                choosenU.getUid(),
                this.entrepise.getUid(),
                roleName,
                "false", cbx_region_affect.getValue(), cbx_roles_agents.getValue(),
                choosenU.getPrenom(), LocalDateTime.now().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                .enqueue(new Callback<Employee>() {
                    @Override
                    public void onResponse(Call<Employee> call, Response<Employee> rspns) {
                        System.err.println("agent save " + rspns.message());
                        if (rspns.isSuccessful()) {
                            Employee e = rspns.body();
                            employes.add(e);
                            MainUI.notify(null, "Info", "Utilisateur engagé avec succès", 4, "info");
                        }
                    }

                    @Override
                    public void onFailure(Call<Employee> call, Throwable thrwbl) {

                    }
                });

    }

    private Role getRole(int index) {
        switch (index) {
            case 0:
                return Role.Trader;
            case 1:
                return Role.Manager;
            case 2:
                return Role.Finance;
            case 3:
                return Role.Magazinner;
            case 4:
                return Role.Saler;
            case 7:
                return Role.Saler_ALL_ACCESS;
            case 6:
                return Role.Finance_ALL_ACCESS;
            case 5:
                return Role.Magazinner_ALL_ACCESS;
            case 8:
                return Role.Manager_ALL_ACCESS;
            default:
                return null;
        }
    }

    private int getRoleIndex(String role) {
        return cbx_roles_agents.getItems().indexOf(role);
    }

    private String resolveSelectedRoleName() {
        int selectedIndex = cbx_roles_agents.getSelectionModel().getSelectedIndex();
        Role selectedRole = getRole(selectedIndex);
        if (selectedRole != null) {
            return selectedRole.name();
        }
        String selectedValue = cbx_roles_agents.getValue();
        if (selectedValue == null) {
            return null;
        }
        try {
            return Role.valueOf(selectedValue).name();
        } catch (IllegalArgumentException ex) {
            SyncLogger.getInstance().log(ex, "AgentController.resolveSelectedRoleName");
            int displayIndex = cbx_roles_agents.getItems().indexOf(selectedValue);
            Role displayRole = getRole(displayIndex);
            return displayRole != null ? displayRole.name() : selectedValue;
        }
    }

    private void selectRoleByName(String roleName) {
        if (roleName == null) {
            return;
        }
        try {
            Role roleEnum = Role.valueOf(roleName);
            int index;
            switch (roleEnum) {
                case Trader:
                    index = 0;
                    break;
                case Manager:
                    index = 1;
                    break;
                case Finance:
                    index = 2;
                    break;
                case Magazinner:
                    index = 3;
                    break;
                case Saler:
                    index = 4;
                    break;
                case Magazinner_ALL_ACCESS:
                    index = 5;
                    break;
                case Finance_ALL_ACCESS:
                    index = 6;
                    break;
                case Saler_ALL_ACCESS:
                    index = 7;
                    break;
                case Manager_ALL_ACCESS:
                    index = 8;
                    break;
                default:
                    index = -1;
            }
            if (index >= 0) {
                cbx_roles_agents.getSelectionModel().select(index);
                return;
            }
        } catch (IllegalArgumentException ex) {
            SyncLogger.getInstance().log(ex, "AgentController.selectRoleByName");
            // fall through to display-label matching
        }
        int displayIndex = cbx_roles_agents.getItems().indexOf(roleName);
        if (displayIndex >= 0) {
            cbx_roles_agents.getSelectionModel().select(displayIndex);
        } else {
            cbx_roles_agents.setValue(roleName);
        }
    }

    @FXML
    private void onHoverHome(MouseEvent event) {
        ImageView img = (ImageView) event.getSource();
        MainUI.setShadowEffect(img);
    }

    @FXML
    private void onOutHome(MouseEvent event) {
        ImageView img = (ImageView) event.getSource();
        MainUI.removeShaddowEffect(img);
    }

    public void search(String query) {
        if (query == null) {
            refreshAgent(this.entrepise.getUid());
            return;
        }
        ObservableList<Employee> rst = FXCollections.observableArrayList();
        for (Employee emp : employes) {
            String oc = emp.getNom() + " " + emp.getPhone() + " " + emp.getPoste() + " " + emp.getPrenom() + ""
                    + " " + emp.getRegion() + " " + (emp.getEngagementDate() != null ? emp.getEngagementDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "");
            if (oc.toUpperCase().contains(query.toUpperCase())) {
                rst.add(emp);
            }

        }
        tbl_hired_agents.setItems(rst);
    }

    /**
     * Initializes the controller class.
     *
     * @param url
     * @param rb
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        bundle = rb;
        pref = Preferences.userNodeForPackage(SyncEngine.class);
        euid = pref.get("eUid", "");
        configTable();
        configPresenceTable();
        dpk_debut_presence.setValue(LocalDate.now().minusDays(7));
        dpk_fin_presence.setValue(LocalDate.now());
    }

    private void configPresenceTable() {
        col_pres_date.setCellValueFactory(param -> new SimpleStringProperty(
                param.getValue().getTimestamp() != null ? param.getValue().getTimestamp().toString() : ""));
        col_pres_agent.setCellValueFactory(param -> new SimpleStringProperty(
                param.getValue().getAgentNom() + " " + param.getValue().getAgentPrenom()));
        col_pres_type.setCellValueFactory(param -> new SimpleStringProperty(param.getValue().getTypePresence()));
        col_pres_region.setCellValueFactory(param -> new SimpleStringProperty(param.getValue().getRegion()));
    }

    private void loadPresences() {
        List<Presence> cached = DataCache.getOrLoad("presences", PresenceDelegate::findPresences);
        if (cached != null) {
            presences.setAll(cached);
        }
    }

    @FXML
    private void filterPresence(ActionEvent event) {
        if (dpk_debut_presence.getValue() != null && dpk_fin_presence.getValue() != null) {
            LocalDateTime start = dpk_debut_presence.getValue().atStartOfDay();
            LocalDateTime end = dpk_fin_presence.getValue().atTime(23, 59, 59);
            presences.setAll(PresenceDelegate.findPresencesByPeriod(start, end));
        }
    }

    @FXML
    private void exportPresenceToExcel(ActionEvent event) {
        if (!presences.isEmpty()) {
            Util.exportXlsAttendance(presences, entrepise.getNomEntreprise());
        } else {
            MainUI.notify(null, "Info", "Aucune donnée à exporter", 3, "info");
        }
    }

    @FXML
    private void simulateFingerprintScan(ActionEvent event) {
        if (choosenE != null) {
            String hash = UUID.randomUUID().toString();
            handleScan(hash);
        } else {
            MainUI.notify(null, "Attention", "Veuillez sélectionner un agent dans la liste des collaborateurs", 4,
                    "warning");
        }
    }

    private void startFingerprintScanner() {
        FingerprintScanner.getInstance().startListening(this::handleScan);
    }

    private void loadFingerprintMappings() {
        DataCache.getOrLoad("fingerprintMappings", FingerprintMappingDelegate::findAll);
    }

    private void handleScan(String hash) {
        Platform.runLater(() -> {
            if (enrollmentMode) {
                if (choosenE != null) {
                    FingerprintMapping mapping = new FingerprintMapping(choosenE.getUserId(), hash);
                    mapping.setRegion(choosenE.getRegion());
                    mapping.setEntreprise(entrepise.getUid());

                    if (FingerprintMappingDelegate.isExists(choosenE.getUserId())) {
                        FingerprintMappingDelegate.updateMapping(mapping);
                    } else {
                        FingerprintMappingDelegate.createMapping(mapping);
                    }

                    choosenE.setFingerprintHash(hash);
                    MainUI.notify(null, "Info", "Empreinte enregistrée pour " + choosenE.getNom(), 4, "info");
                    enrollmentMode = false;
                }
            } else {
                FingerprintMapping mapping = FingerprintMappingDelegate.findByHash(hash);
                if (mapping != null) {
                    Employee emp = findAgentById(mapping.getAgentId());
                    if (emp != null) {
                        recordPresence(emp, hash);
                    } else {
                        // If not in memory, try to find in DB or just use mapping info
                        // But recordPresence needs Employee for names
                        // We can create a dummy employee from mapping if needed
                        MainUI.notify(null, "Attention", "Agent non trouvé dans la liste actuelle", 4, "warning");
                    }
                } else {
                    MainUI.notify(null, "Attention", "Empreinte inconnue", 4, "warning");
                }
            }
        });
    }

    private Employee findAgentById(String id) {
        for (Employee e : employes) {
            if (id.equals(e.getUserId())) {
                return e;
            }
        }
        return null;
    }

    private Employee findAgentByHash(String hash) {
        FingerprintMapping mapping = FingerprintMappingDelegate.findByHash(hash);
        if (mapping != null) {
            return findAgentById(mapping.getAgentId());
        }
        return null;
    }

    private void recordPresence(Employee emp, String hash) {
        Presence p = new Presence();
        p.setAgentId(emp.getUserId());
        p.setAgentNom(emp.getNom());
        p.setAgentPrenom(emp.getPrenom());
        p.setEntreprise(entrepise.getUid());
        p.setRegion(emp.getRegion());
        p.setTimestamp(LocalDateTime.now());
        p.setFingerprintHash(hash);

        List<Presence> last = PresenceDelegate.findPresencesByAgent(emp.getUserId());
        if (last != null && !last.isEmpty() && "CHECK_IN".equals(last.get(last.size() - 1).getTypePresence())) {
            p.setTypePresence("CHECK_OUT");
        } else {
            p.setTypePresence("CHECK_IN");
        }

        PresenceDelegate.savePresence(p);
        presences.add(0, p);
        MainUI.notify(null, "Succès",
                "Empreinte scannée pour " + p.getAgentNom() + " (" + p.getTypePresence() + ")", 4, "info");
    }

    @FXML
    private void enrollFingerprint(ActionEvent event) {
        if (choosenE != null) {
            enrollmentMode = true;
            MainUI.notify(null, "Info", "Veuillez scanner l'empreinte pour " + choosenE.getNom(), 5, "info");
        } else {
            MainUI.notify(null, "Attention", "Veuillez sélectionner un agent", 4, "warning");
        }
    }

    @FXML
    private void savePermissions(ActionEvent event) {

    }

    @FXML
    public void closeFloatingPane(Event evt) {
        Node n = (Node) evt.getSource();
        Parent p = n.getParent();
        p.setVisible(false);
    }

    @FXML
    private void addAllPermissions(ActionEvent event) {
        addAllPerms();
        loadThisAgentPerms(choosenE.getEngagementId());
    }

    @FXML
    private void addPermission(ActionEvent event) {
        addPerm();
        loadThisAgentPerms(choosenE.getEngagementId());
    }

    @FXML
    private void removePermission(ActionEvent event) {
        removePerm();
    }

    @FXML
    private void removeAllPermissions(ActionEvent event) {
        removeAllPerms();
        // loadThisAgentPerms(choosenE.getEngagementId());
    }

    public Set<Permission> getCurrentUserPermissions() {
        return currentUserPermissions;
    }

    @FXML
    private void createRole(ActionEvent event) {
        if (!tf_descr_role.getText().isEmpty()) {
            data.Role role = new data.Role(DataId.generate());
            role.setRolename(tf_descr_role.getText());
            kazisafe.createRole(role).enqueue(new Callback<data.Role>() {
                @Override
                public void onResponse(Call<data.Role> call, Response<data.Role> rspns) {
                    if (rspns.isSuccessful()) {
                        data.Role r = rspns.body();
                        cbx_roles_agents.getItems()
                                .add(r.getRolename());
                        MainUI.notify(null, "", "Role cree avec succes", 5, "info");
                    }
                }

                @Override
                public void onFailure(Call<data.Role> call, Throwable thrwbl) {
                    thrwbl.printStackTrace();
                }
            });
        } else {
            MainUI.notify(null, "", "Veuillez preciser la desrciption", 5, "error");
        }
    }

    @FXML
    private void showRolePane(ActionEvent event) {
        anchpn_newrole.setVisible(true);
    }

    private void refreshRoles() {
        kazisafe.getRoles().enqueue(new Callback<List<data.Role>>() {
            @Override
            public void onResponse(Call<List<data.Role>> call, Response<List<data.Role>> rspns) {
                System.out.println("Reponse role " + rspns.code());
                if (rspns.isSuccessful()) {
                    List<data.Role> rls = rspns.body();
                    for (data.Role rl : rls) {
                        cbx_roles_agents.getItems()
                                .add(rl.getRolename());
                    }
                }
            }

            @Override
            public void onFailure(Call<List<data.Role>> call, Throwable thrwbl) {
                throw new UnsupportedOperationException("Not supported yet."); // Generated from
                                                                               // nbfs://nbhost/SystemFileSystem/Templates/Classes/Code/GeneratedMethodBody
            }
        });
        loadAvailablePerms();
    }

}
