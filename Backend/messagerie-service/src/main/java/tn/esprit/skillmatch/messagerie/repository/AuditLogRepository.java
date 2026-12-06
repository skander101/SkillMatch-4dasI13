package tn.esprit.skillmatch.messagerie.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.messagerie.entity.AuditLog;

import java.util.Collection;
import java.util.List;

public interface AuditLogRepository extends MongoRepository<AuditLog, String> {
    List<AuditLog> findByConversationIdOrderByDateActionDesc(String conversationId);
    List<AuditLog> findByActeurId(Long acteurId);
    List<AuditLog> findByConversationIdIn(Collection<String> conversationIds);
    List<AuditLog> findAllByOrderByDateActionDesc();
    void deleteByConversationId(String conversationId);
}
