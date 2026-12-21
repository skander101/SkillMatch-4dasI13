package tn.esprit.skillmatch.messagerie.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.messagerie.dto.MessageResponse;

import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Registre en mémoire des connexions SSE par utilisateur.
 * Diffusion best-effort : une connexion morte est retirée sans impacter les autres.
 */
@Service
public class MessageStreamService {

    private static final Logger log = LoggerFactory.getLogger(MessageStreamService.class);
    private static final long EMITTER_TIMEOUT_MS = 30 * 60 * 1000L;
    private static final long HEARTBEAT_SECONDS = 20L;

    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "message-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public MessageStreamService() {
        heartbeat.scheduleAtFixedRate(this::sendHeartbeat, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    public SseEmitter subscribe(Long userId) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        emitters.computeIfAbsent(userId, id -> ConcurrentHashMap.newKeySet()).add(emitter);

        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException exception) {
            cleanup.run();
        }
        return emitter;
    }

    public void broadcastAfterCommit(Collection<Long> userIds, MessageResponse message) {
        if (userIds == null || message == null) {
            return;
        }
        Collection<Long> recipients = new LinkedHashSet<>(userIds);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    broadcast(recipients, message);
                }
            });
        } else {
            broadcast(recipients, message);
        }
    }

    public void broadcast(Collection<Long> userIds, MessageResponse message) {
        if (userIds == null || message == null) {
            return;
        }
        for (Long userId : new LinkedHashSet<>(userIds)) {
            Set<SseEmitter> userEmitters = emitters.get(userId);
            if (userEmitters == null) {
                continue;
            }
            for (SseEmitter emitter : userEmitters) {
                try {
                    emitter.send(SseEmitter.event()
                            .id(message.id())
                            .name("message")
                            .data(message, MediaType.APPLICATION_JSON));
                } catch (Exception exception) {
                    remove(userId, emitter);
                    try {
                        emitter.complete();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }
    // Transmet le nouveau message aux utilisateurs abonnés au flux SSE.
    private void sendHeartbeat() {
        emitters.forEach((userId, userEmitters) -> {
            for (SseEmitter emitter : userEmitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (Exception exception) {
                    remove(userId, emitter);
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

    @PreDestroy
    void shutdown() {
        heartbeat.shutdownNow();
        emitters.forEach((userId, userEmitters) -> userEmitters.forEach(emitter -> {
            try {
                emitter.complete();
            } catch (Exception exception) {
                log.debug("Fermeture SSE impossible pour userId={}", userId, exception);
            }
        }));
        emitters.clear();
    }
}
