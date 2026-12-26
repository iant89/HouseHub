import { useState, type FormEvent } from "react";
import { pairDisplay } from "../api/devices";
import { ApiError } from "../api/client";
import { saveDisplay } from "./displayStorage";

/** Display side: enter the code the admin made. Stores this display's token. */
export function DisplayPairScreen({ onPaired }: { onPaired: () => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(null);
    try {
      const paired = await pairDisplay(String(form.get("code") ?? "").trim());
      saveDisplay({ deviceId: paired.deviceId, token: paired.token });
      onPaired();
    } catch (err) {
      const code = err instanceof ApiError ? err.code : "UNKNOWN";
      setError(code === "PAIRING_CODE_INVALID"
        ? "That code is not valid, has been used, or has expired. Ask the admin for a new one."
        : code === "RATE_LIMITED" ? "Too many attempts. Wait a few minutes." : "The display could not connect. Try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="hh-card hh-display" aria-labelledby="pair-title">
      <h1 id="pair-title" className="hh-title">Connect this display</h1>
      <p className="hh-lead">Enter the code from the admin's HouseHub.</p>
      <form onSubmit={submit} className="hh-form">
        <label>Code<input name="code" className="hh-big" autoComplete="off" autoCapitalize="characters" required /></label>
        {error && <p role="alert" className="hh-error">{error}</p>}
        <button type="submit" className="hh-button hh-big-button" disabled={busy}>Connect</button>
      </form>
    </section>
  );
}
