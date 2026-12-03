package tn.esprit.skillmatch.alertes.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tn.esprit.skillmatch.alertes.client.CommunClient;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class InterceptorsTest {

    private static final String SECRET = "skillmatch-skillmatch-skillmatch-skillmatch";
    private final SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    private final JwtService jwtService = new JwtService(SECRET);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CommunClient communClient = mock(CommunClient.class);

    @Test
    void adminInterceptorAccepteSuperuser() throws Exception {
        AdminInterceptor interceptor = new AdminInterceptor(jwtService, objectMapper);
        MockHttpServletRequest request = requete("SUPERUSER");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void adminInterceptorRefuseCandidat() throws Exception {
        AdminInterceptor interceptor = new AdminInterceptor(jwtService, objectMapper);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertEquals(false, interceptor.preHandle(requete("CANDIDAT"), response, new Object()));
        assertEquals(403, response.getStatus());
    }

    @Test
    void candidatInterceptorAccepteSuperuserSansAppelerCommun() throws Exception {
        CandidatInterceptor interceptor = new CandidatInterceptor(jwtService, communClient, objectMapper);
        MockHttpServletRequest request = requete("SUPERUSER");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_ATTRIBUTE);
        assertSame(CurrentUser.class, user.getClass());
        assertEquals(44L, user.id());
        assertEquals("SUPERUSER", user.role());
        verifyNoInteractions(communClient);
    }

    @Test
    void candidatInterceptorRefuseRecruteur() throws Exception {
        CandidatInterceptor interceptor = new CandidatInterceptor(jwtService, communClient, objectMapper);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertEquals(false, interceptor.preHandle(requete("RECRUTEUR"), response, new Object()));
        assertEquals(403, response.getStatus());
    }

    private MockHttpServletRequest requete(String role) {
        String token = Jwts.builder()
                .subject("superuser@example.invalid")
                .claim("userId", 44L)
                .claim("role", role)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/alerts/admin");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
