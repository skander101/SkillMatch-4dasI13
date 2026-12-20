package tn.esprit.skillmatch.offres.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class JwtVerifier {

    private static final List<String> ALLOWED_ROLES = List.of("ADMIN", "RECRUTEUR", "CANDIDAT");

    private final JwtDecoder jwtDecoder;

    public JwtVerifier(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    public VerifiedToken verifier(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.substring(7).isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        }
        try {
            Jwt jwt = jwtDecoder.decode(authorization.substring(7));
            Instant expiresAt = jwt.getExpiresAt();
            if (expiresAt == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide");
            }
            if (expiresAt.isBefore(Instant.now().minusSeconds(60))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expirée");
            }
            String email = extractEmail(jwt);
            String role = extractRole(jwt);
            if (email == null || email.isBlank() || role == null || !Set.copyOf(ALLOWED_ROLES).contains(role)) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide");
            }
            return new VerifiedToken(email, role);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (JwtException | IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().toLowerCase(Locale.ROOT).contains("expired")) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expirée");
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide");
        }
    }

    private String extractEmail(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email != null && !email.isBlank()) {
            return email;
        }
        String preferred = jwt.getClaimAsString("preferred_username");
        if (preferred != null && !preferred.isBlank() && preferred.contains("@")) {
            return preferred;
        }
        String subject = jwt.getSubject();
        return subject != null && subject.contains("@") ? subject : null;
    }

    private String extractRole(Jwt jwt) {
        Map<String, Object> access = jwt.getClaimAsMap("realm_access");
        if (access != null && access.get("roles") instanceof Collection<?> rawRoles) {
            List<String> roles = rawRoles.stream().map(Object::toString).toList();
            if (roles.contains("SUPERUSER")) {
                return "SUPERUSER";
            }
            for (String allowed : ALLOWED_ROLES) {
                if (roles.contains(allowed)) {
                    return allowed;
                }
            }
        }
        String flat = jwt.getClaimAsString("role");
        return flat == null ? null : flat.toUpperCase(Locale.ROOT);
    }

    public record VerifiedToken(String email, String role) {
    }
}
