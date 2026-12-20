package tn.esprit.skillmatch.gateway; // Test HTTP du routage réel de la Gateway.

import com.sun.net.httpserver.HttpServer; // Serveurs de destination simulés.
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "gateway.jwt-validation.enabled=false"})
class GatewayRoutesTest { // Vérifie le transport, pas la logique métier des services.
    private static final HttpServer offres = destination("offres");
    private static final HttpServer commun = destination("commun");
    private static final HttpServer alertes = destination("alertes");
    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.context.ApplicationContext context;
    @LocalServerPort int port; // Port libre choisi pour la Gateway.

    @DynamicPropertySource
    static void configurer(DynamicPropertyRegistry properties) {
        properties.add("OFFRES_SERVICE_URL", () -> "http://127.0.0.1:" + offres.getAddress().getPort());
        properties.add("COMMUN_SERVICE_URL", () -> "http://127.0.0.1:" + commun.getAddress().getPort());
        properties.add("spring.cloud.discovery.client.simple.instances.offres-service[0].uri",
                () -> "http://127.0.0.1:" + offres.getAddress().getPort());
        properties.add("spring.cloud.discovery.client.simple.instances.commun-service[0].uri",
                () -> "http://127.0.0.1:" + commun.getAddress().getPort());
        properties.add("spring.cloud.discovery.client.simple.instances.alertes-service[0].uri",
                () -> "http://127.0.0.1:" + alertes.getAddress().getPort());
    }

    @Test
    void swaggerExigeUnTokenFourniManuellement() throws Exception {
        org.junit.jupiter.api.Assertions.assertTrue(context.getBeansOfType(
                tn.esprit.skillmatch.gateway.filter.SwaggerDevAuthFilter.class).isEmpty());
        HttpResponse<String> response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/offers"))
                .header("Referer", "http://localhost:8090/swagger-ui/index.html")
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals("offres|GET|/api/offers|null|", response.body());
    }

    @AfterAll
    static void fermer() { // Ne laisse aucun serveur de test actif.
        offres.stop(0);
        commun.stop(0);
        alertes.stop(0);
    }

    @Test
    void exposeSwaggerEtReecritLaRouteDeDocumentation() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        String origine = "http://127.0.0.1:" + port;
        HttpResponse<String> docs = client.send(HttpRequest.newBuilder(
                URI.create(origine + "/offres/v3/api-docs")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, docs.statusCode());
        assertEquals("offres|GET|/v3/api-docs|null|", docs.body());
        HttpResponse<String> ui = client.send(HttpRequest.newBuilder(
                URI.create(origine + "/swagger-ui.html")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(302, ui.statusCode());
        HttpResponse<String> config = client.send(HttpRequest.newBuilder(
                URI.create(origine + "/v3/api-docs/swagger-config")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, config.statusCode());
        org.junit.jupiter.api.Assertions.assertTrue(config.body().contains("/offres/v3/api-docs"));
    }

    @ParameterizedTest
    @CsvSource({"GET,/api/offers,200,offres", "POST,/api/applications,201,offres",
            "PUT,/api/offers/12,200,offres", "DELETE,/api/applications/12,204,offres",
            "GET,/api/offers/introuvable,404,offres", "GET,/api/users/me,200,commun",
            "GET,/api/users,200,commun", "POST,/api/dev/superuser/reset,201,commun",
            "GET,/api/notifications,200,alertes", "PUT,/api/notifications/12/read,200,alertes",
            "GET,/api/admin/events/recent,200,alertes"})
    void transmetLaRequete(String methode, String chemin, int code, String service) throws Exception {
        String url = chemin + "?search=java&sort=titreDesc"; // Vérifie aussi les paramètres.
        String corps = methode.equals("POST") || methode.equals("PUT") ? "corps-test" : "";
        HttpRequest requete = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + url))
                .header("Authorization", "Bearer test").method(methode, HttpRequest.BodyPublishers.ofString(corps)).build();
        HttpResponse<String> reponse = HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.ofString());
        assertEquals(code, reponse.statusCode()); // La Gateway conserve le code du service.
        if (code != 204) assertEquals(service + "|" + methode + "|" + url + "|Bearer test|" + corps, reponse.body());
    }

    @Test
    void bloqueLesRoutesInternes() throws Exception {
        HttpRequest requete = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/internal/users/1/data"))
                .DELETE()
                .build();
        HttpResponse<String> reponse = HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, reponse.statusCode());
    }

    private static HttpServer destination(String nom) {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            serveur.createContext("/", appel -> { // Renvoie les informations réellement reçues.
                int code = appel.getRequestURI().getPath().endsWith("introuvable") ? 404
                        : appel.getRequestMethod().equals("POST") ? 201 : appel.getRequestMethod().equals("DELETE") ? 204 : 200;
                byte[] corps = appel.getRequestBody().readAllBytes();
                byte[] resultat = (nom + "|" + appel.getRequestMethod() + "|" + appel.getRequestURI()
                        + "|" + appel.getRequestHeaders().getFirst("Authorization") + "|" + new String(corps, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
                appel.sendResponseHeaders(code, code == 204 ? -1 : resultat.length);
                if (code != 204) appel.getResponseBody().write(resultat);
                appel.close();
            });
            serveur.start();
            return serveur;
        } catch (IOException exception) {
            throw new IllegalStateException("Impossible de démarrer le serveur de test", exception);
        }
    }
}
