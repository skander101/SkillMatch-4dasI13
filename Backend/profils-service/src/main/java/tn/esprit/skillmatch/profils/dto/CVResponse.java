package tn.esprit.skillmatch.profils.dto;

import java.time.LocalDateTime;

public record CVResponse(
        Long id,
        Long userId,
        Long profilId,
        String nom,
        String fichierUri,
        LocalDateTime dateUpload
) {
}
