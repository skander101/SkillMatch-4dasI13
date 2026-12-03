package tn.esprit.skillmatch.entreprises.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "SkillMatch - Entreprises & Avis API",
                version = "1.0",
                description = "Gestion des entreprises et des avis du microservice entreprises-service.",
                contact = @Contact(name = "SkillMatch 4DAS")
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {

    @Bean
    OpenApiCustomizer gatewayServer(@Value("${GATEWAY_URL:http://localhost:8090}") String gatewayUrl) {
        return openApi -> openApi.setServers(List.of(new Server().url(gatewayUrl).description("API Gateway")));
    }
}
