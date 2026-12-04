package tn.esprit.skillmatch.commun.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;

@Configuration
public class InternalClientConfig {

    @Bean
    @LoadBalanced
    @Scope("prototype")
    RestClient.Builder internalLoadBalancedRestClientBuilder() {
        return RestClient.builder();
    }
}
