package tn.esprit.skillmatch.commun.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.EventEnvelope;
import tn.esprit.skillmatch.commun.entity.Canal;
import tn.esprit.skillmatch.commun.entity.Notification;
import tn.esprit.skillmatch.commun.repository.NotificationRepository;
import tn.esprit.skillmatch.commun.repository.ProcessedEventRepository;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository notificationRepository;
    @Mock ProcessedEventRepository processedEventRepository;
    @Mock EmailSender emailSender;

    NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(notificationRepository, processedEventRepository, emailSender);
        lenient().when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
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
        when(processedEventRepository.existsByEventId("evt-dup")).thenReturn(false).thenReturn(true);
        var env = new EventEnvelope("evt-dup", "ApplicationSubmitted", "2030-01-01T10:00:00Z", "offres-service",
                Map.of("recruteurId", 22L, "titreOffre", "Dev Java"));

        service.handleEvent(env);
        service.handleEvent(env);

        verify(notificationRepository, times(1)).save(any());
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
}
