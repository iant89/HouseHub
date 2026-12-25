package io.househub.auth.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_accounts")
public class UserAccount {

    @Id
    private UUID id;

    @Column(name = "member_id", nullable = false, updatable = false)
    private UUID memberId;

    @Column(nullable = false)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "is_admin", nullable = false)
    private boolean admin;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "failed_logins", nullable = false)
    private int failedLogins;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Version
    @Column(nullable = false)
    private int version;

    protected UserAccount() {
        // for JPA
    }

    public UserAccount(UUID id, UUID memberId, String username, String passwordHash, boolean admin) {
        this.id = id;
        this.memberId = memberId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.admin = admin;
        this.enabled = true;
    }

    public UUID getId() { return id; }
    public UUID getMemberId() { return memberId; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isAdmin() { return admin; }
    public boolean isEnabled() { return enabled; }
    public int getFailedLogins() { return failedLogins; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getLastLoginAt() { return lastLoginAt; }

    public void recordFailure(Instant now, int maxFailedLogins, int lockoutMinutes) {
        failedLogins++;
        if (failedLogins >= maxFailedLogins) {
            lockedUntil = now.plusSeconds(lockoutMinutes * 60L);
            failedLogins = 0;
        }
    }

    public void recordSuccess(Instant now) {
        failedLogins = 0;
        lockedUntil = null;
        lastLoginAt = now;
    }

    public boolean isLockedAt(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }
}
