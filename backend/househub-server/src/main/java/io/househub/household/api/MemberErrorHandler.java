package io.househub.household.api;

import io.househub.household.error.MemberInvalidException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = MemberController.class)
public class MemberErrorHandler {

    @ExceptionHandler(MemberInvalidException.class)
    public ResponseEntity<ProblemDetail> invalid(MemberInvalidException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(org.springframework.http.HttpStatus.BAD_REQUEST, e.getMessage());
        p.setProperty("code", "MEMBER_INVALID");
        return ResponseEntity.badRequest().body(p);
    }

    /** Never echoes submitted values. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(org.springframework.http.HttpStatus.BAD_REQUEST, "The request is not valid");
        p.setProperty("code", "VALIDATION_FAILED");
        return ResponseEntity.badRequest().body(p);
    }

    /** Malformed JSON: the parser's message can contain input, so it is not returned or logged here. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> malformed(HttpMessageNotReadableException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "The request body is not valid JSON");
        p.setProperty("code", "MALFORMED_JSON");
        return ResponseEntity.badRequest().body(p);
    }
}
