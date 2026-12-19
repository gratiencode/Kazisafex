package data.network.dto;

/** Réponse de création d'invitation (contient le lien une seule fois). */
public class TenantInvitationResponse {
    public String uid;
    public String invitationUrl;
    public String expiresAt;
    public String status;
    public boolean emailSent;

    public String getUid() { return uid; }
    public String getInvitationUrl() { return invitationUrl; }
    public String getExpiresAt() { return expiresAt; }
    public String getStatus() { return status; }
    public boolean isEmailSent() { return emailSent; }
}
