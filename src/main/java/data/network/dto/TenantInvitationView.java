package data.network.dto;

import java.util.List;

/** Vue lisible d'une invitation (jamais le hash du token). */
public class TenantInvitationView {
    public String uid;
    public String tenantName;
    public String invitedEmail;
    public String inviterEmail;
    public String roleName;
    public String region;
    public List<TenantInvitationPermission> permissions;
    public String message;
    public String status;
    public String expiresAt;

    public String getUid() { return uid; }
    public String getTenantName() { return tenantName; }
    public String getInvitedEmail() { return invitedEmail; }
    public String getInviterEmail() { return inviterEmail; }
    public String getRoleName() { return roleName; }
    public String getRegion() { return region; }
    public List<TenantInvitationPermission> getPermissions() { return permissions; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }
    public String getExpiresAt() { return expiresAt; }
}
