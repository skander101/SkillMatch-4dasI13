package tn.esprit.skillmatch.tests.catalogue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@TestPropertySource(properties = {
        "spring.data.mongodb.uri=mongodb://skillmatch:skillmatch@localhost:27017/tests_db_test?authSource=admin",
        "spring.data.mongodb.auto-index-creation=true"
})
class TestTechniqueRepositoryTest {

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
