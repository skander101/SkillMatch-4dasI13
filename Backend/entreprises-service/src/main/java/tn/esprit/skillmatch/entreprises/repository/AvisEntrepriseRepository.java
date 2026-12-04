package tn.esprit.skillmatch.entreprises.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillmatch.entreprises.entity.AvisEntreprise;
import tn.esprit.skillmatch.entreprises.entity.StatutModeration;

import java.util.List;

public interface AvisEntrepriseRepository extends JpaRepository<AvisEntreprise, Long> {

    boolean existsByEntreprise_IdAndUtilisateurId(Long entrepriseId, Long utilisateurId);

    List<AvisEntreprise> findByEntreprise_IdAndStatutOrderByDateCreationDesc(Long entrepriseId, StatutModeration statut);

    List<AvisEntreprise> findByEntreprise_IdAndStatut(Long entrepriseId, StatutModeration statut);

    List<AvisEntreprise> findByStatutOrderByDateCreationDesc(StatutModeration statut);

    List<AvisEntreprise> findByUtilisateurId(Long utilisateurId);

    List<AvisEntreprise> findByEntreprise_Id(Long entrepriseId);
}
