package tn.esprit.skillmatch.commun.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.skillmatch.commun.dto.AuthResponse;
import tn.esprit.skillmatch.commun.dto.RegisterRequest;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.service.AuthService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuthControllerTest {

    private RecordingAuthService authService;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        authService = new RecordingAuthService();
        controller = new AuthController(authService);
    }

    @Test
    void registerDelegatesWithoutIssuingToken() {
        AuthResponse response = controller.register(
                new RegisterRequest("Alice", "alice@example.com", "secret123", Role.CANDIDAT));
        assertNull(response.token());
        assertEquals(Role.CANDIDAT, response.user().role());
    }

    private static class RecordingAuthService extends AuthService {

        private RecordingAuthService() {
            super(null, null, null);
        }

        @Override
        public AuthResponse register(RegisterRequest request) {
            return new AuthResponse(null, new UserResponse(1L, request.nom(), request.email(), request.role()));
        }
    }
}
