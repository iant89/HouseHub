package io.househub.devices.api;

import io.househub.core.ratelimit.RateLimitedException;
import io.househub.core.ratelimit.RateLimiter;
import io.househub.core.security.Caller;
import io.househub.core.security.CallerResolver;
import io.househub.devices.PinService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Set, change and remove the household display PIN (API.md section 3.2). Any adult, with their current password. */
@RestController
@RequestMapping("/api/v1/household/display-pin")
public class PinController {

    public record SetPinRequest(@NotBlank @Size(max = 200) String currentPassword,
                                @NotBlank @Pattern(regexp = "^[0-9]{4}$") String pin) {
    }

    public record RemovePinRequest(@NotBlank @Size(max = 200) String currentPassword) {
    }

    private final PinService pins;
    private final CallerResolver callers;
    private final RateLimiter rateLimiter;

    public PinController(PinService pins, CallerResolver callers, RateLimiter rateLimiter) {
        this.pins = pins;
        this.callers = callers;
        this.rateLimiter = rateLimiter;
    }

    @PutMapping
    public ResponseEntity<?> set(@Valid @RequestBody SetPinRequest body, HttpServletRequest request) {
        checkRate(request);
        Caller caller = callers.resolve(request).orElse(null);
        if (caller == null) return unauthorised();
        pins.setPin(caller, body.currentPassword(), body.pin());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<?> remove(@Valid @RequestBody RemovePinRequest body, HttpServletRequest request) {
        checkRate(request);
        Caller caller = callers.resolve(request).orElse(null);
        if (caller == null) return unauthorised();
        pins.removePin(caller, body.currentPassword());
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Object> unauthorised() {
        org.springframework.http.ProblemDetail p = org.springframework.http.ProblemDetail.forStatusAndDetail(
                org.springframework.http.HttpStatus.UNAUTHORIZED, "Sign in is required");
        p.setProperty("code", "UNAUTHENTICATED");
        return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).body(p);
    }

    private void checkRate(HttpServletRequest request) {
        long wait = rateLimiter.retryAfterSeconds("pin-change", request.getRemoteAddr());
        if (wait > 0) throw new RateLimitedException(wait);
    }
}
