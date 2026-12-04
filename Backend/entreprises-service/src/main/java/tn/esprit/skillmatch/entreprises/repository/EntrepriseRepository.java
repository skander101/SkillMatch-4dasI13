package tn.esprit.skillmatch.entreprises.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillmatch.entreprises.entity.Entreprise;

import java.util.Optional;

public interface EntrepriseRepository extends JpaRepository<Entreprise, Long> {

    Optional<Entreprise> findByRecruteurId(Long recruteurId);

    boolean existsByRecruteurId(Long recruteurId);

    boolean existsByRecruteurIdAndIdNot(Long recruteurId, Long id);
}
