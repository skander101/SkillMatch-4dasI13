package tn.esprit.skillmatch.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(prefix = "gateway.jwt-validation", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KeycloakJwtFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(KeycloakJwtFilter.class);
    private static final String ROLES_HEADER = "X-Auth-Roles";

    private final ReactiveJwtDecoder jwtDecoder;

    public KeycloakJwtFilter(ReactiveJwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.length() <= 7) {
            return chain.filter(exchange);
        }
        return jwtDecoder.decode(authorization.substring(7))
                .map(jwt -> (java.util.Optional<Jwt>) java.util.Optional.of(jwt))
                .onErrorResume(error -> {
                    if (error instanceof JwtException || error instanceof IllegalArgumentException) {
                        log.warn("JWT validation failed for {}: {}",
                                exchange.getRequest().getURI().getPath(),
                                error.getMessage());
                        return Mono.just(java.util.Optional.empty());
                    }
                    return Mono.error(error);
                })
                .flatMap(maybeJwt -> maybeJwt
                        .map(jwt -> chain.filter(withRoles(exchange, authorities(jwt))))
                        .orElseGet(() -> unauthorized(exchange)));
    }

    private Collection<GrantedAuthority> authorities(Jwt jwt) {
        Object rawRoles = jwt.getClaimAsMap("realm_access") == null
                ? List.of()
                : jwt.getClaimAsMap("realm_access").getOrDefault("roles", List.of());
        if (!(rawRoles instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(Object::toString)
                .filter(role -> List.of("CANDIDAT", "RECRUTEUR", "ADMIN", "SUPERUSER").contains(role))
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .collect(Collectors.toList());
    }

    private ServerWebExchange withRoles(ServerWebExchange exchange, Collection<GrantedAuthority> authorities) {
        String roles = authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.joining(","));
        HttpHeaders writableHeaders = HttpHeaders.writableHttpHeaders(exchange.getRequest().getHeaders());
        HttpHeaders copy = new HttpHeaders();
        copy.addAll(writableHeaders);
        copy.remove(ROLES_HEADER);
        if (!roles.isBlank()) {
            copy.add(ROLES_HEADER, roles);
        }
        ServerHttpRequest request = new ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public HttpHeaders getHeaders() {
                return HttpHeaders.readOnlyHttpHeaders(copy);
            }
        };
        return exchange.mutate().request(request).build();
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        var response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        byte[] body = ("{\"type\":\"https://skillmatch.local/errors/unauthorized\","
                + "\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Token invalide\"}")
                .getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }
}
