package tn.esprit.skillmatch.messagerie.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Document conversations dans messagerie_db (MongoDB).
 * Les identifiants des participants sont stockés en liste, triés pour détecter les doublons.
 */
@Document(collection = "conversations")
public class Conversation {

    public enum Type {
        DIRECT, GROUPE
    }

    @Id
    private String id;

    @Indexed
    private List<Long> participantIds = new ArrayList<>();

    /** Ordre d'arrivée des participants dans la conversation. */
    private List<Long> ordreParticipants = new ArrayList<>();

    @Indexed
    private Long candidatUserId;

    private String nomGroupe;

    private String type = Type.DIRECT.name();

    @Indexed
    private LocalDateTime dernierMessageAt;

    private Boolean archivee = false;
    private LocalDateTime dateArchivage;
    private Boolean signalee = false;
    private LocalDateTime dateSignalement;
    private LocalDateTime dateCreation;

    public Conversation() {}

    public Conversation(String id, List<Long> participantIds, Long candidatUserId) {
        this.id = id;
        this.participantIds = participantIds != null ? new ArrayList<>(participantIds) : new ArrayList<>();
        this.ordreParticipants = new ArrayList<>(this.participantIds);
        this.candidatUserId = candidatUserId;
        this.type = Type.DIRECT.name();
        this.dateCreation = LocalDateTime.now();
    }

    public Conversation(String id, List<Long> participantIds, Long candidatUserId,
                        String nomGroupe, Type type) {
        this.id = id;
        this.participantIds = participantIds != null ? new ArrayList<>(participantIds) : new ArrayList<>();
        this.ordreParticipants = new ArrayList<>(this.participantIds);
        this.candidatUserId = candidatUserId;
        this.nomGroupe = nomGroupe;
        this.type = type != null ? type.name() : Type.DIRECT.name();
        this.dateCreation = LocalDateTime.now();
    }

    public boolean estParticipant(Long userId) {
        return participantIds != null && participantIds.contains(userId);
    }

    public boolean estGroupe() {
        return Type.GROUPE.name().equalsIgnoreCase(type)
                || (participantIds != null && participantIds.size() > 2);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public List<Long> getParticipantIds() { return participantIds; }
    public void setParticipantIds(List<Long> participantIds) { this.participantIds = participantIds; }
    public List<Long> getOrdreParticipants() { return ordreParticipants; }
    public void setOrdreParticipants(List<Long> ordreParticipants) { this.ordreParticipants = ordreParticipants; }
    public Long getCandidatUserId() { return candidatUserId; }
    public void setCandidatUserId(Long candidatUserId) { this.candidatUserId = candidatUserId; }
    public String getNomGroupe() { return nomGroupe; }
    public void setNomGroupe(String nomGroupe) { this.nomGroupe = nomGroupe; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public LocalDateTime getDernierMessageAt() { return dernierMessageAt; }
    public void setDernierMessageAt(LocalDateTime dernierMessageAt) { this.dernierMessageAt = dernierMessageAt; }
    public Boolean getArchivee() { return archivee; }
    public void setArchivee(Boolean archivee) { this.archivee = archivee; }
    public LocalDateTime getDateArchivage() { return dateArchivage; }
    public void setDateArchivage(LocalDateTime dateArchivage) { this.dateArchivage = dateArchivage; }
    public Boolean getSignalee() { return signalee; }
    public void setSignalee(Boolean signalee) { this.signalee = signalee; }
    public LocalDateTime getDateSignalement() { return dateSignalement; }
    public void setDateSignalement(LocalDateTime dateSignalement) { this.dateSignalement = dateSignalement; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
