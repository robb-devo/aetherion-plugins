// UI of the KI-Aufgaben window. Plain DOM, no framework. Text from the model is only ever put in with textContent.
const $ = (id) => document.getElementById(id);
const main = $("main");
let S = null; // state from the main process
let task = null;
let turns = []; // [{role, text}]
let fileInfo = null;
let busy = false;
let streamNode = null;
let pending = "";

const el = (tag, props = {}, ...kids) => {
  const n = Object.assign(document.createElement(tag), props);
  for (const k of kids) n.append(k);
  return n;
};

function inline(parent, text) {
  // **bold** and `code`, nothing else
  const re = /(\*\*[^*]+\*\*|`[^`]+`)/g;
  let last = 0;
  for (const m of text.matchAll(re)) {
    parent.append(text.slice(last, m.index));
    const s = m[0];
    parent.append(s.startsWith("**") ? el("strong", { textContent: s.slice(2, -2) }) : el("code", { textContent: s.slice(1, -1) }));
    last = m.index + s.length;
  }
  parent.append(text.slice(last));
}

function render(node, text) {
  node.replaceChildren();
  text.split("```").forEach((part, i) => {
    if (i % 2) node.append(el("pre", { textContent: part.replace(/^[^\n]*\n/, "").replace(/\n$/, "") }));
    else {
      const s = el("span");
      inline(s, part);
      node.append(s);
    }
  });
}

function money(v) {
  return "$" + v.toFixed(v < 1 ? 3 : 2);
}

function head() {
  $("spent").textContent = S.hasKey ? `Key ${S.hint} · bisher ca. ${money(S.usage.usd)}` : "kein Key";
  const sel = $("model");
  if (!sel.options.length) {
    for (const m of S.models) sel.append(el("option", { value: m.id, textContent: m.label }));
  }
  $("keybtn").hidden = !S.hasKey;
}

function keyScreen(msg) {
  main.replaceChildren();
  const input = el("input", { type: "password", placeholder: "sk-ant-…", autocomplete: "off", spellcheck: false });
  const err = el("div", { className: "err" });
  const go = el("button", { className: "primary", textContent: "Speichern und testen" });
  const submit = async () => {
    go.disabled = true;
    err.textContent = "";
    const r = await window.ai.setKey(input.value);
    input.value = "";
    if (r.ok) {
      S = r.state;
      start();
    } else {
      err.textContent = r.error;
      go.disabled = false;
    }
  };
  go.onclick = submit;
  input.onkeydown = (e) => e.key === "Enter" && submit();
  main.append(
    el(
      "div",
      { className: "center" },
      el("h2", { textContent: "Anthropic-Key eintragen" }),
      el("div", { className: "hint", textContent: "Der Key wird nur auf diesem PC gespeichert, von Windows verschlüsselt. Er geht nie in den Panel-Server, nie in GitHub, und dieses Fenster kann ihn danach auch nicht mehr auslesen. Beim Speichern wird er einmal kostenlos getestet." }),
      input,
      go,
      err,
      el("div", { className: "hint", textContent: "Key erzeugen: console.anthropic.com → API Keys." }),
    ),
  );
  if (msg) err.textContent = msg;
  input.focus();
}

function taskScreen() {
  main.replaceChildren();
  const tabs = el("div", { className: "tabs" });
  for (const t of S.tasks) {
    tabs.append(
      el("button", {
        textContent: t.title,
        className: task && task.id === t.id ? "on" : "",
        disabled: busy,
        onclick: () => {
          task = t;
          turns = [];
          fileInfo = null;
          taskScreen();
        },
      }),
    );
  }
  main.append(tabs);
  if (!task) {
    main.append(el("div", { className: "hint", textContent: "Aufgabe wählen." }));
    return;
  }
  main.append(el("div", { className: "hint", textContent: task.hint }));
  const out = el("div", { id: "out" });
  main.append(out);
  for (const t of turns) out.append(bubble(t));
  if (task.kind === "file") {
    const pick = el("button", { textContent: fileInfo ? `Datei: ${fileInfo.name} (${Math.round(fileInfo.size / 1024)} KB), andere wählen` : "Datei wählen…", disabled: busy });
    pick.onclick = async () => {
      const f = await window.ai.pickFile();
      if (!f) return;
      if (f.error) return alert(f.error);
      fileInfo = f;
      taskScreen();
    };
    main.append(pick);
  }
  const box = el("textarea", { rows: 2, placeholder: task.kind === "text" ? "Text einfügen…" : task.kind === "file" ? "Optional: worauf soll Claude achten?" : "Frage…" });
  const send = el("button", { className: "primary", textContent: "Senden" });
  const stop = el("button", { textContent: "Stopp", hidden: true });
  const submit = async () => {
    let text = box.value.trim();
    if (task.kind === "file") {
      if (!fileInfo) return;
      text = text || "Prüfe diese Datei.";
    } else if (!text) return;
    if (busy) return;
    busy = true;
    send.disabled = true;
    stop.hidden = false;
    turns.push({ role: "user", text });
    out.append(bubble(turns[turns.length - 1]));
    streamNode = el("div");
    out.append(streamNode);
    pending = "";
    box.value = "";
    const r = await window.ai.run({ taskId: task.id, model: $("model").value, messages: turns, fileId: fileInfo && fileInfo.id });
    flush();
    if (r.ok) {
      turns.push({ role: "assistant", text: pending });
      S.usage.usd = r.total;
      head();
      if (r.truncated) streamNode.append(el("div", { className: "err", textContent: "Antwort wurde am Limit abgeschnitten." }));
      streamNode.append(el("div", { className: "hint", textContent: `Diese Anfrage: ca. ${money(r.cost)}` }));
    } else {
      turns.pop();
      streamNode.append(el("div", { className: "err", textContent: r.error }));
    }
    busy = false;
    send.disabled = false;
    stop.hidden = true;
    out.scrollTop = out.scrollHeight;
  };
  send.onclick = submit;
  stop.onclick = () => window.ai.cancel();
  box.onkeydown = (e) => {
    if (e.key === "Enter" && (e.ctrlKey || !e.shiftKey) && task.kind === "chat") {
      e.preventDefault();
      submit();
    } else if (e.key === "Enter" && e.ctrlKey) submit();
  };
  main.append(el("div", { className: "row" }, box, send, stop));
  box.focus();
}

function bubble(t) {
  const d = el("div", { className: t.role === "user" ? "u" : "" });
  if (t.role === "user") d.textContent = t.text.length > 600 ? t.text.slice(0, 600) + "… (" + t.text.length + " Zeichen)" : t.text;
  else render(d, t.text);
  return d;
}

function flush() {
  if (streamNode) render(streamNode, pending);
  const out = $("out");
  if (out) out.scrollTop = out.scrollHeight;
}
let raf = 0;
window.ai.onDelta((t) => {
  pending += t;
  if (!raf) raf = requestAnimationFrame(() => ((raf = 0), flush()));
});

function start() {
  head();
  if (!S.hasKey) return keyScreen();
  task = task || S.tasks[0];
  taskScreen();
}

$("keybtn").onclick = () => {
  if (busy) return;
  if (confirm("Gespeicherten Key löschen?")) window.ai.clearKey().then((s) => ((S = s), head(), keyScreen()));
};

window.ai.state().then((s) => {
  S = s;
  start();
});
