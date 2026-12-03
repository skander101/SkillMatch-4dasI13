
package tn.esprit.skillmatch.offres.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.skillmatch.offres.dto.OffreRequest;
import tn.esprit.skillmatch.offres.entity.Offre;
import tn.esprit.skillmatch.offres.service.OffreService;
import java.util.List;


// ========== CONTROLLER DES OFFRES ==========

// Indique que cette classe gère les requêtes REST et retourne du JSON.
@Tag(name = "Offres", description = "Gestion des offres")
@ApiResponse(responseCode = "401", description = "JWT absent, invalide ou expiré")
@ApiResponse(responseCode = "403", description = "Droits insuffisants")
@RestController

// Définit l'URL principale des offres.
@RequestMapping("/api/offers")

// Classe qui gère les opérations sur les offres d'emploi.
public class OffreController {


    // ========== DÉCLARATION DU SERVICE ==========

    // Déclare le service qui contient les règles métier des offres.
    private final OffreService service;


    // ========== CONSTRUCTEUR ==========

    // Injecte automatiquement le service dans le contrôleur.
    public OffreController(OffreService service) {

        // Initialise le service utilisé par le contrôleur.
        this.service = service;
    }


    // ========== 1. LISTER LES OFFRES ==========

    // Permet de récupérer les offres avec une requête GET.
    @Operation(summary = "Lister les offres")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping

    // Récupère la liste des offres.
    public List<Offre> lister(@Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {

        // Appelle le service pour retourner les offres autorisées.
        return service.lister(token);
    }


    // ========== 2. LISTER MES OFFRES ==========

    // Permet de récupérer les offres du recruteur connecté.
    @Hidden
    @Operation(summary = "Lister les offres du recruteur connecté")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping("/recommended")

    // Récupère les offres du recruteur.
    public List<Offre> mesOffres(@Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {

        // Appelle le service pour récupérer les offres du recruteur.
        return service.mesOffres(token);
    }


    // ========== 3. CONSULTER UNE OFFRE ==========

    // Permet de récupérer une offre par son identifiant.
    @Operation(summary = "Consulter une offre")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping("/{id}")

    // Récupère les détails d'une offre.
    public Offre consulter(@PathVariable Long id, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {

        // Appelle le service pour consulter l'offre demandée.
        return service.consulter(id, token);
    }


    // ========== 4. CRÉER UNE OFFRE ==========

    // Permet de créer une offre avec une requête POST.
    @Operation(summary = "Créer une offre")
    @ApiResponse(responseCode = "201", description = "Opération réussie")
    @PostMapping
    @SecurityRequirement(name = "bearerAuth")

    // Retourne le code HTTP 201 si la création réussit.
    @ResponseStatus(HttpStatus.CREATED)

    // Reçoit et valide les informations d'une nouvelle offre.
    public Offre creer(@Valid @RequestBody OffreRequest demande, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {

        // Appelle le service pour créer l'offre en brouillon.
        return service.creer(demande, token);
    }


    // ========== 5. MODIFIER UNE OFFRE ==========

    // Permet de modifier une offre avec une requête PUT.
    @Operation(summary = "Modifier une offre")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")

    // Reçoit et valide les informations à modifier.
    public Offre modifier(@PathVariable Long id, @Valid @RequestBody OffreRequest demande, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {

        // Appelle le service pour modifier ou publier l'offre.
        return service.modifier(id, demande, token);
    }


    // ========== 6. SUPPRIMER UNE OFFRE ==========

    // Permet de supprimer une offre avec une requête DELETE.
    @Operation(summary = "Supprimer une offre")
    @ApiResponse(responseCode = "204", description = "Opération réussie")
    @DeleteMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")

    // Retourne le code HTTP 204 si l'opération réussit.
    @ResponseStatus(HttpStatus.NO_CONTENT)

    // Demande la suppression d'une offre.
    public void supprimer(@PathVariable Long id, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {

        // Appelle le service pour vérifier les droits et supprimer l'offre.
        service.supprimer(id, token);
    }

}
