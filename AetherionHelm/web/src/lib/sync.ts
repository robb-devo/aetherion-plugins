// Sync of the AI chats between this device and the others (PC, phone), and phone control of the PC agent.
// The login is the one set up on the server (sync-login.txt). It is kept in this device's own storage.
import { useCallback, useEffect, useRef, useState } from "react";

export interface SyncLogin {
  user: string;
  pass: string;
}
const LOGIN = "lullvane-sync-login";

export const getLogin = (): SyncLogin | null => {
  try {
    const v = JSON.parse(localStorage.getItem(LOGIN) || "null");
    return v && v.user && v.pass ? v : null;
  } catch {
    return null;
  }
};
const listeners = new Set<() => void>();
export function setLogin(l: SyncLogin | null) {
  if (l) localStorage.setItem(LOGIN, JSON.stringify(l));
  else localStorage.removeItem(LOGIN);
  // the Windows app also hands the login to its main process so the PC agent can take commands from the phone
  (window as unknown as { lullvaneAI?: { agent?: { sync?: (c: SyncLogin | null) => void } } }).lullvaneAI?.agent?.sync?.(l);
  listeners.forEach((f) => f());
}
export function useLogin() {
  const [l, setL] = useState(getLogin());
  useEffect(() => {
    const f = () => setL(getLogin());
    listeners.add(f);
    return () => void listeners.delete(f);
  }, []);
  return l;
}

export async function syncFetch<T>(path: string, init: { method?: string; body?: unknown; signal?: AbortSignal } = {}): Promise<T> {
  const l = getLogin();
  if (!l) throw new Error("Nicht angemeldet.");
  const post = init.method && init.method !== "GET";
  const r = await fetch(path, {
    method: init.method || "GET",
    signal: init.signal,
    headers: { "X-Sync-User": l.user, "X-Sync-Pass": l.pass, ...(post ? { "X-Helm": "1", "Content-Type": "application/json" } : {}) },
    body: init.body === undefined ? undefined : JSON.stringify(init.body),
  });
  const text = await r.text();
  let j: unknown = null;
  try {
    j = text ? JSON.parse(text) : null;
  } catch {
    /* not JSON */
  }
  if (!r.ok) throw new Error((j as { error?: string } | null)?.error || `Fehler ${r.status}`);
  return j as T;
}

export async function tryLogin(user: string, pass: string): Promise<void> {
  const r = await fetch("/api/sync/ping", { headers: { "X-Sync-User": user.trim(), "X-Sync-Pass": pass } });
  if (!r.ok) {
    let msg = `Fehler ${r.status}`;
    try {
      msg = (await r.json()).error || msg;
    } catch {
      /* keep */
    }
    throw new Error(msg);
  }
  setLogin({ user: user.trim(), pass });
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

/** Keeps `chats` the same on all devices while logged in: pulls every 15 s and a moment after each change. */
export function useChatSync<T extends Syncable>(kind: "ai" | "agent", chats: T[], setChats: (f: (all: T[]) => T[]) => void) {
  const login = useLogin();
  const latest = useRef(chats);
  latest.current = chats;
  const [status, setStatus] = useState<"off" | "ok" | "error">("off");
  const running = useRef(false);

  const run = useCallback(async () => {
    if (running.current || !getLogin()) return;
    running.current = true;
    try {
      const remote = await syncFetch<T[]>(`/api/sync/chats/${kind}`);
      const local = latest.current;
      const merged = mergeChats(local, Array.isArray(remote) ? remote : []);
      if (JSON.stringify(merged) !== JSON.stringify(local)) setChats(() => merged);
      if (JSON.stringify(merged) !== JSON.stringify(remote)) await syncFetch(`/api/sync/chats/${kind}`, { method: "PUT", body: merged });
      setStatus("ok");
    } catch {
      setStatus("error");
    }
    running.current = false;
  }, [kind, setChats]);

  useEffect(() => {
    if (!login) return setStatus("off");
    void run();
    const t = setInterval(() => void run(), 15000);
    return () => clearInterval(t);
  }, [login, run]);
  useEffect(() => {
    if (!login) return;
    const t = setTimeout(() => void run(), 2500);
    return () => clearTimeout(t);
  }, [chats, login, run]);
  return { login, status };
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
        if (!st.hostOnline) return { ok: false, error: "Dein PC ist gerade nicht erreichbar. Die Bridge muss dort offen und der Sync-Login eingerichtet sein." };
        if (st.busy) return { ok: false, error: "Es läuft schon eine Aufgabe." };
        await syncFetch("/api/sync/cmd", { method: "POST", body: { type: "start", ...req } });
        return { ok: true };
      } catch (e) {
        return { ok: false, error: e instanceof Error ? e.message : "Fehler" };
      }
    },
    answer(id: string, allow: boolean) {
      void syncFetch("/api/sync/cmd", { method: "POST", body: { type: "answer", id, allow } }).catch(() => undefined);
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
            if (after < 0) after = r.seq; // first answer only tells where we are; older events are in the synced chats already
            else {
              for (const x of r.events) fn(x.e);
              after = r.seq;
            }
          } catch {
            if (ac.signal.aborted) return;
            await new Promise((res) => setTimeout(res, 4000));
          }
        }
      })();
      return () => ac.abort();
    },
  };
}
