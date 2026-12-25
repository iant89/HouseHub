package io.househub.auth.setup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.househub.auth.PasswordHasher;
import io.househub.auth.error.SetupInvalidException;
import io.househub.auth.persistence.UserAccountRepository;
import io.househub.household.HouseholdService;
import java.time.Clock;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class SetupServiceTest {

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final SetupCodeService codes = new SetupCodeService(Clock.fixed(java.time.Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC));
    private final SetupService service = new SetupService(accounts, codes, new PasswordHasher(), mock(JdbcTemplate.class), mock(HouseholdService.class));

    private static SetupController.AdminSetupRequest request(String zone, String code) {
        return new SetupController.AdminSetupRequest(code, "House", zone, "Ian", "ian", "a long passphrase");
    }

    @Test
    void aBadTimeZoneIsRefusedAndDoesNotUseTheCode() {
        String code = codes.open();
        when(accounts.existsByAdminTrue()).thenReturn(false);

        assertThatThrownBy(() -> service.createFirstAdmin(request("Europe/Lodnon", code)))
                .isInstanceOf(SetupInvalidException.class);
        assertThat(codes.isOpen()).isTrue();
    }
}
