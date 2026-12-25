package io.househub.auth.api;

import io.househub.auth.service.AuthService;
import io.househub.auth.service.SessionTokens;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.househub.auth.AuthProperties;
import io.househub.core.ratelimit.RateLimiter;
import io.househub.core.ratelimit.RateLimitedException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String SESSION_COOKIE = "househub_session";

    public record LoginRequest(@NotBlank @Size(max = 40) String username,
                               @NotBlank @Size(max = 200) String password) {
    }

    public record LoginResponse(UUID accountId, boolean admin) {
    }

    public record MeResponse(UUID accountId, UUID memberId, String username, boolean admin) {
    }

    private final AuthService auth;
    private final AuthProperties properties;
    private final RateLimiter rateLimiter;

    public AuthController(AuthService auth, AuthProperties properties, RateLimiter rateLimiter) {
        this.auth = auth;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
    }

    /** Issues the CSRF token. Call this before login, and send the value back in X-CSRF-Token. */
    @GetMapping("/csrf")
    public ResponseEntity<CsrfResponse> csrf() {
        String token = SessionTokens.newToken();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, csrfCookie(token).toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new CsrfResponse(token));
    }

    public record CsrfResponse(String token) {
    }

    private ResponseCookie csrfCookie(String value) {
        // Readable by the page (no HttpOnly) so it can be sent back in the header. Not sent cross-site.
        return ResponseCookie.from(CsrfFilter.CSRF_COOKIE, value)
                .httpOnly(false)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/")
                .build();
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                               HttpServletRequest httpRequest) {
        long wait = rateLimiter.retryAfterSeconds(httpRequest.getRemoteAddr());
        if (wait > 0) {
            throw new RateLimitedException(wait);
        }
        AuthService.LoginResult result = auth.login(request.username(), request.password(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT));
        Duration maxAge = Duration.ofDays(properties.sessionIdleDays());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, sessionCookie(result.token(), maxAge).toString())
                .body(new LoginResponse(result.accountId(), result.admin()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        auth.logout(readSessionToken(request).orElse(null));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, sessionCookie("", Duration.ZERO).toString())
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<MeResponse> me(HttpServletRequest request) {
        Optional<String> token = readSessionToken(request);
        return auth.currentAccount(token.orElse(null))
                .map(a -> ResponseEntity.ok()
                        // Reissue the cookie so the browser's lifetime follows the sliding idle expiry.
                        .header(HttpHeaders.SET_COOKIE,
                                sessionCookie(token.orElseThrow(), Duration.ofDays(properties.sessionIdleDays())).toString())
                        .body(new MeResponse(a.accountId(), a.memberId(), a.username(), a.admin())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    private Optional<String> readSessionToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return Optional.empty();
        return Arrays.stream(cookies)
                .filter(c -> SESSION_COOKIE.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst();
    }

    /** HttpOnly and SameSite=Strict always. Secure follows configuration (off over HTTP, O-44). */
    private ResponseCookie sessionCookie(String value, Duration maxAge) {
        return ResponseCookie.from(SESSION_COOKIE, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
