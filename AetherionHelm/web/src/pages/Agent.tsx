import { Bot, Check, Send, Square, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { MODELS } from "../lib/ai";
import { Button, Empty, PageHead } from "../components/ui";
import { cx } from "../components/ui";

type Ev =
  | { k: "user"; text: string }
  | { k: "text"; text: string }
  | { k: "tool"; name: string; text: string }
  | { k: "result"; bad: boolean; text: string }
  | { k: "ask"; id: string; tool: string; text: string }
  | { k: "done"; ok: boolean; cost?: number; turns?: number; sessionId?: string | null; why?: string }
  | { k: "error"; text: string }
  | { k: "end" };
interface AgentBridge {
  start(req: { prompt: string; model: string; budget: number; cwd?: string; sessionId?: string | null }): Promise<{ ok: boolean; error?: string }>;
  answer(id: string, allow: boolean): void;
  stop(): void;
  onEvent(fn: (e: Ev) => void): () => void;
}
const agent = (): AgentBridge | undefined => (window as unknown as { lullvaneAI?: { agent?: AgentBridge } }).lullvaneAI?.agent;

type Line = Ev & { n: number; answered?: boolean };
const money = (v: number) => "$" + v.toFixed(v < 1 ? 3 : 2);
const BUDGETS = [2, 5, 10, 25, 50];
const AGENT_MODELS = MODELS.filter((m) => m.id !== "claude-haiku-5-5");

export function Agent() {
  const bridge = useRef(agent()).current;
  const [lines, setLines] = useState<Line[]>([]);
  const [busy, setBusy] = useState(false);
  const [input, setInput] = useState("");
  const [model, setModel] = useState("claude-opus-5-5");
  const [budget, setBudget] = useState(5);
  const [cwd, setCwd] = useState("C:\\Users\\Robbi\\IdeaProjects");
  const [session, setSession] = useState<string | null>(null);
  const n = useRef(0);
  const box = useRef<HTMLDivElement>(null);

  useEffect(
    () =>
      bridge?.onEvent((e) => {
        if (e.k === "end") return setBusy(false);
        if (e.k === "done" && e.sessionId) setSession(e.sessionId);
        setLines((l) => [...l, { ...e, n: ++n.current }]);
      }),
    [],
  );
  useEffect(() => {
    box.current?.scrollTo({ top: box.current.scrollHeight });
  }, [lines]);

  if (!bridge) {
    return (
      <>
        <PageHead title="Agent" sub="Claude arbeitet für dich, mit deinem Key" />
        <Empty icon={<Bot />} title="Nur in der Windows-Bridge" text="Der Agent läuft auf deinem PC, weil er dein Repo, Git und den Server-Zugang braucht. Am Handy kommt später eine Fernsteuerung." />
      </>
    );
  }

  const start = async () => {
    const prompt = input.trim();
    if (!prompt || busy) return;
    setBusy(true);
    setInput("");
    setLines((l) => [...l, { k: "user", text: prompt, n: ++n.current }]);
    const r = await bridge.start({ prompt, model, budget, cwd, sessionId: session });
    if (!r.ok) {
      setBusy(false);
      setLines((l) => [...l, { k: "error", text: r.error || "Fehler", n: ++n.current }]);
    }
  };
  const answer = (id: string, allow: boolean) => {
    bridge.answer(id, allow);
    setLines((l) => l.map((x) => (x.k === "ask" && x.id === id ? { ...x, answered: true } : x)));
  };

  return (
    <>
      <PageHead
        title="Agent"
        sub="Claude Code auf deinem PC, mit deinem API-Key. Fragt nur vor Deploy, Neustart, Löschen und Force-Push."
        actions={
          <>
            <select className="select ck-select" value={model} onChange={(e) => setModel(e.target.value)} disabled={busy} aria-label="Modell">
              {AGENT_MODELS.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.label}
                </option>
              ))}
            </select>
            <select className="select ck-select" value={budget} onChange={(e) => setBudget(Number(e.target.value))} disabled={busy} aria-label="Limit">
              {BUDGETS.map((b) => (
                <option key={b} value={b}>
                  Limit ${b}
                </option>
              ))}
            </select>
          </>
        }
      />
      <div className="ai">
        <div className="ai-out glass ag-out" ref={box} style={{ maxHeight: "58vh" }}>
          {!lines.length && <span className="muted">Beschreib die Aufgabe, zum Beispiel: "Polier die Bosse" oder "Prüf die letzten Server-Logs auf Hetzner".</span>}
          {lines.map((l) => {
            if (l.k === "user") return <div key={l.n} className="ai-user">{l.text}</div>;
            if (l.k === "text") return <div key={l.n} className="ai-bot">{l.text}</div>;
            if (l.k === "tool")
              return (
                <div key={l.n} className="ag-tool">
                  <b>{l.name}</b> {l.text}
                </div>
              );
            if (l.k === "result") return <div key={l.n} className={cx("ag-res", l.bad && "ai-err")}>{l.text}</div>;
            if (l.k === "ask")
              return (
                <div key={l.n} className="ag-ask">
                  <div>
                    <b>Darf ich das?</b> <code>{l.text}</code>
                  </div>
                  {l.answered ? (
                    <span className="muted">beantwortet</span>
                  ) : (
                    <div className="ai-row" style={{ marginTop: 8 }}>
                      <Button variant="primary" icon={<Check />} onClick={() => answer(l.id, true)}>
                        Erlauben
                      </Button>
                      <Button icon={<X />} onClick={() => answer(l.id, false)}>
                        Ablehnen
                      </Button>
                    </div>
                  )}
                </div>
              );
            if (l.k === "done")
              return (
                <div key={l.n} className={cx("ai-note", !l.ok && "ai-err")}>
                  {l.ok ? "Fertig" : "Abgebrochen (" + (l.why || "Fehler") + ")"} · {l.turns ?? 0} Schritte · ca. {money(l.cost ?? 0)}
                </div>
              );
            if (l.k === "error") return <div key={l.n} className="ai-err">{l.text}</div>;
            return null;
          })}
          {busy && <span className="muted">Claude arbeitet…</span>}
        </div>
        <div className="ai-row">
          <input className="input" value={cwd} onChange={(e) => setCwd(e.target.value)} disabled={busy || !!session} aria-label="Ordner" title="Arbeitsordner" />
          {session && !busy && (
            <Button
              onClick={() => {
                setSession(null);
                setLines([]);
              }}
            >
              Neue Aufgabe
            </Button>
          )}
        </div>
        <div className="ai-row">
          <textarea
            className="textarea"
            rows={2}
            value={input}
            placeholder={session ? "Weiter im selben Gespräch…" : "Aufgabe…"}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
                e.preventDefault();
                start();
              }
            }}
          />
          {busy ? (
            <Button onClick={() => bridge.stop()} icon={<Square />}>
              Stopp
            </Button>
          ) : (
            <Button variant="primary" onClick={start} icon={<Send />} disabled={!input.trim()}>
              Los
            </Button>
          )}
        </div>
      </div>
    </>
  );
}
