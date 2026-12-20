package tn.esprit.skillmatch.commun.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.entity.Utilisateur;
import tn.esprit.skillmatch.commun.repository.jpa.UtilisateurRepository;

import org.springframework.http.HttpStatus;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class KeycloakTokenService {

    private static final List<Role> ROLE_PRIORITY = List.of(
            Role.SUPERUSER, Role.ADMIN, Role.RECRUTEUR, Role.CANDIDAT);

    private final JwtDecoder jwtDecoder;
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public KeycloakTokenService(JwtDecoder jwtDecoder,
                                UtilisateurRepository utilisateurRepository,
                                PasswordEncoder passwordEncoder) {
        this.jwtDecoder = jwtDecoder;
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Jwt verify(String token) {
        return jwtDecoder.decode(token);
    }

    public String email(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email != null && !email.isBlank()) {
            return email;
        }
        String preferred = jwt.getClaimAsString("preferred_username");
        if (preferred != null && !preferred.isBlank() && preferred.contains("@")) {
            return preferred;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide");
    }

    public String nom(Jwt jwt) {
        String given = jwt.getClaimAsString("given_name");
        if (given != null && !given.isBlank()) {
            return given;
        }
        String preferred = jwt.getClaimAsString("preferred_username");
        return preferred != null && !preferred.isBlank() ? preferred : email(jwt);
    }

    public Role role(Jwt jwt) {
        List<String> realmRoles = realmRoles(jwt);
        for (Role candidate : ROLE_PRIORITY) {
            if (realmRoles.contains(candidate.name())) {
                return candidate;
            }
        }
        String flat = jwt.getClaimAsString("role");
        if (flat != null) {
            try {
                return Role.valueOf(flat.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Rôle utilisateur absent du token");
    }

    public Collection<GrantedAuthority> authorities(Jwt jwt) {
        return realmRoles(jwt).stream()
                .filter(role -> ROLE_PRIORITY.stream().anyMatch(candidate -> candidate.name().equals(role)))
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .collect(Collectors.toList());
    }

    @Transactional
    public Utilisateur synchroniser(String token) {
        Jwt jwt;
        try {
            jwt = verify(token);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide");
        }
        String email = email(jwt);
        Role role = role(jwt);
        return utilisateurRepository.findByEmail(email)
                .map(existing -> {
                    if (existing.getRole() != role || !existing.isActive()) {
                        existing.setRole(role);
                        existing.setActive(true);
                        utilisateurRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> utilisateurRepository.save(new Utilisateur(
                        nom(jwt), email, passwordEncoder.encode(jwt.getSubject()), role)));
    }

    private List<String> realmRoles(Jwt jwt) {
        Map<String, Object> access = jwt.getClaimAsMap("realm_access");
        if (access == null || !(access.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream().map(Object::toString).collect(Collectors.toList());
    }
}
