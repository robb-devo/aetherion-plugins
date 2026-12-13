// Sync of the AI chats between this device and the others (PC, phone), and phone control of the PC agent.
// No login: the Windows app makes up one session code (e.g. K7M2-QX9A) and uses it by itself; the phone types it once.
// The code is kept in this device's own storage.
import { useEffect, useRef, useState } from "react";

const CODE = "lullvane-sync-session";
const ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

/** "k7m2 qx9a" -> "K7M2-QX9A"; null if it is not a code. */
export function cleanCode(s: string): string | null {
  const c = s.toUpperCase().replace(/[\s-]/g, "");
  if (c.length !== 8 || [...c].some((ch) => !ALPHABET.includes(ch))) return null;
  return c.slice(0, 4) + "-" + c.slice(4);
}

export const getCode = (): string | null => {
  try {
    return cleanCode(localStorage.getItem(CODE) || "");
  } catch {
    return null;
  }
};
const listeners = new Set<() => void>();
export function setCode(c: string | null) {
  if (c) localStorage.setItem(CODE, c);
  else localStorage.removeItem(CODE);
  localStorage.removeItem("lullvane-sync-login"); // the old name + password login
  listeners.forEach((f) => f());
}
export function useCode() {
  const [c, setC] = useState(getCode());
  useEffect(() => {
    const f = () => setC(getCode());
    listeners.add(f);
    return () => void listeners.delete(f);
  }, []);
  return c;
}

/** In the Windows app the code comes from the app itself: this PC is the one the phone links to. */
type Win = { lullvaneAI?: { agent?: { session?: () => Promise<string | null> } } };
export const pcSession = (window as unknown as Win).lullvaneAI?.agent?.session;
export const isPcHost = !!pcSession;
if (pcSession)
  void pcSession()
    .then((c) => {
      const code = c && cleanCode(c);
      if (code && code !== getCode()) setCode(code);
    })
    .catch(() => undefined);

export async function syncFetch<T>(path: string, init: { method?: string; body?: unknown; signal?: AbortSignal; code?: string } = {}): Promise<T> {
  const code = init.code || getCode();
  if (!code) throw new Error("Nicht verbunden.");
  const post = init.method && init.method !== "GET";
  const r = await fetch(path, {
    method: init.method || "GET",
    signal: init.signal,
    headers: { "X-Sync-Session": code, ...(post ? { "X-Helm": "1", "Content-Type": "application/json" } : {}) },
    body: init.body === undefined ? undefined : JSON.stringify(init.body),
  });
  const text = await r.text();
  let j: unknown = null;
  try {
    j = text ? JSON.parse(text) : null;
  } catch {
    /* not JSON */
  }
  if (r.status === 413) throw new Error("Die Chats sind zu groß für den Abgleich. Lösch alte Agent-Chats.");
  if (!r.ok) throw new Error((j as { error?: string } | null)?.error || `Fehler ${r.status}`);
  return j as T;
}

/** Links this device (phone, browser) to the PC with the code the PC shows. Tells whether that PC is online right now. */
export async function linkWithCode(raw: string): Promise<{ hostOnline: boolean }> {
  const code = cleanCode(raw);
  if (!code) throw new Error("Der Code hat 8 Zeichen, z. B. K7M2-QX9A.");
  const st = await syncFetch<{ hostOnline: boolean }>("/api/sync/ping", { code });
  setCode(code);
  return st;
}

interface Syncable {
  id: string;
  updated: number;
  deleted?: boolean;
}
const DAY = 86_400_000;
/** Per chat the newer copy wins; deleted chats stay as small markers for 30 days so the deletion reaches the other device. */
export function mergeChats<T extends Syncable>(a: T[], b: T[]): T[] {
  const m = new Map<string, T>();
  for (const c of [...b, ...a]) {
    const o = m.get(c.id);
    if (!o || c.updated > o.updated) m.set(c.id, c);
  }
  const now = Date.now();
  return [...m.values()].filter((c) => !(c.deleted && now - c.updated > 30 * DAY)).sort((x, y) => y.updated - x.updated);
}

// ---- the chat sync itself: runs in the background for both chat lists, whatever page is open ----
// Each page keeps its chats in localStorage (lullvane-ai-chats, lullvane-agent-chats). The engine reads that copy, merges it
// with the server's, writes the result back and tells an open page; the page writes its own changes and nudges the engine.
const STORES = { ai: "lullvane-ai-chats", agent: "lullvane-agent-chats" } as const;
export type ChatKind = keyof typeof STORES;
const EVENT = "lullvane-chats";

export interface SyncState {
  state: "off" | "ok" | "error";
  hostOnline: boolean | null; // null = not known yet
  error?: string;
  at: number;
}
let status: SyncState = { state: "off", hostOnline: null, at: 0 };
const statusSubs = new Set<() => void>();
function setStatus(s: Partial<SyncState>) {
  status = { ...status, ...s };
  statusSubs.forEach((f) => f());
}
export function useSyncStatus(): SyncState {
  const [s, set] = useState(status);
  useEffect(() => {
    const f = () => set(status);
    statusSubs.add(f);
    f();
    return () => void statusSubs.delete(f);
  }, []);
  return s;
}

function readStore<T>(kind: ChatKind): T[] {
  try {
    const a = JSON.parse(localStorage.getItem(STORES[kind]) || "[]");
    return Array.isArray(a) ? a : [];
  } catch {
    return [];
  }
}
const worthSharing = (c: Syncable & { turns?: unknown[]; lines?: unknown[] }) => !!c.deleted || (c.turns?.length ?? 0) > 0 || (c.lines?.length ?? 0) > 0;
// What goes over the line stays light for the phone: per Agent chat the last 150 lines, long texts cut, and at most 60 chats.
// Each device keeps its own full copy; the slim copy only replaces it where it is newer.
const SYNC_LINES = 150;
const SYNC_TEXT = 1500;
const SYNC_CHATS = 60;
function cut<T>(x: T): T {
  if (x && typeof x === "object" && "text" in x && typeof (x as { text: unknown }).text === "string") {
    const t = (x as { text: string }).text;
    if (t.length > SYNC_TEXT) return { ...x, text: t.slice(0, SYNC_TEXT) + " …" };
  }
  return x;
}
function slimForSync<T extends Syncable & { lines?: unknown[]; turns?: unknown[] }>(list: T[]): T[] {
  return list.slice(0, SYNC_CHATS).map((c) => (Array.isArray(c.lines) ? { ...c, lines: c.lines.slice(-SYNC_LINES).map(cut) } : c));
}
const busyKinds = new Set<ChatKind>();
async function syncKind(kind: ChatKind) {
  if (busyKinds.has(kind) || !getCode()) return;
  busyKinds.add(kind);
  try {
    const remote = await syncFetch<Syncable[]>(`/api/sync/chats/${kind}`);
    const local = readStore<Syncable>(kind);
    const merged = mergeChats(local, Array.isArray(remote) ? remote : []);
    const m = JSON.stringify(merged);
    if (m !== JSON.stringify(local)) {
      try {
        localStorage.setItem(STORES[kind], m);
      } catch {
        /* storage full */
      }
      window.dispatchEvent(new CustomEvent(EVENT, { detail: kind }));
    }
    // empty "Neuer Chat" entries stay on their own device, so the lists do not fill up with blanks
    const shared = slimForSync(merged.filter(worthSharing));
    if (JSON.stringify(shared) !== JSON.stringify(remote)) await syncFetch(`/api/sync/chats/${kind}`, { method: "PUT", body: shared });
    setStatus({ state: "ok", error: undefined, at: Date.now() });
  } catch (e) {
    setStatus({ state: "error", error: e instanceof Error ? e.message : "Fehler" });
  } finally {
    busyKinds.delete(kind);
  }
}
async function syncAll() {
  if (!getCode()) return setStatus({ state: "off", hostOnline: null });
  if (!isPcHost) {
    try {
      const st = await syncFetch<{ hostOnline: boolean }>("/api/sync/ping");
      setStatus({ hostOnline: st.hostOnline });
    } catch (e) {
      setStatus({ state: "error", error: e instanceof Error ? e.message : "Fehler" });
    }
  }
  await Promise.all([syncKind("ai"), syncKind("agent")]);
}
const soon: Partial<Record<ChatKind, number>> = {};
/** A page changed its chats: send them shortly (changes in a row go out together). */
export function syncSoon(kind: ChatKind) {
  if (!getCode()) return;
  clearTimeout(soon[kind]);
  soon[kind] = window.setTimeout(() => void syncKind(kind), 1200);
}

let started = false;
/** Starts the background sync once for the whole app (called from App). */
export function startChatSync() {
  if (started) return;
  started = true;
  void syncAll();
  setInterval(() => void syncAll(), 8000);
  document.addEventListener("visibilitychange", () => document.visibilityState === "visible" && void syncAll());
  window.addEventListener("online", () => void syncAll());
  listeners.add(() => {
    setStatus({ state: "off", hostOnline: null, error: undefined });
    void syncAll();
  });
}

/** Keeps a page's `chats` in step with the synced copy: takes in what the engine brought, nudges it after own changes. */
export function useChatSync<T extends Syncable>(kind: ChatKind, chats: T[], setChats: (f: (all: T[]) => T[]) => void) {
  const code = useCode();
  const first = useRef(true);
  useEffect(() => {
    const f = (e: Event) => {
      if ((e as CustomEvent).detail !== kind) return;
      const stored = readStore<T>(kind);
      setChats((all) => {
        const merged = mergeChats(stored, all); // on a tie the page's own copy wins
        return JSON.stringify(merged) === JSON.stringify(all) ? all : merged;
      });
    };
    window.addEventListener(EVENT, f);
    return () => window.removeEventListener(EVENT, f);
  }, [kind, setChats]);
  useEffect(() => {
    if (first.current) {
      first.current = false;
      if (code) void syncKind(kind); // fresh look when the page opens
      return;
    }
    syncSoon(kind);
  }, [chats, code, kind]);
  return { code };
}

// ---- phone control of the PC agent: same interface as the Windows bridge, but through the server ----
export interface RemoteEv {
  k: string;
  chat?: string;
  eid?: string;
  [x: string]: unknown;
}
export function remoteAgent() {
  return {
    async start(req: Record<string, unknown>): Promise<{ ok: boolean; error?: string }> {
      try {
        const st = await syncFetch<{ hostOnline: boolean; busy: boolean }>("/api/sync/ping");
        if (!st.hostOnline) return { ok: false, error: "Dein PC ist gerade nicht erreichbar. Die Bridge muss dort offen sein." };
        if (st.busy) return { ok: false, error: "Es läuft schon eine Aufgabe." };
        await syncFetch("/api/sync/cmd", { method: "POST", body: { type: "start", ...req } });
        return { ok: true };
      } catch (e) {
        return { ok: false, error: e instanceof Error ? e.message : "Fehler" };
      }
    },
    answer(id: string | null, allow: boolean, always?: boolean) {
      void syncFetch("/api/sync/cmd", { method: "POST", body: { type: "answer", id, allow, always: !!always } }).catch(() => undefined);
    },
    stop() {
      void syncFetch("/api/sync/cmd", { method: "POST", body: { type: "stop" } }).catch(() => undefined);
    },
    onEvent(fn: (e: RemoteEv) => void, onState?: (s: { hostOnline: boolean; busy: boolean }) => void) {
      const ac = new AbortController();
      (async () => {
        let after = -1;
        while (!ac.signal.aborted) {
          try {
            const r = await syncFetch<{ events: { s: number; e: RemoteEv }[]; seq: number; hostOnline: boolean; busy: boolean }>(`/api/sync/events?after=${Math.max(after, 0)}&wait=${after < 0 ? 0 : 20}`, { signal: ac.signal });
            onState?.({ hostOnline: r.hostOnline, busy: r.busy });
            if (after < 0 || r.seq < after) after = r.seq; // first answer (or a restarted server) only tells where we are; older events are in the synced chats
            else {
              for (const x of r.events) fn(x.e);
              after = r.seq;
            }
          } catch {
            if (ac.signal.aborted) return;
            await new Promise((res) => setTimeout(res, 3000));
          }
        }
      })();
      return () => ac.abort();
    },
  };
}
