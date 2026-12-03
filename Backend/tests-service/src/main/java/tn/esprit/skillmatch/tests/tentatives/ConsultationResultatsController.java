package tn.esprit.skillmatch.tests.tentatives;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.skillmatch.tests.security.Identite;

import java.util.List;

@RestController
@Tag(name = "Résultats")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content)
public class ConsultationResultatsController {
    private final ConsultationResultatsService service;

    public ConsultationResultatsController(ConsultationResultatsService service) {
        this.service = service;
    }

    @GetMapping("/api/results/me")
    @Operation(summary = "Consulter mes résultats", description = "Historique du candidat connecté.")
    @ApiResponse(responseCode = "200", description = "Tentatives du candidat")
    @ApiResponse(responseCode = "403", description = "Rôle CANDIDAT requis", content = @Content)
    public List<ResultatTestVue> historique(
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal
    ) {
        return service.historique(Identite.candidatId(principal));
    }

    @GetMapping("/api/tests/{testId}/results")
    @Operation(summary = "Consulter les résultats d’un test", description = "Consultation réservée au rôle ADMIN.")
    @ApiResponse(responseCode = "200", description = "Résultats du test")
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis", content = @Content)
    @ApiResponse(responseCode = "404", description = "Test introuvable", content = @Content)
    public List<ResultatTestVue> resultatsDuTest(@PathVariable @Positive Long testId) {
        return service.resultatsDuTest(testId);
    }

    @GetMapping("/api/results/check")
    @Operation(summary = "Vérifier la réussite d’un candidat", description = "Vérification destinée à Offres. Rôles CANDIDAT, RECRUTEUR et ADMIN.")
    @ApiResponse(responseCode = "200", description = "Résultat réussi pour le candidat et le test")
    @ApiResponse(responseCode = "403", description = "Rôle CANDIDAT, RECRUTEUR ou ADMIN requis", content = @Content)
    @ApiResponse(responseCode = "404", description = "Aucune réussite correspondante", content = @Content)
    public ResultatTestVue verifierReussite(
            @RequestParam @Positive Long userId,
            @RequestParam @Positive Long testId,
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal
    ) {
        Identite.verifierAccesResultat(principal, userId);
        return service.verifierReussite(userId, testId);
    }
}
