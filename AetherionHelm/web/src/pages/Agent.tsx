import { Bot, Check, CheckCheck, Folder, Plus, Send, Square, Trash2, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { MODELS } from "../lib/ai";
import { Button, Empty, PageHead, Switch } from "../components/ui";
import { PhoneLink } from "../components/SyncLogin";
import { ChatTitle } from "../components/ChatTitle";
import { remoteAgent, useChatSync, useCode, type RemoteEv } from "../lib/sync";
import { cx } from "../components/ui";
import { locale } from "../lib/i18n";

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
  start(req: { prompt: string; model: string; budget: number; effort: string; cwd?: string; sessionId?: string | null; chatId?: string; title?: string; allowAll?: boolean }): Promise<{ ok: boolean; error?: string }>;
  answer(id: string | null, allow: boolean, always?: boolean): void;
  stop(): void;
  onEvent(fn: (e: Ev) => void): () => void;
}
const agent = (): AgentBridge | undefined => (window as unknown as { lullvaneAI?: { agent?: AgentBridge } }).lullvaneAI?.agent;

type Line = Ev & { n: number; eid?: string; answered?: boolean };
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
  deleted?: boolean;
  /** "Allow everything": the Agent asks nothing in this chat */
  allowAll?: boolean;
}
const money = (v: number) => "$" + v.toFixed(v < 1 ? 3 : 2);
const PRESETS = [2, 5, 10, 25, 50, 100, 250, 500];
const EFFORTS: [string, string][] = [
  ["low", "Low"],
  ["medium", "Medium"],
  ["high", "High"],
  ["xhigh", "Very high"],
  ["max", "Max"],
];
const AGENT_MODELS = MODELS.filter((m) => m.id !== "claude-haiku-5-5");
const STORE = "lullvane-agent-chats";
const ACTIVE = "lullvane-agent-active";
const DEFAULT_CWD = "C:\\Users\\Robbi\\IdeaProjects";

const newChat = (from?: Chat, id?: string): Chat => ({
  id: id || Date.now().toString(36) + Math.random().toString(36).slice(2, 6),
  title: "New chat",
  updated: Date.now(),
  cwd: from?.cwd || DEFAULT_CWD,
  model: from?.model || "claude-opus-5-5",
  budget: from?.budget || 5,
  effort: from?.effort || "high",
  allowAll: false, // per chat: a new chat asks again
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
  const local = useRef(agent()).current;
  const remote = useRef(remoteAgent()).current;
  const code = useCode();
  const bridge: AgentBridge | undefined = local || (code ? (remote as unknown as AgentBridge) : undefined);
  const [chats, setChats] = useState<Chat[]>(loadChats);
  const [activeId, setActiveId] = useState(() => {
    const id = localStorage.getItem(ACTIVE);
    return chats.some((c) => c.id === id && !c.deleted) ? (id as string) : (chats.find((c) => !c.deleted) || chats[0]).id;
  });
  const [busy, setBusy] = useState(false);
  const [hostOnline, setHostOnline] = useState(true);
  const [input, setInput] = useState("");
  const runChat = useRef<string>("");
  const startedAt = useRef(0);
  const n = useRef(Date.now());
  const box = useRef<HTMLDivElement>(null);
  const visible = chats.filter((c) => !c.deleted);
  const fallback = useRef(newChat()).current;
  const chat = visible.find((c) => c.id === activeId) || visible[0] || fallback;
  const lines = chat.lines;
  const patch = (id: string, f: (c: Chat) => Chat) => setChats((all) => all.map((c) => (c.id === id ? f(c) : c)));
  const set = (p: Partial<Chat>) => patch(chat.id, (c) => ({ ...c, ...p }));

  useEffect(() => saveChats(chats), [chats]);
  // A fresh empty chat never hides real work: when chats arrive from the other device (e.g. right after linking the phone),
  // the newest chat with content opens, until a chat was picked or made here by hand.
  const picked = useRef(false);
  useEffect(() => {
    if (picked.current || chat.lines.length) return;
    const best = visible.filter((c) => c.lines.length).sort((a, b) => b.updated - a.updated)[0];
    if (best) setActiveId(best.id);
  }, [chats]);
  useEffect(() => localStorage.setItem(ACTIVE, chat.id), [chat.id]);
  useEffect(() => {
    if (!visible.length) setChats((all) => [newChat(), ...all]);
  }, [visible.length]);
  useChatSync("agent", chats, setChats);

  // Events come from the agent on this PC, or (on the phone) through the server from the PC. Both carry the chat they belong to.
  useEffect(() => {
    const handle = (e: RemoteEv) => {
      if (e.k === "end") return setBusy(false);
      if (e.k === "begin") return setBusy(true);
      const id = e.chat || runChat.current;
      if (!id) return;
      if (e.k === "answered") return patch(id, (c) => ({ ...c, lines: c.lines.map((x) => (x.k === "ask" && x.id === e.id ? { ...x, answered: true } : x)) }));
      if (e.k === "allowall") return patch(id, (c) => ({ ...c, allowAll: true, updated: Date.now(), lines: c.lines.map((x) => (x.k === "ask" ? { ...x, answered: true } : x)) }));
      const ev = e as unknown as Ev;
      setChats((all) => {
        let list = all;
        if (!list.some((c) => c.id === id)) {
          if (ev.k !== "user") return all; // a chat this device does not know yet arrives through the chat sync
          list = [newChat(undefined, id), ...list];
        }
        return list.map((c) => {
          if (c.id !== id || (e.eid && c.lines.some((l) => l.eid === e.eid))) return c;
          const title = ev.k === "user" && !c.lines.some((l) => l.k === "user") ? ev.text.slice(0, 40) : c.title;
          return { ...c, title, updated: Date.now(), session: ev.k === "done" && ev.sessionId ? ev.sessionId : c.session, lines: [...c.lines, { ...ev, n: ++n.current, eid: e.eid }] };
        });
      });
    };
    if (local) return local.onEvent(handle as unknown as (e: Ev) => void);
    if (code)
      return remote.onEvent(handle, (s) => {
        setHostOnline(s.hostOnline);
        setBusy((prev) => (s.busy ? true : Date.now() - startedAt.current < 8000 ? prev : false));
      });
  }, [!!local, code]);
  useEffect(() => {
    box.current?.scrollTo({ top: box.current.scrollHeight });
  }, [lines]);

  if (!bridge) {
    return (
      <div className="page">
        <PageHead title={<ChatTitle page="agent" />} sub="Claude works for you, with your key" />
        <Empty icon={<Bot />} title="The Agent runs on your PC" text="Type the code from your PC once, then you can steer it from here and see the chats." />
        <div className="link-solo">
          <PhoneLink />
        </div>
      </div>
    );
  }

  const start = async () => {
    const prompt = input.trim();
    if (!prompt || busy) return;
    setBusy(true);
    startedAt.current = Date.now();
    setInput("");
    runChat.current = chat.id;
    // keep the chat as it is now on the PC too: make sure it exists in the synced list before the run starts
    patch(chat.id, (c) => ({ ...c, updated: Date.now() }));
    const r = await bridge.start({ prompt, model: chat.model, budget: chat.budget, effort: chat.effort, cwd: chat.cwd, sessionId: chat.session, chatId: chat.id, title: chat.lines.some((l) => l.k === "user") ? chat.title : prompt.slice(0, 40), allowAll: !!chat.allowAll });
    if (!r.ok) {
      setBusy(false);
      patch(chat.id, (c) => ({ ...c, lines: [...c.lines, { k: "error", text: r.error || "Error", n: ++n.current }] }));
    }
  };
  const answer = (id: string, allow: boolean, always?: boolean) => {
    bridge.answer(id, allow, always);
    patch(chat.id, (c) => ({ ...c, ...(always ? { allowAll: true, updated: Date.now() } : {}), lines: c.lines.map((x) => (x.k === "ask" && (always || x.id === id) ? { ...x, answered: true } : x)) }));
  };
  // the switch also reaches a run that is already going (turning it off counts from the next task on)
  const setAllowAll = (on: boolean) => {
    set({ allowAll: on, updated: Date.now() });
    if (on && busy && runChat.current === chat.id) bridge.answer(null, true, true);
  };
  const addChat = () => {
    picked.current = true;
    const c = newChat(chat);
    setChats((all) => [c, ...all]);
    setActiveId(c.id);
  };
  const removeChat = () => {
    const left = visible.filter((c) => c.id !== chat.id);
    const fresh = left.length ? null : newChat(chat);
    setChats((all) => [...(fresh ? [fresh] : []), ...all.map((c) => (c.id === chat.id ? { ...c, deleted: true, updated: Date.now(), lines: [] } : c))]);
    setActiveId((fresh || left[0]).id);
  };
  const preset = PRESETS.includes(chat.budget);

  return (
    <div className="page chat-page">
      <PageHead title={<ChatTitle page="agent" />} sub={chat.allowAll ? "Claude Code on your PC, with your API key. In this chat everything is allowed: it asks nothing." : "Claude Code on your PC, with your API key. Only asks before deploys, restarts, deletes and force-pushes."} actions={<PhoneLink compact />} />
      <div className="chat">
        {!local && !hostOnline && <div className="chat-alert">Your PC is not reachable right now. The Bridge must be open there.</div>}
        <div className="chat-bar">
          <div className="chat-pick">
            <select
              className="select"
              value={chat.id}
              onChange={(e) => {
                picked.current = true;
                setActiveId(e.target.value);
              }}
              disabled={busy}
              aria-label="Chat"
            >
              {[...visible]
                .sort((a, b) => b.updated - a.updated)
                .map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.title} · {new Date(c.updated).toLocaleDateString(locale, { day: "2-digit", month: "2-digit" })}
                  </option>
                ))}
            </select>
            <Button icon={<Plus />} onClick={addChat} disabled={busy} title="New chat" className="chat-new">
              <span>New chat</span>
            </Button>
            <Button icon={<Trash2 />} onClick={removeChat} disabled={busy} aria-label="Delete chat" title="Delete chat" />
          </div>
          <div className="chat-opts ag-opts">
            <label className="chat-opt model">
              <span>Model</span>
              <select className="select" value={chat.model} onChange={(e) => set({ model: e.target.value })} disabled={busy} aria-label="Model">
                {AGENT_MODELS.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.label}
                  </option>
                ))}
              </select>
            </label>
            <label className="chat-opt">
              <span>Effort</span>
              <select className="select" value={chat.effort} onChange={(e) => set({ effort: e.target.value })} disabled={busy} aria-label="Effort">
                {EFFORTS.map(([v, l]) => (
                  <option key={v} value={v}>
                    {l}
                  </option>
                ))}
              </select>
            </label>
            <label className="chat-opt">
              <span>Limit</span>
              <select className="select" value={preset ? chat.budget : "own"} onChange={(e) => set({ budget: e.target.value === "own" ? 75 : Number(e.target.value) })} disabled={busy} aria-label="Limit">
                {PRESETS.map((b) => (
                  <option key={b} value={b}>
                    ${b}
                  </option>
                ))}
                <option value="own">custom amount</option>
              </select>
            </label>
            {!preset && (
              <label className="chat-opt">
                <span>Amount in $</span>
                <input className="input" type="number" min={1} max={5000} step={1} value={chat.budget} onChange={(e) => set({ budget: Math.max(1, Math.min(5000, Number(e.target.value) || 1)) })} disabled={busy} aria-label="Limit in dollars" />
              </label>
            )}
            <div className={cx("chat-opt allow-all", chat.allowAll && "on")} title="In this chat the Agent never asks, not even before a deploy, restart, delete or force-push.">
              <span>Allow everything</span>
              <Switch on={!!chat.allowAll} onChange={setAllowAll} label="Allow everything in this chat" />
            </div>
          </div>
        </div>
        <div className="chat-out ag-out" ref={box}>
          {!lines.length && (
            <div className="chat-empty">
              <Bot />
              <b>Describe the task</b>
              <span>For example: "Polish the bosses" or "Check the latest server logs on Hetzner".</span>
            </div>
          )}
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
                    <b>May I do this?</b> <code>{l.text}</code>
                  </div>
                  {l.answered ? (
                    <span className="muted">answered</span>
                  ) : (
                    <div className="ai-row">
                      <Button variant="primary" icon={<Check />} onClick={() => answer(l.id, true)}>
                        Allow
                      </Button>
                      <Button icon={<X />} onClick={() => answer(l.id, false)}>
                        Deny
                      </Button>
                      <Button variant="ghost" icon={<CheckCheck />} onClick={() => answer(l.id, true, true)} title="From now on the Agent asks nothing in this chat">
                        Allow everything
                      </Button>
                    </div>
                  )}
                </div>
              );
            if (l.k === "done")
              return (
                <div key={l.n} className={cx("ai-note", !l.ok && "ai-err")}>
                  {l.ok ? "Done" : "Stopped (" + (l.why || "error") + ")"} · {l.turns ?? 0} steps · about {money(l.cost ?? 0)}
                </div>
              );
            if (l.k === "error") return <div key={l.n} className="ai-err">{l.text}</div>;
            return null;
          })}
          {busy && <span className="chat-wait">Claude is working…</span>}
        </div>
        <div className="composer">
          <label className="composer-line" title="Working folder on the PC">
            <Folder />
            <input value={chat.cwd} onChange={(e) => set({ cwd: e.target.value })} disabled={busy || !!chat.session} aria-label="Folder" spellCheck={false} />
          </label>
          <div className="composer-row">
            <textarea
              rows={2}
              value={input}
              placeholder={chat.session ? "Continue the same conversation…" : "Task…"}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
                  e.preventDefault();
                  start();
                }
              }}
            />
            {busy ? (
              <Button className="send" onClick={() => bridge.stop()} icon={<Square />} aria-label="Stop">
                <span>Stop</span>
              </Button>
            ) : (
              <Button className="send" variant="primary" onClick={start} icon={<Send />} disabled={!input.trim()} aria-label="Go">
                <span>Go</span>
              </Button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
