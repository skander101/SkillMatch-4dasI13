package tn.esprit.skillmatch.messagerie.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tn.esprit.skillmatch.messagerie.exception.ServiceUnavailableException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthInterceptorTest {

    @Mock
    private JwtDecoder jwtDecoder;

    @Mock
    private CommunClient communClient;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    private AuthInterceptor interceptor;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws Exception {
        interceptor = new AuthInterceptor(jwtDecoder, communClient, objectMapper);
        responseWriter = new StringWriter();
        lenient().when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
    }

    private Jwt validJwt(String email, String role) {
        return new Jwt("valid-token", Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("sub", "kc-sub", "email", email,
                        "realm_access", Map.of("roles", List.of(role))));
    }

    @Test
    @DisplayName("Header Authorization absent → 401")
    void missingHeader_returns401() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(null);

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(401);
        assertTrue(responseWriter.toString().contains("Authentification requise"));
    }

    @Test
    @DisplayName("Header Authorization sans Bearer → 401")
    void invalidHeaderPrefix_returns401() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Basic dXNlcjpwYXNz");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(401);
        assertTrue(responseWriter.toString().contains("Authentification requise"));
    }

    @Test
    @DisplayName("Token JWT invalide → 401")
    void invalidToken_returns401() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer invalid.token.value");
        when(jwtDecoder.decode("invalid.token.value")).thenThrow(new BadJwtException("invalid"));

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(401);
        assertTrue(responseWriter.toString().contains("Token invalide"));
    }

    @Test
    @DisplayName("Token JWT expiré → 401 Session expirée")
    void expiredToken_returns401() throws Exception {
        Instant exp = Instant.now().minusSeconds(120);
        Jwt expired = new Jwt("expired", exp.minusSeconds(3600), exp,
                Map.of("alg", "RS256"),
                Map.of("sub", "kc-sub", "email", "candidat@test.com",
                        "realm_access", Map.of("roles", List.of("CANDIDAT"))));
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer expired");
        when(jwtDecoder.decode("expired")).thenReturn(expired);

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(401);
        assertTrue(responseWriter.toString().contains("Session expirée"));
    }

    @Test
    @DisplayName("Token JWT valide + résolution utilisateur réussie → 200 (true) + attribut renseigné")
    void validToken_success() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer valid-token");
        when(jwtDecoder.decode("valid-token")).thenReturn(validJwt("candidat@test.com", "CANDIDAT"));

        AuthenticatedUser user = new AuthenticatedUser(1L, "candidat@test.com", "CANDIDAT");
        when(communClient.resolveUser("candidat@test.com", "valid-token")).thenReturn(user);

        boolean result = interceptor.preHandle(request, response, new Object());

        assertTrue(result);
        verify(request).setAttribute(AuthInterceptor.AUTHENTICATED_USER_ATTR, user);
    }

    @Test
    @DisplayName("JWT sans claim exp → 401")
    void tokenWithoutExpiration_returns401() throws Exception {
        Jwt noExp = new Jwt("no-exp", Instant.now().minusSeconds(10), null,
                Map.of("alg", "RS256"),
                Map.of("sub", "kc-sub", "email", "candidat@test.com",
                        "realm_access", Map.of("roles", List.of("CANDIDAT"))));
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer no-exp");
        when(jwtDecoder.decode("no-exp")).thenReturn(noExp);

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(401);
    }

    @Test
    @DisplayName("commun-service indisponible → 503")
    void communServiceUnavailable_returns503() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer valid-token");
        when(jwtDecoder.decode("valid-token")).thenReturn(validJwt("candidat@test.com", "CANDIDAT"));

        when(communClient.resolveUser("candidat@test.com", "valid-token"))
                .thenThrow(new ServiceUnavailableException("commun-service est injoignable"));

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(503);
        assertTrue(responseWriter.toString().contains("503"));
    }

    @Test
    @DisplayName("Erreur 401 avec Origin localhost → aucun en-tête CORS ajouté (géré par la gateway)")
    void missingHeader_withLocalhostOrigin_doesNotAddCorsHeaders() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(null);

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(401);
        verify(response, never()).setHeader(eq(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN), anyString());
        verify(response, never()).setHeader(eq(HttpHeaders.VARY), anyString());
    }

    @Test
    @DisplayName("Erreur 503 avec Origin 127.0.0.1 → aucun en-tête CORS ajouté (géré par la gateway)")
    void communServiceUnavailable_withLoopbackOrigin_doesNotAddCorsHeaders() throws Exception {
        when(request.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer valid-token");
        when(jwtDecoder.decode("valid-token")).thenReturn(validJwt("candidat@test.com", "CANDIDAT"));
        when(communClient.resolveUser("candidat@test.com", "valid-token"))
                .thenThrow(new ServiceUnavailableException("commun-service est injoignable"));

        boolean result = interceptor.preHandle(request, response, new Object());

        assertFalse(result);
        verify(response).setStatus(503);
        verify(response, never()).setHeader(eq(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN), anyString());
    }
}
