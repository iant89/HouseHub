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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Per-parent display PINs against PostgreSQL: each parent has their own PIN and lockout, a display unlocks with one
 * parent's PIN, and a display with no PIN set cannot change anything. Runs only when HOUSEHUB_TEST_DB_URL is set (CI).
 */
// A fresh context for each test: the per-address rate limits and lockout windows start empty in every test.
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "HOUSEHUB_TEST_DB_URL", matches = ".+")
class PinFlowTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String IAN_PIN = "4821";
    private static final String KIM_PIN = "1357";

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
        jdbc.update("DELETE FROM parent_pins");
        jdbc.update("DELETE FROM devices");
        jdbc.update("DELETE FROM device_pairing_codes");
        jdbc.update("DELETE FROM sessions");
        jdbc.update("DELETE FROM user_accounts");
        jdbc.update("DELETE FROM family_members");
        jdbc.update("DELETE FROM households");
    }

    /** One household with two adults: ian (admin) and kim (a regular adult). Returns the household id. */
    private UUID seedHousehold() {
        UUID household = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, ?, 'Europe/London')", household, "House");
        addAdult(household, "ian", true);
        addAdult(household, "kim", false);
        return household;
    }

    private void addAdult(UUID household, String user, boolean admin) {
        UUID member = UUID.randomUUID();
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'ADULT', '#2f6fd6')",
                member, household, user);
        jdbc.update("INSERT INTO user_accounts (id, member_id, username, password_hash, is_admin) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), member, user, hasher.hash(PASSWORD), admin);
    }

    private UUID memberIdOf(String user) {
        return jdbc.queryForObject("SELECT id FROM family_members WHERE display_name = ?", UUID.class, user);
    }

    private UUID householdId() {
        return jdbc.queryForObject("SELECT id FROM households LIMIT 1", UUID.class);
    }

    private Cookie csrf() throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        return new Cookie("househub_csrf", r.getResponse().getCookie("househub_csrf").getValue());
    }

    /** One request with a matching CSRF cookie and header, from a single token. */
    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder builder) throws Exception {
        Cookie csrf = csrf();
        return builder.cookie(csrf).header("X-CSRF-Token", csrf.getValue());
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
        MvcResult created = mvc.perform(withCsrf(post("/api/v1/devices")).cookie(session)
                        .contentType("application/json").content("{\"name\":\"Hall display\",\"kind\":\"DISPLAY\"}"))
                .andExpect(status().isCreated()).andReturn();
        String code = JsonPath.read(created.getResponse().getContentAsString(), "$.code");
        MvcResult paired = mvc.perform(withCsrf(post("/api/v1/devices/pair")).contentType("application/json")
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        return paired.getResponse().getContentAsString();
    }

    private ResultActions setPin(Cookie session, String password, String pin) throws Exception {
        return mvc.perform(withCsrf(put("/api/v1/me/display-pin")).cookie(session)
                .contentType("application/json")
                .content("{\"currentPassword\":\"" + password + "\",\"pin\":\"" + pin + "\"}"));
    }

    private ResultActions unlock(String deviceId, String token, UUID memberId, String pin) throws Exception {
        return mvc.perform(withCsrf(post("/api/v1/devices/" + deviceId + "/pin-unlock"))
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .content("{\"memberId\":\"" + memberId + "\",\"pin\":\"" + pin + "\"}"));
    }

    private DeviceService.DevicePrincipal principal(String deviceId) {
        return new DeviceService.DevicePrincipal(UUID.fromString(deviceId), householdId(), "DISPLAY");
    }

    @Test
    void settingAPinNeedsYourOwnPassword() throws Exception {
        seedHousehold();
        Cookie session = signIn("ian");
        setPin(session, "wrong password", IAN_PIN)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_INCORRECT"));
        setPin(session, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
    }

    @Test
    void anyAdultSetsTheirOwnPin() throws Exception {
        seedHousehold();
        Cookie session = signIn("kim");
        setPin(session, PASSWORD, KIM_PIN).andExpect(status().isNoContent());
    }

    @Test
    void eachParentUnlocksWithTheirOwnPinOnly() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        Cookie kim = signIn("kim");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        setPin(kim, PASSWORD, KIM_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");

        unlock(deviceId, token, memberIdOf("ian"), KIM_PIN).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PIN_INVALID"));
        unlock(deviceId, token, memberIdOf("kim"), KIM_PIN).andExpect(status().isOk());
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isTrue();
    }

    @Test
    void fiveWrongPinsLockOnlyThatParent() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        Cookie kim = signIn("kim");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        setPin(kim, PASSWORD, KIM_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");

        for (int i = 0; i < 5; i++) {
            unlock(deviceId, token, memberIdOf("ian"), "0000").andExpect(status().isUnauthorized());
        }
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN)
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("PIN_LOCKED"));
        unlock(deviceId, token, memberIdOf("kim"), KIM_PIN).andExpect(status().isOk());
    }

    @Test
    void aCorrectPinResetsThatParentsWrongPinCount() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        for (int i = 0; i < 3; i++) {
            unlock(deviceId, token, memberIdOf("ian"), "0000").andExpect(status().isUnauthorized());
        }
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk());
        for (int i = 0; i < 3; i++) {
            unlock(deviceId, token, memberIdOf("ian"), "0000").andExpect(status().isUnauthorized());
        }
    }

    @Test
    void fiveWrongCurrentPasswordsLockTheAccount() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        for (int i = 0; i < 5; i++) {
            setPin(ian, "wrong password", IAN_PIN)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("PASSWORD_INCORRECT"));
        }
        setPin(ian, PASSWORD, IAN_PIN)
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void noPinSetMeansADisplayCannotChangeAnything() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        assertThat(pins.mayEditTasks(principal(deviceId))).isFalse();
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isFalse();
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PIN_NOT_SET"));
    }

    @Test
    void aParentsUnlockOpensTasksAndEventsUntilItEnds() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        assertThat(pins.mayEditTasks(principal(deviceId))).isFalse();

        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").exists());
        assertThat(pins.mayEditTasks(principal(deviceId))).isTrue();
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isTrue();

        mvc.perform(withCsrf(delete("/api/v1/devices/" + deviceId + "/pin-unlock")).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(pins.mayEditTasks(principal(deviceId))).isFalse();
    }

    @Test
    void endingAnUnlockForAnotherDeviceIsNotFoundAndNeedsADeviceToken() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String token = JsonPath.read(paired, "$.token");
        mvc.perform(withCsrf(delete("/api/v1/devices/" + UUID.randomUUID() + "/pin-unlock"))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mvc.perform(withCsrf(delete("/api/v1/devices/" + UUID.randomUUID() + "/pin-unlock")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changingYourPinEndsOnlyYourUnlocks() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        Cookie kim = signIn("kim");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        setPin(kim, PASSWORD, KIM_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, memberIdOf("kim"), KIM_PIN).andExpect(status().isOk());
        setPin(ian, PASSWORD, "2468").andExpect(status().isNoContent());
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isTrue();
    }

    @Test
    void anEndedUnlockDoesNotCountAndIsPurgedOnTheNextUnlock() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk());
        jdbc.update("UPDATE pin_unlocks SET expires_at = now() - interval '1 minute'");
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isFalse();
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk());
        Integer rows = jdbc.queryForObject("SELECT count(*) FROM pin_unlocks WHERE device_id = ?", Integer.class,
                UUID.fromString(deviceId));
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void removingYourPinEndsYourUnlockAndAnInactiveParentCannotUnlock() throws Exception {
        UUID household = seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk());
        mvc.perform(withCsrf(delete("/api/v1/me/display-pin")).cookie(ian)
                        .contentType("application/json").content("{\"currentPassword\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isNoContent());
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isFalse();

        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        jdbc.update("UPDATE family_members SET active = false WHERE display_name = 'ian'");
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isConflict());
        assertThat(household).isNotNull();
    }

    @Test
    void deactivatingAParentEndsTheirOpenUnlockAtOnce() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk());
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isTrue();
        jdbc.update("UPDATE family_members SET active = false WHERE display_name = 'ian'");
        assertThat(pins.mayEditEventsAndMembers(principal(deviceId))).isFalse();
        Integer rows = jdbc.queryForObject("SELECT count(*) FROM pin_unlocks", Integer.class);
        assertThat(rows).isEqualTo(0);
    }

    @Test
    void aDisplayListsTheHouseholdForTheChooserWithoutAccountData() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        String paired = pairDisplay(ian);
        String token = JsonPath.read(paired, "$.token");
        mvc.perform(get("/api/v1/devices/me/members").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].displayName").exists())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$[0].username").doesNotExist());
    }

    @Test
    void theMembersListNeedsAValidDisplayToken() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        MvcResult paired = mvc.perform(withCsrf(post("/api/v1/devices")).cookie(ian)
                        .contentType("application/json").content("{\"name\":\"Hall display\",\"kind\":\"DISPLAY\"}"))
                .andExpect(status().isCreated()).andReturn();
        String code = JsonPath.read(paired.getResponse().getContentAsString(), "$.code");
        MvcResult connected = mvc.perform(withCsrf(post("/api/v1/devices/pair")).contentType("application/json")
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        String deviceId = JsonPath.read(connected.getResponse().getContentAsString(), "$.deviceId");
        String token = JsonPath.read(connected.getResponse().getContentAsString(), "$.token");

        mvc.perform(get("/api/v1/devices/me/members")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/devices/me/members").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/devices/me/members").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(withCsrf(delete("/api/v1/devices/" + deviceId)).cookie(ian))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/devices/me/members").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disablingOrDeactivatingAParentStopsTaskEditsToo() throws Exception {
        seedHousehold();
        Cookie ian = signIn("ian");
        setPin(ian, PASSWORD, IAN_PIN).andExpect(status().isNoContent());
        String paired = pairDisplay(ian);
        String deviceId = JsonPath.read(paired, "$.deviceId");
        String token = JsonPath.read(paired, "$.token");
        unlock(deviceId, token, memberIdOf("ian"), IAN_PIN).andExpect(status().isOk());
        assertThat(pins.mayEditTasks(principal(deviceId))).isTrue();

        jdbc.update("UPDATE user_accounts SET enabled = false WHERE username = 'ian'");
        assertThat(pins.mayEditTasks(principal(deviceId))).isFalse();
        Integer rows = jdbc.queryForObject("SELECT count(*) FROM pin_unlocks", Integer.class);
        assertThat(rows).isEqualTo(0);
    }
}
