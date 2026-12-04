package tn.esprit.skillmatch.profils.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.skillmatch.profils.controller.InternalPurgeController;
import tn.esprit.skillmatch.profils.entity.CV;
import tn.esprit.skillmatch.profils.entity.Profil;
import tn.esprit.skillmatch.profils.repository.CVRepository;
import tn.esprit.skillmatch.profils.repository.ProfilRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {

    @Mock
    ProfilRepository profilRepository;

    @Mock
    CVRepository cvRepository;

    @TempDir
    Path directory;

    private Profil profil(Long id, Long userId, String nom) {
        Profil profil = new Profil(userId, nom, "Tunis", List.of("Java"), List.of(), List.of("Badge"));
        profil.setId(id);
        return profil;
    }

    @Test
    void dryRunCountsWithoutDeletingFilesOrRows() throws Exception {
        Path fichier = Files.createTempFile("cv-purge-", ".pdf");
        Profil p1 = profil(1L, 9001L, "Cible");
        CV cv1 = new CV(p1, fichier.toString(), LocalDateTime.now());

        when(profilRepository.findByUserId(9001L)).thenReturn(Optional.of(p1));
        when(cvRepository.findByProfilIdOrderByDateUploadDesc(1L)).thenReturn(List.of(cv1));

        UserDataPurgeService service = new UserDataPurgeService(profilRepository, cvRepository);
        Map<String, Long> counts = service.purge(9001L, true);

        assertEquals(Map.of("cvs", 1L, "profils", 1L), counts);
        assertTrue(Files.exists(fichier));
        verify(profilRepository, never()).delete(any());
        verify(cvRepository, never()).deleteByProfilId(any());
    }

    @Test
    void realRunDeletesOnlyTargetProfileAndCvFilesAndIsIdempotent() throws Exception {
        Path fichier = Files.createTempFile("cv-purge-", ".pdf");
        Profil p1 = profil(1L, 9001L, "Cible");
        CV cv1 = new CV(p1, fichier.toString(), LocalDateTime.now());
        CV cvFichierAbsent = new CV(p1, "/tmp/fichier-inexistant-purge.pdf", LocalDateTime.now());

        when(profilRepository.findByUserId(9001L))
                .thenReturn(Optional.of(p1))
                .thenReturn(Optional.empty());
        when(cvRepository.findByProfilIdOrderByDateUploadDesc(1L))
                .thenReturn(List.of(cv1, cvFichierAbsent));

        UserDataPurgeService service = new UserDataPurgeService(profilRepository, cvRepository);
        Map<String, Long> first = service.purge(9001L, false);

        assertEquals(Map.of("cvs", 2L, "profils", 1L), first);
        assertFalse(Files.exists(fichier));
        verify(cvRepository).deleteByProfilId(1L);
        verify(profilRepository).delete(p1);

        Map<String, Long> second = service.purge(9001L, false);
        assertEquals(Map.of("cvs", 0L, "profils", 0L), second);
        verify(profilRepository, never()).findByUserId(9002L);
        verify(cvRepository, never()).deleteByProfilId(2L);
    }

    @Test
    void internalEndpointEnforcesToken() throws Exception {
        UserDataPurgeService service = new UserDataPurgeService(profilRepository, cvRepository);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new InternalPurgeController(service, "secret-token")).build();

        mvc.perform(delete("/internal/users/9001/data")).andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/9001/data").header("X-Internal-Token", "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/9001/data")
                        .param("dryRun", "true")
                        .header("X-Internal-Token", "secret-token"))
                .andExpect(status().isOk());
    }
}
