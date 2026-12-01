package tn.esprit.skillmatch.offres.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> metier(ResponseStatusException exception) {
        String detail = exception.getReason() != null ? exception.getReason() : exception.getStatusCode().toString();
        return problem(exception.getStatusCode().value(), detail);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(erreur -> erreur.getField() + " : " + erreur.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return problem(400, message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemDetail> format(Exception exception) {
        return problem(400, "JSON, statut, contrat ou identifiant invalide");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> integrite(DataIntegrityViolationException exception) {
        return problem(409, "Conflit d'intégrité : vérifier les données ou les candidatures associées");
    }

    private ResponseEntity<ProblemDetail> problem(int statusCode, String detail) {
        HttpStatus status = HttpStatus.resolve(statusCode);
        ProblemDetail body = ProblemDetail.forStatusAndDetail(
                status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR,
                detail);
        String slug = status != null ? status.name().toLowerCase().replace('_', '-') : "error";
        body.setType(URI.create("https://skillmatch.local/errors/" + slug));
        if (status != null) {
            body.setTitle(status.getReasonPhrase());
        }
        return ResponseEntity.status(statusCode)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
    }
}
