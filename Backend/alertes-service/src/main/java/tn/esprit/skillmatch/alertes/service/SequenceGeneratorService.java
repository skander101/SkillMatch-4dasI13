package tn.esprit.skillmatch.alertes.service;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import tn.esprit.skillmatch.alertes.entity.SequenceCounter;

@Service
public class SequenceGeneratorService {

    public static final String NOTIFICATION_SEQ = "notification_seq";

    private final MongoOperations mongoOperations;

    public SequenceGeneratorService(MongoOperations mongoOperations) {
        this.mongoOperations = mongoOperations;
    }

    public long nextId(String seqName) {
        Query query = new Query(Criteria.where("_id").is(seqName));
        Update update = new Update().inc("seq", 1);
        FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(true).upsert(true);
        SequenceCounter counter = mongoOperations.findAndModify(query, update, options, SequenceCounter.class);
        return counter != null ? counter.getSeq() : 1L;
    }
}
