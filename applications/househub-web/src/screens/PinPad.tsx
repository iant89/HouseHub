import { useState } from "react";

const KEYS = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫"];

/** Four-digit keypad for a parent's PIN. Reports the digits once four are entered. */
export function PinPad({ name, onSubmit, onCancel, error, busy }: {
  name: string;
  onSubmit: (pin: string) => void;
  onCancel?: () => void;
  error: string | null;
  busy: boolean;
}) {
  const [digits, setDigits] = useState("");

  function press(key: string) {
    if (busy) return;
    if (key === "⌫") {
      setDigits((d) => d.slice(0, -1));
      return;
    }
    if (digits.length >= 4) return;
    const next = digits + key;
    setDigits(next);
    if (next.length === 4) {
      onSubmit(next);
      setDigits("");
    }
  }

  return (
    <section className="hh-pin" aria-labelledby="pin-title">
      <h2 id="pin-title" className="hh-title">{name}, enter your PIN</h2>
      {onCancel && (
        <button type="button" className="hh-link" onClick={onCancel} disabled={busy}>
          Back to the family list
        </button>
      )}
      <p className="hh-dots" aria-label={`${digits.length} of 4 digits entered`}>
        {[0, 1, 2, 3].map((i) => (
          <span key={i} className={i < digits.length ? "hh-dot hh-dot-on" : "hh-dot"} />
        ))}
      </p>
      {error && <p role="alert" className="hh-error">{error}</p>}
      <div className="hh-keys" role="group" aria-label="PIN keypad">
        {KEYS.map((key, i) =>
          key === "" ? <span key={i} /> : (
            <button key={i} type="button" className="hh-key" onClick={() => press(key)} disabled={busy}>
              {key}
            </button>
          ),
        )}
      </div>
    </section>
  );
}
