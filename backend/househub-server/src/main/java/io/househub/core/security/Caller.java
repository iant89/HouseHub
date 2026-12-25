package io.househub.core.security;

import java.util.UUID;

/** The adult who made a request, resolved by the auth module. Feature modules see only this type. */
public record Caller(UUID accountId, UUID memberId, boolean admin) {
}
