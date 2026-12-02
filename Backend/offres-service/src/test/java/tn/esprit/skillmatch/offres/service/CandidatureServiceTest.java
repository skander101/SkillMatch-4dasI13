package tn.esprit.skillmatch.offres.service; // Tests courts des règles essentielles.

import org.junit.jupiter.api.*; // Tests et préparation.
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith; // Active Mockito.
import org.mockito.*; // Faux repositories.
import org.mockito.junit.jupiter.MockitoExtension; // Support Mockito.
import org.mockito.junit.jupiter.MockitoSettings; // Autorise les stubs non utilisés.
import org.mockito.quality.Strictness; // Niveau de sévérité des stubs.
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException; // Erreurs attendues.
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.skillmatch.offres.event.EvenementOffres;
import tn.esprit.skillmatch.offres.dto.*; // Formulaires.
import tn.esprit.skillmatch.offres.entity.*; // Entités.
import tn.esprit.skillmatch.offres.enums.*; // Statuts.
import tn.esprit.skillmatch.offres.repository.*; // Repositories simulés.
import tn.esprit.skillmatch.offres.security.IdentiteService; // Identité simulée.
import tn.esprit.skillmatch.offres.security.IdentiteService.Identite;
import tn.esprit.skillmatch.offres.client.ProfilsClient; // Faux client profils.
import tn.esprit.skillmatch.offres.client.TestsClient; // Faux client tests.
import java.time.LocalDate; // Date de l'offre.
import java.time.LocalDateTime; // Dates simulées pour vérifier les deux sens de tri.
import java.util.List; // Liste des candidatures.
import java.util.Optional; // Résultats des recherches.
import static org.junit.jupiter.api.Assertions.*; // Vérifications.
import static org.mockito.Mockito.*; // Simulation.

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CandidatureServiceTest {
    @Mock CandidatureRepository candidatures;
    @Mock OffreRepository offres;
    @Mock IdentiteService identites;
    @Mock ApplicationEventPublisher evenements;
    @Mock ProfilsClient profilsClient;
    @Mock TestsClient testsClient;
    CandidatureService service;
    Offre offre;
    Candidature candidature;
    final String token = "Bearer test";

    @BeforeEach
    void preparer() { // Jeu de données local, sans MySQL.
        service = new CandidatureService(candidatures, offres, identites, evenements, new tn.esprit.skillmatch.offres.service.OffreService(null, null, null, null, null), profilsClient, testsClient);
        offre = new Offre();
        offre.setId(10L);
        offre.setRecruteurId(2L);
        offre.setStatut(OffreStatut.PUBLIEE);
        offre.setDateExpiration(LocalDate.now().plusDays(10));
        candidature = new Candidature();
        candidature.setOffre(offre);
        candidature.setUserId(1L);
        candidature.setCvId(3L);
        candidature.setLettre("Je suis motivé pour rejoindre votre équipe Java.");
        candidature.setDateEntretien(LocalDateTime.now().plusDays(1));
        candidature.setNoteRecruteur(8);
        candidature.setCommentaireRecruteur("Profil intéressant");
    }

    @Test
    void creationRefuseUsurpationOffreFermeeEtDoublon() {
        connecter("CANDIDAT", 1L);
        erreur(403, () -> service.creer(new CandidatureRequest(10L, "Lettre", 3L, 9L), token)); // Faux propriétaire.
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        offre.setStatut(OffreStatut.FERMEE);
        erreur(409, () -> service.creer(demande(), token)); // Offre fermée.
        offre.setStatut(OffreStatut.PUBLIEE);
        offre.setDateExpiration(LocalDate.now().minusDays(1));
        erreur(422, () -> service.creer(demande(), token)); // Offre expirée (validation avant la règle métier).
        offre.setDateExpiration(LocalDate.now().plusDays(10));
        when(candidatures.existsByUserIdAndOffreId(1L, 10L)).thenReturn(true);
        erreur(409, () -> service.creer(demande(), token)); // Déjà postulé.
    }

    @Test
    void candidatNePeutPasSeNoterNiModifierApresTraitement() {
        connecter("CANDIDAT", 1L);
        when(candidatures.findById(5L)).thenReturn(Optional.of(candidature));
        erreur(403, () -> service.modifier(5L, new CandidatureUpdate(null, null, CandidatureStatut.ACCEPTEE, null, 20, null), token));
        candidature.setStatut(CandidatureStatut.PRESELECTIONNEE);
        erreur(409, () -> service.modifier(5L, new CandidatureUpdate("Lettre", 3L, null, null, null, null), token));
        erreur(409, () -> service.supprimer(5L, token)); // Retrait trop tardif.
    }

    @Test
    void autreCandidatEtAutreRecruteurSontRefuses() {
        when(candidatures.findById(5L)).thenReturn(Optional.of(candidature));
        connecter("CANDIDAT", 9L);
        erreur(403, () -> service.consulter(5L, token));
        connecter("RECRUTEUR", 9L);
        erreur(403, () -> service.consulter(5L, token));
        connecter("RECRUTEUR", 2L);
        erreur(403, () -> service.supprimer(5L, token)); // Même le propriétaire de l'offre ne peut pas supprimer.
        erreur(403, () -> service.creer(demande(), token)); // Il ne peut pas postuler non plus.
        candidature.setDateEntretien(null);
        erreur(409, () -> service.modifier(5L, new CandidatureUpdate(null, null, CandidatureStatut.ENTRETIEN_PLANIFIE, null, null, null), token));
        candidature.setDateEntretien(LocalDateTime.now().plusDays(1));
        when(candidatures.save(candidature)).thenReturn(candidature);
        assertEquals(8, service.modifier(5L, new CandidatureUpdate(null, null, CandidatureStatut.PRESELECTIONNEE, null, 8, "Avis favorable"), token).noteRecruteur()); // Traitement autorisé.
        candidature.setStatut(CandidatureStatut.RETIREE);
        erreur(409, () -> service.modifier(5L, new CandidatureUpdate(null, null, CandidatureStatut.ACCEPTEE, null, null, null), token)); // Retrait respecté.
    }

    @Test
    void refuseUneCandidatureSansCv() {
        connecter("CANDIDAT", 1L);
        erreur(400, () -> service.creer(new CandidatureRequest(10L, "Lettre de motivation avec CV", null, null), token));
        verify(profilsClient, never()).verifierCv(any(), any(), any());
    }

    @Test
    void refuseUnCvIntrouvable() {
        connecter("CANDIDAT", 1L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "CV introuvable"))
                .when(profilsClient).verifierCv(1L, 3L, token);
        erreur(404, () -> service.creer(demande(), token));
        verify(candidatures, never()).saveAndFlush(any());
    }

    @Test
    void refuseLeCvDUnAutreCandidat() {
        connecter("CANDIDAT", 1L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce CV ne vous appartient pas"))
                .when(profilsClient).verifierCv(1L, 3L, token);
        erreur(403, () -> service.creer(demande(), token));
    }

    @Test
    void retourne503SiProfilsEstIndisponible() {
        connecter("CANDIDAT", 1L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service profils indisponible"))
                .when(profilsClient).verifierCv(1L, 3L, token);
        erreur(503, () -> service.creer(demande(), token));
    }

    @Test
    void enregistreLeCvChoisi() {
        connecter("CANDIDAT", 1L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        when(candidatures.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
        assertEquals(3L, service.creer(demande(), token).cvId());
        verify(profilsClient).verifierCv(1L, 3L, token);
        verifyNoInteractions(testsClient); // Aucun test requis : le service tests n'est pas appelé.
    }

    @Test
    void sansTestRequisNeContactePasLeServiceTests() {
        connecter("CANDIDAT", 1L);
        offre.setTestRequisId(null);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        when(candidatures.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
        assertEquals(3L, service.creer(demande(), token).cvId());
        verify(testsClient, never()).aReussi(any(), any(), any());
    }

    @Test
    void accepteQuandLeTestRequisEstReussi() {
        connecter("CANDIDAT", 1L);
        offre.setTestRequisId(77L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        when(testsClient.aReussi(1L, 77L, token)).thenReturn(true);
        when(candidatures.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
        assertEquals(3L, service.creer(demande(), token).cvId());
        verify(testsClient).aReussi(1L, 77L, token);
    }

    @Test
    void refuseQuandLeTestRequisNEstPasReussi() {
        connecter("CANDIDAT", 1L);
        offre.setTestRequisId(77L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        when(testsClient.aReussi(1L, 77L, token)).thenReturn(false);
        erreur(403, () -> service.creer(demande(), token));
        verify(candidatures, never()).saveAndFlush(any());
    }

    @Test
    void retourne503SiTestsEstIndisponible() {
        connecter("CANDIDAT", 1L);
        offre.setTestRequisId(77L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service tests indisponible"))
                .when(testsClient).aReussi(1L, 77L, token);
        erreur(503, () -> service.creer(demande(), token));
        verify(candidatures, never()).saveAndFlush(any());
    }

    @Test
    void adminVerifieLeCandidatAvantDeCreer() {
        connecter("ADMIN", 9L);
        when(offres.findById(10L)).thenReturn(Optional.of(offre));
        when(candidatures.saveAndFlush(any())).thenAnswer(appel -> appel.getArgument(0));
        assertEquals(7L, service.creer(new CandidatureRequest(10L, "Lettre", 3L, 7L), token).userId());
        verify(identites).verifierCandidat(7L, token); // Vérification serveur exigée.
        verify(evenements).publishEvent(argThat((Object e) -> e instanceof EvenementOffres v && v.type().equals("ApplicationSubmitted")));
    }



    private CandidatureRequest demande() { return new CandidatureRequest(10L, "Lettre", 3L, null); } // Candidat de session.

    @ParameterizedTest
    @ValueSource(strings = {"CANDIDAT", "ADMIN"})
    void refuseUneLettreVideLorsDeLaModification(String role) {
        connecter(role, 1L);
        when(candidatures.findById(5L)).thenReturn(Optional.of(candidature));
        erreur(400, () -> service.modifier(5L, new CandidatureUpdate(" \n ", 1L, null, null, null, null), token));
        verify(candidatures, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"RECRUTEUR", "ADMIN"})
    void refuseUnAncienEntretienMemeInchange(String role) {
        connecter(role, 2L);
        candidature.setStatut(CandidatureStatut.ENTRETIEN_PLANIFIE);
        candidature.setDateEntretien(LocalDateTime.now().minusDays(1));
        when(candidatures.findById(5L)).thenReturn(Optional.of(candidature));
        erreur(400, () -> service.modifier(5L, new CandidatureUpdate(null, null, null, null, null, "Avis favorable"), token));
        verify(candidatures, never()).save(any());
    }

    @Test
    void signaleLeChangementDeStatutMaisPasUnStatutInchange() {
        connecter("RECRUTEUR", 2L);
        when(candidatures.findById(5L)).thenReturn(Optional.of(candidature));
        when(candidatures.save(candidature)).thenReturn(candidature);
        var demande = new CandidatureUpdate(null, null, CandidatureStatut.PRESELECTIONNEE, null, null, null);
        service.modifier(5L, demande, token);
        ArgumentCaptor<EvenementOffres> capture = ArgumentCaptor.forClass(EvenementOffres.class);
        verify(evenements).publishEvent(capture.capture());
        assertEquals("RECUE", ((EvenementOffres.StatutChange) capture.getValue().donnees()).ancienStatut());
        clearInvocations(evenements);
        erreur(409, () -> service.modifier(5L, demande, token)); // Même statut refusé.
        connecter("CANDIDAT", 1L);
        candidature.setStatut(CandidatureStatut.RECUE);
        service.supprimer(5L, token);
        verify(candidatures).delete(candidature);
        verifyNoInteractions(evenements);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CANDIDAT", "ADMIN"})
    void supprimeDefinitivementSelonLesDroits(String role) {
        connecter(role, 1L);
        if (role.equals("ADMIN")) candidature.setStatut(CandidatureStatut.ACCEPTEE);
        when(candidatures.findById(5L)).thenReturn(Optional.of(candidature));
        service.supprimer(5L, token);
        verify(candidatures).delete(candidature);
        verify(candidatures, never()).save(any());
        verifyNoInteractions(evenements);
        when(candidatures.findById(5L)).thenReturn(Optional.empty());
        erreur(404, () -> service.consulter(5L, token));
    }

    private void connecter(String role, Long id) { when(identites.courante(token)).thenReturn(new Identite(id, "Test", "test@example.invalid", role)); } // Identité de test.

    private void erreur(int code, Runnable action) {
        assertEquals(code, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value()); // Vérifie le refus exact.
    }
}
