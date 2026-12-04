package tn.esprit.skillmatch.offres.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.skillmatch.offres.controller.InternalPurgeController;
import tn.esprit.skillmatch.offres.entity.Candidature;
import tn.esprit.skillmatch.offres.entity.Offre;
import tn.esprit.skillmatch.offres.repository.CandidatureRepository;
import tn.esprit.skillmatch.offres.repository.OffreRepository;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {

    @Mock
    OffreRepository offreRepository;

    @Mock
    CandidatureRepository candidatureRepository;

    private Offre offre(Long id, Long recruteurId) {
        Offre offre = new Offre();
        offre.setId(id);
        offre.setRecruteurId(recruteurId);
        return offre;
    }

    private Candidature candidature(Long id, Long userId, Offre offre) {
        Candidature candidature = new Candidature();
        candidature.setId(id);
        candidature.setUserId(userId);
        candidature.setOffre(offre);
        return candidature;
    }

    @Test
    void dryRunCountsTargetWithoutDeletingAnything() {
        Offre offreCible = offre(100L, 10L);
        Offre offreAutre = offre(200L, 20L);
        Candidature candidatureCible = candidature(1L, 10L, offreAutre);
        Candidature candidatureSurOffreCible = candidature(2L, 20L, offreCible);

        when(offreRepository.findByRecruteurId(10L)).thenReturn(List.of(offreCible));
        when(candidatureRepository.findByUserId(10L)).thenReturn(List.of(candidatureCible));
        when(candidatureRepository.findByOffreIdIn(List.of(100L)))
                .thenReturn(List.of(candidatureSurOffreCible));

        UserDataPurgeService service = new UserDataPurgeService(offreRepository, candidatureRepository);
        Map<String, Long> counts = service.purge(10L, true);

        assertEquals(Map.of("candidatures", 2L, "offres", 1L), counts);
        verify(candidatureRepository, never()).deleteAll(any(Iterable.class));
        verify(offreRepository, never()).deleteAll(any(Iterable.class));
        verify(offreRepository, never()).findByRecruteurId(20L);
    }

    @Test
    void realRunDeletesOnlyTargetDataAndIsIdempotent() {
        Offre offreCible = offre(100L, 10L);
        Offre offreAutre = offre(200L, 20L);
        Candidature candidatureCible = candidature(1L, 10L, offreAutre);
        Candidature candidatureSurOffreCible = candidature(2L, 20L, offreCible);

        when(offreRepository.findByRecruteurId(10L))
                .thenReturn(List.of(offreCible))
                .thenReturn(List.of());
        when(candidatureRepository.findByUserId(10L))
                .thenReturn(List.of(candidatureCible))
                .thenReturn(List.of());
        when(candidatureRepository.findByOffreIdIn(List.of(100L)))
                .thenReturn(List.of(candidatureSurOffreCible));

        UserDataPurgeService service = new UserDataPurgeService(offreRepository, candidatureRepository);
        Map<String, Long> first = service.purge(10L, false);

        assertEquals(Map.of("candidatures", 2L, "offres", 1L), first);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Candidature>> candidatures = ArgumentCaptor.forClass(Iterable.class);
        verify(candidatureRepository).deleteAll(candidatures.capture());
        Set<Long> deletedCandidatureIds = StreamSupport.stream(candidatures.getValue().spliterator(), false)
                .map(Candidature::getId)
                .collect(Collectors.toSet());
        assertEquals(Set.of(1L, 2L), deletedCandidatureIds);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Offre>> offres = ArgumentCaptor.forClass(Iterable.class);
        verify(offreRepository).deleteAll(offres.capture());
        Set<Long> deletedOffreIds = StreamSupport.stream(offres.getValue().spliterator(), false)
                .map(Offre::getId)
                .collect(Collectors.toSet());
        assertEquals(Set.of(100L), deletedOffreIds);
        assertTrue(deletedOffreIds.stream().noneMatch(id -> id.equals(200L)));

        Map<String, Long> second = service.purge(10L, false);
        assertEquals(Map.of("candidatures", 0L, "offres", 0L), second);
        verify(offreRepository, never()).findByRecruteurId(20L);
    }

    @Test
    void internalEndpointEnforcesToken() throws Exception {
        UserDataPurgeService service = new UserDataPurgeService(offreRepository, candidatureRepository);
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
