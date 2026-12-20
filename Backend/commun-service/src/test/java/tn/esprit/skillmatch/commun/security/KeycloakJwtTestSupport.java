package tn.esprit.skillmatch.commun.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tn.esprit.skillmatch.commun.entity.Role;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class KeycloakJwtTestSupport {

    private KeycloakJwtTestSupport() {
    }

    public static Jwt jwt(String email, Role role) {
        Map<String, Object> claims = Map.of(
                "sub", email,
                "email", email,
                "preferred_username", email,
                "given_name", "Test",
                "realm_access", Map.of("roles", List.of(role.name())),
                "role", role.name());
        return new Jwt("keycloak-token", Instant.now(), Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"), claims);
    }

    public static JwtDecoder decoderReturning(Jwt jwt) {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode(anyString())).thenReturn(jwt);
        return decoder;
    }
}
