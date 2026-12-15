// "Claude Time": how long Claude is in use on this PC, and Discord's "Working in Claude" status.
//  - counted from now on: every 15 s the watcher says whether the Claude app is open and whether it is in front;
//    "in use" also needs someone at the PC (no keyboard or mouse for 5 minutes = away, not counted).
//  - looked back: history.js estimates earlier days from time stamps in files already on this PC.
// Everything stays in the app's own folder (%APPDATA%\Lullvane Bridge\usage). Nothing is sent anywhere, except the
// status line to the Discord app on this PC when that is switched on.
const { app, ipcMain, powerMonitor } = require("electron");
const fs = require("node:fs");
const path = require("node:path");
const watch = require("./watch");
const history = require("./history");
const discord = require("./discord");

const AWAY_S = 300;
// A public Discord app made for showing Claude in Discord (from the open-source claude-rpc project, which offers it for
// everyone's use); Discord's top line shows that app's name. An own app id can be set on the page.
const DEFAULT_DISCORD_APP = "1506443909406920948";
const PANEL_IMAGES = "https://panel.donnernet.de";

const dir = () => path.join(app.getPath("userData"), "usage");
const file = (n) => path.join(dir(), n);

function readJson(n, fallback) {
  try {
    return JSON.parse(fs.readFileSync(file(n), "utf8"));
  } catch {
    return fallback;
  }
}
function writeJson(n, v) {
  try {
    fs.mkdirSync(dir(), { recursive: true });
    const tmp = file(n) + ".tmp";
    fs.writeFileSync(tmp, JSON.stringify(v));
    fs.renameSync(tmp, file(n));
  } catch {
    /* next tick tries again */
  }
}

function register(panelOrigin) {
  const ok = (e) => {
    try {
      return new URL(e.senderFrame.url).origin === panelOrigin;
    } catch {
      return false;
    }
  };

  const settings = { discord: true, appId: "", ...readJson("settings.json", {}) };
  const tracked = readJson("tracked.json", null) || { since: Date.now(), days: {} };
  if (!tracked.days) tracked.days = {};
  let summary = null;
  let scanning = null; // { done, total }
  let live = { open: false, front: false, away: false, startedAt: 0, at: 0 };
  let lastAt = 0;
  let dirty = false;

  // ------------------------------------------------------------ counting

  const sample = (s) => {
    const idle = powerMonitor.getSystemIdleTime();
    const away = idle >= AWAY_S;
    const now = s.at;
    // a gap far longer than one step means the PC slept or the watcher hung: that time is not counted
    const dt = lastAt ? Math.min(now - lastAt, watch.EVERY_S * 2000) / 1000 : 0;
    lastAt = now;
    if (dt > 0 && (live.open || s.open)) {
      const k = history.dayKey(now);
      const d = (tracked.days[k] ||= { open: 0, used: 0 });
      d.open = Math.round(d.open + dt);
      if (s.front && !away) d.used = Math.round(d.used + dt);
      dirty = true;
    }
    live = { open: s.open, front: s.front, away, startedAt: s.open ? s.startedAt || live.startedAt || now : 0, at: now };
    present();
  };
  const watcher = watch.start(sample);
  powerMonitor.on("suspend", () => (lastAt = 0));
  powerMonitor.on("resume", () => (lastAt = 0));
  const saver = setInterval(() => {
    if (dirty) writeJson("tracked.json", tracked);
    dirty = false;
  }, 60_000);

  // ------------------------------------------------------------ Discord

  const rpc = discord.create();
  const applyDiscord = () => rpc.configure(settings.discord ? settings.appId || DEFAULT_DISCORD_APP : "");
  const todayUsed = () => {
    const k = history.dayKey(Date.now());
    return tracked.days[k]?.used || 0;
  };
  function present() {
    if (!settings.discord || !live.open) return rpc.set(null);
    const mins = Math.floor(todayUsed() / 300) * 5; // in steps of 5 minutes, so Discord is not updated every minute
    const h = Math.floor(mins / 60);
    const m = mins % 60;
    rpc.set({
      details: "Working in Claude",
      state: mins >= 5 ? `${h ? h + " h " : ""}${m ? m + " min " : ""}today` : "Just started",
      timestamps: { start: live.startedAt || Date.now() },
      assets: { large_image: `${PANEL_IMAGES}/presence-claude.png`, large_text: "Claude", small_image: `${PANEL_IMAGES}/icon-192.png`, small_text: "Lullvane Bridge" },
      instance: false,
    });
  }
  applyDiscord();

  // ------------------------------------------------------------ looking back

  const scan = async () => {
    if (scanning) return;
    scanning = { done: 0, total: 0 };
    try {
      const cache = await history.scan(file("history-cache.json"), (done, total) => (scanning = { done, total }));
      summary = history.summarize(cache);
    } catch {
      /* try again next time */
    } finally {
      scanning = null;
    }
  };
  try {
    const cache = readJson("history-cache.json", null);
    if (cache) summary = history.summarize(cache);
  } catch {
    /* scan below */
  }
  setTimeout(scan, 90_000);
  const rescans = setInterval(scan, 6 * 3600_000);

  // ------------------------------------------------------------ the page

  ipcMain.handle("usage:stats", (e) => {
    if (!ok(e)) return null;
    return {
      now: Date.now(),
      tracked,
      history: summary,
      scanning,
      live,
      counting: { ok: !!watcher.ok, error: watch.error || "" },
      discord: { ...rpc.status(), on: settings.discord, appId: settings.appId, defaultApp: !settings.appId },
    };
  });
  ipcMain.handle("usage:rescan", async (e) => {
    if (!ok(e)) return null;
    await scan();
    return true;
  });
  ipcMain.handle("usage:set", (e, s) => {
    if (!ok(e) || !s || typeof s !== "object") return null;
    if (typeof s.discord === "boolean") settings.discord = s.discord;
    if (typeof s.appId === "string") settings.appId = /^\d{15,22}$/.test(s.appId.trim()) ? s.appId.trim() : "";
    writeJson("settings.json", settings);
    applyDiscord();
    present();
    return { on: settings.discord, appId: settings.appId };
  });

  app.on("before-quit", () => {
    if (dirty) writeJson("tracked.json", tracked);
    clearInterval(saver);
    clearInterval(rescans);
    watcher.stop();
    rpc.stop();
  });
}

module.exports = { register };
