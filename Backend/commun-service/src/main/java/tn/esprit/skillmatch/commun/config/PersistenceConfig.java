package tn.esprit.skillmatch.commun.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EnableJpaRepositories(basePackages = "tn.esprit.skillmatch.commun.repository.jpa")
public class PersistenceConfig {
}
