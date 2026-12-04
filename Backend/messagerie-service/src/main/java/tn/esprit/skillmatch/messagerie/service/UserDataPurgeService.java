package tn.esprit.skillmatch.messagerie.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.messagerie.entity.AuditLog;
import tn.esprit.skillmatch.messagerie.entity.Conversation;
import tn.esprit.skillmatch.messagerie.entity.Message;
import tn.esprit.skillmatch.messagerie.entity.Signalement;
import tn.esprit.skillmatch.messagerie.entity.SuspensionEnvoi;
import tn.esprit.skillmatch.messagerie.repository.AuditLogRepository;
import tn.esprit.skillmatch.messagerie.repository.ConversationRepository;
import tn.esprit.skillmatch.messagerie.repository.MessageRepository;
import tn.esprit.skillmatch.messagerie.repository.SignalementRepository;
import tn.esprit.skillmatch.messagerie.repository.SuspensionEnvoiRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class UserDataPurgeService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final SignalementRepository signalementRepository;
    private final AuditLogRepository auditLogRepository;
    private final SuspensionEnvoiRepository suspensionEnvoiRepository;

    public UserDataPurgeService(ConversationRepository conversationRepository,
                                MessageRepository messageRepository,
                                SignalementRepository signalementRepository,
                                AuditLogRepository auditLogRepository,
                                SuspensionEnvoiRepository suspensionEnvoiRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.signalementRepository = signalementRepository;
        this.auditLogRepository = auditLogRepository;
        this.suspensionEnvoiRepository = suspensionEnvoiRepository;
    }

    @Transactional
    public Map<String, Long> purge(Long userId, boolean dryRun) {
        List<Conversation> conversations = conversationRepository.findByParticipantId(userId.toString());

        Map<String, Conversation> conversationsASupprimer = new LinkedHashMap<>();
        List<Conversation> groupesAQuitter = new ArrayList<>();
        for (Conversation conversation : conversations) {
            List<Long> restants = conversation.getParticipantIds().stream()
                    .filter(participant -> !participant.equals(userId))
                    .toList();
            boolean creeParUtilisateur = userId.equals(conversation.getCandidatUserId());
            boolean supprimer = !conversation.estGroupe() || creeParUtilisateur || restants.isEmpty();
            if (supprimer) {
                conversationsASupprimer.put(conversation.getId(), conversation);
            } else {
                groupesAQuitter.add(conversation);
            }
        }

        Map<String, Message> messages = new LinkedHashMap<>();
        for (Conversation conversation : conversationsASupprimer.values()) {
            messageRepository.findByConversationIdOrderByDateAsc(conversation.getId())
                    .forEach(message -> messages.put(message.getId(), message));
        }
        messageRepository.findBySenderId(userId)
                .forEach(message -> messages.put(message.getId(), message));

        Set<String> conversationIds = new LinkedHashSet<>(conversationsASupprimer.keySet());
        Set<String> messageIds = new LinkedHashSet<>(messages.keySet());

        Map<String, Signalement> signalements = new LinkedHashMap<>();
        signalementRepository.findByAuteurSignalementId(userId)
                .forEach(signalement -> signalements.put(signalement.getId(), signalement));
        if (!conversationIds.isEmpty()) {
            signalementRepository.findByConversationIdIn(conversationIds)
                    .forEach(signalement -> signalements.put(signalement.getId(), signalement));
        }
        if (!messageIds.isEmpty()) {
            signalementRepository.findByMessageIdIn(messageIds)
                    .forEach(signalement -> signalements.put(signalement.getId(), signalement));
        }

        Map<String, AuditLog> auditLogs = new LinkedHashMap<>();
        auditLogRepository.findByActeurId(userId)
                .forEach(auditLog -> auditLogs.put(auditLog.getId(), auditLog));
        if (!conversationIds.isEmpty()) {
            auditLogRepository.findByConversationIdIn(conversationIds)
                    .forEach(auditLog -> auditLogs.put(auditLog.getId(), auditLog));
        }

        List<SuspensionEnvoi> suspensions = suspensionEnvoiRepository.findByUserId(userId);

        if (!dryRun) {
            if (!signalements.isEmpty()) {
                signalementRepository.deleteAll(signalements.values());
            }
            if (!auditLogs.isEmpty()) {
                auditLogRepository.deleteAll(auditLogs.values());
            }
            if (!suspensions.isEmpty()) {
                suspensionEnvoiRepository.deleteAll(suspensions);
            }
            if (!messages.isEmpty()) {
                messageRepository.deleteAll(messages.values());
                messageRepository.flush();
            }
            if (!conversationsASupprimer.isEmpty()) {
                conversationRepository.deleteAll(conversationsASupprimer.values());
                conversationRepository.flush();
            }
            for (Conversation conversation : groupesAQuitter) {
                conversation.getParticipantIds().removeIf(participant -> participant.equals(userId));
                if (conversation.getOrdreParticipants() != null) {
                    conversation.getOrdreParticipants().removeIf(participant -> participant.equals(userId));
                }
                conversationRepository.save(conversation);
            }
        }

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("conversations", (long) conversationsASupprimer.size());
        counts.put("messages", (long) messages.size());
        counts.put("signalements", (long) signalements.size());
        counts.put("auditLogs", (long) auditLogs.size());
        counts.put("suspensions", (long) suspensions.size());
        return counts;
    }
}
