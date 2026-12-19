package data.network.dto;

/** Réponse d'un invité (utilisé si le client doit répondre sans navigateur). */
public class TenantInvitationRespondRequest {
    public String token;
    public boolean accept;

    public TenantInvitationRespondRequest() {
    }

    public TenantInvitationRespondRequest(String token, boolean accept) {
        this.token = token;
        this.accept = accept;
    }

    public String getToken() { return token; }
    public boolean isAccept() { return accept; }
}
