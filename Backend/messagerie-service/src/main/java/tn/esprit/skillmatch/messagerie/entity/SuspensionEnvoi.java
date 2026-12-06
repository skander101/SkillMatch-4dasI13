package tn.esprit.skillmatch.messagerie.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "suspensions_envoi")
public class SuspensionEnvoi {

    @Id
    private String id;
    @Indexed
    private Long userId;
    @Indexed
    private String conversationId;
    @Indexed
    private Boolean active = true;
    private String motif;
    private Long adminId;
    private LocalDateTime dateDebut;
    private LocalDateTime dateFin;

    public SuspensionEnvoi() {}

    public SuspensionEnvoi(String id, Long userId, String conversationId, String motif, Long adminId, LocalDateTime dateDebut) {
        this.id = id;
        this.userId = userId;
        this.conversationId = conversationId;
        this.active = true;
        this.motif = motif;
        this.adminId = adminId;
        this.dateDebut = dateDebut != null ? dateDebut : LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
    public Long getAdminId() { return adminId; }
    public void setAdminId(Long adminId) { this.adminId = adminId; }
    public LocalDateTime getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDateTime dateDebut) { this.dateDebut = dateDebut; }
    public LocalDateTime getDateFin() { return dateFin; }
    public void setDateFin(LocalDateTime dateFin) { this.dateFin = dateFin; }
}
