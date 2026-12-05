import { KeyRound, Paperclip, Send, Square, Sparkles } from "lucide-react";
import { Fragment, useEffect, useRef, useState, type ReactNode } from "react";
import { addSpent, friendlyError, getBackend, MODELS, spent, TASKS, type AiTask, type Turn } from "../lib/ai";
import { Banner, Button, Card, Empty, PageHead } from "../components/ui";
import { cx } from "../components/ui";

/** **bold** and `code`, nothing else. Model text is only ever rendered as text nodes. */
function inline(text: string): ReactNode[] {
  return text.split(/(\*\*[^*]+\*\*|`[^`]+`)/g).map((p, i) =>
    p.startsWith("**") && p.endsWith("**") && p.length > 4 ? <strong key={i}>{p.slice(2, -2)}</strong> : p.startsWith("`") && p.endsWith("`") && p.length > 2 ? <code key={i}>{p.slice(1, -1)}</code> : <Fragment key={i}>{p}</Fragment>,
  );
}
function Md({ text }: { text: string }) {
  return (
    <>
      {text.split("```").map((part, i) =>
        i % 2 ? (
          <pre key={i} className="ai-pre">
            {part.replace(/^[^\n]*\n/, "").replace(/\n$/, "")}
          </pre>
        ) : (
          <span key={i}>{inline(part)}</span>
        ),
      )}
    </>
  );
}

const money = (v: number) => "$" + v.toFixed(v < 1 ? 3 : 2);

function KeyForm({ onSaved, backend }: { onSaved: () => void; backend: NonNullable<ReturnType<typeof getBackend>> }) {
  const [key, setKey] = useState("");
  const [err, setErr] = useState("");
  const [busy, setBusy] = useState(false);
  const save = async () => {
    setBusy(true);
    setErr("");
    try {
      await backend.setKey(key);
      setKey("");
      onSaved();
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e));
    }
    setBusy(false);
  };
  return (
    <Card>
      <div className="ai-key">
        <h3>Anthropic-Key eintragen</h3>
        <p className="muted">
          {backend.kind === "windows"
            ? "Der Key wird nur auf diesem PC gespeichert, von Windows verschlüsselt, und nur von der App selbst gelesen."
            : "Der Key wird nur auf diesem Handy gespeichert, im verschlüsselten Android-Speicher."}{" "}
          Er geht nie an den Panel-Server und nie nach GitHub. Beim Speichern wird er einmal kostenlos getestet. Einen Key gibt es in console.anthropic.com unter API Keys.
        </p>
        <input className="input" type="password" autoComplete="off" spellCheck={false} placeholder="sk-ant-api…" value={key} onChange={(e) => setKey(e.target.value)} onKeyDown={(e) => e.key === "Enter" && key && save()} />
        {err && <div className="ai-err">{err}</div>}
        <Button variant="primary" busy={busy} disabled={!key} onClick={save} icon={<KeyRound />}>
          Speichern und testen
        </Button>
      </div>
    </Card>
  );
}

export function AI() {
  const backend = useRef(getBackend()).current;
  const [hint, setHint] = useState<string | null | undefined>(undefined); // undefined = loading
  const [task, setTask] = useState<AiTask>(TASKS[0]);
  const [model, setModel] = useState(MODELS[0].id);
  const [turns, setTurns] = useState<Turn[]>([]);
  const [live, setLive] = useState("");
  const [note, setNote] = useState<{ err?: boolean; text: string } | null>(null);
  const [input, setInput] = useState("");
  const [file, setFile] = useState<{ name: string; size: number; text: string } | null>(null);
  const [busy, setBusy] = useState(false);
  const [total, setTotal] = useState(spent());
  const abort = useRef<AbortController | null>(null);
  const out = useRef<HTMLDivElement>(null);

  const refresh = () => backend?.hint().then(setHint, () => setHint(null));
  useEffect(() => void refresh(), []);
  useEffect(() => {
    out.current?.scrollTo({ top: out.current.scrollHeight });
  }, [turns, live]);

  if (!backend) {
    return (
      <>
        <PageHead title="KI-Aufgaben" sub="Eigene Aufgaben mit deinem Anthropic-Key" />
        <Empty icon={<Sparkles />} title="Nur in der App" text="Den Key kann ich nur in der Windows- oder Android-Bridge sicher speichern. Im normalen Browser ist das hier aus." />
      </>
    );
  }

  const pick = (t: AiTask) => {
    if (busy) return;
    setTask(t);
    setTurns([]);
    setLive("");
    setNote(null);
    setFile(null);
  };

  const send = async () => {
    let text = input.trim();
    if (task.kind === "file") {
      if (!file) return;
      text = text || "Prüfe diese Datei.";
    } else if (!text) return;
    if (busy) return;
    const next: Turn[] = [...turns, { role: "user", text }];
    setTurns(next);
    setInput("");
    setLive("");
    setNote(null);
    setBusy(true);
    const ac = new AbortController();
    abort.current = ac;
    let acc = "";
    try {
      const r = await backend.run({ model, system: task.system, turns: next, attachment: file, signal: ac.signal, onText: (t) => setLive((acc += t)) });
      setTurns([...next, { role: "assistant", text: r.text || acc }]);
      setLive("");
      addSpent(r.costUsd);
      setTotal(spent());
      setNote({ text: `Diese Anfrage: ca. ${money(r.costUsd)}${r.truncated ? ". Die Antwort wurde am Limit abgeschnitten." : ""}`, err: r.truncated });
    } catch (e) {
      setTurns(next.slice(0, -1)); // let the user fix and resend
      setInput(text);
      setLive("");
      setNote({ err: true, text: ac.signal.aborted ? "Abgebrochen." : friendlyError(e) });
    }
    abort.current = null;
    setBusy(false);
  };

  return (
    <>
      <PageHead
        title="KI-Aufgaben"
        sub={hint ? `Key ${hint} · bisher ca. ${money(total)} (Schätzung)` : "Eigene Aufgaben mit deinem Anthropic-Key"}
        actions={
          hint ? (
            <>
              <select className="select ck-select" value={model} onChange={(e) => setModel(e.target.value)} disabled={busy} aria-label="Modell">
                {MODELS.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.label}
                  </option>
                ))}
              </select>
              <Button
                disabled={busy}
                onClick={async () => {
                  if (!window.confirm("Gespeicherten Key löschen?")) return;
                  await backend.clearKey();
                  setHint(null);
                }}
              >
                Key löschen
              </Button>
            </>
          ) : undefined
        }
      />
      {hint === undefined ? null : !hint ? (
        <KeyForm backend={backend} onSaved={refresh} />
      ) : (
        <div className="ai">
          <div className="ck-chips">
            {TASKS.map((t) => (
              <button key={t.id} type="button" className="ck-chip" aria-pressed={t.id === task.id} onClick={() => pick(t)}>
                {t.title}
              </button>
            ))}
          </div>
          <p className="muted ai-hint">{task.hint}</p>
          <div className="ai-out glass" ref={out}>
            {!turns.length && !live && <span className="muted">Noch nichts gesendet.</span>}
            {turns.map((t, i) =>
              t.role === "user" ? (
                <div key={i} className="ai-user">
                  {t.text.length > 600 ? t.text.slice(0, 600) + `… (${t.text.length} Zeichen)` : t.text}
                </div>
              ) : (
                <div key={i} className="ai-bot">
                  <Md text={t.text} />
                </div>
              ),
            )}
            {live && (
              <div className="ai-bot">
                <Md text={live} />
              </div>
            )}
            {busy && !live && <span className="muted">Claude denkt nach…</span>}
          </div>
          {note && <div className={cx("ai-note", note.err && "ai-err")}>{note.text}</div>}
          {task.kind === "file" && (
            <label className="btn ai-file">
              <Paperclip />
              {file ? `${file.name} (${Math.max(1, Math.round(file.size / 1024))} KB), andere wählen` : "Datei wählen…"}
              <input
                type="file"
                hidden
                disabled={busy}
                onChange={async (e) => {
                  const f = e.target.files?.[0];
                  e.target.value = "";
                  if (!f) return;
                  if (f.size > 60 * 1024 * 1024) return setNote({ err: true, text: "Die Datei ist über 60 MB. Nimm den neueren Teil." });
                  setFile({ name: f.name, size: f.size, text: await f.text() });
                }}
              />
            </label>
          )}
          <div className="ai-row">
            <textarea
              className="textarea"
              rows={2}
              value={input}
              placeholder={task.kind === "text" ? "Text einfügen…" : task.kind === "file" ? "Optional: worauf soll Claude achten?" : "Frage…"}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter" && (e.ctrlKey || e.metaKey || (!e.shiftKey && task.kind === "chat"))) {
                  e.preventDefault();
                  send();
                }
              }}
            />
            {busy ? (
              <Button onClick={() => abort.current?.abort()} icon={<Square />}>
                Stopp
              </Button>
            ) : (
              <Button variant="primary" onClick={send} icon={<Send />} disabled={task.kind === "file" ? !file : !input.trim()}>
                Senden
              </Button>
            )}
          </div>
          <Banner tone="accent">Läuft mit deinem eigenen API-Guthaben, nicht mit Ultra. Die Kosten oben sind nur eine Schätzung.</Banner>
        </div>
      )}
    </>
  );
}
