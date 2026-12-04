package tn.esprit.skillmatch.commun.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.skillmatch.commun.repository.mongo.NotificationRepository;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {

    @Mock
    NotificationRepository notificationRepository;

    @Test
    void dryRunCountsWithoutDeletingAndRealRunOnlyDeletesNotifications() {
        UserDataPurgeService service = new UserDataPurgeService(notificationRepository);
        when(notificationRepository.countByUserId(10L)).thenReturn(4L);

        Map<String, Long> dry = service.purge(10L, true);
        assertEquals(Map.of("notifications", 4L), dry);
        verify(notificationRepository, never()).deleteByUserId(any());

        when(notificationRepository.deleteByUserId(10L)).thenReturn(4L).thenReturn(0L);

        Map<String, Long> real = service.purge(10L, false);
        assertEquals(Map.of("notifications", 4L), real);

        Map<String, Long> second = service.purge(10L, false);
        assertEquals(Map.of("notifications", 0L), second);

        verify(notificationRepository, times(2)).deleteByUserId(10L);
        verify(notificationRepository, never()).deleteByUserId(20L);
        verifyNoMoreInteractions(notificationRepository);
    }
}
