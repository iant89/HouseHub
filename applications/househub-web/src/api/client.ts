/** Problem body from the server (RFC 9457 with a `code`). Never includes submitted values. */
export interface ProblemBody {
  readonly code: string;
  readonly detail?: string;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly retryAfterSeconds: number | null;

  constructor(status: number, code: string, retryAfterSeconds: number | null) {
    super(`Request failed (${status}, ${code})`);
    this.status = status;
    this.code = code;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

const UNSAFE = new Set(["POST", "PUT", "PATCH", "DELETE"]);

/** Reads the CSRF cookie the server sets on GET /api/v1/auth/csrf. */
export function csrfCookie(): string | null {
  const match = document.cookie.match(/(?:^|;\s*)househub_csrf=([^;]+)/);
  return match?.[1] ? decodeURIComponent(match[1]) : null;
}

/**
 * Calls the API with JSON. Unsafe methods send the CSRF token from the cookie in X-CSRF-Token,
 * fetching it first when missing. Throws ApiError with the server's code.
 */
export async function apiCall<T>(
  method: string,
  path: string,
  options: { body?: unknown; bearer?: string | null; fetchImpl?: typeof fetch } = {},
): Promise<T> {
  const fetchImpl = options.fetchImpl ?? fetch;
  const headers: Record<string, string> = { Accept: "application/json" };
  if (options.body !== undefined) headers["Content-Type"] = "application/json";
  if (options.bearer) headers["Authorization"] = `Bearer ${options.bearer}`;
  if (UNSAFE.has(method)) {
    let token = csrfCookie();
    if (!token) {
      await fetchImpl("/api/v1/auth/csrf", { credentials: "same-origin" });
      token = csrfCookie();
    }
    if (token) headers["X-CSRF-Token"] = token;
  }
  const init: RequestInit = { method, credentials: "same-origin", headers };
  if (options.body !== undefined) init.body = JSON.stringify(options.body);
  const response = await fetchImpl(`/api/v1${path}`, init);
  if (response.status === 204) return undefined as T;
  if (!response.ok) {
    let code = "UNKNOWN";
    try {
      const problem = (await response.json()) as ProblemBody;
      if (typeof problem.code === "string") code = problem.code;
    } catch {
      // Not a problem body; keep UNKNOWN.
    }
    const retry = Number(response.headers.get("Retry-After"));
    throw new ApiError(response.status, code, Number.isFinite(retry) && retry > 0 ? retry : null);
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}
