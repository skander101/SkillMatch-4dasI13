package tn.esprit.skillmatch.alertes.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import tn.esprit.skillmatch.alertes.client.CommunClient;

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
        Jwt jwt;
        try {
            jwt = jwtService.parseJwt(authorization.substring(7));
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalide ou expiré");
        }
        Long userId = communClient.fetchUserId(authorization);
        request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE,
                new CurrentUser(userId, jwtService.extractEmail(jwt), jwtService.extractRole(jwt)));
        return true;
    }
}
