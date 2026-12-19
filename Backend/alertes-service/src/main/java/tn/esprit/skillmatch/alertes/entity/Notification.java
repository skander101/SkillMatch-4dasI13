package tn.esprit.skillmatch.alertes.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "notifications")
@CompoundIndex(name = "notif_user_lu_date", def = "{'userId': 1, 'lu': 1, 'date': -1}")
@TypeAlias("tn.esprit.skillmatch.commun.entity.Notification")
public class Notification {

    @Id
    private Long id;

    @Indexed
    private Long userId;

    private String type;

    private String message;

    private Canal canal;

    private boolean lu;

    private LocalDateTime date;

    private String lien;

    private String titre;

    private Integer count;

    private Long avatarUserId;

    public Notification() {
    }

    public Notification(Long userId, String type, String message, Canal canal, boolean lu, LocalDateTime date) {
        this(userId, type, message, canal, lu, date, null);
    }

    public Notification(Long userId, String type, String message, Canal canal, boolean lu, LocalDateTime date, String lien) {
        this.userId = userId;
        this.type = type;
        this.message = message;
        this.canal = canal;
        this.lu = lu;
        this.date = date;
        this.lien = lien;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Canal getCanal() {
        return canal;
    }

    public void setCanal(Canal canal) {
        this.canal = canal;
    }

    public boolean isLu() {
        return lu;
    }

    public void setLu(boolean lu) {
        this.lu = lu;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public String getLien() {
        return lien;
    }

    public void setLien(String lien) {
        this.lien = lien;
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public Integer getCount() {
        return count;
    }

    public void setCount(Integer count) {
        this.count = count;
    }

    public Long getAvatarUserId() {
        return avatarUserId;
    }

    public void setAvatarUserId(Long avatarUserId) {
        this.avatarUserId = avatarUserId;
    }
}
