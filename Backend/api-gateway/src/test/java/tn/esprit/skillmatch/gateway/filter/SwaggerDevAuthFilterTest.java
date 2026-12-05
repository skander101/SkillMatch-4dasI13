package tn.esprit.skillmatch.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SwaggerDevAuthFilterTest {

    private static String jwtWithExp(long expEpochSeconds) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"tester@swagger.tn\",\"role\":\"SUPERUSER\",\"exp\":" + expEpochSeconds + "}")
                        .getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".sig";
    }

    private static SwaggerDevAuthFilter filterReturning(String jwt, AtomicInteger calls) {
        ExchangeFunction fx = req -> {
            calls.incrementAndGet();
            String body = "{\"token\":\"" + jwt + "\"}";
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(body)
                    .build());
        };
        WebClient client = WebClient.builder().exchangeFunction(fx).build();
        return new SwaggerDevAuthFilter(client, new ObjectMapper(), "tester@swagger.tn", "111111");
    }

    @Test
    void injectsBearerTokenForLoopbackAndSwaggerRefererWithoutAuthorization() {
        AtomicInteger loginCalls = new AtomicInteger();
        String expectedJwt = jwtWithExp(Instant.now().plusSeconds(3600).getEpochSecond());
        SwaggerDevAuthFilter filter = filterReturning(expectedJwt, loginCalls);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/users")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 54321))
                .header(HttpHeaders.REFERER, "http://localhost:8090/webjars/swagger-ui/index.html")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<String> forwardedAuth = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwardedAuth.set(ex.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();
        assertEquals("Bearer " + expectedJwt, forwardedAuth.get());
        assertEquals(1, loginCalls.get());

        // Second request uses cached token
        MockServerWebExchange second = MockServerWebExchange.from(MockServerHttpRequest.get("/api/offers")
                .remoteAddress(new InetSocketAddress("::1", 54322))
                .header(HttpHeaders.REFERER, "http://localhost:8090/swagger-ui/index.html")
                .build());
        filter.filter(second, chain).block();
        assertEquals("Bearer " + expectedJwt, forwardedAuth.get());
        assertEquals(1, loginCalls.get());
    }

    @Test
    void injectsForSwaggerRefererWithDefinitionQueryString() {
        AtomicInteger loginCalls = new AtomicInteger();
        String expectedJwt = jwtWithExp(Instant.now().plusSeconds(3600).getEpochSecond());
        SwaggerDevAuthFilter filter = filterReturning(expectedJwt, loginCalls);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/offers")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 54321))
                .header(HttpHeaders.REFERER, "http://localhost:8090/webjars/swagger-ui/index.html?urls.primaryName=Profils")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<String> forwardedAuth = new AtomicReference<>();
        filter.filter(exchange, ex -> {
            forwardedAuth.set(ex.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            return Mono.empty();
        }).block();

        assertEquals("Bearer " + expectedJwt, forwardedAuth.get());
        assertEquals(1, loginCalls.get());
    }

    @Test
    void doesNotInjectWhenAuthorizationAlreadyPresent() {
        AtomicInteger loginCalls = new AtomicInteger();
        SwaggerDevAuthFilter filter = filterReturning("ignored", loginCalls);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/users")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 54321))
                .header(HttpHeaders.REFERER, "http://localhost:8090/webjars/swagger-ui/index.html")
                .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<String> forwardedAuth = new AtomicReference<>();
        filter.filter(exchange, ex -> {
            forwardedAuth.set(ex.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            return Mono.empty();
        }).block();

        assertEquals("Bearer user-token", forwardedAuth.get());
        assertEquals(0, loginCalls.get());
    }

    @Test
    void doesNotInjectForAngularOrigin4200() {
        AtomicInteger loginCalls = new AtomicInteger();
        SwaggerDevAuthFilter filter = filterReturning("ignored", loginCalls);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/users")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 54321))
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .header(HttpHeaders.REFERER, "http://localhost:4200/offers")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<String> forwardedAuth = new AtomicReference<>();
        filter.filter(exchange, ex -> {
            forwardedAuth.set(ex.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            return Mono.empty();
        }).block();

        assertNull(forwardedAuth.get());
        assertEquals(0, loginCalls.get());
    }

    @Test
    void doesNotInjectForNonLoopbackRemoteAddressEvenWithForwardedFor() {
        AtomicInteger loginCalls = new AtomicInteger();
        SwaggerDevAuthFilter filter = filterReturning("ignored", loginCalls);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/users")
                .remoteAddress(new InetSocketAddress("192.168.1.50", 54321))
                .header("X-Forwarded-For", "127.0.0.1")
                .header(HttpHeaders.REFERER, "http://localhost:8090/webjars/swagger-ui/index.html")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<String> forwardedAuth = new AtomicReference<>();
        filter.filter(exchange, ex -> {
            forwardedAuth.set(ex.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            return Mono.empty();
        }).block();

        assertNull(forwardedAuth.get());
        assertEquals(0, loginCalls.get());
    }

    @SpringBootTest(properties = {
            "eureka.client.enabled=false",
            "swagger.dev-auth.enabled=false"
    })
    static class DisabledFlagContextTest {
        @Autowired
        ApplicationContext context;

        @Test
        void filterBeanIsAbsentWhenFlagIsFalse() {
            assertTrue(context.getBeansOfType(SwaggerDevAuthFilter.class).isEmpty());
        }
    }
}
