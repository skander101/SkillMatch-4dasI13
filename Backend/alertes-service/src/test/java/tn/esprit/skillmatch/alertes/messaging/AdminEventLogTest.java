package tn.esprit.skillmatch.alertes.messaging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.alertes.dto.AdminEventResponse;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminEventLogTest {

    private RecordingAdminEventLog log;

    @BeforeEach
    void setUp() {
        log = new RecordingAdminEventLog();
    }

    @AfterEach
    void tearDown() {
        log.shutdown();
    }

    @Test
    void keepsNewestEventsFirstAndCapsHistory() {
        for (int i = 0; i < AdminEventLog.MAX_EVENTS + 5; i++) {
            log.record("evt-" + i, "StatusChanged", "offres-service", 22L, "Candidature", "created");
        }

        List<AdminEventResponse> recent = log.recent();
        assertEquals(AdminEventLog.MAX_EVENTS, recent.size());
        assertEquals("evt-" + (AdminEventLog.MAX_EVENTS + 4), recent.get(0).eventId());
        assertEquals(AdminEventLog.MAX_EVENTS, log.eventCount());
    }

    @Test
    void broadcastsRecordedEventsToSubscribers() {
        log.subscribe();

        log.record("evt-1", "TestPassed", "tests-service", 11L, "Test réussi", "created");

        assertTrue(log.events.contains("event"));
        assertTrue(log.payloads.stream()
                .filter(AdminEventResponse.class::isInstance)
                .map(AdminEventResponse.class::cast)
                .anyMatch(event -> "evt-1".equals(event.eventId()) && event.recipientId().equals(11L)));
    }

    @Test
    void removesEmitterWhenBroadcastFails() {
        log.failOn = "event";
        log.subscribe();

        log.record("evt-1", "TestPassed", "tests-service", 11L, "Test réussi", "created");

        assertEquals(0, log.emitterCount());
    }

    private static final class RecordingAdminEventLog extends AdminEventLog {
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
