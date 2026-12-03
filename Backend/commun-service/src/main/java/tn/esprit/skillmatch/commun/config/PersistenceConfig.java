package tn.esprit.skillmatch.commun.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

@Configuration
@EnableJpaRepositories(basePackages = "tn.esprit.skillmatch.commun.repository.jpa")
@EnableMongoRepositories(basePackages = "tn.esprit.skillmatch.commun.repository.mongo")
public class PersistenceConfig {
}
