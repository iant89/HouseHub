package io.househub.auth.api;

import io.househub.auth.service.AuthService;
import io.househub.core.security.Caller;
import io.househub.core.security.CallerResolver;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Implements CallerResolver with the adult session cookie (ADR-021). */
@Component
public class SessionCallerResolver implements CallerResolver {

    private final AuthService auth;

    public SessionCallerResolver(AuthService auth) {
        this.auth = auth;
    }

    @Override
    public Optional<Caller> resolve(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return Optional.empty();
        Optional<String> token = Arrays.stream(cookies)
                .filter(c -> AuthController.SESSION_COOKIE.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst();
        return auth.currentAccount(token.orElse(null))
                .map(a -> new Caller(a.accountId(), a.memberId(), a.admin()));
    }
}
