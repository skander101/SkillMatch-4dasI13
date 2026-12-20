package tn.esprit.skillmatch.alertes.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import tn.esprit.skillmatch.alertes.client.CommunClient;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class CandidatInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final CommunClient communClient;
    private final ObjectMapper objectMapper;
    private final Map<String, Long> userIds = new ConcurrentHashMap<>();

    public CandidatInterceptor(JwtService jwtService, CommunClient communClient, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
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
            writeError(response, 401, "Authentification requise");
            return false;
        }

        Jwt jwt;
        try {
            jwt = jwtService.parseJwt(authorization.substring(7));
        } catch (JwtException | IllegalArgumentException exception) {
            String message = exception.getMessage() != null
                    && exception.getMessage().toLowerCase(Locale.ROOT).contains("expired")
                    ? "Session expirée"
                    : "Token invalide";
            writeError(response, 401, message);
            return false;
        }

        String email = jwtService.extractEmail(jwt);
        String role = jwtService.extractRole(jwt);
        if (!"CANDIDAT".equals(role) && !"SUPERUSER".equals(role)) {
            writeError(response, 403, "Accès réservé aux candidats");
            return false;
        }

        Long userId;
        try {
            userId = resolveUserId(jwt, email, authorization);
        } catch (ResponseStatusException exception) {
            writeError(response, exception.getStatusCode().value(), exception.getReason());
            return false;
        }

        request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE, new CurrentUser(userId, email, role));
        return true;
    }

    private Long resolveUserId(Jwt jwt, String email, String authorization) {
        Long claim = jwtService.extractUserId(jwt);
        if (claim != null) {
            return claim;
        }
        return userIds.computeIfAbsent(email, key -> communClient.fetchUserId(authorization));
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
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
