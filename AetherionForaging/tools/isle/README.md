# The Foraging Isle generator

Builds the new Foraging Isle (the Old Heart) in mmo-r's `world`, box x 500..1070, z -520..20, the way the main island
is built (`AetherionHub/tools/mainisle/`, whose modules it imports). Design: `docs/foraging/DESIGN.md`; progress and
how to resume: `docs/foraging/PROGRESS.md`.

## Files

| File | What |
|---|---|
| `plan.py` | every coordinate and number: frame, outline, terraces, forests, gates, water, roads, cast, updrafts |
| `land.py` | the 2-D fields: outline, terraces (profiles round the Heart), mountainsides, spine, gorge, cleft, water, the forest map, graded roads (`fix_path()` sets the import order) |
| `fill.py` | the ground as blocks: rock per forest in strata, underside, cover, roads, slabs, steps, falls, biomes |
| `ways.py` | the built ways: landing stage and return pad, the four gates (Ranger's Gate, Let-Down Bridge, Ember Lift, Root Arch), the bridges, Brinefall's boardwalks, rails along drops |
| `sites.py` | the places on their levelled plots (17, table in `DESIGN.md` section 10) and the six NPC stages; furniture as notes, lamps as marks, `fits()` keeps decks off slopes and ways |
| `forests.py` | step 4: the forests in strand order: keep-out, floors, rocks, fallen trunks, great mushrooms, planting (whole trees or none), head room, crowns settled and capped, `hold_gates` (no crown climb round a gate), bamboo, bushes, plants, fell lanes and counts (`marks.trees`, `marks.forests`) |
| `gen.py` | own trees per wood (jungle, acacia, cherry, mangrove, dark oak, oak, birch; plain and Titan) as `flora.Shape`s, each tested against the fell; `settled()` trims a pack tree to the fell's reach |
| `heart.py` | the Old Heart on the summit: bole, buttress fins, great roots, underside strands, limbs, crown; no leaf beside its wood (never fellable); marks `heart`, `no_fell` |
| `fell.py` | the plugin's fell (`ForagingListener`): logs one hit takes, low hits that split a tree, the canopy walk with its cap; used by `forests.py` and `check.py` |
| `isle.py` | the driver: `python3 isle.py <abs out dir> [--window x1 z1 x2 z2] [--only a,b] [--bare] [--ground] [--sites]` (`--ground`: ground and water only; `--bare`: plus the ways; `--sites`: plus the places; none: plus the forests) |
| `decorate.py` | step 5: every lamp mark and note becomes its prop: the main island's placer (`mainisle/props.py`, its rules and report) with the isle's family from `AetherionItems/tools/forage_props.py` (firefly lamps, split-log bench, name boards, signpost boards, camp pieces) and the isle's own cases (gate and bridge names, T-post names, drying rack, shrine bell, root seal, fire pit); `sites.dress` runs Fable's dress passes first; writes `decor.json` (the server's) and `props.json` |
| `wayside.py` | step 5c: notes for what the roads show between the places: the forests' names where the climb's road first enters each (and the Old Heart's), signposts at the forks (arms along the roads), the foresters' traces every 26-36 blocks of forest road (optional: dropped where a rule breaks) |
| `check.py` | the checks (the main island's, plus pads, rivers, roads, the walk per gate on the ground and over the crowns, the fell per tree and per forest): `python3 check.py <out dir> [--only name,..]`; every push green |
| `views.py` | pictures through the Morningbell caster: `top`, `iso`, `at`, `look`, `set <names>`, `plan` |
| `planview.py` | a quick 2-D plan picture from the fields (no blocks): `python3 planview.py <png> [scale] [--forests]` |
| `places.py` | step 6: the server config drafts into `out/config/` and their proofs (every anchor stands on a floor, the updraft rides are clear, the district grid names every cast spot): `forage-isle.yml` (whole file), `foraging-config.patch.yml`, `hub-config.patch.yml`, `quests-npcs.patch.yml`, `items-pet-habitats.patch.yml`, `forage-districts.bin` (the plugin's grove grid) + `.png`, `places.md`, `places.png`; must end "0 bad" |
| `export.py` | the stage: region files of the isle's cut box from the world's floor up, `decor.json`, manifest (`"isle": "forage"`, the kept strips), the main island's `graft.py` |
| `rehearse.py` | the graft rehearsals: `fake` (a made-up world with every case, 18 proofs), `real` (a copy of the surveyed world with the new main island grafted first, then this isle; both pad arcs measured), `views` (pictures of the grafted world) |

## Imports

`land.fix_path()` puts this folder first, then `AetherionHub/tools/mainisle/`, then the Morningbell toolkit
(`AetherionTutorial/tools/isle/`): `plan`, `land`, `fill`, `isle`, `views` are this folder's; `flora`, `kit`,
`bridges`, `rockwork`, `dress`, `props` the main island's; `world`, `build`, `noise`, `render` the toolkit's. The
main island's own `views.py` / `check.py` are loaded under other names with importlib.

## Needs (cloud)

- Python 3 with numpy, scipy, pyyaml, Pillow.
- `MC_CLIENT_JAR`: a 1.21.1 client jar for the block colours (InventivetalentDev minecraft-assets 1.21.1).
- The caster: `gcc -O2 -fopenmp -o cast cast.c -lm` in `AetherionTutorial/tools/isle/`.
- The licensed packs (never in this repository; copies in `/mnt/project-files/mainisland/builds/`):
  `MAINISLE_TREES` = exsilit's `individual schematics` folder, `MAINISLE_ROCKS` = Dannypan's `Stone` folder,
  `MAINISLE_CACHE` = a scratch folder for the parsed packs.

## Stage and rehearsal

```
python3 isle.py <abs out dir>                                    # full build (~6 min)
python3 check.py <abs out dir>                                   # must end all green
python3 places.py <abs out dir>                                  # out/config/; must end "0 bad"
python3 export.py <abs out dir>                                  # <out dir>/stage
python3 rehearse.py fake <out dir> <work dir>                    # 18 proofs
python3 rehearse.py real <out dir> <survey world> <work dir> [main island stage .tar.gz]
python3 rehearse.py views <work dir> <png dir>
```

The stage and the rehearsal folders hold the licensed trees and boulders: they stay in `/mnt/project-files/foraging/`
and scratch folders, never in this repository. `graft.py` (the main island's) takes this stage by the same rules
(dry run by default, `--apply` with a backup, `--rollback`).

Output goes to the out dir you pass (keep it outside the repository): `dump/` (blocks), `isle.json` (marks, falls,
notes), `fields.npz` (the 2-D fields), `shots/`.
