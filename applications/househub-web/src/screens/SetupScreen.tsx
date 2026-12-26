import { useState, type FormEvent } from "react";
import { setupAdmin } from "../api/auth";
import { ApiError } from "../api/client";

const MESSAGES: Record<string, string> = {
  SETUP_CODE_INVALID: "That setup code is not valid or has expired. Check the server log for a new one.",
  SETUP_CLOSED: "Setup is closed. Sign in instead.",
  RATE_LIMITED: "Too many attempts from this address. Wait and try again.",
  VALIDATION_FAILED: "Check the fields: the username uses lowercase letters, digits, dots, dashes or underscores, and the password needs at least 12 characters.",
};

export function SetupScreen({ onDone }: { onDone: () => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(null);
    try {
      await setupAdmin({
        setupCode: String(form.get("setupCode") ?? "").trim(),
        householdName: String(form.get("householdName") ?? ""),
        timeZone: String(form.get("timeZone") ?? ""),
        displayName: String(form.get("displayName") ?? ""),
        username: String(form.get("username") ?? ""),
        password: String(form.get("password") ?? ""),
      });
      onDone();
    } catch (err) {
      const code = err instanceof ApiError ? err.code : "UNKNOWN";
      setError(MESSAGES[code] ?? "Setup did not complete. Try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="hh-card" aria-labelledby="setup-title">
      <h1 id="setup-title" className="hh-title">Set up HouseHub</h1>
      <p className="hh-lead">Enter the one-time setup code from the server log to create the first admin.</p>
      <form onSubmit={submit} className="hh-form">
        <label>Setup code<input name="setupCode" autoComplete="off" required /></label>
        <label>Household name<input name="householdName" required /></label>
        <label>Time zone<input name="timeZone" defaultValue="Europe/London" required /></label>
        <label>Your name<input name="displayName" required /></label>
        <label>Username<input name="username" autoComplete="username" required /></label>
        <label>Password (12 or more characters)<input name="password" type="password" autoComplete="new-password" minLength={12} required /></label>
        {error && <p role="alert" className="hh-error">{error}</p>}
        <button type="submit" className="hh-button" disabled={busy}>Create admin</button>
      </form>
    </section>
  );
}
