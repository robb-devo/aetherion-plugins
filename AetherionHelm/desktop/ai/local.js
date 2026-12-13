// Lokale KI: ein offenes Modell auf Robbs eigener Grafikkarte (Ollama), als Agent mit Werkzeugen, ohne Internet-KI und ohne Kosten.
// Er arbeitet in der Werkstatt (C:\Users\Robbi\Lullvane-Werkstatt): Plugins und Mods bauen, Testserver über Donnerwerk anlegen und
// starten, Logs lesen, Dateien lesen und schreiben. Jede Runde landet als Protokoll in der Werkstatt, damit Claude nachlesen kann,
// was er getan hat (werkstatt\protokoll\JJJJ-MM-TT.md). Riskantes fragt er vorher (wie der Claude-Agent), Geheimnisse liest er nie.
const { app, ipcMain, BrowserWindow, shell } = require("electron");
const fs = require("node:fs");
const fsp = fs.promises;
const path = require("node:path");
const os = require("node:os");
const { spawn } = require("node:child_process");
const repo = require("./repo");

const HOME = os.homedir();
const LOCALAPP = process.env.LOCALAPPDATA || path.join(HOME, "AppData", "Local");
const ROAMING = process.env.APPDATA || path.join(HOME, "AppData", "Roaming");
const OLLAMA_EXE = path.join(LOCALAPP, "Programs", "Ollama", "ollama.exe");
const OLLAMA = "http://127.0.0.1:11434";
const WERKSTATT = path.join(HOME, "Lullvane-Werkstatt");
const W = {
  projekte: path.join(WERKSTATT, "projekte"),
  wissen: path.join(WERKSTATT, "wissen"),
  protokoll: path.join(WERKSTATT, "protokoll"),
  anClaude: path.join(WERKSTATT, "an-claude"),
  training: path.join(WERKSTATT, "training"),
  referenz: path.join(WERKSTATT, "referenz"),
};
const REF = path.join(W.referenz, "aetherion-plugins"); // Lull's own read-only clone of Robb's repo
const REPO_WISSEN = path.join(W.wissen, "repo");
const DONNERWERK_EXE =path.join(LOCALAPP, "Programs", "Donnerwerk", "Donnerwerk.exe");
const DONNERWERK_API = path.join(ROAMING, "Donnerwerk", "api.json");
const JDK21 = "C:\\Program Files\\Eclipse Adoptium";

/** The three ways to run. Only profiles whose model is installed are offered. */
const PROFILES = [
  { id: "stark", label: "Stark", model: "qwen3.8:27b", ctx: 24576, hint: "Qwen3.8 27B: das klügste Modell auf deiner Karte, ca. 20–25 Wörter/s" },
  { id: "schnell", label: "Schnell", model: "qwen3-coder:30b", ctx: 32768, hint: "Qwen3-Coder 30B: aufs Coden trainiert, viel Kontext, flott" },
  { id: "klein", label: "Klein", model: "qwen3.5:9b", ctx: 32768, hint: "Qwen3.5 9B: sehr schnell, für einfache Sachen" },
];
const CTX_CHOICES = [8192, 16384, 24576, 32768, 65536];
const MAX_STEPS = 40;
const TOOL_OUT = 12000; // characters of one tool result that go back to the model

// ---------------------------------------------------------------- safety

// never read, never write, never mention in a command (keys, passwords, wallets, sessions)
const SECRET = [
  /[\\/]\.ssh([\\/]|$)/i,
  /[\\/]\.secrets([\\/]|$)/i,
  /[\\/]\.cloudflared([\\/]|$)/i,
  /[\\/]\.gnupg([\\/]|$)/i,
  /helm-zugang/i,
  /[\\/]Donnerwerk[\\/]api\.json$/i,
  /ai-key\.bin/i,
  /sync-session\.txt/i,
  /\.(pem|key|keystore|jks|p12|pfx|kdbx)$/i,
  /[\\/]Monero([\\/]|$)/i,
  /[\\/]08-priva/i,
  /[\\/]\.env(\.|$)/i,
  /credentials?(\.json|\.txt)?$/i,
  /ACCESS\.txt$/i,
  /Admin\.txt$/i,
  /Login Data|Cookies|Local State$/i,
  /[\\/]\.git-credentials$/i,
  /[\\/]\.claude[\\/].*(credentials|\.credentials)/i,
  /preisblitz[\\/]config\.json$/i,
];
const isSecret = (p) => SECRET.some((r) => r.test(p));
const SECRET_IN_CMD = [/\.ssh\b/i, /\.secrets\b/i, /helm-zugang/i, /api\.json/i, /ai-key\.bin/i, /sync-session/i, /\.cloudflared/i, /Monero/i, /\.kdbx/i, /\bLogin Data\b/i, /ACCESS\.txt/i, /Admin\.txt/i, /git\s+credential/i, /cmdkey/i];

// commands that change the live server, delete things or publish: asked first (same list as the Claude agent, plus ssh)
const RISKY = [
  /\brm\s+(-[a-z]*[rf]|--recursive|--force)/i,
  /\b(Remove-Item|rmdir|rd\s+\/s|del\s+|erase\s+|format\s+[a-z]:)/i,
  /\bgit\s+(push|reset\s+--hard|clean\s+-[a-z]*f|branch\s+-D|checkout\s+--)/i,
  /\b(deploy[\w.-]*|ae(-start|-stop)?\.(ps1|sh)|systemctl|helm-ctl|shutdown|reboot|restart-computer|stop-computer|stop-service|stop-process|taskkill|kill(all)?\b)/i,
  /\b(ssh|scp|sftp|rsync)\b/i,
  /\b(DROP|TRUNCATE)\s+(TABLE|DATABASE)/i,
  /\bgh\s+(pr\s+(merge|create)|release|api\s+.*-X\s*(POST|PUT|DELETE|PATCH))/i,
  /\b(Set-ItemProperty|New-ItemProperty|reg\s+(add|delete)|Set-ExecutionPolicy|bcdedit|diskpart|winget|choco|Install-|npm\s+publish)/i,
  /\bInvoke-(WebRequest|RestMethod)\b.*-Method\s+(Post|Put|Delete|Patch)/i,
  /\bcurl\b.*\s-(X|d|F)\b/i,
];

// where it may write without asking
const WRITE_OK = [WERKSTATT, path.join(HOME, "IdeaProjects"), path.join(HOME, "Donnerwerk")];
const inside = (p, root) => {
  const r = path.relative(root, p);
  return !!r && !r.startsWith("..") && !path.isAbsolute(r);
};
const writeOk = (p) => WRITE_OK.some((r) => p === r || inside(p, r));

// docs it may read from the web (GET only)
const WEB_OK = /^https:\/\/([a-z0-9-]+\.)*(papermc\.io|fabricmc\.net|modrinth\.com|minecraft\.wiki|spigotmc\.org|github\.com|githubusercontent\.com|oracle\.com|maven\.apache\.org|gradle\.org|velocitypowered\.com|neoforged\.net|kyori\.net|adventure\.kyori\.net)(\/|$)/i;

// ---------------------------------------------------------------- small helpers

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const clip = (s, n = TOOL_OUT) => {
  s = String(s ?? "");
  if (s.length <= n) return s;
  const head = Math.floor(n * 0.3);
  return s.slice(0, head) + `\n… [${s.length - n} Zeichen ausgelassen] …\n` + s.slice(s.length - (n - head));
};
const day = () => new Date().toLocaleDateString("sv-SE"); // 2026-12-13
const clock = () => new Date().toLocaleTimeString("de-DE", { hour: "2-digit", minute: "2-digit", second: "2-digit" });
const slug = (s) =>
  String(s || "")
    .toLowerCase()
    .replace(/[äöüß]/g, (c) => ({ ä: "ae", ö: "oe", ü: "ue", ß: "ss" })[c])
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 40) || "projekt";

function resolvePath(p, base) {
  if (typeof p !== "string" || !p.trim()) throw new Error("Pfad fehlt.");
  let s = p.trim().replace(/^~(?=[\\/]|$)/, HOME).replace(/%USERPROFILE%/gi, HOME).replace(/%APPDATA%/gi, ROAMING).replace(/%LOCALAPPDATA%/gi, LOCALAPP);
  if (!path.isAbsolute(s)) s = path.join(base || W.projekte, s);
  return path.resolve(s);
}

async function getJson(url, opts = {}) {
  const r = await fetch(url, { ...opts, signal: opts.signal || AbortSignal.timeout(opts.timeout || 15000) });
  const t = await r.text();
  let j = null;
  try {
    j = t ? JSON.parse(t) : null;
  } catch {
    /* not json */
  }
  if (!r.ok) throw new Error((j && (j.error?.message || j.error)) || `HTTP ${r.status}`);
  return j;
}

// ---------------------------------------------------------------- Ollama

let ollamaChild = null; // only when this app started it: then it also ends it
let ollamaState = "unbekannt";

async function ollamaUp() {
  try {
    await getJson(OLLAMA + "/api/version", { timeout: 1500 });
    return true;
  } catch {
    return false;
  }
}

async function ensureOllama() {
  if (await ollamaUp()) return (ollamaState = "an");
  if (!fs.existsSync(OLLAMA_EXE)) {
    ollamaState = "fehlt";
    throw new Error("Ollama ist nicht installiert (erwartet: " + OLLAMA_EXE + ").");
  }
  ollamaState = "startet";
  ollamaChild = spawn(OLLAMA_EXE, ["serve"], {
    detached: false,
    windowsHide: true,
    stdio: "ignore",
    env: {
      ...process.env,
      OLLAMA_FLASH_ATTENTION: "1", // less VRAM per token of context
      OLLAMA_KV_CACHE_TYPE: "q8_0", // the context cache at half size: twice the context on 16 GB
      OLLAMA_KEEP_ALIVE: "10m", // the model leaves the graphics card 10 minutes after the last use (games!)
      OLLAMA_NUM_PARALLEL: "1",
    },
  });
  ollamaChild.on("exit", () => (ollamaChild = null));
  for (let i = 0; i < 40; i++) {
    await sleep(500);
    if (await ollamaUp()) return (ollamaState = "an");
  }
  ollamaState = "aus";
  throw new Error("Ollama startet nicht.");
}

async function models() {
  const t = await getJson(OLLAMA + "/api/tags");
  return (t?.models || []).map((m) => ({ name: m.name, size: m.size, family: m.details?.family, params: m.details?.parameter_size, quant: m.details?.quantization_level }));
}
async function loaded() {
  try {
    const p = await getJson(OLLAMA + "/api/ps", { timeout: 3000 });
    return (p?.models || []).map((m) => ({ name: m.name, size: m.size, vram: m.size_vram, until: m.expires_at, ctx: m.context_length }));
  } catch {
    return [];
  }
}
async function unloadAll() {
  for (const m of await loaded()) {
    try {
      await getJson(OLLAMA + "/api/generate", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ model: m.name, keep_alive: 0 }), timeout: 20000 });
    } catch {
      /* already gone */
    }
  }
}

/**
 * One model turn, streamed. Calls onDelta(kind, text) for text and thinking as it comes, returns the whole message plus speed.
 */
async function chatOnce({ model, messages, tools, ctx, think, signal, onDelta }) {
  const body = { model, messages, tools, stream: true, keep_alive: "10m", options: { num_ctx: ctx, temperature: 0.4, top_p: 0.9 } };
  if (think !== undefined) body.think = think;
  const r = await fetch(OLLAMA + "/api/chat", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body), signal });
  if (!r.ok) {
    const t = await r.text().catch(() => "");
    let msg = t;
    try {
      msg = JSON.parse(t).error || t;
    } catch {
      /* plain */
    }
    throw Object.assign(new Error(msg || "HTTP " + r.status), { status: r.status });
  }
  const reader = r.body.getReader();
  const dec = new TextDecoder();
  let buf = "";
  const out = { role: "assistant", content: "", thinking: "", tool_calls: [] };
  let stats = {};
  for (;;) {
    const { value, done } = await reader.read();
    if (done) break;
    buf += dec.decode(value, { stream: true });
    let nl;
    while ((nl = buf.indexOf("\n")) >= 0) {
      const line = buf.slice(0, nl).trim();
      buf = buf.slice(nl + 1);
      if (!line) continue;
      let j;
      try {
        j = JSON.parse(line);
      } catch {
        continue;
      }
      if (j.error) throw new Error(j.error);
      const m = j.message || {};
      if (m.thinking) {
        out.thinking += m.thinking;
        onDelta?.("think", m.thinking);
      }
      if (m.content) {
        out.content += m.content;
        onDelta?.("text", m.content);
      }
      if (Array.isArray(m.tool_calls)) out.tool_calls.push(...m.tool_calls);
      if (j.done) stats = { evalCount: j.eval_count || 0, evalMs: (j.eval_duration || 0) / 1e6, promptCount: j.prompt_eval_count || 0 };
    }
  }
  return { msg: out, stats };
}

// ---------------------------------------------------------------- Werkstatt

function ensureWerkstatt() {
  for (const d of Object.values(W)) fs.mkdirSync(d, { recursive: true });
}

/** The knowledge the model gets with every task: wissen\*.md, newest lessons last, cut to fit the context. */
function knowledge(budgetChars) {
  ensureWerkstatt();
  let files = [];
  try {
    files = fs
      .readdirSync(W.wissen)
      .filter((f) => /\.(md|txt)$/i.test(f))
      .sort();
  } catch {
    /* none */
  }
  let out = "";
  for (const f of files) {
    let t = "";
    try {
      t = fs.readFileSync(path.join(W.wissen, f), "utf8");
    } catch {
      continue;
    }
    // the lessons file grows; its newest part matters most
    if (/lektion/i.test(f) && t.length > 6000) t = "…\n" + t.slice(-6000);
    const part = `\n\n### wissen/${f}\n${t.trim()}`;
    if (out.length + part.length > budgetChars) {
      out += `\n\n### wissen/${f}\n(zu lang für diesen Kontext, bei Bedarf mit read_file lesen: ${path.join(W.wissen, f)})`;
      continue;
    }
    out += part;
  }
  return out;
}

// ---- examples Robb marked as good (training\beispiele.jsonl): the two closest to the task go along as a pattern
const EX_FILE = () => path.join(W.training, "beispiele.jsonl");
function examples() {
  try {
    return fs
      .readFileSync(EX_FILE(), "utf8")
      .split("\n")
      .filter(Boolean)
      .map((l) => JSON.parse(l));
  } catch {
    return [];
  }
}
const wordSet = (s) => new Set((String(s).toLowerCase().match(/[a-zäöüß0-9]{4,}/g) || []).filter((w) => !/^(bitte|dass|eine|einen|einem|kannst|mach|mache|machen|noch|dann|aber|auch|oder|wenn|nicht|sein|soll|sollte|werden|wird|habe|haben|diese|dieser|dieses)$/.test(w)));
function pickExamples(prompt, n = 2, budget = 4000) {
  const q = wordSet(prompt);
  if (!q.size) return "";
  const scored = examples()
    .map((e) => {
      const w = wordSet(e.prompt);
      let s = 0;
      for (const x of q) if (w.has(x)) s++;
      return { e, s: s / Math.sqrt(w.size + 1) };
    })
    .filter((x) => x.s > 0)
    .sort((a, b) => b.s - a.s)
    .slice(0, n);
  let out = "";
  for (const { e } of scored) {
    const part = `\n\n### Beispiel (von Robb als gut markiert)\nAufgabe: ${e.prompt}\nVorgehen: ${(e.steps || []).slice(0, 14).join(" → ")}\nAntwort: ${String(e.answer || "").slice(0, 1200)}`;
    if (out.length + part.length > budget) break;
    out += part;
  }
  return out;
}

function systemPrompt(ctx, prompt) {
  const budget = Math.max(3000, Math.floor(ctx * 3 * 0.3)); // about a third of the context for the knowledge
  const ex = pickExamples(prompt, 2, Math.floor(budget / 3));
  const hasRef = fs.existsSync(path.join(REF, ".git"));
  return `Du bist "Lull", die lokale KI in Robbs Lullvane Bridge. Du läufst komplett auf Robbs eigenem PC (Ryzen 7 7700, RX 9060 XT 16 GB, 32 GB RAM, Windows 11) und arbeitest wie ein Coding-Agent: du benutzt Werkzeuge, prüfst Ergebnisse und machst weiter, bis die Aufgabe erledigt ist.

Robb spricht Deutsch und ist kein Programmierer. Antworte kurz und in einfachem Deutsch, zuerst das Ergebnis. Frag nicht nach, wenn der nächste Schritt klar ist: mach ihn. Erfinde nichts: wenn du etwas nicht weißt, lies nach (read_file, search, fetch_url) oder sag es ehrlich.

Deine Spezialgebiete: Minecraft-Server (Paper/Spigot-Plugins, Velocity, Fabric-Mods, Datapacks), Java 21/25, Maven, Gradle, Game Design für Minecraft-Netzwerke.

So arbeitest du:
- Deine Werkstatt ist ${WERKSTATT}. Neue Projekte gehören nach ${W.projekte} (Werkzeug new_project legt ein fertiges Gerüst an).
- Bauen mit build (Maven oder Gradle). Wenn der Build scheitert: Fehler lesen, Datei korrigieren, nochmal bauen. Nie aufgeben nach dem ersten Fehler.
- Testen auf einem lokalen Testserver über Donnerwerk: server_list, server_create (Paper, Fabric, Vanilla), install_to_server, server_action start, server_logs, server_command. Echte Server von Robb (nicht von dir angelegt) startest/stoppst du nur nach Rückfrage, die Bridge fragt dann selbst.
- Ehrlich bleiben: Sag nie, eine Funktion sei eingebaut, getestet oder läuft, wenn du sie nicht selbst geschrieben (write_file/edit_file), gebaut und – falls ein Testserver da ist – im Log geprüft hast. Was nicht ging, sagst du klar.
- Donnerwerk startest du nie selbst per run: server_list/server_create starten die App automatisch.
- Dateien ändern mit edit_file (genauer Text ersetzen) statt alles neu zu schreiben, wenn die Datei schon existiert. Vorher lesen.
- Befehle laufen in PowerShell (run). JDK 21 ist Standard, JDK 25 liegt daneben; Maven heißt mvn.
- Was du dir für die Zukunft merken sollst (Robbs Wünsche, Fehler die du gemacht hast, wie etwas richtig geht): remember. Das landet in wissen/lektionen.md und du bekommst es bei jeder Aufgabe wieder.
- Wenn etwas zu schwer für dich ist oder Claude (die große KI) drüberschauen soll: note_for_claude mit einer klaren Beschreibung. Claude liest deine Notizen und Protokolle.
- Geheimnisse (Schlüssel, Passwörter, Tokens, .ssh, api.json usw.) liest und nennst du nie. Die Bridge sperrt sie ohnehin.
- Testserver gibt es zweimal: lokal über Donnerwerk (schnell, nur Robb spielt) und auf Robbs Hetzner-Server mit hetzner_testserver (eigener Sandkasten /opt/lull-tests, Ports 25600-25619, Adresse IP:Port, dort können auch Freunde mitspielen). Ohne besonderen Wunsch: lokal.
- Auf dem Hetzner-Server laufen die echten Lullvane-Server (Proxy, Hub, mmo-*, Vanilla-Survival mit Spielern). Die fasst du nie an: kein Stoppen, kein Deploy, keine Dateien dort ändern, außer Robb verlangt es ausdrücklich. Mit hetzner_run darfst du schauen (Logs, Status, Speicher); alles Ändernde fragt Robb.

Robbs großes Projekt ist das Repo aetherion-plugins (das Lullvane-Netzwerk: Paper-Plugins wie AetherionCore, Items, Mining, Quests, BossEngine, dazu die Lullvane Bridge).${
    hasRef
      ? ` Du hast eine eigene Kopie davon: ${REF} (nur zum Lesen und Lernen, nie dort ändern). Bevor du etwas für Lullvane baust oder erklärst: repo_overview und repo_search benutzen, dann die Treffer mit read_file genauer lesen. Halte dich an die Muster, die du dort findest (Paketnamen, Config-Stil, wie Befehle und Events gebaut sind). Steckbriefe aller Module liegen in ${REPO_WISSEN}.`
      : " Eine Kopie davon hast du noch nicht (Robb holt sie in der Bridge unter Lokal → Training)."
  }

Heute ist ${new Date().toLocaleDateString("de-DE", { weekday: "long", day: "numeric", month: "long", year: "numeric" })}.

## Wissen aus der Werkstatt${knowledge(budget)}${ex ? "\n\n## So arbeitest du gut (Beispiele)" + ex : ""}`;
}

// ---- scaffolds

function paperPlugin(dir, name, desc, mc) {
  const cls = name.replace(/[^A-Za-z0-9]/g, "") || "Plugin";
  const pkg = "de.lullvane." + cls.toLowerCase();
  const api = /^1\.21(\.\d+)?$/.test(mc) ? mc : "1.21.1";
  const files = {
    "pom.xml": `<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <groupId>de.lullvane</groupId>
  <artifactId>${slug(name)}</artifactId>
  <version>1.0.0</version>
  <packaging>jar</packaging>
  <name>${cls}</name>
  <description>${desc.replace(/[<&]/g, "")}</description>
  <properties>
    <maven.compiler.release>21</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <repositories>
    <repository>
      <id>papermc</id>
      <url>https://repo.papermc.io/repository/maven-public/</url>
    </repository>
  </repositories>
  <dependencies>
    <dependency>
      <groupId>io.papermc.paper</groupId>
      <artifactId>paper-api</artifactId>
      <version>${api}-R0.1-SNAPSHOT</version>
      <scope>provided</scope>
    </dependency>
  </dependencies>
  <build>
    <finalName>${cls}-\${project.version}</finalName>
    <resources>
      <resource>
        <directory>src/main/resources</directory>
        <filtering>true</filtering>
      </resource>
    </resources>
  </build>
</project>
`,
    "src/main/resources/plugin.yml": `name: ${cls}
version: '\${project.version}'
main: ${pkg}.${cls}
api-version: '1.21'
description: ${JSON.stringify(desc)}
author: Robb
commands:
  ${cls.toLowerCase()}:
    description: Zeigt, dass ${cls} läuft
    usage: /${cls.toLowerCase()}
`,
    [`src/main/java/${pkg.replace(/\./g, "/")}/${cls}.java`]: `package ${pkg};

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class ${cls} extends JavaPlugin implements Listener {

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("${cls} ist an.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().sendMessage(Component.text("Willkommen! ${cls} läuft.", NamedTextColor.GOLD));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage(Component.text("${cls} " + getPluginMeta().getVersion() + " läuft.", NamedTextColor.GREEN));
        return true;
    }
}
`,
    ".gitignore": "target/\n",
    "LIESMICH.md": `# ${cls}\n\n${desc}\n\nPaper-Plugin für Minecraft ${api}. Bauen: \`mvn -B package\`, die Jar liegt dann in \`target/\`.\n`,
  };
  for (const [f, c] of Object.entries(files)) {
    const p = path.join(dir, f);
    fs.mkdirSync(path.dirname(p), { recursive: true });
    fs.writeFileSync(p, c);
  }
  return Object.keys(files);
}

function datapack(dir, name, desc, mc) {
  const ns = slug(name).replace(/-/g, "_");
  // pack_format: 1.21.1 = 48; the model can change it for other versions
  const files = {
    "pack.mcmeta": JSON.stringify({ pack: { pack_format: 48, description: desc } }, null, 2) + "\n",
    [`data/${ns}/function/load.mcfunction`]: `tellraw @a {"text":"${name} ist geladen","color":"gold"}\n`,
    [`data/${ns}/function/tick.mcfunction`]: "# läuft jeden Tick\n",
    "data/minecraft/tags/function/load.json": JSON.stringify({ values: [`${ns}:load`] }, null, 2) + "\n",
    "data/minecraft/tags/function/tick.json": JSON.stringify({ values: [`${ns}:tick`] }, null, 2) + "\n",
    "LIESMICH.md": `# ${name}\n\n${desc}\n\nDatapack für Minecraft ${mc || "1.21.1"}. Ordner in \`world/datapacks/\` des Servers kopieren, dann \`/reload\`.\n`,
  };
  for (const [f, c] of Object.entries(files)) {
    const p = path.join(dir, f);
    fs.mkdirSync(path.dirname(p), { recursive: true });
    fs.writeFileSync(p, c);
  }
  return Object.keys(files);
}

function projectKind(dir) {
  if (fs.existsSync(path.join(dir, "pom.xml"))) return "maven";
  if (fs.existsSync(path.join(dir, "build.gradle")) || fs.existsSync(path.join(dir, "build.gradle.kts"))) return "gradle";
  if (fs.existsSync(path.join(dir, "pack.mcmeta"))) return "datapack";
  return "ordner";
}

function newestJars(dir) {
  const out = [];
  for (const sub of ["target", path.join("build", "libs")]) {
    const d = path.join(dir, sub);
    try {
      for (const f of fs.readdirSync(d)) {
        if (!/\.jar$/i.test(f) || /-(sources|javadoc|dev|shaded-original)\.jar$/i.test(f) || /^original-/.test(f)) continue;
        const st = fs.statSync(path.join(d, f));
        out.push({ path: path.join(d, f), size: st.size, at: st.mtimeMs });
      }
    } catch {
      /* not built */
    }
  }
  return out.sort((a, b) => b.at - a.at);
}

function projects() {
  ensureWerkstatt();
  let names = [];
  try {
    names = fs.readdirSync(W.projekte, { withFileTypes: true }).filter((d) => d.isDirectory()).map((d) => d.name);
  } catch {
    /* none */
  }
  return names
    .map((n) => {
      const dir = path.join(W.projekte, n);
      let at = 0;
      try {
        at = fs.statSync(dir).mtimeMs;
      } catch {
        /* gone */
      }
      const jar = newestJars(dir)[0] || null;
      return { name: n, dir, kind: projectKind(dir), at, jar };
    })
    .sort((a, b) => b.at - a.at);
}

function findJdk(major) {
  try {
    const d = fs.readdirSync(JDK21).find((n) => n.startsWith(`jdk-${major}`));
    return d ? path.join(JDK21, d) : null;
  } catch {
    return null;
  }
}

/** PowerShell, hidden, with a timeout; returns exit code and the (clipped) output. */
function runShell(command, { cwd, timeoutSec = 180, signal, jdk = 21 } = {}) {
  return new Promise((resolve) => {
    const env = { ...process.env };
    const home = findJdk(jdk);
    if (home) {
      env.JAVA_HOME = home;
      env.PATH = path.join(home, "bin") + ";" + env.PATH;
    }
    delete env.ANTHROPIC_API_KEY;
    const ps = spawn("powershell.exe", ["-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", "[Console]::OutputEncoding=[Text.Encoding]::UTF8; " + command], { cwd, env, windowsHide: true });
    let out = "";
    const add = (d) => {
      out += d.toString("utf8");
      if (out.length > 400000) out = out.slice(-200000);
    };
    ps.stdout.on("data", add);
    ps.stderr.on("data", add);
    const kill = () => {
      try {
        spawn("taskkill", ["/pid", String(ps.pid), "/t", "/f"], { windowsHide: true });
      } catch {
        /* gone */
      }
    };
    const timer = setTimeout(() => {
      out += `\n[abgebrochen nach ${timeoutSec} s]`;
      kill();
    }, timeoutSec * 1000);
    signal?.addEventListener("abort", kill, { once: true });
    ps.on("close", (code) => {
      clearTimeout(timer);
      resolve({ code, out });
    });
    ps.on("error", (e) => {
      clearTimeout(timer);
      resolve({ code: -1, out: String(e.message || e) });
    });
  });
}

// ---- Donnerwerk (Robb's own server app on this PC)

function dwConn() {
  try {
    const a = JSON.parse(fs.readFileSync(DONNERWERK_API, "utf8"));
    if (a && a.port && a.token) return a;
  } catch {
    /* app not running */
  }
  return null;
}
// the health route wants the token too; any answer from it means the app runs
async function dwAlive(a) {
  try {
    await getJson(`http://127.0.0.1:${a.port}/api/health`, { timeout: 2500, headers: { Authorization: `Bearer ${a.token}` } });
    return true;
  } catch {
    return false;
  }
}
let dwStarting = null;
/** The running Donnerwerk, started if needed (only tools and the button do that; the dashboard never starts it). */
async function dwEnsure({ start = true } = {}) {
  const a = dwConn();
  if (a && (await dwAlive(a))) return a;
  if (!start) throw new Error("Donnerwerk ist aus.");
  if (dwStarting) return dwStarting;
  dwStarting = (async () => {
    if (!fs.existsSync(DONNERWERK_EXE)) throw new Error("Donnerwerk ist nicht installiert.");
    spawn(DONNERWERK_EXE, [], { detached: true, stdio: "ignore", windowsHide: false }).unref();
    for (let i = 0; i < 40; i++) {
      await sleep(750);
      const b = dwConn();
      if (b && (await dwAlive(b))) return b;
    }
    throw new Error("Donnerwerk startet nicht.");
  })().finally(() => setTimeout(() => (dwStarting = null), 5000));
  return dwStarting;
}async function dw(method, p, body, { raw, headers, timeout = 30000, start = true } = {}) {
  const a = await dwEnsure({ start });
  return getJson(`http://127.0.0.1:${a.port}/api${p}`, {
    method,
    timeout,
    headers: { Authorization: `Bearer ${a.token}`, ...(body !== undefined && !raw ? { "Content-Type": "application/json" } : {}), ...(headers || {}) },
    body: raw ? body : body !== undefined ? JSON.stringify(body) : undefined,
  });
}
async function dwServers(start = true) {
  const l = await dw("GET", "/servers", undefined, { start });
  return Array.isArray(l) ? l : l?.servers || [];
}
async function dwFind(nameOrId) {
  const all = await dwServers();
  const q = String(nameOrId || "").toLowerCase();
  const s = all.find((x) => String(x.id).toLowerCase() === q) || all.find((x) => String(x.name || "").toLowerCase() === q) || all.find((x) => String(x.name || "").toLowerCase().includes(q));
  if (!s) throw new Error(`Kein Server "${nameOrId}". Da sind: ${all.map((x) => x.name).join(", ") || "keine"}`);
  return s;
}
async function dwWaitTask(tk, signal) {
  const id = tk?.id || tk?.taskId;
  if (!id) return tk;
  for (let i = 0; i < 600; i++) {
    if (signal?.aborted) throw new Error("Abgebrochen.");
    await sleep(1500);
    const list = await dw("GET", "/tasks");
    const t = (Array.isArray(list) ? list : list?.tasks || []).find((x) => x.id === id);
    if (!t) return tk;
    if (t.state === "done" || t.status === "done") return t;
    if (t.state === "error" || t.status === "error" || t.error) throw new Error(t.error?.message || t.error || t.message || "Aufgabe fehlgeschlagen.");
  }
  throw new Error("Donnerwerk braucht zu lange.");
}
// servers the Werkstatt made itself: those it may start/stop without asking
const OWN = () => path.join(WERKSTATT, "testserver.json");
function ownServers() {
  try {
    return new Set(JSON.parse(fs.readFileSync(OWN(), "utf8")));
  } catch {
    return new Set();
  }
}
function addOwnServer(id) {
  const s = ownServers();
  s.add(String(id));
  fs.writeFileSync(OWN(), JSON.stringify([...s], null, 2));
}

// ---- Hetzner: Lull's test-server sandbox (/opt/lull-tests, ports 25600-25619) and a guarded shell

const HETZNER = "aetherion-hetzner"; // ssh alias from ~/.ssh/config (key stays where it is; Lull never sees it)
const SANDBOX_SH = "/opt/lull-tests/lull-test.sh";
const SANDBOX_VER = "lull-test.sh v1";
function sshRun(remote, { input, timeoutSec = 120, signal } = {}) {
  return new Promise((resolve) => {
    const p = spawn("ssh", ["-o", "BatchMode=yes", "-o", "ConnectTimeout=12", HETZNER, remote], { windowsHide: true });
    let out = "";
    p.stdout.on("data", (d) => (out += d));
    p.stderr.on("data", (d) => (out += d));
    const kill = () => {
      try {
        p.kill();
      } catch {
        /* gone */
      }
    };
    const t = setTimeout(() => {
      out += `\n[abgebrochen nach ${timeoutSec} s]`;
      kill();
    }, timeoutSec * 1000);
    signal?.addEventListener("abort", kill, { once: true });
    p.on("close", (code) => {
      clearTimeout(t);
      resolve({ code, out: out.toString().replace(/\r/g, "") });
    });
    p.on("error", (e) => {
      clearTimeout(t);
      resolve({ code: -1, out: String(e.message || e) });
    });
    if (input) p.stdin.end(input);
    else p.stdin.end();
  });
}
const shq = (s) => "'" + String(s).replace(/'/g, "'\\''") + "'";
let sandboxReady = false;
async function ensureSandbox(ask, signal) {
  if (sandboxReady) return true;
  const chk = await sshRun(`head -3 ${SANDBOX_SH} 2>/dev/null`, { timeoutSec: 20, signal });
  if (chk.code === 0 && chk.out.includes(SANDBOX_VER)) return (sandboxReady = true);
  if (!(await ask("Hetzner: Lulls Testserver-Sandkasten einrichten (Ordner /opt/lull-tests, Ports 25600-25619 in der Firewall öffnen). Die Live-Server bleiben unberührt."))) throw new Error("Robb hat das abgelehnt.");
  const script = fs.readFileSync(path.join(__dirname, "lull-test.sh"), "utf8").replace(/\r/g, "");
  const r = await sshRun(`mkdir -p /opt/lull-tests && cat > ${SANDBOX_SH}.new && chmod 700 ${SANDBOX_SH}.new && mv ${SANDBOX_SH}.new ${SANDBOX_SH} && bash ${SANDBOX_SH} setup`, { input: script, timeoutSec: 60, signal });
  if (r.code !== 0) throw new Error("Einrichten ging nicht: " + r.out.trim().slice(-400));
  sandboxReady = true;
  return true;
}
async function sandbox(args, { ask, signal, input, timeoutSec = 180 } = {}) {
  await ensureSandbox(ask || (async () => false), signal);
  const r = await sshRun(`bash ${SANDBOX_SH} ${args.map(shq).join(" ")}`, { input, timeoutSec, signal });
  return { ok: r.code === 0, text: r.out.trim() || "(keine Ausgabe)" };
}
// remote commands that only look: run without asking. Everything else asks (unless "Alles erlauben").
const HZ_READONLY = /^\s*(ls|cat|tail|head|grep|df|free|uptime|uname|whoami|ps|ss|top -bn1|du|wc|find|stat|systemctl\s+(status|is-active|list-units)|journalctl|bash\s+\/root\/aetherion-ops\/ae-status\.sh)\b[^;&|<>`$]*$/;
const HZ_SECRET = [/\.ssh\b/i, /\.secrets?\b/i, /helm-zugang/i, /config\.json/i, /sync-login/i, /cockpit-key/i, /\.pem\b/i, /\/etc\/shadow/i, /api[_-]?key/i, /token/i, /passw/i, /\.cloudflared/i, /\/opt\/aetherion-helm\/data/i, /\/var\/lib\/(fritzwatch|preisblitz)/i, /helm\.json/i, /\.env\b/i, /mysql\s+-p/i];

const T = (name, description, properties, required = []) => ({ type: "function", function: { name, description, parameters: { type: "object", properties, required } } });
const str = (description) => ({ type: "string", description });
const num = (description) => ({ type: "integer", description });

const TOOLS = [
  T("list_files", "Zeigt Dateien und Ordner. Ohne Pfad: die Projekte der Werkstatt.", { path: str("Ordner (absolut oder relativ zu den Projekten)"), depth: num("Tiefe 1-4, Standard 2") }),
  T("read_file", "Liest eine Textdatei mit Zeilennummern.", { path: str("Datei"), from: num("ab Zeile (1)"), lines: num("Anzahl Zeilen (Standard 400)") }, ["path"]),
  T("write_file", "Schreibt eine Datei komplett (legt Ordner an). Für neue Dateien.", { path: str("Datei"), content: str("ganzer Inhalt") }, ["path", "content"]),
  T("edit_file", "Ersetzt in einer Datei genau einen Textabschnitt. old muss genau einmal vorkommen (mit genug Umgebung).", { path: str("Datei"), old: str("alter Text, exakt"), new: str("neuer Text") }, ["path", "old", "new"]),
  T("search", "Sucht Text (Regex) in Dateien eines Ordners.", { pattern: str("Regex"), path: str("Ordner"), glob: str("Dateiendung z. B. .java") }, ["pattern"]),
  T("run", "Führt einen PowerShell-Befehl aus (z. B. mvn, git, java). Riskantes fragt Robb vorher.", { command: str("Befehl"), cwd: str("Arbeitsordner"), timeout: num("Sekunden, Standard 180, max 900"), jdk: num("21 oder 25") }, ["command"]),
  T("new_project", "Legt ein fertiges Projekt-Gerüst in der Werkstatt an: paper-plugin (Maven, Java 21) oder datapack.", { kind: { type: "string", enum: ["paper-plugin", "datapack"] }, name: str("Name, z. B. Begruessung"), description: str("Was es tun soll"), mc: str("Minecraft-Version, Standard 1.21.1") }, ["kind", "name"]),
  T("build", "Baut ein Projekt (Maven oder Gradle) und meldet die fertige Jar oder die Fehler.", { project: str("Projektname oder Ordner") }, ["project"]),
  T("server_list", "Listet die lokalen Minecraft-Server in Donnerwerk mit Zustand.", {}),
  T("server_create", "Legt einen neuen lokalen Testserver in Donnerwerk an.", { name: str("Name, z. B. Test Paper"), type: { type: "string", enum: ["paper", "fabric", "vanilla", "purpur", "velocity"] }, mc: str("Minecraft-Version, z. B. 1.21.1"), memoryMb: num("RAM in MB, Standard 3072"), port: num("Port, Standard frei") }, ["name", "type", "mc"]),
  T("server_action", "Startet, stoppt oder startet einen lokalen Server neu.", { server: str("Name"), action: { type: "string", enum: ["start", "stop", "restart"] } }, ["server", "action"]),
  T("server_command", "Schickt einen Befehl in die Konsole eines laufenden lokalen Servers.", { server: str("Name"), command: str("Befehl ohne /") }, ["server", "command"]),
  T("server_logs", "Liest die letzten Zeilen der Server-Konsole.", { server: str("Name"), lines: num("Anzahl, Standard 80") }, ["server"]),
  T("install_to_server", "Kopiert eine gebaute Jar (Plugin/Mod) auf einen lokalen Server (plugins bzw. mods). Danach Server neu starten.", { server: str("Name"), jar: str("Pfad zur Jar oder Projektname") }, ["server", "jar"]),
  T("hetzner_testserver", "Testserver auf Robbs Hetzner-Server (eigener Sandkasten, Ports 25600-25619, die Live-Server sind tabu). Für Tests, die Freunde mitspielen sollen oder die mehr Leistung brauchen.", { action: { type: "string", enum: ["list", "create", "start", "stop", "logs", "cmd", "install", "delete"] }, name: str("Name, nur a-z 0-9 -, z. B. heal-test"), type: { type: "string", enum: ["paper", "vanilla"] }, mc: str("Minecraft-Version, Standard 1.21.1"), memoryMb: num("RAM in MB, 1024-8192, Standard 3072"), command: str("bei cmd: Konsolenbefehl ohne /"), jar: str("bei install: Pfad zur Jar oder Projektname"), lines: num("bei logs: Anzahl Zeilen") }, ["action"]),
  T("hetzner_run", "Führt einen Shell-Befehl auf Robbs Hetzner-Server aus (Linux, root). Nur lesen geht ohne Rückfrage; alles, was etwas ändert, fragt Robb. Geheimnisse sind gesperrt.", { command: str("Bash-Befehl"), timeout: num("Sekunden, Standard 60, max 600") }, ["command"]),
  T("repo_search","Sucht im Lullvane-Repo (aetherion-plugins) nach Code und Configs: Klassennamen, Begriffe, Befehle, Config-Schlüssel. Gibt die besten Stellen mit Zeilennummern.", { query: str("Suchwörter, z. B. 'boss phase damage' oder 'VeinListener'"), module: str("optional: nur in diesem Modul, z. B. AetherionMining") }, ["query"]),
  T("repo_overview", "Übersicht über das Lullvane-Repo oder den Steckbrief eines Moduls (Zweck, Befehle, Configs, Klassen).", { module: str("optional: Modulname, z. B. BossEngine") }),
  T("fetch_url","Liest eine Doku-Seite (nur PaperMC, Fabric, Modrinth, Minecraft-Wiki, GitHub, Oracle, Gradle, Maven).", { url: str("https-Adresse") }, ["url"]),
  T("remember", "Merkt sich eine Lektion dauerhaft (Robbs Wunsch, ein gelöster Fehler, wie etwas richtig geht).", { lesson: str("ein bis drei Sätze") }, ["lesson"]),
  T("note_for_claude", "Schreibt Claude (der großen KI) eine Notiz: Frage, Bitte um Review, zu schwere Aufgabe.", { title: str("kurzer Titel"), text: str("was Claude wissen/tun soll, mit Pfaden") }, ["title", "text"]),
];

function summarize(name, a) {
  a = a || {};
  const s = a.command || a.path || a.project || a.url || a.server || a.name || a.pattern || a.lesson || a.title || "";
  return String(s || JSON.stringify(a)).slice(0, 300) + (a.action ? " · " + a.action : "");
}

async function walk(dir, depth, out, prefix = "") {
  let items = [];
  try {
    items = await fsp.readdir(dir, { withFileTypes: true });
  } catch (e) {
    out.push(prefix + "(nicht lesbar: " + e.code + ")");
    return;
  }
  items = items.filter((d) => !/^(node_modules|\.git|target|build|\.gradle|\.idea|out)$/.test(d.name)).sort((a, b) => Number(b.isDirectory()) - Number(a.isDirectory()) || a.name.localeCompare(b.name));
  for (const d of items.slice(0, 200)) {
    const p = path.join(dir, d.name);
    if (isSecret(p)) continue;
    out.push(prefix + d.name + (d.isDirectory() ? "/" : ""));
    if (d.isDirectory() && depth > 1 && out.length < 600) await walk(p, depth - 1, out, prefix + "  ");
  }
  if (items.length > 200) out.push(prefix + `… und ${items.length - 200} weitere`);
}

async function grep(root, re, ext, out) {
  const stack = [root];
  let seen = 0;
  while (stack.length && out.length < 120 && seen < 4000) {
    const dir = stack.pop();
    let items = [];
    try {
      items = await fsp.readdir(dir, { withFileTypes: true });
    } catch {
      continue;
    }
    for (const d of items) {
      const p = path.join(dir, d.name);
      if (isSecret(p) || /^(node_modules|\.git|target|build|\.gradle|out|dist)$/.test(d.name)) continue;
      if (d.isDirectory()) stack.push(p);
      else if (!ext || d.name.toLowerCase().endsWith(ext.toLowerCase())) {
        seen++;
        let t = "";
        try {
          const st = await fsp.stat(p);
          if (st.size > 1_500_000) continue;
          t = await fsp.readFile(p, "utf8");
        } catch {
          continue;
        }
        if (t.includes("\u0000")) continue;
        const lines = t.split(/\r?\n/);
        for (let i = 0; i < lines.length && out.length < 120; i++) if (re.test(lines[i])) out.push(`${p}:${i + 1}: ${lines[i].trim().slice(0, 200)}`);
      }
    }
  }
}

function resolveProject(p) {
  const direct = resolvePath(p, W.projekte);
  if (fs.existsSync(direct)) return direct;
  const hit = projects().find((x) => x.name.toLowerCase() === String(p).toLowerCase() || x.name.toLowerCase().includes(String(p).toLowerCase()));
  if (hit) return hit.dir;
  throw new Error(`Kein Projekt "${p}". Da sind: ${projects().map((x) => x.name).join(", ") || "keine"}`);
}

async function buildProject(dir, signal) {
  const kind = projectKind(dir);
  let cmd;
  if (kind === "maven") cmd = "mvn -B -q -DskipTests package";
  else if (kind === "gradle") cmd = fs.existsSync(path.join(dir, "gradlew.bat")) ? ".\\gradlew.bat build --console=plain -q" : "gradle build --console=plain -q";
  else if (kind === "datapack") return { ok: true, text: "Ein Datapack muss nicht gebaut werden. Ordner in world/datapacks kopieren und /reload." };
  else throw new Error("Weder pom.xml noch build.gradle gefunden.");
  const jdk = /JavaLanguageVersion\.of\(25\)|<maven\.compiler\.release>25|release\s*=\s*25/.test(readSafe(path.join(dir, "pom.xml")) + readSafe(path.join(dir, "build.gradle.kts")) + readSafe(path.join(dir, "build.gradle"))) ? 25 : 21;
  const started = Date.now();
  const r = await runShell(cmd, { cwd: dir, timeoutSec: 900, signal, jdk });
  const jars = newestJars(dir).filter((j) => j.at >= started - 2000);
  const ok = r.code === 0 && jars.length > 0;
  return { ok, text: ok ? `Build OK (${Math.round((Date.now() - started) / 1000)} s). Jar: ${jars[0].path}` + (r.out.trim() ? "\n" + clip(r.out, 3000) : "") : `Build fehlgeschlagen (Exit ${r.code}).\n` + clip(r.out, TOOL_OUT - 200), jar: jars[0]?.path };
}
function readSafe(p) {
  try {
    return fs.readFileSync(p, "utf8");
  } catch {
    return "";
  }
}

async function installJar(serverName, jarArg) {
  let jar = jarArg;
  if (!/\.jar$/i.test(String(jar))) {
    const dir = resolveProject(jar);
    jar = newestJars(dir)[0]?.path;
    if (!jar) throw new Error("Das Projekt hat noch keine gebaute Jar. Erst build.");
  }
  jar = resolvePath(jar, W.projekte);
  if (isSecret(jar)) throw new Error("Gesperrt.");
  if (!fs.existsSync(jar)) throw new Error("Jar nicht gefunden: " + jar);
  const s = await dwFind(serverName);
  const data = await fsp.readFile(jar);
  await dw("POST", `/servers/${encodeURIComponent(s.id)}/addons/upload`, data, { raw: true, headers: { "Content-Type": "application/java-archive", "X-Filename": encodeURIComponent(path.basename(jar)) }, timeout: 60000 });
  return `${path.basename(jar)} liegt jetzt auf "${s.name}". Server neu starten, damit es lädt.`;
}

/** Runs one tool. ask(text) resolves true when Robb allows (or everything is allowed in this chat). */
async function runTool(name, a, { ask, signal }) {
  a = a && typeof a === "object" ? a : {};
  switch (name) {
    case "list_files": {
      const dir = a.path ? resolvePath(a.path) : W.projekte;
      if (isSecret(dir)) return "Gesperrt (Geheimnisse).";
      const out = [dir];
      await walk(dir, Math.max(1, Math.min(4, a.depth || 2)), out, "  ");
      return out.join("\n");
    }
    case "read_file": {
      const p = resolvePath(a.path);
      if (isSecret(p)) return "Gesperrt: diese Datei enthält Geheimnisse und ist für dich tabu.";
      const st = await fsp.stat(p);
      if (st.isDirectory()) return "Das ist ein Ordner. Nimm list_files.";
      if (st.size > 5_000_000) return "Datei zu groß (" + st.size + " Bytes).";
      const t = await fsp.readFile(p, "utf8");
      if (t.includes("\u0000")) return "Keine Textdatei.";
      const lines = t.split(/\r?\n/);
      const from = Math.max(1, a.from || 1);
      const n = Math.max(1, Math.min(2000, a.lines || 400));
      const part = lines.slice(from - 1, from - 1 + n).map((l, i) => `${String(from + i).padStart(5)}  ${l}`);
      return part.join("\n") + (from - 1 + n < lines.length ? `\n… (${lines.length} Zeilen gesamt, weiter mit from=${from + n})` : "");
    }
    case "write_file":
    case "edit_file": {
      const p = resolvePath(a.path);
      if (isSecret(p)) return "Gesperrt (Geheimnisse).";
      if (!writeOk(p) && !(await ask(`${name === "write_file" ? "Datei schreiben" : "Datei ändern"} außerhalb der Werkstatt: ${p}`))) return "Robb hat das abgelehnt.";
      if (name === "write_file") {
        if (typeof a.content !== "string") return "content fehlt.";
        await fsp.mkdir(path.dirname(p), { recursive: true });
        await fsp.writeFile(p, a.content);
        return `Geschrieben: ${p} (${a.content.split("\n").length} Zeilen)`;
      }
      const t = await fsp.readFile(p, "utf8");
      if (typeof a.old !== "string" || typeof a.new !== "string") return "old und new fehlen.";
      const n = t.split(a.old).length - 1;
      if (n === 0) return "Der alte Text kommt nicht vor. Lies die Datei nochmal (read_file) und nimm den Text exakt.";
      if (n > 1) return `Der alte Text kommt ${n}x vor. Nimm mehr Umgebung, damit er eindeutig ist.`;
      await fsp.writeFile(p, t.replace(a.old, () => a.new));
      return `Geändert: ${p}`;
    }
    case "search": {
      let re;
      try {
        re = new RegExp(a.pattern, "i");
      } catch {
        re = new RegExp(String(a.pattern).replace(/[.*+?^${}()|[\]\\]/g, "\\$&"), "i");
      }
      const root = a.path ? resolvePath(a.path) : W.projekte;
      if (isSecret(root)) return "Gesperrt.";
      const out = [];
      await grep(root, re, a.glob ? (a.glob.startsWith(".") ? a.glob : "." + a.glob.replace(/^\*\.?/, "")) : "", out);
      return out.length ? out.join("\n") : "Nichts gefunden.";
    }
    case "run": {
      const cmd = String(a.command || "").trim();
      if (!cmd) return "Kein Befehl.";
      if (SECRET_IN_CMD.some((r) => r.test(cmd))) return "Gesperrt: der Befehl berührt Geheimnisse (Schlüssel, Zugänge). Das darfst du nicht.";
      if (RISKY.some((r) => r.test(cmd)) && !(await ask(cmd))) return "Robb hat das abgelehnt.";
      const cwd = a.cwd ? resolvePath(a.cwd) : W.projekte;
      const r = await runShell(cmd, { cwd: fs.existsSync(cwd) ? cwd : W.projekte, timeoutSec: Math.max(5, Math.min(900, a.timeout || 180)), signal, jdk: a.jdk === 25 ? 25 : 21 });
      return `Exit ${r.code}\n` + clip(r.out.trim() || "(keine Ausgabe)");
    }
    case "new_project": {
      const name = String(a.name || "").trim();
      if (!name) return "Name fehlt.";
      const dir = path.join(W.projekte, slug(name));
      if (fs.existsSync(dir)) return `Gibt es schon: ${dir}. Nimm einen anderen Namen oder arbeite darin weiter.`;
      const desc = String(a.description || name).slice(0, 300);
      const files = a.kind === "datapack" ? datapack(dir, name, desc, a.mc) : paperPlugin(dir, name, desc, a.mc || "1.21.1");
      return `Projekt angelegt: ${dir}\nDateien:\n${files.map((f) => "  " + f).join("\n")}\n\nWICHTIG: Das ist NUR ein Gerüst mit Beispielcode (Join-Nachricht + ein Test-Befehl). Die eigentliche Aufgabe ist damit NICHT erledigt. Jetzt: Hauptklasse lesen, die gewünschte Funktion mit write_file/edit_file selbst schreiben, Befehle in plugin.yml eintragen, dann build.`;
    }
    case "build": {
      const r = await buildProject(resolveProject(a.project), signal);
      return r.text;
    }
    case "server_list": {
      const own = ownServers();
      const l = await dwServers();
      if (!l.length) return "Keine Server in Donnerwerk.";
      return l.map((s) => `${s.name} · ${s.state || s.status || "?"} · ${s.type || ""} ${s.mcVersion || s.version || ""} · Port ${s.port ?? s.properties?.port ?? "?"}${own.has(String(s.id)) ? " · Testserver der Werkstatt" : ""}`).join("\n");
    }
    case "server_create": {
      const spec = {
        type: a.type || "paper",
        mcVersion: a.mc || "1.21.1",
        name: String(a.name || "Werkstatt Test").slice(0, 60),
        memoryMb: Math.max(1024, Math.min(12288, a.memoryMb || 3072)),
        installJava: true,
        acceptEula: true,
        autoStart: false,
        backupHours: 0,
        properties: { motd: "Werkstatt · " + (a.name || "Test"), maxPlayers: 5, ...(a.port ? { port: a.port } : {}), gamemode: "creative", difficulty: "easy", onlineMode: true },
      };
      if (spec.type === "fabric") {
        try {
          const loaders = await dw("GET", `/versions/fabric/${encodeURIComponent(spec.mcVersion)}/loaders`);
          spec.loaderVersion = (loaders.find((x) => x.stable) || loaders[0])?.id;
        } catch {
          /* Donnerwerk picks */
        }
      }
      const tk = await dw("POST", "/servers", spec, { timeout: 60000 });
      const t = await dwWaitTask(tk, signal);
      const s = await dwFind(spec.name).catch(() => null);
      if (s) addOwnServer(s.id);
      return `Testserver "${spec.name}" (${spec.type} ${spec.mcVersion}) ist bereit${s ? ", Port " + (s.port ?? s.properties?.port ?? "?") : ""}. ${t?.result?.message || ""}`.trim();
    }
    case "server_action": {
      const s = await dwFind(a.server);
      const act = ["start", "stop", "restart"].includes(a.action) ? a.action : "start";
      if (act !== "start" && !ownServers().has(String(s.id)) && !(await ask(`Server "${s.name}" ${act === "stop" ? "stoppen" : "neu starten"} (nicht von der Werkstatt angelegt, evtl. sind Freunde online)`))) return "Robb hat das abgelehnt.";
      await dw("POST", `/servers/${encodeURIComponent(s.id)}/${act}`, {});
      if (act === "stop") return `"${s.name}" wird gestoppt.`;
      // wait until it is up (or crashed), then show the tail of the log
      for (let i = 0; i < 90; i++) {
        if (signal?.aborted) break;
        await sleep(2000);
        const cur = await dwFind(s.id).catch(() => null);
        const st = cur?.state || cur?.status;
        if (st === "online" || st === "crashed" || st === "offline") {
          const log = await dw("GET", `/servers/${encodeURIComponent(s.id)}/console?lines=40`).catch(() => null);
          const lines = Array.isArray(log) ? log : log?.lines || [];
          return `"${s.name}" ist ${st === "online" ? "online" : st === "crashed" ? "ABGESTÜRZT" : "aus"}.\nLetzte Zeilen:\n` + clip(lines.map((l) => (typeof l === "string" ? l : l.text || l.line || "")).join("\n"), 5000);
        }
      }
      return `"${s.name}" startet noch. Später server_logs lesen.`;
    }
    case "server_command": {
      const s = await dwFind(a.server);
      const c = String(a.command || "").replace(/^\//, "");
      if (/^(stop|op |deop |ban|pardon|whitelist (off|remove))/i.test(c) && !ownServers().has(String(s.id)) && !(await ask(`Befehl auf "${s.name}": ${c}`))) return "Robb hat das abgelehnt.";
      await dw("POST", `/servers/${encodeURIComponent(s.id)}/command`, { command: c });
      await sleep(1500);
      const log = await dw("GET", `/servers/${encodeURIComponent(s.id)}/console?lines=12`).catch(() => null);
      const lines = Array.isArray(log) ? log : log?.lines || [];
      return "Gesendet. Konsole danach:\n" + lines.map((l) => (typeof l === "string" ? l : l.text || l.line || "")).join("\n");
    }
    case "server_logs": {
      const s = await dwFind(a.server);
      const n = Math.max(10, Math.min(400, a.lines || 80));
      const log = await dw("GET", `/servers/${encodeURIComponent(s.id)}/console?lines=${n}`);
      const lines = Array.isArray(log) ? log : log?.lines || [];
      return `${s.name} (${s.state || s.status}):\n` + clip(lines.slice(-n).map((l) => (typeof l === "string" ? l : l.text || l.line || "")).join("\n"));
    }
    case "install_to_server":
      return installJar(a.server, a.jar);
    case "hetzner_testserver": {
      const act = String(a.action || "list");
      const nm = String(a.name || "").toLowerCase().replace(/[^a-z0-9-]+/g, "-").replace(/^-+|-+$/g, "").slice(0, 31);
      if (act !== "list" && !nm) return "Name fehlt.";
      if (act === "delete" && !(await ask(`Hetzner-Testserver "${nm}" löschen (Welt und Dateien weg)`))) return "Robb hat das abgelehnt.";
      let r;
      if (act === "list") r = await sandbox(["list"], { ask, signal });
      else if (act === "create") r = await sandbox(["create", nm, a.type === "vanilla" ? "vanilla" : "paper", String(a.mc || "1.21.1"), String(Math.max(1024, Math.min(8192, a.memoryMb || 3072)))], { ask, signal, timeoutSec: 300 });
      else if (act === "start" || act === "stop") {
        r = await sandbox([act, nm], { ask, signal, timeoutSec: 90 });
        if (act === "start" && r.ok) {
          // wait for "Done (" or a crash, then show the end of the log
          for (let i = 0; i < 60 && !signal?.aborted; i++) {
            await sleep(3000);
            const l = await sandbox(["logs", nm, "30"], { ask, signal, timeoutSec: 30 });
            if (/Done \(|Exception|Error occurred|FAILED|failed to bind/i.test(l.text)) return r.text + "\n" + clip(l.text, 5000);
          }
        }
      } else if (act === "logs") r = await sandbox(["logs", nm, String(Math.max(10, Math.min(400, a.lines || 80)))], { ask, signal });
      else if (act === "cmd") r = await sandbox(["cmd", nm, String(a.command || "").replace(/^\//, "")], { ask, signal });
      else if (act === "install") {
        let jar = String(a.jar || "");
        if (!/\.jar$/i.test(jar)) jar = newestJars(resolveProject(jar))[0]?.path || "";
        if (!jar) return "Keine gebaute Jar gefunden. Erst build.";
        jar = resolvePath(jar, W.projekte);
        if (isSecret(jar) || !fs.existsSync(jar)) return "Jar nicht gefunden: " + jar;
        r = await sandbox(["install", nm, path.basename(jar).replace(/[^A-Za-z0-9._-]/g, "-")], { ask, signal, input: fs.readFileSync(jar), timeoutSec: 120 });
      } else if (act === "delete") r = await sandbox(["delete", nm], { ask, signal });
      else return "Unbekannte Aktion.";
      return clip(r.text);
    }
    case "hetzner_run": {
      const c = String(a.command || "").trim();
      if (!c) return "Kein Befehl.";
      if (HZ_SECRET.some((x) => x.test(c))) return "Gesperrt: der Befehl berührt Geheimnisse oder Zugangsdaten auf dem Server.";
      if (!HZ_READONLY.test(c) && !(await ask(`Hetzner (root): ${c}`))) return "Robb hat das abgelehnt.";
      const r = await sshRun(c, { timeoutSec: Math.max(5, Math.min(600, a.timeout || 60)), signal });
      return `Exit ${r.code}\n` + clip(r.out.trim() || "(keine Ausgabe)");
    }
    case "repo_search":
      return repo.searchText(REF, String(a.query || ""), { module: a.module ? String(a.module) : undefined });
    case "repo_overview": {
      if (!fs.existsSync(path.join(REF, ".git"))) return "Noch keine Repo-Kopie. Robb holt sie in der Bridge: Lokal → Training → Repo holen.";
      if (a.module) {
        const mods = repo.modules(REF);
        const m = mods.find((x) => x.toLowerCase() === String(a.module).toLowerCase()) || mods.find((x) => x.toLowerCase().includes(String(a.module).toLowerCase()));
        if (!m) return `Kein Modul "${a.module}". Da sind: ${mods.join(", ")}`;
        const f = path.join(REPO_WISSEN, m + ".md");
        return fs.existsSync(f) ? clip(readSafe(f), 14000) : `Für ${m} gibt es noch keinen Steckbrief (Training → Repo studieren). Ordner: ${path.join(REF, m)}`;
      }
      const o = path.join(REPO_WISSEN, "_uebersicht.md");
      return fs.existsSync(o) ? clip(readSafe(o), 14000) : `Module: ${repo.modules(REF).join(", ")}\n(Noch nicht studiert: Training → Repo studieren.)`;
    }
    case "fetch_url": {
      const u = String(a.url || "");
      if (!WEB_OK.test(u)) return "Diese Seite ist nicht freigegeben. Erlaubt: PaperMC, Fabric, Modrinth, Minecraft-Wiki, GitHub, Oracle, Gradle, Maven, Velocity, Kyori.";
      const r = await fetch(u, { signal: AbortSignal.timeout(20000), headers: { "User-Agent": "LullvaneBridge-Lokal/1.0" } });
      let t = await r.text();
      if (/html/i.test(r.headers.get("content-type") || ""))
        t = t
          .replace(/<script[\s\S]*?<\/script>|<style[\s\S]*?<\/style>|<nav[\s\S]*?<\/nav>/gi, "")
          .replace(/<\/(p|div|h\d|li|pre|tr)>/gi, "\n")
          .replace(/<[^>]+>/g, "")
          .replace(/&lt;/g, "<")
          .replace(/&gt;/g, ">")
          .replace(/&amp;/g, "&")
          .replace(/&quot;/g, '"')
          .replace(/&#39;/g, "'")
          .replace(/\n\s*\n\s*\n+/g, "\n\n");
      return `HTTP ${r.status}\n` + clip(t.trim(), 14000);
    }
    case "remember": {
      const l = String(a.lesson || "").trim();
      if (!l) return "Leer.";
      ensureWerkstatt();
      const f = path.join(W.wissen, "lektionen.md");
      if (!fs.existsSync(f)) fs.writeFileSync(f, "# Lektionen\n\nWas Lull sich gemerkt hat (neueste unten). Robb oder Claude dürfen hier aufräumen.\n");
      await fsp.appendFile(f, `\n- ${day()}: ${l.replace(/\s*\n\s*/g, " ")}`);
      return "Gemerkt.";
    }
    case "note_for_claude": {
      ensureWerkstatt();
      const f = path.join(W.anClaude, `${day()}-${slug(a.title)}.md`);
      await fsp.appendFile(f, `# ${a.title || "Notiz"}\n\n_${day()} ${clock()}, von Lull (lokale KI)_\n\n${a.text || ""}\n\n`);
      return "Notiz für Claude liegt in " + f;
    }
    default:
      return "Unbekanntes Werkzeug: " + name;
  }
}

// ---------------------------------------------------------------- protocol (for Claude and for Robb)

function protocol(entry) {
  try {
    ensureWerkstatt();
    const base = path.join(W.protokoll, day());
    fs.appendFileSync(base + ".jsonl", JSON.stringify({ t: new Date().toISOString(), ...entry }) + "\n");
    let md = "";
    if (entry.k === "user") md = `\n\n## ${clock()} · ${entry.title || "Chat"} · ${entry.model}\n\n**Robb:** ${entry.text}\n`;
    else if (entry.k === "tool") md = `\n- \`${entry.name}\` ${String(entry.text).replace(/\n/g, " ").slice(0, 300)}`;
    else if (entry.k === "result") md = `\n  ${entry.bad ? "⚠ " : "→ "}${String(entry.text).replace(/\s*\n\s*/g, " ⏎ ").slice(0, 400)}`;
    else if (entry.k === "text") md = `\n\n**Lull:** ${entry.text}\n`;
    else if (entry.k === "ask") md = `\n- ❓ fragt: ${entry.text}`;
    else if (entry.k === "done") md = `\n\n_${entry.ok ? "fertig" : "abgebrochen: " + (entry.why || "")} · ${entry.turns} Schritte · ${entry.tokens} Tokens · ${entry.tps} Tokens/s_\n`;
    else if (entry.k === "error") md = `\n\n**Fehler:** ${entry.text}\n`;
    if (md) fs.appendFileSync(base + ".md", md);
  } catch {
    /* a protocol must never stop the run */
  }
}

// ---------------------------------------------------------------- conversation memory per chat

const convDir = () => path.join(app.getPath("userData"), "local-ai", "chats");
function loadConv(id) {
  try {
    const a = JSON.parse(fs.readFileSync(path.join(convDir(), id + ".json"), "utf8"));
    return Array.isArray(a) ? a : [];
  } catch {
    return [];
  }
}
function saveConv(id, msgs) {
  try {
    fs.mkdirSync(convDir(), { recursive: true });
    fs.writeFileSync(path.join(convDir(), id + ".json"), JSON.stringify(msgs.slice(-200)));
  } catch {
    /* next time */
  }
}
/** Fits the history into the context: old tool results shrink first, then the oldest turns go. */
function fit(history, budgetChars) {
  const size = (m) => (m.content || "").length + JSON.stringify(m.tool_calls || "").length + 20;
  let h = history.map((m) => ({ ...m }));
  let total = h.reduce((s, m) => s + size(m), 0);
  for (let i = 0; total > budgetChars && i < h.length - 6; i++) {
    if (h[i].role === "tool" && h[i].content.length > 300) {
      total -= h[i].content.length - 120;
      h[i].content = h[i].content.slice(0, 120) + " … [alt, gekürzt]";
    }
  }
  while (total > budgetChars && h.length > 2) {
    total -= size(h.shift());
    while (h.length && h[0].role === "tool") total -= size(h.shift()); // never start with a dangling tool answer
  }
  return h;
}

// ---------------------------------------------------------------- the run

const listeners = new Set();

function register(panelOrigin) {
  const ok = (e) => {
    try {
      return new URL(e.senderFrame.url).origin === panelOrigin;
    } catch {
      return false;
    }
  };
  let current = null; // { ac, asks, chat, title, allowAll }
  let stamp = "";
  let evN = 0;
  let lastSpeed = null;
  const lastRuns = new Map(); // chat -> the last finished run, for 👍/👎

  // one background job at a time (fetch the repo, study it); its lines go to every window
  let job = null; // { kind, lines: [], running, ok, ac }
  const jobLine = (t) => {
    if (!job) return;
    job.lines.push(`${clock()} ${t}`);
    if (job.lines.length > 200) job.lines.shift();
    for (const w of BrowserWindow.getAllWindows()) if (!w.isDestroyed()) w.webContents.send("local:job", { kind: job.kind, line: job.lines[job.lines.length - 1], running: job.running });
  };
  const runJob = (kind, fn) => {
    if (job?.running) throw new Error("Es läuft schon: " + job.kind);
    job = { kind, lines: [], running: true, ok: false, ac: new AbortController() };
    const me = job;
    (async () => {
      try {
        await fn(me.ac.signal);
        me.ok = true;
        jobLine("Fertig.");
      } catch (e) {
        jobLine("Fehler: " + (e.message || e));
      } finally {
        me.running = false;
        jobLine(me.ok ? "✓" : "✗");
      }
    })();
    return { ok: true };
  };
  // a plain answer from the local model (no tools): used when she writes her module summaries
  const summarizeWith = (model, ctx, signal) => async (prompt) => {
    const r = await chatOnce({ model, ctx, signal, messages: [{ role: "system", content: "Du bist Lull, Robbs lokale KI. Du schreibst knappe, genaue Notizen auf Deutsch für dich selbst." }, { role: "user", content: prompt }] });
    return r.msg.content;
  };
  const stats = () => {
    const out = { runs: 0, ok: 0, tools: {}, tokens: 0, tpsSum: 0, tpsN: 0, asks: 0, blocked: 0, days: [] };
    let files = [];
    try {
      files = fs.readdirSync(W.protokoll).filter((f) => f.endsWith(".jsonl")).sort().slice(-30);
    } catch {
      /* none */
    }
    for (const f of files) {
      let n = 0;
      for (const l of readSafe(path.join(W.protokoll, f)).split("\n")) {
        if (!l) continue;
        let e;
        try {
          e = JSON.parse(l);
        } catch {
          continue;
        }
        if (e.k === "user") {
          out.runs++;
          n++;
        } else if (e.k === "done") {
          if (e.ok) out.ok++;
          out.tokens += e.tokens || 0;
          if (e.tps) {
            out.tpsSum += e.tps;
            out.tpsN++;
          }
        } else if (e.k === "tool") out.tools[e.name] = (out.tools[e.name] || 0) + 1;
        else if (e.k === "ask") out.asks++;
        else if (e.k === "result" && /^Gesperrt/.test(e.text || "")) out.blocked++;
      }
      out.days.push({ day: f.replace(".jsonl", ""), runs: n });
    }
    const lessons = readSafe(path.join(W.wissen, "lektionen.md"))
      .split("\n")
      .filter((l) => l.startsWith("- ")).length;
    return { ...out, tps: out.tpsN ? Math.round((out.tpsSum / out.tpsN) * 10) / 10 : 0, examples: examples().length, lessons };
  };

  const emit = (chat, ev) => {
    const full = { ...ev, chat, eid: stamp + "-" + ++evN };
    for (const w of BrowserWindow.getAllWindows()) if (!w.isDestroyed()) w.webContents.send("local:event", full);
    if (ev.k !== "delta") {
      protocol({ ...ev, chat, title: current?.title, model: current?.model });
      for (const f of listeners) {
        try {
          f(full, current);
        } catch {
          /* popups never stop a run */
        }
      }
    }
  };

  const startRun = async (req) => {
    if (current) return { ok: false, error: "Lull arbeitet schon an einer Aufgabe." };
    if (!req || typeof req.prompt !== "string" || !req.prompt.trim()) return { ok: false, error: "Leere Aufgabe." };
    const chat = typeof req.chatId === "string" ? req.chatId.replace(/[^a-z0-9]/gi, "").slice(0, 40) : "";
    if (!chat) return { ok: false, error: "Kein Chat." };
    try {
      await ensureOllama();
    } catch (e) {
      return { ok: false, error: e.message };
    }
    const installed = (await models().catch(() => [])).map((m) => m.name);
    const prof = PROFILES.find((p) => p.id === req.profile);
    let model = typeof req.model === "string" && installed.includes(req.model) ? req.model : prof && installed.includes(prof.model) ? prof.model : PROFILES.map((p) => p.model).find((m) => installed.includes(m)) || installed[0];
    if (!model) return { ok: false, error: "Kein Modell in Ollama installiert." };
    const ctx = CTX_CHOICES.includes(Number(req.ctx)) ? Number(req.ctx) : prof?.ctx || 16384;
    stamp = Date.now().toString(36);
    evN = 0;
    const ac = new AbortController();
    const asks = new Map();
    current = { ac, asks, chat, title: typeof req.title === "string" ? req.title.slice(0, 80) : "", allowAll: req.allowAll === true, model };
    const run = current;
    const send = (ev) => emit(chat, ev);
    let seq = 0;
    const ask = async (text) => {
      if (run.allowAll) return true;
      const id = String(++seq);
      send({ k: "ask", id, text: String(text).slice(0, 400) });
      const allowed = await new Promise((res) => {
        asks.set(id, res);
        ac.signal.addEventListener("abort", () => res(false), { once: true });
      });
      asks.delete(id);
      return allowed;
    };
    send({ k: "begin", model, ctx });
    send({ k: "user", text: req.prompt });

    (async () => {
      let turns = 0;
      let tokens = 0;
      let evalMs = 0;
      let okEnd = false;
      let why = "";
      // thinking only on "Gründlich": otherwise Qwen thinks silently by default and sometimes ends with no answer at all
      let think = req.think === true;
      const steps = [];
      let scaffolded = false;
      let wrote = false;
      let nudged = false;
      let answerText = "";
      const history = loadConv(chat);
      history.push({ role: "user", content: req.prompt });
      try {
        for (; turns < MAX_STEPS; turns++) {
          if (ac.signal.aborted) throw new Error("Abgebrochen.");
          const sys = systemPrompt(ctx, req.prompt);
          const msgs = [{ role: "system", content: sys }, ...fit(history, Math.max(6000, ctx * 3 - sys.length - 4000))];
          let r;
          try {
            r = await chatOnce({ model, messages: msgs, tools: TOOLS, ctx, think, signal: ac.signal, onDelta: (kind, t) => send({ k: "delta", kind, text: t }) });
          } catch (e) {
            // a model without thinking support: once more without it
            if (think !== undefined && /think/i.test(e.message)) {
              think = undefined;
              r = await chatOnce({ model, messages: msgs, tools: TOOLS, ctx, signal: ac.signal, onDelta: (kind, t) => send({ k: "delta", kind, text: t }) });
            } else if (/tools?/i.test(e.message) && /support/i.test(e.message)) throw new Error(`Das Modell ${model} kann keine Werkzeuge benutzen. Nimm Stark oder Schnell.`);
            else throw e;
          }
          tokens += r.stats.evalCount || 0;
          evalMs += r.stats.evalMs || 0;
          const m = r.msg;
          const text = (m.content || "").trim();
          if (text) {
            send({ k: "text", text });
            answerText = text;
          }
          const entry = { role: "assistant", content: m.content || "" };
          if (m.tool_calls.length) entry.tool_calls = m.tool_calls;
          history.push(entry);
          if (!m.tool_calls.length) {
            // a scaffold and not one line of her own code: that is not done, whatever she says. Back to work, once.
            if (scaffolded && !wrote && !nudged) {
              nudged = true;
              send({ k: "result", bad: true, text: "Bridge: Lull hat nur das Gerüst angelegt und noch keinen eigenen Code geschrieben. Sie macht weiter." });
              history.push({ role: "user", content: "Stopp: Du hast nur das Projekt-Gerüst angelegt und keine einzige Datei selbst geschrieben oder geändert. Die Aufgabe ist NICHT erledigt. Lies die Hauptklasse und plugin.yml, schreib die verlangte Funktion mit write_file/edit_file, bau neu und melde erst dann." });
              continue;
            }
            // she worked but said nothing at the end: ask once for the short report Robb reads
            if (!text && steps.length && !answerText) {
              history.push({ role: "user", content: "Sag Robb jetzt in 1-3 kurzen Sätzen auf Deutsch, was du gemacht hast und was das Ergebnis ist (mit Pfad/Port, falls es eins gibt)." });
              const sys2 = systemPrompt(ctx, req.prompt);
              const r2 = await chatOnce({ model, messages: [{ role: "system", content: sys2 }, ...fit(history, Math.max(6000, ctx * 3 - sys2.length - 4000))], ctx, think: false, signal: ac.signal, onDelta: (kind, t) => send({ k: "delta", kind, text: t }) }).catch(() => null);
              history.pop();
              const t2 = (r2?.msg.content || "").trim();
              if (t2) {
                send({ k: "text", text: t2 });
                answerText = t2;
                history.push({ role: "assistant", content: t2 });
              }
            }
            okEnd = true;
            break;
          }
          for (const call of m.tool_calls) {
            const name = call.function?.name || "";
            let args = call.function?.arguments;
            if (typeof args === "string") {
              try {
                args = JSON.parse(args);
              } catch {
                args = {};
              }
            }
            send({ k: "tool", name, text: summarize(name, args) });
            steps.push(name + " " + summarize(name, args).slice(0, 80));
            if (name === "new_project") scaffolded = true;
            if (name === "write_file" || name === "edit_file") wrote = true;
            let out;
            let bad = false;
            try {
              out = await runTool(name, args, { ask, signal: ac.signal });
              bad = /^(Gesperrt|Robb hat das abgelehnt|Build fehlgeschlagen|Exit [1-9])/.test(out);
            } catch (e) {
              out = "Fehler: " + (e.message || e);
              bad = true;
            }
            send({ k: "result", bad, text: String(out).slice(0, 600) });
            history.push({ role: "tool", tool_name: name, content: clip(out) });
            if (ac.signal.aborted) break;
          }
        }
        if (!okEnd && !ac.signal.aborted) why = `nach ${MAX_STEPS} Schritten angehalten`;
      } catch (err) {
        why = ac.signal.aborted ? "gestoppt" : String(err.message || err).slice(0, 400);
        if (!ac.signal.aborted) send({ k: "error", text: /ECONNREFUSED|fetch failed/i.test(why) ? "Ollama antwortet nicht mehr." : why });
      } finally {
        saveConv(chat, history);
        const tps = evalMs > 0 ? Math.round((tokens / evalMs) * 10000) / 10 : 0;
        lastSpeed = { model, tps, at: Date.now() };
        lastRuns.set(chat, { prompt: req.prompt, steps, answer: answerText, model, ok: okEnd, at: Date.now() });
        send({ k: "done", ok: okEnd, turns: turns + (okEnd ? 1 : 0), tokens, tps, why });
        current = null;
        send({ k: "end" });
      }
    })();
    return { ok: true };
  };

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

  const status = async () => {
    const up = await ollamaUp();
    if (up) ollamaState = "an";
    else if (ollamaState === "an") ollamaState = "aus";
    const installed = up ? await models().catch(() => []) : [];
    const names = installed.map((m) => m.name);
    return {
      ollama: fs.existsSync(OLLAMA_EXE) ? (up ? "an" : ollamaState === "startet" ? "startet" : "aus") : "fehlt",
      models: installed,
      loaded: up ? await loaded() : [],
      profiles: PROFILES.map((p) => ({ ...p, installed: names.includes(p.model) })),
      ctxChoices: CTX_CHOICES,
      busy: current ? { chat: current.chat, model: current.model } : null,
      lastSpeed,
      werkstatt: WERKSTATT,
      donnerwerk: !!dwConn(),
    };
  };

  // the Werkstatt dashboard: only these actions, nothing free-form
  const workshop = async (action, arg) => {
    ensureWerkstatt();
    switch (action) {
      case "overview": {
        let servers = [];
        let dwError = "";
        if (dwConn())
          try {
            const own = ownServers();
            servers = (await dwServers(false)).map((s) => ({ id: s.id, name: s.name, state: s.state || s.status, type: s.type, mc: s.mcVersion || s.version, port: s.port ?? s.properties?.port, players: s.players?.online ?? s.playersOnline ?? null, own: own.has(String(s.id)) }));
          } catch (e) {
            dwError = e.message;
          }
        else dwError = "Donnerwerk ist aus.";
        const wissen = fs
          .readdirSync(W.wissen)
          .filter((f) => /\.(md|txt)$/i.test(f))
          .map((f) => ({ name: f, size: fs.statSync(path.join(W.wissen, f)).size }));
        let repoFiles = [];
        try {
          repoFiles = fs
            .readdirSync(REPO_WISSEN)
            .filter((f) => f.endsWith(".md"))
            .sort()
            .map((f) => ({ name: "repo/" + f, size: fs.statSync(path.join(REPO_WISSEN, f)).size }));
        } catch {
          /* not studied yet */
        }
        const notes = fs.readdirSync(W.anClaude).filter((f) => f.endsWith(".md")).sort().reverse().slice(0, 20);
        const logs = fs.readdirSync(W.protokoll).filter((f) => f.endsWith(".md")).sort().reverse().slice(0, 14);
        return { projects: projects().map((p) => ({ ...p, jar: p.jar ? { name: path.basename(p.jar.path), size: p.jar.size, at: p.jar.at } : null })), servers, dwError, wissen, repoFiles, notes, logs, werkstatt: WERKSTATT };
      }
      case "build": {
        const r = await buildProject(resolveProject(String(arg || "")));
        return { ok: r.ok, text: r.text };
      }
      case "server": {
        const { id, act } = arg || {};
        if (!["start", "stop", "restart"].includes(act)) throw new Error("Unbekannt.");
        await dw("POST", `/servers/${encodeURIComponent(id)}/${act}`, {}, { start: false });
        return { ok: true };
      }
      case "logs": {
        const log = await dw("GET", `/servers/${encodeURIComponent(String(arg))}/console?lines=120`, undefined, { start: false });
        const lines = Array.isArray(log) ? log : log?.lines || [];
        return { lines: lines.map((l) => (typeof l === "string" ? l : l.text || l.line || "")) };
      }
      case "donnerwerk":
        await dwEnsure();
        return { ok: true };
      case "read": {
        // knowledge, notes and protocols of the Werkstatt only
        const p = path.resolve(WERKSTATT, String(arg || ""));
        if (!inside(p, WERKSTATT) || isSecret(p)) throw new Error("Nicht erlaubt.");
        return { text: clip(await fsp.readFile(p, "utf8"), 200000) };
      }
      case "save": {
        const { file, text } = arg || {};
        const p = path.resolve(W.wissen, String(file || ""));
        if (!inside(p, W.wissen) || !/\.(md|txt)$/i.test(p)) throw new Error("Nur Dateien in wissen\\.");
        await fsp.writeFile(p, String(text ?? ""));
        return { ok: true };
      }
      case "open": {
        const p = path.resolve(WERKSTATT, String(arg || "."));
        if (p !== WERKSTATT && !inside(p, WERKSTATT)) throw new Error("Nicht erlaubt.");
        await shell.openPath(p);
        return { ok: true };
      }
      case "forget": {
        const id = String(arg || "").replace(/[^a-z0-9]/gi, "");
        if (id) fs.rmSync(path.join(convDir(), id + ".json"), { force: true });
        return { ok: true };
      }
      case "unload":
        await unloadAll();
        return { ok: true };
      case "hz-list": {
        const no = async () => false;
        try {
          const r = await sandbox(["list"], { ask: no, timeoutSec: 25 });
          return { ready: true, servers: r.text.split("\n").filter((l) => l.includes(" | ")).map((l) => { const [name, type, addr, state, mem] = l.split(" | "); return { name, type, addr, state, mem }; }) };
        } catch {
          return { ready: false, servers: [] };
        }
      }
      case "hz": {
        const { name, act } = arg || {};
        if (!["start", "stop"].includes(act)) throw new Error("Unbekannt.");
        const r = await sandbox([act, String(name)], { ask: async () => false, timeoutSec: 90 });
        return { ok: r.ok, text: r.text };
      }
      case "hz-logs": {
        const r = await sandbox(["logs", String(arg), "120"], { ask: async () => false, timeoutSec: 30 });
        return { lines: r.text.split("\n") };
      }
      case "repo-info":
        return { ...(await repo.info(REF)), path: REF, studied: fs.existsSync(path.join(REPO_WISSEN, "_uebersicht.md")) ? fs.statSync(path.join(REPO_WISSEN, "_uebersicht.md")).mtimeMs : 0, modules: repo.modules(REF) };
      case "repo-refresh":
        return runJob("Repo holen", async () => {
          const head = await repo.refresh(REF, jobLine);
          jobLine("Stand: " + head);
          jobLine("Baue die Code-Suche…");
          const ix = await repo.ensureIndex(REF);
          jobLine(`Code-Suche bereit: ${ix.files} Dateien, ${ix.chunks.length} Abschnitte.`);
        });
      case "study": {
        const withAi = !!arg?.ai;
        const prof = PROFILES.find((p) => p.id === arg?.profile) || PROFILES[1];
        return runJob(withAi ? "Repo studieren (mit KI)" : "Repo studieren", async (signal) => {
          if (!fs.existsSync(path.join(REF, ".git"))) {
            await repo.refresh(REF, jobLine);
          }
          let summarize = null;
          if (withAi) {
            await ensureOllama();
            const names = (await models()).map((m) => m.name);
            const model = names.includes(prof.model) ? prof.model : PROFILES.map((p) => p.model).find((m) => names.includes(m));
            if (!model) throw new Error("Kein Modell installiert.");
            jobLine(`Lull liest mit ${model}. Das dauert ein paar Minuten, die Grafikkarte ist dabei voll beschäftigt.`);
            summarize = summarizeWith(model, 16384, signal);
          }
          const r = await repo.study(REF, REPO_WISSEN, { summarize, onLine: jobLine, signal });
          jobLine(`${r.modules} Steckbriefe geschrieben nach ${REPO_WISSEN}.`);
          await repo.ensureIndex(REF);
        });
      }
      case "job":
        return job ? { kind: job.kind, lines: job.lines, running: job.running, ok: job.ok } : null;
      case "job-stop":
        job?.ac.abort();
        return { ok: true };
      case "stats":
        return stats();
      case "feedback": {
        // 👍 = this run becomes an example; 👎 + what was wrong = a lesson she gets with every task
        const { chat, good, note } = arg || {};
        const r = lastRuns.get(String(chat || "").replace(/[^a-z0-9]/gi, ""));
        if (!r) throw new Error("Zu diesem Chat gibt es keine fertige Runde (nach einem Neustart der Bridge sind sie weg).");
        if (good) {
          fs.appendFileSync(EX_FILE(), JSON.stringify({ at: new Date().toISOString(), model: r.model, prompt: r.prompt, steps: r.steps, answer: r.answer, note: note || "" }) + "\n");
          return { ok: true, text: "Als gutes Beispiel gespeichert." };
        }
        const lesson = `Bei "${r.prompt.slice(0, 120)}" war ich nicht gut${note ? ": " + String(note).slice(0, 400) : "."}`;
        await runTool("remember", { lesson }, { ask: async () => true });
        return { ok: true, text: "Als Lektion gemerkt." };
      }
      case "examples":
        return examples().map((e, i) => ({ i, at: e.at, prompt: e.prompt, steps: (e.steps || []).length, model: e.model }));
      case "example-delete": {
        const all = examples();
        const i = Number(arg);
        if (!(i >= 0 && i < all.length)) throw new Error("Gibt es nicht.");
        all.splice(i, 1);
        fs.writeFileSync(EX_FILE(), all.map((e) => JSON.stringify(e)).join("\n") + (all.length ? "\n" : ""));
        return { ok: true };
      }
      case "ollama":
        await ensureOllama();
        return { ok: true };
      default:
        throw new Error("Unbekannte Aktion.");
    }
  };

  ipcMain.handle("local:status", async (e) => (ok(e) ? status() : null));
  ipcMain.handle("local:start", async (e, req) => (ok(e) ? startRun(req) : { ok: false, error: "Nicht erlaubt." }));
  ipcMain.on("local:answer", (e, id, allow, always) => ok(e) && answer(id, allow, always));
  ipcMain.on("local:stop", (e) => ok(e) && stop());
  ipcMain.handle("local:workshop", async (e, action, arg) => {
    if (!ok(e)) return { error: "Nicht erlaubt." };
    try {
      return await workshop(String(action), arg);
    } catch (err) {
      return { error: String(err.message || err) };
    }
  });

  // leave the graphics card free when the Bridge closes (games!); end the Ollama this app started
  app.on("before-quit", () => {
    current?.ac.abort();
    unloadAll().catch(() => {});
    if (ollamaChild) setTimeout(() => ollamaChild?.kill(), 800);
  });
  return { answer };
}

module.exports = {
  register,
  /** fn(event, run) for every event of every run (popups listen here) */
  onEvent: (fn) => listeners.add(fn),
  WERKSTATT,
};
