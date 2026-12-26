package io.househub.devices.api;

import io.househub.core.ratelimit.RateLimitedException;
import io.househub.core.ratelimit.RateLimiter;
import io.househub.core.security.Caller;
import io.househub.core.security.CallerResolver;
import io.househub.devices.DeviceNotFoundException;
import io.househub.devices.DeviceService;
import io.househub.devices.PinService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pairing and device management (API.md section 3.2). */
@RestController
@RequestMapping("/api/v1/devices")
public class DevicesController {

    public record PairingCreateRequest(@NotBlank @Size(max = 60) @Pattern(regexp = "^[^\\p{Cntrl}]*$") String name,
                                       @NotBlank @Pattern(regexp = "DISPLAY|BROWSER|ADMIN_CONSOLE") String kind) {
    }

    public record PairingCreated(String code, Instant expiresAt) {
    }

    public record PairRequest(@NotBlank @Size(max = 20) String code) {
    }

    public record Paired(UUID deviceId, String token) {
    }

    public record DeviceMe(UUID deviceId, UUID householdId, String kind) {
    }

    private final DeviceService devices;
    private final CallerResolver callers;
    private final RateLimiter rateLimiter;
    private final PinService pins;
    private final io.househub.household.HouseholdService households;

    public DevicesController(DeviceService devices, CallerResolver callers, RateLimiter rateLimiter, PinService pins,
                             io.househub.household.HouseholdService households) {
        this.households = households;
        this.pins = pins;
        this.devices = devices;
        this.callers = callers;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public ResponseEntity<?> createPairingCode(@Valid @RequestBody PairingCreateRequest body, HttpServletRequest request) {
        Caller caller = callers.resolve(request).orElse(null);
        if (caller == null) return unauthorised();
        DeviceService.PairingCode code = devices.createPairingCode(caller, body.name(), body.kind());
        return ResponseEntity.status(HttpStatus.CREATED).header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new PairingCreated(code.code(), code.expiresAt()));
    }

    @GetMapping
    public ResponseEntity<?> list(HttpServletRequest request) {
        Caller caller = callers.resolve(request).orElse(null);
        if (caller == null) return unauthorised();
        List<DeviceService.DeviceView> views = devices.list(caller);
        return ResponseEntity.ok(views);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> revoke(@PathVariable UUID id, HttpServletRequest request) {
        Caller caller = callers.resolve(request).orElse(null);
        if (caller == null) return unauthorised();
        devices.revoke(caller, id);
        return ResponseEntity.noContent().build();
    }

    /** Exchanges a pairing code for a device token. Unauthenticated, so it is rate limited per address. */
    @PostMapping("/pair")
    public ResponseEntity<?> pair(@Valid @RequestBody PairRequest body, HttpServletRequest request) {
        long wait = rateLimiter.retryAfterSeconds("pair", request.getRemoteAddr());
        if (wait > 0) throw new RateLimitedException(wait);
        DeviceService.PairedDevice paired = devices.exchange(body.code());
        return ResponseEntity.status(HttpStatus.CREATED).header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new Paired(paired.deviceId(), paired.token()));
    }

    /** The device behind the bearer token. Lets a display check that its token still works. */
    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7) : null;
        return devices.resolveToken(token)
                .map(p -> ResponseEntity.ok((Object) new DeviceMe(p.deviceId(), p.householdId(), p.kind())))
                .orElseGet(this::unauthorised);
    }

    public record PinUnlockRequest(@NotNull UUID memberId, @NotBlank @Pattern(regexp = "^[0-9]{4}$") String pin) {
    }

    public record PinUnlocked(java.time.Instant expiresAt) {
    }

    /** The display ends its parent unlock on a switch to child mode or when it goes inactive. {id} must be the caller. */
    @DeleteMapping("/{id}/pin-unlock")
    public ResponseEntity<?> endUnlock(@PathVariable UUID id, HttpServletRequest request) {
        DeviceService.DevicePrincipal device = bearer(request).orElse(null);
        if (device == null) return unauthorised();
        if (!device.deviceId().equals(id)) throw new DeviceNotFoundException();
        pins.endUnlock(device);
        return ResponseEntity.noContent().build();
    }

    /** The household's members for a display chooser. Device token only; no account data. */
    @GetMapping("/me/members")
    public ResponseEntity<?> members(HttpServletRequest request) {
        DeviceService.DevicePrincipal device = bearer(request).orElse(null);
        if (device == null) return unauthorised();
        return ResponseEntity.ok(households.membersOf(device.householdId()));
    }

    /** A display unlocks for 10 minutes with one parent's PIN. The body names the parent (memberId). {id} must be the calling device. */
    @PostMapping("/{id}/pin-unlock")
    public ResponseEntity<?> unlockWithPin(@PathVariable UUID id, @Valid @RequestBody PinUnlockRequest body,
                                           HttpServletRequest request) {
        long wait = rateLimiter.retryAfterSeconds("pin-unlock", request.getRemoteAddr());
        if (wait > 0) throw new RateLimitedException(wait);
        DeviceService.DevicePrincipal device = bearer(request).orElse(null);
        if (device == null) return unauthorised();
        if (!device.deviceId().equals(id)) throw new DeviceNotFoundException();
        PinService.Unlock unlock = pins.unlock(device, body.memberId(), body.pin());
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(new PinUnlocked(unlock.expiresAt()));
    }

    private java.util.Optional<DeviceService.DevicePrincipal> bearer(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7) : null;
        return devices.resolveToken(token);
    }

    private ResponseEntity<Object> unauthorised() {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Sign in is required");
        p.setProperty("code", "UNAUTHENTICATED");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(p);
    }
}
