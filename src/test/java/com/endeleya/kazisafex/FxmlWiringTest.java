package com.endeleya.kazisafex;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Gardefou UX : chaque FXML doit être chargeable et chaque action déclarée
 * doit pointer vers une méthode réellement présente dans son contrôleur.
 *
 * <p>Ce test évite les écrans qui s'ouvrent sur une exception FXML ou les
 * boutons silencieux provoqués par une faute de frappe dans un handler.</p>
 */
class FxmlWiringTest {

    private static final Path GUIS = Paths.get("src/main/resources/guis");
    private static final Path JAVA = Paths.get("src/main/java");
    private static final Pattern CONTROLLER =
            Pattern.compile("fx:controller=\"([^\"]+)\"");
    private static final Pattern HANDLER =
            Pattern.compile("\\bon[A-Za-z]+=\"#([A-Za-z_$][\\w$]*)\"");

    @Test
    @DisplayName("tous les handlers FXML existent dans leur contrôleur")
    void everyFxmlHandlerHasAMethod() throws Exception {
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.list(GUIS)) {
            for (Path fxml : files.filter(p -> p.toString().endsWith(".fxml")).sorted().toList()) {
                String source = Files.readString(fxml);
                Matcher controllerMatch = CONTROLLER.matcher(source);
                if (!controllerMatch.find()) {
                    continue;
                }
                Path controller = JAVA.resolve(controllerMatch.group(1).replace('.', '/') + ".java");
                if (!Files.isRegularFile(controller)) {
                    problems.add(fxml.getFileName() + " → contrôleur absent : " + controller);
                    continue;
                }
                String controllerSource = Files.readString(controller);
                Matcher handlers = HANDLER.matcher(source);
                while (handlers.find()) {
                    String method = handlers.group(1);
                    if (!Pattern.compile("\\b" + Pattern.quote(method) + "\\s*\\(")
                            .matcher(controllerSource).find()) {
                        problems.add(fxml.getFileName() + " → handler absent : " + method);
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
