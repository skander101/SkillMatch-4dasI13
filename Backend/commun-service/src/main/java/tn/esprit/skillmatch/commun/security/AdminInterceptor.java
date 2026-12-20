package tn.esprit.skillmatch.commun.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.net.URI;
import java.util.Collection;

@Component
public class AdminInterceptor implements HandlerInterceptor {

    private final KeycloakTokenService keycloakTokens;
    private final ObjectMapper objectMapper;

    public AdminInterceptor(KeycloakTokenService keycloakTokens, ObjectMapper objectMapper) {
        this.keycloakTokens = keycloakTokens;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7) {
            writeError(response, 401, "Authentification requise");
            return false;
        }

        try {
            Collection<GrantedAuthority> authorities = keycloakTokens.authorities(
                    keycloakTokens.verify(authorization.substring(7)));
            boolean admin = authorities.stream().anyMatch(authority ->
                    "ROLE_ADMIN".equals(authority.getAuthority())
                            || "ROLE_SUPERUSER".equals(authority.getAuthority()));
            if (!admin) {
                writeError(response, 403, "Accès réservé aux administrateurs");
                return false;
            }
        } catch (JwtException | IllegalArgumentException exception) {
            writeError(response, 401, "Token invalide");
            return false;
        }
        return true;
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
