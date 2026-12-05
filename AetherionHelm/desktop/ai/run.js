// Runs one task against the Anthropic API. Streams text back through `onText`. Keeps a local spend counter.
const Anthropic = require("@anthropic-ai/sdk");
const { app } = require("electron");
const fs = require("node:fs");
const path = require("node:path");
const key = require("./key");
const { TASKS, MODELS } = require("./tasks");

const MAX_INPUT_CHARS = 600_000; // about 150k tokens; longer files are cut from the front (the end of a log matters most)
const usageFile = () => path.join(app.getPath("userData"), "ai-usage.json");

function readUsage() {
  try {
    return JSON.parse(fs.readFileSync(usageFile(), "utf8"));
  } catch {
    return { usd: 0, calls: 0, since: new Date().toISOString() };
  }
}

function addUsage(model, usage) {
  const m = MODELS.find((x) => x.id === model) || MODELS[0];
  const cost = ((usage.input_tokens || 0) * m.inUsd + (usage.output_tokens || 0) * m.outUsd) / 1e6;
  const u = readUsage();
  u.usd += cost;
  u.calls += 1;
  fs.writeFileSync(usageFile(), JSON.stringify(u));
  return { cost, total: u };
}

function client() {
  const k = key.get();
  if (!k) throw new Error("Kein Key hinterlegt.");
  return new Anthropic({ apiKey: k, maxRetries: 2 });
}

/** Free call (lists models): proves the key works without spending anything. */
async function testKey() {
  const page = await client().models.list({ limit: 1 });
  return page.data.length >= 0;
}

function cut(text) {
  return text.length > MAX_INPUT_CHARS ? "[… Anfang gekürzt …]\n" + text.slice(-MAX_INPUT_CHARS) : text;
}

/**
 * messages: [{role, text}] plain text turns only (thinking blocks are not replayed, which the API allows).
 * attachment: optional file text for "file" tasks, put before the user's last message.
 */
async function run({ taskId, model, messages, attachment, signal, onText }) {
  const task = TASKS.find((t) => t.id === taskId);
  const m = MODELS.find((x) => x.id === model) || MODELS[0];
  if (!task) throw new Error("Unbekannte Aufgabe.");
  const msgs = messages.map((x) => ({ role: x.role === "assistant" ? "assistant" : "user", content: String(x.text) }));
  if (!msgs.length || msgs[msgs.length - 1].role !== "user") throw new Error("Nichts zu tun.");
  if (attachment) {
    const first = msgs[0];
    first.content = `Datei "${attachment.name}":\n\`\`\`\n${cut(attachment.text)}\n\`\`\`\n\n${first.content}`;
  }
  const params = {
    model: m.id,
    max_tokens: 32000,
    thinking: { type: "adaptive" },
    output_config: { effort: "high" },
    system: task.system,
    messages: msgs,
  };
  if (m.fallback) {
    params.betas = ["server-side-fallback-2026-07-01"];
    params.fallbacks = "default";
  }
  const stream = client().beta.messages.stream(params, { signal });
  stream.on("text", (t) => onText(t));
  const final = await stream.finalMessage();
  if (final.stop_reason === "refusal") throw new Error("Claude hat diese Anfrage abgelehnt.");
  const spent = addUsage(final.model || m.id, final.usage);
  return { stop: final.stop_reason, cost: spent.cost, total: spent.total.usd, truncated: final.stop_reason === "max_tokens" };
}

module.exports = { run, testKey, readUsage };
