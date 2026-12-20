package tn.esprit.skillmatch.messagerie.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tn.esprit.skillmatch.messagerie.exception.ServiceUnavailableException;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuthInterceptor.class);
    private static final List<String> ROLE_PRIORITY = List.of("SUPERUSER", "ADMIN", "RECRUTEUR", "CANDIDAT");
    public static final String AUTHENTICATED_USER_ATTR = "authenticatedUser";

    private final JwtDecoder jwtDecoder;
    private final CommunClient communClient;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(JwtDecoder jwtDecoder, CommunClient communClient, ObjectMapper objectMapper) {
        this.jwtDecoder = jwtDecoder;
        this.communClient = communClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7) {
            writeError(request, response, 401, "Authentification requise");
            return false;
        }

        String token = authorization.substring(7);
        String email;
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(token);
            Instant expiresAt = jwt.getExpiresAt();
            if (expiresAt == null) {
                writeError(request, response, 401, "Token invalide");
                return false;
            }
            if (expiresAt.isBefore(Instant.now())) {
                writeError(request, response, 401, "Session expirée");
                return false;
            }
            email = extractEmail(jwt);
            if (email == null || email.isBlank()) {
                writeError(request, response, 401, "Token invalide");
                return false;
            }
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Token JWT invalide : {}", e.getMessage());
            String message = e.getMessage() != null
                    && e.getMessage().toLowerCase(Locale.ROOT).contains("expired")
                    ? "Session expirée"
                    : "Token invalide";
            writeError(request, response, 401, message);
            return false;
        }

        Object userIdClaim = jwt.getClaims().get("userId") != null ? jwt.getClaims().get("userId") : jwt.getClaims().get("id");
        if (userIdClaim != null) {
            try {
                Long userId = Long.valueOf(userIdClaim.toString());
                String role = extractRole(jwt);
                AuthenticatedUser user = new AuthenticatedUser(userId, email, role != null ? role : "CANDIDAT", token);
                request.setAttribute(AUTHENTICATED_USER_ATTR, user);
                return true;
            } catch (NumberFormatException ignored) {
            }
        }

        try {
            AuthenticatedUser user = communClient.resolveUser(email, token);
            request.setAttribute(AUTHENTICATED_USER_ATTR, user);
            return true;
        } catch (ServiceUnavailableException e) {
            log.error("commun-service indisponible : {}", e.getMessage());
            writeError(request, response, 503, e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("Erreur lors de la résolution de l'utilisateur : {}", e.getMessage(), e);
            writeError(request, response, 503, "commun-service est injoignable : " + e.getMessage());
            return false;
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
            for (String candidate : ROLE_PRIORITY) {
                if (roles.contains(candidate)) {
                    return candidate;
                }
            }
        }
        String flat = jwt.getClaimAsString("role");
        return flat == null ? null : flat.toUpperCase(Locale.ROOT);
    }

    private void writeError(HttpServletRequest request, HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        HttpStatus httpStatus = HttpStatus.valueOf(status);
        ProblemDetail body = ProblemDetail.forStatusAndDetail(httpStatus, message);
        body.setTitle(httpStatus.getReasonPhrase());
        body.setType(URI.create("https://skillmatch.local/errors/" + httpStatus.name().toLowerCase().replace('_', '-')));
        objectMapper.writeValue(response.getWriter(), body);
    }
}
