package tn.esprit.skillmatch.messagerie.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Document messages dans messagerie_db (MongoDB).
 */
@Document(collection = "messages")
@CompoundIndex(name = "msg_conv_date", def = "{'conversationId': 1, 'date': 1}")
public class Message {

    public static final String TYPE_TEXTE = "texte";
    public static final String TYPE_SYSTEME = "systeme";
    public static final String TYPE_FICHIER = "fichier";

    @Id
    private String id;

    private String contenu;
    private String type = TYPE_TEXTE;
    private LocalDateTime date;
    private Boolean lu = false;

    @Indexed
    private String conversationId;

    @Indexed
    private Long senderId;

    private String fichierNom;
    private String fichierUrl;
    private Long fichierTaille;
    private Boolean signalee = false;
    private Boolean masque = false;

    public Message() {}

    public Message(String id, String contenu, LocalDateTime date, String conversationId, Long senderId) {
        this(id, contenu, TYPE_TEXTE, date, false, conversationId, senderId, null, null, null);
    }

    public Message(String id, String contenu, String type, LocalDateTime date, Boolean lu,
                   String conversationId, Long senderId,
                   String fichierNom, String fichierUrl, Long fichierTaille) {
        this.id = id;
        this.contenu = contenu;
        this.type = normalizeType(type);
        this.date = date;
        this.lu = lu != null ? lu : false;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.fichierNom = fichierNom;
        this.fichierUrl = fichierUrl;
        this.fichierTaille = fichierTaille;
    }

    public static String normalizeType(String rawType) {
        if (rawType == null || rawType.isBlank()) return TYPE_TEXTE;
        String lower = rawType.trim().toLowerCase();
        if (TYPE_SYSTEME.equals(lower) || "système".equals(lower)) return TYPE_SYSTEME;
        if (TYPE_FICHIER.equals(lower)) return TYPE_FICHIER;
        return TYPE_TEXTE;
    }

    public boolean estSysteme() { return TYPE_SYSTEME.equalsIgnoreCase(type); }
    public void marquerCommeLu() { this.lu = true; }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }
    public String getType() { return type; }
    public void setType(String type) { this.type = normalizeType(type); }
    public LocalDateTime getDate() { return date; }
    public void setDate(LocalDateTime date) { this.date = date; }
    public Boolean getLu() { return lu; }
    public void setLu(Boolean lu) { this.lu = lu; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public Long getSenderId() { return senderId; }
    public void setSenderId(Long senderId) { this.senderId = senderId; }
    public String getFichierNom() { return fichierNom; }
    public void setFichierNom(String fichierNom) { this.fichierNom = fichierNom; }
    public String getFichierUrl() { return fichierUrl; }
    public void setFichierUrl(String fichierUrl) { this.fichierUrl = fichierUrl; }
    public Long getFichierTaille() { return fichierTaille; }
    public void setFichierTaille(Long fichierTaille) { this.fichierTaille = fichierTaille; }
    public Boolean getSignalee() { return signalee; }
    public void setSignalee(Boolean signalee) { this.signalee = signalee; }
    public Boolean getMasque() { return masque; }
    public void setMasque(Boolean masque) { this.masque = masque; }
}
