package io.househub.household;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public household API for other modules (MODULES.md: other modules never query household tables).
 * Auth calls this for member state and first-admin setup, instead of reading family_members itself.
 */
@Service
public class HouseholdService {

    private final JdbcTemplate jdbc;

    public HouseholdService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** True if the member exists and is active. Unknown members are not active. */
    @Transactional(readOnly = true)
    public boolean isMemberActive(UUID memberId) {
        // queryForList, not queryForObject: an unknown member must return false, not throw.
        java.util.List<Boolean> rows = jdbc.queryForList(
                "SELECT active FROM family_members WHERE id = ?", Boolean.class, memberId);
        return !rows.isEmpty() && Boolean.TRUE.equals(rows.get(0));
    }

    /** Creates the household and its first adult member. Returns the member id. */
    @Transactional
    public UUID createHouseholdWithFirstAdult(String householdName, String timeZone, String displayName) {
        UUID household = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, ?, ?)", household, householdName, timeZone);
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'ADULT', '#2f6fd6')",
                member, household, displayName);
        return member;
    }

    /** The household's members for a display chooser: names, kinds and colours. No account data. */
    @Transactional(readOnly = true)
    public java.util.List<MemberSummary> membersOf(UUID householdId) {
        return jdbc.query("SELECT id, display_name, kind, colour FROM family_members"
                        + " WHERE household_id = ? AND active ORDER BY kind, display_name",
                (rs, n) -> new MemberSummary(rs.getObject("id", UUID.class), rs.getString("display_name"),
                        rs.getString("kind"), rs.getString("colour")),
                householdId);
    }

    public record MemberSummary(UUID id, String displayName, String kind, String colour) {
    }

    /** The household that a member belongs to, or empty if the member does not exist. */
    @Transactional(readOnly = true)
    public java.util.Optional<UUID> householdOfMember(UUID memberId) {
        java.util.List<UUID> rows = jdbc.queryForList(
                "SELECT household_id FROM family_members WHERE id = ?", UUID.class, memberId);
        return rows.stream().findFirst();
    }
}
