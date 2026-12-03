package tn.esprit.skillmatch.commun;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "commun.mongo.ensure-indexes=false")
class CommunServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
