import { Check, Copy, Smartphone } from "lucide-react";
import { useState } from "react";
import { isPcHost, linkWithCode, setCode, useCode } from "../lib/sync";
import { Button } from "./ui";

/**
 * PC <-> phone link. On the PC (Windows app) it just shows the PC's code; on the phone (or a browser) the code is typed once.
 * No name, no password: the code is all it takes. Chats are then the same everywhere and the phone steers the PC's Agent.
 */
export function PhoneLink({ compact }: { compact?: boolean }) {
  const code = useCode();
  const [input, setInput] = useState("");
  const [err, setErr] = useState("");
  const [busy, setBusy] = useState(false);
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
    return (
      <button type="button" className="link-pill" onClick={copy} title="Diesen Code einmal am Handy eintippen (Seite Agent). Dann sind die Chats gleich und das Handy steuert den Agent hier.">
        <Smartphone />
        <span className="link-label">Handy-Code</span>
        <b className="mono">{code}</b>
        {copied ? <Check className="green" /> : <Copy />}
      </button>
    );
  }
  if (code)
    return (
      <span className="link-pill" title="Chats sind auf PC und Handy gleich; der Agent läuft auf dem PC.">
        <i className="dot green" />
        <span className="link-label">Mit PC verbunden</span>
        <b className="mono">{code}</b>
        <button type="button" onClick={() => setCode(null)}>
          Trennen
        </button>
      </span>
    );
  const go = async () => {
    setBusy(true);
    setErr("");
    try {
      await linkWithCode(input);
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Fehler");
    }
    setBusy(false);
  };
  return (
    <div className={compact ? "link-form compact" : "link-form"}>
      <div className="link-form-row">
        <Smartphone />
        <input
          className="input mono"
          placeholder="Code vom PC"
          value={input}
          onChange={(e) => setInput(e.target.value.toUpperCase())}
          onKeyDown={(e) => e.key === "Enter" && input.trim() && go()}
          autoCapitalize="characters"
          autoCorrect="off"
          spellCheck={false}
          maxLength={11}
          aria-label="Code vom PC"
        />
        <Button variant="primary" onClick={go} disabled={busy || input.replace(/[\s-]/g, "").length < 8}>
          Verbinden
        </Button>
      </div>
      <span className={err ? "link-hint bad" : "link-hint"}>{err || "Der Code (z. B. K7M2-QX9A) steht in der Bridge auf deinem PC, oben auf der Seite Agent. Einmal eintippen, fertig."}</span>
    </div>
  );
}
