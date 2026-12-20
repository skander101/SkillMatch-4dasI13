package tn.esprit.skillmatch.commun.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.AuthResponse;
import tn.esprit.skillmatch.commun.dto.LoginRequest;
import tn.esprit.skillmatch.commun.dto.RegisterRequest;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

@Service
@Transactional
public class AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final KeycloakUserProvisioningService keycloakUserProvisioningService;

    public AuthService(UtilisateurRepository utilisateurRepository,
                       PasswordEncoder passwordEncoder,
                       KeycloakUserProvisioningService keycloakUserProvisioningService) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.keycloakUserProvisioningService = keycloakUserProvisioningService;
    }

    public AuthResponse register(RegisterRequest request) {
        if (request.role() != Role.CANDIDAT && request.role() != Role.RECRUTEUR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seuls les rôles CANDIDAT et RECRUTEUR sont autorisés depuis l'inscription publique");
        }
        if (utilisateurRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }

        String keycloakUserId = keycloakUserProvisioningService.createUser(request);
        Utilisateur utilisateur = new Utilisateur(
                request.nom(),
                request.email(),
                passwordEncoder.encode(request.password()),
                request.role()
        );
        try {
            Utilisateur saved = utilisateurRepository.save(utilisateur);
            return toAuthResponse(saved);
        } catch (RuntimeException exception) {
            keycloakUserProvisioningService.deleteUserQuietly(keycloakUserId);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));

        if (!passwordEncoder.matches(request.password(), utilisateur.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
        if (!utilisateur.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte désactivé");
        }

        return toAuthResponse(utilisateur);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String email) {
        return utilisateurRepository.findByEmail(email)
                .map(this::toUserResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
    }

    private AuthResponse toAuthResponse(Utilisateur utilisateur) {
        return new AuthResponse(null, toUserResponse(utilisateur));
    }

    private UserResponse toUserResponse(Utilisateur utilisateur) {
        return new UserResponse(
                utilisateur.getId(),
                utilisateur.getNom(),
                utilisateur.getEmail(),
                utilisateur.getRole(),
                utilisateur.isActive()
        );
    }
}
