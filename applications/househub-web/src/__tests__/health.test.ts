import { describe, expect, it, vi } from "vitest";
import { fetchHealth } from "../api/health";

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

describe("fetchHealth", () => {
  it("returns the health body when the server is up", async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ status: "UP", version: "0.1.0" }));
    await expect(fetchHealth(fetchMock)).resolves.toEqual({ status: "UP", version: "0.1.0" });
    expect(fetchMock).toHaveBeenCalledWith("/api/v1/health", expect.anything());
  });

  it("throws on a non-2xx status", async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({}, 503));
    await expect(fetchHealth(fetchMock)).rejects.toThrow("status 503");
  });

  it("throws when the body has the wrong shape", async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ ok: true }));
    await expect(fetchHealth(fetchMock)).rejects.toThrow("unexpected body");
  });
});
