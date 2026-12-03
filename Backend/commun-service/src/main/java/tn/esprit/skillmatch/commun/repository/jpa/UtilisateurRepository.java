package tn.esprit.skillmatch.commun.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillmatch.commun.entity.Utilisateur;

import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByEmail(String email);

    boolean existsByEmail(String email);
}
