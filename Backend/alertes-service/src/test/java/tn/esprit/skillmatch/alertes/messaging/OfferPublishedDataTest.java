package tn.esprit.skillmatch.alertes.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OfferPublishedDataTest {
    @Test
    void acceptsOffresProducerFieldAndLegacyField() throws Exception {
        var mapper = new ObjectMapper();
        for (String field : new String[]{"offreId", "offerId"}) {
            OfferPublishedData data = mapper.readValue(
                    "{\"" + field + "\":12,\"titre\":\"Java\",\"contrat\":\"CDI\"}", OfferPublishedData.class);
            assertEquals(12L, data.offerId());
        }
    }
}
