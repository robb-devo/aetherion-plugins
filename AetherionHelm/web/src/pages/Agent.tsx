import { Bot, Check, Plus, Send, Square, Trash2, X } from "lucide-react";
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
  start(req: { prompt: string; model: string; budget: number; effort: string; cwd?: string; sessionId?: string | null }): Promise<{ ok: boolean; error?: string }>;
  answer(id: string, allow: boolean): void;
  stop(): void;
  onEvent(fn: (e: Ev) => void): () => void;
}
const agent = (): AgentBridge | undefined => (window as unknown as { lullvaneAI?: { agent?: AgentBridge } }).lullvaneAI?.agent;

type Line = Ev & { n: number; answered?: boolean };
interface Chat {
  id: string;
  title: string;
  updated: number;
  cwd: string;
  model: string;
  budget: number;
  effort: string;
  session: string | null;
  lines: Line[];
}
const money = (v: number) => "$" + v.toFixed(v < 1 ? 3 : 2);
const PRESETS = [2, 5, 10, 25, 50, 100, 250, 500];
const EFFORTS: [string, string][] = [
  ["low", "niedrig"],
  ["medium", "mittel"],
  ["high", "hoch"],
  ["xhigh", "sehr hoch"],
  ["max", "maximal"],
];
const AGENT_MODELS = MODELS.filter((m) => m.id !== "claude-haiku-5-5");
const STORE = "lullvane-agent-chats";
const ACTIVE = "lullvane-agent-active";
const DEFAULT_CWD = "C:\\Users\\Robbi\\IdeaProjects";

const newChat = (from?: Chat): Chat => ({
  id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6),
  title: "Neuer Chat",
  updated: Date.now(),
  cwd: from?.cwd || DEFAULT_CWD,
  model: from?.model || "claude-opus-5-5",
  budget: from?.budget || 5,
  effort: from?.effort || "high",
  session: null,
  lines: [],
});
function loadChats(): Chat[] {
  try {
    const a = JSON.parse(localStorage.getItem(STORE) || "[]");
    if (Array.isArray(a) && a.length) return a;
  } catch {
    /* fall through */
  }
  return [newChat()];
}
// Keep the stored copy small: last 300 lines, long texts cut.
function saveChats(chats: Chat[]) {
  const slim = chats.map((c) => ({ ...c, lines: c.lines.slice(-300).map((l) => ("text" in l && typeof l.text === "string" && l.text.length > 4000 ? { ...l, text: l.text.slice(0, 4000) } : l)) }));
  try {
    localStorage.setItem(STORE, JSON.stringify(slim));
  } catch {
    /* storage full: keep working without saving */
  }
}

export function Agent() {
  const bridge = useRef(agent()).current;
  const [chats, setChats] = useState<Chat[]>(loadChats);
  const [activeId, setActiveId] = useState(() => {
    const id = localStorage.getItem(ACTIVE);
    return chats.some((c) => c.id === id) ? (id as string) : chats[0].id;
  });
  const [busy, setBusy] = useState(false);
  const [input, setInput] = useState("");
  const runChat = useRef<string>("");
  const n = useRef(Date.now());
  const box = useRef<HTMLDivElement>(null);
  const chat = chats.find((c) => c.id === activeId) || chats[0];
  const lines = chat.lines;
  const patch = (id: string, f: (c: Chat) => Chat) => setChats((all) => all.map((c) => (c.id === id ? f(c) : c)));
  const set = (p: Partial<Chat>) => patch(chat.id, (c) => ({ ...c, ...p }));

  useEffect(() => saveChats(chats), [chats]);
  useEffect(() => localStorage.setItem(ACTIVE, chat.id), [chat.id]);
  useEffect(
    () =>
      bridge?.onEvent((e) => {
        if (e.k === "end") return setBusy(false);
        const id = runChat.current;
        patch(id, (c) => ({ ...c, updated: Date.now(), session: e.k === "done" && e.sessionId ? e.sessionId : c.session, lines: [...c.lines, { ...e, n: ++n.current }] }));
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
    runChat.current = chat.id;
    patch(chat.id, (c) => ({ ...c, updated: Date.now(), title: c.lines.some((x) => x.k === "user") ? c.title : prompt.slice(0, 40), lines: [...c.lines, { k: "user", text: prompt, n: ++n.current }] }));
    const r = await bridge.start({ prompt, model: chat.model, budget: chat.budget, effort: chat.effort, cwd: chat.cwd, sessionId: chat.session });
    if (!r.ok) {
      setBusy(false);
      patch(chat.id, (c) => ({ ...c, lines: [...c.lines, { k: "error", text: r.error || "Fehler", n: ++n.current }] }));
    }
  };
  const answer = (id: string, allow: boolean) => {
    bridge.answer(id, allow);
    patch(runChat.current || chat.id, (c) => ({ ...c, lines: c.lines.map((x) => (x.k === "ask" && x.id === id ? { ...x, answered: true } : x)) }));
  };
  const addChat = () => {
    const c = newChat(chat);
    setChats((all) => [c, ...all]);
    setActiveId(c.id);
  };
  const removeChat = () => {
    const rest = chats.filter((c) => c.id !== chat.id);
    const next = rest.length ? rest : [newChat(chat)];
    setChats(next);
    setActiveId(next[0].id);
  };
  const preset = PRESETS.includes(chat.budget);

  return (
    <>
      <PageHead
        title="Agent"
        sub="Claude Code auf deinem PC, mit deinem API-Key. Fragt nur vor Deploy, Neustart, Löschen und Force-Push."
        actions={
          <>
            <select className="select ck-select" value={chat.model} onChange={(e) => set({ model: e.target.value })} disabled={busy} aria-label="Modell">
              {AGENT_MODELS.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.label}
                </option>
              ))}
            </select>
            <select className="select ck-select" value={chat.effort} onChange={(e) => set({ effort: e.target.value })} disabled={busy} aria-label="Stufe">
              {EFFORTS.map(([v, l]) => (
                <option key={v} value={v}>
                  Stufe: {l}
                </option>
              ))}
            </select>
            <select className="select ck-select" value={preset ? chat.budget : "own"} onChange={(e) => set({ budget: e.target.value === "own" ? 75 : Number(e.target.value) })} disabled={busy} aria-label="Limit">
              {PRESETS.map((b) => (
                <option key={b} value={b}>
                  Limit ${b}
                </option>
              ))}
              <option value="own">Limit: eigener Betrag</option>
            </select>
            {!preset && (
              <input className="input" type="number" min={1} max={5000} step={1} value={chat.budget} onChange={(e) => set({ budget: Math.max(1, Math.min(5000, Number(e.target.value) || 1)) })} disabled={busy} aria-label="Limit in Dollar" style={{ width: 90 }} />
            )}
          </>
        }
      />
      <div className="ai">
        <div className="ai-row">
          <select className="select" style={{ flex: 1, minWidth: 0 }} value={chat.id} onChange={(e) => setActiveId(e.target.value)} disabled={busy} aria-label="Chat">
            {[...chats]
              .sort((a, b) => b.updated - a.updated)
              .map((c) => (
                <option key={c.id} value={c.id}>
                  {c.title} · {new Date(c.updated).toLocaleDateString("de-DE", { day: "2-digit", month: "2-digit" })}
                </option>
              ))}
          </select>
          <Button icon={<Plus />} onClick={addChat} disabled={busy}>
            Neuer Chat
          </Button>
          <Button icon={<Trash2 />} onClick={removeChat} disabled={busy} aria-label="Chat löschen" />
        </div>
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
          <input className="input" value={chat.cwd} onChange={(e) => set({ cwd: e.target.value })} disabled={busy || !!chat.session} aria-label="Ordner" title="Arbeitsordner" />
        </div>
        <div className="ai-row">
          <textarea
            className="textarea"
            rows={2}
            value={input}
            placeholder={chat.session ? "Weiter im selben Gespräch…" : "Aufgabe…"}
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
