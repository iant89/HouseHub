package io.househub.household.service;

import io.househub.core.security.Caller;
import io.househub.household.error.MemberInvalidException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Family members in the caller's household (API.md section 3.1). This slice adds children's
 * profiles only: a child has no login (ADR-008). Adding adults comes with account creation.
 */
@Service
public class MemberService {

    private static final Pattern COLOUR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    public record Member(UUID id, String displayName, String kind, String colour, boolean active) {
    }

    public record NewChild(String displayName, String colour) {
    }

    private final JdbcTemplate jdbc;

    public MemberService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Member> list(Caller caller) {
        UUID household = householdOf(caller);
        return jdbc.query(
                "SELECT id, display_name, kind, colour, active FROM family_members WHERE household_id = ? ORDER BY created_at, id",
                (rs, n) -> new Member(rs.getObject("id", UUID.class), rs.getString("display_name"),
                        rs.getString("kind"), rs.getString("colour"), rs.getBoolean("active")),
                household);
    }

    /** Only adults add members (decision 2026-12-24, ADR-008). */
    @Transactional
    public Member addChild(Caller caller, NewChild request) {
        if (request.displayName() == null || request.displayName().isBlank() || request.displayName().length() > 60) {
            throw new MemberInvalidException("displayName must be 1 to 60 characters");
        }
        if (request.displayName() != null && request.displayName().chars().anyMatch(Character::isISOControl)) {
            throw new MemberInvalidException("displayName must not contain control characters");
        }
        if (request.colour() == null || !COLOUR.matcher(request.colour()).matches()) {
            throw new MemberInvalidException("colour must be a hex colour such as #2f6fd6");
        }
        UUID household = householdOf(caller);
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'CHILD', ?)",
                id, household, request.displayName().trim(), request.colour());
        return new Member(id, request.displayName().trim(), "CHILD", request.colour(), true);
    }

    private UUID householdOf(Caller caller) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT household_id FROM family_members WHERE id = ?", caller.memberId());
        if (rows.isEmpty()) {
            throw new IllegalStateException("Caller's member is missing");
        }
        return (UUID) rows.get(0).get("household_id");
    }
}
