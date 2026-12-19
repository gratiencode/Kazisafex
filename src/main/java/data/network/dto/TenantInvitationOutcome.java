package data.network.dto;

/** Résultat d'une réponse (acceptation / refus) à une invitation. */
public class TenantInvitationOutcome {
    public String status;
    public String engagerUid;
    public String message;

    public String getStatus() { return status; }
    public String getEngagerUid() { return engagerUid; }
    public String getMessage() { return message; }
}
