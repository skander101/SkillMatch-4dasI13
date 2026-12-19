package tn.esprit.skillmatch.commun.service;

import org.springframework.stereotype.Service;
import java.util.Map;

/** User accounts are retained by the development reset; notifications belong to alertes-service. */
@Service
public class UserDataPurgeService {
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        return Map.of();
    }
}