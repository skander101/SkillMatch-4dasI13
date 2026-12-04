package tn.esprit.skillmatch.entreprises.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.skillmatch.entreprises.service.UserDataPurgeService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@Hidden
@RestController
@RequestMapping("/internal/users")
public class InternalPurgeController {

    private final UserDataPurgeService purgeService;
    private final String internalToken;

    public InternalPurgeController(
            UserDataPurgeService purgeService,
            @Value("${INTERNAL_TOKEN:skillmatch-internal-dev-token}") String internalToken) {
        this.purgeService = purgeService;
        this.internalToken = internalToken;
    }

    @DeleteMapping("/{userId}/data")
    public Map<String, Long> purgeUserData(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "false") boolean dryRun,
            @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (token == null || !MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8),
                internalToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Jeton interne invalide");
        }
        return purgeService.purge(userId, dryRun);
    }
}
