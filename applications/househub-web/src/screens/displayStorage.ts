const KEY = "househub.display";

export interface StoredDisplay {
  readonly deviceId: string;
  readonly token: string;
}

/** The display's own device token, kept on this display only. */
export function loadDisplay(): StoredDisplay | null {
  try {
    const raw = window.localStorage.getItem(KEY);
    if (!raw) return null;
    const value = JSON.parse(raw) as Partial<StoredDisplay>;
    return typeof value.deviceId === "string" && typeof value.token === "string"
      ? { deviceId: value.deviceId, token: value.token }
      : null;
  } catch {
    return null;
  }
}

export function saveDisplay(display: StoredDisplay): void {
  window.localStorage.setItem(KEY, JSON.stringify(display));
}

export function forgetDisplay(): void {
  window.localStorage.removeItem(KEY);
}
