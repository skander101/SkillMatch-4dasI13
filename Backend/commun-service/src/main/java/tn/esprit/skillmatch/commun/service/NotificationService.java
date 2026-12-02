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
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter DATE_ENTRETIEN_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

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

        String eventType = envelope.type() == null || envelope.type().isBlank() ? "UNKNOWN" : envelope.type();
        NotificationSpec spec = resolveNotification(eventType, envelope.data());
        if (spec == null || spec.userId() == null) {
            log.warn("Ignored event {} without target userId", eventId);
            return;
        }

        Notification notification = new Notification(
                spec.userId(), spec.type(), spec.message(), Canal.IN_APP, false, LocalDateTime.now(), spec.lien());
        Notification saved = notificationRepository.save(notification);
        if (saved.getCanal() == Canal.EMAIL) {
            emailSender.send(saved);
        }
    }

    private record NotificationSpec(Long userId, String type, String message, String lien) {}

    private NotificationSpec resolveNotification(String eventType, Map<String, Object> data) {
        if ("ApplicationSubmitted".equals(eventType)) {
            Long recruteurId = toLong(data != null ? data.get("recruteurId") : null);
            if (recruteurId == null) recruteurId = extractUserId(data);
            String titre = stringOr(data != null ? data.get("titreOffre") : null, "cette offre");
            return new NotificationSpec(recruteurId, "APPLICATION_RECEIVED",
                    "Nouvelle candidature reçue pour « " + titre + " »", "/candidatures");
        }
        if ("StatusChanged".equals(eventType)) {
            String nouveauStatut = stringOr(data != null ? data.get("nouveauStatut") : null, "");
            String titre = stringOr(data != null ? data.get("titreOffre") : null, "cette offre");
            if ("RETIREE".equals(nouveauStatut)) {
                Long recruteurId = toLong(data != null ? data.get("recruteurId") : null);
                String nomCandidat = stringOr(data != null ? data.get("nomCandidat") : null, "Un candidat");
                return new NotificationSpec(recruteurId, "APPLICATION_STATUS",
                        nomCandidat + " a retiré sa candidature pour « " + titre + " »", "/candidatures");
            }
            Long candidatId = toLong(data != null ? data.get("candidatId") : null);
            if (candidatId == null) candidatId = extractUserId(data);
            String message = statusMessage(nouveauStatut, titre, data != null ? data.get("dateEntretien") : null);
            return new NotificationSpec(candidatId, "APPLICATION_STATUS", message, "/candidatures");
        }
        return new NotificationSpec(extractUserId(data), eventType, buildMessage(eventType, data), null);
    }

    private String statusMessage(String nouveauStatut, String titre, Object dateEntretienRaw) {
        return switch (nouveauStatut) {
            case "PRESELECTIONNEE" -> "Votre candidature pour « " + titre + " » a été présélectionnée";
            case "ENTRETIEN_PLANIFIE" -> {
                String dateFmt = formatEntretien(dateEntretienRaw);
                yield dateFmt != null
                        ? "Entretien planifié le " + dateFmt + " pour « " + titre + " »"
                        : "Entretien planifié pour « " + titre + " »";
            }
            case "ACCEPTEE" -> "Félicitations, votre candidature pour « " + titre + " » a été acceptée";
            case "REFUSEE" -> "Votre candidature pour « " + titre + " » n'a pas été retenue";
            default -> "Le statut de votre candidature pour « " + titre + " » a changé";
        };
    }

    private String formatEntretien(Object raw) {
        if (raw instanceof String s && !s.isBlank()) {
            try {
                return LocalDateTime.parse(s).format(DATE_ENTRETIEN_FMT);
            } catch (DateTimeParseException ignored) {
                try {
                    return OffsetDateTime.parse(s).toLocalDateTime().format(DATE_ENTRETIEN_FMT);
                } catch (DateTimeParseException ignored2) {
                    return null;
                }
            }
        }
        if (raw instanceof List<?> parts && parts.size() >= 5) {
            try {
                int y = ((Number) parts.get(0)).intValue();
                int m = ((Number) parts.get(1)).intValue();
                int d = ((Number) parts.get(2)).intValue();
                int h = ((Number) parts.get(3)).intValue();
                int min = ((Number) parts.get(4)).intValue();
                return LocalDateTime.of(y, m, d, h, min).format(DATE_ENTRETIEN_FMT);
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    private String stringOr(Object value, String fallback) {
        return value instanceof String s && !s.isBlank() ? s : fallback;
    }

    private Long toLong(Object value) {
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
        return toLong(value);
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
                notification.getDate(),
                notification.getLien()
        );
    }
}
