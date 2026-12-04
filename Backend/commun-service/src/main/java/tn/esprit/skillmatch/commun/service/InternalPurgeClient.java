package tn.esprit.skillmatch.commun.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport.ServiceReport;

import java.util.List;
import java.util.Map;

@Component
public class InternalPurgeClient {

    public static final List<String> SERVICES = List.of(
            "offres-service",
            "profils-service",
            "entreprises-service",
            "tests-service",
            "alertes-service",
            "messagerie-service"
    );

    private static final ParameterizedTypeReference<Map<String, Long>> COUNTS =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient client;
    private final String internalToken;

    public InternalPurgeClient(
            @Qualifier("internalLoadBalancedRestClientBuilder") RestClient.Builder builder,
            @Value("${INTERNAL_TOKEN:skillmatch-internal-dev-token}") String internalToken,
            @Value("${internal.purge.connect-timeout-ms:3000}") int connectTimeout,
            @Value("${internal.purge.read-timeout-ms:5000}") int readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.client = builder.requestFactory(factory).build();
        this.internalToken = internalToken;
    }

    public ServiceReport purge(String service, Long userId, boolean dryRun) {
        try {
            Map<String, Long> deleted = client.delete()
                    .uri("http://" + service + "/internal/users/{userId}/data?dryRun={dryRun}",
                            userId, dryRun)
                    .header("X-Internal-Token", internalToken)
                    .retrieve()
                    .body(COUNTS);
            return new ServiceReport(service, "OK", deleted == null ? Map.of() : deleted, null);
        } catch (RestClientResponseException exception) {
            return new ServiceReport(service, "FAILED", Map.of(),
                    "HTTP " + exception.getStatusCode().value());
        } catch (Exception exception) {
            return new ServiceReport(service, "FAILED", Map.of(), exception.getMessage());
        }
    }
}
