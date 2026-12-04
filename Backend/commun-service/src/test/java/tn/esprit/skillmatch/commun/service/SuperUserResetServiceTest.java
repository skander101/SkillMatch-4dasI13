package tn.esprit.skillmatch.commun.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport.ServiceReport;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuperUserResetServiceTest {

    @Mock
    InternalPurgeClient internalPurgeClient;

    @Mock
    UserDataPurgeService userDataPurgeService;

    @Test
    void runsEveryServiceEvenWhenOneFailsAndKeepsOwnPurgeLast() {
        when(internalPurgeClient.purge(anyString(), eq(7L), anyBoolean()))
                .thenAnswer(invocation -> {
                    String service = invocation.getArgument(0);
                    if ("offres-service".equals(service)) {
                        return new ServiceReport(service, "FAILED", Map.of(), "HTTP 500");
                    }
                    return new ServiceReport(service, "OK", Map.of("x", 1L), null);
                });
        when(userDataPurgeService.purge(7L, true)).thenReturn(Map.of("notifications", 2L));

        SuperUserResetService service = new SuperUserResetService(internalPurgeClient, userDataPurgeService);
        UserDataResetReport report = service.reset(7L, true);

        assertEquals(7L, report.userId());
        assertTrue(report.dryRun());
        assertEquals(InternalPurgeClient.SERVICES.size() + 1, report.services().size());

        ServiceReport offres = report.services().stream()
                .filter(value -> value.service().equals("offres-service"))
                .findFirst().orElseThrow();
        assertEquals("FAILED", offres.status());
        assertEquals("HTTP 500", offres.error());

        ServiceReport commun = report.services().get(report.services().size() - 1);
        assertEquals("commun-service", commun.service());
        assertEquals("OK", commun.status());
        assertEquals(Map.of("notifications", 2L), commun.deleted());
    }
}
