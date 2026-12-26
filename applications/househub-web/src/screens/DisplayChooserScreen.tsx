import { useEffect, useState } from "react";
import { displayMembers, endUnlock, unlockWithPin, type MemberSummary } from "../api/devices";
import { ApiError } from "../api/client";
import { PinPad } from "./PinPad";
import { forgetDisplay, type StoredDisplay } from "./displayStorage";

const PIN_MESSAGES: Record<string, string> = {
  PIN_INVALID: "That PIN is not right.",
  PIN_LOCKED: "Too many wrong PINs. Try again in a little while.",
  PIN_NOT_SET: "This parent has no PIN yet. Set one on your own phone or computer.",
  RATE_LIMITED: "Too many attempts. Wait a few minutes.",
};

type View =
  | { kind: "chooser" }
  | { kind: "pin"; member: MemberSummary }
  | { kind: "parent" }
  | { kind: "child"; member: MemberSummary };

/**
 * The display's home. Lists parents and children. A child opens their version with no PIN. A parent enters
 * their own PIN for the parent version, which ends when they tap Done.
 */
export function DisplayChooserScreen({ display, onUnpair }: { display: StoredDisplay; onUnpair: () => void }) {
  const [members, setMembers] = useState<MemberSummary[] | null>(null);
  const [view, setView] = useState<View>({ kind: "chooser" });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    displayMembers(display.token)
      .then(setMembers)
      .catch((err: unknown) => {
        if (err instanceof ApiError && err.status === 401) {
          forgetDisplay();
          onUnpair();
          return;
        }
        setError("The family list could not load. Check the connection.");
      });
  }, [display.token, onUnpair]);

  async function tryPin(member: MemberSummary, pin: string) {
    setBusy(true);
    setError(null);
    try {
      await unlockWithPin(display.token, display.deviceId, member.id, pin);
      setView({ kind: "parent" });
    } catch (err) {
      const code = err instanceof ApiError ? err.code : "UNKNOWN";
      setError(PIN_MESSAGES[code] ?? "The PIN could not be checked. Try again.");
    } finally {
      setBusy(false);
    }
  }

  async function done() {
    try {
      await endUnlock(display.token, display.deviceId);
    } finally {
      setView({ kind: "chooser" });
    }
  }

  if (view.kind === "pin") {
    return (
      <PinPad
        name={view.member.displayName}
        error={error}
        busy={busy}
        onSubmit={(pin) => void tryPin(view.member, pin)}
        onCancel={() => {
          setError(null);
          setView({ kind: "chooser" });
        }}
      />
    );
  }

  if (view.kind === "parent") {
    return (
      <section className="hh-card hh-display" aria-labelledby="parent-title">
        <h1 id="parent-title" className="hh-title">Parent version</h1>
        <p className="hh-lead">Changes are allowed until you tap Done.</p>
        <button type="button" className="hh-button hh-big-button" onClick={() => void done()}>Done</button>
      </section>
    );
  }

  if (view.kind === "child") {
    return (
      <section className="hh-card hh-display" aria-labelledby="child-title">
        <h1 id="child-title" className="hh-title">{view.member.displayName}</h1>
        <p className="hh-lead">Chores are coming soon.</p>
        <button type="button" className="hh-button hh-big-button" onClick={() => setView({ kind: "chooser" })}>Back</button>
      </section>
    );
  }

  return (
    <section className="hh-display" aria-labelledby="family-title">
      <h1 id="family-title" className="hh-title">Who is here?</h1>
      {error && <p role="alert" className="hh-error">{error}</p>}
      {members === null && !error && <p role="status">Loading the family…</p>}
      <div className="hh-family">
      {(["ADULT", "CHILD"] as const).map((kind) => {
        const group = (members ?? []).filter((m) => m.kind === kind);
        if (group.length === 0) return null;
        const heading = kind === "ADULT" ? "Parents" : "Kids";
        return (
          <section key={kind} className="hh-group" aria-label={heading}>
            <h2 className="hh-group-title">{heading}</h2>
            <ul className="hh-tiles">
              {group.map((member) => (
                <li key={member.id}>
                  <button
                    type="button"
                    className="hh-tile"
                    style={{ borderColor: member.colour }}
                    onClick={() => setView(kind === "ADULT" ? { kind: "pin", member } : { kind: "child", member })}
                  >
                    <span className="hh-avatar" style={{ background: member.colour }} aria-hidden="true">
                      {member.displayName.slice(0, 1).toUpperCase()}
                    </span>
                    <span>{member.displayName}</span>
                  </button>
                </li>
              ))}
            </ul>
          </section>
        );
      })}
      </div>
    </section>
  );
}
