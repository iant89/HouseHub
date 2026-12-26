import { useState, type FormEvent } from "react";
import { signIn } from "../api/auth";
import { ApiError } from "../api/client";

const MESSAGES: Record<string, string> = {
  INVALID_CREDENTIALS: "Username or password is not right.",
  ACCOUNT_LOCKED: "This account is locked for a while after too many failed attempts.",
  RATE_LIMITED: "Too many attempts from this address. Wait and try again.",
};

export function SignInScreen({ onDone }: { onDone: () => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(null);
    try {
      await signIn(String(form.get("username") ?? ""), String(form.get("password") ?? ""));
      onDone();
    } catch (err) {
      const code = err instanceof ApiError ? err.code : "UNKNOWN";
      setError(MESSAGES[code] ?? "Sign-in did not complete. Try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="hh-card" aria-labelledby="signin-title">
      <h1 id="signin-title" className="hh-title">Sign in</h1>
      <form onSubmit={submit} className="hh-form">
        <label>Username<input name="username" autoComplete="username" required /></label>
        <label>Password<input name="password" type="password" autoComplete="current-password" required /></label>
        {error && <p role="alert" className="hh-error">{error}</p>}
        <button type="submit" className="hh-button" disabled={busy}>Sign in</button>
      </form>
    </section>
  );
}
