package tn.esprit.skillmatch.alertes.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import tn.esprit.skillmatch.alertes.client.CommunClient;

/** Notifications belong to the authenticated user, whether candidate or recruiter. */
@Component
public class NotificationInterceptor implements HandlerInterceptor {
    private final JwtService jwtService;
    private final CommunClient communClient;

    public NotificationInterceptor(JwtService jwtService, CommunClient communClient) {
        this.jwtService = jwtService;
        this.communClient = communClient;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        }
        Claims claims;
        try {
            claims = jwtService.parseClaims(authorization.substring(7));
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide ou expiré");
        }
        // Commun remains the source of user identities; Alertes has no users table.
        Long userId = communClient.fetchUserId(authorization);
        request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE,
                new CurrentUser(userId, claims.getSubject(), claims.get("role", String.class)));
        return true;
    }
}
