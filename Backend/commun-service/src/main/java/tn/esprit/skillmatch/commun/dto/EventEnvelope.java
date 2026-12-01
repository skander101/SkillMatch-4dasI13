package tn.esprit.skillmatch.commun.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EventEnvelope(
        String eventId,
        String type,
        String occurredAt,
        String source,
        Map<String, Object> data
) {
}
