package tn.esprit.skillmatch.alertes.dto;

import tn.esprit.skillmatch.alertes.entity.Canal;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        Long userId,
        String type,
        String message,
        Canal canal,
        boolean lu,
        LocalDateTime date,
        String lien,
        String titre,
        Integer count,
        Long avatarUserId
) {
}
