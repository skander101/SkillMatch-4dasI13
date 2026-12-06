package tn.esprit.skillmatch.messagerie.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.messagerie.entity.SuspensionEnvoi;

import java.util.List;

public interface SuspensionEnvoiRepository extends MongoRepository<SuspensionEnvoi, String> {
    boolean existsByUserIdAndActiveTrue(Long userId);
    List<SuspensionEnvoi> findByUserIdAndActiveTrue(Long userId);
    List<SuspensionEnvoi> findByUserId(Long userId);
}
