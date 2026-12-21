package com.example.backend.exception;

import com.example.backend.dto.erreur.ErreurResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErreurResponse> gererValidation(
            MethodArgumentNotValidException exception) {

        ErreurResponse response = new ErreurResponse();

        response.setStatut(HttpStatus.BAD_REQUEST.value());
        response.setMessage("Les données envoyées sont invalides");

        for (FieldError erreur :
                exception.getBindingResult().getFieldErrors()) {

            response.getErreurs().put(
                    erreur.getField(),
                    erreur.getDefaultMessage()
            );
        }

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErreurResponse> gererErreurHttp(
            ResponseStatusException exception) {
        return erreur(exception.getStatusCode(), exception.getReason());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErreurResponse> gererLimiteMultipart() {
        return erreur(HttpStatus.CONTENT_TOO_LARGE, "Le téléversement dépasse la taille autorisée");
    }

    private ResponseEntity<ErreurResponse> erreur(HttpStatusCode statut, String message) {
        ErreurResponse response = new ErreurResponse();

        response.setStatut(statut.value());
        response.setMessage(message);

        return ResponseEntity
                .status(statut)
                .body(response);
    }
}
