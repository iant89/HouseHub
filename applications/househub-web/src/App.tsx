import { useEffect, useState } from "react";
import { fetchHealth, type HealthResponse } from "./api/health";

type ServerState =
  | { kind: "checking" }
  | { kind: "up"; health: HealthResponse }
  | { kind: "down"; message: string };

export function App() {
  const [server, setServer] = useState<ServerState>({ kind: "checking" });

  useEffect(() => {
    let active = true;
    fetchHealth()
      .then((health) => {
        if (active) setServer({ kind: "up", health });
      })
      .catch((error: unknown) => {
        if (active) {
          setServer({
            kind: "down",
            message: error instanceof Error ? error.message : "Unknown error",
          });
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <main className="hh-shell">
      <h1 className="hh-title">HouseHub</h1>
      <p role="status" className="hh-status">
        {server.kind === "checking" && "Checking the server…"}
        {server.kind === "up" && `Server is ${server.health.status} (version ${server.health.version})`}
        {server.kind === "down" && `Server unavailable: ${server.message}`}
      </p>
    </main>
  );
}
