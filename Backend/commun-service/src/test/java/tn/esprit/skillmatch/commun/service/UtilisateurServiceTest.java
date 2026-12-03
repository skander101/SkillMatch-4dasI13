package tn.esprit.skillmatch.commun.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.CreateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UpdateUtilisateurRequest;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UtilisateurServiceTest {

    private final UtilisateurRepository users = mock(UtilisateurRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final UtilisateurService service = new UtilisateurService(users, passwords);

    @BeforeEach
    void setUp() {
        when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void superuserCannotChangeOwnRole() {
        Utilisateur superuser = utilisateur(1L, Role.SUPERUSER);
        when(users.findById(1L)).thenReturn(Optional.of(superuser));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateRole(superuser, 1L, Role.ADMIN));

        assertEquals(400, error.getStatusCode().value());
        verify(users, never()).save(any());
    }

    @Test
    void superuserCannotDeactivateOwnAccount() {
        Utilisateur superuser = utilisateur(1L, Role.SUPERUSER);
        when(users.findById(1L)).thenReturn(Optional.of(superuser));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateActive(superuser, 1L, false));

        assertEquals(400, error.getStatusCode().value());
        verify(users, never()).save(any());
    }

    @Test
    void superuserCanChangeAnotherRole() {
        Utilisateur superuser = utilisateur(1L, Role.SUPERUSER);
        Utilisateur target = utilisateur(2L, Role.CANDIDAT);
        when(users.findById(2L)).thenReturn(Optional.of(target));

        service.updateRole(superuser, 2L, Role.ADMIN);

        assertEquals(Role.ADMIN, target.getRole());
    }

    @Test
    void adminCannotCreateSuperuser() {
        Utilisateur admin = utilisateur(1L, Role.ADMIN);
        CreateUtilisateurRequest request = new CreateUtilisateurRequest(
                "Root", "root@example.invalid", "mot-de-passe", Role.SUPERUSER);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.create(admin, request));

        assertEquals(403, error.getStatusCode().value());
        verify(users, never()).save(any());
    }

    @Test
    void adminCannotGrantSuperuser() {
        Utilisateur admin = utilisateur(1L, Role.ADMIN);
        Utilisateur target = utilisateur(2L, Role.CANDIDAT);
        when(users.findById(2L)).thenReturn(Optional.of(target));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateRole(admin, 2L, Role.SUPERUSER));

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void adminCannotRemoveSuperuser() {
        Utilisateur admin = utilisateur(1L, Role.ADMIN);
        Utilisateur target = utilisateur(2L, Role.SUPERUSER);
        when(users.findById(2L)).thenReturn(Optional.of(target));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateRole(admin, 2L, Role.ADMIN));

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void adminCannotRemoveSuperuserThroughFullUpdate() {
        Utilisateur admin = utilisateur(1L, Role.ADMIN);
        Utilisateur target = utilisateur(2L, Role.SUPERUSER);
        when(users.findById(2L)).thenReturn(Optional.of(target));
        UpdateUtilisateurRequest request = new UpdateUtilisateurRequest(
                "Root", "root@example.invalid", Role.ADMIN, null);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.update(admin, 2L, request));

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void adminCanKeepSuperuserRoleOnOtherUpdates() {
        Utilisateur admin = utilisateur(1L, Role.ADMIN);
        Utilisateur target = utilisateur(2L, Role.SUPERUSER);
        when(users.findById(2L)).thenReturn(Optional.of(target));
        when(users.findByEmail("root@example.invalid")).thenReturn(Optional.empty());
        UpdateUtilisateurRequest request = new UpdateUtilisateurRequest(
                "Root", "root@example.invalid", Role.SUPERUSER, null);

        service.update(admin, 2L, request);

        assertEquals("Root", target.getNom());
        assertEquals(Role.SUPERUSER, target.getRole());
    }

    @Test
    void adminCannotDeactivateSuperuser() {
        Utilisateur admin = utilisateur(1L, Role.ADMIN);
        Utilisateur target = utilisateur(2L, Role.SUPERUSER);
        when(users.findById(2L)).thenReturn(Optional.of(target));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateActive(admin, 2L, false));

        assertEquals(403, error.getStatusCode().value());
    }

    private Utilisateur utilisateur(Long id, Role role) {
        Utilisateur utilisateur = new Utilisateur("Utilisateur " + id, "user" + id + "@example.invalid", "hash", role);
        utilisateur.setId(id);
        return utilisateur;
    }
}
