// Gives the panel page (and only the panel itself) a small bridge to the key vault in the main process.
// There is no call that returns the key.
const { contextBridge, ipcRenderer } = require("electron");

if (location.protocol === "https:") {
  contextBridge.exposeInMainWorld("lullvaneAI", {
    status: () => ipcRenderer.invoke("ai:status"),
    setKey: (k) => ipcRenderer.invoke("ai:setKey", k),
    clearKey: () => ipcRenderer.invoke("ai:clearKey"),
    run: (id, params) => ipcRenderer.invoke("ai:run", id, params),
    cancel: (id) => ipcRenderer.send("ai:cancel", id),
    agent: {
      start: (req) => ipcRenderer.invoke("agent:start", req),
      answer: (id, allow) => ipcRenderer.send("agent:answer", id, allow),
      stop: () => ipcRenderer.send("agent:stop"),
      sync: (c) => ipcRenderer.send("agent:sync", c),
      onEvent: (fn) => {
        const h = (_e, ev) => fn(ev);
        ipcRenderer.on("agent:event", h);
        return () => ipcRenderer.removeListener("agent:event", h);
      },
    },
    onDelta: (fn) => {
      const h = (_e, id, t) => fn(id, t);
      ipcRenderer.on("ai:delta", h);
      return () => ipcRenderer.removeListener("ai:delta", h);
    },
  });
}
