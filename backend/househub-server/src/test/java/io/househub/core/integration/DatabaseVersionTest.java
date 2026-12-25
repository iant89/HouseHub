package io.househub.core.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

/**
 * Checks the database that CI and developers run against. The workflow sets HOUSEHUB_TEST_DB_URL
 * to a PostgreSQL 19 service. Without it, the test is skipped, so a plain `mvn test` still works.
 * This test checks the server version
 * directly (PostgreSQL 19 is the target, ADR-019 and O-2).
 */
class DatabaseVersionTest {

    @Test
    void connectsToPostgresql19() throws Exception {
        String url = System.getenv("HOUSEHUB_TEST_DB_URL");
        assumeTrue(url != null && !url.isBlank(), "HOUSEHUB_TEST_DB_URL not set; skipping");

        try (Connection connection = DriverManager.getConnection(
                url,
                System.getenv().getOrDefault("HOUSEHUB_TEST_DB_USER", "househub"),
                System.getenv().getOrDefault("HOUSEHUB_TEST_DB_PASSWORD", ""));
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SHOW server_version_num")) {
            assertThat(rs.next()).isTrue();
            int versionNum = Integer.parseInt(rs.getString(1));
            // PostgreSQL 19.x reports 190000..199999. Accept a newer major only deliberately.
            assertThat(versionNum).isBetween(190000, 199999);
        }
    }
}
