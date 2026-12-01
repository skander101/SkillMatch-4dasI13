package tn.esprit.skillmatch.offres.enums;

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
}
