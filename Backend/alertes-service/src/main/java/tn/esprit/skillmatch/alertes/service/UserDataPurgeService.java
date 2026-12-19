package tn.esprit.skillmatch.alertes.service;

import org.springframework.stereotype.Service;
import tn.esprit.skillmatch.alertes.repository.mongo.NotificationRepository;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.alertes.repository.AlerteEmploiRepository;
import tn.esprit.skillmatch.alertes.repository.OffreSauvegardeeRepository;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class UserDataPurgeService {

    private final NotificationRepository notificationRepository;
    private final AlerteEmploiRepository alerteRepository;
    private final OffreSauvegardeeRepository favoriRepository;

    public UserDataPurgeService(
            AlerteEmploiRepository alerteRepository,
            OffreSauvegardeeRepository favoriRepository, NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
        this.alerteRepository = alerteRepository;
        this.favoriRepository = favoriRepository;
    }

    @Transactional
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        long alertes = dryRun ? alerteRepository.countByUserId(userId) : alerteRepository.deleteByUserId(userId);
        long favoris = dryRun ? favoriRepository.countByUserId(userId) : favoriRepository.deleteByUserId(userId);
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("alertes", alertes);
        counts.put("favoris", favoris);
        counts.put("notifications", dryRun ? notificationRepository.countByUserId(userId)
                : notificationRepository.deleteByUserId(userId));
        return counts;
    }
}
