package tn.esprit.skillmatch.commun.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class AdminInterceptorTest {

    private final AdminInterceptor interceptor = new AdminInterceptor(
            new KeycloakTokenService(
                    KeycloakJwtTestSupport.decoderReturning(KeycloakJwtTestSupport.jwt("test@example.invalid", Role.ADMIN)),
                    mock(UtilisateurRepository.class),
                    mock(PasswordEncoder.class)),
            new ObjectMapper());

    @Test
    void acceptsAdminAndSuperuser() throws Exception {
        assertTrue(intercept(Role.ADMIN));
        assertTrue(intercept(Role.SUPERUSER));
    }

    @Test
    void rejectsCandidateAndRecruiter() throws Exception {
        assertFalse(intercept(Role.CANDIDAT));
        assertFalse(intercept(Role.RECRUTEUR));
    }

    private boolean intercept(Role role) throws Exception {
        KeycloakTokenService tokens = new KeycloakTokenService(
                KeycloakJwtTestSupport.decoderReturning(KeycloakJwtTestSupport.jwt("test@example.invalid", role)),
                mock(UtilisateurRepository.class),
                mock(PasswordEncoder.class));
        AdminInterceptor local = new AdminInterceptor(tokens, new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer keycloak-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean accepted = local.preHandle(request, response, null);
        if (!accepted) {
            assertEquals(403, response.getStatus());
        }
        return accepted;
    }
}
