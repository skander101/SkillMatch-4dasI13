package tn.esprit.skillmatch.commun.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.CreateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UpdateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.security.CurrentUser;
import tn.esprit.skillmatch.commun.security.KeycloakTokenService;
import tn.esprit.skillmatch.commun.service.UtilisateurService;

import java.util.List;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/users")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final KeycloakTokenService keycloakTokens;

    public UtilisateurController(UtilisateurService utilisateurService, KeycloakTokenService keycloakTokens) {
        this.utilisateurService = utilisateurService;
        this.keycloakTokens = keycloakTokens;
    }

    @GetMapping
    public List<UserResponse> findAll() {
        return utilisateurService.findAll();
    }

    @GetMapping("/me")
    public UserResponse me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        }
        Utilisateur utilisateur = keycloakTokens.synchroniser(authorization.substring(7));
        return new UserResponse(utilisateur.getId(), utilisateur.getNom(), utilisateur.getEmail(),
                utilisateur.getRole(), utilisateur.isActive());
    }

    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id) {
        return utilisateurService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUtilisateurRequest request, CurrentUser currentUser) {
        return utilisateurService.create(currentUser.utilisateur(), request);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUtilisateurRequest request,
                               CurrentUser currentUser) {
        return utilisateurService.update(currentUser.utilisateur(), id, request);
    }

    @Hidden
    @PutMapping("/{id}/role")
    public UserResponse updateRole(@PathVariable Long id, @Valid @RequestBody RoleUpdateRequest request,
                                   CurrentUser currentUser) {
        return utilisateurService.updateRole(currentUser.utilisateur(), id, request.role());
    }

    @Hidden
    @PutMapping("/{id}/active")
    public UserResponse updateActive(@PathVariable Long id, @Valid @RequestBody ActiveUpdateRequest request,
                                     CurrentUser currentUser) {
        return utilisateurService.updateActive(currentUser.utilisateur(), id, request.active());
    }

    public record RoleUpdateRequest(@jakarta.validation.constraints.NotNull tn.esprit.skillmatch.commun.entity.Role role) {}
    public record ActiveUpdateRequest(@jakarta.validation.constraints.NotNull Boolean active) {}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, CurrentUser currentUser) {
        utilisateurService.delete(currentUser.utilisateur(), id);
    }
}
