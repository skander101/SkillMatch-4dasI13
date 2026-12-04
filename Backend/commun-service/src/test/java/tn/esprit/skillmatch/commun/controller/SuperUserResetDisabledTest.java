package tn.esprit.skillmatch.commun.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "swagger.tester.enabled=false",
        "commun.mongo.ensure-indexes=false"
})
@AutoConfigureMockMvc
class SuperUserResetDisabledTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void endpointIsAbsentWhenSwaggerTesterIsDisabled() throws Exception {
        mockMvc.perform(post("/api/dev/superuser/reset")
                        .param("confirm", "true"))
                .andExpect(status().isNotFound());
    }
}
