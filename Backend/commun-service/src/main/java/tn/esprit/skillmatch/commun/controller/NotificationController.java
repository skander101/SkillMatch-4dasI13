package tn.esprit.skillmatch.commun.controller;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.skillmatch.commun.dto.NotificationResponse;
import tn.esprit.skillmatch.commun.security.CurrentUser;
import tn.esprit.skillmatch.commun.service.NotificationService;

import java.util.List;

@RestController
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationResponse> findMyNotifications(CurrentUser currentUser) {
        return notificationService.findByUserId(currentUser.utilisateur().getId());
    }

    @Hidden
    @PutMapping("/{id}/read")
    public NotificationResponse markAsRead(@PathVariable String id, CurrentUser currentUser) {
        return notificationService.markAsRead(id, currentUser.utilisateur().getId());
    }

    @Hidden
    @PutMapping("/read-all")
    public void markAllAsRead(CurrentUser currentUser) {
        notificationService.markAllAsRead(currentUser.utilisateur().getId());
    }
}
