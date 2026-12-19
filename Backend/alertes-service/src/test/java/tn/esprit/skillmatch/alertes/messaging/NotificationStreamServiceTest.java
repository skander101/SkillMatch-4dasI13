package tn.esprit.skillmatch.alertes.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.alertes.dto.NotificationResponse;
import tn.esprit.skillmatch.alertes.entity.Canal;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationStreamServiceTest {

    private RecordingStreamService service;

    @BeforeEach
    void setUp() {
        service = new RecordingStreamService();
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    @Test
    void pushesNotificationAndUnreadCountToSubscribedUser() {
        service.register(11L, new SseEmitter());

        service.publishNotification(11L, new NotificationResponse(
                1L, 11L, "ApplicationSubmitted", "Message", Canal.IN_APP, false,
                LocalDateTime.now(), "/candidatures", "Nouvelle candidature", null, null));
        service.publishUnreadCount(11L, 3L);

        assertEquals(List.of("notification", "unread-count"), service.events);
        assertEquals(2, service.payloads.size());
    }

    @Test
    void ignoresPushesWithoutSubscriber() {
        service.publishUnreadCount(99L, 1L);

        assertTrue(service.events.isEmpty());
    }

    @Test
    void removesEmitterWhenPushFails() {
        service.failOn = "notification";
        service.register(11L, new SseEmitter());

        service.publishNotification(11L, new NotificationResponse(
                1L, 11L, "ApplicationSubmitted", "Message", Canal.IN_APP, false,
                LocalDateTime.now(), "/candidatures", "Nouvelle candidature", null, null));

        assertEquals(0, service.emitterCount(11L));
        assertTrue(service.events.isEmpty());
    }

    private static final class RecordingStreamService extends NotificationStreamService {
        private final List<String> events = new CopyOnWriteArrayList<>();
        private final List<Object> payloads = new CopyOnWriteArrayList<>();
        private String failOn;

        @Override
        void sendToEmitter(SseEmitter emitter, String eventName, Object payload) throws IOException {
            if (eventName.equals(failOn)) {
                throw new IOException("boom");
            }
            events.add(eventName);
            payloads.add(payload);
        }
    }
}
