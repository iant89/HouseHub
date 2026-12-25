package io.househub.auth.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sessions")
public class AuthSession {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "token_hash", nullable = false, updatable = false)
    private byte[] tokenHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "user_agent")
    private String userAgent;

    protected AuthSession() {
        // for JPA
    }

    public AuthSession(UUID id, UUID accountId, byte[] tokenHash, Instant now, Instant expiresAt, String userAgent) {
        this.id = id;
        this.accountId = accountId;
        this.tokenHash = tokenHash;
        this.createdAt = now;
        this.lastSeenAt = now;
        this.expiresAt = expiresAt;
        this.userAgent = userAgent;
    }

    public UUID getId() { return id; }
    public UUID getAccountId() { return accountId; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }

    /** Sliding idle timeout: each use moves the expiry forward. */
    public void touch(Instant now, Instant newExpiry, Instant absoluteExpiry) {
        lastSeenAt = now;
        expiresAt = newExpiry.isAfter(absoluteExpiry) ? absoluteExpiry : newExpiry;
    }

    /** The absolute cap: the session ends at this time even while in use. */
    public Instant getCreatedAt() { return createdAt; }

    public void revoke(Instant now) {
        revokedAt = now;
    }

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }
}
