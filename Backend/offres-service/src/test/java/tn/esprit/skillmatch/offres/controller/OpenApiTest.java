package tn.esprit.skillmatch.offres.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.skillmatch.offres.config.OpenApiConfig;
import tn.esprit.skillmatch.offres.security.KeycloakSecurityConfig;
import tn.esprit.skillmatch.offres.service.OffreService;
import tn.esprit.skillmatch.offres.service.CandidatureService;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = OpenApiTest.Application.class, properties = {
        "spring.cloud.config.enabled=false", "eureka.client.enabled=false"})
@AutoConfigureMockMvc
class OpenApiTest {
    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    @Import({OffreController.class, CandidatureController.class, OpenApiConfig.class, KeycloakSecurityConfig.class})
    static class Application { }

    @Autowired MockMvc mvc;
    @MockBean OffreService offres;
    @MockBean CandidatureService candidatures;

    @Test
    void exposeLesOperationsEtLeJwtSurLeServeurGateway() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.servers[0].url").value("http://localhost:8090"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths.length()").value(4))
                .andExpect(jsonPath("$.paths['/api/offers'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/offers/recommended'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/applications'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/offers'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/offers'].post.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/applications'].post.responses.201").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void exposeSwaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
