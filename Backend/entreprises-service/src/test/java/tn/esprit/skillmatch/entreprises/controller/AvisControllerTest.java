package tn.esprit.skillmatch.entreprises.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.entreprises.dto.AvisResponse;
import tn.esprit.skillmatch.entreprises.entity.StatutModeration;
import tn.esprit.skillmatch.entreprises.service.AvisService;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AvisControllerTest {

    private AvisService avisService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        avisService = mock(AvisService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AvisController(avisService)).build();
    }

    @Test
    void listsPublishedReviewsOfCompany() throws Exception {
        when(avisService.findByEntreprise(3L)).thenReturn(List.of(new AvisResponse(
                2L, 3L, 10L, "Alice Martin", 5, "Très bonne expérience",
                StatutModeration.PUBLIE, LocalDateTime.now()
        )));

        mockMvc.perform(get("/api/companies/3/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].statut").value("PUBLIE"));
    }

    @Test
    void returnsEmptyArrayWhenCompanyHasNoPublishedReview() throws Exception {
        when(avisService.findByEntreprise(9L)).thenReturn(List.of());

        mockMvc.perform(get("/api/companies/9/reviews"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void returnsNotFoundWhenCompanyDoesNotExist() throws Exception {
        when(avisService.findByEntreprise(999L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Entreprise introuvable"));

        mockMvc.perform(get("/api/companies/999/reviews"))
                .andExpect(status().isNotFound());
    }
}
