package tn.esprit.skillmatch.profils.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tn.esprit.skillmatch.profils.dto.CVResponse;
import tn.esprit.skillmatch.profils.service.ProfilService;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "CV", description = "Gestion des CV")
@SecurityRequirement(name = "bearerAuth")
public class CVController {

    private final ProfilService profilService;

    public CVController(ProfilService profilService) {
        this.profilService = profilService;
    }

    @PostMapping(value = "/profiles/me/cv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Téléverser un CV", description = "Téléverse un CV (PDF, max 5 Mo, limite de 3 CVs par profil).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "CV enregistré"),
            @ApiResponse(responseCode = "400", description = "Fichier invalide"),
            @ApiResponse(responseCode = "413", description = "Fichier trop volumineux (> 5 Mo)"),
            @ApiResponse(responseCode = "422", description = "Limite de 3 CVs atteinte")
    })
    public CVResponse upload(
            @Parameter(hidden = true) @RequestAttribute("userId") Long userId,
            @Parameter(description = "Fichier CV (PDF)", required = true, schema = @Schema(type = "string", format = "binary"))
            @RequestPart("file") MultipartFile file) {
        return profilService.uploadCV(userId, file);
    }

    @GetMapping("/profiles/me/cv")
    @Operation(summary = "Lister mes CVs")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des CVs"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Profil introuvable")
    })
    public List<CVResponse> mesCVs(@Parameter(hidden = true) @RequestAttribute("userId") Long userId) {
        return profilService.findCVs(userId);
    }

    @DeleteMapping("/profiles/me/cv/{cvId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un de mes CVs")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "CV supprimé"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "CV introuvable")
    })
    public void supprimer(
            @Parameter(hidden = true) @RequestAttribute("userId") Long userId,
            @Parameter(description = "Identifiant du CV") @PathVariable Long cvId) {
        profilService.supprimerCV(userId, cvId);
    }

    @GetMapping("/profiles/{userId}/cv")
    @Operation(summary = "Lister les CVs d'un utilisateur", description = "Endpoint interne (appelé par un autre service)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des CVs"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "Profil introuvable")
    })
    public List<CVResponse> cvsParUtilisateur(
            @Parameter(hidden = true) @RequestAttribute("role") String role,
            @Parameter(description = "Identifiant de l'utilisateur") @PathVariable Long userId) {
        exigerAccesInterne(role);
        return profilService.findCVs(userId);
    }

    @GetMapping("/profiles/{userId}/cv/{cvId}")
    @Operation(summary = "Récupérer un CV d'un utilisateur", description = "Endpoint interne (appelé par un autre service)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "CV trouvé"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "CV introuvable")
    })
    public CVResponse cvParUtilisateur(
            @Parameter(hidden = true) @RequestAttribute("role") String role,
            @Parameter(description = "Identifiant de l'utilisateur") @PathVariable Long userId,
            @Parameter(description = "Identifiant du CV") @PathVariable Long cvId) {
        exigerAccesInterne(role);
        return profilService.findCV(userId, cvId);
    }

    private void exigerAccesInterne(String role) {
        if (!"INTERNAL".equals(role) && !"ADMIN".equals(role) && !"SUPERUSER".equals(role) && !"RECRUTEUR".equals(role)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Accès réservé aux appels internes");
        }
    }
}
