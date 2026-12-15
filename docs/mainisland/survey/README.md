# The main island survey: a copy of the live world for the cloud

The Fable run works in the cloud, which cannot reach the server. This kit brings it the live truth once, read-only:

    PC (Remote Control, one short run)            cloud (the Fable thread)
    pull.sh  --one ssh-->  remote.sh on server    fetch.sh  <-- refs/mainisland/survey-<UTC>
             encrypt with key.pub, push the ref             decrypt with the project's private key

- `remote.sh` runs on the server (started by `pull.sh`, never by hand): it tars mmo-r's `world` head
  (`level.dat`, `decor.json`, data packs), the region files r.-2..2 x r.-3..1 (the main island and every isle round
  it), the plugins' YAML/JSON up to depth 2 (no per-player files, keys and hooks blanked), and `info.txt`
  (view/simulation distance, all region files with sizes, the worlds in the folder, and whether mmo-d's `world` is a
  copy of mmo-r's). It changes nothing and may run while the servers are up.
- `pull.sh` runs on Robb's PC in the deploy clone: one ssh call, then AES-256 with a random key, the key sealed with
  `key.pub` (RSA-OAEP), split into 45 MB parts, pushed to `refs/mainisland/survey-<UTC>` (outside `refs/heads`:
  normal clones, the deploy clone and CI never download it). Opens no window, starts no game.
- `fetch.sh` runs in the cloud: newest survey ref, decrypt with `/mnt/project-files/mainisland/survey-key.pem` (the
  project's private folder; never commit it), unpack to `build/mainisland-survey/` (ignored by git).

**Never commit what comes out** (region files = the bought map, whose licence covers our server, not a public
repository; configs may hold private details). Own renders and derived tables may go in, as the wall map's survey
table did.

Rehearsed in the cloud on 2026-12-15 on a made-up server folder: per-player files left out, keys blanked, encrypt ->
decrypt round trip byte-identical. Not rehearsed: the real ssh call and the push from Robb's PC.

## The Remote Control brief (copy into `start_remote_control` instructions; Sonnet, effort high)

> Read-only survey for the main island. Opens NO window, starts NO game, changes nothing on any server. Run in Git
> Bash, ONE ssh call in total (inside pull.sh).
> 1. `cd ~/IdeaProjects/_deploy/aetherion-plugins && git fetch origin main && git checkout main && git pull --ff-only`
> 2. Look up in `aetherion-ops/docs` (OPUS_SESSION_BIBLE.md / LIVE_STATE) the server folder of mmo-r and of mmo-d
>    and the ssh alias. Do not print them in the chat.
> 3. `bash docs/mainisland/survey/pull.sh <mmo-r folder> <mmo-d folder>` (set `LV_SSH=<alias>` if it is not
>    `aetherion-hetzner`).
> 4. Report only the last line (`pushed: refs/mainisland/survey-...`) and the bundle line (bytes, region files,
>    config files). On an error: the error text, nothing else, no retries beyond the script's own.

## What the survey does not answer (measure or decide in the round)

| Question | How |
|---|---|
| Exact live capital spawn, harbour spawn, every camp | in the bundle: Hub `config.yml` `spawns.*.location` |
| Live pads and arcs | Hub `config.yml` `island-pads`; the arcs the server picked at its last start: `info.txt` (from its boot log, `pad <id>: arc N`) |
| Which pet habitats the island offers today, strict areas, nether-pet zones | `AetherionItems/pet-habitats.yml`, `AetherionItems/areas.yml` (type `borderlands`), `AetherionItems/animal-pens.yml` |
| What players may break or use on the main island (world protection) | `info.txt` lists the plugin jars; a `WorldGuard` folder in the bundle if it is installed |
| Test boss arenas in the main world | `AetherionGnomon/config.yml` `arena`, `SamuraiBoss` config |
| Where every NPC stands now | `AetherionQuests/npcs.yml`, `island-cast.yml`, `FancyNpcs/data/npcs.yml`, Hub `origin-cast.yml` |
| Every live YAML line that names a spot on the main island | `python AetherionMining/tools/isle/survey.py`'s `yaml_hits` over the bundle's `plugins/` with the main box |
| What else stands in the box (test arenas, old builds below the island, floating crumbs) | read the regions as pieces like `deploy/farmisle/farm/survey.py` (branch `claude/farmisle-deploy`) does |
| The Crypt: part of the map or a separate build? its extent | from the regions under the Sinkhole (Crypt zone y <= 22) |
| Is mmo-d's `world` a copy of mmo-r's (it has the Borderlands zone)? Does it get the new island too? | `info.txt` (hashes of three region files); then a decision in the live round |
| How the arrival film looks over the new town | only in a client, after the swap |
