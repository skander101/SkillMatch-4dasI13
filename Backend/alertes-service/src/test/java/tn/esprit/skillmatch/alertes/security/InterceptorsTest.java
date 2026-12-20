package tn.esprit.skillmatch.alertes.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tn.esprit.skillmatch.alertes.client.CommunClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InterceptorsTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CommunClient communClient = mock(CommunClient.class);

    @Test
    void adminInterceptorAccepteSuperuser() throws Exception {
        AdminInterceptor interceptor = new AdminInterceptor(jwtService("SUPERUSER"), objectMapper);
        MockHttpServletRequest request = requete("token");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void adminInterceptorRefuseCandidat() throws Exception {
        AdminInterceptor interceptor = new AdminInterceptor(jwtService("CANDIDAT"), objectMapper);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertEquals(false, interceptor.preHandle(requete("token"), response, new Object()));
        assertEquals(403, response.getStatus());
    }

    @Test
    void candidatInterceptorAccepteSuperuserSansAppelerCommun() throws Exception {
        CandidatInterceptor interceptor = new CandidatInterceptor(jwtService("SUPERUSER"), communClient, objectMapper);
        MockHttpServletRequest request = requete("token");

        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        CurrentUser user = (CurrentUser) request.getAttribute(CurrentUser.REQUEST_ATTRIBUTE);
        assertSame(CurrentUser.class, user.getClass());
        assertEquals(44L, user.id());
        assertEquals("SUPERUSER", user.role());
        verifyNoInteractions(communClient);
    }

    @Test
    void candidatInterceptorRefuseRecruteur() throws Exception {
        CandidatInterceptor interceptor = new CandidatInterceptor(jwtService("RECRUTEUR"), communClient, objectMapper);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertEquals(false, interceptor.preHandle(requete("token"), response, new Object()));
        assertEquals(403, response.getStatus());
    }

    private JwtService jwtService(String role) {
        JwtDecoder decoder = mock(JwtDecoder.class);
        Jwt jwt = new Jwt("token", Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("sub", "kc-sub", "email", "superuser@example.invalid",
                        "userId", 44L, "realm_access", Map.of("roles", List.of(role))));
        when(decoder.decode(anyString())).thenReturn(jwt);
        return new JwtService(decoder);
    }

    private MockHttpServletRequest requete(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/alerts/admin");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
