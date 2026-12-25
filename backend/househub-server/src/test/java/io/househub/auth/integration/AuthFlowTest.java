package io.househub.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.househub.auth.PasswordHasher;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Sign-in flow against a real PostgreSQL database. Runs only when HOUSEHUB_TEST_DB_URL is set
 * (CI sets it to a PostgreSQL 19 service). Flyway creates the schema.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "HOUSEHUB_TEST_DB_URL", matches = ".+")
class AuthFlowTest {

    private static final String PASSWORD = "correct horse battery";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("HOUSEHUB_TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("HOUSEHUB_TEST_DB_USER", "househub"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("HOUSEHUB_TEST_DB_PASSWORD", ""));
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordHasher hasher;

    private UUID accountMemberId;

    @BeforeEach
    void seedAdult() {
        jdbc.update("DELETE FROM sessions");
        jdbc.update("DELETE FROM user_accounts");
        jdbc.update("DELETE FROM family_members");
        jdbc.update("DELETE FROM households");
        UUID household = UUID.randomUUID();
        accountMemberId = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, 'Test house', 'Europe/London')", household);
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, 'Ian', 'ADULT', '#2f6fd6')",
                accountMemberId, household);
        jdbc.update("INSERT INTO user_accounts (id, member_id, username, password_hash, is_admin) VALUES (?, ?, 'ian', ?, true)",
                UUID.randomUUID(), accountMemberId, hasher.hash(PASSWORD));
    }

    /** Fetches a CSRF token and returns the cookie to send. The same value goes in the X-CSRF-Token header. */
    private jakarta.servlet.http.Cookie csrfCookie() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        return result.getResponse().getCookie("househub_csrf") == null
                ? null
                : new jakarta.servlet.http.Cookie("househub_csrf", result.getResponse().getCookie("househub_csrf").getValue());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder signIn(String password, jakarta.servlet.http.Cookie csrf) {
        return post("/api/v1/auth/login")
                .contentType("application/json")
                .cookie(csrf)
                .header("X-CSRF-Token", csrf.getValue())
                .content("{\"username\":\"ian\",\"password\":\"" + password + "\"}");
    }

    @Test
    void signInWithoutACsrfTokenIsRefused() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"ian\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void encodedPathsCannotSkipTheCsrfCheck() throws Exception {
        mvc.perform(post("/%61pi/v1/auth/logout")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/logout;x=1")).andExpect(status().isForbidden());
    }

    @Test
    void loginSetsASecureSessionCookieAndMeReturnsTheAccount() throws Exception {
        jakarta.servlet.http.Cookie csrf = csrfCookie();
        MvcResult login = mvc.perform(signIn(PASSWORD, csrf))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("SameSite=Strict")))
                .andReturn();
        String cookie = login.getResponse().getCookie("househub_session").getValue();

        mvc.perform(get("/api/v1/auth/me").cookie(new jakarta.servlet.http.Cookie("househub_session", cookie)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ian"))
                .andExpect(jsonPath("$.memberId").value(accountMemberId.toString()));
    }

    @Test
    void meWithoutASessionIsUnauthorised() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheSession() throws Exception {
        jakarta.servlet.http.Cookie csrf = csrfCookie();
        MvcResult login = mvc.perform(signIn(PASSWORD, csrf)).andReturn();
        jakarta.servlet.http.Cookie session = new jakarta.servlet.http.Cookie("househub_session",
                login.getResponse().getCookie("househub_session").getValue());

        mvc.perform(post("/api/v1/auth/logout").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/auth/me").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsUnauthorisedWithAProblemBody() throws Exception {
        jakarta.servlet.http.Cookie csrf = csrfCookie();
        mvc.perform(signIn("nope nope", csrf))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void fifthFailureLocksTheAccountEvenForTheRightPassword() throws Exception {
        jakarta.servlet.http.Cookie csrf = csrfCookie();
        for (int i = 0; i < 5; i++) {
            mvc.perform(signIn("wrong wrong", csrf)).andExpect(status().isUnauthorized());
        }
        mvc.perform(signIn(PASSWORD, csrf))
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }
}
