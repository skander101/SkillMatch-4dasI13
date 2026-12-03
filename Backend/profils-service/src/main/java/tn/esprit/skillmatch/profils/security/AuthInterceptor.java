package tn.esprit.skillmatch.profils.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.HandlerInterceptor;
import tn.esprit.skillmatch.profils.exception.IdentityResolutionException;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

import java.net.URI;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final IdentityResolver identityResolver;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(IdentityResolver identityResolver, ObjectMapper objectMapper) {
        this.identityResolver = identityResolver;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("true".equalsIgnoreCase(request.getHeader("X-Internal-Call"))) {
            request.setAttribute("userId", null);
            request.setAttribute("email", "internal");
            request.setAttribute("role", "INTERNAL");
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            writeError(response, 401, "Authentification requise");
            return false;
        }
        try {
            IdentityResolver.Identity identity = identityResolver.resolve(header.substring(7));
            request.setAttribute("userId", identity.userId());
            request.setAttribute("email", identity.email());
            request.setAttribute("role", identity.role());
            return true;
        } catch (ExpiredJwtException exception) {
            writeError(response, 401, "Session expirée");
            return false;
        } catch (JwtException | RestClientException | IdentityResolutionException exception) {
            writeError(response, 401, "Token invalide");
            return false;
        }
    }

    private void writeError(HttpServletResponse response, int status, String message) throws Exception {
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
