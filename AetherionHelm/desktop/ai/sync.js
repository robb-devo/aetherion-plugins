// Link between this PC's Agent and the Bridge panel server, so the phone can start the Agent, answer its permission
// questions and watch it. The Agent only ever runs here; the server just passes commands and events along. The login
// (the same one the pages use for chat sync) is stored encrypted with Electron safeStorage, like the API key.
const https = require("node:https");
const fs = require("node:fs");
const path = require("node:path");
const { app, safeStorage } = require("electron");

let origin = "";
let creds = null;
let handler = null;
let gen = 0;
let queue = [];
let busy = false;
let flushing = false;

const file = () => path.join(app.getPath("userData"), "sync-login.bin");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function load() {
  try {
    if (fs.existsSync(file()) && safeStorage.isEncryptionAvailable()) creds = JSON.parse(safeStorage.decryptString(fs.readFileSync(file())));
  } catch {
    creds = null;
  }
}
function save(c) {
  try {
    if (!c) fs.rmSync(file(), { force: true });
    else if (safeStorage.isEncryptionAvailable()) fs.writeFileSync(file(), safeStorage.encryptString(JSON.stringify(c)));
  } catch {
    /* keep running without saving */
  }
}

function req(method, p, body, timeout) {
  return new Promise((resolve, reject) => {
    const u = new URL(origin);
    const data = body ? JSON.stringify(body) : null;
    const r = https.request(
      {
        hostname: u.hostname,
        port: u.port || 443,
        path: p,
        method,
        timeout,
        headers: { "X-Sync-User": creds.user, "X-Sync-Pass": creds.pass, "X-Helm": "1", Origin: origin, ...(data ? { "Content-Type": "application/json", "Content-Length": Buffer.byteLength(data) } : {}) },
      },
      (resp) => {
        let b = "";
        resp.on("data", (d) => (b += d));
        resp.on("end", () => {
          if (resp.statusCode >= 400) return reject(Object.assign(new Error("HTTP " + resp.statusCode), { status: resp.statusCode }));
          try {
            resolve(b ? JSON.parse(b) : {});
          } catch {
            resolve({});
          }
        });
      },
    );
    r.on("timeout", () => r.destroy(new Error("timeout")));
    r.on("error", reject);
    if (data) r.write(data);
    r.end();
  });
}

async function poll(g) {
  while (g === gen && creds) {
    try {
      const r = await req("GET", "/api/sync/cmd?wait=20", null, 35000);
      for (const c of r.cmds || []) if (handler) handler(c);
    } catch (e) {
      await sleep(e.status === 401 || e.status === 429 ? 60000 : 5000);
    }
  }
}

async function flush() {
  if (flushing || !creds || !queue.length) return;
  flushing = true;
  const batch = queue.splice(0, 100);
  try {
    await req("POST", "/api/sync/events", { events: batch, busy }, 15000);
  } catch {
    queue = batch.concat(queue).slice(-300); // try again on the next tick
  }
  flushing = false;
}

function restart() {
  gen++;
  if (creds && origin) poll(gen);
}

module.exports = {
  init(panelOrigin, onCommand) {
    origin = panelOrigin;
    handler = onCommand;
    load();
    setInterval(flush, 500);
    restart();
  },
  /** The page hands over the login (or null to disconnect this PC). */
  setCreds(c) {
    creds = c && typeof c.user === "string" && typeof c.pass === "string" && c.user && c.pass ? { user: c.user.slice(0, 80), pass: c.pass.slice(0, 200) } : null;
    save(creds);
    restart();
  },
  connected: () => !!creds,
  relay(ev, isBusy) {
    busy = isBusy;
    if (creds) queue.push(ev);
  },
};
