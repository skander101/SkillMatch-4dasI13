package tn.esprit.skillmatch.offres.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;

@Configuration
public class ClientsHttpConfig {

    // Client direct (identité, URLs fixes) utilisé quand aucun qualificatif n'est demandé.
    @Bean
    @Primary
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    // Un builder neuf par client afin que chaque baseUrl reste isolée.
    @Bean
    @LoadBalanced
    @Scope("prototype")
    RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }
}
