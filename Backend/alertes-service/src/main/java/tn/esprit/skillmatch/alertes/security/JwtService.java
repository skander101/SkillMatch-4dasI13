package tn.esprit.skillmatch.alertes.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class JwtService {

    private static final List<String> ROLE_PRIORITY = List.of("SUPERUSER", "ADMIN", "RECRUTEUR", "CANDIDAT");

    private final JwtDecoder jwtDecoder;

    public JwtService(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    public Jwt parseJwt(String token) {
        return jwtDecoder.decode(token);
    }

    public String extractEmail(Jwt jwt) {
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

    public String extractRole(Jwt jwt) {
        Map<String, Object> access = jwt.getClaimAsMap("realm_access");
        if (access != null && access.get("roles") instanceof Collection<?> rawRoles) {
            List<String> roles = rawRoles.stream().map(Object::toString).toList();
            for (String candidate : ROLE_PRIORITY) {
                if (roles.contains(candidate)) {
                    return candidate;
                }
            }
        }
        String flat = jwt.getClaimAsString("role");
        return flat == null ? null : flat.toUpperCase(Locale.ROOT);
    }

    public Long extractUserId(Jwt jwt) {
        Object claim = jwt.getClaims().get("userId") != null ? jwt.getClaims().get("userId") : jwt.getClaims().get("id");
        if (claim instanceof Number number) {
            return number.longValue();
        }
        return null;
    }
}
