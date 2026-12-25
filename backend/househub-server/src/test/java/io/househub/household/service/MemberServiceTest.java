package io.househub.household.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import io.househub.core.security.Caller;
import io.househub.household.error.MemberInvalidException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class MemberServiceTest {

    private final MemberService service = new MemberService(mock(JdbcTemplate.class));
    private final Caller caller = new Caller(UUID.randomUUID(), UUID.randomUUID(), true);

    @Test
    void rejectsABlankName() {
        assertThatThrownBy(() -> service.addChild(caller, new MemberService.NewChild("  ", "#2f6fd6")))
                .isInstanceOf(MemberInvalidException.class);
    }

    @Test
    void rejectsANonHexColour() {
        assertThatThrownBy(() -> service.addChild(caller, new MemberService.NewChild("Sam", "blue")))
                .isInstanceOf(MemberInvalidException.class);
    }
}
