package tn.esprit.skillmatch.commun.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;
import tn.esprit.skillmatch.commun.entity.Notification;
import tn.esprit.skillmatch.commun.entity.ProcessedEvent;

@Component
@ConditionalOnProperty(name = "commun.mongo.ensure-indexes", havingValue = "true", matchIfMissing = true)
public class MongoIndexInitializer {

    private static final Logger log = LoggerFactory.getLogger(MongoIndexInitializer.class);

    private final MongoTemplate mongoTemplate;

    public MongoIndexInitializer(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ensureIndexes() {
        try {
            mongoTemplate.indexOps(Notification.class).ensureIndex(new Index()
                    .on("userId", Sort.Direction.ASC)
                    .on("lu", Sort.Direction.ASC)
                    .on("date", Sort.Direction.DESC)
                    .named("notif_user_lu_date"));
            mongoTemplate.indexOps(ProcessedEvent.class).ensureIndex(new Index()
                    .on("eventId", Sort.Direction.ASC)
                    .unique()
                    .named("uk_processed_event_event_id"));
            log.info("MongoDB indexes ensured for notifications and processed_events");
        } catch (Exception exception) {
            log.warn("MongoDB index initialization skipped: {}", exception.getMessage());
        }
    }
}
