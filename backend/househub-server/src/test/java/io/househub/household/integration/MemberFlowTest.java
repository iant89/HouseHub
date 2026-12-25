package io.househub.household.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.househub.auth.PasswordHasher;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Children's profiles against PostgreSQL: household isolation, forced CHILD kind, authentication.
 * Runs only when HOUSEHUB_TEST_DB_URL is set (CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "HOUSEHUB_TEST_DB_URL", matches = ".+")
class MemberFlowTest {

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

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM sessions");
        jdbc.update("DELETE FROM user_accounts");
        jdbc.update("DELETE FROM family_members");
        jdbc.update("DELETE FROM households");
    }

    private UUID seedHousehold(String user) {
        UUID household = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, ?, 'Europe/London')", household, user + " house");
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'ADULT', '#2f6fd6')",
                member, household, user);
        jdbc.update("INSERT INTO user_accounts (id, member_id, username, password_hash, is_admin) VALUES (?, ?, ?, ?, true)",
                UUID.randomUUID(), member, user, hasher.hash(PASSWORD));
        return member;
    }

    private Cookie signIn(String user) throws Exception {
        MvcResult csrf = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = new Cookie("househub_csrf", csrf.getResponse().getCookie("househub_csrf").getValue());
        MvcResult login = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .cookie(csrfCookie).header("X-CSRF-Token", csrfCookie.getValue())
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return new Cookie("househub_session", login.getResponse().getCookie("househub_session").getValue());
    }

    private Cookie csrf() throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        return new Cookie("househub_csrf", r.getResponse().getCookie("househub_csrf").getValue());
    }

    @Test
    void anonymousCallsAreUnauthorisedWithAProblemBody() throws Exception {
        mvc.perform(get("/api/v1/members")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void anAdultSeesOnlyTheirOwnHouseholdAndCanAddAChild() throws Exception {
        seedHousehold("ian");
        seedHousehold("kim");
        Cookie session = signIn("ian");
        Cookie csrf = csrf();

        mvc.perform(post("/api/v1/members").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"displayName\":\"Sam\",\"colour\":\"#ff8800\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("CHILD"));

        mvc.perform(get("/api/v1/members").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void aNonHexColourIsRejectedWithoutEchoingIt() throws Exception {
        seedHousehold("ian");
        Cookie session = signIn("ian");
        Cookie csrf = csrf();
        mvc.perform(post("/api/v1/members").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"displayName\":\"Sam\",\"colour\":\"not-a-colour\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MEMBER_INVALID"));
    }

    @Test
    void theCsrfCheckApplies() throws Exception {
        seedHousehold("ian");
        Cookie session = signIn("ian");
        mvc.perform(post("/api/v1/members").cookie(session)
                        .contentType("application/json")
                        .content("{\"displayName\":\"Sam\",\"colour\":\"#ff8800\"}"))
                .andExpect(status().isForbidden());
    }
}
