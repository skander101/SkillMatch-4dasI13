package tn.esprit.skillmatch.alertes.service;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import tn.esprit.skillmatch.alertes.entity.Notification;
import tn.esprit.skillmatch.alertes.entity.ProcessedEvent;
import tn.esprit.skillmatch.alertes.entity.SequenceCounter;

import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class NotificationMongoCompatibilityTest {
    @Test
    void readsExistingCommunDocumentsAndRetainsTheirTypeAliases() throws Exception {
        var conversions = MongoCustomConversions.create(adapter -> {});
        var context = new MongoMappingContext();
        context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
        context.setInitialEntitySet(Set.of(Notification.class, ProcessedEvent.class, SequenceCounter.class));
        context.afterPropertiesSet();
        var converter = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, context);
        converter.setCustomConversions(conversions);
        converter.afterPropertiesSet();

        var oldDocument = new Document("_id", 42L).append("userId", 22L)
                .append("message", "Ancienne notification").append("lu", false)
                .append("_class", "tn.esprit.skillmatch.commun.entity.Notification");
        Notification notification = converter.read(Notification.class, oldDocument);
        assertEquals(42L, notification.getId());
        assertEquals(22L, notification.getUserId());
        assertEquals("Ancienne notification", notification.getMessage());
        var rewritten = new Document();
        converter.write(notification, rewritten);
        assertEquals(oldDocument.getString("_class"), rewritten.getString("_class"));

        ProcessedEvent event = converter.read(ProcessedEvent.class, new Document("_id", "old-event")
                .append("_class", "tn.esprit.skillmatch.commun.entity.ProcessedEvent"));
        assertEquals("old-event", event.getEventId());
        SequenceCounter counter = converter.read(SequenceCounter.class, new Document("_id", "notification_seq")
                .append("seq", 123L).append("_class", "tn.esprit.skillmatch.commun.entity.SequenceCounter"));
        assertEquals(123L, counter.getSeq());
    }
}
