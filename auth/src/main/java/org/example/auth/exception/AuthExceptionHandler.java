package org.example.auth.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.example.auth.dto.AuthErrorResponseDTO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class AuthExceptionHandler {

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleBadCredentials(BadCredentialsException exception) {
        AuthErrorResponseDTO errorResponse = new AuthErrorResponseDTO(
                HttpStatus.UNAUTHORIZED.value(),
                exception.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
    }

    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleUsernameNotFound(UsernameNotFoundException exception) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleUserAlreadyExists(UserAlreadyExistsException exception) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.CONFLICT.value(),
                exception.getDuplicatedField().getSafeMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleAccessDenied(AccessDeniedException ex) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.FORBIDDEN.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error);
    }

    @ExceptionHandler(TokenExpiredException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleTokenExpired(TokenExpiredException ex) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.UNAUTHORIZED.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
    }

    @ExceptionHandler(TokenNotFoundException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleTokenNotFound(TokenNotFoundException ex) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.NOT_FOUND.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(PasswordModificationException.class)
    public ResponseEntity<AuthErrorResponseDTO> handlePasswordModification(PasswordModificationException ex) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.BAD_REQUEST.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleValidation(MethodArgumentNotValidException ex) {
        // field name + constraint message only: never echo the rejected value (it may be a password)
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));

        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.BAD_REQUEST.value(),
                message,
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleDataIntegrity(DataIntegrityViolationException exception) {
        // Constraint names and SQL stay in the server log; the client only gets a generic message
        log.warn("Data integrity violation: {}", exception.getMostSpecificCause().getMessage());
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.CONFLICT.value(),
                "The request conflicts with existing data",
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    // Thrown when entity validation (or @Validated method validation) fails after the controller
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleConstraintViolation(ConstraintViolationException exception) {
        // property path + constraint message only: never echo the rejected value
        String message = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.BAD_REQUEST.value(),
                message,
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(LastAdminException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleLastAdmin(LastAdminException ex) {
        AuthErrorResponseDTO error = new AuthErrorResponseDTO(
                HttpStatus.CONFLICT.value(),
                ex.getMessage(),
                System.currentTimeMillis()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }
}
