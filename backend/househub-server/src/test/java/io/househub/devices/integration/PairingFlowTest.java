package io.househub.devices.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.househub.auth.PasswordHasher;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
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
 * Wall display pairing against PostgreSQL: admin issues a code, a display exchanges it once,
 * the token works until revoked, and only the admin can provision. Runs only when HOUSEHUB_TEST_DB_URL is set (CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "HOUSEHUB_TEST_DB_URL", matches = ".+")
class PairingFlowTest {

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
    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM devices");
        jdbc.update("DELETE FROM device_pairing_codes");
        jdbc.update("DELETE FROM sessions");
        jdbc.update("DELETE FROM user_accounts");
        jdbc.update("DELETE FROM family_members");
        jdbc.update("DELETE FROM households");
    }

    private void seedHousehold(String user, boolean admin) {
        UUID household = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, ?, 'Europe/London')", household, user + " house");
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'ADULT', '#2f6fd6')",
                member, household, user);
        jdbc.update("INSERT INTO user_accounts (id, member_id, username, password_hash, is_admin) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), member, user, hasher.hash(PASSWORD), admin);
    }

    private Cookie csrf() throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        return new Cookie("househub_csrf", r.getResponse().getCookie("househub_csrf").getValue());
    }

    private Cookie signIn(String user) throws Exception {
        Cookie csrf = csrf();
        MvcResult login = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .cookie(csrf).header("X-CSRF-Token", csrf.getValue())
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return new Cookie("househub_session", login.getResponse().getCookie("househub_session").getValue());
    }

    private String createCode(Cookie session) throws Exception {
        Cookie csrf = csrf();
        MvcResult r = mvc.perform(post("/api/v1/devices").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"name\":\"Hall display\",\"kind\":\"DISPLAY\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.code");
    }

    private MvcResult pair(String code) throws Exception {
        Cookie csrf = csrf();
        return mvc.perform(post("/api/v1/devices/pair").contentType("application/json")
                        .cookie(csrf).header("X-CSRF-Token", csrf.getValue())
                        .content("{\"code\":\"" + code + "\"}"))
                .andReturn();
    }

    @Test
    void anAnonymousCallCannotCreateACode() throws Exception {
        Cookie csrf = csrf();
        mvc.perform(post("/api/v1/devices").cookie(csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"name\":\"Hall display\",\"kind\":\"DISPLAY\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void aNonAdultAdminCannotIssueACode() throws Exception {
        seedHousehold("kim", false);
        Cookie session = signIn("kim");
        Cookie csrf = csrf();
        mvc.perform(post("/api/v1/devices").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"name\":\"Hall display\",\"kind\":\"DISPLAY\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
    }

    @Test
    void aNonAdultCannotListDevices() throws Exception {
        seedHousehold("ian", true);
        seedHousehold("kim", false);
        Cookie session = signIn("kim");
        mvc.perform(get("/api/v1/devices").cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
    }

    @Test
    void aCodePairsOnceAndTheTokenWorksUntilRevoked() throws Exception {
        seedHousehold("ian", true);
        Cookie session = signIn("ian");
        String code = createCode(session);

        MvcResult paired = pair(code);
        assertThat(paired.getResponse().getStatus()).isEqualTo(201);
        String deviceId = JsonPath.read(paired.getResponse().getContentAsString(), "$.deviceId");
        String token = JsonPath.read(paired.getResponse().getContentAsString(), "$.token");

        mvc.perform(get("/api/v1/devices/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("DISPLAY"));

        // Single use: the same code is refused.
        MvcResult again = pair(code);
        assertThat(again.getResponse().getStatus()).isEqualTo(400);

        Cookie csrf = csrf();
        mvc.perform(delete("/api/v1/devices/" + deviceId).cookie(session, csrf).header("X-CSRF-Token", csrf.getValue()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/devices/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aCodeStopsWorkingWhenItsAdminIsDeactivated() throws Exception {
        seedHousehold("ian", true);
        Cookie session = signIn("ian");
        String code = createCode(session);
        jdbc.update("UPDATE family_members SET active = false");
        MvcResult r = pair(code);
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void aCodeStopsWorkingWhenItsAdminIsDisabled() throws Exception {
        seedHousehold("ian", true);
        Cookie session = signIn("ian");
        String code = createCode(session);
        jdbc.update("UPDATE user_accounts SET enabled = false");
        assertThat(pair(code).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void aSignedInAdminCanReadTheirOwnAccount() throws Exception {
        // Guards the transaction on AuthService.currentAccount: a signed-in request must not fail.
        seedHousehold("ian", true);
        Cookie session = signIn("ian");
        mvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ian"));
    }

    @Test
    void aCodeStopsWorkingWhenItsAdminIsDemoted() throws Exception {
        seedHousehold("ian", true);
        Cookie session = signIn("ian");
        String code = createCode(session);
        jdbc.update("UPDATE user_accounts SET is_admin = false");
        assertThat(pair(code).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void aWrongCodeIsRefusedWithoutEchoingIt() throws Exception {
        MvcResult r = pair("ZZZZZ-ZZZZZ");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(r.getResponse().getContentAsString()).doesNotContain("ZZZZZ");
    }
}
