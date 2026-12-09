import { Link2 } from "lucide-react";
import { useState } from "react";
import { setLogin, tryLogin, useLogin } from "../lib/sync";
import { Button, Card } from "./ui";

/** One-time login so chats (and the PC agent) are the same on PC and phone. Shown as a small card on the AI pages. */
export function SyncLogin({ what }: { what: string }) {
  const login = useLogin();
  const [user, setUser] = useState("");
  const [pass, setPass] = useState("");
  const [err, setErr] = useState("");
  const [busy, setBusy] = useState(false);
  if (login)
    return (
      <div className="ai-note">
        Sync an als {login.user}. {what}{" "}
        <button type="button" className="ck-chip" onClick={() => setLogin(null)}>
          Abmelden
        </button>
      </div>
    );
  const go = async () => {
    setBusy(true);
    setErr("");
    try {
      await tryLogin(user, pass);
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Fehler");
    }
    setBusy(false);
  };
  return (
    <Card>
      <div className="ai-row" style={{ flexWrap: "wrap" }}>
        <Link2 />
        <span className="muted">Mit deinem Sync-Login sind die Chats auf PC und Handy gleich. {what}</span>
      </div>
      <div className="ai-row" style={{ marginTop: 8, flexWrap: "wrap" }}>
        <input className="input" placeholder="Name" value={user} onChange={(e) => setUser(e.target.value)} autoCapitalize="none" autoComplete="username" style={{ flex: 1, minWidth: 120 }} />
        <input className="input" placeholder="Passwort" type="password" value={pass} onChange={(e) => setPass(e.target.value)} onKeyDown={(e) => e.key === "Enter" && user && pass && go()} autoComplete="current-password" style={{ flex: 1, minWidth: 120 }} />
        <Button variant="primary" onClick={go} disabled={busy || !user || !pass}>
          Verbinden
        </Button>
      </div>
      {err && <div className="ai-err" style={{ marginTop: 6 }}>{err}</div>}
    </Card>
  );
}
