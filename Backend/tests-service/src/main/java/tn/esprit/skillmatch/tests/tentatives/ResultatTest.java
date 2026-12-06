package tn.esprit.skillmatch.tests.tentatives;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "resultats_tests")
@CompoundIndexes({
        @CompoundIndex(name = "uk_resultat_test_candidat_tentative", def = "{'testId': 1, 'candidatId': 1, 'tentative': 1}", unique = true),
        @CompoundIndex(name = "ix_resultat_test_candidat", def = "{'candidatId': 1, 'date': -1}")
})
public class ResultatTest {
    @Id
    private Long id;

    @Indexed
    private Long testId;

    @Indexed
    private Long candidatId;

    private String competence;

    private int score;

    private boolean reussi;

    private int tentative;

    private Instant date;

    protected ResultatTest() {
    }

    ResultatTest(Long testId, Long candidatId, String competence, int score, boolean reussi, int tentative, Instant date) {
        this.testId = testId;
        this.candidatId = candidatId;
        this.competence = competence;
        this.score = score;
        this.reussi = reussi;
        this.tentative = tentative;
        this.date = date;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getId() {
        return id;
    }

    public Long getTestId() {
        return testId;
    }

    public Long getCandidatId() {
        return candidatId;
    }

    public String getCompetence() {
        return competence;
    }

    public int getScore() {
        return score;
    }

    public boolean isReussi() {
        return reussi;
    }

    public int getTentative() {
        return tentative;
    }

    public Instant getDate() {
        return date;
    }
}
