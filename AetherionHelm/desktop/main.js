// Lullvane Bridge for Windows: a window around the live panel. The UI always comes from the server, so a panel deploy
// updates this app as well; the installer only changes when this shell does. If the panel cannot be reached, the bundled
// offline page shows instead and retries.
// The window has no Windows title bar: the page draws its own (drag area + three buttons), see preload.js.
// Popups in the top-left corner of the screen come from notify/ (Agent done, Agent asks, updates).
const { app, BrowserWindow, Menu, shell, nativeTheme, ipcMain, net } = require("electron");
const path = require("node:path");
const fs = require("node:fs");
const aiVault = require("./ai/ipc");
const aiAgent = require("./ai/agent");
const aiLocal = require("./ai/local");
const usage = require("./usage");
const notify = require("./notify");

// A dev run (LULLVANE_DEV=http://localhost:5173) shows the local Vite server and keeps its own data folder, so it runs next to
// the installed Bridge without taking its place.
const DEV = /^http:\/\/localhost:\d+$/.test(process.env.LULLVANE_DEV || "") ? process.env.LULLVANE_DEV : "";
if (DEV) app.setPath("userData", path.join(app.getPath("appData"), "Lullvane Bridge Dev"));
const cfg = (() => {
  if (DEV) return { url: DEV };
  try {
    return JSON.parse(fs.readFileSync(path.join(__dirname, "config.json"), "utf8"));
  } catch {
    return { url: "https://panel.lullvane.com" };
  }
})();
const origin = new URL(cfg.url).origin;

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  let win = null;
  let agent = null;
  let lull = null;

  const bringUp = (page) => {
    if (!win) return create(page);
    if (win.isMinimized()) win.restore();
    win.show();
    // Windows does not let a background app take the focus; a short always-on-top makes the window come forward.
    win.setAlwaysOnTop(true);
    win.focus();
    win.setAlwaysOnTop(false);
    if (page && win.webContents.getURL().startsWith(origin)) win.webContents.executeJavaScript(`location.hash = ${JSON.stringify("#/" + page)}`).catch(() => {});
  };

  app.on("second-instance", () => bringUp());

  function create(page) {
    nativeTheme.themeSource = "dark";
    win = new BrowserWindow({
      width: 1360,
      height: 880,
      minWidth: 420,
      minHeight: 560,
      frame: false,
      backgroundColor: "#04050a",
      title: "Lullvane Bridge",
      icon: path.join(__dirname, "build", "icon.png"),
      webPreferences: { preload: path.join(__dirname, "ai", "preload.js"), contextIsolation: true, nodeIntegration: false, sandbox: true },
    });
    Menu.setApplicationMenu(null);
    win.loadURL(cfg.url + (page ? "#/" + page : ""));

    // Only the panel itself stays in this window; every other link opens in the normal browser.
    const external = (u) => {
      try {
        return new URL(u).origin !== origin;
      } catch {
        return true;
      }
    };
    win.webContents.setWindowOpenHandler(({ url }) => {
      if (/^https?:/i.test(url)) shell.openExternal(url);
      return { action: "deny" };
    });
    win.webContents.on("will-navigate", (e, url) => {
      if (url.startsWith("file:")) return;
      if (external(url)) {
        e.preventDefault();
        if (/^https?:/i.test(url)) shell.openExternal(url);
      }
    });
    win.webContents.on("did-fail-load", (_e, code, _desc, _url, isMainFrame) => {
      if (isMainFrame && code !== -3) win.loadFile(path.join(__dirname, "offline.html"));
    });
    // No menu bar means no Ctrl+V on Windows either. Put the edit shortcuts and a right-click menu back (key field, search, chat).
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
      if (!p.isEditable && !p.selectionText) return;
      Menu.buildFromTemplate([
        { label: "Cut", role: "cut", enabled: p.editFlags.canCut },
        { label: "Copy", role: "copy", enabled: p.editFlags.canCopy },
        { label: "Paste", role: "paste", enabled: p.editFlags.canPaste },
        { type: "separator" },
        { label: "Select all", role: "selectAll" },
      ]).popup({ window: win });
    });
    const state = () => win && !win.isDestroyed() && win.webContents.send("win:state", { max: win.isMaximized(), full: win.isFullScreen() });
    win.on("maximize", state);
    win.on("unmaximize", state);
    win.on("enter-full-screen", state);
    win.on("leave-full-screen", state);
    // the popup window is a window too: closing the Bridge window ends the app
    win.on("closed", () => {
      win = null;
      app.quit();
    });
  }

  // the page's own title bar: minimise, maximise/restore, close (from the panel or the offline page in this window only)
  const mine = (e) => win && e.sender === win.webContents;
  ipcMain.on("win:min", (e) => mine(e) && win.minimize());
  ipcMain.on("win:max", (e) => mine(e) && (win.isMaximized() ? win.unmaximize() : win.maximize()));
  ipcMain.on("win:close", (e) => mine(e) && win.close());
  ipcMain.handle("win:state", (e) => (mine(e) ? { max: win.isMaximized(), full: win.isFullScreen() } : null));

  // ---------------------------------------------------------------- popups

  notify.init((id, action, data) => {
    const d = data && typeof data === "object" ? data : {};
    if (action === "allow" || action === "deny" || action === "always") return (d.src === "local" ? lull : agent)?.answer(d.id, action !== "deny", action === "always");
    if (action === "reload") {
      bringUp();
      return win?.webContents.reloadIgnoringCache();
    }
    if (action === "download" && typeof d.url === "string" && /^https:\/\/github\.com\//.test(d.url)) return shell.openExternal(d.url);
    bringUp(typeof d.page === "string" && /^[a-z]{2,20}$/.test(d.page) ? d.page : undefined);
  });

  // What the Agent does, as popups: needs a yes, is done, failed; while it works, now and then its latest line.
  const runs = new Map(); // chat -> { last, shownAt, asks: Set }
  const firstLines = (s, n) => String(s || "").replace(/[`*_#>]/g, "").split(/\n+/).map((l) => l.trim()).filter(Boolean).slice(0, n).join(" · ").slice(0, 220);
  aiAgent.onEvent((ev, run) => {
    const chat = ev.chat || "";
    let r = runs.get(chat);
    if (!r || ev.k === "begin") runs.set(chat, (r = { last: "", shownAt: Date.now(), asks: new Set() }));
    const name = run?.title || "Agent";
    if (ev.k === "ask") {
      const id = `ask-${chat}-${ev.id}`;
      r.asks.add(id);
      notify.show({ id, kind: "ask", title: `May I do this? · ${name}`, text: ev.text, code: true, ttl: 0, actions: [{ id: "allow", label: "Allow", primary: true }, { id: "deny", label: "Deny" }, { id: "always", label: "Allow everything (this chat)" }], data: { id: ev.id, page: "agent" } });
    } else if (ev.k === "answered") {
      notify.remove(`ask-${chat}-${ev.id}`);
      r.asks.delete(`ask-${chat}-${ev.id}`);
    } else if (ev.k === "allowall") {
      r.asks.forEach((id) => notify.remove(id));
      r.asks.clear();
    } else if (ev.k === "text") {
      r.last = ev.text;
      // a progress line at most once a minute, so a long run does not flood the screen
      if (Date.now() - r.shownAt > 60_000) {
        r.shownAt = Date.now();
        notify.show({ id: `run-${chat}`, kind: "info", title: name, text: firstLines(ev.text, 2), ttl: 6000, data: { page: "agent" } });
      }
    } else if (ev.k === "done") {
      notify.remove(`run-${chat}`);
      const cost = typeof ev.cost === "number" ? ` · $${ev.cost.toFixed(2)}` : "";
      notify.show({ id: `done-${chat}`, kind: ev.ok ? "done" : "error", title: (ev.ok ? "Done · " : "Stopped · ") + name, text: (firstLines(r.last, 3) || (ev.ok ? "Finished." : ev.why || "Cancelled.")) + cost, ttl: 12000, data: { page: "agent" } });
    } else if (ev.k === "error") {
      notify.show({ id: `err-${chat}`, kind: "error", title: `Error · ${name}`, text: firstLines(ev.text, 3), ttl: 12000, data: { page: "agent" } });
    } else if (ev.k === "end") {
      r.asks.forEach((id) => notify.remove(id));
      runs.delete(chat);
    }
  });

  // Lull (the local AI): asks, done and errors as popups too, but no progress lines (she is quick and runs often)
  aiLocal.onEvent((ev, run) => {
    const chat = ev.chat || "";
    const name = run?.title || "Lull";
    if (ev.k === "ask") notify.show({ id: `lask-${chat}-${ev.id}`, kind: "ask", title: `Lull asks · ${name}`, text: ev.text, code: true, ttl: 0, actions: [{ id: "allow", label: "Allow", primary: true }, { id: "deny", label: "Deny" }, { id: "always", label: "Allow everything (this chat)" }], data: { id: ev.id, src: "local", page: "lokal" } });
    else if (ev.k === "answered") notify.remove(`lask-${chat}-${ev.id}`);
    else if (ev.k === "done" && !win?.isFocused()) notify.show({ id: `ldone-${chat}`, kind: ev.ok ? "done" : "error", title: (ev.ok ? "Lull is done · " : "Lull stopped · ") + name, text: `${ev.turns} steps · ${ev.tps || "?"} tokens/s${ev.why ? " · " + ev.why : ""}`, ttl: 9000, data: { page: "lokal" } });
    else if (ev.k === "error") notify.show({ id: `lerr-${chat}`, kind: "error", title: `Lull · Error`, text: firstLines(ev.text, 3), ttl: 12000, data: { page: "lokal" } });
  });

  // the page can raise a popup too (alerts, "Bridge updated")
  ipcMain.on("notify:show", (e, n) => {
    try {
      if (new URL(e.senderFrame.url).origin !== origin || !n || typeof n !== "object") return;
    } catch {
      return;
    }
    const kinds = ["done", "error", "ask", "info", "update"];
    notify.show({
      id: typeof n.id === "string" ? "page-" + n.id.slice(0, 60) : undefined,
      kind: kinds.includes(n.kind) ? n.kind : "info",
      title: String(n.title || "Lullvane Bridge").slice(0, 120),
      text: String(n.text || "").slice(0, 300),
      ttl: n.sticky ? 0 : 8000,
      actions: n.action === "reload" ? [{ id: "reload", label: "Reload", primary: true }] : undefined,
      data: { page: typeof n.page === "string" ? n.page : undefined },
    });
  });

  // A new version of this app (the shell around the panel) is on GitHub: one popup per version, a click downloads it.
  let toldShell = "";
  const checkShell = async () => {
    if (!cfg.shell || !cfg.release) return;
    try {
      const r = await net.fetch(cfg.release + "/bridge-shell.txt", { cache: "no-store" });
      if (!r.ok) return;
      const latest = (await r.text()).trim();
      if (/^[0-9a-f]{12,64}$/.test(latest) && latest !== cfg.shell && latest !== toldShell) {
        toldShell = latest;
        notify.show({ id: "shell-update", kind: "update", title: "New Bridge app", text: "Click to download the installer. Only install it once no Agent is running.", ttl: 0, actions: [{ id: "download", label: "Download", primary: true }], data: { url: cfg.release + "/Lullvane-Bridge-Setup.exe" } });
      }
    } catch {
      /* offline: next time */
    }
  };

  app.whenReady().then(() => {
    aiVault.register(origin); // key vault for the panel's KI-Aufgaben page
    agent = aiAgent.register(origin); // Claude Code agent (Agent page)
    lull = aiLocal.register(origin); // Lull, the local AI (page Lokal)
    usage.register(origin); // Claude Time page + Discord status
    create();
    setTimeout(checkShell, 60_000);
    setInterval(checkShell, 30 * 60_000);
  });
  app.on("window-all-closed", () => app.quit());
}
