package tn.esprit.skillmatch.commun.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;
import tn.esprit.skillmatch.commun.security.KeycloakJwtTestSupport;
import tn.esprit.skillmatch.commun.security.KeycloakTokenService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UtilisateurControllerTest {

    private UtilisateurRepository users;
    private PasswordEncoder passwords;
    private UtilisateurController controller;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        users = mock(UtilisateurRepository.class);
        passwords = mock(PasswordEncoder.class);
        JwtDecoder decoder = KeycloakJwtTestSupport.decoderReturning(
                KeycloakJwtTestSupport.jwt("alice@example.com", Role.CANDIDAT));
        controller = new UtilisateurController(null, new KeycloakTokenService(decoder, users, passwords));
    }

    @Test
    void meReturnsCurrentUser() {
        Utilisateur utilisateur = new Utilisateur("Alice Martin", "alice@example.com", "password", Role.CANDIDAT);
        utilisateur.setId(10L);
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(utilisateur));

        UserResponse response = controller.me("Bearer keycloak-token");

        assertEquals(10L, response.id());
        assertEquals("alice@example.com", response.email());
    }

    @Test
    void meRejectsMissingAuthorization() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                controller.me(null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void meRejectsMalformedAuthorization() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                controller.me("token")
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void meRejectsInvalidToken() {
        JwtDecoder failing = mock(JwtDecoder.class);
        when(failing.decode(anyString())).thenThrow(new BadJwtException("invalid"));
        UtilisateurController local = new UtilisateurController(null, new KeycloakTokenService(failing, users, passwords));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                local.me("Bearer invalid-token")
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }
}
