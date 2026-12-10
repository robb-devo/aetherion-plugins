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
      <span className="sync-pill" title={("Chats sind auf PC und Handy gleich. " + what).trim()}>
        <i className="dot green" />
        Sync an · {login.user}
        <button type="button" onClick={() => setLogin(null)}>
          Abmelden
        </button>
      </span>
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
    <Card className="sync-card">
      <div className="sync-card-head">
        <span className="icon-tile sm accent">
          <Link2 />
        </span>
        <div>
          <b>Sync-Login</b>
          <span className="muted">Damit sind die Chats auf PC und Handy gleich. {what}</span>
        </div>
      </div>
      <div className="sync-card-form">
        <input className="input" placeholder="Name" value={user} onChange={(e) => setUser(e.target.value)} autoCapitalize="none" autoComplete="username" />
        <input className="input" placeholder="Passwort" type="password" value={pass} onChange={(e) => setPass(e.target.value)} onKeyDown={(e) => e.key === "Enter" && user && pass && go()} autoComplete="current-password" />
        <Button variant="primary" onClick={go} disabled={busy || !user || !pass}>
          Verbinden
        </Button>
      </div>
      {err && <div className="ai-err" style={{ marginTop: 8 }}>{err}</div>}
    </Card>
  );
}
