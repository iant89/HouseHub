import { useCallback, useState } from "react";
import { SetupScreen } from "./screens/SetupScreen";
import { SignInScreen } from "./screens/SignInScreen";
import { ConnectDisplayScreen } from "./screens/ConnectDisplayScreen";
import { DisplayPairScreen } from "./screens/DisplayPairScreen";
import { DisplayChooserScreen } from "./screens/DisplayChooserScreen";
import { loadDisplay, type StoredDisplay } from "./screens/displayStorage";

type AdminView = "sign-in" | "setup" | "connect";

/**
 * A display (wall screen) is one that has paired: it shows the family list. Anything else is the admin's browser,
 * which signs in and connects displays. ?mode=display forces the display side, for a display that is not yet paired.
 */
export function App() {
  const [display, setDisplay] = useState<StoredDisplay | null>(() => loadDisplay());
  const [mode] = useState<"display" | "admin">(() => {
    const forced = new URLSearchParams(window.location.search).get("mode");
    return forced === "display" || loadDisplay() ? "display" : "admin";
  });
  const [adminView, setAdminView] = useState<AdminView>("sign-in");
  const onUnpair = useCallback(() => setDisplay(null), []);

  if (mode === "display") {
    return (
      <main className="hh-shell">
        {display ? (
          <DisplayChooserScreen display={display} onUnpair={onUnpair} />
        ) : (
          <DisplayPairScreen onPaired={() => setDisplay(loadDisplay())} />
        )}
      </main>
    );
  }

  return (
    <main className="hh-shell">
      <nav className="hh-nav" aria-label="Admin">
        <button type="button" className="hh-link" onClick={() => setAdminView("sign-in")}>Sign in</button>
        <button type="button" className="hh-link" onClick={() => setAdminView("setup")}>First-time setup</button>
        <button type="button" className="hh-link" onClick={() => setAdminView("connect")}>Connect a display</button>
      </nav>
      {adminView === "sign-in" && <SignInScreen onDone={() => setAdminView("connect")} />}
      {adminView === "setup" && <SetupScreen onDone={() => setAdminView("sign-in")} />}
      {adminView === "connect" && <ConnectDisplayScreen />}
    </main>
  );
}
