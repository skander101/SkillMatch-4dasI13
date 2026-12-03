package tn.esprit.skillmatch.commun.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.CreateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UpdateUtilisateurRequest;
import tn.esprit.skillmatch.commun.dto.UserResponse;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public UtilisateurService(UtilisateurRepository utilisateurRepository, PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return utilisateurRepository.findAll()
                .stream()
                .map(this::toUserResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return utilisateurRepository.findById(id)
                .map(this::toUserResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
    }

    public UserResponse create(Utilisateur acteur, CreateUtilisateurRequest request) {
        verifierAttributionRole(acteur, request.role());
        if (utilisateurRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }
        Utilisateur utilisateur = new Utilisateur(
                request.nom(),
                request.email(),
                passwordEncoder.encode(request.password()),
                request.role()
        );
        return toUserResponse(utilisateurRepository.save(utilisateur));
    }

    public UserResponse update(Utilisateur acteur, Long id, UpdateUtilisateurRequest request) {
        Utilisateur utilisateur = findByIdOrThrow(id);
        verifierModificationRole(acteur, utilisateur, request.role());

        utilisateurRepository.findByEmail(request.email())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
                });

        utilisateur.setNom(request.nom());
        utilisateur.setEmail(request.email());
        utilisateur.setRole(request.role());
        if (request.password() != null && !request.password().isBlank()) {
            utilisateur.setPassword(passwordEncoder.encode(request.password()));
        }
        return toUserResponse(utilisateurRepository.save(utilisateur));
    }

    public UserResponse updateRole(Utilisateur acteur, Long id, Role role) {
        Utilisateur utilisateur = findByIdOrThrow(id);
        verifierModificationRole(acteur, utilisateur, role);
        utilisateur.setRole(role);
        return toUserResponse(utilisateurRepository.save(utilisateur));
    }

    public UserResponse updateActive(Utilisateur acteur, Long id, boolean active) {
        Utilisateur utilisateur = findByIdOrThrow(id);
        if (acteur.getRole() == Role.SUPERUSER && Objects.equals(acteur.getId(), utilisateur.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un SUPERUSER ne peut pas désactiver son propre compte");
        }
        if (acteur.getRole() == Role.ADMIN && utilisateur.getRole() == Role.SUPERUSER && !active) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Un administrateur ne peut pas désactiver un SUPERUSER");
        }
        utilisateur.setActive(active);
        return toUserResponse(utilisateurRepository.save(utilisateur));
    }

    public void delete(Utilisateur acteur, Long id) {
        Utilisateur utilisateur = findByIdOrThrow(id);
        if (acteur.getRole() == Role.ADMIN && utilisateur.getRole() == Role.SUPERUSER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Un administrateur ne peut pas supprimer un SUPERUSER");
        }
        utilisateurRepository.deleteById(id);
    }

    private Utilisateur findByIdOrThrow(Long id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
    }

    private void verifierAttributionRole(Utilisateur acteur, Role role) {
        if (acteur.getRole() == Role.ADMIN && role == Role.SUPERUSER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Un administrateur ne peut pas créer un SUPERUSER");
        }
    }

    private void verifierModificationRole(Utilisateur acteur, Utilisateur cible, Role nouveauRole) {
        if (acteur.getRole() == Role.SUPERUSER && Objects.equals(acteur.getId(), cible.getId())
                && cible.getRole() != nouveauRole) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un SUPERUSER ne peut pas changer son propre rôle");
        }
        if (acteur.getRole() == Role.ADMIN && cible.getRole() != nouveauRole
                && (cible.getRole() == Role.SUPERUSER || nouveauRole == Role.SUPERUSER)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Un administrateur ne peut pas attribuer ou retirer le rôle SUPERUSER");
        }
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
