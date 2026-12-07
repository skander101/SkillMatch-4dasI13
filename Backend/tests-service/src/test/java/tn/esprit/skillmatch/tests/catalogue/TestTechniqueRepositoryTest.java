package tn.esprit.skillmatch.tests.catalogue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@org.springframework.test.context.TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers

class TestTechniqueRepositoryTest {
    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");


    @Autowired
    private TestTechniqueRepository repository;

    @org.junit.jupiter.api.BeforeEach
    void clean() { repository.deleteAll(); }

    @Test
    void conserveLeQcmDansUnAllerRetourEnBase() {
        var question = new Question("q1", "Quel type représente une date ?", List.of("LocalDate", "String"), 0);
        var test = new TestTechnique("Date et heure", "Java", 20, 70, List.of(question));
        test.setId(1L);
        repository.save(test);

        var recharge = repository.findById(test.getId()).orElseThrow();

        assertThat(recharge.getQuestions()).containsExactly(question);
        assertThat(repository.findAllByCompetenceIgnoreCaseOrderByIdAsc("java")).extracting(TestTechnique::getId).containsExactly(1L);
    }
}
