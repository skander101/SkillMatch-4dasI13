package tn.esprit.skillmatch.tests.catalogue;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tests")
@Tag(name = "Catalogue des tests")
@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide", content = @Content)
public class CatalogueController {

    private final CatalogueTests catalogue;

    public CatalogueController(CatalogueTests catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping
    @Operation(summary = "Lister les tests", description = "Le catalogue affiche les questions et les options.")
    @ApiResponse(responseCode = "200", description = "Catalogue des tests")
    public List<VueTest> lister(
            @Parameter(description = "Filtre exact de compétence, insensible à la casse", example = "Java")
            @RequestParam(required = false) String competence
    ) {
        return catalogue.lister(competence);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un test", description = "Le test présente son QCM sans le corrigé.")
    @ApiResponse(responseCode = "200", description = "Fiche du test")
    @ApiResponse(responseCode = "404", description = "Test introuvable", content = @Content)
    public VueTest lire(@PathVariable @Positive Long id) {
        return catalogue.lire(id);
    }

    @GetMapping("/{id}/definition")
    @Operation(summary = "Consulter la définition pour l’édition", description = "Le corrigé est réservé au rôle ADMIN.")
    @ApiResponse(responseCode = "200", description = "Définition complète avec les indices des bonnes réponses")
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis", content = @Content)
    @ApiResponse(responseCode = "404", description = "Test introuvable", content = @Content)
    public ResponseEntity<DefinitionTest> lireDefinition(@PathVariable @Positive Long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(catalogue.lireDefinition(id));
    }

    @PostMapping
    @Operation(summary = "Créer un test", description = "Opération réservée au rôle ADMIN.")
    @ApiResponse(responseCode = "201", description = "Test créé",
            headers = @Header(name = "Location", description = "Chemin de la fiche du test créé",
                    schema = @Schema(type = "string")))
    @ApiResponse(responseCode = "400", description = "Définition invalide", content = @Content)
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis", content = @Content)
    public ResponseEntity<VueTest> creer(@Valid @RequestBody DefinitionTest definition) {
        VueTest test = catalogue.creer(definition);
        return ResponseEntity.created(URI.create("/api/tests/" + test.id())).body(test);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un test", description = "Le rôle ADMIN peut modifier un test sans résultat enregistré.")
    @ApiResponse(responseCode = "200", description = "Test modifié")
    @ApiResponse(responseCode = "400", description = "Définition invalide", content = @Content)
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis", content = @Content)
    @ApiResponse(responseCode = "404", description = "Test introuvable", content = @Content)
    @ApiResponse(responseCode = "409", description = "Le test possède déjà des résultats", content = @Content)
    public VueTest modifier(@PathVariable @Positive Long id, @Valid @RequestBody DefinitionTest definition) {
        return catalogue.modifier(id, definition);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un test", description = "Le rôle ADMIN peut supprimer un test sans résultat enregistré.")
    @ApiResponse(responseCode = "204", description = "Test supprimé", content = @Content)
    @ApiResponse(responseCode = "403", description = "Rôle ADMIN requis", content = @Content)
    @ApiResponse(responseCode = "404", description = "Test introuvable", content = @Content)
    @ApiResponse(responseCode = "409", description = "Le test possède déjà des résultats", content = @Content)
    public ResponseEntity<Void> supprimer(@PathVariable @Positive Long id) {
        catalogue.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
