// Watches whether the Claude desktop app is open and whether it is the window in front. It asks Windows directly
// (user32/kernel32 through koffi), every 15 s, inside this process: no PowerShell, no console, no window, nothing spawned.
// Claude Code on the command line is claude.exe too: it is told apart by its folder (.local\bin, node_modules, the
// Agent SDK inside the Bridge), so only the desktop app counts.
const EVERY_S = 15;

// the desktop app (Squirrel install under AnthropicClaude, or the Store package), never Claude Code's CLI
const isDesktop = (p) => {
  const s = String(p || "").toLowerCase();
  if (!s.endsWith("\\claude.exe") && !s.endsWith("/claude.exe")) return false;
  if (/[\\/]\.local[\\/]bin[\\/]|node_modules|claude-agent-sdk|[\\/]npm[\\/]|claude-code/.test(s)) return false;
  return true;
};

let win = null;
function winapi() {
  if (win !== null) return win;
  win = false;
  if (process.platform !== "win32") return win;
  try {
    const koffi = require("koffi");
    const user32 = koffi.load("user32.dll");
    const kernel32 = koffi.load("kernel32.dll");
    const FILETIME = koffi.struct("LV_FILETIME", { lo: "uint32_t", hi: "uint32_t" });
    win = {
      GetForegroundWindow: user32.func("__stdcall", "GetForegroundWindow", "void *", []),
      GetWindowThreadProcessId: user32.func("__stdcall", "GetWindowThreadProcessId", "uint32_t", ["void *", koffi.out(koffi.pointer("uint32_t"))]),
      EnumProcesses: kernel32.func("__stdcall", "K32EnumProcesses", "bool", ["void *", "uint32_t", koffi.out(koffi.pointer("uint32_t"))]),
      OpenProcess: kernel32.func("__stdcall", "OpenProcess", "void *", ["uint32_t", "bool", "uint32_t"]),
      CloseHandle: kernel32.func("__stdcall", "CloseHandle", "bool", ["void *"]),
      QueryName: kernel32.func("__stdcall", "QueryFullProcessImageNameW", "bool", ["void *", "uint32_t", "void *", koffi.inout(koffi.pointer("uint32_t"))]),
      GetProcessTimes: kernel32.func("__stdcall", "GetProcessTimes", "bool", ["void *", koffi.out(koffi.pointer(FILETIME)), koffi.out(koffi.pointer(FILETIME)), koffi.out(koffi.pointer(FILETIME)), koffi.out(koffi.pointer(FILETIME))]),
    };
  } catch (e) {
    win = false;
    module.exports.error = String(e && e.message ? e.message : e);
  }
  return win;
}

const QUERY_LIMITED = 0x1000;

// path and start time of one process (null when it is gone or not ours to look at)
function info(w, pid) {
  const h = w.OpenProcess(QUERY_LIMITED, false, pid);
  if (!h) return null;
  try {
    const buf = Buffer.alloc(2 * 1024);
    const size = [1024];
    if (!w.QueryName(h, 0, buf, size)) return null;
    const path = buf.toString("utf16le", 0, size[0] * 2);
    const c = {};
    let start = 0;
    if (w.GetProcessTimes(h, c, {}, {}, {})) {
      // FILETIME: 100 ns steps since 1601
      const ft = BigInt(c.lo >>> 0) + (BigInt(c.hi >>> 0) << 32n);
      start = Number(ft / 10000n - 11644473600000n);
    }
    return { path, start };
  } finally {
    w.CloseHandle(h);
  }
}

// cache by pid, so the 300-odd processes are only looked at once each
const known = new Map(); // pid -> { path, start }

function sampleNow() {
  const w = winapi();
  if (!w) return null;
  const ids = new Uint32Array(4096);
  const needed = [0];
  if (!w.EnumProcesses(ids, ids.byteLength, needed)) return null;
  const n = Math.min(ids.length, needed[0] / 4);
  const alive = new Set();
  const claude = [];
  for (let i = 0; i < n; i++) {
    const pid = ids[i];
    if (!pid) continue;
    alive.add(pid);
    let p = known.get(pid);
    if (!p) {
      p = info(w, pid) || { path: "", start: 0 };
      known.set(pid, p);
    }
    if (isDesktop(p.path)) claude.push({ pid, ...p });
  }
  for (const pid of known.keys()) if (!alive.has(pid)) known.delete(pid);
  const fpid = [0];
  const fw = w.GetForegroundWindow();
  if (fw) w.GetWindowThreadProcessId(fw, fpid);
  const front = known.get(fpid[0]);
  const open = claude.length > 0;
  const startedAt = claude.reduce((m, p) => (p.start > 0 && (!m || p.start < m) ? p.start : m), 0);
  return { open, front: open && !!front && isDesktop(front.path), startedAt, at: Date.now() };
}

function start(onSample) {
  if (!winapi()) return { stop() {}, ok: false };
  const tick = () => {
    try {
      const s = sampleNow();
      if (s) onSample(s);
    } catch {
      /* next tick */
    }
  };
  setTimeout(tick, 2000);
  const t = setInterval(tick, EVERY_S * 1000);
  return { stop: () => clearInterval(t), ok: true };
}

module.exports = { start, sampleNow, EVERY_S, isDesktop, error: "" };
