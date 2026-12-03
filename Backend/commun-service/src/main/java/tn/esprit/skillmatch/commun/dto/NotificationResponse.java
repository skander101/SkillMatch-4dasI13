package tn.esprit.skillmatch.commun.dto;

import tn.esprit.skillmatch.commun.entity.Canal;

import java.time.LocalDateTime;

public record NotificationResponse(
        String id,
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
