package tn.esprit.skillmatch.messagerie.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthenticatedUserTest {

    @Test
    @DisplayName("ADMIN et SUPERUSER sont administrateurs, les autres rôles non")
    void isAdmin_accepteAdminEtSuperuser() {
        assertTrue(new AuthenticatedUser(1L, "a@test.com", "ADMIN").isAdmin());
        assertTrue(new AuthenticatedUser(2L, "s@test.com", "SUPERUSER").isAdmin());
        assertTrue(new AuthenticatedUser(3L, "s@test.com", "superuser").isAdmin());
        assertFalse(new AuthenticatedUser(4L, "c@test.com", "CANDIDAT").isAdmin());
        assertFalse(new AuthenticatedUser(5L, "r@test.com", "RECRUTEUR").isAdmin());
        assertFalse(new AuthenticatedUser(6L, "x@test.com", null).isAdmin());
    }
}
