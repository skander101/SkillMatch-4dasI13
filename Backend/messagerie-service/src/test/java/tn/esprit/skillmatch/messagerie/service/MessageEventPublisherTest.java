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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
    void publishesMessageSentEnvelopeForEachRecipientExceptSender() {
        publisher.publish("m1", "conv-1", 1L, List.of(1L, 2L, 3L),
                "Bonjour", LocalDateTime.of(2026, 12, 1, 12, 0));

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, times(2)).convertAndSend(
                eq(RabbitMQConfig.EXCHANGE), eq("MessageSent"), payload.capture());

        List<Object> events = payload.getAllValues();
        Map<?, ?> first = (Map<?, ?>) events.get(0);
        Map<?, ?> second = (Map<?, ?>) events.get(1);

        assertEquals("MessageSent", first.get("type"));
        assertEquals("messagerie-service", first.get("source"));
        assertNotEquals(first.get("eventId"), second.get("eventId"));
        assertEquals(2L, ((Map<?, ?>) first.get("data")).get("recipientId"));
        assertEquals(3L, ((Map<?, ?>) second.get("data")).get("recipientId"));
    }
}
