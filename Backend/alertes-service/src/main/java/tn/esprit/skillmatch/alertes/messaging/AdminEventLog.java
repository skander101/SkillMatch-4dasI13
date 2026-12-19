package tn.esprit.skillmatch.alertes.messaging;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.alertes.dto.AdminEventResponse;

import java.io.IOException;
import java.time.Instant;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Journal en mémoire des derniers événements RabbitMQ traités, exposé au back-office
 * via un flux SSE. Les résumés ne contiennent jamais le contenu des messages privés.
 */
@Component
public class AdminEventLog {

    private static final Logger log = LoggerFactory.getLogger(AdminEventLog.class);
    static final int MAX_EVENTS = 50;
    static final long EMITTER_TIMEOUT_MS = 30 * 60 * 1000L;
    static final long HEARTBEAT_SECONDS = 25L;

    private final Deque<AdminEventResponse> events = new ConcurrentLinkedDeque<>();
    private final Set<SseEmitter> emitters = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "admin-events-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public AdminEventLog() {
        heartbeat.scheduleAtFixedRate(this::sendHeartbeat, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    public void record(String eventId, String type, String source, Long recipientId, String summary, String result) {
        AdminEventResponse event = new AdminEventResponse(
                eventId,
                type == null || type.isBlank() ? "UNKNOWN" : type,
                source,
                recipientId,
                summary,
                Instant.now(),
                result
        );
        events.addFirst(event);
        while (events.size() > MAX_EVENTS) {
            events.removeLast();
        }
        Set<SseEmitter> current = Set.copyOf(emitters);
        for (SseEmitter emitter : current) {
            try {
                sendToEmitter(emitter, "event", event);
            } catch (Exception exception) {
                log.warn("Admin SSE push failed : {}", exception.getMessage());
                drop(emitter);
            }
        }
    }

    public List<AdminEventResponse> recent() {
        return List.copyOf(events);
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        emitters.add(emitter);
        Runnable cleanup = () -> drop(emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        try {
            sendToEmitter(emitter, "connected", java.util.Map.of("ok", true));
            for (AdminEventResponse event : events) {
                sendToEmitter(emitter, "event", event);
            }
        } catch (Exception exception) {
            drop(emitter);
        }
        return emitter;
    }

    /** Point d'extension pour les tests : envoie un événement SSE nommé. */
    void sendToEmitter(SseEmitter emitter, String eventName, Object payload) throws IOException {
        emitter.send(SseEmitter.event().name(eventName).data(payload, MediaType.APPLICATION_JSON));
    }

    private void sendHeartbeat() {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception exception) {
                drop(emitter);
            }
        }
    }

    private void drop(SseEmitter emitter) {
        if (emitters.remove(emitter)) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // La connexion est déjà terminée.
            }
        }
    }

    int eventCount() {
        return events.size();
    }

    int emitterCount() {
        return emitters.size();
    }

    @PreDestroy
    public void shutdown() {
        heartbeat.shutdownNow();
        emitters.forEach(this::drop);
        emitters.clear();
    }
}
