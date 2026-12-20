package tn.esprit.skillmatch.offres.security;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IdentiteServiceTest {
    private HttpServer serveur;
    private IdentiteService service;
    private final AtomicInteger appels = new AtomicInteger();
    private int code;
    private String reponse;
    private String authorization;
    private String authorizationRecue;

    @BeforeEach
    void preparer() throws Exception {
        code = 200;
        reponse = "{\"id\":7,\"nom\":\"Test\",\"email\":\"test@example.invalid\",\"role\":\"RECRUTEUR\"}";
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/api", echange -> {
            appels.incrementAndGet();
            authorizationRecue = echange.getRequestHeaders().getFirst("Authorization");
            byte[] contenu = reponse.getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().set("Content-Type", "application/json");
            echange.sendResponseHeaders(code, contenu.length);
            echange.getResponseBody().write(contenu);
            echange.close();
        });
        serveur.start();
        authorization = "Bearer keycloak-token";
        JwtDecoder decoder = mock(JwtDecoder.class);
        Jwt jwt = new Jwt("keycloak-token", Instant.now().minusSeconds(10), Instant.now().plusSeconds(120),
                Map.of("alg", "RS256"),
                Map.of("sub", "kc-sub", "email", "test@example.invalid",
                        "realm_access", Map.of("roles", List.of("RECRUTEUR")), "userId", 999));
        when(decoder.decode("keycloak-token")).thenReturn(jwt);
        when(decoder.decode("faux")).thenThrow(new BadJwtException("invalid"));
        service = new IdentiteService(RestClient.builder(),
                "http://127.0.0.1:" + serveur.getAddress().getPort(),
                new JwtVerifier(decoder));
    }

    @AfterEach
    void fermer() {
        serveur.stop(0);
    }

    @Test
    void litLidentiteDuServeurEtTransmetLeBearer() {
        assertEquals(7L, service.courante(authorization).id());
        assertEquals(authorization, authorizationRecue);
    }

    @Test
    void refuseUnBearerAbsentSansAppelerLeServeur() {
        erreur(401, () -> service.courante(null));
        erreur(401, () -> service.courante("Bearer "));
        erreur(401, () -> service.courante("Basic test"));
        assertEquals(0, appels.get());
    }

    @Test
    void reponseAuthEnErreurNeDonneJamaisAcces() {
        code = 401;
        reponse = "{}";
        erreur(401, () -> service.courante(authorization));
        code = 500;
        erreur(503, () -> service.courante(authorization));
    }

    @Test
    void roleInconnuOuIdentiteVideSontRefuses() {
        reponse = "{\"id\":7,\"role\":\"INCONNU\"}";
        erreur(401, () -> service.courante(authorization));
        reponse = "{}";
        erreur(401, () -> service.courante(authorization));
    }

    @Test
    void verifieUnVraiRecruteurEtRefuseUnCandidat() {
        service.verifierRecruteur(7L, "Bearer admin");
        reponse = reponse.replace("RECRUTEUR", "CANDIDAT");
        erreur(400, () -> service.verifierRecruteur(7L, "Bearer admin"));
    }

    @Test
    void recruteurInexistantEstRefuse() {
        code = 404;
        reponse = "{}";
        erreur(400, () -> service.verifierRecruteur(99L, "Bearer admin"));
        erreur(400, () -> service.verifierRecruteur(null, "Bearer admin"));
    }

    @Test
    void verifieUnCandidatExistant() {
        erreur(400, () -> service.verifierCandidat(7L, "Bearer admin"));
        reponse = reponse.replace("RECRUTEUR", "CANDIDAT");
        service.verifierCandidat(7L, "Bearer admin");
    }

    @Test
    void jwtMalformeEstRefuseAvantLappelDistant() {
        erreur(401, () -> service.courante("Bearer faux"));
        assertEquals(0, appels.get());
    }

    @Test
    void emailOuRoleDifferentDuJwtEstRefuse() {
        reponse = reponse.replace("test@example.invalid", "autre@example.invalid");
        erreur(401, () -> service.courante(authorization));
        reponse = reponse.replace("autre@example.invalid", "test@example.invalid").replace("RECRUTEUR", "CANDIDAT");
        erreur(401, () -> service.courante(authorization));
    }

    private void erreur(int status, Runnable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }
}
