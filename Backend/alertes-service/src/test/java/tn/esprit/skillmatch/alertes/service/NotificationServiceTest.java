package tn.esprit.skillmatch.alertes.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.alertes.dto.EventEnvelope;
import tn.esprit.skillmatch.alertes.dto.NotificationResponse;
import tn.esprit.skillmatch.alertes.entity.Canal;
import tn.esprit.skillmatch.alertes.entity.Notification;
import tn.esprit.skillmatch.alertes.messaging.AdminEventLog;
import tn.esprit.skillmatch.alertes.messaging.NotificationStreamService;
import tn.esprit.skillmatch.alertes.repository.mongo.NotificationRepository;
import tn.esprit.skillmatch.alertes.repository.mongo.ProcessedEventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository notificationRepository;
    @Mock ProcessedEventRepository processedEventRepository;
    @Mock EmailSender emailSender;
    @Mock SequenceGeneratorService sequenceGenerator;
    @Mock NotificationStreamService notificationStreamService;
    @Mock AdminEventLog adminEventLog;

    NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(notificationRepository, processedEventRepository, emailSender,
                sequenceGenerator, notificationStreamService, adminEventLog);
        lenient().when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(sequenceGenerator.nextId(anyString())).thenReturn(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L);
    }

    @Test
    void applicationSubmittedNotifiesRecruiterOnly() {
        var env = new EventEnvelope("evt-1", "ApplicationSubmitted", "2030-01-01T10:00:00Z", "offres-service",
                Map.of("applicationId", 10L, "offreId", 5L, "titreOffre", "Dev Java", "recruteurId", 22L, "candidatId", 11L));

        service.handleEvent(env);

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(cap.capture());
        Notification n = cap.getValue();
        assertEquals(22L, n.getUserId());
        assertEquals("APPLICATION_RECEIVED", n.getType());
        assertEquals("Nouvelle candidature", n.getTitre());
        assertEquals("Nouvelle candidature reçue pour « Dev Java »", n.getMessage());
        assertEquals("/candidatures", n.getLien());
        assertFalse(n.isLu());
        assertEquals(Canal.IN_APP, n.getCanal());
    }

    @Test
    void statusChangedNotifiesCandidateWithExpectedMessages() {
        service.handleEvent(new EventEnvelope("evt-2", "StatusChanged", "2030-01-01T10:00:00Z", "offres-service",
                Map.of("candidatId", 11L, "recruteurId", 22L, "titreOffre", "Dev Java", "nouveauStatut", "PRESELECTIONNEE")));
        service.handleEvent(new EventEnvelope("evt-3", "StatusChanged", "2030-01-01T10:01:00Z", "offres-service",
                Map.of("candidatId", 11L, "recruteurId", 22L, "titreOffre", "Dev Java", "nouveauStatut", "ENTRETIEN_PLANIFIE", "dateEntretien", "2030-12-31T10:30:00")));
        service.handleEvent(new EventEnvelope("evt-4", "StatusChanged", "2030-01-01T10:02:00Z", "offres-service",
                Map.of("candidatId", 11L, "recruteurId", 22L, "titreOffre", "Dev Java", "nouveauStatut", "ACCEPTEE")));
        service.handleEvent(new EventEnvelope("evt-5", "StatusChanged", "2030-01-01T10:03:00Z", "offres-service",
                Map.of("candidatId", 11L, "recruteurId", 22L, "titreOffre", "Dev Java", "nouveauStatut", "REFUSEE")));

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(4)).save(cap.capture());
        var list = cap.getAllValues();
        assertTrue(list.stream().allMatch(n -> n.getUserId().equals(11L) && "APPLICATION_STATUS".equals(n.getType()) && "/candidatures".equals(n.getLien())));
        assertEquals("Votre candidature pour « Dev Java » a été présélectionnée", list.get(0).getMessage());
        assertEquals("Entretien planifié le 31/12/2030 à 10:30 pour « Dev Java »", list.get(1).getMessage());
        assertEquals("Félicitations, votre candidature pour « Dev Java » a été acceptée", list.get(2).getMessage());
        assertEquals("Votre candidature pour « Dev Java » n'a pas été retenue", list.get(3).getMessage());
    }

    @Test
    void statusRetireeNotifiesRecruiterNotCandidate() {
        var env = new EventEnvelope("evt-6", "StatusChanged", "2030-01-01T10:00:00Z", "offres-service",
                Map.of("candidatId", 11L, "recruteurId", 22L, "titreOffre", "Dev Java", "nouveauStatut", "RETIREE", "nomCandidat", "Sara"));

        service.handleEvent(env);

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(cap.capture());
        assertEquals(22L, cap.getValue().getUserId());
        assertEquals("Sara a retiré sa candidature pour « Dev Java »", cap.getValue().getMessage());
    }

    @Test
    void duplicateEventIdIsIgnored() {
        when(processedEventRepository.save(any())).thenReturn(new tn.esprit.skillmatch.alertes.entity.ProcessedEvent())
                .thenThrow(new DuplicateKeyException("evt-dup"));
        var env = new EventEnvelope("evt-dup", "ApplicationSubmitted", "2030-01-01T10:00:00Z", "offres-service",
                Map.of("recruteurId", 22L, "titreOffre", "Dev Java"));

        service.handleEvent(env);
        service.handleEvent(env);

        verify(notificationRepository, times(1)).save(any());
    }

    @Test
    void createdNotificationIsStreamedAndLoggedForAdmins() {
        when(notificationRepository.countByUserIdAndLuFalse(22L)).thenReturn(1L);
        var env = new EventEnvelope("evt-live", "ApplicationSubmitted", "2030-01-01T10:00:00Z", "offres-service",
                Map.of("recruteurId", 22L, "titreOffre", "Dev Java"));

        service.handleEvent(env);

        verify(notificationStreamService).publishNotification(eq(22L), any(NotificationResponse.class));
        verify(notificationStreamService).publishUnreadCount(22L, 1L);
        verify(adminEventLog).record("evt-live", "ApplicationSubmitted", "offres-service", 22L,
                "Nouvelle candidature", "created");
    }

    @Test
    void markAsReadForbidsOtherUser() {
        Notification notif = new Notification(11L, "APPLICATION_STATUS", "Test", Canal.IN_APP, false, LocalDateTime.now());
        notif.setId(99L);
        when(notificationRepository.findById(99L)).thenReturn(Optional.of(notif));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.markAsRead(99L, 77L));
        assertEquals(403, ex.getStatusCode().value());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void messageSentNotifiesRecipientsButNeverSender() {
        service.handleEvent(new EventEnvelope("evt-msg-1", "MessageSent", "2030-01-01T10:00:00Z", "messagerie-service",
                Map.of("conversationId", "conv-1", "messageId", "m1", "senderId", 22L, "senderName", "Sara",
                        "recipientIds", List.of(22L, 11L), "preview", "Bonjour", "isGroup", false,
                        "sentAt", "2030-01-01T10:00:00")));

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(cap.capture());
        Notification n = cap.getValue();
        assertEquals(11L, n.getUserId());
        assertEquals("MessageSent", n.getType());
        assertEquals("Sara", n.getTitre());
        assertEquals("Bonjour", n.getMessage());
        assertEquals("/messagerie/conv-1", n.getLien());
        assertEquals(1, n.getCount());
        assertEquals(22L, n.getAvatarUserId());
        assertFalse(n.isLu());
        assertEquals(Canal.IN_APP, n.getCanal());
    }

    @Test
    void messageSentGroupNotifiesEveryRecipientWithGroupTitle() {
        service.handleEvent(new EventEnvelope("evt-msg-2", "MessageSent", "2030-01-01T10:00:00Z", "messagerie-service",
                Map.of("conversationId", "conv-2", "messageId", "m2", "senderId", 1L, "senderName", "Sara",
                        "recipientIds", List.of(1L, 2L, 3L), "preview", "Salut", "isGroup", true,
                        "conversationTitle", "Équipe", "sentAt", "2030-01-01T10:00:00")));

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(cap.capture());
        var list = cap.getAllValues();
        assertTrue(list.stream().allMatch(n -> "Équipe".equals(n.getTitre())
                && "Sara : Salut".equals(n.getMessage())
                && "/messagerie/conv-2".equals(n.getLien())
                && n.getCount() == 1
                && n.getAvatarUserId().equals(1L)));
        assertEquals(List.of(2L, 3L), list.stream().map(Notification::getUserId).toList());
    }

    @Test
    void messageSentUpdatesExistingUnreadConversationNotification() {
        Notification existing = new Notification(11L, "MessageSent", "Bonjour", Canal.IN_APP, false,
                LocalDateTime.of(2030, 1, 1, 9, 0), "/messagerie/conv-1");
        existing.setTitre("Sara");
        existing.setCount(1);
        existing.setAvatarUserId(22L);
        when(notificationRepository.findFirstByUserIdAndLienAndLuFalseOrderByDateDesc(11L, "/messagerie/conv-1"))
                .thenReturn(Optional.of(existing));

        service.handleEvent(new EventEnvelope("evt-msg-3", "MessageSent", "2030-01-01T10:00:00Z", "messagerie-service",
                Map.of("conversationId", "conv-1", "messageId", "m3", "senderId", 22L, "senderName", "Sara",
                        "recipientIds", List.of(11L), "preview", "Deuxième", "isGroup", false,
                        "sentAt", "2030-01-01T10:00:00")));

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(cap.capture());
        Notification n = cap.getValue();
        assertSame(existing, n);
        assertEquals(2, n.getCount());
        assertEquals("2 nouveaux messages · Deuxième", n.getMessage());
        assertEquals("Sara", n.getTitre());
        assertFalse(n.isLu());
    }

    @Test
    void messageSentDoesNotReuseReadConversationNotification() {
        when(notificationRepository.findFirstByUserIdAndLienAndLuFalseOrderByDateDesc(11L, "/messagerie/conv-1"))
                .thenReturn(Optional.empty());

        service.handleEvent(new EventEnvelope("evt-msg-4", "MessageSent", "2030-01-01T10:00:00Z", "messagerie-service",
                Map.of("conversationId", "conv-1", "messageId", "m4", "senderId", 22L, "senderName", "Sara",
                        "recipientIds", List.of(11L), "preview", "Nouveau sujet", "isGroup", false,
                        "sentAt", "2030-01-01T10:00:00")));

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(1)).save(cap.capture());
        Notification n = cap.getValue();
        assertEquals(1, n.getCount());
        assertEquals("Nouveau sujet", n.getMessage());
        assertFalse(n.isLu());
    }

    @Test
    void replayedMessageSentEventDoesNotDuplicate() {
        when(processedEventRepository.save(any())).thenReturn(new tn.esprit.skillmatch.alertes.entity.ProcessedEvent())
                .thenThrow(new DuplicateKeyException("evt-msg-dup"));
        var env = new EventEnvelope("evt-msg-dup", "MessageSent", "2030-01-01T10:00:00Z", "messagerie-service",
                Map.of("conversationId", "conv-1", "messageId", "m5", "senderId", 22L, "senderName", "Sara",
                        "recipientIds", List.of(11L), "preview", "Bonjour", "isGroup", false,
                        "sentAt", "2030-01-01T10:00:00"));

        service.handleEvent(env);
        service.handleEvent(env);

        verify(notificationRepository, times(1)).save(any());
    }

    @Test
    void otherEventsGetHumanReadableTitles() {
        service.handleEvent(new EventEnvelope("evt-alert", "AlertMatched", "2030-01-01T10:00:00Z", "alertes-service",
                Map.of("userId", 11L)));
        service.handleEvent(new EventEnvelope("evt-test", "TestPassed", "2030-01-01T10:00:00Z", "tests-service",
                Map.of("userId", 11L)));

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(cap.capture());
        var list = cap.getAllValues();
        assertEquals("Nouvelle offre pour vous", list.get(0).getTitre());
        assertEquals("Test réussi", list.get(1).getTitre());
    }
}
