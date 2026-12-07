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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@org.springframework.test.context.TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers
@Import({TentativeService.class, SequenceGeneratorService.class})

class TentativesConcurrentesTest {
    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    @Autowired
    private TestTechniqueRepository tests;

    @Autowired
    private ResultatTestRepository resultats;

    @Autowired
    private TentativeService service;

    @BeforeEach
    void clean() {
        resultats.deleteAll();
        tests.deleteAll();
    }

    @Test
    void quatreEnvoisParallelesNeCreentQueTroisTentatives() throws Exception {
        var question = new Question("q1", "Quel outil compile le Java ?", List.of("javac", "git"), 0);
        TestTechnique test = new TestTechnique("Java", "Java", 15, 50, List.of(question));
        test.setId(1L);
        Long testId = tests.save(test).getId();
        long candidatId = 47L;
        var depart = new CountDownLatch(1);
        var executeur = Executors.newFixedThreadPool(4);
        try {
            List<Future<Integer>> envois = new ArrayList<>();
            for (int index = 0; index < 4; index++) {
                envois.add(executeur.submit(() -> {
                    depart.await();
                    try {
                        return service.soumettre(testId, candidatId, Map.of("q1", 1)).tentative();
                    } catch (ResponseStatusException exception) {
                        return exception.getStatusCode().value();
                    }
                }));
            }
            depart.countDown();

            List<Integer> reponses = new ArrayList<>();
            for (Future<Integer> envoi : envois) {
                reponses.add(envoi.get(15, TimeUnit.SECONDS));
            }
            assertThat(reponses).containsExactlyInAnyOrder(1, 2, 3, HttpStatus.CONFLICT.value());
            assertThat(resultats.countByTestIdAndCandidatId(testId, candidatId)).isEqualTo(3);
        } finally {
            executeur.shutdownNow();
        }
    }
}
