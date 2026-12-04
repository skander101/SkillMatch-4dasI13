package tn.esprit.skillmatch.entreprises.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.entreprises.entity.AvisEntreprise;
import tn.esprit.skillmatch.entreprises.entity.Entreprise;
import tn.esprit.skillmatch.entreprises.entity.StatutModeration;
import tn.esprit.skillmatch.entreprises.repository.AvisEntrepriseRepository;
import tn.esprit.skillmatch.entreprises.repository.EntrepriseRepository;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class UserDataPurgeService {

    private final EntrepriseRepository entrepriseRepository;
    private final AvisEntrepriseRepository avisEntrepriseRepository;

    public UserDataPurgeService(EntrepriseRepository entrepriseRepository,
                                AvisEntrepriseRepository avisEntrepriseRepository) {
        this.entrepriseRepository = entrepriseRepository;
        this.avisEntrepriseRepository = avisEntrepriseRepository;
    }

    @Transactional
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        Optional<Entreprise> entrepriseProprietaire = entrepriseRepository.findByRecruteurId(userId);

        Map<Long, AvisEntreprise> avis = new LinkedHashMap<>();
        avisEntrepriseRepository.findByUtilisateurId(userId)
                .forEach(value -> avis.put(value.getId(), value));
        entrepriseProprietaire.ifPresent(entreprise ->
                avisEntrepriseRepository.findByEntreprise_Id(entreprise.getId())
                        .forEach(value -> avis.put(value.getId(), value)));

        Long entrepriseProprietaireId = entrepriseProprietaire.map(Entreprise::getId).orElse(null);
        Set<Long> entreprisesARecalculer = new LinkedHashSet<>();
        for (AvisEntreprise value : avis.values()) {
            Long entrepriseId = value.getEntreprise().getId();
            if (entrepriseProprietaireId == null || !entrepriseProprietaireId.equals(entrepriseId)) {
                entreprisesARecalculer.add(entrepriseId);
            }
        }

        if (!dryRun) {
            if (!avis.isEmpty()) {
                avisEntrepriseRepository.deleteAll(avis.values());
                avisEntrepriseRepository.flush();
            }
            entreprisesARecalculer.forEach(this::recalculerNoteMoyenne);
            entrepriseProprietaire.ifPresent(entrepriseRepository::delete);
        }

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("avis", (long) avis.size());
        counts.put("entreprises", entrepriseProprietaire.isPresent() ? 1L : 0L);
        return counts;
    }

    private void recalculerNoteMoyenne(Long entrepriseId) {
        Entreprise entreprise = entrepriseRepository.findById(entrepriseId).orElse(null);
        if (entreprise == null) {
            return;
        }
        double moyenne = avisEntrepriseRepository
                .findByEntreprise_IdAndStatut(entrepriseId, StatutModeration.PUBLIE)
                .stream()
                .mapToInt(AvisEntreprise::getNote)
                .average()
                .orElse(0.0);
        entreprise.setNoteMoyenne(Math.round(moyenne * 100.0) / 100.0);
        entrepriseRepository.save(entreprise);
    }
}
