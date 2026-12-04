package tn.esprit.skillmatch.entreprises.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.skillmatch.entreprises.controller.InternalPurgeController;
import tn.esprit.skillmatch.entreprises.entity.AvisEntreprise;
import tn.esprit.skillmatch.entreprises.entity.Entreprise;
import tn.esprit.skillmatch.entreprises.entity.StatutModeration;
import tn.esprit.skillmatch.entreprises.repository.AvisEntrepriseRepository;
import tn.esprit.skillmatch.entreprises.repository.EntrepriseRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {

    @Mock
    EntrepriseRepository entrepriseRepository;

    @Mock
    AvisEntrepriseRepository avisEntrepriseRepository;

    private Entreprise entreprise(Long id, Long recruteurId, double note) {
        Entreprise entreprise = new Entreprise("Nom", "Secteur", "Ville", "Description");
        entreprise.setId(id);
        entreprise.setRecruteurId(recruteurId);
        entreprise.setNoteMoyenne(note);
        return entreprise;
    }

    private AvisEntreprise avis(Long id, Long utilisateurId, Entreprise entreprise, int note) {
        AvisEntreprise avis = new AvisEntreprise();
        avis.setId(id);
        avis.setUtilisateurId(utilisateurId);
        avis.setEntreprise(entreprise);
        avis.setNote(note);
        avis.setStatut(StatutModeration.PUBLIE);
        return avis;
    }

    @Test
    void dryRunCountsTargetWithoutDeletingOrRecalculating() {
        Entreprise cible = entreprise(100L, 10L, 4.0);
        Entreprise autre = entreprise(200L, 20L, 5.0);
        AvisEntreprise avisCibleSurAutre = avis(1L, 10L, autre, 3);
        AvisEntreprise avisAutreSurCible = avis(2L, 20L, cible, 4);
        AvisEntreprise avisCibleSurCible = avis(3L, 10L, cible, 5);

        when(entrepriseRepository.findByRecruteurId(10L)).thenReturn(Optional.of(cible));
        when(avisEntrepriseRepository.findByUtilisateurId(10L))
                .thenReturn(List.of(avisCibleSurAutre, avisCibleSurCible));
        when(avisEntrepriseRepository.findByEntreprise_Id(100L))
                .thenReturn(List.of(avisAutreSurCible, avisCibleSurCible));

        UserDataPurgeService service = new UserDataPurgeService(entrepriseRepository, avisEntrepriseRepository);
        Map<String, Long> counts = service.purge(10L, true);

        assertEquals(Map.of("avis", 3L, "entreprises", 1L), counts);
        verify(avisEntrepriseRepository, never()).deleteAll(any(Iterable.class));
        verify(entrepriseRepository, never()).delete(any());
        verify(entrepriseRepository, never()).save(any());
        assertEquals(5.0, autre.getNoteMoyenne());
        verify(entrepriseRepository, never()).findByRecruteurId(20L);
    }

    @Test
    void realRunDeletesOnlyTargetDataRecalculatesAffectedCompaniesAndIsIdempotent() {
        Entreprise cible = entreprise(100L, 10L, 4.0);
        Entreprise autre = entreprise(200L, 20L, 5.0);
        AvisEntreprise avisCibleSurAutre = avis(1L, 10L, autre, 3);
        AvisEntreprise avisAutreSurCible = avis(2L, 20L, cible, 4);
        AvisEntreprise avisCibleSurCible = avis(3L, 10L, cible, 5);
        AvisEntreprise avisRestantSurAutre = avis(4L, 30L, autre, 5);

        when(entrepriseRepository.findByRecruteurId(10L))
                .thenReturn(Optional.of(cible))
                .thenReturn(Optional.empty());
        when(avisEntrepriseRepository.findByUtilisateurId(10L))
                .thenReturn(List.of(avisCibleSurAutre, avisCibleSurCible))
                .thenReturn(List.of());
        when(avisEntrepriseRepository.findByEntreprise_Id(100L))
                .thenReturn(List.of(avisAutreSurCible, avisCibleSurCible));
        when(avisEntrepriseRepository.findByEntreprise_IdAndStatut(200L, StatutModeration.PUBLIE))
                .thenReturn(List.of(avisRestantSurAutre));
        when(entrepriseRepository.findById(200L)).thenReturn(Optional.of(autre));

        UserDataPurgeService service = new UserDataPurgeService(entrepriseRepository, avisEntrepriseRepository);
        Map<String, Long> first = service.purge(10L, false);

        assertEquals(Map.of("avis", 3L, "entreprises", 1L), first);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<AvisEntreprise>> avisSupprimes = ArgumentCaptor.forClass(Iterable.class);
        verify(avisEntrepriseRepository).deleteAll(avisSupprimes.capture());
        Set<Long> ids = StreamSupport.stream(avisSupprimes.getValue().spliterator(), false)
                .map(AvisEntreprise::getId)
                .collect(Collectors.toSet());
        assertEquals(Set.of(1L, 2L, 3L), ids);

        verify(entrepriseRepository).save(autre);
        assertEquals(5.0, autre.getNoteMoyenne());
        verify(entrepriseRepository).delete(cible);

        Map<String, Long> second = service.purge(10L, false);
        assertEquals(Map.of("avis", 0L, "entreprises", 0L), second);
        verify(entrepriseRepository, never()).findByRecruteurId(20L);
    }

    @Test
    void internalEndpointEnforcesToken() throws Exception {
        UserDataPurgeService service = new UserDataPurgeService(entrepriseRepository, avisEntrepriseRepository);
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
