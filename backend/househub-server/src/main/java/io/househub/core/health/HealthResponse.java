package io.househub.core.health;

/**
 * Body of GET /api/v1/health. Contains no household data.
 */
public record HealthResponse(String status, String version) {
}
