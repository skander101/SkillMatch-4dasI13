package tn.esprit.skillmatch.messagerie.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.skillmatch.messagerie.entity.Conversation;

import java.util.List;

public interface ConversationRepository extends MongoRepository<Conversation, String> {

    List<Conversation> findByParticipantIdsContainingOrderByDernierMessageAtDescDateCreationDesc(Long userId);

    List<Conversation> findByParticipantIds(List<Long> participantIds);

    List<Conversation> findAllByOrderByDernierMessageAtDescDateCreationDesc();
}
