package tn.esprit.skillmatch.alertes.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "counters")
@TypeAlias("tn.esprit.skillmatch.commun.entity.SequenceCounter")
public class SequenceCounter {

    @Id
    private String id;

    private long seq;

    public SequenceCounter() {
    }

    public SequenceCounter(String id, long seq) {
        this.id = id;
        this.seq = seq;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public long getSeq() {
        return seq;
    }

    public void setSeq(long seq) {
        this.seq = seq;
    }
}
