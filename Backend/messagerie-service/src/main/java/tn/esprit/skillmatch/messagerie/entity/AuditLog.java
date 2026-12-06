package tn.esprit.skillmatch.messagerie.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "audit_messagerie")
public class AuditLog {

    @Id
    private String id;
    @Indexed
    private String conversationId;
    @Indexed
    private String messageId;
    @Indexed
    private String signalementId;
    @Indexed
    private Long acteurId;
    private String acteurNom;
    private String acteurRole;
    private String action;
    private String details;
    @Indexed
    private LocalDateTime dateAction;

    public AuditLog() {}

    public AuditLog(String id, String conversationId, String messageId, String signalementId,
                    Long acteurId, String acteurNom, String acteurRole,
                    String action, String details, LocalDateTime dateAction) {
        this.id = id;
        this.conversationId = conversationId;
        this.messageId = messageId;
        this.signalementId = signalementId;
        this.acteurId = acteurId;
        this.acteurNom = acteurNom;
        this.acteurRole = acteurRole;
        this.action = action;
        this.details = details;
        this.dateAction = dateAction != null ? dateAction : LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }
    public String getSignalementId() { return signalementId; }
    public void setSignalementId(String signalementId) { this.signalementId = signalementId; }
    public Long getActeurId() { return acteurId; }
    public void setActeurId(Long acteurId) { this.acteurId = acteurId; }
    public String getActeurNom() { return acteurNom; }
    public void setActeurNom(String acteurNom) { this.acteurNom = acteurNom; }
    public String getActeurRole() { return acteurRole; }
    public void setActeurRole(String acteurRole) { this.acteurRole = acteurRole; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public LocalDateTime getDateAction() { return dateAction; }
    public void setDateAction(LocalDateTime dateAction) { this.dateAction = dateAction; }
}
