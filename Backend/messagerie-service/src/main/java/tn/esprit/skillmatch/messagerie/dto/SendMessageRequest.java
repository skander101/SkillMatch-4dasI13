package tn.esprit.skillmatch.messagerie.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Corps de POST /skillmatch/messagerie/conversations/{id}/messages.
 * Le senderId n'apparaît PAS ici.
 */
@Schema(description = "Requête d'envoi de message")
public record SendMessageRequest(
        @Schema(description = "Contenu du message", example = "Bonjour")
        @NotBlank(message = "Le contenu du message ne peut pas être vide")
        String contenu,
        @Schema(description = "Type de message", example = "texte")
        String type,
        String fichierNom,
        String fichierUrl,
        Long fichierTaille
) {
    public SendMessageRequest(String contenu) {
        this(contenu, "texte", null, null, null);
    }
}
