package tn.esprit.skillmatch.commun.service;

import org.springframework.stereotype.Service;
import tn.esprit.skillmatch.commun.repository.mongo.NotificationRepository;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class UserDataPurgeService {

    private final NotificationRepository notificationRepository;

    public UserDataPurgeService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    public Map<String, Long> purge(Long userId, boolean dryRun) {
        long notifications = dryRun
                ? notificationRepository.countByUserId(userId)
                : notificationRepository.deleteByUserId(userId);

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("notifications", notifications);
        return counts;
    }
}
