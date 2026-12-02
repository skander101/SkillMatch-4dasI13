package tn.esprit.skillmatch.offres.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Component
public class ProfilsClient {

    private final RestClient client;

    public ProfilsClient(RestClient.Builder builder,
                         @Value("${profils-service.url:http://localhost:8082}") String url,
                         @Value("${profils-service.connect-timeout-ms:3000}") int connectTimeout,
                         @Value("${profils-service.read-timeout-ms:3000}") int readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.client = builder.baseUrl(url).requestFactory(factory).build();
    }

    public void verifierCv(Long userId, Long cvId, String authorization) {
        if (cvId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le CV est obligatoire");
        }
        CvResponse cv;
        try {
            cv = client.get().uri("/api/profiles/{userId}/cv/{cvId}", userId, cvId)
                    .header("X-Internal-Call", "true")
                    .header("Authorization", authorization == null ? "" : authorization)
                    .retrieve().body(CvResponse.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "CV introuvable");
            }
            if (e.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce CV ne vous appartient pas");
            }
            throw indisponible();
        } catch (RestClientException e) {
            throw indisponible();
        }
        if (cv == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "CV introuvable");
        }
        if (userId == null || !userId.equals(cv.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce CV ne vous appartient pas");
        }
    }

    public ProfilResponse profil(Long userId, String authorization) {
        try {
            return client.get().uri("/api/profiles/{userId}", userId)
                    .header("X-Internal-Call", "true")
                    .header("Authorization", authorization == null ? "" : authorization)
                    .retrieve().body(ProfilResponse.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return null;
            throw e;
        } catch (RestClientException e) {
            throw e;
        }
    }

    private ResponseStatusException indisponible() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service profils indisponible");
    }

    public record CvResponse(Long id, Long userId) {}

    public record ProfilResponse(Long id, Long userId, String localisation, List<String> competences, List<String> badges) {
        public ProfilResponse {
            competences = competences == null ? List.of() : competences;
            badges = badges == null ? List.of() : badges;
        }
    }
}
