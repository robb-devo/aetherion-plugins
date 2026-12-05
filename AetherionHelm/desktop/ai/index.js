// "KI-Aufgaben" window of the Bridge (F2 or Ctrl+Shift+A). Local page, local key, calls go from this process straight to
// api.anthropic.com. The panel page in the main window has no access to any of this.
const { BrowserWindow, ipcMain, dialog, Menu } = require("electron");
const fs = require("node:fs");
const path = require("node:path");
const key = require("./key");
const { TASKS, MODELS } = require("./tasks");
const { run, testKey, readUsage } = require("./run");

let win = null;
let abort = null;
const files = new Map(); // id -> {name, text}; the page only ever sees name and size

const state = () => ({ hasKey: key.has(), hint: key.hint(), usage: readUsage(), tasks: TASKS.map(({ system, ...t }) => t), models: MODELS });
const msg = (e) => (e && e.message ? e.message : String(e));

function handlers() {
  const sender = (e) => e.sender === win?.webContents; // ignore anything not coming from our own window
  ipcMain.handle("ai:state", (e) => (sender(e) ? state() : null));
  ipcMain.handle("ai:setKey", async (e, k) => {
    if (!sender(e)) return null;
    try {
      key.set(k);
      await testKey();
      return { ok: true, state: state() };
    } catch (err) {
      key.clear();
      return { ok: false, error: /401|authentication|invalid x-api-key/i.test(msg(err)) ? "Anthropic lehnt diesen Key ab." : msg(err) };
    }
  });
  ipcMain.handle("ai:clearKey", (e) => {
    if (!sender(e)) return null;
    key.clear();
    return state();
  });
  ipcMain.handle("ai:pickFile", async (e) => {
    if (!sender(e)) return null;
    const r = await dialog.showOpenDialog(win, { properties: ["openFile"], filters: [{ name: "Logs und Text", extensions: ["log", "txt", "md", "json", "yml", "yaml", "*"] }] });
    if (r.canceled || !r.filePaths[0]) return null;
    const p = r.filePaths[0];
    const st = fs.statSync(p);
    if (st.size > 60 * 1024 * 1024) return { error: "Die Datei ist über 60 MB. Nimm den neueren Teil." };
    const id = String(Date.now());
    files.clear();
    files.set(id, { name: path.basename(p), text: fs.readFileSync(p, "utf8") });
    return { id, name: path.basename(p), size: st.size };
  });
  ipcMain.handle("ai:run", async (e, req) => {
    if (!sender(e)) return null;
    if (abort) return { error: "Es läuft schon eine Aufgabe." };
    abort = new AbortController();
    try {
      const attachment = req.fileId ? files.get(req.fileId) : null;
      const r = await run({
        taskId: req.taskId,
        model: req.model,
        messages: req.messages,
        attachment,
        signal: abort.signal,
        onText: (t) => win && !win.isDestroyed() && win.webContents.send("ai:delta", t),
      });
      return { ok: true, ...r };
    } catch (err) {
      return { error: abort?.signal.aborted ? "Abgebrochen." : friendly(err) };
    } finally {
      abort = null;
    }
  });
  ipcMain.handle("ai:cancel", (e) => {
    if (sender(e)) abort?.abort();
  });
}

function friendly(err) {
  const m = msg(err);
  if (/credit balance|billing/i.test(m)) return "Das API-Guthaben ist leer oder nicht freigeschaltet.";
  if (/429|rate/i.test(m)) return "Zu viele Anfragen gerade (Rate-Limit). Kurz warten und nochmal.";
  if (/401|authentication/i.test(m)) return "Der Key wird nicht akzeptiert. Unter 'Key' neu eintragen.";
  if (/ENOTFOUND|ECONNREFUSED|fetch failed|network/i.test(m)) return "Keine Verbindung zu Anthropic.";
  return m;
}

let registered = false;
function open() {
  if (!registered) {
    handlers();
    registered = true;
  }
  if (win) {
    if (win.isMinimized()) win.restore();
    return win.focus();
  }
  win = new BrowserWindow({
    width: 980,
    height: 760,
    minWidth: 520,
    minHeight: 480,
    backgroundColor: "#04050a",
    title: "Lullvane Bridge · KI-Aufgaben",
    autoHideMenuBar: true,
    webPreferences: { preload: path.join(__dirname, "preload.js"), contextIsolation: true, nodeIntegration: false, sandbox: true },
  });
  win.removeMenu();
  win.webContents.setWindowOpenHandler(() => ({ action: "deny" }));
  win.webContents.on("will-navigate", (e, url) => {
    if (url !== win.webContents.getURL()) e.preventDefault(); // stay on our own page (a reload is fine)
  });
  // The window has no menu bar, which on Windows also removes copy/paste. Put the shortcuts and a right-click menu back.
  win.webContents.on("before-input-event", (e, input) => {
    if (input.type !== "keyDown" || !(input.control || input.meta) || input.alt || input.shift) return;
    const wc = win.webContents;
    const act = { v: () => wc.paste(), c: () => wc.copy(), x: () => wc.cut(), a: () => wc.selectAll(), z: () => wc.undo() }[input.key.toLowerCase()];
    if (act) {
      e.preventDefault();
      act();
    }
  });
  win.webContents.on("context-menu", (_e, p) => {
    Menu.buildFromTemplate([
      { label: "Ausschneiden", role: "cut", enabled: p.editFlags.canCut },
      { label: "Kopieren", role: "copy", enabled: p.editFlags.canCopy },
      { label: "Einfügen", role: "paste", enabled: p.editFlags.canPaste },
      { type: "separator" },
      { label: "Alles auswählen", role: "selectAll" },
    ]).popup({ window: win });
  });
  win.loadFile(path.join(__dirname, "ui.html"));
  win.on("closed", () => {
    abort?.abort();
    win = null;
    files.clear();
  });
}

module.exports = { open };
