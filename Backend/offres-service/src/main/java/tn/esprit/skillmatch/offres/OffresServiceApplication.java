package tn.esprit.skillmatch.offres;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OffresServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OffresServiceApplication.class, args);
    }
}
