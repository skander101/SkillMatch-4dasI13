package tn.esprit.skillmatch.offres.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.offres.client.ProfilsClient;
import tn.esprit.skillmatch.offres.dto.OffreRequest;
import tn.esprit.skillmatch.offres.dto.OffreRecommandeeResponse;
import tn.esprit.skillmatch.offres.entity.Offre;
import tn.esprit.skillmatch.offres.enums.OffreStatut;
import tn.esprit.skillmatch.offres.event.EvenementOffres;
import tn.esprit.skillmatch.offres.repository.CandidatureRepository;
import tn.esprit.skillmatch.offres.repository.OffreRepository;
import tn.esprit.skillmatch.offres.security.IdentiteService;
import tn.esprit.skillmatch.offres.security.IdentiteService.Identite;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class OffreService {

    private final OffreRepository offres;
    private final CandidatureRepository candidatures;
    private final IdentiteService identites;
    private final ApplicationEventPublisher evenements;
    private final ProfilsClient profils;

    public OffreService(OffreRepository offres, CandidatureRepository candidatures, IdentiteService identites,
                        ApplicationEventPublisher evenements, ProfilsClient profils) {
        this.offres = offres;
        this.candidatures = candidatures;
        this.identites = identites;
        this.evenements = evenements;
        this.profils = profils;
    }

    public Boolean estExpiree(Offre offre) {
        return offre.getDateExpiration() != null && offre.getDateExpiration().isBefore(LocalDate.now());
    }

    public Double calculerScore(Offre offre, List<String> competencesProfil) {
        List<String> competences = offre.getCompetences();
        if (competences == null || competences.isEmpty() || competencesProfil == null) {
            return 0.0;
        }
        Set<String> requises = normaliser(competences);
        if (requises.isEmpty()) {
            return 0.0;
        }
        Set<String> profil = normaliser(competencesProfil);
        long communes = requises.stream().filter(profil::contains).count();
        return 100.0 * communes / requises.size();
    }

    public Double calculerScoreRecommandation(Offre offre, ProfilsClient.ProfilResponse profil) {
        double competences = calculerScore(offre, profil.competences());
        double badges = 0.0;
        Set<String> badgesProfil = normaliser(profil.badges());
        Set<String> competencesOffre = normaliser(offre.getCompetences());
        if (!badgesProfil.isEmpty() && !competencesOffre.isEmpty()) {
            long communs = badgesProfil.stream().filter(competencesOffre::contains).count();
            badges = 100.0 * communs / competencesOffre.size();
        }
        double localisation = 0.0;
        if (profil.localisation() != null && !profil.localisation().isBlank()
                && offre.getLocalisation() != null && !offre.getLocalisation().isBlank()) {
            localisation = profil.localisation().trim().equalsIgnoreCase(offre.getLocalisation().trim()) ? 100.0 : 0.0;
        }
        return (competences * 0.6) + (badges * 0.3) + (localisation * 0.1);
    }

    private Set<String> normaliser(List<String> valeurs) {
        return valeurs.stream()
                .filter(valeur -> valeur != null && !valeur.isBlank())
                .map(valeur -> valeur.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<Offre> lister(String authorization) {
        Identite utilisateur = identites.courante(authorization);
        if ("ADMIN".equals(utilisateur.role()) || "SUPERUSER".equals(utilisateur.role())) return offres.findAll();
        if ("RECRUTEUR".equals(utilisateur.role())) return offres.findByRecruteurId(utilisateur.id());
        return offres.findByStatutAndDateExpirationGreaterThanEqual(OffreStatut.PUBLIEE, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<Offre> mesOffres(String authorization) {
        Identite utilisateur = exigerGestionnaire(authorization);
        return offres.findByRecruteurId(utilisateur.id());
    }

    @Transactional(readOnly = true)
    public List<OffreRecommandeeResponse> recommander(String authorization) {
        Identite utilisateur = identites.courante(authorization);
        if (!"CANDIDAT".equals(utilisateur.role()) && !"SUPERUSER".equals(utilisateur.role()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Opération réservée aux candidats");
        List<Offre> ouvertes = offres.findByStatutAndDateExpirationGreaterThanEqual(OffreStatut.PUBLIEE, LocalDate.now());
        ProfilsClient.ProfilResponse profil;
        try {
            profil = profils.profil(utilisateur.id(), authorization);
        } catch (Exception e) {
            return recentesSansScore();
        }
        if (profil == null) return recentesSansScore();
        return ouvertes.stream()
                .map(o -> OffreRecommandeeResponse.depuis(o, calculerScoreRecommandation(o, profil)))
                .sorted(Comparator.comparing(OffreRecommandeeResponse::score, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(OffreRecommandeeResponse::id, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private List<OffreRecommandeeResponse> recentesSansScore() {
        return offres.findTop20ByStatutAndDateExpirationGreaterThanEqualOrderByIdDesc(OffreStatut.PUBLIEE, LocalDate.now())
                .stream().map(o -> OffreRecommandeeResponse.depuis(o, null)).toList();
    }

    @Transactional(readOnly = true)
    public Offre consulter(Long id, String authorization) {
        return trouverAccessible(id, identites.courante(authorization));
    }

    public Offre creer(OffreRequest demande, String authorization) {
        Identite utilisateur = exigerGestionnaire(authorization);
        if (demande.statut() != OffreStatut.BROUILLON) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Créer d'abord un brouillon");
        }
        verifierDonnees(demande);
        Long proprietaire = utilisateur.id();
        if ("ADMIN".equals(utilisateur.role())) {
            identites.verifierRecruteur(demande.recruteurId(), authorization);
            proprietaire = demande.recruteurId();
        } else if ("SUPERUSER".equals(utilisateur.role())) {
            if (demande.recruteurId() != null) {
                identites.verifierRecruteur(demande.recruteurId(), authorization);
                proprietaire = demande.recruteurId();
            }
        } else if (demande.recruteurId() != null && !proprietaire.equals(demande.recruteurId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Impossible de choisir un autre recruteur");
        }
        Offre offre = new Offre();
        remplir(offre, demande);
        offre.setRecruteurId(proprietaire);
        return offres.save(offre);
    }

    public Offre modifier(Long id, OffreRequest demande, String authorization) {
        Identite utilisateur = exigerGestionnaire(authorization);
        Offre offre = trouverAccessible(id, utilisateur);
        if (demande.recruteurId() != null && !offre.getRecruteurId().equals(demande.recruteurId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le propriétaire d'une offre ne peut pas être changé");
        }
        verifierDonnees(demande);
        OffreStatut ancien = offre.getStatut();
        remplir(offre, demande);
        Offre resultat = offres.save(offre);
        if (ancien != OffreStatut.PUBLIEE && offre.getStatut() == OffreStatut.PUBLIEE) {
            evenements.publishEvent(EvenementOffres.offrePubliee(offre));
        }
        return resultat;
    }

    public void supprimer(Long id, String authorization) {
        Identite utilisateur = exigerGestionnaire(authorization);
        Offre offre = trouverAccessible(id, utilisateur);
        if (candidatures.existsByOffreId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette offre possède des candidatures : fermez-la au lieu de la supprimer");
        }
        offres.delete(offre);
        offres.flush();
    }

    private Offre trouverAccessible(Long id, Identite utilisateur) {
        Offre offre = offres.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        if ("CANDIDAT".equals(utilisateur.role())) {
            if (offre.getStatut() != OffreStatut.PUBLIEE || estExpiree(offre)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette offre n'est pas ouverte");
            }
        } else if (!"ADMIN".equals(utilisateur.role()) && !"SUPERUSER".equals(utilisateur.role()) && !offre.getRecruteurId().equals(utilisateur.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette offre appartient à un autre recruteur");
        }
        return offre;
    }

    private Identite exigerGestionnaire(String authorization) {
        Identite utilisateur = identites.courante(authorization);
        if (!"ADMIN".equals(utilisateur.role()) && !"SUPERUSER".equals(utilisateur.role()) && !"RECRUTEUR".equals(utilisateur.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Opération réservée aux recruteurs et administrateurs");
        }
        return utilisateur;
    }

    private void verifierDonnees(OffreRequest demande) {
        boolean expiree = demande.dateExpiration().isBefore(LocalDate.now());
        if (expiree) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date d'expiration doit être aujourd’hui ou dans le futur");
        }
        if (demande.statut() == OffreStatut.EXPIREE && !expiree) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Une offre expirée doit avoir une date passée");
        }
        if (demande.salaire() != null && !Double.isFinite(demande.salaire())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Salaire invalide");
        }
    }

    private void remplir(Offre offre, OffreRequest demande) {
        offre.setTitre(demande.titre().trim());
        offre.setDescription(demande.description());
        offre.setCompetences(new ArrayList<>(demande.competences()));
        offre.setLocalisation(demande.localisation());
        offre.setContrat(demande.contrat());
        offre.setSalaire(demande.salaire());
        offre.setDateExpiration(demande.dateExpiration());
        offre.setStatut(demande.statut());
        offre.setNomEntreprise(demande.nomEntreprise());
        offre.setEntrepriseId(demande.entrepriseId());
        offre.setTestRequisId(demande.testRequisId());
    }
}
