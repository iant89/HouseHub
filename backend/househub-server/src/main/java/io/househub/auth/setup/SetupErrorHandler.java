package io.househub.auth.setup;

import io.househub.auth.error.SetupClosedException;
import io.househub.auth.error.SetupCodeInvalidException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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
}
