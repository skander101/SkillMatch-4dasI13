package tn.esprit.skillmatch.commun.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.security.JwtService;
import tn.esprit.skillmatch.commun.service.AuthService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthControllerTest {

    private static final String SECRET = "skillmatch-local-development-secret-key-change-me";

    private final JwtService jwtService = new JwtService(SECRET, 86400000L);
    private RecordingAuthService authService;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        authService = new RecordingAuthService();
        controller = new AuthController(authService, jwtService);
    }

    private static class RecordingAuthService extends AuthService {

        private RecordingAuthService() {
            super(null, null, null);
        }
    }
}
