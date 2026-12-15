// Gives the panel page (and only the panel itself) a small bridge to the key vault and the Agent in the main process.
// There is no call that returns the key.
// Every page in this window (panel and offline page) also gets the window buttons, because the window has no Windows
// title bar: the panel draws its own bar with them; a page that does not (offline page, an older panel) gets a plain one.
const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("lullvaneWin", {
  minimize: () => ipcRenderer.send("win:min"),
  toggleMaximize: () => ipcRenderer.send("win:max"),
  close: () => ipcRenderer.send("win:close"),
  state: () => ipcRenderer.invoke("win:state"),
  onState: (fn) => {
    const h = (_e, s) => fn(s);
    ipcRenderer.on("win:state", h);
    return () => ipcRenderer.removeListener("win:state", h);
  },
});

// the panel (https); in a dev run (LULLVANE_DEV) the page comes from the local Vite server
if (location.protocol === "https:" || location.hostname === "localhost") {
  contextBridge.exposeInMainWorld("lullvaneAI", {
    status: () => ipcRenderer.invoke("ai:status"),
    setKey: (k) => ipcRenderer.invoke("ai:setKey", k),
    clearKey: () => ipcRenderer.invoke("ai:clearKey"),
    run: (id, params) => ipcRenderer.invoke("ai:run", id, params),
    cancel: (id) => ipcRenderer.send("ai:cancel", id),
    /** A popup in the top-left corner of the screen: { id?, kind, title, text, action?: "reload", page?, sticky? } */
    notify: (n) => ipcRenderer.send("notify:show", n),
    agent: {
      start: (req) => ipcRenderer.invoke("agent:start", req),
      answer: (id, allow, always) => ipcRenderer.send("agent:answer", id, allow, !!always),
      stop: () => ipcRenderer.send("agent:stop"),
      /** this PC's session code for the phone link and the chat sync */
      session: () => ipcRenderer.invoke("agent:session"),
      onEvent: (fn) => {
        const h = (_e, ev) => fn(ev);
        ipcRenderer.on("agent:event", h);
        return () => ipcRenderer.removeListener("agent:event", h);
      },
    },
    /** Lull, the local AI on this PC's graphics card (Ollama), and her Werkstatt */
    local: {
      status: () => ipcRenderer.invoke("local:status"),
      start: (req) => ipcRenderer.invoke("local:start", req),
      answer: (id, allow, always) => ipcRenderer.send("local:answer", id, allow, !!always),
      stop: () => ipcRenderer.send("local:stop"),
      workshop: (action, arg) => ipcRenderer.invoke("local:workshop", action, arg),
      onEvent: (fn) => {
        const h = (_e, ev) => fn(ev);
        ipcRenderer.on("local:event", h);
        return () => ipcRenderer.removeListener("local:event", h);
      },
      onJob: (fn) => {
        const h = (_e, j) => fn(j);
        ipcRenderer.on("local:job", h);
        return () => ipcRenderer.removeListener("local:job", h);
      },
    },
    /** Claude Time: hours with Claude on this PC (counted + estimated from local logs) and the Discord status */
    usage: {
      stats: () => ipcRenderer.invoke("usage:stats"),
      rescan: () => ipcRenderer.invoke("usage:rescan"),
      set: (s) => ipcRenderer.invoke("usage:set", s),
    },
    onDelta: (fn) => {
      const h = (_e, id, t) => fn(id, t);
      ipcRenderer.on("ai:delta", h);
      return () => ipcRenderer.removeListener("ai:delta", h);
    },
  });
}

// A plain title bar for pages that do not draw their own (offline page right away, a page after a few seconds).
function plainBar() {
  if (document.querySelector("[data-win-controls]") || !document.body) return;
  const bar = document.createElement("div");
  bar.setAttribute("data-win-controls", "plain");
  bar.style.cssText = "position:fixed;z-index:2147483647;top:0;left:0;right:0;height:34px;display:flex;justify-content:flex-end;-webkit-app-region:drag;";
  const icons = {
    min: '<path d="M5 12h14"/>',
    max: '<rect x="5" y="5" width="14" height="14" rx="2"/>',
    close: '<path d="M18 6 6 18"/><path d="m6 6 12 12"/>',
  };
  for (const [k, fn] of [
    ["min", () => ipcRenderer.send("win:min")],
    ["max", () => ipcRenderer.send("win:max")],
    ["close", () => ipcRenderer.send("win:close")],
  ]) {
    const b = document.createElement("button");
    b.type = "button";
    b.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round">${icons[k]}</svg>`;
    b.style.cssText = "-webkit-app-region:no-drag;width:46px;height:34px;border:0;background:transparent;color:rgba(235,238,255,.7);display:grid;place-items:center;cursor:pointer;";
    b.onmouseenter = () => (b.style.background = k === "close" ? "#e5281d" : "rgba(255,255,255,.08)");
    b.onmouseleave = () => (b.style.background = "transparent");
    b.onclick = fn;
    bar.appendChild(b);
  }
  document.body.appendChild(bar);
}
window.addEventListener("DOMContentLoaded", () => setTimeout(plainBar, location.protocol === "file:" ? 0 : 4000));
