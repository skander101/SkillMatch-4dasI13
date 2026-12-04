package tn.esprit.skillmatch.commun.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

/**
 * Provisionne le compte SUPERUSER de développement pour Swagger UI.
 */
@Component
@ConditionalOnProperty(prefix = "swagger.tester", name = "enabled", havingValue = "true")
public class SwaggerTesterSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SwaggerTesterSeeder.class);
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String nom;
    private final String password;

    public SwaggerTesterSeeder(
            UtilisateurRepository utilisateurRepository,
            PasswordEncoder passwordEncoder,
            @Value("${swagger.tester.email:tester@swagger.tn}") String email,
            @Value("${swagger.tester.nom:Tester}") String nom,
            @Value("${swagger.tester.password:111111}") String password
    ) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.nom = nom;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seed();
    }

    public void seed() {
        utilisateurRepository.findByEmail(email).ifPresentOrElse(
                existing -> {
                    if (existing.getRole() != Role.SUPERUSER || !existing.isActive()) {
                        existing.setRole(Role.SUPERUSER);
                        existing.setActive(true);
                        existing.setPassword(passwordEncoder.encode(password));
                        utilisateurRepository.save(existing);
                    }
                },
                () -> {
                    Utilisateur tester = new Utilisateur(
                            nom,
                            email,
                            passwordEncoder.encode(password),
                            Role.SUPERUSER
                    );
                    tester.setActive(true);
                    utilisateurRepository.save(tester);
                }
        );
        log.warn("SUPERUSER test account provisioned: dev only");
    }
}
