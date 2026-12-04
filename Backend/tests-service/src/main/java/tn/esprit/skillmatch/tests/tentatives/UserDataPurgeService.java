package tn.esprit.skillmatch.tests.tentatives;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class UserDataPurgeService {

    private final ResultatTestRepository resultatTestRepository;

    public UserDataPurgeService(ResultatTestRepository resultatTestRepository) {
        this.resultatTestRepository = resultatTestRepository;
    }

    @Transactional
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        long resultats = dryRun
                ? resultatTestRepository.countByCandidatId(userId)
                : resultatTestRepository.deleteByCandidatId(userId);

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("resultats", resultats);
        return counts;
    }
}
