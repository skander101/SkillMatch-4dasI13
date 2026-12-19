package tn.esprit.skillmatch.alertes.messaging;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.alertes.dto.NotificationResponse;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Registre en mémoire des connexions SSE des notifications, une par utilisateur.
 * Plusieurs connections par utilisateur sont autorisées. Une panne d'envoi retire
 * uniquement l'emitter concerné, sans jamais faire échouer l'appelant (listener RabbitMQ).
 */
@Service
public class NotificationStreamService {

    private static final Logger log = LoggerFactory.getLogger(NotificationStreamService.class);
    static final long EMITTER_TIMEOUT_MS = 30 * 60 * 1000L;
    static final long HEARTBEAT_SECONDS = 25L;

    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "notification-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public NotificationStreamService() {
        heartbeat.scheduleAtFixedRate(this::sendHeartbeat, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    public SseEmitter subscribe(Long userId) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        register(userId, emitter);
        try {
            sendToEmitter(emitter, "connected", Map.of("ok", true));
        } catch (Exception exception) {
            remove(userId, emitter);
            complete(emitter);
        }
        return emitter;
    }

    void register(Long userId, SseEmitter emitter) {
        emitters.computeIfAbsent(userId, id -> ConcurrentHashMap.newKeySet()).add(emitter);
        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
    }

    /** Point d'extension pour les tests : envoie un événement SSE nommé. */
    void sendToEmitter(SseEmitter emitter, String eventName, Object payload) throws IOException {
        emitter.send(SseEmitter.event().name(eventName).data(payload, MediaType.APPLICATION_JSON));
    }

    public void publishNotification(Long userId, NotificationResponse notification) {
        publish(userId, "notification", notification);
    }

    public void publishUnreadCount(Long userId, long count) {
        publish(userId, "unread-count", Map.of("count", count));
    }

    private void publish(Long userId, String eventName, Object payload) {
        if (userId == null) {
            return;
        }
        Set<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null) {
            return;
        }
        for (SseEmitter emitter : userEmitters) {
            try {
                sendToEmitter(emitter, eventName, payload);
            } catch (Exception exception) {
                log.warn("SSE push failed userId={} event={} : {}", userId, eventName, exception.getMessage());
                remove(userId, emitter);
                complete(emitter);
            }
        }
    }

    private void sendHeartbeat() {
        emitters.forEach((userId, userEmitters) -> {
            for (SseEmitter emitter : userEmitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (Exception exception) {
                    remove(userId, emitter);
                    complete(emitter);
                }
            }
        });
    }

    private void remove(Long userId, SseEmitter emitter) {
        Set<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null) {
            return;
        }
        userEmitters.remove(emitter);
        if (userEmitters.isEmpty()) {
            emitters.remove(userId, userEmitters);
        }
    }

    private void complete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // La connexion est déjà terminée.
        }
    }

    int emitterCount(Long userId) {
        Set<SseEmitter> userEmitters = emitters.get(userId);
        return userEmitters == null ? 0 : userEmitters.size();
    }

    @PreDestroy
    public void shutdown() {
        heartbeat.shutdownNow();
        emitters.forEach((userId, userEmitters) -> userEmitters.forEach(this::complete));
        emitters.clear();
    }
}
