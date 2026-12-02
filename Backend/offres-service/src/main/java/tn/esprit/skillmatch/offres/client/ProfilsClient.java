package tn.esprit.skillmatch.offres.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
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

    private static final Logger LOG = LoggerFactory.getLogger(ProfilsClient.class);
    private static final String SERVICE_ID = "http://profils-service";

    private final RestClient viaEureka;
    private final RestClient direct;
    private final String directUrl;

    public ProfilsClient(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                         @Value("${profils-service.url:http://localhost:8082}") String fallbackUrl,
                         @Value("${profils-service.connect-timeout-ms:3000}") int connectTimeout,
                         @Value("${profils-service.read-timeout-ms:3000}") int readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.viaEureka = builder.baseUrl(SERVICE_ID).requestFactory(factory).build();
        this.direct = RestClient.builder().baseUrl(fallbackUrl).requestFactory(factory).build();
        this.directUrl = fallbackUrl;
    }

    public void verifierCv(Long userId, Long cvId, String authorization) {
        if (cvId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le CV est obligatoire");
        }
        CvResponse cv;
        try {
            cv = lireCv(viaEureka, userId, cvId, authorization);
        } catch (RestClientResponseException e) {
            throw erreurCv(e, SERVICE_ID);
        } catch (RestClientException | IllegalStateException e) {
            LOG.warn("profils-service injoignable via Eureka ({}) : {} ; repli sur {}", SERVICE_ID, e.getMessage(), directUrl);
            try {
                cv = lireCv(direct, userId, cvId, authorization);
            } catch (RestClientResponseException ex) {
                throw erreurCv(ex, directUrl);
            } catch (RestClientException ex) {
                LOG.warn("profils-service injoignable sur {} : {}", directUrl, ex.getMessage());
                throw indisponible();
            }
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
            return lireProfil(viaEureka, userId, authorization);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return null;
            LOG.warn("profils-service a répondu HTTP {} sur {} : {}", e.getStatusCode().value(), SERVICE_ID, e.getMessage());
            throw indisponible();
        } catch (RestClientException | IllegalStateException e) {
            LOG.warn("profils-service injoignable via Eureka ({}) : {} ; repli sur {}", SERVICE_ID, e.getMessage(), directUrl);
            try {
                return lireProfil(direct, userId, authorization);
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().value() == 404) return null;
                LOG.warn("profils-service a répondu HTTP {} sur {} : {}", ex.getStatusCode().value(), directUrl, ex.getMessage());
                throw indisponible();
            } catch (RestClientException ex) {
                LOG.warn("profils-service injoignable sur {} : {}", directUrl, ex.getMessage());
                throw indisponible();
            }
        }
    }

    private CvResponse lireCv(RestClient client, Long userId, Long cvId, String authorization) {
        return client.get().uri("/api/profiles/{userId}/cv/{cvId}", userId, cvId)
                .header("X-Internal-Call", "true")
                .header("Authorization", authorization == null ? "" : authorization)
                .retrieve().body(CvResponse.class);
    }

    private ProfilResponse lireProfil(RestClient client, Long userId, String authorization) {
        return client.get().uri("/api/profiles/{userId}", userId)
                .header("X-Internal-Call", "true")
                .header("Authorization", authorization == null ? "" : authorization)
                .retrieve().body(ProfilResponse.class);
    }

    private ResponseStatusException erreurCv(RestClientResponseException e, String url) {
        int status = e.getStatusCode().value();
        if (status == 404) {
            return new ResponseStatusException(HttpStatus.NOT_FOUND, "CV introuvable");
        }
        if (status == 403) {
            return new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce CV ne vous appartient pas");
        }
        LOG.warn("profils-service a répondu HTTP {} sur {} : {}", status, url, e.getMessage());
        return indisponible();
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
