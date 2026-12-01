package tn.esprit.skillmatch.offres.dto;

import tn.esprit.skillmatch.offres.entity.Offre;
import java.time.LocalDate;
import java.util.List;

public record OffreRecommandeeResponse(
        Long id,
        String titre,
        String description,
        List<String> competences,
        String localisation,
        String contrat,
        Double salaire,
        LocalDate dateExpiration,
        String nomEntreprise,
        Double score
) {
    public static OffreRecommandeeResponse depuis(Offre o, Double score) {
        return new OffreRecommandeeResponse(o.getId(), o.getTitre(), o.getDescription(), o.getCompetences(),
                o.getLocalisation(), o.getContrat() == null ? null : o.getContrat().name(), o.getSalaire(),
                o.getDateExpiration(), o.getNomEntreprise(), score);
    }
}
