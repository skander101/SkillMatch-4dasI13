package tn.esprit.skillmatch.commun.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    public SuperUserResetController(SuperUserResetService resetService) {
        this.resetService = resetService;
    }

    @PostMapping("/reset")
    @Operation(summary = "Réinitialiser les données du compte SUPERUSER appelant",
            description = "Supprime, dans tous les microservices, les données liées à l'utilisateur SUPERUSER "
                    + "authentifié. La ligne utilisateur (email, mot de passe, rôle) est conservée.")
    public UserDataResetReport reset(
            @RequestParam(defaultValue = "false") boolean confirm,
            @RequestParam(defaultValue = "false") boolean dryRun,
            CurrentUser currentUser) {
        if (currentUser.utilisateur().getRole() != Role.SUPERUSER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Réservé au rôle SUPERUSER");
        }
        if (!confirm) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ajoutez confirm=true pour confirmer");
        }
        return resetService.reset(currentUser.utilisateur().getId(), dryRun);
    }
}
