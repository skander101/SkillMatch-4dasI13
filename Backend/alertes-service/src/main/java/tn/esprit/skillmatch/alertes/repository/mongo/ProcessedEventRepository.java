package tn.esprit.skillmatch.alertes.repository.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.alertes.entity.ProcessedEvent;

public interface ProcessedEventRepository extends MongoRepository<ProcessedEvent, String> {

}
