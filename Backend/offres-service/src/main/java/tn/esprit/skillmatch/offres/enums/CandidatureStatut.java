package tn.esprit.skillmatch.offres.enums;

import java.util.Arrays;
import java.util.List;

public enum CandidatureStatut {
    RECUE, PRESELECTIONNEE, ENTRETIEN_PLANIFIE, ACCEPTEE, REFUSEE, RETIREE;

    public boolean estActive() {
        return this != ACCEPTEE && this != REFUSEE && this != RETIREE;
    }

    public boolean peutPasserA(CandidatureStatut cible) {
        if (cible == null || cible == this) return false;
        if (cible == REFUSEE) return estActive();
        if (cible == RETIREE) return estActive();
        return switch (this) {
            case RECUE -> cible == PRESELECTIONNEE;
            case PRESELECTIONNEE -> cible == ENTRETIEN_PLANIFIE;
            case ENTRETIEN_PLANIFIE -> cible == ACCEPTEE;
            default -> false;
        };
    }

    public List<CandidatureStatut> transitionsAutorisees(String role) {
        if ("CANDIDAT".equals(role)) {
            return estActive() ? List.of(RETIREE) : List.of();
        }
        if ("RECRUTEUR".equals(role)) {
            return Arrays.stream(values())
                    .filter(cible -> cible != RETIREE && peutPasserA(cible))
                    .toList();
        }
        if ("ADMIN".equals(role) || "SUPERUSER".equals(role)) {
            return Arrays.stream(values())
                    .filter(this::peutPasserA)
                    .toList();
        }
        return List.of();
    }
}
