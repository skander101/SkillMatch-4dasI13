package tn.esprit.skillmatch.alertes.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.alertes.client.CommunClient;
import tn.esprit.skillmatch.alertes.exception.GlobalExceptionHandler;
import tn.esprit.skillmatch.alertes.messaging.NotificationStreamService;
import tn.esprit.skillmatch.alertes.security.JwtService;
import tn.esprit.skillmatch.alertes.security.NotificationInterceptor;
import tn.esprit.skillmatch.alertes.service.NotificationService;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerTest {
    private final NotificationService service = mock(NotificationService.class);
    private final CommunClient commun = mock(CommunClient.class);
    private final NotificationStreamService stream = mock(NotificationStreamService.class);
    private final JwtDecoder decoder = mock(JwtDecoder.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        when(decoder.decode("invalid")).thenThrow(new BadJwtException("invalid"));
        mvc = MockMvcBuilders.standaloneSetup(new NotificationController(service, stream))
                .addInterceptors(new NotificationInterceptor(new JwtService(decoder), commun))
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
        String auth = token("recruiter-tok", "RECRUTEUR");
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
        String auth = token("candidate-tok", "CANDIDAT");
        when(commun.fetchUserId(auth)).thenReturn(11L);
        mvc.perform(put("/api/notifications/5/read").header("Authorization", auth))
                .andExpect(status().isOk());
        verify(service).markAsRead(5L, 11L);
    }

    @Test
    void missingCommunReturns503InsteadOfAnEmptyInbox() throws Exception {
        String auth = token("recruiter-tok", "RECRUTEUR");
        when(commun.fetchUserId(auth)).thenThrow(new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "commun-service indisponible"));
        mvc.perform(get("/api/notifications").header("Authorization", auth))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        verifyNoInteractions(service);
    }

    private String token(String value, String role) {
        when(decoder.decode(value)).thenReturn(new Jwt(
                value, Instant.now().minusSeconds(10), Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("sub", "kc-sub", "email", "user@example.test",
                        "realm_access", Map.of("roles", List.of(role)))));
        return "Bearer " + value;
    }
}
