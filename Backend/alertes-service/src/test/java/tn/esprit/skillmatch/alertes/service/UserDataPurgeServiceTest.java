package tn.esprit.skillmatch.alertes.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.skillmatch.alertes.controller.InternalPurgeController;
import tn.esprit.skillmatch.alertes.repository.AlerteEmploiRepository;
import tn.esprit.skillmatch.alertes.repository.OffreSauvegardeeRepository;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {
    @Mock tn.esprit.skillmatch.alertes.repository.mongo.NotificationRepository notificationRepository;

    @Mock
    AlerteEmploiRepository alerteRepository;

    @Mock
    OffreSauvegardeeRepository favoriRepository;

    @Test
    void dryRunCountsWithoutDeletingAndRealRunDeletesOnlyTargetUser() {
        UserDataPurgeService service = new UserDataPurgeService(alerteRepository, favoriRepository, notificationRepository);
        when(notificationRepository.countByUserId(10L)).thenReturn(4L);
        when(alerteRepository.countByUserId(10L)).thenReturn(2L);
        when(favoriRepository.countByUserId(10L)).thenReturn(3L);

        Map<String, Long> dry = service.purge(10L, true);
        assertEquals(Map.of("alertes", 2L, "favoris", 3L, "notifications", 4L), dry);
        verify(alerteRepository, never()).deleteByUserId(any());
        verify(favoriRepository, never()).deleteByUserId(any());

        verify(notificationRepository, never()).deleteByUserId(any());
        when(notificationRepository.deleteByUserId(10L)).thenReturn(4L).thenReturn(0L);
        when(alerteRepository.deleteByUserId(10L)).thenReturn(2L).thenReturn(0L);
        when(favoriRepository.deleteByUserId(10L)).thenReturn(3L).thenReturn(0L);

        Map<String, Long> real = service.purge(10L, false);
        assertEquals(Map.of("alertes", 2L, "favoris", 3L, "notifications", 4L), real);

        Map<String, Long> second = service.purge(10L, false);
        assertEquals(Map.of("alertes", 0L, "favoris", 0L, "notifications", 0L), second);
        verify(alerteRepository, never()).deleteByUserId(99L);
    }

    @Test
    void internalEndpointEnforcesToken() throws Exception {
        UserDataPurgeService service = new UserDataPurgeService(alerteRepository, favoriRepository, notificationRepository);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new InternalPurgeController(service, "secret-token")).build();

        mvc.perform(delete("/internal/users/10/data"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/10/data").header("X-Internal-Token", "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/10/data")
                        .param("dryRun", "true")
                        .header("X-Internal-Token", "secret-token"))
                .andExpect(status().isOk());
    }
}
