package tn.esprit.skillmatch.offres.client;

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

    private final RestClient client;

    public TestsClient(RestClient.Builder builder,
                       @Value("${tests-service.url:http://localhost:8083}") String url,
                       @Value("${tests-service.connect-timeout-ms:3000}") int connectTimeout,
                       @Value("${tests-service.read-timeout-ms:3000}") int readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.client = builder.baseUrl(url).requestFactory(factory).build();
    }

    public boolean aReussi(Long userId, Long testId, String authorization) {
        try {
            CheckResult result = client.get().uri(uriBuilder -> uriBuilder
                            .path("/api/results/check")
                            .queryParam("userId", userId)
                            .queryParam("testId", testId)
                            .build())
                    .header("Authorization", authorization)
                    .retrieve().body(CheckResult.class);
            return result != null && result.reussi();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return false;
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service tests indisponible");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service tests indisponible");
        }
    }

    private record CheckResult(boolean reussi) {}
}
