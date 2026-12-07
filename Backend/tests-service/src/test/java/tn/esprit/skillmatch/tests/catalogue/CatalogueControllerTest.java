package tn.esprit.skillmatch.tests.catalogue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.skillmatch.tests.tentatives.ResultatTestRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@DataMongoTest
@org.springframework.test.context.TestPropertySource(properties = "spring.data.mongodb.auto-index-creation=true")
@Testcontainers
@Import({CatalogueTests.class, SequenceGeneratorService.class})

class CatalogueControllerTest {
    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");


    @Autowired
    private CatalogueTests catalogue;
    @Autowired
    private TestTechniqueRepository repository;
    @Autowired
    private ResultatTestRepository resultats;

    @BeforeEach
    void clean() {
        resultats.deleteAll();
        repository.deleteAll();
    }

    @Test
    void creeEtConsulteUnTestSansPublierLaCorrection() throws Exception {
        MockMvc mvc = standaloneSetup(new CatalogueController(catalogue)).build();
        String emplacement = mvc.perform(post("/api/tests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titre": "Java",
                                  "competence": "Java",
                                  "dureeMinutes": 20,
                                  "seuilReussite": 70,
                                  "questions": [{
                                    "id": "q1",
                                    "enonce": "Que signifie JVM ?",
                                    "options": ["Java Virtual Machine", "Java Version Manager"],
                                    "indexBonneReponse": 0
                                  }]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions[0].indexBonneReponse").doesNotExist())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);

        mvc.perform(get(emplacement))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].id").value("q1"))
                .andExpect(jsonPath("$.questions[0].options[0]").value("Java Virtual Machine"))
                .andExpect(jsonPath("$.questions[0].indexBonneReponse").doesNotExist());
    }
}
