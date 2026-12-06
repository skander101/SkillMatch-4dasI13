package tn.esprit.skillmatch.messagerie.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.skillmatch.messagerie.controller.InternalPurgeController;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UserDataPurgeServiceTest {

    @Mock
    ConversationRepository conversationRepository;

    @Mock
    MessageRepository messageRepository;

    @Mock
    SignalementRepository signalementRepository;

    @Mock
    AuditLogRepository auditLogRepository;

    @Mock
    SuspensionEnvoiRepository suspensionEnvoiRepository;

    private UserDataPurgeService service() {
        return new UserDataPurgeService(conversationRepository, messageRepository, signalementRepository,
                auditLogRepository, suspensionEnvoiRepository);
    }

    private Conversation direct(String id, Long createur) {
        return new Conversation(id, List.of(10L, 20L), createur);
    }

    private Conversation groupe(String id, List<Long> participants, Long createur) {
        return new Conversation(id, participants, createur, "Groupe " + id, Conversation.Type.GROUPE);
    }

    private Message message(String id, Conversation conversation, Long sender) {
        return new Message(id, "contenu", LocalDateTime.now(), conversation.getId(), sender);
    }

    private Signalement signalement(String id) {
        return new Signalement(id, "conv", "msg", 10L, 20L, "SPAM", null, LocalDateTime.now());
    }

    private AuditLog audit(String id) {
        return new AuditLog(id, "conv", "msg", null, 10L, "Nom", "CANDIDAT",
                "ACTION", null, LocalDateTime.now());
    }

    private SuspensionEnvoi suspension() {
        return new SuspensionEnvoi("susp-1", 10L, "conv", "motif", 1L, LocalDateTime.now());
    }

    @Test
    void dryRunCountsWithoutDeletingOrModifyingGroups() {
        Conversation direct = direct("d1", 10L);
        Conversation groupeMembre = groupe("g1", List.of(10L, 20L, 30L), 20L);
        Conversation groupeCree = groupe("g2", List.of(10L, 20L, 30L), 10L);
        Conversation groupeDernier = groupe("g3", List.of(10L), 20L);
        Conversation autreConversation = direct("c9", 20L);

        Message m1 = message("m1", direct, 20L);
        Message m2 = message("m2", groupeCree, 20L);
        Message m3 = message("m3", groupeMembre, 10L);
        Message m5 = message("m5", autreConversation, 10L);

        when(conversationRepository.findByParticipantIdsContainingOrderByDernierMessageAtDescDateCreationDesc(10L))
                .thenReturn(List.of(direct, groupeMembre, groupeCree, groupeDernier));
        when(messageRepository.findByConversationIdOrderByDateAsc("d1")).thenReturn(List.of(m1));
        when(messageRepository.findByConversationIdOrderByDateAsc("g2")).thenReturn(List.of(m2));
        when(messageRepository.findBySenderId(10L)).thenReturn(List.of(m3, m5));
        when(signalementRepository.findByAuteurSignalementId(10L)).thenReturn(List.of(signalement("s1")));
        when(signalementRepository.findByConversationIdIn(any())).thenReturn(List.of(signalement("s2")));
        when(signalementRepository.findByMessageIdIn(any())).thenReturn(List.of(signalement("s3")));
        when(auditLogRepository.findByActeurId(10L)).thenReturn(List.of(audit("a1")));
        when(auditLogRepository.findByConversationIdIn(any())).thenReturn(List.of(audit("a2")));
        when(suspensionEnvoiRepository.findByUserId(10L)).thenReturn(List.of(suspension()));

        Map<String, Long> counts = service().purge(10L, true);

        assertEquals(3L, counts.get("conversations"));
        assertEquals(4L, counts.get("messages"));
        assertEquals(3L, counts.get("signalements"));
        assertEquals(2L, counts.get("auditLogs"));
        assertEquals(1L, counts.get("suspensions"));

        verify(conversationRepository, never()).deleteAll(any(Iterable.class));
        verify(conversationRepository, never()).save(any());
        verify(messageRepository, never()).deleteAll(any(Iterable.class));
        verify(signalementRepository, never()).deleteAll(any(Iterable.class));
        verify(auditLogRepository, never()).deleteAll(any(Iterable.class));
        verify(suspensionEnvoiRepository, never()).deleteAll(any(Iterable.class));
        assertTrue(groupeMembre.getParticipantIds().contains(10L));
    }

    @Test
    void realRunDeletesConversationsAndMessagesButKeepsSharedGroupWithoutTargetAndIsIdempotent() {
        Conversation direct = direct("d1", 10L);
        Conversation groupeMembre = groupe("g1", List.of(10L, 20L, 30L), 20L);
        Conversation groupeCree = groupe("g2", List.of(10L, 20L, 30L), 10L);
        Conversation groupeDernier = groupe("g3", List.of(10L), 20L);
        Conversation autreConversation = direct("c9", 20L);

        Message m1 = message("m1", direct, 20L);
        Message m2 = message("m2", groupeCree, 20L);
        Message m3 = message("m3", groupeMembre, 10L);
        Message m5 = message("m5", autreConversation, 10L);

        when(conversationRepository.findByParticipantIdsContainingOrderByDernierMessageAtDescDateCreationDesc(10L))
                .thenReturn(List.of(direct, groupeMembre, groupeCree, groupeDernier))
                .thenReturn(List.of());
        when(messageRepository.findByConversationIdOrderByDateAsc("d1")).thenReturn(List.of(m1));
        when(messageRepository.findByConversationIdOrderByDateAsc("g2")).thenReturn(List.of(m2));
        when(messageRepository.findBySenderId(10L))
                .thenReturn(List.of(m3, m5))
                .thenReturn(List.of());
        when(signalementRepository.findByAuteurSignalementId(10L))
                .thenReturn(List.of(signalement("s1")))
                .thenReturn(List.of());
        when(signalementRepository.findByConversationIdIn(any())).thenReturn(List.of(signalement("s2")));
        when(signalementRepository.findByMessageIdIn(any())).thenReturn(List.of(signalement("s3")));
        when(auditLogRepository.findByActeurId(10L))
                .thenReturn(List.of(audit("a1")))
                .thenReturn(List.of());
        when(auditLogRepository.findByConversationIdIn(any())).thenReturn(List.of(audit("a2")));
        when(suspensionEnvoiRepository.findByUserId(10L))
                .thenReturn(List.of(suspension()))
                .thenReturn(List.of());

        Map<String, Long> first = service().purge(10L, false);

        assertEquals(3L, first.get("conversations"));
        assertEquals(4L, first.get("messages"));
        assertEquals(3L, first.get("signalements"));
        assertEquals(2L, first.get("auditLogs"));
        assertEquals(1L, first.get("suspensions"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Conversation>> conversations = ArgumentCaptor.forClass(Iterable.class);
        verify(conversationRepository).deleteAll(conversations.capture());
        Set<String> conversationIds = StreamSupport.stream(conversations.getValue().spliterator(), false)
                .map(Conversation::getId)
                .collect(Collectors.toSet());
        assertEquals(Set.of("d1", "g2", "g3"), conversationIds);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Message>> messages = ArgumentCaptor.forClass(Iterable.class);
        verify(messageRepository).deleteAll(messages.capture());
        Set<String> messageIds = StreamSupport.stream(messages.getValue().spliterator(), false)
                .map(Message::getId)
                .collect(Collectors.toSet());
        assertEquals(Set.of("m1", "m2", "m3", "m5"), messageIds);

        ArgumentCaptor<Conversation> conversationSauvee = ArgumentCaptor.forClass(Conversation.class);
        verify(conversationRepository).save(conversationSauvee.capture());
        assertEquals("g1", conversationSauvee.getValue().getId());
        assertFalse(conversationSauvee.getValue().getParticipantIds().contains(10L));
        assertTrue(conversationSauvee.getValue().getParticipantIds().containsAll(List.of(20L, 30L)));

        Map<String, Long> second = service().purge(10L, false);
        assertEquals(0L, second.get("conversations"));
        assertEquals(0L, second.get("messages"));
        assertEquals(0L, second.get("signalements"));
        assertEquals(0L, second.get("auditLogs"));
        assertEquals(0L, second.get("suspensions"));
    }

    @Test
    void internalEndpointEnforcesToken() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new InternalPurgeController(service(), "secret-token")).build();

        mvc.perform(delete("/internal/users/10/data")).andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/10/data").header("X-Internal-Token", "wrong"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/internal/users/10/data")
                        .param("dryRun", "true")
                        .header("X-Internal-Token", "secret-token"))
                .andExpect(status().isOk());
    }
}
