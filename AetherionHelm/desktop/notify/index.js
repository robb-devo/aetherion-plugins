// Small popups in the top-left corner of the screen, over whatever Robb is doing (game, browser, other apps).
// One see-through window that never takes the focus and lets clicks through everywhere except on a popup.
// The Agent's events (done, needs permission, progress), the page (alerts, panel update) and the update check feed it.
const { app, BrowserWindow, ipcMain, screen } = require("electron");
const path = require("node:path");

const WIDTH = 384;
const HEIGHT = 460; // room for three popups; the rest of the window is click-through
const MARGIN = 14;

let win = null;
let ready = false;
let pending = [];
let shown = new Set();
let hideTimer = null;
let onAction = () => {};

function place() {
  const wa = screen.getPrimaryDisplay().workArea;
  win.setBounds({ x: wa.x + MARGIN, y: wa.y + MARGIN, width: WIDTH, height: HEIGHT });
}

function create() {
  win = new BrowserWindow({
    width: WIDTH,
    height: HEIGHT,
    show: false,
    frame: false,
    transparent: true,
    backgroundColor: "#00000000",
    resizable: false,
    movable: false,
    minimizable: false,
    maximizable: false,
    fullscreenable: false,
    focusable: false,
    skipTaskbar: true,
    hasShadow: false,
    alwaysOnTop: true,
    title: "Lullvane Bridge",
    webPreferences: { preload: path.join(__dirname, "preload.js"), contextIsolation: true, nodeIntegration: false, sandbox: true },
  });
  // above fullscreen windows and games in borderless mode
  win.setAlwaysOnTop(true, "screen-saver");
  win.setVisibleOnAllWorkspaces(true, { visibleOnFullScreen: true });
  win.setIgnoreMouseEvents(true, { forward: true });
  place();
  win.loadFile(path.join(__dirname, "toast.html"));
  win.webContents.on("did-finish-load", () => {
    ready = true;
    const p = pending;
    pending = [];
    p.forEach(send);
  });
  win.on("closed", () => {
    win = null;
    ready = false;
  });
}

function send(t) {
  if (!win || win.isDestroyed()) return;
  if (!ready) return void pending.push(t);
  clearTimeout(hideTimer);
  shown.add(t.id);
  if (!win.isVisible()) {
    place();
    win.showInactive();
  }
  win.setAlwaysOnTop(true, "screen-saver");
  win.webContents.send("toast:show", t);
}

/**
 * Shows a popup. kind: done | error | ask | info | update. A popup with the id of one on screen replaces it.
 * actions: [{ id, label, primary }] buttons; a click on the popup itself is the action "open".
 */
function show(t) {
  if (!win) create();
  send({ ttl: 7000, ...t, id: String(t.id || Date.now() + Math.random()) });
}

function remove(id) {
  if (win && ready) win.webContents.send("toast:remove", String(id));
}

module.exports = {
  init(handler) {
    onAction = handler || onAction;
    ipcMain.on("toast:hover", (e, over) => {
      if (win && e.sender === win.webContents) win.setIgnoreMouseEvents(!over, { forward: true });
    });
    ipcMain.on("toast:action", (e, id, action, data) => {
      if (win && e.sender === win.webContents) onAction(String(id), String(action), data);
    });
    ipcMain.on("toast:gone", (e, id) => {
      if (!win || e.sender !== win.webContents) return;
      shown.delete(String(id));
      if (!shown.size) {
        win.setIgnoreMouseEvents(true, { forward: true });
        hideTimer = setTimeout(() => win && !shown.size && win.hide(), 400);
      }
    });
    // "screen" only exists once the app is ready; the window is made right away (hidden), so the first popup shows at once
    app.whenReady().then(() => {
      screen.on("display-metrics-changed", () => win && place());
      if (!win) create();
    });
  },
  show,
  remove,
};
