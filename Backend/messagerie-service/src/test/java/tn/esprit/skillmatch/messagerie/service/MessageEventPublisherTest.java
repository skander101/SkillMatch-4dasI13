package tn.esprit.skillmatch.messagerie.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.esprit.skillmatch.messagerie.config.RabbitMQConfig;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MessageEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private MessageEventPublisher publisher;

    @Test
    void publishesSingleEnrichedEnvelopeExcludingSenderFromRecipients() {
        publisher.publish("m1", "conv-1", 1L, "Sara", List.of(1L, 2L, 3L),
                "Bonjour", false, null, LocalDateTime.of(2026, 12, 1, 12, 0));

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(1)).convertAndSend(
                eq(RabbitMQConfig.EXCHANGE), eq("MessageSent"), payload.capture());

        Map<?, ?> event = (Map<?, ?>) payload.getValue();
        Map<?, ?> data = (Map<?, ?>) event.get("data");

        assertEquals("MessageSent", event.get("type"));
        assertEquals("messagerie-service", event.get("source"));
        assertEquals("MessageSent:m1", event.get("eventId"));
        assertEquals("conv-1", data.get("conversationId"));
        assertEquals("m1", data.get("messageId"));
        assertEquals(1L, data.get("senderId"));
        assertEquals("Sara", data.get("senderName"));
        assertEquals(List.of(2L, 3L), data.get("recipientIds"));
        assertEquals("Bonjour", data.get("preview"));
        assertEquals(false, data.get("isGroup"));
        assertNull(data.get("conversationTitle"));
        assertEquals("2026-12-01T12:00", data.get("sentAt"));
    }

    @Test
    void previewIsTruncatedTo80CharactersWithEllipsis() {
        String contenu = "a".repeat(120);

        publisher.publish("m2", "conv-2", 1L, "Sara", List.of(2L),
                contenu, true, "Équipe", LocalDateTime.of(2026, 12, 1, 12, 0));

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EXCHANGE), eq("MessageSent"), payload.capture());

        Map<?, ?> data = (Map<?, ?>) ((Map<?, ?>) payload.getValue()).get("data");
        String preview = (String) data.get("preview");
        assertEquals(81, preview.length());
        assertTrue(preview.endsWith("…"));
        assertEquals(true, data.get("isGroup"));
        assertEquals("Équipe", data.get("conversationTitle"));
    }
}
