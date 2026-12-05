// The Anthropic key lives only here, in the main process, encrypted with the OS (Windows DPAPI via Electron safeStorage).
// It is never sent to a window, never logged, never written in plain text. If the OS cannot encrypt, the key is refused.
const { app, safeStorage } = require("electron");
const fs = require("node:fs");
const path = require("node:path");

const file = () => path.join(app.getPath("userData"), "ai-key.bin");

function has() {
  return fs.existsSync(file());
}

function get() {
  if (!has() || !safeStorage.isEncryptionAvailable()) return null;
  try {
    return safeStorage.decryptString(fs.readFileSync(file()));
  } catch {
    return null;
  }
}

function set(key) {
  key = String(key || "").trim();
  if (!/^sk-ant-[A-Za-z0-9_-]{20,}$/.test(key)) throw new Error("Das sieht nicht wie ein Anthropic-Key aus (sk-ant-...).");
  if (!safeStorage.isEncryptionAvailable()) throw new Error("Windows kann den Key gerade nicht verschlüsseln, deshalb speichere ich ihn nicht.");
  fs.writeFileSync(file(), safeStorage.encryptString(key), { mode: 0o600 });
}

function clear() {
  fs.rmSync(file(), { force: true });
}

/** Only the last four characters ever leave this module, for display. */
function hint() {
  const k = get();
  return k ? "…" + k.slice(-4) : null;
}

module.exports = { has, get, set, clear, hint };
