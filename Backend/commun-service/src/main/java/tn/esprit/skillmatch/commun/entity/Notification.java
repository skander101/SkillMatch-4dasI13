package tn.esprit.skillmatch.commun.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false, length = 1000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Canal canal;

    @Column(nullable = false)
    private boolean lu;

    @Column(nullable = false)
    private LocalDateTime date;

    @Column(length = 255)
    private String lien;

    @Column(length = 255)
    private String titre;

    @Column
    private Integer count;

    @Column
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
