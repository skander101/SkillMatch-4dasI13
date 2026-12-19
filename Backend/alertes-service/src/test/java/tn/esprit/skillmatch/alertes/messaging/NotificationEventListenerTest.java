package tn.esprit.skillmatch.alertes.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import tn.esprit.skillmatch.alertes.dto.EventEnvelope;
import tn.esprit.skillmatch.alertes.entity.Notification;
import tn.esprit.skillmatch.alertes.repository.mongo.NotificationRepository;
import tn.esprit.skillmatch.alertes.repository.mongo.ProcessedEventRepository;
import tn.esprit.skillmatch.alertes.service.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificationEventListenerTest {
    @Test
    void offresJsonIsConsumedByAlertesAndCreatesRecruiterNotification() {
        // Rabbit payload uses Offres' wire format, with no Java dependency on Commun.
        String json = """
                {"eventId":"migration-test-1","type":"ApplicationSubmitted",
                 "source":"offres-service","occurredAt":"2030-01-01T10:00:00Z",
                 "data":{"applicationId":10,"offreId":5,"candidatId":11,
                         "recruteurId":22,"titreOffre":"Java"}}
                """;
        var converter = new Jackson2JsonMessageConverter(new ObjectMapper());
        var properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setInferredArgumentType(EventEnvelope.class);
        // Existing producer adds its own type header, which the inferred consumer type must override.
        properties.setHeader("__TypeId__", "tn.esprit.skillmatch.offres.event.EvenementOffres");
        EventEnvelope envelope = (EventEnvelope) converter.fromMessage(
                new org.springframework.amqp.core.Message(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), properties));
        var notifications = mock(NotificationRepository.class);
        var processed = mock(ProcessedEventRepository.class);
        var sequence = mock(SequenceGeneratorService.class);
        var live = mock(NotificationStreamService.class);
        var events = mock(AdminEventLog.class);
        when(sequence.nextId(anyString())).thenReturn(42L);
        when(notifications.save(any())).thenAnswer(call -> call.getArgument(0));
        var service = new NotificationService(notifications, processed, mock(EmailSender.class), sequence, live, events);

        new NotificationEventListener(service, events).onApplicationSubmitted(envelope);

        var captured = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(captured.capture());
        assertEquals(22L, captured.getValue().getUserId());
        assertEquals("APPLICATION_RECEIVED", captured.getValue().getType());
        verify(live).publishNotification(eq(22L), any());
        verify(events).record("migration-test-1", "ApplicationSubmitted", "offres-service",
                22L, "Nouvelle candidature", "created");
    }
}
