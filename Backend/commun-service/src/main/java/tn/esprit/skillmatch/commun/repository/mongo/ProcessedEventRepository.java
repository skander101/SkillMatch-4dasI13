package tn.esprit.skillmatch.commun.repository.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.commun.entity.ProcessedEvent;

public interface ProcessedEventRepository extends MongoRepository<ProcessedEvent, String> {

}
