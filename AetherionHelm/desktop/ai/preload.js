const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("ai", {
  state: () => ipcRenderer.invoke("ai:state"),
  setKey: (k) => ipcRenderer.invoke("ai:setKey", k),
  clearKey: () => ipcRenderer.invoke("ai:clearKey"),
  pickFile: () => ipcRenderer.invoke("ai:pickFile"),
  run: (req) => ipcRenderer.invoke("ai:run", req),
  cancel: () => ipcRenderer.invoke("ai:cancel"),
  onDelta: (fn) => ipcRenderer.on("ai:delta", (_e, t) => fn(t)),
});
