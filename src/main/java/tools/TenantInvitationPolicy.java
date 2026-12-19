package tools;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Règles pures du flux d'invitation, alignées sur le backend et le front web.
 *
 * <p>Les rôles plateforme (Administrator, Freelance/Freelancer, Supervisor,
 * Agent, Worker) ne sont jamais proposés dans le menu Agents : ils sont
 * attribués par le back-office Endeleya, pas par un admin de tenant.</p>
 */
public final class TenantInvitationPolicy {

    private static final Set<String> FORBIDDEN_ROLES = Set.of(
            "administrator", "freelancer", "freelance", "supervisor", "agent", "worker",
            "identitycompletion");

    /**
     * Miroir des rôles invitables du backend. L'enum locale du client ne
     * contient pas {@code Default}, mais le backend le considère comme un rôle
     * de tenant légitime : la liste est donc explicitement alignée sur
     * {@code TenantInvitationPolicy.assignableRoles()} côté serveur.
     */
    private static final List<String> ASSIGNABLE_ROLES = List.of(
            "Saler", "Finance", "Magazinner", "Manager", "Trader", "Default",
            "Finance_ALL_ACCESS", "Magazinner_ALL_ACCESS", "Manager_ALL_ACCESS",
            "Saler_ALL_ACCESS", "ALL_ACCESS");

    private TenantInvitationPolicy() {
    }

    /** Rôles proposables dans une invitation de tenant. */
    public static List<String> assignableRoles() {
        return new ArrayList<>(ASSIGNABLE_ROLES);
    }

    public static boolean isForbiddenRole(String roleName) {
        if (roleName == null || roleName.isBlank()) {
            return true;
        }
        return FORBIDDEN_ROLES.contains(roleName.trim().toLowerCase(Locale.ROOT));
    }

    public static String validateRole(String roleName) {
        if (roleName == null || roleName.isBlank() || isForbiddenRole(roleName)) {
            return null;
        }
        String candidate = roleName.trim();
        for (String role : ASSIGNABLE_ROLES) {
            if (role.equalsIgnoreCase(candidate)) {
                return role;
            }
        }
        return null;
    }

    /** Fusionne les rôles backend avec l'enum locale, sans doublon ni rôle interdit. */
    public static List<String> mergeRoles(List<String> backendRoles) {
        LinkedHashSet<String> roles = new LinkedHashSet<>();
        for (String role : assignableRoles()) {
            roles.add(role);
        }
        if (backendRoles != null) {
            for (String role : backendRoles) {
                String validated = validateRole(role);
                if (validated != null) {
                    roles.add(validated);
                }
            }
        }
        return new ArrayList<>(roles);
    }

    public static String normalizeRegion(String region) {
        if (region == null) {
            return "";
        }
        String value = region.trim();
        if (value.isEmpty()) {
            return "";
        }
        return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1);
    }

    public static boolean isEmail(String value) {
        if (value == null) {
            return false;
        }
        String email = value.trim();
        int at = email.indexOf('@');
        return at > 0 && at < email.length() - 1 && email.indexOf('.', at) > at + 1;
    }

    /**
     * Les permissions dont le nom commence par {@code PLATFORM} appartiennent
     * au back-office Endeleya : elles ne doivent pas être proposées dans une
     * invitation de tenant (le backend les rejette de toute façon).
     */
    public static boolean isTenantPermission(String permissionName) {
        if (permissionName == null || permissionName.isBlank()) {
            return false;
        }
        String name = permissionName.trim().toUpperCase(java.util.Locale.ROOT);
        return !name.startsWith("PLATFORM");
    }

    public static List<String> permissionIds(java.util.Collection<String> ids) {
        if (ids == null) {
            return List.of();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String id : ids) {
            if (id == null) {
                continue;
            }
            String value = id.trim();
            if (!value.isEmpty()) {
                unique.add(value);
            }
        }
        return new ArrayList<>(unique);
    }

    /** Première erreur de validation bloquante, ou {@code null} si tout est valide. */
    public static String validate(String userId, String roleName, String region,
            String invitedEmail, String inviterEmail) {
        if (userId == null || userId.isBlank()) {
            return "Sélectionnez l'utilisateur à inviter dans la liste.";
        }
        if (validateRole(roleName) == null) {
            return "Choisissez un rôle invitable (les rôles plateforme sont exclus).";
        }
        if (region == null || region.isBlank()) {
            return "Renseignez la région — vous pouvez saisir une nouvelle valeur.";
        }
        if (!isEmail(invitedEmail)) {
            return "L'adresse e-mail de l'invité est invalide.";
        }
        if (!isEmail(inviterEmail)) {
            return "Renseignez votre adresse e-mail professionnelle.";
        }
        return null;
    }
}
