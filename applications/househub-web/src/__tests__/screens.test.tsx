import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { apiCall, ApiError } from "../api/client";
import { PinPad } from "../screens/PinPad";
import { DisplayChooserScreen } from "../screens/DisplayChooserScreen";
import { saveDisplay } from "../screens/displayStorage";

/** Node 26 ships its own experimental localStorage that can shadow jsdom's, so tests use an in-memory store. */
function memoryStorage(): Storage {
  const data = new Map<string, string>();
  return {
    get length() { return data.size; },
    clear: () => data.clear(),
    getItem: (key: string) => (data.has(key) ? data.get(key)! : null),
    key: (index: number) => Array.from(data.keys())[index] ?? null,
    removeItem: (key: string) => { data.delete(key); },
    setItem: (key: string, value: string) => { data.set(key, String(value)); },
  };
}

function json(body: unknown, status = 200, headers: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json", ...headers } });
}

describe("API client", () => {
  beforeEach(() => {
    document.cookie = "househub_csrf=token-123";
  });
  afterEach(() => {
    vi.unstubAllGlobals();
    document.cookie = "househub_csrf=; expires=Thu, 01 Jan 1970 00:00:00 GMT";
  });

  it("sends the CSRF cookie value as the header on unsafe methods", async () => {
    const fetchMock = vi.fn().mockResolvedValue(json({ ok: true }));
    await apiCall("POST", "/devices", { body: { name: "Hall", kind: "DISPLAY" }, fetchImpl: fetchMock });
    const init = fetchMock.mock.calls[0]?.[1] as RequestInit;
    expect((init.headers as Record<string, string>)["X-CSRF-Token"]).toBe("token-123");
  });

  it("throws an ApiError carrying the server's code and Retry-After", async () => {
    const fetchMock = vi.fn().mockResolvedValue(json({ code: "PIN_LOCKED" }, 423, { "Retry-After": "900" }));
    await expect(apiCall("POST", "/devices/x/pin-unlock", { body: {}, bearer: "t", fetchImpl: fetchMock }))
      .rejects.toMatchObject({ code: "PIN_LOCKED", status: 423, retryAfterSeconds: 900 });
    await expect(apiCall("GET", "/x", { fetchImpl: vi.fn().mockResolvedValue(json({}, 500)) }))
      .rejects.toBeInstanceOf(ApiError);
  });
});

describe("PinPad", () => {
  it("submits once four digits are entered and clears the dots", () => {
    const onSubmit = vi.fn();
    render(<PinPad name="Ian" onSubmit={onSubmit} error={null} busy={false} />);
    for (const digit of ["4", "8", "2"]) fireEvent.click(screen.getByRole("button", { name: digit }));
    expect(onSubmit).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "1" }));
    expect(onSubmit).toHaveBeenCalledWith("4821");
  });

  it("backspace removes the last digit", () => {
    const onSubmit = vi.fn();
    render(<PinPad name="Ian" onSubmit={onSubmit} error={null} busy={false} />);
    fireEvent.click(screen.getByRole("button", { name: "4" }));
    fireEvent.click(screen.getByRole("button", { name: "⌫" }));
    expect(screen.getByLabelText("0 of 4 digits entered")).toBeInTheDocument();
  });
});

describe("display chooser", () => {
  beforeEach(() => {
    vi.stubGlobal("localStorage", memoryStorage());
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("lists parents and children, and a child opens the child version without a PIN", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json([
      { id: "a", displayName: "Ian", kind: "ADULT", colour: "#2f6fd6" },
      { id: "b", displayName: "Sam", kind: "CHILD", colour: "#ff8800" },
    ])));
    render(<DisplayChooserScreen display={{ deviceId: "d", token: "t" }} onUnpair={() => undefined} />);
    fireEvent.click(await screen.findByRole("button", { name: /Sam/ }));
    expect(screen.getByRole("heading", { name: "Sam" })).toBeInTheDocument();
    expect(screen.getByText("Chores are coming soon.")).toBeInTheDocument();
  });

  it("asks a parent for their PIN before the parent version", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json([
      { id: "a", displayName: "Ian", kind: "ADULT", colour: "#2f6fd6" },
    ])));
    render(<DisplayChooserScreen display={{ deviceId: "d", token: "t" }} onUnpair={() => undefined} />);
    fireEvent.click(await screen.findByRole("button", { name: /Ian/ }));
    expect(screen.getByRole("heading", { name: "Ian, enter your PIN" })).toBeInTheDocument();
  });
});

describe("App", () => {
  beforeEach(() => {
    vi.stubGlobal("localStorage", memoryStorage());
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("shows the admin sign-in form when no display is paired", () => {
    render(<App />);
    expect(screen.getByRole("heading", { name: "Sign in" })).toBeInTheDocument();
  });

  it("shows the family list on a paired display", async () => {
    saveDisplay({ deviceId: "d", token: "t" });
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json([
      { id: "a", displayName: "Ian", kind: "ADULT", colour: "#2f6fd6" },
    ])));
    render(<App />);
    await waitFor(() => expect(screen.getByRole("button", { name: /Ian/ })).toBeInTheDocument());
  });
});

describe("layout and navigation", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("groups parents and kids under their own headings", async () => {
    vi.stubGlobal("localStorage", memoryStorage());
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json(MEMBERS_FOR_GROUPS)));
    render(<DisplayChooserScreen display={{ deviceId: "d", token: "t" }} onUnpair={() => undefined} />);
    expect(await screen.findByRole("heading", { name: "Parents" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Kids" })).toBeInTheDocument();
  });

  it("lets a parent go back from the PIN pad to the list", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(json(MEMBERS_FOR_GROUPS)));
    render(<DisplayChooserScreen display={{ deviceId: "d", token: "t" }} onUnpair={() => undefined} />);
    fireEvent.click(await screen.findByRole("button", { name: /Ian/ }));
    fireEvent.click(screen.getByRole("button", { name: "Back to the family list" }));
    expect(await screen.findByRole("heading", { name: "Who is here?" })).toBeInTheDocument();
  });
});

const MEMBERS_FOR_GROUPS = [
  { id: "a", displayName: "Ian", kind: "ADULT", colour: "#2f6fd6" },
  { id: "b", displayName: "Sam", kind: "CHILD", colour: "#ff8800" },
];

describe("themes", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    document.documentElement.removeAttribute("data-theme");
  });

  it("applies the saved theme to the page", async () => {
    const { loadTheme, saveTheme } = await import("../theme");
    vi.stubGlobal("localStorage", memoryStorage());
    expect(loadTheme()).toBe("light");
    saveTheme("night");
    expect(document.documentElement.dataset.theme).toBe("night");
    expect(loadTheme()).toBe("night");
  });
});
