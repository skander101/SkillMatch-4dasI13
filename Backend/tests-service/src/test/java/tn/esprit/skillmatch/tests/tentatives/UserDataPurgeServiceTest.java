package tn.esprit.skillmatch.tests.tentatives;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {

    @Mock
    ResultatTestRepository resultatTestRepository;

    @Test
    void dryRunCountsWithoutDeletingAndRealRunIsScopedAndIdempotent() {
        UserDataPurgeService service = new UserDataPurgeService(resultatTestRepository);
        when(resultatTestRepository.countByCandidatId(10L)).thenReturn(3L);

        Map<String, Long> dry = service.purge(10L, true);
        assertEquals(Map.of("resultats", 3L), dry);
        verify(resultatTestRepository, never()).deleteByCandidatId(any());

        when(resultatTestRepository.deleteByCandidatId(10L)).thenReturn(3L).thenReturn(0L);

        Map<String, Long> real = service.purge(10L, false);
        assertEquals(Map.of("resultats", 3L), real);

        Map<String, Long> second = service.purge(10L, false);
        assertEquals(Map.of("resultats", 0L), second);

        verify(resultatTestRepository, times(2)).deleteByCandidatId(10L);
        verify(resultatTestRepository, never()).deleteByCandidatId(20L);
        verify(resultatTestRepository, never()).deleteAll();
    }

    @Test
    void internalEndpointEnforcesToken() throws Exception {
        UserDataPurgeService service = new UserDataPurgeService(resultatTestRepository);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new InternalPurgeController(service, "secret-token")).build();

        mvc.perform(delete("/internal/users/10/data")).andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/10/data").header("X-Internal-Token", "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/10/data")
                        .param("dryRun", "true")
                        .header("X-Internal-Token", "secret-token"))
                .andExpect(status().isOk());
    }
}
