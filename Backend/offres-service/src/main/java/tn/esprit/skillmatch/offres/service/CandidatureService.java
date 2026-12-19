package tn.esprit.skillmatch.offres.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.offres.client.ProfilsClient;
import tn.esprit.skillmatch.offres.client.TestsClient;
import tn.esprit.skillmatch.offres.dto.*;
import tn.esprit.skillmatch.offres.entity.*;
import tn.esprit.skillmatch.offres.enums.*;
import tn.esprit.skillmatch.offres.event.EvenementOffres;
import tn.esprit.skillmatch.offres.repository.*;
import tn.esprit.skillmatch.offres.security.IdentiteService;
import tn.esprit.skillmatch.offres.security.IdentiteService.Identite;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class CandidatureService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CandidatureService.class);

    private final CandidatureRepository candidatures;
    private final OffreRepository offres;
    private final OffreService offreService;
    private final IdentiteService identites;
    private final ApplicationEventPublisher evenements;
    private final ProfilsClient profils;
    private final TestsClient tests;

    public CandidatureService(CandidatureRepository candidatures, OffreRepository offres, IdentiteService identites,
                              ApplicationEventPublisher evenements, OffreService offreService,
                              ProfilsClient profils, TestsClient tests) {
        this.candidatures = candidatures;
        this.offres = offres;
        this.offreService = offreService;
        this.identites = identites;
        this.evenements = evenements;
        this.profils = profils;
        this.tests = tests;
    }

    @Transactional(readOnly = true)
    public List<CandidatureResponse> lister(String token) {
        Identite u = identites.courante(token);
        List<Candidature> liste = switch (u.role()) {
            case "ADMIN" -> candidatures.findAll();
            case "RECRUTEUR" -> candidatures.findByOffreRecruteurId(u.id());
            case "CANDIDAT" -> candidatures.findByUserId(u.id());
            default -> throw erreur(403, "Rôle non autorisé");
        };
        return liste.stream().map(c -> CandidatureResponse.depuis(c, u.role())).toList();
    }

    @Transactional(readOnly = true)
    public CandidatureResponse consulter(Long id, String token) {
        Identite u = identites.courante(token);
        return CandidatureResponse.depuis(trouverAccessible(id, u), u.role());
    }

    @Transactional(readOnly = true)
    public CandidatureResponse consulterInterne(Long id) {
        Candidature c = candidatures.findById(id).orElseThrow(() -> erreur(404, "Candidature introuvable"));
        return CandidatureResponse.depuis(c);
    }

    @Transactional(readOnly = true)
    public boolean existe(Long offreId, Long utilisateurId) {
        if (offreId == null || utilisateurId == null) return false;
        return candidatures.existsByUserIdAndOffreId(utilisateurId, offreId);
    }

    public CandidatureResponse creer(CandidatureRequest d, String token) {
        Identite u = identites.courante(token);
        if (!"CANDIDAT".equals(u.role()) && !"ADMIN".equals(u.role()))
            throw erreur(403, "Opération réservée aux candidats et administrateurs");
        if (d.cvId() == null) throw erreur(400, "Le CV est obligatoire");
        Long candidat = u.id();
        if ("ADMIN".equals(u.role())) {
            identites.verifierCandidat(d.userId(), token);
            candidat = d.userId();
        } else if (d.userId() != null && !candidat.equals(d.userId())) {
            throw erreur(403, "Impossible de postuler au nom d'un autre candidat");
        }

        Offre offre = offres.findById(d.offreId()).orElseThrow(() -> erreur(404, "Offre introuvable"));
        if (offre.getStatut() != OffreStatut.PUBLIEE) throw erreur(409, "Cette offre n'est pas ouverte");
        if (offreService.estExpiree(offre)) throw erreur(422, "Cette offre est expirée");
        if (candidatures.existsByUserIdAndOffreId(candidat, offre.getId())) throw erreur(409, "Vous avez déjà postulé à cette offre");
        log.info("SYNC -> profils-service : verification CV userId={} cvId={}", candidat, d.cvId());
        profils.verifierCv(candidat, d.cvId(), token);
        log.info("SYNC <- profils-service : CV valide userId={} cvId={}", candidat, d.cvId());
        if (offre.getTestRequisId() != null) {
            log.info("SYNC -> tests-service : verification resultat userId={} testId={}", candidat, offre.getTestRequisId());
            boolean reussi = tests.aReussi(candidat, offre.getTestRequisId(), token);
            log.info("SYNC <- tests-service : reussi={} userId={} testId={}", reussi, candidat, offre.getTestRequisId());
            if (!reussi) throw erreur(403, "Le test requis n'a pas été réussi");
        }

        Candidature c = new Candidature();
        c.setOffre(offre);
        c.setUserId(candidat);
        c.setLettre(d.lettre());
        c.setCvId(d.cvId());
        Candidature enregistree = candidatures.saveAndFlush(c);
        evenements.publishEvent(EvenementOffres.candidatureDeposee(enregistree));
        return CandidatureResponse.depuis(enregistree, u.role());
    }

    public CandidatureResponse modifier(Long id, CandidatureUpdate d, String token) {
        Identite u = identites.courante(token);
        Candidature c = trouverAccessible(id, u);
        verifierModification(c, d, u);
        CandidatureStatut ancien = c.getStatut();

        if (d.lettre() != null) c.setLettre(d.lettre());
        if (d.cvId() != null) c.setCvId(d.cvId());
        if (d.statut() != null) c.changerStatut(d.statut());
        if (d.dateEntretien() != null) c.setDateEntretien(d.dateEntretien());
        if (c.getStatut() == CandidatureStatut.ENTRETIEN_PLANIFIE && c.getDateEntretien() == null && d.dateEntretien() == null) {
            throw erreur(400, "La date d'entretien est obligatoire pour ENTRETIEN_PLANIFIE");
        }
        if (d.noteRecruteur() != null) c.setNoteRecruteur(d.noteRecruteur());
        if (d.commentaireRecruteur() != null) c.setCommentaireRecruteur(d.commentaireRecruteur());

        Candidature enregistree = candidatures.save(c);
        if (ancien != c.getStatut()) evenements.publishEvent(EvenementOffres.statutChange(c, ancien));
        return CandidatureResponse.depuis(enregistree, u.role());
    }

    public void supprimer(Long id, String token) {
        Identite u = identites.courante(token);
        Candidature c = trouverAccessible(id, u);
        if ("RECRUTEUR".equals(u.role())) throw erreur(403, "Le recruteur ne peut pas supprimer une candidature");
        if ("CANDIDAT".equals(u.role()) && c.getStatut() != CandidatureStatut.RECUE)
            throw erreur(409, "Seule une candidature RECUE peut être supprimée");
        candidatures.delete(c);
    }

    private Candidature trouverAccessible(Long id, Identite u) {
        Candidature c = candidatures.findById(id).orElseThrow(() -> erreur(404, "Candidature introuvable"));
        boolean autorise = "ADMIN".equals(u.role())
                || ("CANDIDAT".equals(u.role()) && c.getUserId().equals(u.id()))
                || ("RECRUTEUR".equals(u.role()) && c.getOffre().getRecruteurId().equals(u.id()));
        if (!autorise) throw erreur(403, "Cette candidature ne vous est pas accessible");
        return c;
    }

    private void verifierModification(Candidature c, CandidatureUpdate d, Identite u) {
        if ("CANDIDAT".equals(u.role())) {
            boolean retrait = d.statut() == CandidatureStatut.RETIREE;
            boolean modifContenu = d.lettre() != null || d.cvId() != null;
            if (d.dateEntretien() != null || d.noteRecruteur() != null || d.commentaireRecruteur() != null)
                throw erreur(403, "Le candidat ne peut pas modifier les champs de recrutement");
            if (d.statut() != null && !retrait)
                throw erreur(403, "Le candidat peut uniquement retirer sa candidature");
            if (retrait && !c.getStatut().estActive())
                throw erreur(409, "Transition de statut invalide (" + c.getStatut() + " -> " + d.statut() + ") : retrait impossible après décision");
            if (modifContenu && c.getStatut() != CandidatureStatut.RECUE)
                throw erreur(409, "Modification possible uniquement au statut RECUE");
            if (!retrait && !modifContenu)
                return;
        }

        if ("RECRUTEUR".equals(u.role())) {
            if (d.lettre() != null || d.cvId() != null) throw erreur(403, "La lettre et le CV appartiennent au candidat");
            if (d.statut() == CandidatureStatut.RETIREE) throw erreur(403, "Le retrait est réservé au candidat");
            if (c.getStatut() == CandidatureStatut.RETIREE) {
                String msg = d.statut() != null
                        ? "Transition de statut invalide (" + c.getStatut() + " -> " + d.statut() + ") : cette candidature a été retirée"
                        : "Cette candidature a été retirée";
                throw erreur(409, msg);
            }
        }

        if (d.statut() != null && !c.getStatut().peutPasserA(d.statut()))
            throw erreur(409, "Transition de statut invalide : " + c.getStatut() + " -> " + d.statut());

        if ("CANDIDAT".equals(u.role()) && d.statut() == CandidatureStatut.RETIREE) return;

        if (!"RECRUTEUR".equals(u.role()) && (d.lettre() != null || ("CANDIDAT".equals(u.role()) && c.getStatut() == CandidatureStatut.RECUE))) {
            String lettre = d.lettre() == null ? c.getLettre() : d.lettre();
            if (d.lettre() != null && (lettre == null || lettre.trim().length() < 20 || lettre.trim().length() > 10000))
                throw erreur(400, "La lettre est obligatoire : 20 à 10000 caractères");
        }

        CandidatureStatut statutCible = d.statut() == null ? c.getStatut() : d.statut();
        LocalDateTime entretien = d.dateEntretien() == null ? c.getDateEntretien() : d.dateEntretien();
        if (statutCible == CandidatureStatut.ENTRETIEN_PLANIFIE) {
            if (entretien == null || entretien.toLocalDate().isBefore(LocalDateTime.now().toLocalDate()))
                throw erreur(400, "La date d'entretien est obligatoire, aujourd'hui ou dans le futur");
        }
        if (!"CANDIDAT".equals(u.role())) {
            Integer note = d.noteRecruteur() == null ? c.getNoteRecruteur() : d.noteRecruteur();
            String commentaire = d.commentaireRecruteur() == null ? c.getCommentaireRecruteur() : d.commentaireRecruteur();
            boolean traitement = d.statut() != null || d.dateEntretien() != null || d.noteRecruteur() != null || d.commentaireRecruteur() != null;
            if (traitement) {
                if (statutCible == CandidatureStatut.ENTRETIEN_PLANIFIE && (entretien == null || entretien.toLocalDate().isBefore(LocalDateTime.now().toLocalDate())))
                    throw erreur(400, "La date d'entretien est obligatoire, aujourd'hui ou dans le futur");
                if (note == null || note < 0) throw erreur(400, "La note est obligatoire et positive ou nulle");
                if (commentaire == null || commentaire.trim().length() < 5 || commentaire.trim().length() > 10000)
                    throw erreur(400, "Le commentaire est obligatoire : 5 à 10000 caractères");
            }
        }
    }

    private ResponseStatusException erreur(int code, String message) {
        return new ResponseStatusException(HttpStatus.valueOf(code), message);
    }
}
