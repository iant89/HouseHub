package io.househub.core.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * Resolves the calling adult from a request. Implemented by the auth module, so feature modules
 * depend on core and not on auth (MODULES.md dependency rules).
 */
public interface CallerResolver {

    /** The caller with an active adult session, or empty. */
    Optional<Caller> resolve(HttpServletRequest request);
}
