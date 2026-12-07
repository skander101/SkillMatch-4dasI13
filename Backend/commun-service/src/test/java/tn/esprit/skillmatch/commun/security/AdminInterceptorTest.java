package tn.esprit.skillmatch.commun.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminInterceptorTest {

    private static final String SECRET = "dev-only-skillmatch-jwt-secret-2026-change-me-0123456789abcdef-0123456789";
    private final JwtService jwtService = new JwtService(SECRET, 86400000L);
    private final AdminInterceptor interceptor = new AdminInterceptor(jwtService, new ObjectMapper());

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
        Utilisateur utilisateur = new Utilisateur("Test", role + "@example.invalid", "hash", role);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.generateToken(utilisateur));
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean accepted = interceptor.preHandle(request, response, null);
        if (!accepted) {
            assertEquals(403, response.getStatus());
        }
        return accepted;
    }
}
