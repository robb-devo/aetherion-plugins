// The agent: Claude Code (via the Agent SDK) running on Robb's PC with his own API key. It can read and change files,
// run commands (git, builds, ssh to the server) and open pull requests. The panel page starts it, watches the events
// and answers the few questions it may ask. The key never leaves this process (it goes to the Claude Code child process as
// an environment variable, never to the page).
const { app, ipcMain, BrowserWindow } = require("electron");
const fs = require("node:fs");
const path = require("node:path");
const key = require("./key");
const sync = require("./sync");

const MODELS = new Set(["claude-fable-5-2", "claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"]);
const REPO_CWD = "C:\\Users\\Robbi\\IdeaProjects\\_deploy\\aetherion-plugins";
const DEFAULT_CWD = "C:\\Users\\Robbi\\IdeaProjects";
const EFFORTS = new Set(["low", "medium", "high", "xhigh", "max"]);

// The win32 binary sits either at the top level or nested under claude-agent-sdk/node_modules,
// depending on how npm laid it out. Inside the asar it cannot be launched, so use the unpacked copy.
function findClaudeExe() {
  if (!app.isPackaged) return null;
  const pkg = "claude-agent-sdk-win32-x64";
  const base = path.join(process.resourcesPath, "app.asar.unpacked", "node_modules", "@anthropic-ai");
  const candidates = [
    path.join(base, pkg, "claude.exe"),
    path.join(base, "claude-agent-sdk", "node_modules", "@anthropic-ai", pkg, "claude.exe"),
  ];
  return candidates.find((c) => fs.existsSync(c)) || null;
}

// Commands that change the live server or destroy things: the page asks Robb first. Everything else just runs.
const RISKY = [
  /\brm\s+(-[a-z]*[rf]|--recursive|--force)/i,
  /\b(Remove-Item|rmdir|rd\s+\/s|del\s+\/[sfq]|format\s+[a-z]:)/i,
  /\bgit\s+(push\b.*(--force|-f\b)|reset\s+--hard|clean\s+-[a-z]*f|branch\s+-D)/i,
  /\b(deploy[\w.-]*|ae(-start|-stop)?\.(ps1|sh)|systemctl|helm-ctl|shutdown|reboot|restart|stop-service|kill(all)?\b)/i,
  /\b(DROP|TRUNCATE)\s+(TABLE|DATABASE)/i,
  /\bgh\s+(pr\s+merge|api\s+.*-X\s*(PUT|DELETE|PATCH))/i,
];

const APPEND =
  "Du läufst in der Lullvane Bridge auf Robbs PC, mit seinem eigenen API-Key. Robb spricht Deutsch und ist kein Programmierer: " +
  "Berichte kurz in einfachem Deutsch, zuerst das Ergebnis. Frag nicht nach, wenn der nächste Schritt klar ist, mach ihn. " +
  "Die Bridge fragt Robb selbst, bevor etwas Riskantes passiert (Deploy, Neustart, Löschen, Force-Push, Merge), außer er hat für diesen Chat alles erlaubt. " +
  "Das Repo robb-devo/aetherion-plugins liegt in C:\\Users\\Robbi\\IdeaProjects\\_deploy\\aetherion-plugins (nicht direkt in IdeaProjects). Mach dort zuerst git pull --ff-only; die Regeln stehen in CLAUDE.md und docs/PROJECT_STATE.md.";

function summarize(name, input) {
  const i = input || {};
  const s = i.command || i.file_path || i.path || i.pattern || i.url || i.query || i.description || "";
  return String(s || JSON.stringify(i)).slice(0, 300);
}

const listeners = new Set();

function register(panelOrigin) {
  const ok = (e) => {
    try {
      return new URL(e.senderFrame.url).origin === panelOrigin;
    } catch {
      return false;
    }
  };
  let current = null; // {ac, asks: Map, chat, allowAll}

  // One run at a time. Runs start from the panel page on this PC or from the phone (through the server relay); every event goes
  // to the window here and to the relay, so both screens show the same thing.
  let stamp = "";
  let evN = 0;
  const emit = (chat, ev) => {
    const full = { ...ev, chat, eid: stamp + "-" + ++evN };
    for (const w of BrowserWindow.getAllWindows()) if (!w.isDestroyed()) w.webContents.send("agent:event", full);
    sync.relay(full, !!current);
    for (const f of listeners) {
      try {
        f(full, current);
      } catch {
        /* a popup must never stop the run */
      }
    }
  };
  const startRun = async (req) => {
    if (current) return { ok: false, error: "Es läuft schon eine Aufgabe." };
    const chat = typeof req?.chatId === "string" ? req.chatId.slice(0, 40) : "";
    stamp = Date.now().toString(36);
    evN = 0;
    const apiKey = key.get();
    if (!apiKey) return { ok: false, error: "Kein Key hinterlegt (Seite KI-Aufgaben)." };
    if (!req || typeof req.prompt !== "string" || !req.prompt.trim()) return { ok: false, error: "Leere Aufgabe." };
    const model = MODELS.has(req.model) ? req.model : "claude-opus-5-5";
    const b = Number(req.budget);
    const budget = Number.isFinite(b) && b >= 0.5 && b <= 5000 ? b : 5;
    const effort = EFFORTS.has(req.effort) ? req.effort : "high";
    const asked = req.cwd && req.cwd.replace(/[\\/]+$/, "") !== DEFAULT_CWD ? req.cwd : "";
    const cwd = asked && fs.existsSync(asked) ? asked : fs.existsSync(REPO_CWD) ? REPO_CWD : fs.existsSync(DEFAULT_CWD) ? DEFAULT_CWD : app.getPath("home");
    const send = (ev) => emit(chat, ev);
    const ac = new AbortController();
    const asks = new Map();
    const title = typeof req.title === "string" ? req.title.slice(0, 80) : "";
    current = { ac, asks, chat, title, allowAll: req.allowAll === true };
    const run = current;
    let seq = 0;
    send({ k: "begin" });
    send({ k: "user", text: req.prompt });
    (async () => {
      try {
        const { query } = await import("@anthropic-ai/claude-agent-sdk");
        const env = { ...process.env, ANTHROPIC_API_KEY: apiKey };
        delete env.CLAUDE_CODE_OAUTH_TOKEN;
        delete env.ANTHROPIC_AUTH_TOKEN;
        const options = {
          model,
          cwd,
          env,
          abortController: ac,
          maxBudgetUsd: budget,
          effort,
          permissionMode: "default",
          settingSources: ["project"],
          systemPrompt: { type: "preset", preset: "claude_code", append: APPEND },
          ...(req.sessionId ? { resume: req.sessionId } : {}),
          canUseTool: async (tool, input) => {
            const text = summarize(tool, input);
            // "Alles erlauben" for this chat: nothing is asked any more
            if (run.allowAll || !(tool === "Bash" || tool === "PowerShell") || !RISKY.some((r) => r.test(text))) return { behavior: "allow", updatedInput: input };
            const id = String(++seq);
            send({ k: "ask", id, tool, text });
            const allowed = await new Promise((res) => {
              asks.set(id, res);
              ac.signal.addEventListener("abort", () => res(false), { once: true });
            });
            asks.delete(id);
            return allowed ? { behavior: "allow", updatedInput: input } : { behavior: "deny", message: "Robb hat das abgelehnt." };
          },
        };
        const exe = findClaudeExe();
        if (exe) options.pathToClaudeCodeExecutable = exe;
        let sessionId = req.sessionId || null;
        for await (const m of query({ prompt: req.prompt, options })) {
          if (m.session_id) sessionId = m.session_id;
          if (m.type === "assistant") {
            for (const b of m.message?.content || []) {
              if (b.type === "text" && b.text?.trim()) send({ k: "text", text: b.text });
              else if (b.type === "tool_use") send({ k: "tool", name: b.name, text: summarize(b.name, b.input) });
            }
          } else if (m.type === "user" && Array.isArray(m.message?.content)) {
            for (const b of m.message.content) {
              if (b.type === "tool_result") {
                const t = Array.isArray(b.content) ? b.content.map((c) => c.text || "").join("") : String(b.content || "");
                send({ k: "result", bad: !!b.is_error, text: t.slice(0, 400) });
              }
            }
          } else if (m.type === "result") {
            send({ k: "done", ok: m.subtype === "success", cost: m.total_cost_usd, turns: m.num_turns, sessionId, why: m.subtype === "success" ? "" : m.subtype });
          }
        }
      } catch (err) {
        send({ k: "error", text: ac.signal.aborted ? "Abgebrochen." : String((err && err.message) || err).slice(0, 600) });
      } finally {
        current = null;
        send({ k: "end" });
      }
    })();
    return { ok: true };
  };
  // always = "Immer erlauben": this answer and everything else in this run (the page also turns the chat's switch on).
  // The chat's switch flipped during a run comes here too, without an id.
  const answer = (id, allow, always) => {
    if (!current) return;
    if (allow && always) {
      current.allowAll = true;
      for (const [k, f] of [...current.asks]) {
        f(true);
        emit(current.chat, { k: "answered", id: k });
      }
      emit(current.chat, { k: "allowall" });
      return;
    }
    const f = current.asks.get(String(id));
    if (!f) return;
    f(!!allow);
    emit(current.chat, { k: "answered", id: String(id) });
  };
  const stop = () => current?.ac.abort();

  ipcMain.handle("agent:start", async (e, req) => (ok(e) ? startRun(req) : { ok: false, error: "Nicht erlaubt." }));
  ipcMain.on("agent:answer", (e, id, allow, always) => ok(e) && answer(id, allow, always));
  ipcMain.on("agent:stop", (e) => ok(e) && stop());
  // this PC's session code: the page uses it for the chat sync and shows it, so the phone can be linked once
  ipcMain.handle("agent:session", (e) => (ok(e) ? sync.code() : null));
  sync.init(panelOrigin, async (c) => {
    if (!c || typeof c !== "object") return;
    if (c.type === "start") {
      const r = await startRun({ ...c, cwd: c.cwd, chatId: c.chatId });
      if (!r.ok) {
        const chat = typeof c.chatId === "string" ? c.chatId.slice(0, 40) : "";
        emit(chat, { k: "error", text: r.error });
        emit(chat, { k: "end" });
      }
    } else if (c.type === "answer") answer(c.id, c.allow, c.always);
    else if (c.type === "stop") stop();
  });
  return { answer };
}

module.exports = {
  register,
  /** fn(event, run) for every event of every run (the screen popups listen here). */
  onEvent: (fn) => listeners.add(fn),
};
