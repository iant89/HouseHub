import { useState } from "react";
import { createPairingCode, type PairingCode } from "../api/devices";
import { ApiError } from "../api/client";

/** Admin side: makes a one-time code for a new wall display to enter. Admin only. */
export function ConnectDisplayScreen() {
  const [name, setName] = useState("Hall display");
  const [code, setCode] = useState<PairingCode | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function make() {
    setError(null);
    try {
      setCode(await createPairingCode(name, "DISPLAY"));
    } catch (err) {
      setError(err instanceof ApiError && err.code === "ADMIN_REQUIRED"
        ? "Only the admin can connect a display."
        : "The code could not be made. Try again.");
    }
  }

  return (
    <section className="hh-card" aria-labelledby="connect-title">
      <h1 id="connect-title" className="hh-title">Connect a display</h1>
      <label>Name for this display<input value={name} onChange={(e) => setName(e.target.value)} /></label>
      <button type="button" className="hh-button" onClick={make}>Make a code</button>
      {error && <p role="alert" className="hh-error">{error}</p>}
      {code && (
        <div className="hh-code" aria-live="polite">
          <p>Enter this on the display within 10 minutes:</p>
          <p className="hh-code-value">{code.code}</p>
        </div>
      )}
    </section>
  );
}
