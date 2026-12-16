# Dungeons: our own hub and our own floors, built by Fable

State 2026-12-16 (cloud session, Opus, read-only scan of `main` 91a44ad; nothing built, nothing live). This is the
work order for **one Fable thread** that starts only when Robb says so (after the main-island run; the order between
this run and the Foraging Isle run is Robb's call, both handoffs are independent). Opus wires the Java and runs the
live round afterwards; nothing goes live in the Fable run.

Robb's words (2026-12-16 10:52 CET, the ask behind this file): a small **Dungeon Hub**, "da ist ja jetzt nur so eine
kleine fliegende Insel, die null passt. Also da einfach auch ein kleines Dungeon Hub. Das kann ... eine kleine
fliegende Insel sein, ein kleiner Keller oder whatever." And "dass wir alle Dungeons als unsere eigenen Dungeons
nutzen ... für Floor 1 hatten wir diese ganzen Räume, die sich unterschiedlich zusammenwürfeln. Also dann soll Fable
auch quasi diese Räume nochmal überarbeiten und krass machen, weil das war ja mit Opus. Dann soll er quasi auch von
Floor 2 und 3 die Räume machen." The quality bar is the new main island Fable is building now (branch
`claude/mainisland`). His standing rules for every Fable build (2026-12-16 01:18 CET): furniture and objects (tables,
benches ...) are **never** built from blocks, always props; work a lot and cleanly with props, but not so many that
the server or the clients lag (combine small pieces into one prop, moderate cube and texture size, almost all static).

Read in this order: this file; `TODAY.md` (what exists, the contracts, what today's rooms break); `RESEARCH.md`
(references, scale, licences). Then the pipelines this run reuses: `docs/mainisland/PROGRESS.md` and
`AetherionHub/tools/mainisle/` on `claude/mainisland` (or `main` once merged: the kit, the Deepgate, the look),
`AetherionTutorial/tools/isle/` (`nbt.py`, `world.py`, `anvil.py`, `render.py`, the caster), `AetherionMining/tools/isle/README.md`
(own isle, kit, swap), `AetherionItems/tools/gen_world_props.py` (props), `BossEngine/tools/bossforge/` (models).
`docs/UI_SYSTEM.md` is law for anything on screen.

## 0. Decisions

Answered by Robb:

| # | Decision | Answer |
|---|---|---|
| A1 | Scope | a small Dungeon Hub; Floor 1's shuffled rooms reworked and made "krass"; the rooms of Floor 2 and Floor 3 made new |
| A2 | Whose maps | **all dungeons our own**: no bought or downloaded floor maps any more |
| A3 | Hub form | small; "a small floating isle, a small cellar or whatever" (D1 picks one) |
| A4 | Standard | the new main island; Robb's main-island words apply: "wie geleckt", a professional build team's level |
| A5 | Furniture | always props, never blocks (tables, benches, bunks, shelves, racks, crates ...) |
| A6 | Prop amount | many and clean, but no lag: small pieces combined into one prop, moderate cubes and textures, almost all static |
| A7 | Start | prep now; Fable starts only on Robb's word |

Open (the run takes the recommendation for every point Robb has not answered and **says in its report which**):

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D1 | **Hub: form and place** | a) **an undercroft at the foot of the Deepgate**: the main island's Scholars' Hall already has the Deepgate (stairs down into the dark behind a grille, Rook in front); you walk down on mmo-r and arrive on mmo-d at the bottom of the same stairs, in a vaulted hall under the capital; b) a small floating isle in the sky; c) keep today's isle and polish it | **a)**. Robb named a cellar as an option, the main island already sends players *down* there, and the hop to mmo-d then feels like walking on, not like a teleport. An enclosed hall needs no sky, no underside and few chunks |
| D2 | **Hub: what is in it** | a) small and clear: arrival stairs (and the way back up = the return), the Dungeon Keeper and the Dungeon Scribe with real stages, **three floor doors** (one per floor, each in its floor's look, room for a party of four in front), a gathering place with benches; marked but empty: a records wall (later leaderboards) and an alcove for Robb's parked "second anvil" for Dungeon Cores; b) a bigger hub with shops and more NPCs | **a)**. Robb said "klein". The three doors make the floors visible before the menu; the leader still starts from the Keeper's menu (no Java change needed for the doors to be useful) |
| D3 | **Floor themes** | a) keep the three identities and names: Floor 1 **the Warden's Prison**, Floor 2 **Frostbound** (a frozen fortress or glacier halls), Floor 3 **the Throne of Ashes** (ash, ember and void); each made our own and much stronger; b) new themes | **a)**. Names, bosses, loot (Cores I/II/III, relics), menus and the story bible already use them; the gain is in the rooms |
| D4 | **Floor 1 rework** | a) a **new generator** and all rooms built new; today's 23 titles and ideas (Panopticon, Drowned Cistern, Listening Hall ...) are a list to keep, merge or drop; b) clean up the 23 NBTs (swap beds, lamps, sculk and block furniture for props) | **a)**. The generator that made them (`gen2/build2.py`) is lost (not in the repo, not on the PC), the rooms break the rules everywhere (`TODAY.md` section 2) and Robb wants them "krass": editing old NBTs by hand would stay at the old level |
| D5 | **Floor 2 and 3 structure** | a) **room floors like Floor 1**: own pool per floor, shuffled per run, gates, branches, a boss arena of their own; the downloaded Endless XL schematic and the Ashes world retire; b) one hand-made map per floor with today's "kill 75 %, then the gate" flow | **a)**. That is what Robb asked for ("von Floor 2 und 3 die Räume machen"); one system for three floors is also less code to keep |
| D6 | **Sizes and run length** | a) keep the classes 25 / 31 / 41 / 51; boss arenas sized for the boss's leash and body: Floor 1 ~45-51 (Sentinel, leash 28), Floor 2 ~65-71 (Frostbound, leash 38, 5.4 tall), Floor 3 ~91-101 and open to the sky (Aetherion flies, leash 54); rooms per run 7 / 8 / 9 (tunable); pools of at least ~2.5x the rooms per run (about 18-20 per floor) so runs feel different; b) other numbers | **a)**. Proven sizes, the planner keeps working; the floors grow like Hypixel's (RESEARCH section 1). Fable may propose a new class (for example 61 for set pieces) in the masterplan if a room needs it |
| D7 | **Corridors, doors, gates** | a) Fable designs the joints too: a corridor kit per floor (one fixed gap per floor, for example 9, so a few straight corridor pieces fit every link; a variant or two with a small scene), door frames for the 5 x 4 mouths, a closed-door look for unused sides, and a **gate prop per floor** (portcullis, ice wall, ember veil) that Opus animates instead of the red/lime glass; b) keep the plain runtime corridors and glass gates | **a)**. The corridors are half of what a player sees between fights; plain boxes with light blocks and stained glass would undo the rooms |
| D8 | **Room mechanics** | a) the look and today's mechanics (pads, waves on unlock, caches, mini-boss rooms, side branches); Fable marks spots for later mechanics (trap, puzzle, secret, shrine) in the pool files and writes a short list of mechanic ideas per floor for Robb; b) Fable designs two or three new mechanics per floor in detail now (puzzle or trap rooms) and Opus builds them in the same round | **a)**. This run is about the build; mechanics are Java, better decided after Robb has seen the floors. Each floor still gets distinct room roles from what exists (mini-boss chambers, a side room that pays) |
| D9 | **Bosses and monsters** | a) not in this run: the arenas are built for today's bosses; own bodies for the dungeon trash (bossforge `monsters.py`, like the 15 bodies of the monsterforge round) and for the Sentinel and the Frostbound (today a husk and a snow golem with a pumpkin) come in a later Fable boss run; b) in this run, after all three floors, if budget is left | **a)**, with b) as the first use of leftover budget. Note for Robb: Floor 3's boss is the same `dungeon_aetherion` as the Exile finale; whether that stays is a later question (the open arena fits both a flyer and a big ground boss) |
| D10 | **mmo-d's world** | a) the hub is a **new world** that replaces mmo-d's `world` whole (the old one backed up, then gone: no old capital copy, no Borderlands zone, no nether portal); b) graft the hub into today's world | **a)**. Robb's rule "no old trash"; mmo-d hosts dungeons only, so nothing else lives in that world |
| D11 | **Where and how it runs** | a) a cloud thread, Fable, effort **xhigh** like the main island, no budget cap unless Robb sets one; order hub -> Floor 1 -> Floor 2 -> Floor 3, each complete and pushed, `PROGRESS.md` current, so the run can stop anywhere and Opus or a later Fable run continues; b) other | **a)**. Nothing on Robb's PC: everything here is generated and previewed in the cloud; no survey needed (the hub and the floors are new) |

## 1. The task in one paragraph

Design and generate Lullvane's dungeons as our own: a small Dungeon Hub on mmo-d (D1, D2) and three floors of
hand-crafted rooms that the existing planner shuffles into a new run every time: Floor 1 the Warden's Prison built
new, Floor 2 Frostbound and Floor 3 the Throne of Ashes as new room floors replacing the downloaded maps. Every room
is a set piece that reads from its door, plays well for a party of four, works in all four rotations and tells what
happened there; joints (corridors, doors, gates) are designed too; lamps and furniture are our props. Output: a
generator with previews, room NBTs and pool files in a format the plugin can read (section 2c), the hub as a world
with its marks, the prop family, config drafts, and `OPUS.md` for the Java and the live round. Not live.

## 2. What has to come out

### 2a. The hub (D1, D2)

| Must | Notes |
|---|---|
| **Arrival** | the party arrives at the foot of stairs that match the Deepgate's (materials and width from `civic.py` `library()` on `claude/mainisland`), looking into the hall; mark `arrival` (x, y, z, yaw) |
| **The way back** | walking back up the stairs (a trigger box near the top under a grille) is the return to mmo-r; mark `return_box`. No nether portal, no vanilla portal blocks |
| **Dungeon Keeper** | a stage (section 2d) where the leader opens the floor menu; a desk, ledger or map table as props; mark `stage keeper` |
| **Dungeon Scribe** | a stage at a reading desk with the floors' charts (props), 12 blocks or more from the Keeper; mark `stage scribe` |
| **Three floor doors** | one monumental doorway per floor in that floor's look (prison iron and stone, frost, ember and ash), with room for four players in front; the doors stay shut for now (props, so Opus can open one when its floor starts later); marks `door_f1..f3` |
| **Gathering** | benches (props) and space for a few parties; readable at a glance where to go |
| **Marked, empty** | `records_wall` (later leaderboards) and `core_alcove` (Robb's parked second-anvil idea for Dungeon Cores); nothing built that suggests a function that does not exist |
| Size | small: about 64 x 64 inside, one or two levels, enclosed (no sky needed), every corner with a reason; props about 300 at most |

### 2b. The floors (D3-D8)

| | Floor 1 · The Warden's Prison | Floor 2 · Frostbound | Floor 3 · The Throne of Ashes |
|---|---|---|---|
| Who | early to mid gear, the entry floor | late (account 75+, T4 gear), "a wall for mid gear" | end (T5, boss sets) |
| Identity (D3) | a prison of the old crown: cell blocks, yards, the warden's machinery, chains, damp | a fortress the frost took: ice in the masonry, frozen halls, cold light, snow drifting through cracks | ash and ember under a void sky: a burnt court, slag, obsidian and gold, a throne |
| Pool (D6) | about 18-20 rooms: 1 lobby, ~8 small, ~5 medium, ~3-4 large, ~2 huge, 1 boss | about 18 | about 18 |
| Run | 7 rooms, 2 branches (today) | 8 rooms, 2 branches | 9 rooms, 3 branches |
| Boss arena | the Warden's Throne, ~45-51, Sentinel (leash 28) | ~65-71, Frostbound (leash 38, 5.4 tall) | ~91-101, open above, Aetherion (flies, leash 54) |
| Mobs today | walker (zombie), archer (skeleton), brute (husk), Chamber Warden (wither skeleton x 1.45) | same, archers are strays | walkers are endermen; elites Chainwarden and Cinder Herald |

Each floor gets: its palette and light colour, its corridor kit and gate prop (D7), its lobby with the Gate Warden's
stage, rooms with roles (ordinary fights of three sizes, mini-boss chambers, side rooms that pay for the detour,
marked spots for later mechanics, D8), and a boss arena with a clear entrance and the exit behind it.

### 2c. The room contract (what the plugin can read; Opus extends the reader, section 5)

- **Template** = one vanilla structure NBT (`size`, `palette`, `blocks`, `entities: []`), **square**, floor at local
  y 0, x east, z south. Templates larger than 51 may be split into tiles the plugin pastes one per tick (say so in
  the pool entry: `tiles`), so a pre-build never holds the server long (one template per tick today).
- **Door mouths**: centre of a side, **5 wide x 4 high** above the floor (keep it, or change it for a whole floor and
  say so); the mouth's cells free of everything. An unused side is filled by the plugin with the floor's wall
  material up to 6 high (`sealGaps`), so every door frame must also look right **closed**: design that look and
  name the fill block per floor (`seal:` in the pool).
- **Rotation**: the planner turns rooms in quarter turns; every room must look right in all four (check renders).
- **Pads** (mob spawns): on walkable floor with at least 3 blocks of headroom, never inside props or barriers, at
  least ~6 blocks from every door mouth, spread over the room; [x, z] or [x, z, dy] for decks and balconies. Small
  ~8-10, medium ~10-12, large ~12-15, huge ~14-18.
- **Loot anchor**: a free floor cell for the Reliquary (about 3 x 3 clear, a little stage for it is welcome).
- **Lobby**: `spawn` (party spawn) and `warden` (the Gate Warden's stage: x, z, yaw) instead of today's hard-coded
  "centre, 2 east". **Boss**: `boss` (spawn spot; today the centre) and the side of the `exit`.
- **Props**: per template a list in template-local coordinates, WorldDecor's fields (`cmd`, `x`, `y`, `z`, `yaw`,
  `scale`, `lift`), in a file beside the NBT (`<id>.props.json`). Light and collision are real blocks in the NBT
  (a light block in every lamp, barriers where a prop must block). The plugin turns them with the room.
- **Marks** for later mechanics (D8): named spots or boxes (`trap`, `puzzle`, `secret`, `shrine` ...).
- **Pool file** per floor, `structures/floor<N>/pool.yml`, **version 3** = today's fields (`TODAY.md` section 2) plus
  `floor`, `seal`, `corridor` (the floor's corridor pieces and the fixed gap), `gate` (the prop's cmd and how it
  opens), and per template `spawn`/`warden` (lobby), `boss`/`exit` (boss), `props`, `tiles`, `marks`. Write the
  format down in the generator's README; Opus implements the reader to match.

### 2d. The details that make it look like a professional build

From `docs/mainisland/HANDOFF.md` section 2b, made for dungeons; `check.py` checks what can be checked.

- **Readable fights.** A room reads from its door; cover and height to play with; nothing that traps a player or a
  mob by accident (holes a mob falls into and never comes out, ledges nobody can reach to finish a room: a room is
  only cleared when every mob is dead). Every pad reachable on foot from every door mouth.
- **Storytelling** in every room and corridor: what happened here (a breakout, a flood, a feast left standing, the
  frost taking a guard at his post), told with props and composition, not scattered noise.
- **Furniture and lamps are props** (A5): bunks, tables, benches, shelves, racks, chains, cages, braziers, chandeliers,
  ice lanterns, ember bowls. No vanilla light blocks as light (lanterns, torches, candles, sea lanterns, shroomlight,
  froglights, glowstone): our lamp props with a light block inside; nothing glows through walls.
- **Nothing out of place**: no beds (respawn points), no vanilla containers or work blocks as scenery (barrels,
  furnaces, anvils, grindstones, cauldrons, lecterns: their props instead), no sculk sensors or shriekers (they act),
  no fire, campfires, lava or magma that burn or hurt by accident, no flowing water that pushes a fight around unless
  it is the room's idea and checked, no unsupported sand or gravel, no spawners. The block audit lists every block id
  with its count and fails on anything not allowed.
- **NPC stages** (hub, lobbies): our talk UI needs about 7 wide by 4 high of open air on the player's side, 3-5
  blocks of free floor in front and a ceiling at least 4 above the NPC's feet; twelve blocks between talking NPCs.
- **Prop budget** (A6), counted per room and per run: small about 60, medium 90, large 130, huge and boss 180, a whole
  run about 900 with corridors; the hub about 300. Several runs and two pre-built worlds can stand on mmo-d at once.
  Say the numbers in the report.
- **English** for every name a player sees (room titles, door plates).

## 3. The pipeline

- **Where**: the generator in `AetherionDungeons/tools/dungeon/` with its own README (like the isles'): a kit
  (walls, piers, vaults, arches, stairs, galleries, cells, ice and ash variants), one module per floor and one for the
  hub, a structure-NBT writer (`AetherionTutorial/tools/isle/nbt.py` writes and reads NBT), the pool writer,
  `check.py`, `views.py`. The prop family in `AetherionItems/tools/` (a `dungeon_props.py` beside `farm_props.py`,
  registered in `gen_world_props.py`), codes **9000-9399** (main ends at 8567; the main island takes 8600+, the
  Foraging handoff 9400-9599; check `AetherionItems/tools/gui_icons.json` on `main` and open branches first).
- **The hub** is a world: region files written with the Morningbell toolkit (`world.py`, `anvil.py`), its
  `decor.json`, and `hub.json` with the marks (2a). The live swap of mmo-d's world is the Opus round (D10).
- **Previews in the cloud**: the Morningbell caster (`gcc -O2 -fopenmp -o cast cast.c -lm`) and a 1.21.1 client
  assets jar (`MC_CLIENT_JAR`; `docs/mainisland/HANDOFF.md` section 3 says how to build it from GitHub's
  InventivetalentDev/minecraft-assets). Per room: a view through each door, an iso view in all four rotations, a top
  view with pads, loot and marks drawn in. Per floor: **a whole sample run**, stitched with a Python copy of the
  planner (`FloorOnePool.planWith` is deterministic and has no Bukkit calls), from above and walked through.
- **Status pictures** to `/mnt/project-files/dungeons/status/` and into the thread.

## 4. The run, step by step

Push after every step to branch `claude/dungeons` (from `origin/main`); every step leaves something usable and is
finished before the next begins. Keep `docs/dungeons/PROGRESS.md` current after every push (done, next, how to resume,
open problems). Post a short note with pictures in the thread after steps 1, 3 and each floor, and in between when
there is something to see. Helper agents are allowed where they raise quality; one mind keeps the masterplan.

0. **Research**: read `TODAY.md`, render today's 23 Floor 1 rooms and note what works (`docs/dungeons/ANALYSIS.md`);
   study the main island's look on its branch; references of your own (`RESEARCH.md` is a start), a short build list
   for Robb if public builds would help (RESEARCH section 4).
1. **Masterplan** (`docs/dungeons/DESIGN.md`, rough pictures, then straight on): the decisions taken; the hub's plan;
   per floor the identity (palette, materials, light colour, sound mood, vertical language), the room list with role,
   class and door set, the boss arena, the corridor kit and gate; the pool format v3 (2c); the prop family and its
   budget; mechanic marks and ideas (D8).
2. **The kit and the checks**: NBT writer, kit, `check.py` (block audit, door mouths open and 5 x 4, closed-door look,
   pads with headroom and reach, loot anchor free, stages free, prop budget, all four rotations), `views.py`, the run
   stitcher.
3. **The hub**, complete: world, props, marks, check green, previews.
4. **Floor 1**, complete: every room, lobby, boss arena, corridors and gate, pool v3, three sample runs rendered.
5. **Floor 2**, complete, the same way.
6. **Floor 3**, complete, the same way.
7. **Props**: the family finished, the served pack COPY check (rule 16), budgets measured.
7b. **Detail pass** over the hub and all three floors: every room in all rotations, every joint, light at night under
   the shader's look, repeated patterns, stray blocks.
8. **Config and report**: `AetherionDungeons/tools/dungeon/out/` (pool files, NBTs, props lists, hub world and
   `hub.json`, the Dungeons config draft: arrival, return box, Keeper and Scribe spots, menu text proposals); a section
   in `docs/PROJECT_STATE.md`; `docs/dungeons/OPUS.md` = the list for the Opus round (section 5) with file names. List
   what is only built and never seen in a client.

Then, with budget left: D9 b) (monster bodies for the dungeon trash first, then the Sentinel and the Frostbound), or
critical passes on the weakest rooms. Stop when the dungeons are as good as the main island.

## 5. Left for Opus (after this run)

The reader for pool v3 on all three floors (generalise `FloorOnePool` per floor, planner settings per floor, the fixed
corridor gap), warm pools for Floors 2 and 3 like Floor 1's, room props through WorldDecor (rotated with the room),
corridor pieces and the gate prop with its animation instead of the glass, lobby and boss spots from the pool, tiles
for big templates; the hub world swap on mmo-d (backup, new world, Keeper and Scribe on their stages, arrival and the
return box), the mmo-r gate moved onto the Deepgate (after the main island is live); retire the Endless XL schematic,
the Ashes world, the Lerfing pack, the legacy builders and `DungeonHubService`'s portal and clutter code; the menu
texts; the chat lines and other rule breaks listed in `TODAY.md` section 6; bench runs on all three floors
(`/dungeon bench`, `run-metrics.csv`), then the live round.

## 6. How to check without a server

`check.py`, renders in the game's light, sample runs stitched from the real planner logic, NBT files read back,
`gen_world_props.py`'s own checks, `mvn -pl AetherionDungeons -am package` if any Java is touched (CI `compile.yml`
runs on every push). What only a client or the server can show (mobs on pads, props in a pasted and turned room,
gates, a real run): say "only built" in the report.

## 7. Robb's hard rules (every one has been broken before)

1. **No vanilla villagers.** Every NPC is a FancyNpcs person with its own painted skin.
2. **No vanilla title/subtitle text**, nothing in **chat** (NPC talk, run status, discoveries).
3. **English by default**, German only for a player who chose it (never by client locale). Room and place names English.
4. **No vanilla particles.** Effects are display entities (Core `Vfx`, `DisplayVfx`, `LightPillar`).
5. **Vanilla fall damage**; no rescue rails.
6. **Real recorded sounds only**, never synthesized.
7. **No migrations before the beta**: old data and old maps are wiped, not carried.
8. **Tunable numbers central** (config, pool files or the generator's constants).
9. **All lamps are custom props** with a light block; no vanilla lantern or torch as light, no vanilla work blocks or
   containers as scenery, nothing glows through walls.
10. **Furniture and objects are props, never blocks** (A5), and props stay light (A6).
11. **Proportion**: nothing oversized without a reason; the hub small.
12. **Builds**: our own designs first; public builds only with a licence for server use (credited); downloads, bought
    maps and anything from Robb's PC never in this public repository; no hosts, keys, ports or server paths in it.
13. **No old trash**: what the new hub and floors replace is gone after the Opus round (code, config, worlds, files).
14. Robb is asked before big assumptions: take section 0's recommendations only where he did not answer, and list
    every assumption in the report.
15. Own branch, push after every step, never commit to `main`, never merge, never deploy, never touch a server or
    Robb's PC.
16. Every new or changed resource-pack file must reach the served pack through `build_served_pack.py` COPY (the
    check snippet is in `docs/mainisland/HANDOFF.md` section 7, rule 16).

## 8. Not verified from the cloud (2026-12-16)

- The live Dungeons config on mmo-d (arrival, return portal, menu), where the Keeper and the Scribe stand today, and
  what else lies in mmo-d's `world`: nothing of it is needed for a new hub (D10); the Opus round reads it before the
  swap.
- The origin and licence of the Endless XL schematic and the Ashes world (both retire).
- Whether pasted structures with many props stay cheap with three runs and two pre-built worlds on mmo-d at once:
  the Opus round benches it.
