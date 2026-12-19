package com.endeleya.kazisafex;

import java.net.URL;
import java.util.ResourceBundle;

import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.TextArea;
import javafx.scene.input.MouseEvent;
import javafx.scene.web.WebView;

/**
 * Contrôleur minimal de la fenêtre « Gratien ».
 *
 * <p>Le ancien FXML référençait un contrôleur inexistant et un handler mal
 * orthographié ({@code addAttachemnts}) : l'ouverture de cette fenêtre
 * échouait avant même l'affichage. Le contrôleur ci-dessous rend la fenêtre
 * chargeable et remplace le silence par un message explicite tant que le chat
 * IA n'est pas reconnecté au backend.</p>
 */
public class IassistantController implements Initializable {

    @FXML
    private WebView ia_webvu_chat;
    @FXML
    private TextArea tf_input_msg_ia;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        if (ia_webvu_chat != null) {
            ia_webvu_chat.getEngine().loadContent(
                    "<div style=\"font-family:Arial,sans-serif;color:#12203a;padding:28px\">"
                    + "<h2 style=\"color:#1fa8cf;margin:0 0 12px\">Assistant Gratien</h2>"
                    + "<p>Le chat intelligent est temporairement indisponible dans cette version.</p>"
                    + "<p style=\"color:#72819c;font-size:12px\">"
                    + "Utilisez le menu Aide pour contacter l'assistance.</p></div>",
                    "text/html");
        }
        if (tf_input_msg_ia != null) {
            tf_input_msg_ia.setEditable(false);
            tf_input_msg_ia.setPromptText("Assistant IA indisponible pour le moment");
        }
    }

    @FXML
    private void sendMessage(MouseEvent event) {
        unavailable("Envoi d'un message");
    }

    @FXML
    private void addAttachments(ActionEvent event) {
        unavailable("Ajout d'une pièce jointe");
    }

    @FXML
    private void close(Event event) {
        if (event != null && event.getSource() instanceof Node node) {
            node.getScene().getWindow().hide();
        }
    }

    @FXML
    private void onHoverHome(Event event) {
        if (event != null && event.getSource() instanceof Node node) {
            node.setOpacity(0.75);
        }
    }

    @FXML
    private void onOutHome(Event event) {
        if (event != null && event.getSource() instanceof Node node) {
            node.setOpacity(1.0);
        }
    }

    private static void unavailable(String action) {
        new Alert(Alert.AlertType.INFORMATION,
                action + " : fonctionnalité temporairement indisponible.",
                javafx.scene.control.ButtonType.OK)
                .showAndWait();
    }
}
