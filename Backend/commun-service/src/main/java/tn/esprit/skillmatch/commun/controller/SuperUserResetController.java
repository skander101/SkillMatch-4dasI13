package tn.esprit.skillmatch.commun.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.commun.dto.UserDataResetReport;
import tn.esprit.skillmatch.commun.entity.Role;
import tn.esprit.skillmatch.commun.security.CurrentUser;
import tn.esprit.skillmatch.commun.service.SuperUserResetService;

@RestController
@RequestMapping("/api/dev/superuser")
@Tag(name = "Commun", description = "Outils de développement SUPERUSER")
@SecurityRequirement(name = "bearerAuth")
@ConditionalOnProperty(prefix = "swagger.tester", name = "enabled", havingValue = "true")
public class SuperUserResetController {

    private final SuperUserResetService resetService;
    private final long defaultUserId;

    public SuperUserResetController(SuperUserResetService resetService,
                                    @Value("${swagger.tester.id:66}") long defaultUserId) {
        this.resetService = resetService;
        this.defaultUserId = defaultUserId;
    }

    @PostMapping("/reset")
    @Operation(summary = "Réinitialiser les données du compte SUPERUSER de test",
            description = "Supprime, dans tous les microservices, les données liées à l'utilisateur SUPERUSER ciblé "
                    + "(par défaut 66 / tester@swagger.tn / Tester). La ligne utilisateur (email, mot de passe, rôle) "
                    + "est conservée et aucun mot de passe n'est demandé dans la requête.")
    public UserDataResetReport reset(
            @RequestParam(defaultValue = "false") boolean confirm,
            @RequestParam(defaultValue = "false") boolean dryRun,
            @Parameter(description = "Utilisateur cible (défaut : 66 / tester@swagger.tn)")
            @RequestParam(required = false) Long userId,
            CurrentUser currentUser) {
        if (currentUser.utilisateur().getRole() != Role.SUPERUSER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Réservé au rôle SUPERUSER");
        }
        if (!confirm) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ajoutez confirm=true pour confirmer");
        }
        return resetService.reset(userId != null ? userId : defaultUserId, dryRun);
    }
}
