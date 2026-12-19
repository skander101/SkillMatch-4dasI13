package tn.esprit.skillmatch.commun.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserDataPurgeServiceTest {
    @Test
    void communDoesNotOwnNotificationsAndKeepsUserAccounts() {
        UserDataPurgeService service = new UserDataPurgeService();
        assertTrue(service.purge(10L, true).isEmpty());
        assertTrue(service.purge(10L, false).isEmpty());
    }
}