package tn.esprit.skillmatch.commun.controller;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.skillmatch.commun.dto.CreateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UpdateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.security.CurrentUser;
import tn.esprit.skillmatch.commun.security.JwtService;
import tn.esprit.skillmatch.commun.service.AuthService;
import tn.esprit.skillmatch.commun.service.UtilisateurService;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/users")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final AuthService authService;
    private final JwtService jwtService;

    public UtilisateurController(UtilisateurService utilisateurService, AuthService authService, JwtService jwtService) {
        this.utilisateurService = utilisateurService;
        this.authService = authService;
        this.jwtService = jwtService;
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
        try {
            String token = authorization.substring(7);
            return authService.currentUser(jwtService.extractEmail(token));
        } catch (ExpiredJwtException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expirée");
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide");
        }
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
