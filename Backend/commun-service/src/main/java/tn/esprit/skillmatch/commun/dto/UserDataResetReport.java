package tn.esprit.skillmatch.commun.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserDataResetReport(Long userId, boolean dryRun, List<ServiceReport> services) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ServiceReport(String service, String status, Map<String, Long> deleted, String error) {
    }
}
