// Key vault and API caller for the "KI-Aufgaben" page of the panel. The panel page may ask this process to store a key,
// forget it, or run a request; it can never read the key back. Only pages from the panel's own origin are served.
const { ipcMain } = require("electron");
const Anthropic = require("@anthropic-ai/sdk");
const key = require("./key");

const MODELS = new Set(["claude-fable-5-2", "claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"]);
const FIELDS = ["model", "max_tokens", "thinking", "output_config", "system", "messages", "betas", "fallbacks"];
const running = new Map(); // request id -> AbortController

function friendly(err) {
  const m = err && err.message ? err.message : String(err);
  if (/credit balance|billing/i.test(m)) return "Das API-Guthaben ist leer oder nicht freigeschaltet.";
  if (/429|rate/i.test(m)) return "Zu viele Anfragen gerade (Rate-Limit). Kurz warten und nochmal.";
  if (/401|authentication|invalid x-api-key/i.test(m)) return "Anthropic lehnt diesen Key ab.";
  if (/ENOTFOUND|ECONNREFUSED|fetch failed|network/i.test(m)) return "Keine Verbindung zu Anthropic.";
  return m;
}

function register(panelOrigin) {
  const ok = (e) => {
    try {
      return new URL(e.senderFrame.url).origin === panelOrigin;
    } catch {
      return false;
    }
  };
  ipcMain.handle("ai:status", (e) => (ok(e) ? { hint: key.hint() } : null));
  ipcMain.handle("ai:setKey", async (e, k) => {
    if (!ok(e)) return { ok: false, error: "Nicht erlaubt." };
    try {
      k = String(k || "").trim();
      await new Anthropic({ apiKey: k, maxRetries: 1 }).models.list({ limit: 1 }); // free call, proves the key works
      key.set(k); // only now, so a wrong key never replaces a good one
      return { ok: true };
    } catch (err) {
      return { ok: false, error: friendly(err) };
    }
  });
  ipcMain.handle("ai:clearKey", (e) => {
    if (ok(e)) key.clear();
  });
  ipcMain.handle("ai:run", async (e, id, params) => {
    if (!ok(e)) return { ok: false, error: "Nicht erlaubt." };
    const k = key.get();
    if (!k) return { ok: false, error: "Kein Key hinterlegt." };
    if (!params || !MODELS.has(params.model) || !(params.max_tokens > 0 && params.max_tokens <= 64000)) return { ok: false, error: "Ungültige Anfrage." };
    const body = Object.fromEntries(FIELDS.filter((f) => f in params).map((f) => [f, params[f]]));
    const ac = new AbortController();
    running.set(id, ac);
    try {
      const stream = new Anthropic({ apiKey: k, maxRetries: 2 }).beta.messages.stream(body, { signal: ac.signal });
      stream.on("text", (t) => !e.sender.isDestroyed() && e.sender.send("ai:delta", id, t));
      const final = await stream.finalMessage();
      if (final.stop_reason === "refusal") return { ok: false, error: "Claude hat diese Anfrage abgelehnt." };
      const text = final.content.filter((b) => b.type === "text").map((b) => b.text).join("");
      return { ok: true, text, usage: final.usage, model: final.model, stop: final.stop_reason };
    } catch (err) {
      return { ok: false, error: ac.signal.aborted ? "Abgebrochen." : friendly(err) };
    } finally {
      running.delete(id);
    }
  });
  ipcMain.on("ai:cancel", (e, id) => ok(e) && running.get(id)?.abort());
}

module.exports = { register };
