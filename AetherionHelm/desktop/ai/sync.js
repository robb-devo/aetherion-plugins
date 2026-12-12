// Link between this PC's Agent and the Bridge panel server, so the phone can start the Agent, answer its permission
// questions and watch it. The Agent only ever runs here; the server just passes commands and events along.
// No login: this PC makes up one session code the first time (e.g. K7M2-QX9A) and keeps it. The page shows it; the phone
// types it once. The same code also keeps the chats the same on PC and phone.
const https = require("node:https");
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const { app } = require("electron");

// no 0/O, 1/I/L: a code read off the screen types right on the phone
const ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

let origin = "";
let code = "";
let handler = null;
let gen = 0;
let queue = [];
let busy = false;
let flushing = false;

const file = () => path.join(app.getPath("userData"), "sync-session.txt");
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function makeCode() {
  let c = "";
  for (let i = 0; i < 8; i++) c += ALPHABET[crypto.randomInt(ALPHABET.length)];
  return c.slice(0, 4) + "-" + c.slice(4);
}

function load() {
  try {
    const c = fs.readFileSync(file(), "utf8").trim();
    if (/^[A-Z2-9]{4}-[A-Z2-9]{4}$/.test(c)) return c;
  } catch {
    /* first start */
  }
  const c = makeCode();
  try {
    fs.mkdirSync(path.dirname(file()), { recursive: true });
    fs.writeFileSync(file(), c);
  } catch {
    /* keep it for this run */
  }
  return c;
}

function req(method, p, body, timeout) {
  return new Promise((resolve, reject) => {
    const u = new URL(origin);
    const data = body ? JSON.stringify(body) : null;
    const lib = u.protocol === "http:" ? require("node:http") : https;
    const r = lib.request(
      {
        hostname: u.hostname,
        port: u.port || (u.protocol === "http:" ? 80 : 443),
        path: p,
        method,
        timeout,
        headers: { "X-Sync-Session": code, "X-Helm": "1", Origin: origin, ...(data ? { "Content-Type": "application/json", "Content-Length": Buffer.byteLength(data) } : {}) },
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
  while (g === gen && code) {
    try {
      const r = await req("GET", "/api/sync/cmd?wait=20", null, 35000);
      for (const c of r.cmds || []) if (handler) handler(c);
    } catch (e) {
      await sleep(e.status === 429 ? 60000 : 4000);
    }
  }
}

async function flush() {
  if (flushing || !code || !queue.length) return;
  flushing = true;
  const batch = queue.splice(0, 100);
  try {
    await req("POST", "/api/sync/events", { events: batch, busy }, 15000);
  } catch {
    queue = batch.concat(queue).slice(-300); // try again on the next tick
  }
  flushing = false;
}

module.exports = {
  init(panelOrigin, onCommand) {
    origin = panelOrigin;
    handler = onCommand;
    code = load();
    setInterval(flush, 400);
    gen++;
    poll(gen);
  },
  /** This PC's session code (shown on the Agent page, typed once on the phone). */
  code: () => code,
  relay(ev, isBusy) {
    busy = isBusy;
    if (code) queue.push(ev);
  },
};
