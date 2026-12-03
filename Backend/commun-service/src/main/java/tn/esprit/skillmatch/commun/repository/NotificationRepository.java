package tn.esprit.skillmatch.commun.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillmatch.commun.entity.Notification;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByDateDesc(Long userId);

    List<Notification> findByUserIdAndLuFalse(Long userId);

    Optional<Notification> findFirstByUserIdAndLienAndLuFalseOrderByDateDesc(Long userId, String lien);
}
