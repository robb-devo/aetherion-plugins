// Sync of the AI chats between this device and the others (PC, phone), and phone control of the PC agent.
// No login: the Windows app makes up one session code (e.g. K7M2-QX9A) and uses it by itself; the phone types it once.
// The code is kept in this device's own storage.
import { useCallback, useEffect, useRef, useState } from "react";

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

/** Keeps `chats` the same on all devices while linked: pulls every 10 s and a moment after each change. */
export function useChatSync<T extends Syncable>(kind: "ai" | "agent", chats: T[], setChats: (f: (all: T[]) => T[]) => void) {
  const code = useCode();
  const latest = useRef(chats);
  latest.current = chats;
  const [status, setStatus] = useState<"off" | "ok" | "error">("off");
  const running = useRef(false);

  const run = useCallback(async () => {
    if (running.current || !getCode()) return;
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
    if (!code) return setStatus("off");
    void run();
    const t = setInterval(() => void run(), 10000);
    const back = () => document.visibilityState === "visible" && void run();
    document.addEventListener("visibilitychange", back);
    return () => {
      clearInterval(t);
      document.removeEventListener("visibilitychange", back);
    };
  }, [code, run]);
  useEffect(() => {
    if (!code) return;
    const t = setTimeout(() => void run(), 1500);
    return () => clearTimeout(t);
  }, [chats, code, run]);
  return { code, status };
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
