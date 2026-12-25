export interface HealthResponse {
  readonly status: string;
  readonly version: string;
}

/** Reads GET /api/v1/health. Throws on a non-2xx response or a malformed body. */
export async function fetchHealth(fetchImpl: typeof fetch = fetch): Promise<HealthResponse> {
  const response = await fetchImpl("/api/v1/health", { headers: { Accept: "application/json" } });
  if (!response.ok) {
    throw new Error(`Health check failed with status ${response.status}`);
  }
  const body: unknown = await response.json();
  if (!isHealthResponse(body)) {
    throw new Error("Health check returned an unexpected body");
  }
  return body;
}

function isHealthResponse(value: unknown): value is HealthResponse {
  if (typeof value !== "object" || value === null) return false;
  const record = value as Record<string, unknown>;
  return typeof record["status"] === "string" && typeof record["version"] === "string";
}
