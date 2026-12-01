package tn.esprit.skillmatch.commun.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillmatch.commun.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, Long> {

    boolean existsByEventId(String eventId);
}
