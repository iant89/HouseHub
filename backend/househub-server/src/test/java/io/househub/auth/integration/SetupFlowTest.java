package io.househub.auth.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.househub.auth.setup.SetupCodeService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

/** First-admin setup against PostgreSQL. Runs only when HOUSEHUB_TEST_DB_URL is set (CI). */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "HOUSEHUB_TEST_DB_URL", matches = ".+")
class SetupFlowTest {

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
    private SetupCodeService codes;

    @BeforeEach
    void noAdmins() {
        jdbc.update("DELETE FROM sessions");
        jdbc.update("DELETE FROM user_accounts");
        jdbc.update("DELETE FROM family_members");
        jdbc.update("DELETE FROM households");
    }

    private static final String BODY = """
            {"setupCode":"%s","householdName":"Test house","timeZone":"Europe/London",
             "displayName":"Ian","username":"ian","password":"a long passphrase"}""";

    private Cookie csrf() throws Exception {
        MvcResult r = mvc.perform(get("/api/v1/auth/csrf")).andReturn();
        return new Cookie("househub_csrf", r.getResponse().getCookie("househub_csrf").getValue());
    }

    @Test
    void theCodeCreatesTheFirstAdminOnce() throws Exception {
        String code = codes.open();
        Cookie csrf = csrf();
        mvc.perform(post("/api/v1/setup/admin").contentType("application/json")
                        .cookie(csrf).header("X-CSRF-Token", csrf.getValue()).content(BODY.formatted(code)))
                .andExpect(status().isCreated());
        Integer admins = jdbc.queryForObject("select count(*) from user_accounts where is_admin", Integer.class);
        org.assertj.core.api.Assertions.assertThat(admins).isEqualTo(1);

        mvc.perform(post("/api/v1/setup/admin").contentType("application/json")
                        .cookie(csrf).header("X-CSRF-Token", csrf.getValue()).content(BODY.formatted(code)))
                .andExpect(status().isNotFound());
    }

    @Test
    void aWrongCodeIsRefused() throws Exception {
        codes.open();
        Cookie csrf = csrf();
        mvc.perform(post("/api/v1/setup/admin").contentType("application/json")
                        .cookie(csrf).header("X-CSRF-Token", csrf.getValue()).content(BODY.formatted("WRONG-WRONG")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SETUP_CODE_INVALID"));
    }
}
