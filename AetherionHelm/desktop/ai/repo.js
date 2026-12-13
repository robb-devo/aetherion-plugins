// Lull's own copy of Robb's repo (robb-devo/aetherion-plugins) and how she finds her way in it:
// - a read-only clone in the Werkstatt (referenz\aetherion-plugins), refreshed on demand from GitHub (main);
// - a code search (BM25 over ~60-line pieces, identifiers split into words) so she finds the right classes and configs;
// - "Steckbriefe": one page per module (what it is, commands, permissions, configs, classes), written into wissen\repo\.
//   With "mit KI" the local model also reads each Steckbrief plus the main classes and writes how the module works.
// Nothing here writes into Robb's working copies; the clone belongs to Lull alone.
const fs = require("node:fs");
const fsp = fs.promises;
const path = require("node:path");
const { spawn } = require("node:child_process");

const REPO_URL = "https://github.com/robb-devo/aetherion-plugins.git";
const TEXT = /\.(java|ya?ml|md|kts|gradle|xml|ts|tsx|js|mjs|sh|ps1|properties|mcfunction|py|json|toml|txt|cfg|conf)$/i;
const SKIP_DIR = /^(node_modules|target|build|\.git|\.gradle|\.idea|out|dist|schematics|_tmp_.*|wt-.*|android|\.cursor)$/i;
const CHUNK = 60;
const STEP = 45;

function git(args, cwd, timeoutSec = 600) {
  return new Promise((resolve) => {
    const p = spawn("git", args, { cwd, windowsHide: true, env: { ...process.env, GIT_TERMINAL_PROMPT: "0" } });
    let out = "";
    p.stdout.on("data", (d) => (out += d));
    p.stderr.on("data", (d) => (out += d));
    const t = setTimeout(() => p.kill(), timeoutSec * 1000);
    p.on("close", (code) => {
      clearTimeout(t);
      resolve({ code, out: out.toString() });
    });
    p.on("error", (e) => resolve({ code: -1, out: String(e.message) }));
  });
}

// ---------------------------------------------------------------- words

const STOP = new Set("the and for with this that from public private protected static final void return new import package class int boolean string true false null if else der die das und ist ein eine nicht mit von zu auf für den dem des sich auch wie oder wenn als bei nach var let const function export default".split(" "));
function words(text) {
  const out = [];
  const raw = String(text).match(/[A-Za-zÄÖÜäöüß_][A-Za-z0-9ÄÖÜäöüß_]{1,60}/g) || [];
  for (const w of raw) {
    const low = w.toLowerCase();
    if (!STOP.has(low)) out.push(low);
    // camelCase / snake_case parts: "BossPhaseController" also counts as boss, phase, controller
    const parts = w
      .replace(/([a-z0-9])([A-Z])/g, "$1 $2")
      .replace(/([A-Z]+)([A-Z][a-z])/g, "$1 $2")
      .split(/[\s_]+/);
    if (parts.length > 1) for (const p of parts) if (p.length > 2 && !STOP.has(p.toLowerCase())) out.push(p.toLowerCase());
  }
  return out;
}

// ---------------------------------------------------------------- index

let index = null; // { root, chunks: [{file, from, to, len}], post: Map(term -> [[chunk, tf]]), avg, builtAt, files }
let building = null;

async function listFiles(root) {
  const out = [];
  const stack = [root];
  while (stack.length) {
    const dir = stack.pop();
    let items = [];
    try {
      items = await fsp.readdir(dir, { withFileTypes: true });
    } catch {
      continue;
    }
    for (const d of items) {
      if (d.isDirectory()) {
        if (!SKIP_DIR.test(d.name)) stack.push(path.join(dir, d.name));
      } else if (TEXT.test(d.name)) out.push(path.join(dir, d.name));
    }
  }
  return out;
}

async function build(root) {
  const files = await listFiles(root);
  const chunks = [];
  const post = new Map();
  let total = 0;
  for (const f of files) {
    let st;
    try {
      st = await fsp.stat(f);
    } catch {
      continue;
    }
    if (st.size > 400_000) continue;
    let t;
    try {
      t = await fsp.readFile(f, "utf8");
    } catch {
      continue;
    }
    if (t.includes("\u0000")) continue;
    const rel = path.relative(root, f).replace(/\\/g, "/");
    const lines = t.split(/\r?\n/);
    const pathWords = words(rel); // the path counts: AetherionMining/.../VeinListener.java is about mining and veins
    for (let s = 0; s < lines.length; s += STEP) {
      const part = lines.slice(s, s + CHUNK).join("\n");
      const ws = words(part).concat(pathWords, pathWords);
      if (!ws.length) continue;
      const id = chunks.length;
      chunks.push({ file: rel, from: s + 1, to: Math.min(lines.length, s + CHUNK), len: ws.length });
      total += ws.length;
      const tf = new Map();
      for (const w of ws) tf.set(w, (tf.get(w) || 0) + 1);
      for (const [w, n] of tf) {
        let l = post.get(w);
        if (!l) post.set(w, (l = []));
        l.push(id, n);
      }
      if (s + CHUNK >= lines.length) break;
    }
  }
  return { root, chunks, post, avg: total / Math.max(1, chunks.length), builtAt: Date.now(), files: files.length };
}

async function ensureIndex(root) {
  if (!fs.existsSync(root)) throw new Error("Lull hat noch keine Kopie des Repos. In der Bridge: Lokal → Training → Repo holen.");
  if (index && index.root === root) return index;
  if (!building) building = build(root).then((i) => ((index = i), (building = null), i));
  return building;
}

/** Best pieces for a question: BM25, then one piece per file first so the answer covers several places. */
async function search(root, query, { module, max = 8 } = {}) {
  const ix = await ensureIndex(root);
  const q = [...new Set(words(query))];
  if (!q.length) return [];
  const N = ix.chunks.length;
  const score = new Map();
  const k1 = 1.3;
  const b = 0.7;
  for (const w of q) {
    const l = ix.post.get(w);
    if (!l) continue;
    const df = l.length / 2;
    const idf = Math.log(1 + (N - df + 0.5) / (df + 0.5));
    for (let i = 0; i < l.length; i += 2) {
      const c = ix.chunks[l[i]];
      if (module && !c.file.toLowerCase().startsWith(module.toLowerCase())) continue;
      const tf = l[i + 1];
      const s = idf * ((tf * (k1 + 1)) / (tf + k1 * (1 - b + (b * c.len) / ix.avg)));
      score.set(l[i], (score.get(l[i]) || 0) + s);
    }
  }
  const ranked = [...score.entries()].sort((a, b2) => b2[1] - a[1]);
  const picked = [];
  const seen = new Set();
  for (const [id] of ranked) {
    const c = ix.chunks[id];
    if (seen.has(c.file)) continue;
    seen.add(c.file);
    picked.push(c);
    if (picked.length >= max) break;
  }
  return picked;
}

async function searchText(root, query, opts = {}) {
  const hits = await search(root, query, opts);
  if (!hits.length) return "Nichts gefunden. Andere Wörter probieren (Klassennamen, Config-Schlüssel, Befehle).";
  let out = `Repo-Kopie: ${root}\n`;
  for (const h of hits) {
    let lines = [];
    try {
      lines = (await fsp.readFile(path.join(root, h.file), "utf8")).split(/\r?\n/);
    } catch {
      continue;
    }
    const part = lines
      .slice(h.from - 1, Math.min(h.to, h.from + 39))
      .map((l, i) => `${String(h.from + i).padStart(5)}  ${l}`)
      .join("\n");
    out += `\n=== ${h.file} (Zeilen ${h.from}-${Math.min(h.to, h.from + 39)} von ${lines.length})\n${part}\n`;
    if (out.length > 10000) break;
  }
  return out;
}

// ---------------------------------------------------------------- clone

async function refresh(root, onLine) {
  fs.mkdirSync(path.dirname(root), { recursive: true });
  let r;
  if (!fs.existsSync(path.join(root, ".git"))) {
    onLine?.("Lade das Repo von GitHub (nur der neueste Stand)…");
    r = await git(["clone", "--depth", "1", "--single-branch", "--branch", "main", REPO_URL, root], path.dirname(root), 900);
  } else {
    onLine?.("Hole den neuesten Stand von main…");
    r = await git(["fetch", "--depth", "1", "origin", "main"], root, 600);
    if (r.code === 0) r = await git(["reset", "--hard", "FETCH_HEAD"], root, 120);
  }
  if (r.code !== 0) throw new Error("git: " + r.out.trim().slice(-400));
  const head = await git(["log", "-1", "--format=%h %cd %s", "--date=format:%d.%m. %H:%M"], root, 30);
  index = null; // next search builds it fresh
  return head.out.trim();
}

async function info(root) {
  if (!fs.existsSync(path.join(root, ".git"))) return { present: false };
  const head = await git(["log", "-1", "--format=%h|%cd|%s", "--date=format:%d.%m.%Y %H:%M"], root, 30);
  const [hash, date, subject] = head.out.trim().split("|");
  return { present: true, hash, date, subject, indexed: index && index.root === root ? { files: index.files, chunks: index.chunks.length, at: index.builtAt } : null };
}

// ---------------------------------------------------------------- Steckbriefe (one page per module)

function modules(root) {
  try {
    return fs
      .readdirSync(root, { withFileTypes: true })
      .filter((d) => d.isDirectory() && !SKIP_DIR.test(d.name) && !d.name.startsWith("."))
      .map((d) => d.name)
      .filter((n) => fs.existsSync(path.join(root, n, "pom.xml")) || fs.existsSync(path.join(root, n, "package.json")) || fs.existsSync(path.join(root, n, "README.md")))
      .sort();
  } catch {
    return [];
  }
}

const read = (p, max = 1e9) => {
  try {
    const t = fs.readFileSync(p, "utf8");
    return t.length > max ? t.slice(0, max) + "\n…" : t;
  } catch {
    return "";
  }
};

function javaFacts(file) {
  const t = read(file, 300_000);
  const cls = (t.match(/\b(?:public\s+)?(?:final\s+|abstract\s+|sealed\s+)*(class|interface|enum|record)\s+(\w+)/) || [])[2];
  const doc = (t.match(/\/\*\*\s*\n?\s*\*?\s*([^\n*][^\n]{0,180})/) || [])[1];
  const ext = (t.match(/\b(?:extends|implements)\s+([\w<>, .]+?)\s*\{/) || [])[1];
  const events = [...t.matchAll(/@EventHandler[^\n]*\n\s*(?:public\s+)?void\s+\w+\(\s*(?:final\s+)?(\w+)/g)].map((m) => m[1]);
  const lines = t.split("\n").length;
  return { cls, doc: doc && doc.trim(), ext: ext && ext.trim().slice(0, 80), events: [...new Set(events)], lines };
}

async function steckbrief(root, mod) {
  const dir = path.join(root, mod);
  const files = await listFiles(dir);
  const java = files.filter((f) => f.endsWith(".java") && !/[\\/]test[\\/]/.test(f));
  const ymls = files.filter((f) => /\.ya?ml$/i.test(f));
  const pom = read(path.join(dir, "pom.xml"), 20000);
  const artifact = (pom.match(/<artifactId>([^<]+)<\/artifactId>/g) || [])[1]?.replace(/<\/?artifactId>/g, "") || mod;
  const deps = [...pom.matchAll(/<artifactId>([^<]+)<\/artifactId>/g)].map((m) => m[1]).slice(2, 30);
  const pluginYml = files.find((f) => /[\\/](plugin|paper-plugin|velocity-plugin)\.ya?ml$/i.test(f));
  const py = pluginYml ? read(pluginYml, 30000) : "";
  const main = (py.match(/^main:\s*(.+)$/m) || [])[1];
  const cmds = py ? [...py.matchAll(/^ {2}([a-z0-9_-]+):\s*$/gim)].map((m) => m[1]) : [];
  const readme = read(path.join(dir, "README.md"), 3500) || read(path.join(dir, "CLAUDE.md"), 3500);
  const byPkg = new Map();
  let total = 0;
  for (const f of java) {
    const facts = javaFacts(f);
    total += facts.lines;
    const rel = path.relative(dir, f).replace(/\\/g, "/");
    const pkg = rel.replace(/^src\/main\/java\//, "").split("/").slice(0, -1).join(".");
    if (!byPkg.has(pkg)) byPkg.set(pkg, []);
    byPkg.get(pkg).push({ rel, ...facts });
  }
  let md = `# ${mod}\n\n_Steckbrief, automatisch aus dem Repo gelesen (${new Date().toLocaleDateString("de-DE")}). Ordner in Lulls Kopie: ${dir}_\n\n`;
  md += `- Artefakt: ${artifact}${main ? ` · Hauptklasse: \`${main.trim()}\`` : ""}\n- ${java.length} Java-Dateien, ${total} Zeilen · ${ymls.length} YAML-Dateien\n`;
  if (deps.length) md += `- Hängt ab von: ${[...new Set(deps)].join(", ")}\n`;
  if (cmds.length) md += `- Befehle in plugin.yml: ${cmds.map((c) => "/" + c).join(", ")}\n`;
  if (readme.trim()) md += `\n## Aus README/CLAUDE.md\n\n${readme.trim()}\n`;
  const cfgs = ymls.filter((f) => !/plugin\.ya?ml$/i.test(f)).map((f) => path.relative(dir, f).replace(/\\/g, "/"));
  if (cfgs.length) md += `\n## Configs\n\n${cfgs.slice(0, 60).map((c) => "- " + c).join("\n")}${cfgs.length > 60 ? `\n- … und ${cfgs.length - 60} weitere` : ""}\n`;
  md += `\n## Klassen nach Paket\n`;
  for (const [pkg, list] of [...byPkg.entries()].sort()) {
    md += `\n**${pkg || "(Wurzel)"}**\n`;
    for (const c of list.sort((a, b) => b.lines - a.lines).slice(0, 40)) {
      md += `- \`${c.cls || path.basename(c.rel)}\` (${c.lines} Z.)${c.ext ? " · " + c.ext : ""}${c.events.length ? " · Events: " + c.events.slice(0, 6).join(", ") : ""}${c.doc ? " · " + c.doc.replace(/\s+/g, " ") : ""}\n`;
    }
    if (list.length > 40) md += `- … und ${list.length - 40} weitere\n`;
  }
  return { md, main: main && main.trim(), java, biggest: java.map((f) => ({ f, n: read(f).split("\n").length })).sort((a, b) => b.n - a.n).slice(0, 4).map((x) => x.f) };
}

/**
 * Reads the whole repo into wissen\repo\: an overview plus one Steckbrief per module. With a model, she also writes in her own
 * words how each module works (local, free, takes a few minutes).
 */
async function study(root, outDir, { summarize, onLine, signal } = {}) {
  fs.mkdirSync(outDir, { recursive: true });
  const mods = modules(root);
  const lines = [];
  const top = ["CLAUDE.md", "README.md", "ARCHITECTURE.md", "SETUP.md", "docs/PROJECT_STATE.md"].map((f) => [f, read(path.join(root, f), 9000)]).filter(([, t]) => t.trim());
  let overview = `# Das Repo aetherion-plugins (Lullvane-Netzwerk)\n\n_Lulls Kopie: ${root}. Stand: siehe Werkstatt → Training. Ein Steckbrief pro Modul liegt daneben (wissen/repo/<Modul>.md)._\n\n## Module\n\n`;
  for (const m of mods) {
    if (signal?.aborted) throw new Error("Abgebrochen.");
    onLine?.(`Lese ${m}…`);
    const s = await steckbrief(root, m);
    let md = s.md;
    if (summarize) {
      onLine?.(`${m}: Lull fasst zusammen…`);
      const code = [s.main ? s.java.find((f) => f.replace(/\\/g, "/").endsWith(s.main.replace(/\./g, "/") + ".java")) : null, ...s.biggest]
        .filter(Boolean)
        .filter((v, i, a) => a.indexOf(v) === i)
        .slice(0, 3)
        .map((f) => `--- ${path.relative(root, f)}\n${read(f, 7000)}`)
        .join("\n\n");
      try {
        const text = await summarize(
          `Du liest ein Modul aus Robbs Minecraft-Netzwerk (Paper 1.21.1 + Velocity). Schreib auf Deutsch eine klare Erklärung für dich selbst als spätere Referenz: Was macht das Modul für Spieler? Wie ist es aufgebaut (wichtigste Klassen und wer wen aufruft)? Welche Configs steuern es? Worauf muss man beim Ändern achten? Höchstens 350 Wörter, Stichpunkte erlaubt, keine Einleitung.\n\n${s.md.slice(0, 9000)}\n\nWichtige Dateien:\n${code}`,
        );
        if (text && text.trim()) md = md.replace(/\n## /, `\n## So funktioniert es (Lulls Zusammenfassung)\n\n${text.trim()}\n\n## `);
      } catch (e) {
        onLine?.(`${m}: Zusammenfassung ging nicht (${e.message})`);
      }
    }
    fs.writeFileSync(path.join(outDir, m + ".md"), md);
    const first = (md.match(/## Aus README\/CLAUDE\.md\n\n(?:#[^\n]*\n+)?([^\n]{10,220})/) || [])[1];
    overview += `- **${m}**${first ? ": " + first.replace(/[*_`]/g, "").trim() : ""} → wissen/repo/${m}.md\n`;
    lines.push(m);
  }
  if (top.length) overview += `\n## Regeln und Stand (Auszug)\n` + top.map(([f, t]) => `\n### ${f}\n\n${t.trim().slice(0, 2500)}`).join("\n");
  fs.writeFileSync(path.join(outDir, "_uebersicht.md"), overview);
  return { modules: lines.length };
}

module.exports = { refresh, info, search, searchText, ensureIndex, study, modules };
