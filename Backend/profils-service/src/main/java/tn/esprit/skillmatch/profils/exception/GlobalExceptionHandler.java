package tn.esprit.skillmatch.profils.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException exception) {
        String detail = exception.getReason() != null ? exception.getReason() : exception.getStatusCode().toString();
        return problem(exception.getStatusCode().value(), detail);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " : " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return problem(400, message);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleUploadSize(MaxUploadSizeExceededException exception) {
        return problem(413, "Le fichier CV dépasse la taille maximale autorisée");
    }

    @ExceptionHandler(CvLimitReachedException.class)
    public ResponseEntity<ProblemDetail> handleCvLimit(CvLimitReachedException exception) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        body.setTitle(CvLimitReachedException.TITLE);
        body.setType(URI.create("https://skillmatch.local/errors/" + CvLimitReachedException.CODE));
        body.setProperty("code", CvLimitReachedException.CODE);
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body);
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
