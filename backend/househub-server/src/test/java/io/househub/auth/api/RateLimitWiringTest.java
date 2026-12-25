package io.househub.auth.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.househub.auth.AuthProperties;
import io.househub.auth.error.InvalidCredentialsException;
import io.househub.auth.service.AuthService;
import io.househub.core.ratelimit.RateLimiter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Checks that sign-in is refused with 429 once the address is over the limit, and that the
 * service is not reached in that case. Uses a standalone MockMvc, so no database is needed.
 */
class RateLimitWiringTest {

    private static final String BODY = "{\"username\":\"ian\",\"password\":\"whatever\"}";

    @Test
    void overTheLimitSignInIsRefusedWithRetryAfterAndNoServiceCall() throws Exception {
        AuthService auth = mock(AuthService.class);
        when(auth.login(anyString(), anyString(), any())).thenThrow(new InvalidCredentialsException());
        RateLimiter limiter = new RateLimiter(Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(auth, AuthProperties.defaults(), limiter))
                .setControllerAdvice(new AuthExceptionHandler())
                .build();

        for (int i = 0; i < RateLimiter.LIMIT; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(BODY))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(BODY))
                .andExpect(status().is(429))
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));

        verify(auth, org.mockito.Mockito.times(RateLimiter.LIMIT)).login(anyString(), anyString(), any());
    }
}
