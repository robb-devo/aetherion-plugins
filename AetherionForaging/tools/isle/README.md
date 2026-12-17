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
| `isle.py` | the driver: `python3 isle.py <abs out dir> [--window x1 z1 x2 z2] [--only a,b] [--bare] [--ground] [--sites]` (`--ground`: ground and water only; `--bare`: plus the ways; `--sites`: plus the places) |
| `check.py` | the checks (the main island's, plus pads, rivers, roads, the walk per gate): `python3 check.py <out dir> [--only name,..]`; every push green |
| `views.py` | pictures through the Morningbell caster: `top`, `iso`, `at`, `look`, `set <names>`, `plan` |
| `planview.py` | a quick 2-D plan picture from the fields (no blocks): `python3 planview.py <png> [scale] [--forests]` |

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

Output goes to the out dir you pass (keep it outside the repository): `dump/` (blocks), `isle.json` (marks, falls,
notes), `fields.npz` (the 2-D fields), `shots/`.
