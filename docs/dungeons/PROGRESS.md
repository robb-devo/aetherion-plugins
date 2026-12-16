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

## 2026-12-16 evening: the plugins, the bodies and the Sentinel

State of the branch after this entry (all pushed, nothing live, nothing ever run on a server):

| Part | Where | State |
|---|---|---|
| Run engine | `AetherionDungeons` (`run/`, `hub/`, `data/`, `ui/`; `config.yml`, `floors.yml`, `loot.yml`) | written new, old instances removed; 29 tests green |
| Gear, callings, bench | `AetherionItems/.../items/dungeon/` (`DungeonLadder`, `Callings`, `DeepStation`, ...) | written new, old gear removed; ladder and tooltip tests green |
| Contract | `AetherionCore` `DeepAccess`, `DungeonAccess` | arena marks and acts, callings, Tallies, shards |
| Monster bodies | bossforge `dungeon_f1.py`, `BODIES.md` | six monsters, the Sentinel, hook and chain; the run dresses monsters by `mob_<id>` |
| The Sentinel | `BossEngine/.../instance/deep/SentinelScript.java`, `bosses/dungeon_sentinel.yml` | the whole fight as a scripted boss; clips `chainsweep`, `rollcall`, `dooropen`; arena acts `bars_up`, `bars_down`, `roll_call`; prop `dgn_lock_bars` |
| Numbers | `BossCurve` (6,000, tier 2, strength 40), `BossDamage` (60), `DeepArena.PARTY_HEALTH` 0.67 | ladder report: Sentinel 3:27 alone / 2:36 for four against 4:00 / 3:00 |
| Sounds | `SOUNDS.md` | 78 ids to record, each with its stand-in from today's pack |
| Floors 2 and 3 | `floor2.py`, `floor3.py`, kits, props `dgn2_*`, `dgn3_*` | only the look: corridors, four rooms each; no monsters, no boss, no pool |

**The Sentinel's fight in one paragraph.** Lamps go out row by row, the far gate lifts, it walks out with only its
keyhole lit, the gate drops, the rows light. To half health: Key Slam (yellow "!", then a ring along the floor to
jump), Chain Sweep (red "!!", low through 200 degrees, jump or be out of reach), Lockdown (the floor's lines are
drawn, bars shoot up along them and stand five to seven seconds), Roll Call (it reads a player's name, Shackled
climb out of the floor grates). At half health it tears four cages out of the vault (shadows first; they stay as
cover), every second lamp row stays dark, a slam beside a pillar breaks the pillar, more cages follow. The end: it
kneels, the cell door in its chest swings open, the light behind the bars goes out, the armour falls apart, the
gate behind it lifts.

**Decisions taken here.** The Sentinel's body is `mob_f1_sentinel` (the boss bodies' code range is full). The
dungeon bosses keep the design's health and scale by +67 % per further player (not the surface's +35 %), which holds
both of the design's fight times. The prototype's boss file on a server is replaced on start (`file-version: 2`).
The old Overload Lance, the prototype's death and its `CombatTheatrics` cases are removed. A floor grate is never
left open (a hole nobody climbs out of): Roll Call opens one, lifts the called out and shuts it.

**Open, in the order they matter for a first test of Floor 1.**
1. Nothing was seen in a client: every size, light, timing and blow is a first guess to be walked.
2. Item art is missing (armour, weapons, sigils, icons of the new gear): pieces show as plain vanilla items with
   the right names and tooltips. List with codes: end of this file.
3. The Sentinel has no bar plate of its own yet (the engine's default gold frame shows).
4. Public repo: `AetherionDungeons/src/main/resources/config.yml` carried `target-server`, `return-server` and a
   server path in `shared-dir` before this work; they are unchanged and want a decision (CLAUDE.md: no server ids
   or paths in the repo).
5. Snow layers of Floor 2 melt next to lamps unless the run world cancels the fade; packed ice floors are slippery.
6. `docs/PROJECT_STATE.md` is not updated yet (it still describes the old dungeons).

**Missing art, by code** (ids in `CONTRACTS.md` section 3): armour icons helmet, chestplate, leggings, boots per
calling and rung: Bulwark iron 2711-2714 / 2791-2794 / 2831-2834, Shade leather 2721-2724 / 2881-2884 / 2841-2844,
Vanguard chainmail 2731-2734 / 2811-2814 / 2851-2854, Sanctuary gold 2741-2744 / 2821-2824 / 2861-2864, Spiritbind
leather 2751-2754 / 2831-2834 / 2871-2874; weapons maul IRON_AXE 2841, 2842, NETHERITE_AXE 2843; bow 2821-2823;
sword IRON_SWORD 2811, 2812, NETHERITE_SWORD 2813; staff BLAZE_ROD 2851-2853; wand BLAZE_ROD 2831-2833; Sentinel's
Key IRON_AXE 2844; Frostbound Glaive IRON_SWORD 2814; sigils PRISMARINE_SHARD 2951-2955; Tally 2961, Core shards
2962-2964.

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
