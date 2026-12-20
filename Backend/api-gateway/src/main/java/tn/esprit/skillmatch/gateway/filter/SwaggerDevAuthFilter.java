package tn.esprit.skillmatch.gateway.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Injecte automatiquement un JWT SUPERUSER pour les appels locaux depuis Swagger UI.
 */
@Component
@ConditionalOnProperty(prefix = "swagger.dev-auth", name = "enabled", havingValue = "true")
public class SwaggerDevAuthFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(SwaggerDevAuthFilter.class);
    private static final Duration RENEW_BEFORE_EXPIRY = Duration.ofMinutes(5);
    private static final Duration FAILURE_BACKOFF = Duration.ofSeconds(10);
    private static final int GATEWAY_PORT = 8090;

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String tokenUrl;
    private final String clientId;
    private final String testerEmail;
    private final String testerPassword;
    private final AtomicReference<CachedToken> cachedToken = new AtomicReference<>();
    private final AtomicLong nextRetryAtMillis = new AtomicLong(0L);

    @Autowired
    public SwaggerDevAuthFilter(
            @LoadBalanced WebClient.Builder loadBalancedWebClientBuilder,
            ObjectMapper objectMapper,
            @Value("${keycloak.token-url:http://localhost:8091/realms/skillmatch/protocol/openid-connect/token}") String tokenUrl,
            @Value("${keycloak.client-id:skillmatch-frontend}") String clientId,
            @Value("${swagger.tester.email:tester}") String testerEmail,
            @Value("${swagger.tester.password:dev-only}") String testerPassword
    ) {
        this(loadBalancedWebClientBuilder.build(), objectMapper, tokenUrl, clientId, testerEmail, testerPassword);
    }

    SwaggerDevAuthFilter(
            WebClient webClient,
            ObjectMapper objectMapper,
            String testerEmail,
            String testerPassword
    ) {
        this(webClient, objectMapper,
                "http://localhost:8091/realms/skillmatch/protocol/openid-connect/token",
                "skillmatch-frontend", testerEmail, testerPassword);
    }

    SwaggerDevAuthFilter(
            WebClient webClient,
            ObjectMapper objectMapper,
            String tokenUrl,
            String clientId,
            String testerEmail,
            String testerPassword
    ) {
        this.webClient = webClient;
        this.objectMapper = objectMapper;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.testerEmail = testerEmail;
        this.testerPassword = testerPassword;
    }

    @PostConstruct
    void warnAtStartup() {
        log.warn("Swagger dev auth injection ENABLED (loopback only): disable before the demo or any deployment");
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!shouldInject(exchange.getRequest())) {
            return chain.filter(exchange);
        }

        CachedToken current = cachedToken.get();
        if (current != null && !current.needsRenewal()) {
            return chain.filter(withBearerToken(exchange, current.token()));
        }

        long now = System.currentTimeMillis();
        if (now < nextRetryAtMillis.get()) {
            return chain.filter(exchange);
        }

        return fetchToken()
                .flatMap(token -> {
                    if (token == null || token.isBlank()) {
                        return chain.filter(exchange);
                    }
                    cachedToken.set(new CachedToken(token, decodeExpiration(token)));
                    nextRetryAtMillis.set(0L);
                    return chain.filter(withBearerToken(exchange, token));
                })
                .onErrorResume(ex -> {
                    nextRetryAtMillis.set(System.currentTimeMillis() + FAILURE_BACKOFF.toMillis());
                    log.warn("Swagger dev auth login failed (passing request without Authorization): {}", ex.getMessage());
                    return chain.filter(exchange);
                });
    }

    boolean shouldInject(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && !authHeader.isBlank()) {
            return false;
        }
        if (!isLoopback(request.getRemoteAddress())) {
            return false;
        }
        String origin = request.getHeaders().getFirst(HttpHeaders.ORIGIN);
        if (origin != null && !origin.isBlank() && !isAllowedGatewayOrigin(origin)) {
            return false;
        }
        String referer = request.getHeaders().getFirst(HttpHeaders.REFERER);
        return isSwaggerUiUri(referer) || isSwaggerUiUri(origin);
    }

    private boolean isLoopback(InetSocketAddress remoteAddress) {
        if (remoteAddress == null) {
            return false;
        }
        InetAddress address = remoteAddress.getAddress();
        return address != null && address.isLoopbackAddress();
    }

    private boolean isAllowedGatewayOrigin(String origin) {
        try {
            URI uri = URI.create(origin.trim());
            return "http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost()))
                    && uri.getPort() == GATEWAY_PORT;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean isSwaggerUiUri(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(raw.trim());
            if (!"http".equalsIgnoreCase(uri.getScheme())) {
                return false;
            }
            if (!"localhost".equalsIgnoreCase(uri.getHost()) && !"127.0.0.1".equals(uri.getHost())) {
                return false;
            }
            if (uri.getPort() != GATEWAY_PORT) {
                return false;
            }
            String path = uri.getPath();
            return path != null && (path.startsWith("/webjars/swagger-ui") || path.startsWith("/swagger-ui"));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private Mono<String> fetchToken() {
        return webClient.post()
                .uri(tokenUrl)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .bodyValue("grant_type=password&client_id=" + clientId
                        + "&username=" + testerEmail + "&password=" + testerPassword
                        + "&scope=openid email profile")
                .retrieve()
                .bodyToMono(JsonNode.class)
                .timeout(Duration.ofSeconds(5))
                .map(body -> {
                    JsonNode tokenNode = body.get("access_token");
                    if (tokenNode == null || tokenNode.isNull()) {
                        tokenNode = body.get("token");
                    }
                    return tokenNode != null && !tokenNode.isNull() ? tokenNode.asText() : null;
                });
    }

    private Instant decodeExpiration(String jwt) {
        try {
            String[] parts = jwt.split("\\.");
            if (parts.length < 2) {
                return Instant.now().plus(Duration.ofMinutes(10));
            }
            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode payload = objectMapper.readTree(new String(decoded, StandardCharsets.UTF_8));
            JsonNode expNode = payload.get("exp");
            if (expNode != null && expNode.isNumber()) {
                return Instant.ofEpochSecond(expNode.asLong());
            }
        } catch (Exception ignored) {
        }
        return Instant.now().plus(Duration.ofMinutes(10));
    }

    private ServerWebExchange withBearerToken(ServerWebExchange exchange, String token) {
        ServerHttpRequest mutatedRequest = exchange.getRequest()
                .mutate()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        return exchange.mutate().request(mutatedRequest).build();
    }

    private record CachedToken(String token, Instant expiresAt) {
        boolean needsRenewal() {
            return Instant.now().plus(RENEW_BEFORE_EXPIRY).isAfter(expiresAt);
        }
    }

    @Configuration
    static class LoadBalancedWebClientConfig {
        @Bean
        @LoadBalanced
        WebClient.Builder loadBalancedWebClientBuilder() {
            return WebClient.builder();
        }
    }
}
