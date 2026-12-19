package tn.esprit.skillmatch.alertes.dto;

import java.time.Instant;

public record AdminEventResponse(
        String eventId,
        String type,
        String source,
        Long recipientId,
        String summary,
        Instant timestamp,
        String result
) {
}
