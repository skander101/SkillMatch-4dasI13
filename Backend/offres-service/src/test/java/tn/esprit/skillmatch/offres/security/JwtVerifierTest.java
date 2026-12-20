package tn.esprit.skillmatch.offres.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtVerifierTest {

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "RECRUTEUR", "CANDIDAT"})
    void accepteLesRolesConnusAvecUnJwtValide(String role) {
        JwtVerifier verifier = verifierReturning(jwt(role, Instant.now().plusSeconds(120), "test@example.invalid"));
        var claims = verifier.verifier("Bearer valid-token");
        assertEquals(role, claims.role());
        assertEquals("test@example.invalid", claims.email());
    }

    @Test
    void refuseLeRoleSuperuserMemeAvecUnJwtValide() {
        JwtVerifier verifier = verifierReturning(jwt("SUPERUSER", Instant.now().plusSeconds(120), "test@example.invalid"));
        refuse(verifier, "Bearer valid-token");
    }

    @Test
    void refuseSignatureFausseEtExpirationPassee() {
        JwtDecoder badDecoder = mock(JwtDecoder.class);
        when(badDecoder.decode(anyString())).thenThrow(new BadJwtException("Invalid signature"));
        ResponseStatusException signature = assertThrows(ResponseStatusException.class,
                () -> new JwtVerifier(badDecoder).verifier("Bearer invalid-token"));
        assertEquals("Token invalide", signature.getReason());

        JwtVerifier expired = verifierReturning(jwt("ADMIN", Instant.now().minusSeconds(120), "test@example.invalid"));
        ResponseStatusException expiration = assertThrows(ResponseStatusException.class,
                () -> expired.verifier("Bearer expired-token"));
        assertEquals("Session expirée", expiration.getReason());
    }

    @Test
    void tolereUneHorlogeDecaleeDeSoixanteSecondes() {
        JwtVerifier verifier = verifierReturning(jwt("ADMIN", Instant.now().minusSeconds(30), "test@example.invalid"));
        var claims = verifier.verifier("Bearer skewed-token");
        assertEquals("test@example.invalid", claims.email());
    }

    @Test
    void exigeRoleEmailEtExpiration() {
        refuse(verifierReturning(jwt("INCONNU", Instant.now().plusSeconds(120), "test@example.invalid")), "Bearer tok");
        refuse(verifierReturning(jwt(null, Instant.now().plusSeconds(120), "test@example.invalid")), "Bearer tok");
        refuse(verifierReturning(jwt("ADMIN", null, "test@example.invalid")), "Bearer tok");
        refuse(verifierReturning(jwt("ADMIN", Instant.now().plusSeconds(120), null)), "Bearer tok");
    }

    @Test
    void refuseBearerAbsentEtJwtMalforme() {
        JwtDecoder badDecoder = mock(JwtDecoder.class);
        when(badDecoder.decode(anyString())).thenThrow(new BadJwtException("Malformed"));
        JwtVerifier verifier = new JwtVerifier(badDecoder);
        refuse(verifier, null);
        refuse(verifier, "Bearer ");
        refuse(verifier, "Basic exemple");
        refuse(verifier, "Bearer faux");
    }

    private JwtVerifier verifierReturning(Jwt jwt) {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode(anyString())).thenReturn(jwt);
        return new JwtVerifier(decoder);
    }

    private Jwt jwt(String role, Instant expiration, String email) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "kc-user-id");
        if (email != null) {
            claims.put("email", email);
        }
        if (role != null) {
            claims.put("realm_access", Map.of("roles", List.of(role)));
        }
        Instant issuedAt = expiration != null && expiration.isBefore(Instant.now())
                ? expiration.minusSeconds(60)
                : Instant.now().minusSeconds(60);
        return new Jwt("keycloak-token", issuedAt, expiration,
                Map.of("alg", "RS256"), claims);
    }

    private void refuse(JwtVerifier verifier, String token) {
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> verifier.verifier(token)).getStatusCode().value());
    }
}
