package data.network.dto;

import java.util.List;

/** Payload envoyé à POST /v1/tenant-invitations. */
public class TenantInvitationRequest {
    public String invitedUserId;
    public String invitedEmail;
    public String inviterEmail;
    public String roleName;
    public String privilege;
    public String region;
    public List<String> permissionIds;
    public String message;

    public String getInvitedUserId() { return invitedUserId; }
    public String getInvitedEmail() { return invitedEmail; }
    public String getInviterEmail() { return inviterEmail; }
    public String getRoleName() { return roleName; }
    public String getPrivilege() { return privilege; }
    public String getRegion() { return region; }
    public List<String> getPermissionIds() { return permissionIds; }
    public String getMessage() { return message; }
}
