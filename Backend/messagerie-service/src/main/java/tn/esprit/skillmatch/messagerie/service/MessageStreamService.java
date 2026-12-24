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
    /**
     * Initialise le service et démarre l'envoi périodique
     * des signaux de maintien de connexion (heartbeat).
     */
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
    /**
     * Crée une connexion SSE pour un utilisateur et l'ajoute
     * à la liste des connexions actives.
     * Configure également le nettoyage en cas de fermeture,
     * d'expiration ou d'erreur de connexion.
     *
     * @param
     * userIds identifiant de l'utilisateur
     * @return connexion SSE créée
     */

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
    /**
     * Programme la diffusion du message après la validation
     * de la transaction en base de données.
     * Cela évite d'envoyer une notification avant la sauvegarde définitive.
     *
     * @param userIds liste des utilisateurs destinataires
     * @param message message à diffuser
     */
    /**
     * Diffuse un événement SSE contenant le nouveau message
     * aux connexions actives des utilisateurs destinataires.
     *
     * @param userIds liste des utilisateurs destinataires
     * @param message message à transmettre
     */
    public void broadcast(Collection<Long> userIds, MessageResponse message) {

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
    }/**
     * Diffuse un événement SSE contenant le nouveau message
     * à toutes les connexions actives des utilisateurs destinataires.
     * Les connexions défaillantes sont supprimées automatiquement.
     *
     * @param userIds liste des utilisateurs destinataires
     * @param message message à transmettre
     */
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
    }/**
     * Envoie périodiquement un signal de maintien de connexion
     * aux clients SSE afin de détecter les connexions interrompues.
     */

    private void remove(Long userId, SseEmitter emitter) {
        Set<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null) {
            return;
        }
        userEmitters.remove(emitter);
        if (userEmitters.isEmpty()) {
            emitters.remove(userId, userEmitters);
        }
    }/**
     * Supprime une connexion SSE et retire l'utilisateur du registre
     * lorsqu'il ne possède plus aucune connexion active.
     *
     * @param userId identifiant de l'utilisateur
     * @param emitter connexion à supprimer
     */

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
    }/**
     * Arrête le service lors de sa destruction :
     * interrompt le heartbeat, ferme les connexions SSE
     * et libère les ressources utilisées.
     */
}
/**
 * Service responsable de la gestion des connexions SSE (Server-Sent Events).
 * Il permet aux utilisateurs connectés de recevoir les nouveaux messages
 * en temps réel, sans actualiser la page.
 * Les connexions sont conservées en mémoire et les connexions interrompues
 * sont automatiquement supprimées.
 */
