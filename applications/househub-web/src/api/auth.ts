import { apiCall } from "./client";

export interface AdminSetup {
  readonly setupCode: string;
  readonly householdName: string;
  readonly timeZone: string;
  readonly displayName: string;
  readonly username: string;
  readonly password: string;
}

export function signIn(username: string, password: string): Promise<void> {
  return apiCall<void>("POST", "/auth/login", { body: { username, password } });
}

export function signOut(): Promise<void> {
  return apiCall<void>("POST", "/auth/logout");
}

export function setupAdmin(input: AdminSetup): Promise<{ accountId: string; memberId: string }> {
  return apiCall("POST", "/setup/admin", { body: input });
}
