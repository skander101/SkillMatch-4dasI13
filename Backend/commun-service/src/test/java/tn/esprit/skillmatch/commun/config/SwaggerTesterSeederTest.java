package tn.esprit.skillmatch.commun.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SwaggerTesterSeederTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void seedCreatesSuperuserWithBcryptPasswordWhenAbsent() {
        when(utilisateurRepository.findByEmail("tester@swagger.tn")).thenReturn(Optional.empty());
        SwaggerTesterSeeder seeder = new SwaggerTesterSeeder(
                utilisateurRepository, passwordEncoder, "tester@swagger.tn", "Tester", "111111");

        seeder.seed();

        ArgumentCaptor<Utilisateur> captor = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurRepository).save(captor.capture());
        Utilisateur saved = captor.getValue();
        assertEquals("Tester", saved.getNom());
        assertEquals("tester@swagger.tn", saved.getEmail());
        assertEquals(Role.SUPERUSER, saved.getRole());
        assertTrue(saved.isActive());
        assertNotEquals("111111", saved.getPassword());
        assertTrue(saved.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("111111", saved.getPassword()));
    }

    @Test
    void seedIsIdempotentWhenAlreadySuperuserAndActive() {
        Utilisateur existing = new Utilisateur(
                "Tester", "tester@swagger.tn", passwordEncoder.encode("111111"), Role.SUPERUSER);
        existing.setActive(true);
        when(utilisateurRepository.findByEmail("tester@swagger.tn")).thenReturn(Optional.of(existing));
        SwaggerTesterSeeder seeder = new SwaggerTesterSeeder(
                utilisateurRepository, passwordEncoder, "tester@swagger.tn", "Tester", "111111");

        seeder.seed();

        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    void seedRepairsRoleActiveAndPasswordWhenDegraded() {
        Utilisateur existing = new Utilisateur(
                "Tester", "tester@swagger.tn", "old-hash", Role.CANDIDAT);
        existing.setActive(false);
        when(utilisateurRepository.findByEmail("tester@swagger.tn")).thenReturn(Optional.of(existing));
        SwaggerTesterSeeder seeder = new SwaggerTesterSeeder(
                utilisateurRepository, passwordEncoder, "tester@swagger.tn", "Tester", "111111");

        seeder.seed();

        verify(utilisateurRepository).save(existing);
        assertEquals(Role.SUPERUSER, existing.getRole());
        assertTrue(existing.isActive());
        assertTrue(passwordEncoder.matches("111111", existing.getPassword()));
    }
}
