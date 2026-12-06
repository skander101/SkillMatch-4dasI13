package tn.esprit.skillmatch.messagerie.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.messagerie.entity.Message;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends MongoRepository<Message, String> {

    List<Message> findByConversationIdOrderByDateAsc(String conversationId);
    Optional<Message> findFirstByConversationIdOrderByDateDesc(String conversationId);
    long countByConversationId(String conversationId);
    long countByConversationIdAndLuFalseAndSenderIdNot(String conversationId, Long senderId);
    List<Message> findByConversationIdAndLuFalseAndSenderIdNot(String conversationId, Long senderId);
    long countByDateGreaterThanEqualAndDateLessThan(LocalDateTime startInclusive, LocalDateTime endExclusive);
    List<Message> findByDateGreaterThanEqualAndDateLessThan(LocalDateTime startInclusive, LocalDateTime endExclusive);
    long countByConversationIdAndSignaleeTrue(String conversationId);
    List<Message> findBySenderId(Long senderId);
    void deleteByConversationId(String conversationId);
}
