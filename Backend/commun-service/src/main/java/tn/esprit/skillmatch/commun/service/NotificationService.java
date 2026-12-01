package tn.esprit.skillmatch.commun.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.EventEnvelope;
import tn.esprit.skillmatch.commun.dto.NotificationResponse;
import tn.esprit.skillmatch.commun.entity.Canal;
import tn.esprit.skillmatch.commun.entity.Notification;
import tn.esprit.skillmatch.commun.entity.ProcessedEvent;
import tn.esprit.skillmatch.commun.repository.NotificationRepository;
import tn.esprit.skillmatch.commun.repository.ProcessedEventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final EmailSender emailSender;

    public NotificationService(NotificationRepository notificationRepository,
                               ProcessedEventRepository processedEventRepository,
                               EmailSender emailSender) {
        this.notificationRepository = notificationRepository;
        this.processedEventRepository = processedEventRepository;
        this.emailSender = emailSender;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> findByUserId(Long userId) {
        return notificationRepository.findByUserIdOrderByDateDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public NotificationResponse markAsRead(Long notificationId, Long currentUserId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        if (!notification.getUserId().equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à cette notification");
        }
        notification.setLu(true);
        return toResponse(notificationRepository.save(notification));
    }

    public void markAllAsRead(Long currentUserId) {
        List<Notification> unread = notificationRepository.findByUserIdAndLuFalse(currentUserId);
        unread.forEach(notification -> notification.setLu(true));
        notificationRepository.saveAll(unread);
    }

    public void handleEvent(EventEnvelope envelope) {
        if (envelope == null) {
            log.warn("Ignored null event envelope");
            return;
        }
        String eventId = envelope.eventId();
        if (eventId == null || eventId.isBlank()) {
            log.warn("Ignored event without eventId: {}", envelope);
            return;
        }
        if (processedEventRepository.existsByEventId(eventId)) {
            log.info("Ignored duplicate event {}", eventId);
            return;
        }

        try {
            processedEventRepository.save(new ProcessedEvent(eventId, LocalDateTime.now()));
        } catch (DataIntegrityViolationException exception) {
            log.info("Ignored duplicate event {} due to concurrent insert", eventId);
            return;
        }

        Long userId = extractUserId(envelope.data());
        if (userId == null) {
            log.warn("Ignored event {} without target userId", eventId);
            return;
        }

        String type = envelope.type() == null || envelope.type().isBlank() ? "UNKNOWN" : envelope.type();
        String message = buildMessage(type, envelope.data());
        Notification notification = new Notification(userId, type, message, Canal.IN_APP, false, LocalDateTime.now());
        Notification saved = notificationRepository.save(notification);
        if (saved.getCanal() == Canal.EMAIL) {
            emailSender.send(saved);
        }
    }

    private Long extractUserId(Map<String, Object> data) {
        if (data == null) {
            return null;
        }
        Object value = data.get("userId");
        if (value == null) {
            value = data.get("recipientId");
        }
        if (value == null) {
            value = data.get("targetUserId");
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String string && !string.isBlank()) {
            try {
                return Long.parseLong(string);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String buildMessage(String type, Map<String, Object> data) {
        if (data != null) {
            Object message = data.get("message");
            if (message instanceof String string && !string.isBlank()) {
                return string;
            }
        }
        return switch (type) {
            case "StatusChanged" -> "Le statut de votre dossier a changé";
            case "AlertMatched" -> "Une nouvelle alerte correspond à votre profil";
            case "TestPassed" -> "Vous avez réussi un test";
            case "MessageSent" -> "Vous avez reçu un nouveau message";
            default -> "Nouvelle notification";
        };
    }

    private NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUserId(),
                notification.getType(),
                notification.getMessage(),
                notification.getCanal(),
                notification.isLu(),
                notification.getDate()
        );
    }
}
