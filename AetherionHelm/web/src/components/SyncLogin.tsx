import { Check, Copy, Link2, Smartphone, X } from "lucide-react";
import { useState } from "react";
import { isPcHost, linkWithCode, setCode, useCode, useSyncStatus } from "../lib/sync";
import { cx } from "./ui";
import { Button } from "./ui";

/**
 * PC <-> phone link. On the PC (Windows app) it just shows the PC's code; on the phone (or a browser) the code is typed once.
 * No name, no password: the code is all it takes. Chats are then the same everywhere and the phone steers the PC's Agent.
 * The dot tells the truth: green = synced and the PC is on, amber = synced but the PC is off, red = no connection.
 */
export function PhoneLink({ compact }: { compact?: boolean }) {
  const code = useCode();
  const st = useSyncStatus();
  const [open, setOpen] = useState(false);
  const [copied, setCopied] = useState(false);

  if (isPcHost) {
    if (!code) return null;
    const copy = async () => {
      try {
        await navigator.clipboard.writeText(code);
        setCopied(true);
        setTimeout(() => setCopied(false), 1400);
      } catch {
        /* nothing to do */
      }
    };
    // the PC shows the truth too: a failing sync used to stay invisible here (only the phone turned red)
    const bad = st.state === "error";
    return (
      <button type="button" className={cx("link-pill", bad && "linked red")} onClick={copy} title={bad ? `Abgleich klappt gerade nicht: ${st.error || "Fehler"}` : "Diesen Code einmal am Handy eintippen. Dann sind die Chats gleich und das Handy steuert den Agent hier."}>
        {bad ? <i className="dot red" /> : <Smartphone />}
        <span className="link-label">Handy-Code</span>
        <b className="mono">{code}</b>
        {copied ? <Check className="green" /> : <Copy />}
      </button>
    );
  }
  if (code) {
    const tone = st.state === "error" ? "red" : st.state === "ok" && st.hostOnline === false ? "yellow" : st.state === "ok" ? "green" : "dim";
    const say = st.state === "error" ? `Keine Verbindung: ${st.error || "Fehler"}` : st.hostOnline === false ? "Verbunden, dein PC ist gerade aus" : st.state === "ok" ? "Mit PC verbunden, Chats sind gleich" : "Verbinde…";
    return (
      <span className={cx("link-pill linked", tone)} title={say}>
        <i className={cx("dot", tone)} />
        <span className="link-label">{st.hostOnline === false ? "PC aus" : st.state === "error" ? "Keine Verbindung" : "PC"}</span>
        <b className="mono">{code}</b>
        <button type="button" onClick={() => setCode(null)} aria-label="Vom PC trennen" title="Vom PC trennen">
          <X />
        </button>
      </span>
    );
  }
  if (compact && !open)
    return (
      <button type="button" className="link-pill" onClick={() => setOpen(true)} title="Einmal den Code vom PC eintippen, dann sind die Chats überall gleich.">
        <Link2 />
        <span>Mit PC verbinden</span>
      </button>
    );
  return <LinkForm compact={compact} onDone={() => setOpen(false)} />;
}

function LinkForm({ compact, onDone }: { compact?: boolean; onDone: () => void }) {
  const [input, setInput] = useState("");
  const [err, setErr] = useState("");
  const [busy, setBusy] = useState(false);
  const go = async () => {
    setBusy(true);
    setErr("");
    try {
      await linkWithCode(input);
      onDone();
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Fehler");
    }
    setBusy(false);
  };
  return (
    <div className={compact ? "link-form compact" : "link-form"}>
      <div className="link-form-row">
        <input
          className="input mono"
          placeholder="Code vom PC"
          value={input}
          onChange={(e) => setInput(e.target.value.toUpperCase())}
          onKeyDown={(e) => e.key === "Enter" && input.trim() && go()}
          autoCapitalize="characters"
          autoCorrect="off"
          autoComplete="off"
          spellCheck={false}
          maxLength={11}
          autoFocus={compact}
          aria-label="Code vom PC"
        />
        <Button variant="primary" onClick={go} busy={busy} disabled={busy || input.replace(/[\s-]/g, "").length < 8}>
          Verbinden
        </Button>
        {compact && <Button onClick={onDone} icon={<X />} aria-label="Abbrechen" />}
      </div>
      <span className={err ? "link-hint bad" : "link-hint"}>{err || "Steht am PC in der Bridge, Seite Agent oben."}</span>
    </div>
  );
}
