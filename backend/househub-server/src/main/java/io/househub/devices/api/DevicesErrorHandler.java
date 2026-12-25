package io.househub.devices.api;

import io.househub.core.ratelimit.RateLimitedException;
import io.househub.devices.AdminRequiredException;
import io.househub.devices.DeviceNotFoundException;
import io.househub.devices.PairingCodeInvalidException;
import io.househub.devices.PinService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Problem responses for devices. Never echoes submitted values (a pairing code is a secret until used). */
@RestControllerAdvice(assignableTypes = {DevicesController.class, PinController.class})
public class DevicesErrorHandler {

    @ExceptionHandler(PairingCodeInvalidException.class)
    public ResponseEntity<ProblemDetail> badCode() {
        return problem(HttpStatus.BAD_REQUEST, "PAIRING_CODE_INVALID", "The pairing code is not valid, has been used, or has expired");
    }

    @ExceptionHandler(AdminRequiredException.class)
    public ResponseEntity<ProblemDetail> adminOnly() {
        return problem(HttpStatus.FORBIDDEN, "ADMIN_REQUIRED", "Only the admin can do this");
    }

    @ExceptionHandler(DeviceNotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound() {
        return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", "Device not found");
    }

    @ExceptionHandler(RateLimitedException.class)
    public ResponseEntity<ProblemDetail> rateLimited(RateLimitedException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(problem(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many attempts").getBody());
    }

    @ExceptionHandler(PinService.PasswordIncorrectException.class)
    public ResponseEntity<ProblemDetail> wrongPassword() {
        return problem(HttpStatus.FORBIDDEN, "PASSWORD_INCORRECT", "The current password is not correct");
    }

    @ExceptionHandler(PinService.PinInvalidException.class)
    public ResponseEntity<ProblemDetail> wrongPin() {
        return problem(HttpStatus.UNAUTHORIZED, "PIN_INVALID", "The PIN is not correct");
    }

    @ExceptionHandler(PinService.PinNotSetException.class)
    public ResponseEntity<ProblemDetail> noPin() {
        return problem(HttpStatus.CONFLICT, "PIN_NOT_SET", "No display PIN is set for this household");
    }

    @ExceptionHandler(PinService.PinLockedException.class)
    public ResponseEntity<ProblemDetail> pinLocked(PinService.PinLockedException e) {
        return ResponseEntity.status(HttpStatus.LOCKED)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(problem(HttpStatus.LOCKED, "PIN_LOCKED", "Too many wrong PINs. Try again later").getBody());
    }

    @ExceptionHandler(io.househub.auth.error.AccountLockedException.class)
    public ResponseEntity<ProblemDetail> accountLocked(io.househub.auth.error.AccountLockedException e) {
        return ResponseEntity.status(HttpStatus.LOCKED)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(problem(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "The account is locked. Try again later").getBody());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalid() {
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "The request is not valid");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> malformed() {
        return problem(HttpStatus.BAD_REQUEST, "MALFORMED_JSON", "The request body is not valid JSON");
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setProperty("code", code);
        return ResponseEntity.status(status).body(p);
    }
}
