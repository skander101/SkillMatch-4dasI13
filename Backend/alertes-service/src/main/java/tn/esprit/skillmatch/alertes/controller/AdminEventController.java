package tn.esprit.skillmatch.alertes.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.alertes.dto.AdminEventResponse;
import tn.esprit.skillmatch.alertes.messaging.AdminEventLog;

import java.util.List;

@RestController
@Hidden
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/admin/events")
public class AdminEventController {

    private final AdminEventLog adminEventLog;

    public AdminEventController(AdminEventLog adminEventLog) {
        this.adminEventLog = adminEventLog;
    }

    @GetMapping("/recent")
    public List<AdminEventResponse> recent() {
        return adminEventLog.recent();
    }

    @GetMapping(value = "/stream", produces = "text/event-stream")
    public SseEmitter stream() {
        return adminEventLog.subscribe();
    }
}
