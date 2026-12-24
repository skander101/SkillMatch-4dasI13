package tn.esprit.skillmatch.messagerie.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tn.esprit.skillmatch.messagerie.config.RabbitMQConfig;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Publie un événement MessageSent sur RabbitMQ.
 * L'envoi est asynchrone (@Async) : un échec RabbitMQ ne bloque jamais l'envoi du message.
 */
@Service
public class MessageEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(MessageEventPublisher.class);
    private static final int PREVIEW_MAX_LENGTH = 80;

    private final RabbitTemplate rabbitTemplate;

    public MessageEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Publie un événement unique contenant tous les destinataires (tous les participants sauf l'expéditeur).
     */

    @Async
    public void publish(String messageId, String conversationId, Long senderId, String senderName,
                        List<Long> recipientIds, String contenu, boolean isGroup,
                        String conversationTitle, LocalDateTime sentAt) {
        List<Long> recipients = recipientIds == null ? List.of() : recipientIds.stream()
                .filter(id -> id != null && !id.equals(senderId))
                .toList();
        if (recipients.isEmpty()) {
            return;
        }
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("conversationId", conversationId);
            data.put("messageId", messageId);
            data.put("senderId", senderId);
            data.put("senderName", senderName != null && !senderName.isBlank() ? senderName.trim() : "Quelqu'un");
            data.put("recipientIds", recipients);
            data.put("preview", buildPreview(contenu));
            data.put("isGroup", isGroup);
            data.put("conversationTitle", conversationTitle);
            data.put("sentAt", sentAt.toString());
            // Compatibilité avec les consommateurs existants.
            data.put("contenu", contenu);
            data.put("date", sentAt.toString());

            Map<String, Object> event = new HashMap<>();
            event.put("eventId", "MessageSent:" + messageId);
            event.put("type", "MessageSent");
            event.put("occurredAt", sentAt.toString());
            event.put("source", "messagerie-service");
            event.put("data", data);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.ROUTING_KEY,
                    event
            );
            log.info("Événement MessageSent publié pour {} destinataire(s)", recipients.size());
        } catch (Exception e) {
            log.error("Échec de publication de l'événement MessageSent : {}", e.getMessage(), e);
            // Ne jamais faire échouer l'envoi du message à cause de RabbitMQ
        }
    }/**
     * Publie un événement de notification sur RabbitMQ.
     * L'envoi est asynchrone afin de ne pas ralentir
     * l'enregistrement et l'envoi du message.
     *
     * Les notifications sont destinées aux participants
     * autres que l'expéditeur.
     */
    private String buildPreview(String contenu) {
        if (contenu == null) {
            return "";
        }
        String trimmed = contenu.trim();
        if (trimmed.length() <= PREVIEW_MAX_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, PREVIEW_MAX_LENGTH).trim() + "…";
    }
}
