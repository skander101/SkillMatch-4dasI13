package tn.esprit.skillmatch.tests.security;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecuriteTests {

    @Bean
    SecurityFilterChain chaine(HttpSecurity http) throws Exception {
        var bearer = new BearerTokenAuthenticationEntryPoint();
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(routes -> routes
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/internal/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/tests/*/submit").hasAnyRole("CANDIDAT", "SUPERUSER")
                        .requestMatchers(HttpMethod.GET, "/api/results/me").hasAnyRole("CANDIDAT", "SUPERUSER")
                        .requestMatchers(HttpMethod.GET, "/api/tests/*/results", "/api/tests/*/definition").hasAnyRole("ADMIN", "SUPERUSER")
                        .requestMatchers(HttpMethod.GET, "/api/results/check").hasAnyRole("CANDIDAT", "RECRUTEUR", "ADMIN", "SUPERUSER")
                        .requestMatchers(HttpMethod.POST, "/api/tests").hasAnyRole("ADMIN", "SUPERUSER")
                        .requestMatchers(HttpMethod.PUT, "/api/tests/*").hasAnyRole("ADMIN", "SUPERUSER")
                        .requestMatchers(HttpMethod.DELETE, "/api/tests/*").hasAnyRole("ADMIN", "SUPERUSER")
                        .requestMatchers(HttpMethod.GET, "/api/tests", "/api/tests/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .opaqueToken(Customizer.withDefaults())
                        .authenticationEntryPoint((request, response, exception) -> {
                            if (exception instanceof AuthenticationServiceException) {
                                response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
                            } else {
                                bearer.commence(request, response, exception);
                            }
                        }))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${keycloak.jwk-set-uri:http://localhost:8091/realms/skillmatch/protocol/openid-connect/certs}") String jwkSetUri,
            @Value("${keycloak.issuer-uri:http://localhost:8091/realms/skillmatch}") String issuerUri
    ) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuerUri));
        return decoder;
    }
}
