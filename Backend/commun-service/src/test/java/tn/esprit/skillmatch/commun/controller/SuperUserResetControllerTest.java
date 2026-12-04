package tn.esprit.skillmatch.commun.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.security.CurrentUser;
import tn.esprit.skillmatch.commun.service.SuperUserResetService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SuperUserResetControllerTest {

    private CurrentUser currentUser(Long id, Role role) {
        Utilisateur utilisateur = new Utilisateur("Nom", "mail@test.tn", "hash", role);
        utilisateur.setId(id);
        return new CurrentUser(utilisateur);
    }

    @Test
    void refusesNonSuperUserRoles() {
        SuperUserResetService resetService = mock(SuperUserResetService.class);
        SuperUserResetController controller = new SuperUserResetController(resetService, 66L);

        for (Role role : List.of(Role.CANDIDAT, Role.RECRUTEUR, Role.ADMIN)) {
            ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                    () -> controller.reset(true, false, null, currentUser(10L, role)));
            assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        }
        verifyNoInteractions(resetService);
    }

    @Test
    void requiresConfirmTrue() {
        SuperUserResetService resetService = mock(SuperUserResetService.class);
        SuperUserResetController controller = new SuperUserResetController(resetService, 66L);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.reset(false, false, null, currentUser(10L, Role.SUPERUSER)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertTrue(exception.getReason().contains("Ajoutez confirm=true pour confirmer"));
        verifyNoInteractions(resetService);
    }

    @Test
    void resetsDefaultTesterIdWhenNoUserIdIsGiven() {
        SuperUserResetService resetService = mock(SuperUserResetService.class);
        when(resetService.reset(66L, true))
                .thenReturn(new UserDataResetReport(66L, true, List.of()));
        SuperUserResetController controller = new SuperUserResetController(resetService, 66L);

        UserDataResetReport report = controller.reset(true, true, null, currentUser(10L, Role.SUPERUSER));

        assertEquals(66L, report.userId());
        verify(resetService).reset(66L, true);
    }

    @Test
    void optionalUserIdOverridesTheDefault() {
        SuperUserResetService resetService = mock(SuperUserResetService.class);
        when(resetService.reset(10L, false))
                .thenReturn(new UserDataResetReport(10L, false, List.of()));
        SuperUserResetController controller = new SuperUserResetController(resetService, 66L);

        UserDataResetReport report = controller.reset(true, false, 10L, currentUser(99L, Role.SUPERUSER));

        assertEquals(10L, report.userId());
        verify(resetService).reset(10L, false);
    }
}
