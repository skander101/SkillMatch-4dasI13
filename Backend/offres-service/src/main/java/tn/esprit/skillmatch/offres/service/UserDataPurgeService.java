package tn.esprit.skillmatch.offres.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.offres.entity.Candidature;
import tn.esprit.skillmatch.offres.entity.Offre;
import tn.esprit.skillmatch.offres.repository.CandidatureRepository;
import tn.esprit.skillmatch.offres.repository.OffreRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserDataPurgeService {

    private final OffreRepository offreRepository;
    private final CandidatureRepository candidatureRepository;

    public UserDataPurgeService(OffreRepository offreRepository,
                                CandidatureRepository candidatureRepository) {
        this.offreRepository = offreRepository;
        this.candidatureRepository = candidatureRepository;
    }

    @Transactional
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        List<Offre> offres = offreRepository.findByRecruteurId(userId);
        List<Long> offreIds = offres.stream().map(Offre::getId).toList();

        Map<Long, Candidature> candidatures = new LinkedHashMap<>();
        candidatureRepository.findByUserId(userId)
                .forEach(candidature -> candidatures.put(candidature.getId(), candidature));
        if (!offreIds.isEmpty()) {
            candidatureRepository.findByOffreIdIn(offreIds)
                    .forEach(candidature -> candidatures.put(candidature.getId(), candidature));
        }

        if (!dryRun) {
            if (!candidatures.isEmpty()) {
                candidatureRepository.deleteAll(candidatures.values());
                candidatureRepository.flush();
            }
            if (!offres.isEmpty()) {
                offreRepository.deleteAll(offres);
                offreRepository.flush();
            }
        }

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("candidatures", (long) candidatures.size());
        counts.put("offres", (long) offres.size());
        return counts;
    }
}
