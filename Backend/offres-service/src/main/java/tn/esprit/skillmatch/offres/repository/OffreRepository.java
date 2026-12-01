package tn.esprit.skillmatch.offres.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillmatch.offres.entity.Offre;
import tn.esprit.skillmatch.offres.enums.OffreStatut;
import java.time.LocalDate;
import java.util.List;

public interface OffreRepository extends JpaRepository<Offre, Long> {

    List<Offre> findByRecruteurId(Long recruteurId);

    List<Offre> findByStatutAndDateExpirationGreaterThanEqual(OffreStatut statut, LocalDate date);

    List<Offre> findTop20ByStatutAndDateExpirationGreaterThanEqualOrderByIdDesc(OffreStatut statut, LocalDate date);

    List<Offre> findByStatutAndDateExpirationBefore(OffreStatut statut, LocalDate date);
}
