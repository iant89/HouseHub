package io.househub.auth.setup;

import io.househub.auth.error.SetupClosedException;
import io.househub.auth.error.SetupCodeInvalidException;
import io.househub.auth.error.SetupInvalidException;
import io.househub.core.ratelimit.RateLimitedException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = SetupController.class)
public class SetupErrorHandler {

    @ExceptionHandler(SetupClosedException.class)
    public ResponseEntity<ProblemDetail> closed() {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Setup is not available");
        p.setProperty("code", "NOT_FOUND");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(p);
    }

    @ExceptionHandler(SetupCodeInvalidException.class)
    public ResponseEntity<ProblemDetail> invalidCode() {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "The setup code is not valid or has expired");
        p.setProperty("code", "SETUP_CODE_INVALID");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(p);
    }

    /** Never echoes the submitted values, so a password is not written to logs or responses. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalidRequest(MethodArgumentNotValidException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request is not valid");
        p.setProperty("code", "VALIDATION_FAILED");
        return ResponseEntity.badRequest().body(p);
    }

    @ExceptionHandler(SetupInvalidException.class)
    public ResponseEntity<ProblemDetail> invalid(SetupInvalidException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setProperty("code", "VALIDATION_FAILED");
        return ResponseEntity.badRequest().body(p);
    }

    @ExceptionHandler(RateLimitedException.class)
    public ResponseEntity<ProblemDetail> rateLimited(RateLimitedException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts");
        p.setProperty("code", "RATE_LIMITED");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(p);
    }

    /** Malformed JSON: the parser's message can contain input, so it is not returned or logged here. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> malformed(HttpMessageNotReadableException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request body is not valid JSON");
        p.setProperty("code", "MALFORMED_JSON");
        return ResponseEntity.badRequest().body(p);
    }
}
