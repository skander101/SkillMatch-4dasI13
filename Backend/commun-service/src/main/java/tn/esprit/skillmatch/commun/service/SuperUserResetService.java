package tn.esprit.skillmatch.commun.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport.ServiceReport;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class SuperUserResetService {

    private static final Logger log = LoggerFactory.getLogger(SuperUserResetService.class);

    private final InternalPurgeClient internalPurgeClient;
    private final UserDataPurgeService userDataPurgeService;

    public SuperUserResetService(InternalPurgeClient internalPurgeClient,
                                 UserDataPurgeService userDataPurgeService) {
        this.internalPurgeClient = internalPurgeClient;
        this.userDataPurgeService = userDataPurgeService;
    }

    public UserDataResetReport reset(Long userId, boolean dryRun) {
        log.warn("SUPERUSER data reset executed userId={} dryRun={}", userId, dryRun);

        List<ServiceReport> services = new ArrayList<>();
        for (String service : InternalPurgeClient.SERVICES) {
            services.add(internalPurgeClient.purge(service, userId, dryRun));
        }

        try {
            services.add(new ServiceReport("commun-service", "OK",
                    userDataPurgeService.purge(userId, dryRun), null));
        } catch (Exception exception) {
            services.add(new ServiceReport("commun-service", "FAILED", Map.of(), exception.getMessage()));
        }

        return new UserDataResetReport(userId, dryRun, services);
    }
}
