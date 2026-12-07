package tn.esprit.skillmatch.tests.tentatives;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.tests.catalogue.Question;
import tn.esprit.skillmatch.tests.catalogue.SequenceGeneratorService;
import tn.esprit.skillmatch.tests.catalogue.TestTechnique;
import tn.esprit.skillmatch.tests.catalogue.TestTechniqueRepository;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataMongoTest
@org.springframework.test.context.TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers
@Import({TentativeService.class, ConsultationResultatsService.class, SequenceGeneratorService.class})

class ConsultationResultatsServiceTest {
    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    @Autowired
    private TestTechniqueRepository tests;

    @Autowired
    private ResultatTestRepository resultats;

    @Autowired
    private TentativeService tentatives;

    @Autowired
    private ConsultationResultatsService consultation;

    @BeforeEach
    void clean() {
        resultats.deleteAll();
        tests.deleteAll();
    }

    @Test
    void separeLesHistoriquesEtNeRetourneQueLaReussiteDuTestDemande() {
        List<Question> questions = List.of(
                new Question("q1", "Type primitif ?", List.of("int", "String"), 0),
                new Question("q2", "Commande de lecture Git ?", List.of("log", "merge"), 0)
        );
        TestTechnique t1 = new TestTechnique("Java bases", "Java", 15, 50, questions); t1.setId(1L);
        TestTechnique t2 = new TestTechnique("Java pratique", "JAVA", 15, 50, questions); t2.setId(2L);
        Long premier = tests.save(t1).getId();
        Long second = tests.save(t2).getId();
        long candidatId = 41L;

        tentatives.soumettre(second, candidatId, Map.of("q1", 1));
        var reussite = tentatives.soumettre(second, candidatId, Map.of("q1", 0, "q2", 0));
        tentatives.soumettre(second, 42L, Map.of("q1", 0));

        assertThat(consultation.historique(candidatId)).hasSize(2)
                .allSatisfy(resultat -> assertThat(resultat.userId()).isEqualTo(candidatId));
        assertThat(consultation.resultatsDuTest(second)).hasSize(3);
        assertThat(consultation.resultatsDuTest(premier)).isEmpty();
        var verifie = consultation.verifierReussite(candidatId, second);
        assertThat(verifie.id()).isEqualTo(reussite.id());
        assertThat(verifie.reussi()).isTrue();
        assertThat(verifie.tentative()).isEqualTo(2);
        assertThat(verifie.score()).isEqualTo(100);
        assertThat(assertThrows(ResponseStatusException.class,
                () -> consultation.verifierReussite(candidatId, premier)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
