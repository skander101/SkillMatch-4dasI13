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

@Component
public class TestsClient {

    private static final Logger LOG = LoggerFactory.getLogger(TestsClient.class);
    private static final String SERVICE_ID = "http://tests-service";

    private final RestClient viaEureka;
    private final RestClient direct;
    private final String directUrl;

    public TestsClient(@Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
                       @Value("${tests-service.url:http://localhost:8084}") String fallbackUrl,
                       @Value("${tests-service.connect-timeout-ms:3000}") int connectTimeout,
                       @Value("${tests-service.read-timeout-ms:3000}") int readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.viaEureka = builder.baseUrl(SERVICE_ID).requestFactory(factory).build();
        this.direct = RestClient.builder().baseUrl(fallbackUrl).requestFactory(factory).build();
        this.directUrl = fallbackUrl;
    }

    public boolean aReussi(Long userId, Long testId, String authorization) {
        try {
            return interroger(viaEureka, SERVICE_ID, userId, testId, authorization);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return false;
            throw reponseRefusee(e, SERVICE_ID);
        } catch (RestClientException | IllegalStateException e) {
            LOG.warn("tests-service injoignable via Eureka ({}) : {} ; repli sur {}", SERVICE_ID, e.getMessage(), directUrl);
            try {
                return interroger(direct, directUrl, userId, testId, authorization);
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().value() == 404) return false;
                throw reponseRefusee(ex, directUrl);
            } catch (RestClientException ex) {
                LOG.warn("tests-service injoignable sur {} : {}", directUrl, ex.getMessage());
                throw indisponible();
            }
        }
    }

    private boolean interroger(RestClient client, String url, Long userId, Long testId, String authorization) {
        CheckResult result = client.get().uri(uriBuilder -> uriBuilder
                        .path("/api/results/check")
                        .queryParam("userId", userId)
                        .queryParam("testId", testId)
                        .build())
                .header("Authorization", authorization)
                .retrieve().body(CheckResult.class);
        return result != null && result.reussi();
    }

    private ResponseStatusException reponseRefusee(RestClientResponseException e, String url) {
        int status = e.getStatusCode().value();
        if (status == 401 || status == 403) {
            LOG.warn("tests-service a refusé l'authentification (HTTP {} sur {}) : {}", status, url, e.getMessage());
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Service tests a refusé l'authentification (HTTP " + status + ")");
        }
        LOG.warn("tests-service a répondu HTTP {} sur {} : {}", status, url, e.getMessage());
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Réponse inattendue du service tests (HTTP " + status + ")");
    }

    private ResponseStatusException indisponible() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service tests indisponible");
    }

    private record CheckResult(boolean reussi) {}
}
