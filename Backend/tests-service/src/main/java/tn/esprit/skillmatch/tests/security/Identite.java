package tn.esprit.skillmatch.tests.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

public final class Identite {

    private Identite() {
    }

    public static Long candidatId(OAuth2AuthenticatedPrincipal principal) {
        return principal.getAttribute("userId");
    }

    public static void verifierAccesResultat(OAuth2AuthenticatedPrincipal principal, Long userId) {
        String role = principal.getAttribute("role");
        Long courant = principal.getAttribute("userId");
        if ("CANDIDAT".equals(role) && !Objects.equals(courant, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Accès refusé aux résultats d'un autre candidat");
        }
    }
}
