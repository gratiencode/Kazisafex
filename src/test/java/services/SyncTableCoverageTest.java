package services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import tools.Tables;

/**
 * Verrouille la couverture client des entités métier synchronisées.
 *
 * <p>Chaque type métier doit exister dans {@link Tables} et être mappé par
 * {@code SyncOutboxService.getEntityClass} (matérialisation downsync). Les
 * types non traités directement en SSE passent par le fallback générique
 * {@code NotificationHandler → createDownsyncRecord}.</p>
 */
class SyncTableCoverageTest {

    private static final Path SYNC_OUTBOX =
            Paths.get("src/main/java/services/SyncOutboxService.java");
    private static final Path NOTIFICATION =
            Paths.get("src/main/java/tools/NotificationHandler.java");

    private static final List<String> BUSINESS_TYPES = List.of(
            "CATEGORY", "PRODUIT", "CLIENT", "FOURNISSEUR", "MESURE",
            "STOCKER", "DESTOCKER", "RECQUISITION", "LIVRAISON", "VENTE",
            "LIGNEVENTE", "DEPENSE", "OPERATION", "COMPTETRESOR",
            "TRAISORERIE", "PRODUCTION", "REPARTIR", "ENTREPOSER",
            "IMPUTER", "DEPOT", "MATIERE", "MATIERESKU", "COMMANDE",
            "INVENTORY", "COMPTER", "RETOURDEPOT", "TAXE", "TAXER",
            "PRESENCE", "PRIXDEVENTE", "IMMOBILISATION", "FACTURE",
            "ARETIRER", "SATISFAIRE", "CLIENTORGANISATION",
            "CLIENTAPPARTENIR", "PERIODE", "RETOURMAGASIN", "COMMANDELIST");

    @Test
    @DisplayName("tous les types métier existent dans l'enum Tables")
    void businessTypesExistInTablesEnum() {
        for (String type : BUSINESS_TYPES) {
            assertDoesNotThrow(() -> Tables.valueOf(type),
                    "Type absent de Tables : " + type);
        }
    }

    @Test
    @DisplayName("tous les types métier sont matérialisables par SyncOutboxService")
    void businessTypesAreMappedForDownsyncMaterialization() throws Exception {
        String source = Files.readString(SYNC_OUTBOX);
        for (String type : BUSINESS_TYPES) {
            assertTrue(source.contains("case " + type + ":"),
                    "SyncOutboxService.getEntityClass ne mappe pas " + type);
        }
    }

    @Test
    @DisplayName("les types sans case SSE passent par le fallback downsync générique")
    void notificationHandlerHasGenericDownsyncFallback() throws Exception {
        String source = Files.readString(NOTIFICATION);
        assertTrue(source.contains("createDownsyncRecord"),
                "NotificationHandler doit enregistrer les types non traités en downsync");
        assertTrue(source.contains("case Tables.IMMOBILISATION"),
                "Immobilisation doit être matérialisée en direct (UI temps réel)");
    }
}
