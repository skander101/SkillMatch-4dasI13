package tn.esprit.skillmatch.commun.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.RegisterRequest;
import tn.esprit.skillmatch.commun.entity.Role;

import java.net.URI;
import java.util.List;
import java.util.Map;

@Service
public class KeycloakUserProvisioningService {

    private static final Logger log = LoggerFactory.getLogger(KeycloakUserProvisioningService.class);

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;
    private final boolean enabled;
    private final String serverUrl;
    private final String realm;
    private final String adminUsername;
    private final String adminPassword;
    private final String adminClientId;

    public KeycloakUserProvisioningService(
            @Value("${keycloak.admin.enabled:true}") boolean enabled,
            @Value("${keycloak.admin.server-url:http://localhost:8091}") String serverUrl,
            @Value("${keycloak.admin.realm:skillmatch}") String realm,
            @Value("${keycloak.admin.username:admin}") String adminUsername,
            @Value("${keycloak.admin.password:dev-only}") String adminPassword,
            @Value("${keycloak.admin.client-id:admin-cli}") String adminClientId) {
        this.restClient = RestClient.builder().build();
        this.enabled = enabled;
        this.serverUrl = stripTrailingSlash(serverUrl);
        this.realm = realm;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.adminClientId = adminClientId;
    }

    public String createUser(RegisterRequest request) {
        if (!enabled) {
            return null;
        }
        String adminToken = fetchAdminToken();
        String userId = createKeycloakUser(adminToken, request);
        try {
            assignRealmRole(adminToken, userId, request.role());
        } catch (RuntimeException exception) {
            deleteUserQuietly(userId, adminToken);
            throw exception;
        }
        return userId;
    }

    public void deleteUserQuietly(String userId) {
        if (!enabled || userId == null || userId.isBlank()) {
            return;
        }
        try {
            deleteUserQuietly(userId, fetchAdminToken());
        } catch (RuntimeException exception) {
            log.warn("Could not obtain admin token to roll back Keycloak user {}", userId, exception);
        }
    }

    private String fetchAdminToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", adminClientId);
        form.add("username", adminUsername);
        form.add("password", adminPassword);

        try {
            Map<String, Object> response = restClient.post()
                    .uri(serverUrl + "/realms/master/protocol/openid-connect/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP_TYPE);

            if (response == null || !(response.get("access_token") instanceof String token) || token.isBlank()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service d'authentification indisponible");
            }
            return token;
        } catch (RestClientException exception) {
            log.error("Failed to fetch Keycloak admin token from {}", serverUrl, exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service d'authentification indisponible");
        }
    }

    private String createKeycloakUser(String adminToken, RegisterRequest request) {
        String trimmedName = request.nom() == null ? request.email() : request.nom().trim();
        if (trimmedName.isEmpty()) {
            trimmedName = request.email();
        }
        int spaceIdx = trimmedName.indexOf(' ');
        String firstName = spaceIdx > 0 ? trimmedName.substring(0, spaceIdx).trim() : trimmedName;
        String lastName = spaceIdx > 0 ? trimmedName.substring(spaceIdx + 1).trim() : trimmedName;
        if (lastName.isEmpty()) {
            lastName = firstName;
        }

        Map<String, Object> payload = Map.of(
                "username", request.email(),
                "email", request.email(),
                "firstName", firstName,
                "lastName", lastName,
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of(
                        "type", "password",
                        "value", request.password(),
                        "temporary", false
                ))
        );

        try {
            ResponseEntity<Void> response = restClient.post()
                    .uri(serverUrl + "/admin/realms/" + realm + "/users")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            URI location = response.getHeaders().getLocation();
            if (location == null || location.getPath() == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Création du compte Keycloak incomplète");
            }
            String path = location.getPath();
            String userId = path.substring(path.lastIndexOf('/') + 1);
            if (userId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Identifiant Keycloak manquant");
            }
            return userId;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode() == HttpStatus.CONFLICT) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
            }
            log.error("Keycloak user creation failed with status {}: {}", exception.getStatusCode(), exception.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service d'authentification indisponible");
        } catch (RestClientException exception) {
            log.error("Keycloak user creation failed for {}", request.email(), exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service d'authentification indisponible");
        }
    }

    private void assignRealmRole(String adminToken, String userId, Role role) {
        try {
            Map<String, Object> roleRepresentation = restClient.get()
                    .uri(serverUrl + "/admin/realms/" + realm + "/roles/" + role.name())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .body(MAP_TYPE);

            if (roleRepresentation == null || roleRepresentation.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Rôle Keycloak introuvable: " + role.name());
            }

            restClient.post()
                    .uri(serverUrl + "/admin/realms/" + realm + "/users/" + userId + "/role-mappings/realm")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(roleRepresentation))
                    .retrieve()
                    .toBodilessEntity();
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RestClientException exception) {
            log.error("Failed to assign role {} to Keycloak user {}", role, userId, exception);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service d'authentification indisponible");
        }
    }

    private void deleteUserQuietly(String userId, String adminToken) {
        try {
            restClient.delete()
                    .uri(serverUrl + "/admin/realms/" + realm + "/users/" + userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            log.warn("Failed to roll back Keycloak user {}", userId, exception);
        }
    }

    private static String stripTrailingSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
