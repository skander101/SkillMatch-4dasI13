package tn.esprit.skillmatch.commun.controller;

import io.jsonwebtoken.JwtException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.skillmatch.commun.dto.CreateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UpdateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.security.JwtService;
import tn.esprit.skillmatch.commun.service.AuthService;
import tn.esprit.skillmatch.commun.service.UtilisateurService;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.List;

@RestController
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
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token JWT invalide ou expiré");
        }
    }

    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id) {
        return utilisateurService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUtilisateurRequest request) {
        return utilisateurService.create(request);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUtilisateurRequest request) {
        return utilisateurService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        utilisateurService.delete(id);
    }
}
