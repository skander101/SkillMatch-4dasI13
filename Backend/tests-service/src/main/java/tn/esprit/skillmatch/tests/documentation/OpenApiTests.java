package tn.esprit.skillmatch.tests.documentation;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(
        info = @Info(
                title = "SkillMatch · Tests et compétences",
                version = "v1",
                description = "Catalogue de QCM techniques, correction et vérification des réussites."
        ),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Valeur du champ token renvoyé par le service commun au moment de la connexion."
)
class OpenApiTests {

    @Bean
    OpenApiCustomizer gatewayServer(@Value("${GATEWAY_URL:http://localhost:8090}") String gatewayUrl) {
        return openApi -> openApi.setServers(List.of(new Server().url(gatewayUrl).description("API Gateway")));
    }
}
