// Discord Rich Presence over Discord's local pipe (\\?\pipe\discord-ipc-N). No library: the protocol is a 8-byte header
// (opcode, length, little endian) plus JSON. Discord must run on this PC; when it does not, this waits quietly and
// tries again. Discord allows about 5 updates per 20 s, so this never sends more than one every 15 s.
const net = require("node:net");

const OP = { HANDSHAKE: 0, FRAME: 1, CLOSE: 2, PING: 3, PONG: 4 };
const MIN_GAP = 15_000;

function frame(op, data) {
  const json = Buffer.from(JSON.stringify(data), "utf8");
  const head = Buffer.alloc(8);
  head.writeInt32LE(op, 0);
  head.writeInt32LE(json.length, 4);
  return Buffer.concat([head, json]);
}

function create() {
  let clientId = "";
  let sock = null;
  let ready = false;
  let state = "off"; // off | searching | connected
  let user = null;
  let wanted = null; // the activity we want Discord to show (null = nothing)
  let sent = undefined; // JSON of what Discord shows now
  let lastSend = 0;
  let timer = null;
  let retry = null;
  let nonce = 0;

  const pipe = (i) => (process.platform === "win32" ? `\\\\?\\pipe\\discord-ipc-${i}` : `${process.env.XDG_RUNTIME_DIR || process.env.TMPDIR || "/tmp"}/discord-ipc-${i}`);

  function drop() {
    ready = false;
    sent = undefined;
    if (sock) {
      sock.removeAllListeners();
      sock.destroy();
      sock = null;
    }
  }

  function tryConnect(i = 0) {
    if (!clientId || state === "off") return;
    if (i > 9) {
      state = "searching";
      retry = setTimeout(() => tryConnect(0), 30_000);
      return;
    }
    const s = net.createConnection(pipe(i));
    let buf = Buffer.alloc(0);
    s.once("connect", () => {
      sock = s;
      s.write(frame(OP.HANDSHAKE, { v: 1, client_id: clientId }));
    });
    s.on("data", (d) => {
      buf = Buffer.concat([buf, d]);
      while (buf.length >= 8) {
        const op = buf.readInt32LE(0);
        const len = buf.readInt32LE(4);
        if (buf.length < 8 + len) break;
        let msg = null;
        try {
          msg = JSON.parse(buf.subarray(8, 8 + len).toString("utf8"));
        } catch {
          /* ignore */
        }
        buf = buf.subarray(8 + len);
        if (op === OP.PING) s.write(frame(OP.PONG, msg));
        else if (op === OP.CLOSE) return s.destroy();
        else if (msg?.evt === "READY") {
          ready = true;
          state = "connected";
          user = msg.data?.user?.global_name || msg.data?.user?.username || null;
          push(true);
        }
      }
    });
    s.once("error", () => {
      if (sock === s) {
        drop();
        state = "searching";
        retry = setTimeout(() => tryConnect(0), 30_000);
      } else tryConnect(i + 1); // nobody on this pipe number: the next one
    });
    s.once("close", () => {
      if (sock === s) {
        drop();
        if (state !== "off") {
          state = "searching";
          retry = setTimeout(() => tryConnect(0), 30_000);
        }
      }
    });
  }

  function push(force) {
    clearTimeout(timer);
    if (!ready || !sock) return;
    const json = JSON.stringify(wanted);
    if (!force && json === sent) return;
    const wait = lastSend + MIN_GAP - Date.now();
    if (wait > 0) {
      timer = setTimeout(() => push(force), wait);
      return;
    }
    lastSend = Date.now();
    sent = json;
    sock.write(frame(OP.FRAME, { cmd: "SET_ACTIVITY", args: { pid: process.pid, activity: wanted || undefined }, nonce: String(++nonce) }));
  }

  return {
    /** id = Discord application id; empty switches presence off */
    configure(id) {
      id = /^\d{15,22}$/.test(String(id || "")) ? String(id) : "";
      if (id === clientId && (id ? state !== "off" : state === "off")) return;
      clearTimeout(retry);
      clearTimeout(timer);
      drop();
      clientId = id;
      state = id ? "searching" : "off";
      user = null;
      if (id) tryConnect(0);
    },
    set(activity) {
      wanted = activity || null;
      push(false);
    },
    status: () => ({ state, user, showing: !!(ready && sent && sent !== "null") }),
    stop() {
      try {
        if (ready && sock) sock.write(frame(OP.FRAME, { cmd: "SET_ACTIVITY", args: { pid: process.pid }, nonce: String(++nonce) }));
      } catch {
        /* closing anyway */
      }
      state = "off";
      clearTimeout(retry);
      clearTimeout(timer);
      drop();
    },
  };
}

module.exports = { create };
