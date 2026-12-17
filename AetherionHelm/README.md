# Lullvane Bridge (Helm + Cockpit)

One app for the Lullvane network: the **cockpit** (roadmap "Weg zur Beta", Robb's list, feedback, findings, ideas, and the typo-tolerant command search) on top of the **Helm** staff console. The folder keeps its old name.

- Commands ship with the web app (`web/public/cockpit/commands.json`, public, derived from the code).
- The lists are private, and stay in this repo only as a **sealed file** (`cockpit/cockpit.sealed`: AES-256-GCM, key wrapped with RSA-OAEP for the panel server's public key `cockpit/cockpit-pub.pem`). Only the private key on the panel server (`data/cockpit-key.pem`, made by `install.sh`) can open it. The gateway fetches the sealed file and serves the lists to the owner at `/api/cockpit/lists`. Seal new lists with `python3 AetherionHelm/tools/cockpit-seal.py cockpit.json`. Never commit the readable `cockpit.json` (git-ignored).
- `desktop/` is the Windows app (Electron shell around the panel, NSIS installer); `web/android/` the Android app. Both are built by the workflow.
- `web/scripts/make-icons.mjs` regenerates all icons from one glyph.

# Helm (staff console)

Staff panel for the network: live state of every server and the host, players with inventory and ender chest,
console, punishments, reports, chat, audit log. Web app (PWA) plus an Android app; English UI by default, German via the switch in Settings (covers the older panel pages only; the Lullvane pages are English only).

| Part | What it is | Build |
|---|---|---|
| `gateway/` | Java 21 service: login with mandatory 2FA, roles, audit log, history, host monitor, alerts, REST + live socket, serves the web app | `mvn -f gateway/pom.xml package` → `helm-gateway.jar` |
| `agent-paper/` | Paper plugin on every backend: TPS/MSPT, players, inventories, console, moderation, lag radar, `/report` | `mvn -f agent-paper/pom.xml package` |
| `agent-velocity/` | Velocity plugin on the proxy: network player list, proxy bans, send/kick/broadcast, backend pings (Java 25) | `mvn -f agent-velocity/pom.xml package` |
| `web/` | React + Vite app, liquid-glass design, light and dark; `android/` is the Capacitor shell that opens the live panel | `npm ci && npm run build` |
| `deploy/` | `install.sh` (runs on the host), `helm-ctl` (the only root command the gateway may run), systemd unit, `deploy-helm.ps1` | — |

Agents connect to the gateway over loopback with the shared token from `helm.json`; nothing is exposed except the panel
itself, which goes out through a Cloudflare tunnel. Power actions go through the existing ops scripts (graceful stop with
the countdown, stop markers for the watchdog).

## Release and deploy

Every push to `main` or `claude/aetherion-helm` that touches this folder runs `.github/workflows/aetherion-helm.yml`. It
builds the jars, the web app and the APK and replaces the GitHub release `aetherion-helm`.

From Robb's PC: `powershell -ExecutionPolicy Bypass -File deploy-helm.ps1 [-CloudflareToken <token>]`. It downloads the
release, uploads it to a staging folder on the host and runs `install.sh`, which is safe to run again (keeps `helm.json`,
the database, accounts and the agent token). New accounts get generated passwords, shown once. After the install, one
restart of every server loads the agents.

The APK is signed with the key from the secrets `HELM_KEYSTORE_B64`, `HELM_KEYSTORE_PASSWORD`, `HELM_KEY_ALIAS`,
`HELM_KEY_PASSWORD`; without them each build gets a throwaway key. UI changes need no new APK.

## Local work

- `npm run dev` in `web/` (expects a gateway on the same origin), `npm run build:demo` builds a click-through preview with
  sample data (`src/lib/demo.ts`, left out of the real build).
- `java -jar helm-gateway.jar --config helm.json user add|passwd|reset-2fa|list` manages accounts (password on stdin).

## KI-Aufgaben (page "Extra" in the app)

Page `web/src/pages/AI.tsx`, logic and task prompts in `web/src/lib/ai.ts` (add a task = add an entry there). Robb connects his own
Anthropic API key and runs single tasks (free chat, check a server log, sort test feedback). The key never reaches the panel
server, the web bundle or this repo:

- Windows app: key encrypted by Windows (Electron `safeStorage`, `ai-key.bin` in user data), held by `desktop/ai/` in the main
  process; the page only gets "has key / last four", "set", "clear" and "run" (`window.lullvaneAI`, exposed to the panel origin only).
- Android app: key in the app-private localStorage (no native plugin, works with any APK), call made from the app with the SDK.
- Plain browser: the page is switched off (no safe place for the key).

The gateway CSP allows `connect-src https://api.anthropic.com` for the Android call. Page changes reach the apps with a panel deploy.

## Agent (page "Agent", Windows app only)

Claude Code (Agent SDK, `desktop/ai/agent.js`) runs in the Windows app's main process with Robb's own API key (passed to the child process as
`ANTHROPIC_API_KEY`, never to the page). It works in a folder of his PC (default `IdeaProjects`), reads CLAUDE.md of that repo, can edit files,
run commands (git, builds, ssh to the server) and open pull requests. The page `web/src/pages/Agent.tsx` shows the live feed. Commands that
deploy, restart, delete or force-push (`RISKY` in `agent.js`) need his tap on Erlauben; everything else runs. The switch
"Alles erlauben" (per chat, also the button "Alles erlauben" in a question) turns the questions off for that chat. A spend limit per run
(`maxBudgetUsd`, $2 to $50) stops it. The platform binary (`@anthropic-ai/claude-agent-sdk-win32-x64`, about 380 MB unpacked) is unpacked from
the asar and started from there; on other systems the page stays off.

## Lokal · Lull (lokale KI, Windows-App)

Seite `web/src/pages/Local.tsx` (Gruppe KI, Route `#/lokal`), Motor `desktop/ai/local.js` + `desktop/ai/repo.js`. Lull ist ein
Agent auf Robbs eigener Grafikkarte: Ollama (startet bei Bedarf selbst, `OLLAMA_FLASH_ATTENTION=1`, KV-Cache q8_0, gibt die
GPU 10 min nach der letzten Aufgabe frei) mit Qwen-Modellen als Profile Stark (`qwen3.8:27b`), Schnell (`qwen3-coder:30b`),
Klein (`qwen3.5:9b`). Kein Key, keine Kosten, nichts verlässt den PC außer Doku-Abrufe (Allowlist) und Hetzner-Befehle.

- **Werkzeuge**: Dateien lesen/schreiben/ändern, Suche, PowerShell (`run`), Projekt-Gerüste (Paper-Plugin, Datapack), Build
  (Maven/Gradle), lokale Testserver über Donnerwerk (API mit dem Token aus `%APPDATA%\Donnerwerk\api.json`, das Lull nie sieht),
  Hetzner-Sandkasten (`desktop/ai/lull-test.sh`, beim ersten Gebrauch nach Rückfrage nach `/opt/lull-tests` gespielt: Ports
  25600-25619, User crafty, RAM-Deckel, max. 4 an), `hetzner_run` (lesen frei, alles andere fragt), Repo-Suche, Doku, `remember`,
  `note_for_claude`.
- **Sicherheit**: Geheimnis-Pfade und -Befehle sind hart gesperrt (`SECRET`, `SECRET_IN_CMD`, `HZ_SECRET`), Riskantes (`RISKY`:
  löschen, ssh, git push, Deploy, Registry, …) und Schreiben außerhalb Werkstatt/IdeaProjects/Donnerwerk fragt per Erlauben
  (Seite + Popup), außer "Alles erlauben" im Chat. Fremde Donnerwerk-Server stoppt sie nur nach Rückfrage.
- **Werkstatt** `C:\Users\Robbi\Lullvane-Werkstatt`: `projekte\`, `wissen\` (geht in jeden Prompt, ~⅓ des Kontexts),
  `wissen\repo\` (Steckbriefe aller Module, auf Abruf), `referenz\aetherion-plugins` (flache Lese-Kopie von main),
  `protokoll\` (jede Runde als .md + .jsonl, für Claude), `an-claude\`, `training\beispiele.jsonl` (👍-Runden; die zwei
  passendsten gehen als Muster mit). `CLAUDE.md` dort erklärt Claude, wie es Lull verbessert.
- **Training**: kein Feintuning der Gewichte (AMD/Windows), sondern Wissen + Repo-Steckbriefe (+ optional von Lull selbst
  zusammengefasst) + BM25-Code-Suche über das Repo + Lektionen (👎, `remember`) + 👍-Beispiele.
- Dev-Lauf neben der installierten Bridge: `HELM_DEV_TARGET=https://panel.lullvane.com npx vite` in `web/`, dann
  `LULLVANE_DEV=http://localhost:5173 electron .` in `desktop/` (eigener Datenordner "Lullvane Bridge Dev").

## Sync und Handy-Steuerung (Agent)

Chats der Seiten "KI-Aufgaben" und "Agent" sind auf PC und Handy gleich. Kein Login: die Windows-Bridge denkt sich beim
ersten Start einen Code aus (8 Zeichen, z. B. `K7M2-QX9A`, Datei `sync-session.txt` im App-Datenordner) und zeigt ihn oben
auf der Seite Agent ("Handy-Code"). Am Handy (oder in einem Browser) tippt man ihn einmal ein. Jeder Code ist ein eigener
Bereich auf dem Server (`data/sync/<CODE>/sync-ai.json`, `sync-agent.json`, Befehls- und Ereignis-Puffer; Header
`X-Sync-Session`). Der Hauptprozess der Windows-Bridge fragt mit dem Code nach Befehlen vom Handy (start, answer, stop)
und schickt die Ereignisse des Agents zurück. Der Agent läuft immer nur auf dem PC.

Über die Leitung geht eine schlanke Kopie (`slimForSync`: je Agent-Chat die letzten 150 Zeilen, Texte bis 1500 Zeichen, höchstens
60 Chats); jedes Gerät behält seine volle Kopie. Das Gateway nimmt bis 8 MB pro Anfrage (vorher 256 KB: ab dem 12.12. 13:52
scheiterte jeder Abgleich mit 413 und das Handy blieb rot). Ein Fehler im Abgleich färbt jetzt auch die Code-Pille am PC rot.

Der Abgleich läuft im Hintergrund für beide Listen, egal welche Seite offen ist (`startChatSync()` in `lib/sync.ts`, alle
8 s, beim Zurückkommen in die App und kurz nach jeder Änderung). Leere "Neuer Chat"-Einträge bleiben auf ihrem Gerät. Der
Punkt in der Code-Pille sagt den echten Stand: grün = abgeglichen und PC an, gelb = abgeglichen, PC aus, rot = keine
Verbindung. Am Handy teilen sich KI-Aufgaben und Agent den Tab "KI"; ein Tipp auf den Titel wechselt.

## Fenster und Popups (Windows-App)

Das Fenster hat keine Windows-Titelleiste (`frame: false`): die Seite zeichnet ihre eigene (`WindowControls.tsx`, die obere
Leiste ist der Zieh-Bereich, Doppelklick maximiert). Seiten ohne eigene Leiste (Offline-Seite, ältere Panels) bekommen nach
ein paar Sekunden eine schlichte aus `ai/preload.js`. Popups oben links auf dem Bildschirm, über jedem anderen Programm, kommen
aus `desktop/notify/` (ein durchsichtiges Fenster ohne Fokus, Klicks gehen daneben durch): Agent fragt (mit Erlauben/Ablehnen/
Alles erlauben), Agent fertig oder gestoppt, alle Minute die letzte Zeile eines laufenden Agents, kritische Server-Warnungen,
neues Panel ("Neu laden") und neue Windows-App (Fingerabdruck `bridge-shell.txt` im Release, `shell-hash.mjs`).

## Claude Time und Discord-Status (Windows-App)

Seite "Claude Time" (`web/src/pages/ClaudeTime.tsx`, Daten aus `desktop/usage/`): Stunden mit Claude auf diesem PC.
`usage/watch.js` fragt Windows alle 15 s direkt (koffi -> user32/kernel32, kein PowerShell, kein Fenster), ob die
Claude-Desktop-App läuft und vorne ist; "in Benutzung" nur, wenn jemand am PC ist (5 min ohne Eingabe = weg). Zählt ab der
Installation (`%APPDATA%\Lullvane Bridge\usage\tracked.json`). Rückwirkend schätzt `usage/history.js` aus den
Zeitstempeln der Claude-App-Logs (`%APPDATA%\Claude\logs`) und getrennt davon Claude-Code-Läufe auf dem PC
(`~/.claude/projects/*.jsonl`, Remote Control + Agent); gelesen werden nur Zeiten, nie Inhalte. claude.ai im Browser, Handy
und Cloud-Sitzungen hinterlassen lokal nichts. `usage/discord.js` setzt per Discord-IPC "Working in Claude" mit
Laufzeit (Standard: öffentliche Discord-App des Open-Source-Projekts claude-rpc, oberste Zeile "Claude Code"; eigene App-ID
auf der Seite). Bilder: `web/public/presence-claude.png` und `icon-192.png` vom Panel.
