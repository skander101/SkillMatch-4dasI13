package tn.esprit.skillmatch.alertes.repository.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.alertes.entity.Notification;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends MongoRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByDateDesc(Long userId);

    List<Notification> findByUserIdAndLuFalse(Long userId);

    Optional<Notification> findFirstByUserIdAndLienAndLuFalseOrderByDateDesc(Long userId, String lien);

    long countByUserId(Long userId);

    long countByUserIdAndLuFalse(Long userId);

    long deleteByUserId(Long userId);
}
