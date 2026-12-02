package tn.esprit.skillmatch.tests.tentatives;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.skillmatch.tests.security.Identite;

import java.util.Map;

@RestController
@RequestMapping("/api/tests/{testId}")
@Tag(name = "Passage des tests")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content)
public class TentativeController {
    private final TentativeService service;

    public TentativeController(TentativeService service) {
        this.service = service;
    }

    @PostMapping("/submit")
    @Operation(summary = "Soumettre les réponses à un test",
            description = "Rôle CANDIDAT. Trois tentatives maximum. Une réussite met fin aux tentatives.")
    @ApiResponse(responseCode = "200", description = "Résultat de la correction")
    @ApiResponse(responseCode = "400", description = "Réponses absentes ou invalides", content = @Content)
    @ApiResponse(responseCode = "403", description = "Rôle CANDIDAT requis", content = @Content)
    @ApiResponse(responseCode = "404", description = "Test introuvable", content = @Content)
    @ApiResponse(responseCode = "409", description = "Test déjà réussi ou trois tentatives utilisées", content = @Content)
    public ResultatTestVue soumettre(
            @PathVariable @Positive Long testId,
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2AuthenticatedPrincipal principal,
            @Valid @RequestBody EnvoiReponses envoi
    ) {
        return service.soumettre(testId, Identite.candidatId(principal), envoi.reponses());
    }

    public record EnvoiReponses(
            @Schema(description = "Associe l’identifiant de chaque question répondue à l’indice de l’option, à partir de zéro.")
            @NotEmpty @Size(max = 100) Map<@NotBlank String, @NotNull @PositiveOrZero Integer> reponses
    ) {
    }
}
