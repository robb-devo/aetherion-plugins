# lullvane.com

The website of Lullvane: a small, calm page about the server, and the wiki that explains it. The home page walks the way a
new player goes, one stop at a time (the lobby, Morningbell, the main island, the skill isles, pets, your own island), each
with a real screenshot from the game that opens into a small gallery of the same place. Then two glimpses of what comes later,
and how to join. Anything deeper belongs in the wiki. Keep it that way: a new feature gets a wiki section, not a module.

Vite, React 19, Tailwind 4. No animation library. The only motion is a short fade as a section comes into view.

## Run it

```bash
cd website
npm i
npm run dev              # AETHERION_API=<url> proxies /api to a Control API; without it the account pages show their offline state
npm run build            # dist/: client build, then every public page baked to real HTML in EN and DE
npm run build:preview    # dist-preview/: one relative page for a hosted preview (routes live in the hash)
```

## Where things are

| Path | What |
|---|---|
| `src/components/home/` | `Hero`, `Journey` (the stops and the gallery), `Sections` (about, further on), `Join`, `Server` (the server-list row) |
| `src/shots.js` | Which screenshot belongs to which stop, with its caption in EN and DE |
| `public/shots/` | The screenshots, as `<name>-480/-960/-1600.webp` (the hero also `-1920`), and the three starter islands |
| `src/copy-home.js`, `src/copy.js`, `src/copy-wiki.js`, `src/copy-game.js` | All text, EN and DE. `copy-game.js` holds names the game itself uses (tool tiers, boss bars) |
| `src/data/` | Generated from the plugin sources by `forge/extract_site_data.py`: pets, items, districts. Do not edit by hand |
| `forge/` | `shots.py` (screenshots to the served widths), `chart/chart.py` (the sea chart), `extract_site_data.py` |
| `docs/PUBLIC_LORE_FOR_WEBSITE.md` | What may never appear on the public site. Read it before writing copy |

## The screenshots

Every picture on the home page and in the wiki's World page is a real screenshot: a vanilla 1.21.1 client with the server's own
resource pack, HUD off, no shaders, 1920 x 1080, in a private offline copy of the live world (the live servers are never touched).
The script that makes the copy, starts the client and walks the camera through a list of spots lives with the ops files
(`aetherion-ops/site-shots/`), because it knows hosts and paths. A spot is one line: server, name, time of day, position, yaw, pitch.

To add or swap a picture: take the shot, run `python3 forge/shots.py public/shots <shot.png>` (`HERO=1` adds the 1920 width), and
name it in `src/shots.js` with a short caption in both languages. A stop's first picture is its postcard.

The starter islands are rendered from the game's own building files (`AetherionGuilds/.../templates/starter_*.schem`) with the
Morningbell preview caster (`AetherionTutorial/tools/isle`, `render.py`) on a transparent background.

## Deploy

Build from a clean `main`, then copy `dist/` into the web root. Keep `launcher/` and the launcher `.exe` that live there: `dist/`
does not contain them, so copy, do not mirror-delete.

nginx needs `try_files $uri $uri/ /index.html;` so baked pages win and the account pages fall back to the app.
`/de/...` is the German site; `index.html` sends German browsers there before the first paint.

Three values stay out of this repo and go in `website/.env.production.local` at build time. The real values are in `aetherion-ops/docs/`:

| Variable | What |
|---|---|
| `VITE_VANILLA_JOIN` | The vanilla server's address. Without it the status API can send `join`; without either, the vanilla row stays hidden |
| `VITE_CLOUD_NODE` | The node id for cloud servers on the create page. Without it, the API's node list decides |
| `VITE_HOME_NODE` | The node id for the home server. Without it, the API's node list decides |
