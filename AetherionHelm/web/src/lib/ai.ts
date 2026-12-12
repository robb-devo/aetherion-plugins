// "KI-Aufgaben": single tasks run with Robb's own Anthropic key. The key never touches the panel server.
//  - Windows app: the key lives in the app's main process (encrypted by Windows) and the call is made there (window.lullvaneAI).
//  - Android app: the key lives in the app's private storage and the call is made from the app itself.
//  - Plain browser: unavailable, because there is no safe place to keep the key.
import { Capacitor } from "@capacitor/core";

export interface Turn {
  role: "user" | "assistant";
  text: string;
}
export interface AiTask {
  id: string;
  title: string;
  short: string; // for the phone, where three tasks share one row
  hint: string;
  kind: "chat" | "text" | "file";
  system: string;
}
export interface AiModel {
  id: string;
  label: string;
  inUsd: number;
  outUsd: number;
  fallback: boolean;
}

const CONTEXT =
  "Kontext: Lullvane ist Robbs Minecraft-MMO-Netzwerk (Paper 1.21.1 plus Velocity-Proxy, Plugins in Java, Server auf Hetzner). " +
  "Robb spricht Deutsch, ist kein Programmierer und will kurze, klare Antworten in einfachem Deutsch. Keine Floskeln, kein Lob, keine Vorreden.";

// Add a task = add an entry here. The prompt lives in the panel, so a panel deploy updates it on every device.
export const TASKS: AiTask[] = [
  {
    id: "chat",
    title: "Frei fragen",
    short: "Fragen",
    hint: "Ein ganz normaler Chat mit Claude, mit deinem Key.",
    kind: "chat",
    system: CONTEXT + " Antworte kurz. Wenn etwas unklar ist, nimm die wahrscheinlichste Lesart und sag, welche du genommen hast.",
  },
  {
    id: "logs",
    title: "Server-Log prüfen",
    short: "Server-Log",
    hint: "Log-Datei wählen (latest.log o. ä.). Claude sucht Fehler, Warnungen und Auffälliges.",
    kind: "file",
    system:
      CONTEXT +
      " Du bekommst den Ausschnitt einer Server-Logdatei (bei langen Dateien das Ende). Finde echte Probleme: Exceptions, Plugin-Fehler, " +
      "Lags (Can't keep up), fehlende Dateien/Texturen, wiederholte Warnungen. Gruppiere gleiche Meldungen. " +
      "Format: 1) ein Satz Gesamtbild, 2) Liste der Probleme nach Schwere (Schwer / Mittel / Egal), je mit Plugin/Klasse, Zeile als Beleg und was wahrscheinlich die Ursache ist. " +
      "Erfinde nichts: was du im Log nicht siehst, sagst du nicht. Normale Start-Meldungen ignorierst du.",
  },
  {
    id: "feedback",
    title: "Feedback ordnen",
    short: "Feedback",
    hint: "Deine Testnotizen oder Chat-Zeilen einfügen. Claude macht daraus eine saubere, sortierte Liste.",
    kind: "text",
    system:
      CONTEXT +
      " Du bekommst rohe Testnotizen. Mach daraus eine nummerierte Liste: pro Punkt eine Zeile 'Was ist kaputt oder gewünscht', danach Typ (Bug / Wunsch / Frage), " +
      "Dringlichkeit (hoch / mittel / niedrig) und, wenn aus dem Text erkennbar, wo (Ort, NPC, Befehl). Gleiche Punkte zusammenfassen. " +
      "Nichts dazuerfinden, Robbs Wörter behalten. Am Ende: ein Satz, was zuerst drankommen sollte.",
  },
];

export const MODELS: AiModel[] = [
  { id: "claude-fable-5-2", label: "Fable 5.2 (am stärksten, teurer)", inUsd: 8, outUsd: 40, fallback: true },
  { id: "claude-opus-5-5", label: "Opus 5.5 (stark, Standard)", inUsd: 4, outUsd: 20, fallback: true },
  { id: "claude-sonnet-5-5", label: "Sonnet 5.5 (schneller, billiger)", inUsd: 2, outUsd: 10, fallback: true },
  { id: "claude-haiku-5-5", label: "Haiku 5.5 (sehr billig, einfach)", inUsd: 0.1, outUsd: 0.5, fallback: false },
];

const MAX_INPUT_CHARS = 600_000; // about 150k tokens; longer files are cut from the front (the end of a log matters most)

export interface RunReq {
  model: string;
  system: string;
  turns: Turn[];
  attachment?: { name: string; text: string } | null;
  signal?: AbortSignal;
  onText: (t: string) => void;
}
export interface RunRes {
  text: string; // the complete answer (the streamed pieces can arrive a moment after the call returns)
  costUsd: number;
  truncated: boolean;
}

/** Request body for the Messages API (same for both platforms). */
export function buildParams(req: RunReq) {
  const m = MODELS.find((x) => x.id === req.model) ?? MODELS[0];
  const messages = req.turns.map((t) => ({ role: t.role, content: t.text }));
  if (!messages.length || messages[messages.length - 1].role !== "user") throw new Error("Nichts zu tun.");
  if (req.attachment) {
    const a = req.attachment;
    const body = a.text.length > MAX_INPUT_CHARS ? "[… Anfang gekürzt …]\n" + a.text.slice(-MAX_INPUT_CHARS) : a.text;
    messages[0] = { role: "user", content: `Datei "${a.name}":\n\`\`\`\n${body}\n\`\`\`\n\n${messages[0].content}` };
  }
  const params: Record<string, unknown> = {
    model: m.id,
    max_tokens: 32000,
    thinking: { type: "adaptive" },
    output_config: { effort: "high" },
    system: req.system,
    messages,
  };
  if (m.fallback) {
    params.betas = ["server-side-fallback-2026-07-01"];
    params.fallbacks = "default";
  }
  return params;
}

function cost(modelId: string, u: { input_tokens?: number; output_tokens?: number } | undefined) {
  const m = MODELS.find((x) => x.id === modelId) ?? MODELS[0];
  return ((u?.input_tokens ?? 0) * m.inUsd + (u?.output_tokens ?? 0) * m.outUsd) / 1e6;
}

export function friendlyError(e: unknown): string {
  const m = e instanceof Error ? e.message : String(e);
  if (/abort/i.test(m)) return "Abgebrochen.";
  if (/credit balance|billing/i.test(m)) return "Das API-Guthaben ist leer oder nicht freigeschaltet.";
  if (/429|rate/i.test(m)) return "Zu viele Anfragen gerade (Rate-Limit). Kurz warten und nochmal.";
  if (/401|authentication|invalid x-api-key/i.test(m)) return "Der Key wird nicht akzeptiert. Unter 'Key' neu eintragen.";
  if (/ENOTFOUND|ECONNREFUSED|fetch failed|network|Failed to fetch/i.test(m)) return "Keine Verbindung zu Anthropic.";
  return m;
}

export interface Backend {
  kind: "windows" | "android";
  hint(): Promise<string | null>; // "…abcd" or null when no key is stored
  setKey(key: string): Promise<void>; // validates, throws a German message
  clearKey(): Promise<void>;
  run(req: RunReq): Promise<RunRes>;
}

const KEY_RE = /^sk-ant-[A-Za-z0-9_-]{20,}$/;
const checkShape = (k: string) => {
  if (!KEY_RE.test(k)) throw new Error("Das sieht nicht wie ein Anthropic-Key aus (sk-ant-api…). Einen Key gibt es in console.anthropic.com unter API Keys.");
};

// ---- Windows: everything happens in the Electron main process ----
interface Bridge {
  status(): Promise<{ hint: string | null }>;
  setKey(k: string): Promise<{ ok: boolean; error?: string }>;
  clearKey(): Promise<void>;
  run(id: string, params: Record<string, unknown>): Promise<{ ok: boolean; error?: string; text?: string; usage?: { input_tokens?: number; output_tokens?: number }; model?: string; stop?: string }>;
  cancel(id: string): void;
  onDelta(fn: (id: string, t: string) => void): () => void;
}
const bridge = (): Bridge | undefined => (window as unknown as { lullvaneAI?: Bridge }).lullvaneAI;

function windowsBackend(b: Bridge): Backend {
  return {
    kind: "windows",
    hint: async () => (await b.status()).hint,
    async setKey(k) {
      checkShape(k.trim());
      const r = await b.setKey(k.trim());
      if (!r.ok) throw new Error(r.error || "Key konnte nicht gespeichert werden.");
    },
    clearKey: () => b.clearKey(),
    async run(req) {
      const params = buildParams(req);
      const id = Math.random().toString(36).slice(2);
      const off = b.onDelta((rid, t) => rid === id && req.onText(t));
      const onAbort = () => b.cancel(id);
      req.signal?.addEventListener("abort", onAbort);
      try {
        const r = await b.run(id, params);
        if (!r.ok) throw new Error(r.error || "Fehler");
        return { text: r.text ?? "", costUsd: cost(r.model ?? req.model, r.usage), truncated: r.stop === "max_tokens" };
      } finally {
        off();
        req.signal?.removeEventListener("abort", onAbort);
      }
    },
  };
}

// ---- Android: key in the app's own private storage, call from the app itself ----
// Robb is the only user of this app and asked for no extra hurdles, so a plain app-private store is enough here
// (a native keystore plugin made the page fail on phones that still ran an older APK).
function androidBackend(): Backend {
  const KEY = "lullvane-anthropic-key";
  const get = () => localStorage.getItem(KEY) || null;
  const client = async (key: string) => {
    const { default: Anthropic } = await import("@anthropic-ai/sdk");
    return new Anthropic({ apiKey: key, dangerouslyAllowBrowser: true, maxRetries: 2 });
  };
  return {
    kind: "android",
    hint: async () => {
      const k = get();
      return k ? "…" + k.slice(-4) : null;
    },
    async setKey(k) {
      k = k.trim();
      checkShape(k);
      try {
        await (await client(k)).models.list({ limit: 1 }); // free call, proves the key works
      } catch (e) {
        throw new Error(friendlyError(e));
      }
      localStorage.setItem(KEY, k);
    },
    async clearKey() {
      localStorage.removeItem(KEY);
    },
    async run(req) {
      const key = get();
      if (!key) throw new Error("Kein Key hinterlegt.");
      const params = buildParams(req);
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      const stream = (await client(key)).beta.messages.stream(params as any, { signal: req.signal });
      stream.on("text", (t: string) => req.onText(t));
      const final = await stream.finalMessage();
      if (final.stop_reason === "refusal") throw new Error("Claude hat diese Anfrage abgelehnt.");
      const text = final.content.filter((b) => b.type === "text").map((b) => ("text" in b ? b.text : "")).join("");
      return { text, costUsd: cost(final.model || req.model, final.usage), truncated: final.stop_reason === "max_tokens" };
    },
  };
}

export function getBackend(): Backend | null {
  const b = bridge();
  if (b) return windowsBackend(b);
  if (Capacitor.isNativePlatform() && Capacitor.getPlatform() === "android") return androidBackend();
  return null;
}

// Local spend counter (an estimate, not secret).
const USAGE = "lullvane-ai-usd";
export const spent = () => Number(localStorage.getItem(USAGE) || 0);
export const addSpent = (v: number) => localStorage.setItem(USAGE, String(spent() + v));
