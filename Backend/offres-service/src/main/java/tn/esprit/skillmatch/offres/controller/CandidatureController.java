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
import tn.esprit.skillmatch.offres.dto.*;
import tn.esprit.skillmatch.offres.service.CandidatureService;
import java.util.List;

@Tag(name = "Candidatures", description = "Gestion des candidatures")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "JWT absent, invalide ou expiré")
@ApiResponse(responseCode = "403", description = "Droits insuffisants")
@RestController
@RequestMapping("/api/applications")
public class CandidatureController {

    private final CandidatureService service;

    public CandidatureController(CandidatureService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les candidatures")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping
    public List<CandidatureResponse> lister(@Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        return service.lister(token);
    }

    @Hidden
    @Operation(summary = "Vérifier l'existence d'une candidature")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping("/exists")
    public boolean existe(@RequestParam Long offreId, @RequestParam Long utilisateurId) {
        return service.existe(offreId, utilisateurId);
    }

    @Operation(summary = "Consulter une candidature")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping("/{id}")
    public CandidatureResponse consulter(@PathVariable Long id, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        return service.consulter(id, token);
    }

    @Hidden
    @Operation(summary = "Consulter une candidature (interne)")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @GetMapping("/internal/{id}")
    public CandidatureResponse consulterInterne(@PathVariable Long id) {
        return service.consulterInterne(id);
    }

    @Operation(summary = "Créer une candidature")
    @ApiResponse(responseCode = "201", description = "Opération réussie")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CandidatureResponse creer(@Valid @RequestBody CandidatureRequest demande, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        return service.creer(demande, token);
    }

    @Operation(summary = "Modifier une candidature")
    @ApiResponse(responseCode = "200", description = "Opération réussie")
    @PutMapping("/{id}")
    public CandidatureResponse modifier(@PathVariable Long id, @Valid @RequestBody CandidatureUpdate demande, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        return service.modifier(id, demande, token);
    }

    @Operation(summary = "Supprimer une candidature")
    @ApiResponse(responseCode = "204", description = "Opération réussie")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id, @Parameter(hidden = true) @RequestHeader(value = "Authorization", required = false) String token) {
        service.supprimer(id, token);
    }
}
