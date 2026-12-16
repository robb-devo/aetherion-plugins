# Dungeon overhaul: progress log

Branch `claude/dungeons`. Nothing of this is live. Newest entry first. The plan: `DESIGN.md`.

## How to run the generator (cloud)

```
export MC_CLIENT_JAR=<a 1.21.1 client assets jar>        # blockstates, models, textures
export DUNGEON_CAST=<compiled AetherionTutorial/tools/isle/cast.c>   # gcc -O2 -o cast cast.c -lm
cd AetherionDungeons/tools/dungeon
python3 check.py floor1 [room ids]                       # every rule a room must keep; must end "0 failed"
python3 check.py hub
python3 run.py floor1 <seed> [out dir]                   # plan a whole run; with a folder: map, walk, seam views
python3 export.py floor1                                 # check, then write structures/floor1 (nbt, props, pool.yml)
python3 export.py hub                                    # the same for structures/hub
python3 views.py nbt <file.nbt> <out.png>                # any template, old ones too
```

- **check.py** tests a built room: closed hull, door mouths, every pad and mark reachable on foot and no place one
  cannot leave, pad counts per class, light on pads and on the walkable floor, the block audit (no vanilla lamps,
  containers, beds, fire), props (budget per class, a real model, not inside stone, a light block for every lamp).
- **run.py** follows the planner's rules: lobby, spine, Warden, boss, exit, branches on spare doors; a room with a
  `shrine` mark only as a branch and once at most; a room that names `enter` is entered by that door only. It
  prints the run and what it costs (props, placed blocks).
- **export.py** refuses to write when a room fails its check. The two folders it writes are generated: never edit
  them by hand.

Props: `python3 AetherionItems/tools/gen_world_props.py` (family `dungeon_props.py`, codes from 9000). Each run
rewrites 23 older textures byte-different but pixel-same: `git checkout -- AetherionItems/resourcepack/assets/
aetherion/textures/item/world/` before a commit, then add only the `dgn_*` files.

## 2026-12-16, Floor 1 and the hub reviewed as a whole

**What Floor 1 is now.** The Warden's Prison: 20 rooms and 4 corridor pieces, all new, 1232 props in the pool.
A run is the lobby, three spine rooms, the Warden's hall, the arena, the exit and two branch rooms.

| id | title | class | side | doors | pads | props | lamps | marks |
|---|---|---|---|---|---|---|---|---|
| f1_intake | The Intake | LOBBY | 31 | MAXX MAXZ | 0 | 48 | 16 | spawn, warden |
| f1_guard_post | Guard Post | SMALL | 25 | MINZ MAXX MAXZ | 10 | 41 | 9 |  |
| f1_oubliette | The Oubliette | SMALL | 25 | MINZ MAXZ MINX | 9 | 37 | 14 |  |
| f1_records | Records Vault | SMALL | 25 | MAXZ MINX | 10 | 55 | 22 | secret |
| f1_solitary | Solitary Row | SMALL | 25 | MINZ MAXX MINX | 10 | 49 | 16 | secret |
| f1_sump | The Sump | SMALL | 25 | MINZ MAXX | 10 | 34 | 15 |  |
| f1_unstruck | The Unstruck Name | SMALL | 25 | MAXX MAXZ | 8 | 40 | 18 | shrine |
| f1_cell_block | Cell Block D | MEDIUM | 31 | MINZ MAXX MAXZ MINX | 12 | 88 | 25 |  |
| f1_chain_forge | Chain Forge | MEDIUM | 31 | MAXX MAXZ MINX | 12 | 48 | 14 |  |
| f1_chapel | Turnkeys' Chapel | MEDIUM | 31 | MAXX MAXZ MINX | 11 | 41 | 16 | secret |
| f1_cistern | Drowned Cistern | MEDIUM | 31 | MINZ MAXX MAXZ MINX | 12 | 46 | 21 |  |
| f1_collapsed_wing | Collapsed Wing | MEDIUM | 31 | MINZ MAXZ | 13 | 50 | 17 |  |
| f1_mess_hall | Mess Hall | MEDIUM | 31 | MINZ MAXZ MINX | 12 | 64 | 19 |  |
| f1_question_room | The Question Room | MEDIUM | 31 | MINZ MAXZ MINX | 11 | 49 | 13 | secret |
| f1_execution_yard | Execution Yard | LARGE | 41 | MAXX MAXZ MINX | 15 | 86 | 27 | secret |
| f1_great_stair | The Great Stair | LARGE | 41 | MAXX MAXZ MINX | 14 | 92 | 42 |  |
| f1_panopticon | Panopticon | LARGE | 41 | MINZ MAXX MAXZ MINX | 13 | 118 | 40 |  |
| f1_turnkeys_hall | The Turnkey's Hall | WARDEN | 41 | MINZ MAXX MAXZ | 11 | 86 | 32 | key, warden |
| f1_counting_hall | The Counting Hall | BOSS | 51 | MINZ MAXZ | 0 | 115 | 59 | lane x14, grate x8, pillar x6, cage x9, cage_end x9, lamp_row x7, gate, gate_box, boss, boss_from |
| f1_strongroom | The Strongroom | EXIT | 25 | MINZ | 0 | 31 | 16 | reliquary x5, exit |
| f1_cor_chains | Chain Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 6 | 1 |  |
| f1_cor_drain | Drain Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 2 | 1 |  |
| f1_cor_fallen | Broken Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 3 | 1 |  |
| f1_cor_vault | Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 3 | 1 |  |

**Changed in this pass.**
- The Counting Hall (arena) has its idea: the count itself cut into both end walls in sheaves of strokes a man
  high (the last one over the gate has two strokes), the rostrum over the entrance with the lectern on its rail,
  lamps on the end walls that stay lit when the seven rows go dark. All marks as before. The inner gate's prop row
  carries `role: arena_gate`. New pool key `enter: "MINZ"`: the arena is entered under the rostrum only; its other
  door lies behind the gate and leads to the exit.
- Solitary Row: a slot as high as it is long, a second tier of shut cells on a ledge, three lamps down the middle.
- The Strongroom: wider, coffers behind grilles, a stone in the dais for each reliquary (same five marks, new
  coordinates), braziers round the dais.
- Guard Post: the jammed gate is the `dgn_portcullis` prop (duck under it), ribs in the guardroom.
- The Great Stair: 42 lamps instead of 50. Panopticon: the beacon at scale 1, a lamp between every pair of lower
  cells. The Question Room: rolls and cloth on the wall behind the clerks. Collapsed Wing: rib stumps and tilted
  floor slabs on the hill. The Sump: only a new hero view.
- The Undercroft: the four bays have a dark foot, a course and a rib; the Reliquary Bench stands under a hood
  between two cheeks, with a second casket; the stair hall has ribs, the Deepgate's cloth and a chandelier.
  134 props, 54 lamps.
- Rooms that stayed as they were: The Intake, The Oubliette, Records Vault, The Unstruck Name, Cell Block D,
  Chain Forge, Turnkeys' Chapel, Drowned Cistern, Mess Hall, Execution Yard, The Turnkey's Hall, the corridors.

**Shared kit.** `core.on_wall` now sets a scaled wall prop OUT from the wall by (scale - 1) / 2 (it pushed it in);
the rooms' own `big_wall` / `wall_prop` helpers are gone. `Room.roof` and `pendant` start on a raised floor.
`kit.bars(only_air=True)` / `kit.bars_air` fill an opening and leave the arch's stone. New: `Room.wall_cell`,
`Room.ground`, `Room.enter`. Cut-away views take the roofs off low cells (`views.unroof`).

**Whole runs** (`run.py`, three seeds drawn; of 40 seeds every one plans; props 521 to 636 of about 900, placed
blocks 33 000 to 45 000; the shrine room came up in 11 of 40, always as a branch):

| seed | rooms in order | branches | props | blocks |
|---|---|---|---|---|
| 7 | Intake, Turnkeys' Chapel, Chain Forge, Mess Hall, Turnkey's Hall, Counting Hall, Strongroom | Guard Post, Solitary Row | 547 | 33 387 |
| 12 | Intake, Drowned Cistern, Cell Block D, Collapsed Wing, Turnkey's Hall, Counting Hall, Strongroom | Records Vault, The Unstruck Name | 604 | 37 341 |
| 21 | Intake, The Question Room, The Great Stair, Chain Forge, Turnkey's Hall, Counting Hall, Strongroom | The Unstruck Name, Records Vault | 589 | 38 773 |

Corridors join the rooms' door mouths without a seam; unused mouths are walled and get the shut door; props turn
with their rooms (seen in the walk views of turned rooms).

**Still weak.** Collapsed Wing still reads as a hill of rubble more than as a fallen floor. Drowned Cistern's sunk
corner is easy to miss. The walls of the whole floor are one tuff brick colour; the rooms differ by shape and
props, not by colour. Corridors are plain. The Great Stair's flight up is not what one sees first.

**Only built, never seen in a client: everything.** The pictures are the ray caster's; light, prop sizes, the
feel of a room at eye height and every fight are unproven until Robb walks it.

## 2026-12-16, step 0 and 1: analysis, kit, masterplan

- `ANALYSIS.md`: the 23 old Floor 1 rooms drawn and judged; the run as it is today.
- `DESIGN.md`: the masterplan (fiction, ladder, callings, run, rooms, monsters, bosses, loot, hub, code, order).
- Generator `AetherionDungeons/tools/dungeon/`: `core.py` (Room: carve, line, props, lamps, pads, marks, structure
  NBT, pool row), `kit.py` (volumes, set pieces, the Floor 1 theme), `views.py` (door views, cut-aways, plans; bars
  drawn as bars, props lit by their cell), `floor1.py` (first room: Cell Block D).
- Props: `AetherionItems/tools/dungeon_props.py`, 28 models (cmd 9000-9027): cage lamps (hanging, bracket), brazier,
  candles, bunks, table, bench, stool, bucket, straw, shackles, chains, hanging cage, rack, key board, winch,
  stocks, skeleton, bones, crates, casks, sacks, barricade, desk, notice, door, portcullis.
- `AetherionTutorial/tools/isle/cast.c` and `blocktex.py` are the main island branch's versions (depth picture for
  props), taken over unchanged so both branches merge without a conflict.
- Only built, never seen in a client: everything.
