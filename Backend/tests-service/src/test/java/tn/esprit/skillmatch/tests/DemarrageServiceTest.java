package tn.esprit.skillmatch.tests;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("verification")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.test.context.TestPropertySource(properties = {
        "spring.data.mongodb.uri=mongodb://skillmatch:skillmatch@localhost:27017/tests_db_test?authSource=admin",
        "spring.data.mongodb.auto-index-creation=true",
        "app.commun.url=http://localhost:9999"
})
class DemarrageServiceTest {

    @Autowired
    private TestRestTemplate http;

    @Test
    void leServiceDemarreEtExposeSaSante() {
        var reponse = http.getForEntity("/actuator/health", String.class);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reponse.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void rendSwaggerPublicAvecLeContratBearerSansOuvrirLesRoutesMetier() {
        var page = http.getForEntity("/swagger-ui/index.html", String.class);
        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(page.getBody()).contains("Swagger UI");

        var reponse = http.getForEntity("/v3/api-docs", JsonNode.class);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        var contrat = reponse.getBody();
        assertThat(contrat).isNotNull();
        assertThat(contrat.at("/servers/0/url").asText()).isEqualTo("http://localhost:8090");
        assertThat(contrat.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(contrat.at("/security/0").has("bearerAuth")).isTrue();

        var routes = contrat.path("paths");
        assertThat(routes.path("/api/tests").path("post").path("responses").has("201")).isTrue();
        assertThat(routes.path("/api/tests/{id}/definition").has("get")).isTrue();
        assertThat(routes.path("/api/tests/{testId}/submit").path("post").path("responses").has("409")).isTrue();
        assertThat(routes.path("/api/results/check").has("get")).isTrue();
        assertThat(routes.has("/actuator/health")).isFalse();
        assertThat(http.getForEntity("/api/tests", String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(http.getForEntity("/api/tests/1/definition", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
