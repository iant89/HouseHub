package io.househub.devices.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.househub.auth.PasswordHasher;
import io.househub.devices.DeviceService;
import io.househub.devices.PinService;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Display PIN against PostgreSQL: any adult with their current password, unlock and lockout, and unlocks ending
 * when the PIN changes. Runs only when HOUSEHUB_TEST_DB_URL is set (CI).
 */
// The context is discarded after this class, so later classes start with a fresh rate limiter.
// Keep this class under the per-address limits (20 unlocks, 20 PIN changes per 10 minutes) when adding tests.
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "HOUSEHUB_TEST_DB_URL", matches = ".+")
class PinFlowTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String PIN = "4821";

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

    @Autowired
    private PinService pins;

    @BeforeEach
    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM pin_unlocks");
        jdbc.update("DELETE FROM display_pin");
        jdbc.update("DELETE FROM devices");
        jdbc.update("DELETE FROM device_pairing_codes");
        jdbc.update("DELETE FROM sessions");
        jdbc.update("DELETE FROM user_accounts");
        jdbc.update("DELETE FROM family_members");
        jdbc.update("DELETE FROM households");
    }

    private UUID seedAdmin(String user, boolean admin) {
        UUID household = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, ?, 'Europe/London')", household, user + " house");
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'ADULT', '#2f6fd6')",
                member, household, user);
        jdbc.update("INSERT INTO user_accounts (id, member_id, username, password_hash, is_admin) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), member, user, hasher.hash(PASSWORD), admin);
        return household;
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

    private String pairDisplay(Cookie session) throws Exception {
        Cookie csrf = csrf();
        MvcResult created = mvc.perform(post("/api/v1/devices").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json").content("{\"name\":\"Hall display\",\"kind\":\"DISPLAY\"}"))
                .andExpect(status().isCreated()).andReturn();
        String code = JsonPath.read(created.getResponse().getContentAsString(), "$.code");
        Cookie csrf2 = csrf();
        MvcResult paired = mvc.perform(post("/api/v1/devices/pair").contentType("application/json")
                        .cookie(csrf2).header("X-CSRF-Token", csrf2.getValue())
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return paired.getResponse().getContentAsString();
    }

    /** Adds a matching CSRF cookie and header to one request, from a single token. */
    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder withCsrf(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder) throws Exception {
        Cookie csrf = csrf();
        return builder.cookie(csrf).header("X-CSRF-Token", csrf.getValue());
    }

    private org.springframework.test.web.servlet.ResultActions unlock(String deviceId, String token, String pin) throws Exception {
        return mvc.perform(withCsrf(post("/api/v1/devices/" + deviceId + "/pin-unlock"))
                .header("Authorization", "Bearer " + token)
                .contentType("application/json").content("{\"pin\":\"" + pin + "\"}"));
    }

    private DeviceService.DevicePrincipal principal(String deviceId, UUID household) {
        return new DeviceService.DevicePrincipal(UUID.fromString(deviceId), household, "DISPLAY");
    }

    private void setPin(Cookie session, String password, String pin) throws Exception {
        Cookie csrf = csrf();
        mvc.perform(put("/api/v1/household/display-pin").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"currentPassword\":\"" + password + "\",\"pin\":\"" + pin + "\"}"));
    }

    @Test
    void settingThePinNeedsTheCurrentPassword() throws Exception {
        seedAdmin("ian", true);
        Cookie session = signIn("ian");
        Cookie csrf = csrf();
        mvc.perform(put("/api/v1/household/display-pin").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"currentPassword\":\"wrong password\",\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_INCORRECT"));
        Cookie csrf2 = csrf();
        mvc.perform(put("/api/v1/household/display-pin").cookie(session, csrf2).header("X-CSRF-Token", csrf2.getValue())
                        .contentType("application/json")
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void anyAdultCanSetThePinWithTheirOwnPassword() throws Exception {
        seedAdmin("ian", true);
        seedAdmin("kim", false);
        Cookie session = signIn("kim");
        Cookie csrf = csrf();
        mvc.perform(put("/api/v1/household/display-pin").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json")
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void fiveWrongCurrentPasswordsLockTheAccount() throws Exception {
        seedAdmin("ian", true);
        Cookie session = signIn("ian");
        for (int i = 0; i < 5; i++) {
            mvc.perform(withCsrf(put("/api/v1/household/display-pin").cookie(session))
                            .contentType("application/json")
                            .content("{\"currentPassword\":\"wrong password\",\"pin\":\"" + PIN + "\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("PASSWORD_INCORRECT"));
        }
        mvc.perform(withCsrf(put("/api/v1/household/display-pin").cookie(session))
                        .contentType("application/json")
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void aCorrectPinResetsTheWrongPinCount() throws Exception {
        seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        for (int i = 0; i < 3; i++) {
            unlock(deviceId, token, "0000").andExpect(status().isUnauthorized());
        }
        unlock(deviceId, token, PIN).andExpect(status().isOk());
        for (int i = 0; i < 3; i++) {
            unlock(deviceId, token, "0000").andExpect(status().isUnauthorized());
        }
    }

    @Test
    void tasksNeedNoUnlockUntilAPinIsSetAndEventsAlwaysDo() throws Exception {
        UUID household = seedAdmin("ian", true);
        Cookie session = signIn("ian");
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        DeviceService.DevicePrincipal device = principal(deviceId, household);
        assertThat(pins.mayEditTasks(device)).isFalse();
        assertThat(pins.mayEditEventsAndMembers(device)).isFalse();

        setPin(session, PASSWORD, PIN);
        assertThat(pins.mayEditTasks(device)).isFalse();
        unlock(deviceId, token, PIN).andExpect(status().isOk());
        assertThat(pins.mayEditTasks(device)).isTrue();
        assertThat(pins.mayEditEventsAndMembers(device)).isTrue();
    }

    @Test
    void endingTheUnlockClosesTheParentVersionAtOnce() throws Exception {
        UUID household = seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, PIN).andExpect(status().isOk());
        mvc.perform(withCsrf(delete("/api/v1/devices/" + deviceId + "/pin-unlock")).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId, household))).isFalse();
        assertThat(pins.mayEditTasks(principal(deviceId, household))).isFalse();
    }

    @Test
    void noPinSetMeansADisplayCannotChangeTasks() throws Exception {
        UUID household = seedAdmin("ian", true);
        Cookie session = signIn("ian");
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        assertThat(pins.mayEditTasks(principal(deviceId, household))).isFalse();
    }

    @Test
    void anEndedUnlockDoesNotCountAndIsPurgedOnTheNextUnlock() throws Exception {
        UUID household = seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, PIN).andExpect(status().isOk());
        jdbc.update("UPDATE pin_unlocks SET expires_at = now() - interval '1 minute'");
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId, household))).isFalse();
        unlock(deviceId, token, PIN).andExpect(status().isOk());
        Integer rows = jdbc.queryForObject("SELECT count(*) FROM pin_unlocks WHERE device_id = ?", Integer.class,
                UUID.fromString(deviceId));
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void aDisplayUnlocksWithThePinAndFiveWrongPinsLockIt() throws Exception {
        UUID household = seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");

        for (int i = 0; i < 5; i++) {
            mvc.perform(withCsrf(post("/api/v1/devices/" + deviceId + "/pin-unlock")).header("Authorization", "Bearer " + token)
                            .contentType("application/json").content("{\"pin\":\"0000\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("PIN_INVALID"));
        }
        mvc.perform(withCsrf(post("/api/v1/devices/" + deviceId + "/pin-unlock")).header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("PIN_LOCKED"));
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId, household))).isFalse();
    }

    @Test
    void aCorrectPinUnlocksTheDisplayAndChangingThePinEndsTheUnlock() throws Exception {
        UUID household = seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");

        mvc.perform(withCsrf(post("/api/v1/devices/" + deviceId + "/pin-unlock")).header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").exists());
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId, household))).isTrue();

        setPin(session, PASSWORD, "1357");
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId, household))).isFalse();
    }

    @Test
    void unlockingAnotherDeviceIsNotFound() throws Exception {
        seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        String paired = pairDisplay(session);
        String token = JsonPath.read(paired, "$.token");
        mvc.perform(withCsrf(post("/api/v1/devices/" + UUID.randomUUID() + "/pin-unlock")).header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unlockWithNoPinSetIsAConflict() throws Exception {
        seedAdmin("ian", true);
        Cookie session = signIn("ian");
        String paired = pairDisplay(session);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        mvc.perform(withCsrf(post("/api/v1/devices/" + deviceId + "/pin-unlock")).header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"pin\":\"" + PIN + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PIN_NOT_SET"));
    }

    @Test
    void removingThePinNeedsTheCurrentPassword() throws Exception {
        seedAdmin("ian", true);
        Cookie session = signIn("ian");
        setPin(session, PASSWORD, PIN);
        Cookie csrf = csrf();
        mvc.perform(delete("/api/v1/household/display-pin").cookie(session, csrf).header("X-CSRF-Token", csrf.getValue())
                        .contentType("application/json").content("{\"currentPassword\":\"nope\"}"))
                .andExpect(status().isForbidden());
    }
}
