package io.househub.household;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class HouseholdServiceTest {

    @Test
    void activeMemberIsActive() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), any(Class.class), any())).thenReturn(List.of(Boolean.TRUE));
        assertThat(new HouseholdService(jdbc).isMemberActive(UUID.randomUUID())).isTrue();
    }

    @Test
    void inactiveMemberIsNotActive() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), any(Class.class), any())).thenReturn(List.of(Boolean.FALSE));
        assertThat(new HouseholdService(jdbc).isMemberActive(UUID.randomUUID())).isFalse();
    }

    @Test
    void unknownMemberIsNotActiveAndDoesNotThrow() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), any(Class.class), any())).thenReturn(List.of());
        assertThat(new HouseholdService(jdbc).isMemberActive(UUID.randomUUID())).isFalse();
    }
}
