package tn.esprit.skillmatch.commun.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.RegisterRequest;
import tn.esprit.skillmatch.commun.entity.*;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthRegistrationTest {
    private final UtilisateurRepository users = mock(UtilisateurRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final KeycloakUserProvisioningService keycloakUsers = mock(KeycloakUserProvisioningService.class);
    private final AuthService service = new AuthService(users, passwords, keycloakUsers);

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ADMIN", "SUPERUSER"})
    void refuseLesRolesNonPublicsAvantToutEnregistrement(Role role) {
        var erreur = assertThrows(ResponseStatusException.class, () -> service.register(demande(role)));
        assertEquals(403, erreur.getStatusCode().value());
        verifyNoInteractions(users, passwords, keycloakUsers);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"CANDIDAT", "RECRUTEUR"})
    void conserveLesDeuxRolesPublics(Role role) {
        when(passwords.encode("mot-de-passe-test")).thenReturn("hash-test");
        when(keycloakUsers.createUser(any())).thenReturn("kc-user-1");
        when(users.save(any())).thenAnswer(appel -> appel.getArgument(0));
        var reponse = service.register(demande(role));
        assertEquals(role, reponse.user().role());
        assertNull(reponse.token());
        verify(keycloakUsers).createUser(any(RegisterRequest.class));
        verify(users).save(any(Utilisateur.class));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"CANDIDAT", "RECRUTEUR"})
    void annuleUtilisateurKeycloakSiLaBaseEchoue(Role role) {
        when(passwords.encode("mot-de-passe-test")).thenReturn("hash-test");
        when(keycloakUsers.createUser(any())).thenReturn("kc-rollback-1");
        when(users.save(any())).thenThrow(new RuntimeException("DB down"));
        assertThrows(RuntimeException.class, () -> service.register(demande(role)));
        verify(keycloakUsers).deleteUserQuietly("kc-rollback-1");
    }

    private RegisterRequest demande(Role role) {
        return new RegisterRequest("Test", "test@example.invalid", "mot-de-passe-test", role);
    }
}
