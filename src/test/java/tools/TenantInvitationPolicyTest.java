package tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Contrat du flux d'invitation exposé dans le menu Agents du client JavaFX.
 */
class TenantInvitationPolicyTest {

    @Test
    void platformRolesAreNeverAssignable() {
        List<String> roles = TenantInvitationPolicy.assignableRoles();

        assertTrue(roles.contains("Manager"));
        assertTrue(roles.contains("Saler"));
        assertTrue(roles.contains("Default"));
        assertTrue(roles.contains("Finance_ALL_ACCESS"));
        for (String forbidden : List.of("Administrator", "Freelancer", "Freelance",
                "Supervisor", "Agent", "Worker", "IdentityCompletion")) {
            assertFalse(roles.contains(forbidden));
            assertEquals(null, TenantInvitationPolicy.validateRole(forbidden));
        }
    }

    @Test
    void backendRolesAreMergedWithoutDuplicates() {
        List<String> roles = TenantInvitationPolicy.mergeRoles(
                List.of("Manager", "Administrator", "Saler"));

        assertEquals(1, roles.stream().filter("Manager"::equals).count());
        assertFalse(roles.contains("Administrator"));
        assertTrue(roles.contains("Saler"));
    }

    @Test
    void regionAndValidationMatchWebAndBackendRules() {
        assertEquals("Kinshasa", TenantInvitationPolicy.normalizeRegion(" kinshasa "));
        assertEquals("Nouveau site", TenantInvitationPolicy.normalizeRegion("nouveau site"));
        assertEquals(null, TenantInvitationPolicy.validate(
                "u1", "Manager", "Kinshasa", "invitee@example.com", "boss@example.com"));
        assertTrue(TenantInvitationPolicy.validate(
                "", "Manager", "Kinshasa", "invitee@example.com", "boss@example.com")
                .contains("Sélectionnez"));
        assertTrue(TenantInvitationPolicy.validate(
                "u1", "Administrator", "Kinshasa", "invitee@example.com", "boss@example.com")
                .contains("rôle"));
    }

    @Test
    void permissionIdsAreTrimmedAndDeduplicated() {
        assertEquals(List.of("p1", "p2"),
                TenantInvitationPolicy.permissionIds(List.of(" p1 ", "p2", "p1", "")));
    }

    @Test
    void platformPermissionsAreNotInvitable() {
        assertTrue(TenantInvitationPolicy.isTenantPermission("Voir les ventes"));
        assertFalse(TenantInvitationPolicy.isTenantPermission("PLATFORM_ADMIN"));
        assertFalse(TenantInvitationPolicy.isTenantPermission(" platform_users "));
        assertFalse(TenantInvitationPolicy.isTenantPermission(null));
    }
}
