package io.househub.auth.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Set;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Double-submit CSRF check (API.md section 2). On unsafe methods under /api/v1/, the X-CSRF-Token
 * header must equal the househub_csrf cookie. A cross-site form cannot read the cookie, so it
 * cannot set the header.
 */
public class CsrfFilter extends OncePerRequestFilter {

    static final String CSRF_COOKIE = "househub_csrf";
    static final String CSRF_HEADER = "X-CSRF-Token";
    /** Only these methods skip the check. Anything else, including unusual or unlisted methods, is checked. */
    private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // The registration in CsrfConfiguration matches the decoded path, so encoded paths are covered too.
        if (SAFE.contains(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String cookie = cookieValue(request);
        String header = request.getHeader(CSRF_HEADER);
        if (cookie == null || cookie.isEmpty() || header == null || !constantTimeEquals(cookie, header)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/problem+json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"title\":\"CSRF check failed\",\"status\":403,\"code\":\"CSRF_FAILED\","
                    + "\"detail\":\"The X-CSRF-Token header must match the CSRF cookie.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    static String cookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        return Arrays.stream(cookies)
                .filter(c -> CSRF_COOKIE.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
