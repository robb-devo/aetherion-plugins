// The popup window's only link to the app: receive popups, report hover (so clicks pass through elsewhere) and clicks.
const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("toastHost", {
  onShow: (fn) => ipcRenderer.on("toast:show", (_e, t) => fn(t)),
  onRemove: (fn) => ipcRenderer.on("toast:remove", (_e, id) => fn(id)),
  hover: (over) => ipcRenderer.send("toast:hover", !!over),
  action: (id, action, data) => ipcRenderer.send("toast:action", id, action, data ?? null),
  gone: (id) => ipcRenderer.send("toast:gone", id),
});
