package tn.esprit.skillmatch.alertes.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.alertes.client.CommunClient;
import tn.esprit.skillmatch.alertes.exception.GlobalExceptionHandler;
import tn.esprit.skillmatch.alertes.messaging.NotificationStreamService;
import tn.esprit.skillmatch.alertes.security.JwtService;
import tn.esprit.skillmatch.alertes.security.NotificationInterceptor;
import tn.esprit.skillmatch.alertes.service.NotificationService;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationControllerTest {
    private static final String SECRET = "notification-tests-secret-64-bytes-0123456789abcdef0123456789abcdef0123456789";
    private final NotificationService service = mock(NotificationService.class);
    private final CommunClient commun = mock(CommunClient.class);
    private final NotificationStreamService stream = mock(NotificationStreamService.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new NotificationController(service, stream))
                .addInterceptors(new NotificationInterceptor(new JwtService(SECRET), commun))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void missingOrInvalidTokenCannotReadNotifications() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(commun, service);
    }

    @Test
    void recruiterReadsOwnNotificationsAndCannotChooseAnotherUser() throws Exception {
        String auth = token("RECRUTEUR");
        when(commun.fetchUserId(auth)).thenReturn(22L);
        when(service.findByUserId(22L)).thenReturn(List.of());
        mvc.perform(get("/api/notifications").param("userId", "999")
                        .header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        verify(service).findByUserId(22L);
        verify(service, never()).findByUserId(999L);
    }

    @Test
    void candidateUsesOwnIdentityWhenMarkingNotificationAsRead() throws Exception {
        String auth = token("CANDIDAT");
        when(commun.fetchUserId(auth)).thenReturn(11L);
        mvc.perform(put("/api/notifications/5/read").header("Authorization", auth))
                .andExpect(status().isOk());
        verify(service).markAsRead(5L, 11L);
    }

    @Test
    void missingCommunReturns503InsteadOfAnEmptyInbox() throws Exception {
        String auth = token("RECRUTEUR");
        when(commun.fetchUserId(auth)).thenThrow(new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "commun-service indisponible"));
        mvc.perform(get("/api/notifications").header("Authorization", auth))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        verifyNoInteractions(service);
    }

    private String token(String role) {
        return "Bearer " + Jwts.builder().subject("user@example.test").claim("role", role)
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }
}
