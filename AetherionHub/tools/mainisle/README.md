# mainisle: the mmo-r main island as a program

Everything on the new main island is written by this folder: the land, the towns, the wall, the Crypt, the props'
places, the config drafts, the stage for the swap. Nothing is drawn by hand, so the island can be changed and built
again. The brief is `docs/mainisland/HANDOFF.md`, the build log `docs/mainisland/PROGRESS.md`, the island as built
`docs/mainisland/DESIGN.md`, the handover to the live round `docs/mainisland/OPUS.md`.

Nothing here touches a server. `graft.py` is the one tool that would, and only when it is run on the host.

## What it needs

- Python 3 (written on 3.13), numpy, scipy, Pillow, PyYAML.
- The Morningbell toolkit in `AetherionTutorial/tools/isle/` (`anvil.py`, `nbt.py`, `world.py`, `render.py`, the
  compiled caster `cast`; `ISLE_TOOLKIT` points elsewhere if needed).
- For pictures only: a 1.21.1 client assets jar, `MC_CLIENT_JAR=<path>`.
- **The licensed packs** (`BUILDS.md`). They are not in the repository and never go there. Without them the island
  builds bare: no trees, no boulders, no ships.

| Variable | Default | What |
|---|---|---|
| `MAINISLE_ASSETS` | `/mnt/project-files/mainisland/builds` | the downloaded files; the ships are read from `ablage/` in it |
| `MAINISLE_TREES` | the unpacked tree bundle's `individual schematics` folder | exsilit's trees (`t*.schematic`) |
| `MAINISLE_ROCKS` | the unpacked boulder pack's `Stone` folder | Dannypan's boulders (`Grassy/`, `Plain/`) |
| `MAINISLE_CACHE` | `build/mainisle-cache` | converted builds, WorldEdit's `legacy.json` for old `.schematic` ids |

Unpack each archive into a folder of its own, away from any script (the files are other people's data), and point
the variables at them. `python3 assets.py sheet <png> <file or folder>` draws what a pack holds.

## Build, check, look

```
python3 isle.py <abs out dir>            # the whole island, about 6 minutes; always an absolute path
python3 check.py <out dir>               # 41 rules on what was built, about 1 minute; must end "0 red"
python3 places.py <abs out dir>          # the config drafts into out/config/; must end "0 bad"
python3 pathscan.py <out dir> --list 20  # the foot paths walked cell by cell (check.py's "paths" rules)
python3 propview.py <out dir> set <name> # a picture with the props in it (views.py: blocks only)
```

`isle.py --window x1 z1 x2 z2 [--only a,b] [--bare]` builds a part (the harbour is not window-safe: use `--only`).
The out dir then holds `dump/` (the blocks), `isle.json` (marks, lamps, notes), `fields.npz` (height, use codes,
tree wood, biome), `decor.json` (props, ropes and seats as AetherionCore's WorldDecor reads them), `props.json`.
`build/` is git-ignored.

## From the built island to the live world

```
python3 export.py <out dir>                                   # <out dir>/stage: region files, decor.json, manifest, graft tools
python3 rehearse.py fake <out dir> <work dir>                 # graft into a made-up world: 18 proofs
python3 rehearse.py real <out dir> <world folder> <work dir> [live Hub config.yml]
                                                              # graft into a copy of the surveyed world: 19 proofs, the pads' arcs
python3 worldtable.py <dir with world/region> <table> <out dir>          # top-down table of the grafted world ...
python3 ../../../AetherionItems/tools/gen_world_map.py <table>           # ... painted as the wall map
python3 ../../../AetherionItems/tools/gen_minimap.py --main <out dir>    # the six minimap sheets
python3 deep_patch.py <live yml> <out/config/*.patch.yml> [--dry]        # a deep patch into a live config
```

The stage holds the packs' blocks: keep it out of the repository (it lives in the project files, `mainisland/stage/`).
So does everything made from the survey of the live world (`surveyload.py`, the world table, pictures of the old
island): the bought map is not ours to publish.

## The modules

| File | Holds |
|---|---|
| `plan.py` | every coordinate: frame, coast, rivers, roads, districts, wall, gates, pads, spawn, the cut box, the isles' boxes |
| `land.py`, `fill.py` | the 2-D fields (height, water, roads, use codes) and the blocks made from them (rock, soil, falls, the underside) |
| `flora.py`, `rockwork.py` | trees and boulders from the packs, ground cover, great mushroom caps; built rock |
| `kit.py`, `town.py`, `ramparts.py` | the building kit, the town planner, walls and gatehouses |
| `capital.py`, `civic.py` | Lullvane and its special buildings |
| `harbour.py`, `ships.py`, `shore.py` | Anker Harbour, the ships, Gullrest and the Seawatch Light |
| `mine.py`, `farm.py`, `timber.py`, `leaps.py`, `bridges.py` | Southridge, Clucksworth, the timber yard, the four Leaps with their pads, the six bridges |
| `border.py`, `waste.py`, `crypt.py`, `lastgate.py`, `colosseum.py` | the Borderlands (wall, waste, Crypt, Last Gate, King's Causeway) and the Colosseum |
| `wilds.py` | the summit and the wild places |
| `secret.py` | the Hollow: a hidden way from a crack in the west rim to a small room that belongs nowhere (no sign, no light; its models are `AetherionItems/tools/secret_props.py`, cmd 9620..9649) |
| `streetlife.py`, `dress.py`, `props.py` | what stands before the houses; the last pass (water held, lamps seated); every lamp mark and note made a prop |
| `interiors.py` | the rooms inside furnished by each building's role (between `dress.py` and `props.py`) |
| `districts.py`, `isle.py` | the list of districts and the driver |
| `check.py`, `pathscan.py` | the rules as a program; the foot paths walked cell by cell |
| `places.py` | the config drafts and their proofs |
| `export.py`, `graft.py`, `rehearse.py` | stage, graft, rehearsal |
| `deep_patch.py` | a deep patch into a live YAML |
| `worldtable.py`, `surveyload.py` | the grafted world as a top-down table; the survey's loader |
| `views.py`, `propview.py`, `planview.py`, `assets.py`, `demo.py` | pictures, the packs' loader, the kit's test street |

The props themselves are made in `AetherionItems/tools/main_props.py` (181 models, cmd 8600..8780) and, the
furniture inside, `interior_props.py` (52 models, cmd 8800..8851), built by `gen_world_props.py`. That run rewrites
23 older textures byte-different but pixel-same: restore those before a commit, but not `world_map.png`, which is
the wall map and changes on purpose.

## Rules the island keeps (and `check.py` tests)

Stone, deepslate, ores and metal blocks are minable on mmo-r, so scenery is andesite, tuff, cobblestone and brick.
A log touching leaves is a fellable tree, so building timber never touches leaves and wooden fences, stairs, slabs,
trapdoors and signs keep a block off every tree. Furniture, lamps, stalls and signs are props, never blocks. Every
NPC has a stage with the talk UI's room, twelve blocks from the next. Roads are rideable. Foot paths climb in rows of
stairs straight across the way and lie level where they turn or meet a way. Water is held on every side.
`PROGRESS.md`, "Things a successor must know", has the rest.
