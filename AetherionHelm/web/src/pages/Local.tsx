import { BookOpen, Boxes, Brain, Check, CheckCheck, Cpu, Download, FolderOpen, GraduationCap, Hammer, Lightbulb, MessageSquare, Network, Play, Plus, RefreshCw, ScrollText, Send, Server, Square, ThumbsDown, ThumbsUp, Trash2, Workflow, X, Zap } from "lucide-react";
import { Fragment, useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { Badge, Banner, Button, Card, CardHead, Dot, Empty, PageHead, Stat, Switch, Tabs, cx } from "../components/ui";
import { toast } from "../lib/toast";
import "../styles/local.css";

// ---------------------------------------------------------------- the bridge to the PC (Windows app only)

type Ev =
  | { k: "begin"; model: string; ctx: number }
  | { k: "user"; text: string }
  | { k: "delta"; kind: "text" | "think"; text: string }
  | { k: "text"; text: string }
  | { k: "tool"; name: string; text: string }
  | { k: "result"; bad: boolean; text: string }
  | { k: "ask"; id: string; text: string }
  | { k: "answered"; id: string }
  | { k: "allowall" }
  | { k: "done"; ok: boolean; turns: number; tokens: number; tps: number; why?: string }
  | { k: "error"; text: string }
  | { k: "end" };
type Full = Ev & { chat: string; eid: string };

interface Profile {
  id: string;
  label: string;
  model: string;
  ctx: number;
  hint: string;
  installed: boolean;
}
interface Status {
  ollama: "an" | "aus" | "startet" | "fehlt";
  models: { name: string; size: number; params?: string; quant?: string; family?: string }[];
  loaded: { name: string; size: number; vram: number; until: string; ctx?: number }[];
  profiles: Profile[];
  ctxChoices: number[];
  busy: { chat: string; model: string } | null;
  lastSpeed: { model: string; tps: number; at: number } | null;
  werkstatt: string;
  donnerwerk: boolean;
}
interface LocalBridge {
  status(): Promise<Status>;
  start(req: Record<string, unknown>): Promise<{ ok: boolean; error?: string }>;
  answer(id: string | null, allow: boolean, always?: boolean): void;
  stop(): void;
  workshop<T = any>(action: string, arg?: unknown): Promise<T & { error?: string }>;
  onEvent(fn: (e: Full) => void): () => void;
  onJob(fn: (j: { kind: string; line: string; running: boolean }) => void): () => void;
}
const lull = (): LocalBridge | undefined => (window as unknown as { lullvaneAI?: { local?: LocalBridge } }).lullvaneAI?.local;

async function ws<T = any>(action: string, arg?: unknown): Promise<T> {
  const r = await lull()!.workshop<T>(action, arg);
  if (r && typeof r === "object" && "error" in r && r.error) throw new Error(r.error);
  return r;
}

const gb = (b: number) => (b / 1073741824).toLocaleString("de-DE", { maximumFractionDigits: 1 }) + " GB";
const kb = (b: number) => (b < 1024 * 1024 ? Math.round(b / 1024) + " KB" : (b / 1048576).toLocaleString("de-DE", { maximumFractionDigits: 1 }) + " MB");
const ago = (t: number) => {
  const s = (Date.now() - t) / 1000;
  return s < 90 ? "gerade" : s < 3600 ? `vor ${Math.round(s / 60)} min` : s < 86400 ? `vor ${Math.round(s / 3600)} h` : new Date(t).toLocaleDateString("de-DE");
};

/** **bold** and `code` and ``` blocks; model text only ever becomes text nodes. */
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

// ---------------------------------------------------------------- page

type Tab = "chat" | "werkstatt" | "training" | "uebersicht";
const TAB_KEY = "lullvane-local-tab";

export function Local() {
  const bridge = useRef(lull()).current;
  const [tab, setTab] = useState<Tab>(() => (localStorage.getItem(TAB_KEY) as Tab) || "chat");
  const [st, setSt] = useState<Status | null>(null);
  const [prefill, setPrefill] = useState("");
  const refresh = useCallback(() => {
    bridge
      ?.status()
      .then(setSt)
      .catch(() => undefined);
  }, [bridge]);
  useEffect(() => {
    refresh();
    const t = setInterval(refresh, 5000);
    return () => clearInterval(t);
  }, [refresh]);
  useEffect(() => localStorage.setItem(TAB_KEY, tab), [tab]);

  if (!bridge) {
    return (
      <div className="page">
        <PageHead title="Lull · Lokale KI" sub="Deine eigene KI auf deiner Grafikkarte" />
        <Empty icon={<Brain />} title="Lull läuft nur in der Bridge auf deinem PC" text="Sie rechnet auf deiner RX 9060 XT, ohne Internet-KI und ohne Kosten. Öffne die Lullvane Bridge auf dem PC, Seite Lokal." />
      </div>
    );
  }

  const ask = (text: string) => {
    setPrefill(text);
    setTab("chat");
  };
  const loaded = st?.loaded[0];
  return (
    <div className={cx("page", tab === "chat" && "chat-page", "lull-page")}>
      <PageHead
        title="Lull · Lokale KI"
        sub="Läuft komplett auf deinem PC: deine Grafikkarte, deine Werkstatt, kein Key, keine Kosten."
        actions={
          <div className="lull-status">
            <span className="lull-pill" title={st?.ollama === "an" ? "Ollama läuft" : "Ollama ist aus, startet bei der ersten Aufgabe"}>
              <Dot tone={st?.ollama === "an" ? "green" : st?.ollama === "startet" ? "yellow" : st?.ollama === "fehlt" ? "red" : "dim"} pulse={!!st?.busy} />
              {st?.busy ? "arbeitet" : st?.ollama === "an" ? "bereit" : st?.ollama === "fehlt" ? "Ollama fehlt" : "schläft"}
            </span>
            {loaded && (
              <span className="lull-pill" title={`${loaded.name} ist geladen. Gibt die Grafikkarte 10 Minuten nach der letzten Aufgabe von selbst frei.`}>
                <Cpu />
                {loaded.name.split(":")[0]} · {gb(loaded.vram)} VRAM{loaded.size > loaded.vram + 2e8 ? ` + ${gb(loaded.size - loaded.vram)} RAM` : ""}
              </span>
            )}
            {loaded && !st?.busy && (
              <Button
                size="sm"
                icon={<Zap />}
                title="Modell sofort aus der Grafikkarte nehmen (z. B. vor dem Zocken)"
                onClick={async () => {
                  await ws("unload").catch(() => undefined);
                  refresh();
                  toast("Grafikkarte ist frei.");
                }}
              >
                Grafikkarte frei
              </Button>
            )}
          </div>
        }
      />
      <Tabs
        value={tab}
        onChange={setTab}
        tabs={[
          { value: "chat", label: "Chat", icon: <MessageSquare /> },
          { value: "werkstatt", label: "Werkstatt", icon: <Hammer /> },
          { value: "training", label: "Training", icon: <GraduationCap /> },
          { value: "uebersicht", label: "So arbeitet Lull", icon: <Workflow /> },
        ]}
      />
      {tab === "chat" && <LullChat bridge={bridge} st={st} prefill={prefill} clearPrefill={() => setPrefill("")} onChange={refresh} />}
      {tab === "werkstatt" && <Werkstatt st={st} ask={ask} />}
      {tab === "training" && <Training st={st} />}
      {tab === "uebersicht" && <Overview st={st} />}
    </div>
  );
}

// ---------------------------------------------------------------- chat

type Line = (Ev & { n: number; eid?: string; answered?: boolean }) | { k: "feedback"; n: number; good: boolean };
interface Chat {
  id: string;
  title: string;
  updated: number;
  profile: string;
  model?: string;
  ctx: number;
  think: boolean;
  allowAll: boolean;
  lines: Line[];
}
const STORE = "lullvane-local-chats";
const ACTIVE = "lullvane-local-active";
const newChat = (from?: Chat): Chat => ({ id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), title: "Neuer Chat", updated: Date.now(), profile: from?.profile || "stark", model: from?.model, ctx: from?.ctx || 24576, think: from?.think || false, allowAll: false, lines: [] });
function loadChats(): Chat[] {
  try {
    const a = JSON.parse(localStorage.getItem(STORE) || "[]");
    if (Array.isArray(a) && a.length) return a;
  } catch {
    /* fresh */
  }
  return [newChat()];
}
function saveChats(chats: Chat[]) {
  const slim = chats.slice(0, 80).map((c) => ({ ...c, lines: c.lines.slice(-400).map((l) => ("text" in l && typeof l.text === "string" && l.text.length > 6000 ? { ...l, text: l.text.slice(0, 6000) } : l)) }));
  try {
    localStorage.setItem(STORE, JSON.stringify(slim));
  } catch {
    /* full */
  }
}

const SUGGEST = [
  "Bau mir ein Paper-Plugin: /heal heilt den Spieler, 60 s Abklingzeit. Dann auf einen Testserver und testen.",
  "Erklär mir, wie die BossEngine Phasen wechselt. Schau im Repo nach.",
  "Leg einen Paper 1.21.1 Testserver an und starte ihn.",
  "Welche Befehle hat AetherionMining, und was machen sie?",
];

function LullChat({ bridge, st, prefill, clearPrefill, onChange }: { bridge: LocalBridge; st: Status | null; prefill: string; clearPrefill: () => void; onChange: () => void }) {
  const [chats, setChats] = useState<Chat[]>(loadChats);
  const [activeId, setActiveId] = useState(() => localStorage.getItem(ACTIVE) || chats[0].id);
  const [input, setInput] = useState("");
  const [busy, setBusy] = useState(false);
  const [live, setLive] = useState<{ text: string; think: number }>({ text: "", think: 0 });
  const [fbNote, setFbNote] = useState<{ open: boolean; text: string }>({ open: false, text: "" });
  const n = useRef(Date.now());
  const box = useRef<HTMLDivElement>(null);
  const chat = chats.find((c) => c.id === activeId) || chats[0];
  const patch = (id: string, f: (c: Chat) => Chat) => setChats((all) => all.map((c) => (c.id === id ? f(c) : c)));
  const set = (p: Partial<Chat>) => patch(chat.id, (c) => ({ ...c, ...p }));

  useEffect(() => saveChats(chats), [chats]);
  useEffect(() => localStorage.setItem(ACTIVE, chat.id), [chat.id]);
  useEffect(() => {
    if (prefill) {
      setInput(prefill);
      clearPrefill();
    }
  }, [prefill]);
  useEffect(() => setBusy(!!st?.busy), [!!st?.busy]);

  useEffect(
    () =>
      bridge.onEvent((e) => {
        if (e.k === "delta") {
          setLive((l) => (e.kind === "think" ? { ...l, think: l.think + e.text.length } : { ...l, text: l.text + e.text }));
          return;
        }
        if (e.k === "begin") return setBusy(true);
        if (e.k === "end") {
          setBusy(false);
          setLive({ text: "", think: 0 });
          onChange();
          return;
        }
        if (e.k === "text" || e.k === "tool") setLive({ text: "", think: 0 });
        if (e.k === "answered") return patch(e.chat, (c) => ({ ...c, lines: c.lines.map((x) => (x.k === "ask" && x.id === e.id ? { ...x, answered: true } : x)) }));
        if (e.k === "allowall") return patch(e.chat, (c) => ({ ...c, allowAll: true, lines: c.lines.map((x) => (x.k === "ask" ? { ...x, answered: true } : x)) }));
        setChats((all) =>
          all.map((c) => {
            if (c.id !== e.chat || c.lines.some((l) => "eid" in l && l.eid === e.eid)) return c;
            const title = e.k === "user" && !c.lines.some((l) => l.k === "user") ? e.text.slice(0, 40) : c.title;
            const { chat: _c, ...ev } = e;
            return { ...c, title, updated: Date.now(), lines: [...c.lines, { ...(ev as Ev), n: ++n.current, eid: e.eid }] };
          }),
        );
      }),
    [bridge],
  );
  useEffect(() => {
    box.current?.scrollTo({ top: box.current.scrollHeight });
  }, [chat.lines, live.text]);

  const profiles = st?.profiles || [];
  const usable = profiles.filter((p) => p.installed);
  const others = (st?.models || []).filter((m) => !profiles.some((p) => p.model === m.name) && !/embed/i.test(m.name));
  const pickValue = chat.model && !profiles.some((p) => p.model === chat.model) ? "m:" + chat.model : chat.profile;

  const start = async () => {
    const prompt = input.trim();
    if (!prompt || busy) return;
    setBusy(true);
    setInput("");
    setFbNote({ open: false, text: "" });
    const r = await bridge.start({ prompt, chatId: chat.id, profile: chat.profile, model: chat.model, ctx: chat.ctx, think: chat.think, allowAll: chat.allowAll, title: chat.lines.some((l) => l.k === "user") ? chat.title : prompt.slice(0, 40) });
    if (!r.ok) {
      setBusy(false);
      patch(chat.id, (c) => ({ ...c, lines: [...c.lines, { k: "error", text: r.error || "Fehler", n: ++n.current }] }));
    }
  };
  const answer = (id: string, allow: boolean, always?: boolean) => {
    bridge.answer(id, allow, always);
    patch(chat.id, (c) => ({ ...c, ...(always ? { allowAll: true } : {}), lines: c.lines.map((x) => (x.k === "ask" && (always || x.id === id) ? { ...x, answered: true } : x)) }));
  };
  const feedback = async (good: boolean, note?: string) => {
    try {
      const r = await ws<{ text: string }>("feedback", { chat: chat.id, good, note });
      toast(r.text);
      patch(chat.id, (c) => ({ ...c, lines: [...c.lines, { k: "feedback", good, n: ++n.current }] }));
      setFbNote({ open: false, text: "" });
    } catch (e) {
      toast(e instanceof Error ? e.message : "Fehler", "err");
    }
  };
  const addChat = () => {
    const c = newChat(chat);
    setChats((all) => [c, ...all]);
    setActiveId(c.id);
  };
  const removeChat = () => {
    void ws("forget", chat.id).catch(() => undefined);
    const left = chats.filter((c) => c.id !== chat.id);
    const next = left.length ? left : [newChat(chat)];
    setChats(next);
    setActiveId(next[0].id);
  };
  const last = chat.lines[chat.lines.length - 1];
  const canRate = !busy && last && last.k === "done";

  if (st && st.ollama === "fehlt")
    return <Empty icon={<Download />} title="Ollama fehlt" text="Lull braucht Ollama (ollama.com). Es war schon mal installiert unter AppData\Local\Programs\Ollama." />;
  if (st && st.ollama === "an" && !st.models.length) return <Empty icon={<Download />} title="Kein Modell installiert" text="In Ollama ist kein Modell. Frag Claude, ob es eins für dich holen soll." />;

  return (
    <div className="chat">
      <div className="chat-bar">
        <div className="chat-pick">
          <select className="select" value={chat.id} onChange={(e) => setActiveId(e.target.value)} disabled={busy} aria-label="Chat">
            {[...chats]
              .sort((a, b) => b.updated - a.updated)
              .map((c) => (
                <option key={c.id} value={c.id}>
                  {c.title} · {new Date(c.updated).toLocaleDateString("de-DE", { day: "2-digit", month: "2-digit" })}
                </option>
              ))}
          </select>
          <Button icon={<Plus />} onClick={addChat} disabled={busy} title="Neuer Chat" className="chat-new">
            <span>Neuer Chat</span>
          </Button>
          <Button icon={<Trash2 />} onClick={removeChat} disabled={busy} aria-label="Chat löschen" title="Chat löschen" />
        </div>
        <div className="chat-opts ag-opts">
          <label className="chat-opt model" title={usable.find((p) => p.id === chat.profile)?.hint}>
            <span>Modell</span>
            <select
              className="select"
              value={pickValue}
              disabled={busy}
              aria-label="Modell"
              onChange={(e) => {
                const v = e.target.value;
                if (v.startsWith("m:")) set({ model: v.slice(2) });
                else set({ profile: v, model: undefined, ctx: profiles.find((p) => p.id === v)?.ctx || chat.ctx });
              }}
            >
              {usable.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.label} · {p.model}
                </option>
              ))}
              {others.map((m) => (
                <option key={m.name} value={"m:" + m.name}>
                  {m.name}
                </option>
              ))}
              {!usable.length && !others.length && <option value={chat.profile}>lädt…</option>}
            </select>
          </label>
          <label className="chat-opt" title="Wie viel Lull auf einmal im Kopf behält. Mehr = versteht größere Aufgaben, braucht mehr Grafikspeicher und ist langsamer.">
            <span>Gedächtnis</span>
            <select className="select" value={chat.ctx} onChange={(e) => set({ ctx: Number(e.target.value) })} disabled={busy} aria-label="Kontext">
              {(st?.ctxChoices || [8192, 16384, 32768, 65536]).map((c) => (
                <option key={c} value={c}>
                  {Math.round(c / 1024)}k
                </option>
              ))}
            </select>
          </label>
          <div className={cx("chat-opt allow-all", chat.think && "on")} title="Lull denkt vor jeder Antwort ausführlich nach. Besser bei schweren Aufgaben, aber langsamer.">
            <span>Gründlich</span>
            <Switch on={chat.think} onChange={(v) => set({ think: v })} label="Gründlich denken" />
          </div>
          <div className={cx("chat-opt allow-all", chat.allowAll && "on")} title="Lull fragt in diesem Chat nie nach, auch nicht vor Löschen oder ssh.">
            <span>Alles erlauben</span>
            <Switch on={chat.allowAll} onChange={(v) => (set({ allowAll: v }), v && busy && bridge.answer(null, true, true))} label="Alles erlauben in diesem Chat" />
          </div>
        </div>
      </div>
      <div className="chat-out ag-out" ref={box}>
        {!chat.lines.length && (
          <div className="chat-empty lull-empty">
            <Brain />
            <b>Was soll Lull machen?</b>
            <span>Sie baut Plugins, legt Testserver an, liest dein Repo und lernt mit jeder Aufgabe dazu.</span>
            <div className="lull-suggest">
              {SUGGEST.map((s) => (
                <button key={s} type="button" onClick={() => setInput(s)}>
                  {s}
                </button>
              ))}
            </div>
          </div>
        )}
        {chat.lines.map((l) => {
          if (l.k === "user") return <div key={l.n} className="ai-user">{l.text}</div>;
          if (l.k === "text")
            return (
              <div key={l.n} className="ai-bot">
                <Md text={l.text} />
              </div>
            );
          if (l.k === "tool")
            return (
              <div key={l.n} className="ag-tool">
                <b>{TOOL_NAMES[l.name] || l.name}</b> {l.text}
              </div>
            );
          if (l.k === "result") return <div key={l.n} className={cx("ag-res", l.bad && "ai-err")}>{l.text}</div>;
          if (l.k === "ask")
            return (
              <div key={l.n} className="ag-ask">
                <div>
                  <b>Darf Lull das?</b> <code>{l.text}</code>
                </div>
                {l.answered ? (
                  <span className="muted">beantwortet</span>
                ) : (
                  <div className="ai-row">
                    <Button variant="primary" icon={<Check />} onClick={() => answer(l.id, true)}>
                      Erlauben
                    </Button>
                    <Button icon={<X />} onClick={() => answer(l.id, false)}>
                      Ablehnen
                    </Button>
                    <Button variant="ghost" icon={<CheckCheck />} onClick={() => answer(l.id, true, true)}>
                      Alles erlauben
                    </Button>
                  </div>
                )}
              </div>
            );
          if (l.k === "done")
            return (
              <div key={l.n} className={cx("ai-note", !l.ok && "ai-err")}>
                {l.ok ? "Fertig" : "Angehalten" + (l.why ? ` (${l.why})` : "")} · {l.turns} Schritte · {l.tokens} Tokens · {l.tps || "?"} Tokens/s · kostenlos
              </div>
            );
          if (l.k === "feedback") return <div key={l.n} className="ai-note">{l.good ? "👍 als gutes Beispiel gespeichert, Lull orientiert sich daran" : "👎 als Lektion gemerkt, Lull bekommt sie bei jeder Aufgabe"}</div>;
          if (l.k === "error") return <div key={l.n} className="ai-err">{l.text}</div>;
          return null;
        })}
        {busy && (live.text || live.think > 0) && (
          <div className="ai-bot lull-live">
            {live.think > 0 && !live.text && <span className="muted">denkt nach… ({live.think} Zeichen)</span>}
            {live.text && <Md text={live.text} />}
          </div>
        )}
        {busy && !live.text && <span className="chat-wait">Lull arbeitet…</span>}
        {canRate && (
          <div className="lull-rate">
            {!fbNote.open ? (
              <>
                <span className="muted">Wie war das?</span>
                <Button size="sm" icon={<ThumbsUp />} onClick={() => feedback(true)} title="Wird ein Beispiel, an dem sich Lull bei ähnlichen Aufgaben orientiert">
                  Gut so
                </Button>
                <Button size="sm" icon={<ThumbsDown />} onClick={() => setFbNote({ open: true, text: "" })} title="Lull merkt sich, was falsch war">
                  Daneben
                </Button>
              </>
            ) : (
              <div className="lull-rate-form">
                <input className="input" autoFocus placeholder="Was war falsch? (z. B. 'nimm immer Adventure-Components statt ChatColor')" value={fbNote.text} onChange={(e) => setFbNote({ open: true, text: e.target.value })} onKeyDown={(e) => e.key === "Enter" && feedback(false, fbNote.text)} />
                <Button size="sm" variant="primary" onClick={() => feedback(false, fbNote.text)}>
                  Merken
                </Button>
                <Button size="sm" icon={<X />} onClick={() => setFbNote({ open: false, text: "" })} aria-label="Abbrechen" />
              </div>
            )}
          </div>
        )}
      </div>
      <div className="composer">
        <div className="composer-row">
          <textarea
            rows={2}
            value={input}
            placeholder={chat.lines.length ? "Weiter im selben Gespräch…  (Strg+Enter)" : "Aufgabe für Lull…  (Strg+Enter)"}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
                e.preventDefault();
                start();
              }
            }}
          />
          {busy ? (
            <Button className="send" onClick={() => bridge.stop()} icon={<Square />} aria-label="Stopp">
              <span>Stopp</span>
            </Button>
          ) : (
            <Button className="send" variant="primary" onClick={start} icon={<Send />} disabled={!input.trim()} aria-label="Los">
              <span>Los</span>
            </Button>
          )}
        </div>
      </div>
    </div>
  );
}

const TOOL_NAMES: Record<string, string> = {
  list_files: "Ordner",
  read_file: "Liest",
  write_file: "Schreibt",
  edit_file: "Ändert",
  search: "Sucht",
  run: "Befehl",
  new_project: "Neues Projekt",
  build: "Baut",
  server_list: "Server",
  server_create: "Neuer Testserver",
  server_action: "Server",
  server_command: "Konsole",
  server_logs: "Server-Log",
  install_to_server: "Installiert",
  hetzner_testserver: "Hetzner-Testserver",
  hetzner_run: "Hetzner",
  repo_search: "Repo-Suche",
  repo_overview: "Repo-Überblick",
  fetch_url: "Doku",
  remember: "Merkt sich",
  note_for_claude: "Notiz an Claude",
};

// ---------------------------------------------------------------- Werkstatt

interface Overview {
  projects: { name: string; dir: string; kind: string; at: number; jar: { name: string; size: number; at: number } | null }[];
  servers: { id: string; name: string; state: string; type: string; mc: string; port: number; players: number | null; own: boolean }[];
  dwError: string;
  wissen: { name: string; size: number }[];
  repoFiles: { name: string; size: number }[];
  notes: string[];
  logs: string[];
  werkstatt: string;
}

function useOverview(ms = 6000) {
  const [o, setO] = useState<Overview | null>(null);
  const load = useCallback(() => {
    ws<Overview>("overview")
      .then(setO)
      .catch(() => undefined);
  }, []);
  useEffect(() => {
    load();
    const t = setInterval(load, ms);
    return () => clearInterval(t);
  }, [load, ms]);
  return [o, load] as const;
}

function Werkstatt({ st, ask }: { st: Status | null; ask: (t: string) => void }) {
  const [o, load] = useOverview();
  const [busy, setBusy] = useState("");
  const [log, setLog] = useState<{ id: string; name: string; lines: string[] } | null>(null);
  const [build, setBuild] = useState<{ name: string; ok: boolean; text: string } | null>(null);

  useEffect(() => {
    if (!log) return;
    const t = setInterval(() => {
      ws<{ lines: string[] }>("logs", log.id)
        .then((r) => setLog((l) => (l && l.id === log.id ? { ...l, lines: r.lines } : l)))
        .catch(() => undefined);
    }, 3000);
    return () => clearInterval(t);
  }, [log?.id]);

  const act = async (key: string, fn: () => Promise<unknown>) => {
    setBusy(key);
    try {
      await fn();
    } catch (e) {
      toast(e instanceof Error ? e.message : "Fehler", "err");
    }
    setBusy("");
    load();
  };

  return (
    <div className="lull-grid">
      <Card className="lull-quick">
        <CardHead title="Schnell starten" icon={<Zap />} sub="Ein Klick gibt Lull die Aufgabe, du kannst sie vorher noch ändern." />
        <div className="lull-quick-row">
          <Button icon={<Boxes />} onClick={() => ask("Bau ein neues Paper-Plugin für 1.21.1: ")}>
            Neues Plugin
          </Button>
          <Button icon={<Server />} onClick={() => ask("Leg einen Paper 1.21.1 Testserver an, starte ihn und sag mir den Port.")}>
            Neuer Testserver
          </Button>
          <Button icon={<Network />} onClick={() => ask("Stell auf Hetzner einen Paper 1.21.1 Testserver auf, installier mein neuestes Plugin, starte ihn und sag mir die Adresse.")}>
            Testserver auf Hetzner
          </Button>
          <Button icon={<Play />} onClick={() => ask("Bau mein neuestes Projekt, installier es auf dem Testserver, starte ihn neu und prüf im Log, ob es fehlerfrei lädt.")}>
            Bauen + testen
          </Button>
          <Button icon={<Lightbulb />} onClick={() => ask("Entwirf eine Spielidee für Lullvane: ")}>
            Game Design
          </Button>
          <Button icon={<FolderOpen />} onClick={() => ws("open", ".")}>
            Werkstatt öffnen
          </Button>
        </div>
      </Card>

      <Card>
        <CardHead title="Projekte" icon={<Boxes />} sub={o ? `${o.projects.length} in der Werkstatt` : "…"} right={<Button size="sm" variant="ghost" icon={<RefreshCw />} onClick={load} aria-label="Neu laden" />} />
        {o && !o.projects.length && <p className="muted lull-pad">Noch keine. Sag Lull z. B. „Bau mir ein Plugin, das …“.</p>}
        <div className="list">
          {o?.projects.map((p) => (
            <div className="list-item" key={p.name}>
              <div className="grow">
                <div className="title">
                  {p.name} <Badge outline>{p.kind === "maven" ? "Plugin (Maven)" : p.kind === "gradle" ? "Gradle" : p.kind === "datapack" ? "Datapack" : "Ordner"}</Badge>
                </div>
                <div className="sub">{p.jar ? `${p.jar.name} · ${kb(p.jar.size)} · gebaut ${ago(p.jar.at)}` : `geändert ${ago(p.at)} · noch nicht gebaut`}</div>
              </div>
              {(p.kind === "maven" || p.kind === "gradle") && (
                <Button
                  size="sm"
                  icon={<Hammer />}
                  busy={busy === "b" + p.name}
                  onClick={() =>
                    act("b" + p.name, async () => {
                      const r = await ws<{ ok: boolean; text: string }>("build", p.name);
                      setBuild({ name: p.name, ...r });
                    })
                  }
                >
                  Bauen
                </Button>
              )}
              <Button size="sm" variant="ghost" icon={<Brain />} onClick={() => ask(`Schau dir das Projekt ${p.name} an und `)} title="Lull eine Aufgabe zu diesem Projekt geben" />
              <Button size="sm" variant="ghost" icon={<FolderOpen />} onClick={() => ws("open", "projekte/" + p.name)} aria-label="Ordner öffnen" />
            </div>
          ))}
        </div>
        {build && (
          <div className={cx("lull-build", build.ok ? "ok" : "bad")}>
            <div className="row" style={{ justifyContent: "space-between" }}>
              <b>
                {build.name}: {build.ok ? "gebaut" : "Fehler"}
              </b>
              <span className="row" style={{ gap: 6 }}>
                {!build.ok && (
                  <Button size="sm" icon={<Brain />} onClick={() => ask(`Der Build von ${build.name} schlägt fehl. Lies den Fehler, repariere den Code und bau neu, bis es klappt.`)}>
                    Lull reparieren lassen
                  </Button>
                )}
                <Button size="sm" variant="ghost" icon={<X />} onClick={() => setBuild(null)} aria-label="Schließen" />
              </span>
            </div>
            <pre>{build.text}</pre>
          </div>
        )}
      </Card>

      <Card>
        <CardHead
          title="Testserver"
          icon={<Server />}
          sub="Lokale Server über Donnerwerk"
          right={
            !st?.donnerwerk && (
              <Button size="sm" icon={<Play />} busy={busy === "dw"} onClick={() => act("dw", () => ws("donnerwerk"))}>
                Donnerwerk starten
              </Button>
            )
          }
        />
        {o?.dwError && <p className="muted lull-pad">{o.dwError}</p>}
        <div className="list">
          {o?.servers.map((s) => {
            const on = s.state === "online" || s.state === "starting";
            return (
              <div className="list-item" key={s.id}>
                <Dot tone={s.state === "online" ? "green" : s.state === "starting" || s.state === "stopping" ? "yellow" : s.state === "crashed" ? "red" : "dim"} pulse={s.state === "starting"} />
                <div className="grow">
                  <div className="title">
                    {s.name} {s.own && <Badge tone="accent">Werkstatt</Badge>}
                  </div>
                  <div className="sub">
                    {s.type} {s.mc} · Port {s.port ?? "?"} · {s.state}
                    {s.players != null ? ` · ${s.players} online` : ""}
                  </div>
                </div>
                <Button size="sm" variant="ghost" icon={<ScrollText />} onClick={() => setLog({ id: s.id, name: s.name, lines: [] })} title="Konsole ansehen" />
                {on ? (
                  <Button
                    size="sm"
                    icon={<Square />}
                    busy={busy === "s" + s.id}
                    onClick={() => {
                      if (!s.own && !confirm(`"${s.name}" ist nicht von der Werkstatt. Wirklich stoppen? Es könnten Freunde online sein.`)) return;
                      void act("s" + s.id, () => ws("server", { id: s.id, act: "stop" }));
                    }}
                  >
                    Stopp
                  </Button>
                ) : (
                  <Button size="sm" variant="primary" icon={<Play />} busy={busy === "s" + s.id} onClick={() => act("s" + s.id, () => ws("server", { id: s.id, act: "start" }))}>
                    Start
                  </Button>
                )}
              </div>
            );
          })}
        </div>
        <HetznerServers ask={ask} />
        {log && (
          <div className="lull-log">
            <div className="row" style={{ justifyContent: "space-between" }}>
              <b>Konsole · {log.name}</b>
              <span className="row" style={{ gap: 6 }}>
                <Button size="sm" icon={<Brain />} onClick={() => ask(`Lies die Konsole von "${log.name}" und sag mir, ob da Fehler sind und was sie bedeuten.`)}>
                  Lull fragen
                </Button>
                <Button size="sm" variant="ghost" icon={<X />} onClick={() => setLog(null)} aria-label="Schließen" />
              </span>
            </div>
            <pre>{log.lines.slice(-120).join("\n") || "…"}</pre>
          </div>
        )}
      </Card>
    </div>
  );
}

// Lull's sandbox on the Hetzner server (/opt/lull-tests): shown under the local test servers
function HetznerServers({ ask }: { ask: (t: string) => void }) {
  const [hz, setHz] = useState<{ ready: boolean; servers: { name: string; type: string; addr: string; state: string; mem: string }[] } | null>(null);
  const [busy, setBusy] = useState("");
  const [log, setLog] = useState<{ name: string; lines: string[] } | null>(null);
  const load = useCallback(() => {
    ws<NonNullable<typeof hz>>("hz-list")
      .then(setHz)
      .catch(() => setHz({ ready: false, servers: [] }));
  }, []);
  useEffect(() => {
    load();
    const t = setInterval(load, 15000);
    return () => clearInterval(t);
  }, [load]);
  if (!hz) return null;
  return (
    <div className="lull-hz">
      <div className="lull-hz-head">
        <Network /> <b>Auf Hetzner</b> <span className="muted">Lulls Sandkasten, Ports 25600-25619</span>
      </div>
      {!hz.ready && <p className="muted lull-pad">Noch nicht eingerichtet. Sag Lull „Stell auf Hetzner einen Testserver auf“, dann fragt die Bridge dich einmal.</p>}
      {hz.ready && !hz.servers.length && <p className="muted lull-pad">Keine Testserver auf Hetzner.</p>}
      <div className="list">
        {hz.servers.map((s) => (
          <div className="list-item" key={s.name}>
            <Dot tone={s.state === "online" ? "green" : "dim"} />
            <div className="grow">
              <div className="title">
                {s.name} <Badge tone="accent">Hetzner</Badge>
              </div>
              <div className="sub">
                {s.type} · <span className="mono">{s.addr}</span> · {s.state} · {s.mem}
              </div>
            </div>
            <Button size="sm" variant="ghost" icon={<ScrollText />} title="Konsole ansehen" onClick={async () => setLog({ name: s.name, lines: (await ws<{ lines: string[] }>("hz-logs", s.name).catch(() => ({ lines: ["(nicht lesbar)"] }))).lines })} />
            <Button
              size="sm"
              variant={s.state === "online" ? "default" : "primary"}
              icon={s.state === "online" ? <Square /> : <Play />}
              busy={busy === s.name}
              onClick={async () => {
                setBusy(s.name);
                try {
                  const r = await ws<{ ok: boolean; text: string }>("hz", { name: s.name, act: s.state === "online" ? "stop" : "start" });
                  toast(r.text, r.ok ? "ok" : "err");
                } catch (e) {
                  toast(e instanceof Error ? e.message : "Fehler", "err");
                }
                setBusy("");
                load();
              }}
            >
              {s.state === "online" ? "Stopp" : "Start"}
            </Button>
          </div>
        ))}
      </div>
      {log && (
        <div className="lull-log">
          <div className="row" style={{ justifyContent: "space-between" }}>
            <b>Konsole · {log.name} (Hetzner)</b>
            <span className="row" style={{ gap: 6 }}>
              <Button size="sm" icon={<Brain />} onClick={() => ask(`Lies die Konsole des Hetzner-Testservers "${log.name}" und sag mir, ob da Fehler sind.`)}>
                Lull fragen
              </Button>
              <Button size="sm" variant="ghost" icon={<X />} onClick={() => setLog(null)} aria-label="Schließen" />
            </span>
          </div>
          <pre>{log.lines.slice(-120).join("\n")}</pre>
        </div>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- Training

interface RepoInfo {
  present: boolean;
  hash?: string;
  date?: string;
  subject?: string;
  indexed?: { files: number; chunks: number; at: number } | null;
  path: string;
  studied: number;
  modules: string[];
}

function Training({ st }: { st: Status | null }) {
  const [o, load] = useOverview(15000);
  const [info, setInfo] = useState<RepoInfo | null>(null);
  const [job, setJob] = useState<{ kind: string; lines: string[]; running: boolean } | null>(null);
  const [withAi, setWithAi] = useState(false);
  const [open, setOpen] = useState<{ file: string; text: string; edit: boolean } | null>(null);
  const [examples, setExamples] = useState<{ i: number; at: string; prompt: string; steps: number; model: string }[]>([]);
  const logBox = useRef<HTMLPreElement>(null);

  const loadInfo = useCallback(() => {
    ws<RepoInfo>("repo-info")
      .then(setInfo)
      .catch(() => undefined);
    ws<typeof examples>("examples")
      .then(setExamples)
      .catch(() => undefined);
  }, []);
  useEffect(() => {
    loadInfo();
    ws<{ kind: string; lines: string[]; running: boolean } | null>("job")
      .then((j) => j && setJob(j))
      .catch(() => undefined);
    return lull()!.onJob((j) => {
      setJob((cur) => ({ kind: j.kind, running: j.running, lines: [...(cur && cur.kind === j.kind ? cur.lines : []), j.line].slice(-200) }));
      if (!j.running) {
        loadInfo();
        load();
      }
    });
  }, [loadInfo, load]);
  useEffect(() => {
    logBox.current?.scrollTo({ top: logBox.current.scrollHeight });
  }, [job?.lines.length]);

  const run = async (action: string, arg?: unknown) => {
    try {
      setJob({ kind: "…", lines: [], running: true });
      await ws(action, arg);
    } catch (e) {
      setJob(null);
      toast(e instanceof Error ? e.message : "Fehler", "err");
    }
  };
  const view = async (file: string, edit: boolean) => {
    try {
      const r = await ws<{ text: string }>("read", "wissen/" + file);
      setOpen({ file, text: r.text, edit });
    } catch (e) {
      toast(e instanceof Error ? e.message : "Fehler", "err");
    }
  };

  return (
    <div className="lull-grid">
      <Banner icon={<GraduationCap />} tone="accent">
        <b>So lernt Lull.</b> Die Gewichte eines 27-Milliarden-Modells nachzutrainieren geht auf einer AMD-Karte unter Windows praktisch nicht (dafür bräuchte man gemietete Profi-GPUs). Lull lernt deshalb wie ein neuer Kollege: Sie bekommt dein Repo zum Nachschlagen, Steckbriefe jedes Moduls, Lektionen aus ihren Fehlern und deine 👍-Beispiele. Das alles bekommt sie bei jeder Aufgabe mit. Die 👍-Beispiele sind auch genau das Material, mit dem man später ein echtes Feintuning machen könnte.
      </Banner>

      <Card>
        <CardHead title="Dein Repo" icon={<Network />} sub="aetherion-plugins, Lulls eigene Kopie (nur zum Lesen)" />
        <div className="lull-pad">
          {info?.present ? (
            <p>
              Stand <b className="mono">{info.hash}</b> vom {info.date}: {info.subject}
              <br />
              <span className="muted">
                {info.modules.length} Module · {info.studied ? `studiert ${ago(info.studied)}` : "noch nicht studiert"}
                {info.indexed ? ` · Code-Suche: ${info.indexed.files} Dateien` : ""}
              </span>
            </p>
          ) : (
            <p className="muted">Lull hat noch keine Kopie. „Repo holen“ lädt den neuesten Stand von main (deine Arbeitsordner bleiben unberührt).</p>
          )}
          <div className="row wrap" style={{ gap: 8 }}>
            <Button icon={<RefreshCw />} disabled={job?.running} onClick={() => run("repo-refresh")}>
              {info?.present ? "Repo aktualisieren" : "Repo holen"}
            </Button>
            <Button variant="primary" icon={<BookOpen />} disabled={job?.running || !info?.present} onClick={() => run("study", { ai: withAi, profile: "schnell" })}>
              Repo studieren
            </Button>
            <span className="chat-opt allow-all" title="Lull liest zusätzlich die wichtigsten Klassen jedes Moduls und schreibt in eigenen Worten auf, wie es funktioniert. Dauert ein paar Minuten, die Grafikkarte ist dann voll beschäftigt.">
              <span>mit KI-Zusammenfassung</span>
              <Switch on={withAi} onChange={setWithAi} label="mit KI-Zusammenfassung" />
            </span>
            {job?.running && (
              <Button icon={<Square />} onClick={() => ws("job-stop")}>
                Abbrechen
              </Button>
            )}
          </div>
        </div>
        {job && (
          <pre className="lull-joblog" ref={logBox}>
            {job.kind}
            {"\n"}
            {job.lines.join("\n")}
            {job.running ? "\n…" : ""}
          </pre>
        )}
      </Card>

      <Card>
        <CardHead title="Wissen" icon={<BookOpen />} sub="Bekommt Lull bei jeder Aufgabe mit. Du (oder Claude) kannst es hier ändern." />
        <div className="list">
          {o?.wissen.map((w) => (
            <div className="list-item" key={w.name}>
              <div className="grow">
                <div className="title">{w.name}</div>
                <div className="sub">{kb(w.size)}</div>
              </div>
              <Button size="sm" variant="ghost" onClick={() => view(w.name, false)}>
                Lesen
              </Button>
              <Button size="sm" onClick={() => view(w.name, true)}>
                Bearbeiten
              </Button>
            </div>
          ))}
        </div>
        {!!o?.repoFiles.length && (
          <details className="lull-details">
            <summary>Steckbriefe der Module ({o.repoFiles.length})</summary>
            <div className="lull-chips">
              {o.repoFiles.map((f) => (
                <button key={f.name} type="button" onClick={() => view(f.name, false)}>
                  {f.name.replace(/^repo\//, "").replace(/\.md$/, "")}
                </button>
              ))}
            </div>
          </details>
        )}
      </Card>

      {open && (
        <Card className="lull-editor">
          <CardHead
            title={open.file}
            icon={<ScrollText />}
            right={
              <span className="row" style={{ gap: 6 }}>
                {open.edit && (
                  <Button
                    size="sm"
                    variant="primary"
                    onClick={async () => {
                      try {
                        await ws("save", { file: open.file, text: open.text });
                        toast("Gespeichert. Lull nutzt es ab der nächsten Aufgabe.");
                        load();
                      } catch (e) {
                        toast(e instanceof Error ? e.message : "Fehler", "err");
                      }
                    }}
                  >
                    Speichern
                  </Button>
                )}
                <Button size="sm" variant="ghost" icon={<X />} onClick={() => setOpen(null)} aria-label="Schließen" />
              </span>
            }
          />
          {open.edit ? <textarea className="input lull-textarea" value={open.text} onChange={(e) => setOpen({ ...open, text: e.target.value })} spellCheck={false} /> : <pre className="lull-read">{open.text}</pre>}
        </Card>
      )}

      <Card>
        <CardHead title="Gute Beispiele" icon={<ThumbsUp />} sub={`${examples.length} gesammelt · 👍 im Chat fügt eins hinzu`} />
        {!examples.length && <p className="muted lull-pad">Noch keine. Wenn Lull etwas richtig gut gemacht hat: im Chat auf „Gut so“.</p>}
        <div className="list">
          {examples
            .slice()
            .reverse()
            .map((e) => (
              <div className="list-item" key={e.i}>
                <div className="grow">
                  <div className="title">{e.prompt.slice(0, 110)}</div>
                  <div className="sub">
                    {new Date(e.at).toLocaleDateString("de-DE")} · {e.model} · {e.steps} Schritte
                  </div>
                </div>
                <Button
                  size="sm"
                  variant="ghost"
                  icon={<Trash2 />}
                  aria-label="Löschen"
                  onClick={async () => {
                    await ws("example-delete", e.i).catch(() => undefined);
                    loadInfo();
                  }}
                />
              </div>
            ))}
        </div>
      </Card>

      <Card>
        <CardHead title="Notizen an Claude" icon={<MessageSquare />} sub="Was Lull nicht allein schafft, landet hier. Claude liest es." />
        {!o?.notes.length && <p className="muted lull-pad">Keine.</p>}
        <div className="lull-chips lull-pad">
          {o?.notes.map((n) => (
            <button
              key={n}
              type="button"
              onClick={async () => {
                const r = await ws<{ text: string }>("read", "an-claude/" + n).catch(() => null);
                if (r) setOpen({ file: "../an-claude/" + n, text: r.text, edit: false });
              }}
            >
              {n.replace(/\.md$/, "")}
            </button>
          ))}
        </div>
        {st && <p className="muted lull-pad small">Werkstatt: {st.werkstatt}</p>}
      </Card>
    </div>
  );
}

// ---------------------------------------------------------------- how she works + numbers

interface Stats {
  runs: number;
  ok: number;
  tools: Record<string, number>;
  tokens: number;
  tps: number;
  asks: number;
  blocked: number;
  examples: number;
  lessons: number;
  days: { day: string; runs: number }[];
}

function Overview({ st }: { st: Status | null }) {
  const [s, setS] = useState<Stats | null>(null);
  const [o] = useOverview(20000);
  const [proto, setProto] = useState<{ name: string; text: string } | null>(null);
  useEffect(() => {
    ws<Stats>("stats")
      .then(setS)
      .catch(() => undefined);
  }, []);
  const tools = s ? Object.entries(s.tools).sort((a, b) => b[1] - a[1]) : [];
  const maxTool = tools[0]?.[1] || 1;
  const steps: [ReactNode, string, string][] = [
    [<MessageSquare />, "Deine Aufgabe", "im Chat oder per Schnellstart"],
    [<BookOpen />, "Wissen dazu", "Regeln, Lektionen, passende 👍-Beispiele, Repo-Überblick"],
    [<Cpu />, "Modell auf deiner GPU", "Ollama · Qwen · ROCm auf der RX 9060 XT"],
    [<Hammer />, "Werkzeuge", "Dateien, PowerShell, Maven, Donnerwerk-Testserver, Repo-Suche, Doku"],
    [<RefreshCw />, "Prüfen und weiter", "bis zu 40 Schritte: bauen, Fehler lesen, reparieren, testen"],
    [<ScrollText />, "Ergebnis + Protokoll", "jede Runde in werkstatt\\protokoll – Claude liest mit"],
  ];
  return (
    <div className="lull-grid">
      <Card className="lull-flow-card">
        <CardHead title="So arbeitet Lull" icon={<Workflow />} />
        <div className="lull-flow">
          {steps.map(([icon, title, text], i) => (
            <Fragment key={title}>
              {i > 0 && <span className="lull-arrow" aria-hidden />}
              <div className="lull-step">
                <span className="icon-tile sm accent">{icon}</span>
                <b>{title}</b>
                <span>{text}</span>
              </div>
            </Fragment>
          ))}
        </div>
        <p className="muted lull-pad small">
          Sicherheit: Geheimnisse (Schlüssel, Zugänge, .ssh, api.json, Wallet) sind gesperrt, egal was im Prompt steht. Löschen, ssh, git push, Deploy und das Stoppen deiner echten Server fragt sie vorher, außer du schaltest „Alles erlauben“ für einen Chat ein. Der Live-Server auf Hetzner ist für sie tabu.
        </p>
      </Card>

      <div className="grid lull-stats">
        <Card>
          <Stat label="Aufgaben (30 Tage)" value={s?.runs ?? "–"} hint={s && s.runs ? `${Math.round((s.ok / s.runs) * 100)} % fertig geworden` : undefined} />
        </Card>
        <Card>
          <Stat label="Tempo" value={s?.tps || st?.lastSpeed?.tps || "–"} unit="Tokens/s" hint="ein Token ≈ ¾ Wort" />
        </Card>
        <Card>
          <Stat label="Gelernt" value={(s?.lessons ?? 0) + (s?.examples ?? 0)} hint={`${s?.lessons ?? 0} Lektionen · ${s?.examples ?? 0} Beispiele`} />
        </Card>
        <Card>
          <Stat label="Rückfragen" value={s?.asks ?? "–"} hint={`${s?.blocked ?? 0}× Geheimnis gesperrt`} />
        </Card>
      </div>

      <Card>
        <CardHead title="Modelle auf deinem PC" icon={<Cpu />} sub="in Ollama installiert" />
        <div className="list">
          {st?.models.map((m) => {
            const prof = st.profiles.find((p) => p.model === m.name);
            const ld = st.loaded.find((l) => l.name === m.name);
            return (
              <div className="list-item" key={m.name}>
                <div className="grow">
                  <div className="title">
                    {m.name} {prof && <Badge tone="accent">{prof.label}</Badge>} {ld && <Badge tone="green">geladen · {gb(ld.vram)} VRAM</Badge>}
                  </div>
                  <div className="sub">
                    {gb(m.size)} · {m.params} · {m.quant}
                    {prof ? " · " + prof.hint : ""}
                  </div>
                </div>
              </div>
            );
          })}
          {st && st.ollama !== "an" && <p className="muted lull-pad">Ollama schläft. Es startet bei der ersten Aufgabe von selbst.</p>}
        </div>
      </Card>

      <Card>
        <CardHead title="Welche Werkzeuge sie nutzt" icon={<Hammer />} />
        {!tools.length && <p className="muted lull-pad">Noch nichts. Gib ihr eine Aufgabe.</p>}
        <div className="lull-bars lull-pad">
          {tools.map(([name, n]) => (
            <div key={name} className="lull-bar">
              <span>{TOOL_NAMES[name] || name}</span>
              <i style={{ width: `${(n / maxTool) * 100}%` }} />
              <b className="num">{n}</b>
            </div>
          ))}
        </div>
      </Card>

      <Card>
        <CardHead title="Protokolle" icon={<ScrollText />} sub="Alles, was Lull getan hat, Tag für Tag" right={<Button size="sm" variant="ghost" icon={<FolderOpen />} onClick={() => ws("open", "protokoll")} aria-label="Ordner öffnen" />} />
        <div className="lull-chips lull-pad">
          {o?.logs.map((l) => (
            <button
              key={l}
              type="button"
              className={proto?.name === l ? "on" : ""}
              onClick={async () => {
                const r = await ws<{ text: string }>("read", "protokoll/" + l).catch(() => null);
                if (r) setProto({ name: l, text: r.text });
              }}
            >
              {l.replace(/\.md$/, "")}
            </button>
          ))}
          {!o?.logs.length && <span className="muted">Noch keine.</span>}
        </div>
        {proto && <pre className="lull-read">{proto.text}</pre>}
      </Card>
    </div>
  );
}
