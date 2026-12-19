package data.network.dto;

/** Ressource REST affichée dans le récapitulatif d'une invitation. */
public class TenantInvitationPermission {
    public String uid;
    public String name;
    public String tableName;

    public String getUid() { return uid; }
    public String getName() { return name; }
    public String getTableName() { return tableName; }
}
