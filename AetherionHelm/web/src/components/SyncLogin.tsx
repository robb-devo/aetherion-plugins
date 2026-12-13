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
      <button type="button" className={cx("link-pill", bad && "linked red")} onClick={copy} title={bad ? `Sync is not working right now: ${st.error || "Error"}` : "Type this code into your phone once. Then the chats are the same everywhere and the phone steers the Agent here."}>
        {bad ? <i className="dot red" /> : <Smartphone />}
        <span className="link-label">Phone code</span>
        <b className="mono">{code}</b>
        {copied ? <Check className="green" /> : <Copy />}
      </button>
    );
  }
  if (code) {
    const tone = st.state === "error" ? "red" : st.state === "ok" && st.hostOnline === false ? "yellow" : st.state === "ok" ? "green" : "dim";
    const say = st.state === "error" ? `No connection: ${st.error || "Error"}` : st.hostOnline === false ? "Connected, your PC is off right now" : st.state === "ok" ? "Linked to your PC, chats are the same" : "Connecting…";
    return (
      <span className={cx("link-pill linked", tone)} title={say}>
        <i className={cx("dot", tone)} />
        <span className="link-label">{st.hostOnline === false ? "PC off" : st.state === "error" ? "No connection" : "PC"}</span>
        <b className="mono">{code}</b>
        <button type="button" onClick={() => setCode(null)} aria-label="Unlink from PC" title="Unlink from PC">
          <X />
        </button>
      </span>
    );
  }
  if (compact && !open)
    return (
      <button type="button" className="link-pill" onClick={() => setOpen(true)} title="Type the code from your PC once, then the chats are the same everywhere.">
        <Link2 />
        <span>Link to PC</span>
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
      setErr(e instanceof Error ? e.message : "Error");
    }
    setBusy(false);
  };
  return (
    <div className={compact ? "link-form compact" : "link-form"}>
      <div className="link-form-row">
        <input
          className="input mono"
          placeholder="Code from PC"
          value={input}
          onChange={(e) => setInput(e.target.value.toUpperCase())}
          onKeyDown={(e) => e.key === "Enter" && input.trim() && go()}
          autoCapitalize="characters"
          autoCorrect="off"
          autoComplete="off"
          spellCheck={false}
          maxLength={11}
          autoFocus={compact}
          aria-label="Code from PC"
        />
        <Button variant="primary" onClick={go} busy={busy} disabled={busy || input.replace(/[\s-]/g, "").length < 8}>
          Link
        </Button>
        {compact && <Button onClick={onDone} icon={<X />} aria-label="Cancel" />}
      </div>
      <span className={err ? "link-hint bad" : "link-hint"}>{err || "It is shown on your PC in the Bridge, on the Agent page at the top."}</span>
    </div>
  );
}
