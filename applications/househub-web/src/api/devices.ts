import { apiCall } from "./client";

export interface MemberSummary {
  readonly id: string;
  readonly displayName: string;
  readonly kind: "ADULT" | "CHILD" | string;
  readonly colour: string;
}

export interface PairedDisplay {
  readonly deviceId: string;
  readonly token: string;
}

export interface PairingCode {
  readonly code: string;
  readonly expiresAt: string;
}

export function createPairingCode(name: string, kind: "DISPLAY" | "BROWSER" | "ADMIN_CONSOLE"): Promise<PairingCode> {
  return apiCall<PairingCode>("POST", "/devices", { body: { name, kind } });
}

export function pairDisplay(code: string): Promise<PairedDisplay> {
  return apiCall<PairedDisplay>("POST", "/devices/pair", { body: { code } });
}

export function displayMembers(token: string): Promise<MemberSummary[]> {
  return apiCall<MemberSummary[]>("GET", "/devices/me/members", { bearer: token });
}

export function unlockWithPin(token: string, deviceId: string, memberId: string, pin: string): Promise<{ expiresAt: string }> {
  return apiCall("POST", `/devices/${deviceId}/pin-unlock`, { bearer: token, body: { memberId, pin } });
}

export function endUnlock(token: string, deviceId: string): Promise<void> {
  return apiCall<void>("DELETE", `/devices/${deviceId}/pin-unlock`, { bearer: token });
}
