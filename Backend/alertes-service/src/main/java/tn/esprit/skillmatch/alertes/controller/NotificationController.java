package tn.esprit.skillmatch.alertes.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tn.esprit.skillmatch.alertes.dto.NotificationResponse;
import tn.esprit.skillmatch.alertes.messaging.NotificationStreamService;
import tn.esprit.skillmatch.alertes.security.CurrentUser;
import tn.esprit.skillmatch.alertes.service.NotificationService;

import java.util.List;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationStreamService notificationStreamService;

    public NotificationController(NotificationService notificationService,
                                  NotificationStreamService notificationStreamService) {
        this.notificationService = notificationService;
        this.notificationStreamService = notificationStreamService;
    }

    @GetMapping
    public List<NotificationResponse> findMyNotifications(@RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser currentUser) {
        return notificationService.findByUserId(currentUser.id());
    }

    @Hidden
    @GetMapping(value = "/stream", produces = "text/event-stream")
    public SseEmitter stream(@RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser currentUser) {
        return notificationStreamService.subscribe(currentUser.id());
    }

    @Hidden
    @PutMapping("/{id}/read")
    public NotificationResponse markAsRead(@PathVariable Long id, @RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser currentUser) {
        return notificationService.markAsRead(id, currentUser.id());
    }

    @Hidden
    @PutMapping("/read-all")
    public void markAllAsRead(@RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser currentUser) {
        notificationService.markAllAsRead(currentUser.id());
    }
}
