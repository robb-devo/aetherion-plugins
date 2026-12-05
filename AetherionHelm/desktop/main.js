// Lullvane Bridge for Windows: a window around the live panel. The UI always comes from the server, so a panel deploy
// updates this app as well; the installer only changes when this shell does. If the panel cannot be reached, the bundled
// offline page shows instead and retries.
const { app, BrowserWindow, Menu, shell, nativeTheme } = require("electron");
const path = require("node:path");
const fs = require("node:fs");
const assistant = require("./ai");

const cfg = (() => {
  try {
    return JSON.parse(fs.readFileSync(path.join(__dirname, "config.json"), "utf8"));
  } catch {
    return { url: "https://panel.donnernet.de" };
  }
})();
const origin = new URL(cfg.url).origin;

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  let win = null;
  app.on("second-instance", () => {
    if (win) {
      if (win.isMinimized()) win.restore();
      win.focus();
    }
  });

  function create() {
    nativeTheme.themeSource = "dark";
    win = new BrowserWindow({
      width: 1360,
      height: 880,
      minWidth: 420,
      minHeight: 560,
      backgroundColor: "#04050a",
      title: "Lullvane Bridge",
      autoHideMenuBar: true,
      icon: path.join(__dirname, "build", "icon.png"),
      webPreferences: { contextIsolation: true, nodeIntegration: false, sandbox: true },
    });
    Menu.setApplicationMenu(null);
    win.loadURL(cfg.url);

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
    // F2 or Ctrl+Shift+A opens the KI-Aufgaben window (own key, calls go straight from this PC to Anthropic).
    win.webContents.on("before-input-event", (e, input) => {
      if (input.type !== "keyDown") return;
      if (input.key === "F2" || (input.control && input.shift && input.key.toLowerCase() === "a")) {
        e.preventDefault();
        assistant.open();
      }
    });
    win.on("closed", () => (win = null));
  }

  app.whenReady().then(create);
  app.on("window-all-closed", () => app.quit());
}
