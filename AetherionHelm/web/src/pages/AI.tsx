import { KeyRound, Paperclip, Plus, Send, Square, Sparkles, Trash2 } from "lucide-react";
import { Fragment, useEffect, useRef, useState, type ReactNode } from "react";
import { addSpent, friendlyError, getBackend, MODELS, spent, TASKS, type AiTask, type Turn } from "../lib/ai";
import { Button, Card, Empty, PageHead } from "../components/ui";
import { PhoneLink } from "../components/SyncLogin";
import { ChatTitle } from "../components/ChatTitle";
import { useChatSync } from "../lib/sync";
import { cx } from "../components/ui";
import { locale } from "../lib/i18n";

/** Chats made before the English switch carry the German default title. */
const isNewTitle = (s: string) => s === "New chat" || s === "Neuer Chat";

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

interface Chat {
  id: string;
  title: string;
  updated: number;
  taskId: string;
  model: string;
  turns: Turn[];
  deleted?: boolean;
}
const STORE = "lullvane-ai-chats";
const ACTIVE = "lullvane-ai-active";
const newChat = (taskId = TASKS[0].id, model = "claude-opus-5-5"): Chat => ({ id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), title: "New chat", updated: Date.now(), taskId, model, turns: [] });
function loadChats(): Chat[] {
  try {
    const a = JSON.parse(localStorage.getItem(STORE) || "[]");
    if (Array.isArray(a) && a.length) return a;
  } catch {
    /* start fresh */
  }
  return [newChat()];
}
function saveChats(chats: Chat[]) {
  // Attached files are sent once and not kept; long texts are cut so storage stays small.
  const slim = chats.slice(0, 60).map((c) => ({ ...c, turns: c.turns.map((t) => (t.text.length > 20000 ? { ...t, text: t.text.slice(0, 20000) } : t)) }));
  try {
    localStorage.setItem(STORE, JSON.stringify(slim));
  } catch {
    /* storage full: keep working without saving */
  }
}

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
        <h3>Enter your Anthropic key</h3>
        <p className="muted">
          {backend.kind === "windows"
            ? "The key is stored only on this PC, encrypted by Windows, and only the app itself reads it."
            : "The key is stored only on this phone, in the app's private storage."}{" "}
          It never goes to the panel server or to GitHub. When you save it, it is tested once, free of charge. You can get a key at console.anthropic.com under API Keys.
        </p>
        <input className="input" type="password" autoComplete="off" spellCheck={false} placeholder="sk-ant-api…" value={key} onChange={(e) => setKey(e.target.value)} onKeyDown={(e) => e.key === "Enter" && key && save()} />
        {err && <div className="ai-err">{err}</div>}
        <Button variant="primary" busy={busy} disabled={!key} onClick={save} icon={<KeyRound />}>
          Save and test
        </Button>
      </div>
    </Card>
  );
}

export function AI() {
  const backend = useRef(getBackend()).current;
  const [hint, setHint] = useState<string | null | undefined>(undefined); // undefined = loading
  const [chats, setChats] = useState<Chat[]>(loadChats);
  const [activeId, setActiveId] = useState(() => {
    const id = localStorage.getItem(ACTIVE);
    return chats.some((c) => c.id === id) ? (id as string) : chats[0].id;
  });
  const visible = chats.filter((c) => !c.deleted);
  const fallback = useRef(newChat()).current;
  const chat = visible.find((c) => c.id === activeId) || visible[0] || fallback;
  const task: AiTask = TASKS.find((t) => t.id === chat.taskId) || TASKS[0];
  const model = chat.model;
  const turns = chat.turns;
  const patch = (id: string, f: (c: Chat) => Chat) => setChats((all) => all.map((c) => (c.id === id ? f(c) : c)));
  const setModel = (m: string) => patch(chat.id, (c) => ({ ...c, model: m }));
  const setTurns = (t: Turn[], id = chat.id) =>
    patch(id, (c) => ({ ...c, turns: t, updated: Date.now(), title: isNewTitle(c.title) && t[0] ? t[0].text.slice(0, 40) : c.title }));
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
  useEffect(() => saveChats(chats), [chats]);
  useEffect(() => {
    if (!visible.length) setChats((all) => [newChat(), ...all]);
  }, [visible.length]);
  useChatSync("ai", chats, setChats);
  // An empty fresh chat never hides real ones: when chats arrive from the other device, the newest one with content opens,
  // until a chat was picked or made here by hand.
  const picked = useRef(false);
  useEffect(() => {
    if (picked.current || chat.turns.length) return;
    const best = visible.filter((c) => c.turns.length).sort((a, b) => b.updated - a.updated)[0];
    if (best) setActiveId(best.id);
  }, [chats]);
  useEffect(() => localStorage.setItem(ACTIVE, chat.id), [chat.id]);
  useEffect(() => {
    out.current?.scrollTo({ top: out.current.scrollHeight });
  }, [turns, live]);

  if (!backend) {
    return (
      <div className="page">
        <PageHead title={<ChatTitle page="ki" />} sub="Your own tasks, run with your Anthropic key" />
        <Empty icon={<Sparkles />} title="App only" text="The key can only be stored safely in the Windows or Android Bridge. In a normal browser this page is switched off." />
      </div>
    );
  }

  const reset = () => {
    setLive("");
    setNote(null);
    setFile(null);
    setInput("");
  };
  const pick = (t: AiTask) => {
    if (busy) return;
    picked.current = true;
    reset();
    if (!chat.turns.length) return patch(chat.id, (c) => ({ ...c, taskId: t.id }));
    const c = newChat(t.id, chat.model);
    setChats((all) => [c, ...all]);
    setActiveId(c.id);
  };
  const addChat = () => {
    if (busy) return;
    picked.current = true;
    reset();
    const c = newChat(chat.taskId, chat.model);
    setChats((all) => [c, ...all]);
    setActiveId(c.id);
  };
  const removeChat = () => {
    if (busy) return;
    reset();
    const left = visible.filter((c) => c.id !== chat.id);
    const fresh = left.length ? null : newChat(chat.taskId, chat.model);
    setChats((all) => [...(fresh ? [fresh] : []), ...all.map((c) => (c.id === chat.id ? { ...c, deleted: true, updated: Date.now(), turns: [] } : c))]);
    setActiveId((fresh || left[0]).id);
  };

  const send = async () => {
    let text = input.trim();
    if (task.kind === "file") {
      if (!file) return;
      text = text || "Check this file.";
    } else if (!text) return;
    if (busy) return;
    const cid = chat.id;
    const next: Turn[] = [...turns, { role: "user", text }];
    setTurns(next, cid);
    setInput("");
    setLive("");
    setNote(null);
    setBusy(true);
    const ac = new AbortController();
    abort.current = ac;
    let acc = "";
    try {
      const r = await backend.run({ model, system: task.system, turns: next, attachment: file, signal: ac.signal, onText: (t) => setLive((acc += t)) });
      setTurns([...next, { role: "assistant", text: r.text || acc }], cid);
      setLive("");
      addSpent(r.costUsd);
      setTotal(spent());
      setNote({ text: `This request: about ${money(r.costUsd)}${r.truncated ? ". The answer was cut off at the limit." : ""}`, err: r.truncated });
    } catch (e) {
      setTurns(next.slice(0, -1), cid); // let the user fix and resend
      setInput(text);
      setLive("");
      setNote({ err: true, text: ac.signal.aborted ? "Cancelled." : friendlyError(e) });
    }
    abort.current = null;
    setBusy(false);
  };

  return (
    <div className="page chat-page">
      <PageHead
        title={<ChatTitle page="ki" />}
        sub={hint ? `Key ${hint} · about ${money(total)} so far (estimate, your own API credit)` : "Your own tasks, run with your Anthropic key"}
        actions={hint ? <PhoneLink compact /> : undefined}
      />
      {hint === undefined ? null : !hint ? (
        <KeyForm backend={backend} onSaved={refresh} />
      ) : (
        <div className="chat">
          <div className="chat-bar">
            <div className="chat-pick">
              <select className="select" value={chat.id} onChange={(e) => ((picked.current = true), reset(), setActiveId(e.target.value))} disabled={busy} aria-label="Chat">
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
            <div className="chat-opts ai-opts">
              <label className="chat-opt model">
                <span>Model</span>
                <select className="select" value={model} onChange={(e) => setModel(e.target.value)} disabled={busy} aria-label="Model">
                  {MODELS.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.label}
                    </option>
                  ))}
                </select>
              </label>
              <div className="chat-opt grow">
                <span>Task</span>
                <div className="chat-tasks">
                  {TASKS.map((t) => (
                    <button key={t.id} type="button" className="ck-chip" aria-pressed={t.id === task.id} onClick={() => pick(t)} title={t.title}>
                      <span className="long">{t.title}</span>
                      <span className="short">{t.short}</span>
                    </button>
                  ))}
                </div>
              </div>
              <button
                type="button"
                className="chat-link"
                disabled={busy}
                onClick={async () => {
                  if (!window.confirm("Delete the saved key?")) return;
                  await backend.clearKey();
                  setHint(null);
                }}
              >
                Delete key
              </button>
            </div>
          </div>
          <div className="chat-out" ref={out}>
            {!turns.length && !live && (
              <div className="chat-empty">
                <Sparkles />
                <b>{task.title}</b>
                <span>{task.hint}</span>
              </div>
            )}
            {turns.map((t, i) =>
              t.role === "user" ? (
                <div key={i} className="ai-user">
                  {t.text.length > 600 ? t.text.slice(0, 600) + `… (${t.text.length} characters)` : t.text}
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
            {busy && !live && <span className="chat-wait">Claude is thinking…</span>}
          </div>
          {note && <div className={cx("ai-note", note.err && "ai-err")}>{note.text}</div>}
          <div className="composer">
            {task.kind === "file" && (
              <label className="composer-line composer-file">
                <Paperclip />
                <span>{file ? `${file.name} (${Math.max(1, Math.round(file.size / 1024))} KB), choose another` : "Choose a file…"}</span>
                <input
                  type="file"
                  hidden
                  disabled={busy}
                  onChange={async (e) => {
                    const f = e.target.files?.[0];
                    e.target.value = "";
                    if (!f) return;
                    if (f.size > 60 * 1024 * 1024) return setNote({ err: true, text: "The file is over 60 MB. Use the newer part." });
                    setFile({ name: f.name, size: f.size, text: await f.text() });
                  }}
                />
              </label>
            )}
            <div className="composer-row">
              <textarea
                rows={2}
                value={input}
                placeholder={task.kind === "text" ? "Paste text…" : task.kind === "file" ? "Optional: what should Claude look for?" : "Question…"}
                onChange={(e) => setInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === "Enter" && (e.ctrlKey || e.metaKey || (!e.shiftKey && task.kind === "chat"))) {
                    e.preventDefault();
                    send();
                  }
                }}
              />
              {busy ? (
                <Button className="send" onClick={() => abort.current?.abort()} icon={<Square />} aria-label="Stop">
                  <span>Stop</span>
                </Button>
              ) : (
                <Button className="send" variant="primary" onClick={send} icon={<Send />} disabled={task.kind === "file" ? !file : !input.trim()} aria-label="Send">
                  <span>Send</span>
                </Button>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
