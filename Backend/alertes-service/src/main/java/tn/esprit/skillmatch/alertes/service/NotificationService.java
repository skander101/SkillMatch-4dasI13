package tn.esprit.skillmatch.alertes.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.alertes.dto.EventEnvelope;
import tn.esprit.skillmatch.alertes.dto.NotificationResponse;
import tn.esprit.skillmatch.alertes.entity.Canal;
import tn.esprit.skillmatch.alertes.entity.Notification;
import tn.esprit.skillmatch.alertes.entity.ProcessedEvent;
import tn.esprit.skillmatch.alertes.messaging.AdminEventLog;
import tn.esprit.skillmatch.alertes.messaging.NotificationStreamService;
import tn.esprit.skillmatch.alertes.repository.mongo.NotificationRepository;
import tn.esprit.skillmatch.alertes.repository.mongo.ProcessedEventRepository;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter DATE_ENTRETIEN_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final NotificationRepository notificationRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final EmailSender emailSender;
    private final SequenceGeneratorService sequenceGenerator;
    private final NotificationStreamService notificationStreamService;
    private final AdminEventLog adminEventLog;

    public NotificationService(NotificationRepository notificationRepository,
                               ProcessedEventRepository processedEventRepository,
                               EmailSender emailSender,
                               SequenceGeneratorService sequenceGenerator,
                               NotificationStreamService notificationStreamService,
                               AdminEventLog adminEventLog) {
        this.notificationRepository = notificationRepository;
        this.processedEventRepository = processedEventRepository;
        this.emailSender = emailSender;
        this.sequenceGenerator = sequenceGenerator;
        this.notificationStreamService = notificationStreamService;
        this.adminEventLog = adminEventLog;
    }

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
        Notification saved = notificationRepository.save(notification);
        publishLive(saved);
        return toResponse(saved);
    }

    public void markAllAsRead(Long currentUserId) {
        List<Notification> unread = notificationRepository.findByUserIdAndLuFalse(currentUserId);
        unread.forEach(notification -> notification.setLu(true));
        notificationRepository.saveAll(unread);
        notificationStreamService.publishUnreadCount(currentUserId,
                notificationRepository.countByUserIdAndLuFalse(currentUserId));
    }

    public void handleEvent(EventEnvelope envelope) {
        if (envelope == null) {
            log.warn("Ignored null event envelope");
            adminEventLog.record(null, "UNKNOWN", null, null, null, "ignored");
            return;
        }
        String eventId = envelope.eventId();
        if (eventId == null || eventId.isBlank()) {
            log.warn("Ignored event without eventId: {}", envelope);
            adminEventLog.record(eventId, envelope.type(), envelope.source(), null, null, "ignored");
            return;
        }
        try {
            processedEventRepository.save(new ProcessedEvent(eventId, LocalDateTime.now()));
        } catch (DuplicateKeyException exception) {
            log.info("Ignored duplicate event {}", eventId);
            adminEventLog.record(eventId, envelope.type(), envelope.source(), null, null, "duplicate");
            return;
        }

        String eventType = envelope.type() == null || envelope.type().isBlank() ? "UNKNOWN" : envelope.type();
        if ("MessageSent".equals(eventType)) {
            handleMessageSent(eventId, envelope.source(), envelope.data());
            return;
        }

        NotificationSpec spec = resolveNotification(eventType, envelope.data());
        if (spec == null || spec.userId() == null) {
            log.warn("Ignored event {} without target userId", eventId);
            adminEventLog.record(eventId, eventType, envelope.source(),
                    spec != null ? spec.userId() : null, spec != null ? spec.titre() : null, "ignored");
            return;
        }

        Notification notification = new Notification(
                spec.userId(), spec.type(), spec.message(), Canal.IN_APP, false, LocalDateTime.now(), spec.lien());
        notification.setTitre(spec.titre());
        notification.setId(sequenceGenerator.nextId(SequenceGeneratorService.NOTIFICATION_SEQ));
        Notification saved = notificationRepository.save(notification);
        if (saved.getCanal() == Canal.EMAIL) {
            emailSender.send(saved);
        }
        publishLive(saved);
        adminEventLog.record(eventId, eventType, envelope.source(), saved.getUserId(), saved.getTitre(), "created");
        log.info("Notification creee : type={} eventId={} userId={} notificationId={}",
                eventType, eventId, saved.getUserId(), saved.getId());
    }

    private void publishLive(Notification notification) {
        Long userId = notification.getUserId();
        notificationStreamService.publishNotification(userId, toResponse(notification));
        notificationStreamService.publishUnreadCount(userId,
                notificationRepository.countByUserIdAndLuFalse(userId));
    }

    private void handleMessageSent(String eventId, String source, Map<String, Object> data) {
        if (data == null) {
            adminEventLog.record(eventId, "MessageSent", source, null, null, "ignored");
            return;
        }
        String conversationId = stringOr(data.get("conversationId"), null);
        Long senderId = toLong(data.get("senderId"));
        String senderName = stringOr(data.get("senderName"), "Quelqu'un");
        String preview = stringOr(data.get("preview"), "");
        if (preview.isBlank()) {
            preview = stringOr(data.get("contenu"), "");
        }
        boolean isGroup = toBoolean(data.get("isGroup"));
        String conversationTitle = stringOr(data.get("conversationTitle"), null);
        LocalDateTime sentAt = parseEventDate(data.get("sentAt"));
        if (sentAt == null) {
            sentAt = parseEventDate(data.get("date"));
        }
        if (sentAt == null) {
            sentAt = LocalDateTime.now();
        }

        List<Long> recipients = toLongList(data.get("recipientIds"));
        if (recipients.isEmpty()) {
            Long recipientId = toLong(data.get("recipientId"));
            if (recipientId == null) {
                recipientId = extractUserId(data);
            }
            if (recipientId != null) {
                recipients = List.of(recipientId);
            }
        }
        String lien = conversationId != null && !conversationId.isBlank()
                ? "/messagerie/" + conversationId
                : null;

        int delivered = 0;
        for (Long recipientId : new LinkedHashSet<>(recipients)) {
            if (recipientId == null || recipientId <= 0 || recipientId.equals(senderId)) {
                continue;
            }
            String titre = isGroup ? stringOr(conversationTitle, senderName) : senderName;
            String baseMessage = isGroup && !preview.isBlank() ? senderName + " : " + preview : preview;
            if (baseMessage.isBlank()) {
                baseMessage = "Nouveau message";
            }

            Optional<Notification> existing = lien != null
                    ? notificationRepository.findFirstByUserIdAndLienAndLuFalseOrderByDateDesc(recipientId, lien)
                    : Optional.empty();
            Notification saved;
            if (existing.isPresent()) {
                Notification notification = existing.get();
                int count = (notification.getCount() == null ? 1 : notification.getCount()) + 1;
                notification.setType("MessageSent");
                notification.setTitre(titre);
                notification.setMessage(countPrefix(count) + baseMessage);
                notification.setCount(count);
                notification.setAvatarUserId(senderId);
                notification.setDate(sentAt);
                notification.setLu(false);
                saved = notificationRepository.save(notification);
            } else {
                Notification notification = new Notification(recipientId, "MessageSent", baseMessage,
                        Canal.IN_APP, false, sentAt, lien);
                notification.setTitre(titre);
                notification.setCount(1);
                notification.setAvatarUserId(senderId);
                notification.setId(sequenceGenerator.nextId(SequenceGeneratorService.NOTIFICATION_SEQ));
                saved = notificationRepository.save(notification);
            }
            publishLive(saved);
            adminEventLog.record(eventId, "MessageSent", source, recipientId, titre, "created");
            log.info("Notification creee : type=MessageSent eventId={} userId={} notificationId={}",
                    eventId, recipientId, saved.getId());
            delivered++;
        }
        if (delivered == 0) {
            adminEventLog.record(eventId, "MessageSent", source, null, null, "ignored");
        }
    }

    private String countPrefix(int count) {
        return count > 1 ? count + " nouveaux messages · " : "";
    }

    private record NotificationSpec(Long userId, String type, String titre, String message, String lien) {}

    private NotificationSpec resolveNotification(String eventType, Map<String, Object> data) {
        if ("ApplicationSubmitted".equals(eventType)) {
            Long recruteurId = toLong(data != null ? data.get("recruteurId") : null);
            if (recruteurId == null) recruteurId = extractUserId(data);
            String titre = stringOr(data != null ? data.get("titreOffre") : null, "cette offre");
            return new NotificationSpec(recruteurId, "APPLICATION_RECEIVED", "Nouvelle candidature",
                    "Nouvelle candidature reçue pour « " + titre + " »", "/candidatures");
        }
        if ("StatusChanged".equals(eventType)) {
            String nouveauStatut = stringOr(data != null ? data.get("nouveauStatut") : null, "");
            String titre = stringOr(data != null ? data.get("titreOffre") : null, "cette offre");
            if ("RETIREE".equals(nouveauStatut)) {
                Long recruteurId = toLong(data != null ? data.get("recruteurId") : null);
                String nomCandidat = stringOr(data != null ? data.get("nomCandidat") : null, "Un candidat");
                return new NotificationSpec(recruteurId, "APPLICATION_STATUS", "Candidature retirée",
                        nomCandidat + " a retiré sa candidature pour « " + titre + " »", "/candidatures");
            }
            Long candidatId = toLong(data != null ? data.get("candidatId") : null);
            if (candidatId == null) candidatId = extractUserId(data);
            String message = statusMessage(nouveauStatut, titre, data != null ? data.get("dateEntretien") : null);
            return new NotificationSpec(candidatId, "APPLICATION_STATUS", "Candidature", message, "/candidatures");
        }
        return new NotificationSpec(extractUserId(data), eventType, titleForEvent(eventType),
                buildMessage(eventType, data), null);
    }

    private String titleForEvent(String eventType) {
        return switch (eventType) {
            case "AlertMatched" -> "Nouvelle offre pour vous";
            case "TestPassed" -> "Test réussi";
            case "MessageSent" -> "Nouveau message";
            default -> "Notification";
        };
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

    private List<Long> toLongList(Object value) {
        if (value instanceof List<?> list) {
            List<Long> result = new ArrayList<>();
            for (Object item : list) {
                Long id = toLong(item);
                if (id != null) {
                    result.add(id);
                }
            }
            return result;
        }
        return List.of();
    }

    private boolean toBoolean(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String string) {
            return Boolean.parseBoolean(string);
        }
        return false;
    }

    private LocalDateTime parseEventDate(Object raw) {
        if (raw instanceof String string && !string.isBlank()) {
            try {
                return LocalDateTime.parse(string);
            } catch (DateTimeParseException ignored) {
                try {
                    return OffsetDateTime.parse(string).toLocalDateTime();
                } catch (DateTimeParseException ignored2) {
                    return null;
                }
            }
        }
        if (raw instanceof List<?> parts && parts.size() >= 5) {
            try {
                return LocalDateTime.of(
                        ((Number) parts.get(0)).intValue(),
                        ((Number) parts.get(1)).intValue(),
                        ((Number) parts.get(2)).intValue(),
                        ((Number) parts.get(3)).intValue(),
                        ((Number) parts.get(4)).intValue());
            } catch (Exception ignored) {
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
                notification.getLien(),
                notification.getTitre(),
                notification.getCount(),
                notification.getAvatarUserId()
        );
    }
}
