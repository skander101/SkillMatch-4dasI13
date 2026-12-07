package tn.esprit.skillmatch.profils.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.profils.event.EventEnvelope;
import tn.esprit.skillmatch.profils.service.ProfilService;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "messaging.enabled", havingValue = "true")
public class TestPassedConsumer {

    private final ProfilService profilService;
    private final ProfileUpdatedPublisher publisher;
    private final Set<String> evenementsTraites = ConcurrentHashMap.newKeySet();

    public TestPassedConsumer(ProfilService profilService, ProfileUpdatedPublisher publisher) {
        this.profilService = profilService;
        this.publisher = publisher;
    }

    @RabbitListener(queues = "${messaging.queue}")
    public void consommer(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.eventId() == null
                || !evenementsTraites.add(envelope.eventId())) {
            return;
        }
        Map<String, Object> raw = envelope.data();
        if (raw == null) {
            return;
        }
        Object userId = raw.get("userId");
        Object badge = raw.get("badge");
        if (userId instanceof Number number && badge instanceof String value && !value.isBlank()) {
            try {
                profilService.ajouterBadge(number.longValue(), value);
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
                    return;
                }
                throw exception;
            }
            publisher.publier(number.longValue());
        }
    }
}
