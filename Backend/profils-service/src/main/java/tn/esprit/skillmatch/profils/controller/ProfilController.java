package tn.esprit.skillmatch.profils.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.skillmatch.profils.dto.CVResponse;
import tn.esprit.skillmatch.profils.dto.CompletenessResponse;
import tn.esprit.skillmatch.profils.dto.ProfilRequest;
import tn.esprit.skillmatch.profils.dto.ProfilResponse;
import tn.esprit.skillmatch.profils.dto.ProfilUpdate;
import tn.esprit.skillmatch.profils.service.ProfilService;

import java.util.List;

@RestController
@RequestMapping("/api/profiles")
public class ProfilController {

    private final ProfilService profilService;

    public ProfilController(ProfilService profilService) {
        this.profilService = profilService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfilResponse creer(@Valid @RequestBody ProfilRequest request) {
        return profilService.creer(request);
    }

    @Hidden
    @GetMapping("/me")
    public ProfilResponse monProfil(@RequestAttribute("userId") Long userId) {
        return profilService.findByUserId(userId);
    }

    @PutMapping("/me")
    public ProfilResponse modifier(@RequestAttribute("userId") Long userId,
                                   @Valid @RequestBody ProfilUpdate update) {
        return profilService.modifier(userId, update);
    }

    @Hidden
    @GetMapping("/me/completeness")
    public CompletenessResponse completude(@RequestAttribute("userId") Long userId) {
        return profilService.completude(userId);
    }

    @GetMapping
    public List<ProfilResponse> tous(@RequestAttribute("role") String role) {
        exigerRole(role);
        return profilService.listerProfils();
    }

    @GetMapping("/cvs")
    @Operation(summary = "Lister tous les CVs (admin/recruteur)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des CVs"),
            @ApiResponse(responseCode = "403", description = "Accès refusé")
    })
    public List<CVResponse> tousLesCVs(@Parameter(hidden = true) @RequestAttribute("role") String role) {
        exigerRole(role);
        return profilService.listerCVs();
    }

    @DeleteMapping("/cv/{cvId}")
    @Operation(summary = "Supprimer un CV (admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "CV supprimé"),
            @ApiResponse(responseCode = "403", description = "Accès refusé"),
            @ApiResponse(responseCode = "404", description = "CV introuvable")
    })
    public ResponseEntity<Void> supprimerCv(
            @Parameter(hidden = true) @RequestAttribute("role") String role,
            @Parameter(description = "Identifiant du CV") @PathVariable Long cvId) {
        exigerAdmin(role);
        profilService.supprimerCVParAdmin(cvId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> supprimer(@RequestAttribute("role") String role, @PathVariable Long userId) {
        exigerAdmin(role);
        profilService.supprimerProfilParAdmin(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{userId}")
    public ProfilResponse parUtilisateur(@RequestAttribute("role") String role, @PathVariable Long userId) {
        if (!"RECRUTEUR".equals(role) && !"ADMIN".equals(role) && !"SUPERUSER".equals(role) && !"INTERNAL".equals(role)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Accès réservé aux recruteurs ou appels internes");
        }
        return profilService.findByUserId(userId);
    }

    private void exigerAdmin(String role) {
        if (!"ADMIN".equals(role) && !"SUPERUSER".equals(role)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Accès réservé aux administrateurs");
        }
    }

    private void exigerRole(String role) {
        if (!"RECRUTEUR".equals(role) && !"ADMIN".equals(role) && !"SUPERUSER".equals(role)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Accès réservé aux recruteurs et administrateurs");
        }
    }
}
