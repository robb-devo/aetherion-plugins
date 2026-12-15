// Looks back: how long was Claude in use on this PC before the Bridge started counting? It reads only TIME STAMPS from
// files that are already on this PC and keeps nothing else: no chat text, no prompts, no content. What it keeps (in the
// app's own folder) is, per file, its size and a set of minutes ("something happened at 14:32"), so a second scan only
// reads files that changed and a log the app has since deleted still counts.
//
// Sources:
//  - app: the Claude desktop app's own logs (%APPDATA%\Claude\logs, or the Store package's copy). A log line means the
//    app was open and doing something at that minute. Old logs are rotated away by the app, so this only reaches back
//    as far as the oldest log file still on disk.
//  - code: Claude Code sessions that ran ON this PC (%USERPROFILE%\.claude\projects\*.jsonl): Remote Control runs,
//    the Bridge Agent, the Code tab of the app. That is Claude working on this PC, not Robb typing; shown apart.
// Chats on claude.ai, the phone and cloud threads leave nothing on this PC, so they cannot be counted here.
const fs = require("node:fs");
const path = require("node:path");
const os = require("node:os");

const GAP_MIN = 15; // more than this between two marks = two separate sittings
const TAIL_MIN = 2; // a sitting counts at least this long after its last mark
const CHUNK = 1 << 20;

const LOG_TS = /(?:^|\n)\[?(\d{4}-\d{2}-\d{2})[T ](\d{2}):(\d{2}):\d{2}(?:[.,]\d+)?\s?(Z|[+-]\d{2}:?\d{2})?/g;
const JSON_TS = /"timestamp"\s*:\s*"(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:?\d{2})?)"/g;

function roots() {
  const home = os.homedir();
  const appData = process.env.APPDATA || path.join(home, "AppData", "Roaming");
  const local = process.env.LOCALAPPDATA || path.join(home, "AppData", "Local");
  const app = [path.join(appData, "Claude", "logs")];
  try {
    for (const d of fs.readdirSync(path.join(local, "Packages"))) {
      if (/^(AnthropicPBC\.)?Claude_/i.test(d) || /^Claude_/i.test(d)) app.push(path.join(local, "Packages", d, "LocalCache", "Roaming", "Claude", "logs"));
    }
  } catch {
    /* no Store packages */
  }
  return { app, code: [path.join(home, ".claude", "projects")] };
}

function list(dir, test, depth = 3, out = []) {
  let ents;
  try {
    ents = fs.readdirSync(dir, { withFileTypes: true });
  } catch {
    return out;
  }
  for (const e of ents) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) depth > 0 && list(p, test, depth - 1, out);
    else if (e.isFile() && test(e.name)) out.push(p);
  }
  return out;
}

const minuteOf = (ms) => Math.floor(ms / 60000);

// a log line without a zone is local time on this PC
function logMinute(d, h, m, zone) {
  const iso = `${d}T${h}:${m}:00`;
  const ms = zone ? Date.parse(iso + (zone === "Z" ? "Z" : zone.length === 5 ? zone.slice(0, 3) + ":" + zone.slice(3) : zone)) : new Date(iso).getTime();
  return isFinite(ms) ? minuteOf(ms) : null;
}

async function scanFile(file, kind) {
  const minutes = new Set();
  const re = kind === "app" ? LOG_TS : JSON_TS;
  const fd = await fs.promises.open(file, "r");
  try {
    const b = Buffer.alloc(CHUNK);
    let carry = "";
    for (;;) {
      const { bytesRead } = await fd.read(b, 0, CHUNK, null);
      if (!bytesRead) break;
      // only the last few hundred characters carry over, so a giant line (an image in a transcript) never piles up
      const text = carry + b.toString("utf8", 0, bytesRead);
      re.lastIndex = 0;
      let m;
      while ((m = re.exec(text))) {
        const min = kind === "app" ? logMinute(m[1], m[2], m[3], m[4]) : (() => {
          const ms = Date.parse(m[1]);
          return isFinite(ms) ? minuteOf(ms) : null;
        })();
        if (min) minutes.add(min);
      }
      carry = text.slice(-300);
      await new Promise((r) => setImmediate(r)); // stay out of the window's way
    }
  } finally {
    await fd.close();
  }
  return [...minutes];
}

// cache: { files: { [path]: { size, mtime, kind, minutes: number[] } } } — times only
async function scan(cacheFile, onProgress) {
  let cache = { files: {} };
  try {
    cache = JSON.parse(fs.readFileSync(cacheFile, "utf8"));
    if (!cache || typeof cache.files !== "object") cache = { files: {} };
  } catch {
    /* first scan */
  }
  const r = roots();
  const jobs = [
    ...r.app.flatMap((d) => list(d, (n) => /\.log(\.\d+)?$/i.test(n) || /\.old$/i.test(n), 1)).map((f) => ({ f, kind: "app" })),
    ...r.code.flatMap((d) => list(d, (n) => n.endsWith(".jsonl"), 3)).map((f) => ({ f, kind: "code" })),
  ];
  const seen = new Set();
  let done = 0;
  for (const { f, kind } of jobs) {
    seen.add(f);
    try {
      const st = fs.statSync(f);
      const old = cache.files[f];
      if (!old || old.size !== st.size || old.mtime !== st.mtimeMs) cache.files[f] = { size: st.size, mtime: st.mtimeMs, kind, minutes: await scanFile(f, kind) };
    } catch {
      /* locked or gone: skip */
    }
    onProgress?.(++done, jobs.length);
  }
  // a rotated-away log file keeps its minutes: the cache is the only record of it now
  for (const f of Object.keys(cache.files)) if (!seen.has(f)) cache.files[f].gone = true;
  cache.scannedAt = Date.now();
  cache.counts = { app: jobs.filter((j) => j.kind === "app").length, code: jobs.filter((j) => j.kind === "code").length };
  fs.mkdirSync(path.dirname(cacheFile), { recursive: true });
  fs.writeFileSync(cacheFile, JSON.stringify(cache));
  return cache;
}

const dayKey = (ms) => {
  const d = new Date(ms);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

// minutes -> sittings -> seconds per local day (a sitting across midnight is split at midnight)
function perDay(minutes) {
  const sorted = [...new Set(minutes)].sort((a, b) => a - b);
  const days = {};
  const add = (fromMin, toMin) => {
    let a = fromMin * 60000;
    const b = toMin * 60000;
    while (a < b) {
      const mid = new Date(a);
      mid.setHours(24, 0, 0, 0);
      const end = Math.min(b, mid.getTime());
      const k = dayKey(a);
      days[k] = (days[k] || 0) + Math.round((end - a) / 1000);
      a = end;
    }
  };
  let s = null;
  let last = null;
  for (const m of sorted) {
    if (s == null) s = last = m;
    else if (m - last > GAP_MIN) {
      add(s, last + TAIL_MIN);
      s = last = m;
    } else last = m;
  }
  if (s != null) add(s, last + TAIL_MIN);
  return { days, first: sorted[0] ? sorted[0] * 60000 : null, last: sorted.length ? sorted[sorted.length - 1] * 60000 : null };
}

function summarize(cache) {
  const by = { app: [], code: [] };
  for (const v of Object.values(cache.files || {})) if (by[v.kind]) for (const m of v.minutes) by[v.kind].push(m);
  return { app: perDay(by.app), code: perDay(by.code), scannedAt: cache.scannedAt || null, files: cache.counts || { app: 0, code: 0 } };
}

module.exports = { scan, summarize, dayKey, perDay };
