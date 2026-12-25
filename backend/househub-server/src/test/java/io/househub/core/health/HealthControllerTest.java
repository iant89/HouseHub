package io.househub.core.health;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HealthControllerTest {

    @Test
    void reportsUpAndConfiguredVersion() {
        HealthController controller = new HealthController("9.9.9");
        assertThat(controller.health()).isEqualTo(new HealthResponse("UP", "9.9.9"));
    }
}
