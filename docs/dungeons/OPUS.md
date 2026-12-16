# The Deep: handover for wiring and the first live round

State: branch `claude/dungeons`, 2026-12-16. **Floors 1 and 2 are complete as code and art; nothing was ever run
on a server or seen in a client.** Floor 3 has foundations only (kit, corridors, four rooms): it stays closed. This file is the work order for whoever merges, wires and deploys it. What every part is and why:
`DESIGN.md`; the seams between the parts: `CONTRACTS.md`; the log: `PROGRESS.md`; bodies: `BODIES.md` (Floor 1)
and `BODIES_F2.md`; sounds to record: `SOUNDS.md`.

## 1. What changed, by module

| Module | What | Servers that load it |
|---|---|---|
| AetherionCore | `DeepAccess`, `DungeonAccess` (services), `BarChrome.Plate.SENTINEL` and `FROSTBOUND` | every backend (API additions only, nothing removed) |
| AetherionItems | new `items/dungeon` (ladder, callings, gear, station, tooltip); the old dungeon gear classes are gone | every backend that runs Items |
| BossEngine | `instance/deep/SentinelScript`, `FrostboundScript` + `DeepArena`, the Sentinel's three clips and the Frostbound's eight, `dungeon_sentinel.yml` and `dungeon_frostbound.yml` (file-version 2), the old Sentinel rite and the old snowman removed | where BossEngine runs |
| AetherionDungeons | written new: `run/*` (pool, planner, world, mobs, arena acts, loot, features, HUD), `hub/*`, `ui/*`; the old instances and builders are gone | mmo-r (gate) and mmo-d (the Undercroft and the runs) |
| AetherionQuests | `LedgerBriefingGUI` follows the new gear ids | where Quests runs |
| Pack | props `dgn_*`, `dgn2_*` (turtle_scute 9000-9399), bodies `mob_f1_*`, `mob_f2_*`, weapons `deep_*` (rungs 1 and 2, the Key, the Glaive), item pictures `item/deep/*`, `plates_deep.png`, font provider for E979 to E97C | served pack |

Core, Items, BossEngine and Dungeons must go out **together** (Dungeons and BossEngine call the new Core services;
Items registers `DeepAccess`). One restart of every backend at the end.

## 2. Pre-beta wipe (Robb: no migrations)

- Old dungeon gear in inventories, stashes and wardrobes: the ids no longer exist. Remove them with the wipe that
  goes with this round; nothing converts them.
- Old per-player dungeon data (gear levels, vestiges, relics, schematics, old run records) is not read any more.
  The new parts are `deep` (Items: Tallies, shards) and `deep_runs` (Dungeons: floors cleared, best time, grade).
- On mmo-d: delete the old base worlds `aedun_xl_base` and `aedun_f3_ashes` and every old instance world folder.
  The new engine makes its own (`deep_undercroft`, run worlds per floor, pasted fresh for every run).
- `plugins/BossEngine/bosses/dungeon_sentinel.yml` on the servers is replaced by itself (versioned sync,
  `file-version: 2`), and so is `dungeon_frostbound.yml`. `dungeon_aetherion.yml` stays as it is until Floor 3.

## 3. Config to set on the servers (live YAMLs are patched, never overwritten)

`plugins/AetherionDungeons/config.yml` is new in shape: the old file does not fit. Because the old dungeon data is
wiped anyway, replace this one file and then set:

- `role`: `hub` on mmo-r, `dungeon` on mmo-d; `remote-transfer.enabled: true` on both, with the live values the
  old file had for `target-server`, `return-server`, `shared-dir`.
- `hub-portal` and `home-arrival` on mmo-r: the Deepgate of the **new** main island. In the island's plan the
  Deepgate stands at (56.5, 74, -145.5); take the real numbers from the island's marks once it is live. The gate
  is `enabled: false` in the jar on purpose.
- Floor 3 closes itself: a floor without `structures/floor<N>/pool.yml` in the jar shows "Not dug out yet" on its
  door and cannot be entered or started (`RunManager.hasPool`). Floors 1 and 2 have their pools.

**Public repo:** the jar's `config.yml` has carried `target-server`, `return-server` and a server path in
`shared-dir` since before this work (same lines on `main`). CLAUDE.md forbids server paths in the repo. Decide with
Robb: blank them in the repo and keep the real values only in the live file.

## 4. The pack

Everything is registered through `AetherionItems/tools/gui_icons.json` and `world_props.json`;
`build_served_pack.py` copies and merges it (COPY has `item/deep`, `item/weapon`, `item/boss`, `item/world`,
`plates_deep.png`). No hand step in the live pack. After the build, check in the output:

- `assets/minecraft/models/item/iron_helmet.json` ends with overrides 10500, 10504, 10508 (and so on for the
  sixteen armour materials); `prismarine_shard.json` has 10580 to 10588; `iron_axe.json` has 10560, 10561, 10575;
  `iron_sword.json` has 10566, 10567, 10576.
- `assets/minecraft/font/default.json` has the provider `aetherion:font/bar/plates_deep.png` (E979 to E97C).
- the 285 world prop models incl. `dgn_*`.

The Deep's item codes are 10500 to 10599 on every material they use and nothing else uses that block. They were
moved there from 27xx-29xx because the override merge cannot place a code below a live one.

## 5. First test of Floor 1 (staff, on mmo-d)

1. `/dhub`: the Undercroft pastes itself on first use (59 x 59, 134 props). Walk it: stair, nave, three doors
   (only the first opens), Keeper, Scribe and records wall, the smith and the gear station.
2. `/dungeon plan 1`: prints a run's plan (lobby, three spine rooms, the Warden's hall, the arena, the exit, two
   branches) without building it.
3. `/dungeon start 1 [seed]`: a run for the caller's party (the same seed gives the same rooms). The Gate Warden's "Ready?", then the rooms.
4. In the run look at: door gates rising and falling, the room title plate (EN and DE), monster bodies and their
   moves, shade on death and raising, a cracked wall, the shrine, the Head Turnkey and his key, the arena.
5. The Sentinel: arrival through the gate, Key Slam (the blow can be parried, the ring that runs out from it is
   rolled or jumped), Chain Sweep (roll or jump), Lockdown (bars rise on the lane lines), Roll Call (a grate
   opens, Shackled climb out), below half health the cages fall; the end (the door in its chest opens, the key
   drops). Its bar is its own plate.
6. The Strongroom: five Reliquaries, one roll each; the pieces' names, pictures and tooltip blocks; a sigil in
   hotbar slot 9 once a chestplate of a calling is worn.
7. `/dungeon metrics` after the run: build time and tick work of the run world.

**Floor 2 (after Floor 1 was cleared once):** `/dungeon start 2 [seed]`. Look at the keep's rooms (drifts that can
be walked, ice patches that slide, the Marshal's Hall with the Frost Marshal), the Ice Archers' icicles in flight,
and the Anchor Chamber: the Frostbound in his tomb of ice, Glaive Sweep (a forehand from his right to his left at
chest height: jump or roll), Icefall (shadows first), Frost Breath and its walls, Stomp and its cracks, the Leap,
the thaw at 60 % (the rime flies off), the floes at 30 %, the end on one knee. His bar is its own plate.

Every size, light level, timing and blow is a first guess. Expect a tuning round after the first walk; the numbers
are in `config.yml`, `floors.yml`, `loot.yml`, `DungeonLadder` and the constants at the top of `SentinelScript`
and `FrostboundScript`.

## 6. Known gaps (not blockers for a first test)

- **Sounds** are stand-ins from the recorded library; the list of what to record is `SOUNDS.md` (about 78 ids).
  `BossGuard.melee` still plays one vanilla sound on the windup (engine-wide, noted there).
- **Worn armour** is vanilla armour of the piece's material plus a vanilla trim (`DeepGear.trimFor`). Own worn
  textures would be armour trims (`gen_armor_trims.py`, data pack + served pack): not done.
- **Rung 3 weapons** show their kind's rung 1 model until Floor 3 is built (rung 2 and the Glaive are drawn).
- **Reliquaries** look the same for every grade of find.
- **Surface power inside a run:** gear is capped at the entry line (`DungeonLadder.capInside`), a surface off-hand
  counts nothing. What a player has apart from gear (skill tree, pets, potions) is not capped. If the first
  tests show overworld veterans walking through Floor 1, that is the place to look.
- **Ashen Katana** (Floor 3's signature) keeps its old id and its own stats and counts in full
  (`DungeonLadder.countsInFull`); it is not on the ladder's tables yet. Floor 3 work.
- **The run map** on the HUD is drawn with plain characters (config `map`): their widths are known exactly to
  `TextWidth`, pack glyphs would not be. A drawn map strip is possible later, it needs its glyph widths in Core.
- **A cage that fell on a Lockdown lane line** may lose its barrier block when the bars sink again (the cage prop
  stays). Cosmetic; seen only in code.
- **Floor 2's ice patches** are slippery on purpose (snow layers do not melt: run worlds have no random ticks).
  If the first walk finds them a nuisance, `f2_kit.frost` lays them.
- `docs/dungeons/DESIGN.md` section numbers D1-D23 name the decisions taken; Robb answered A12-A15 himself, the
  rest are the prep's recommendations as taken.

## 7. What is not built

Floor 3 (the Throne of Ashes): rooms beyond the first four, the pool, its monsters' bodies, the Ashen Sovereign
with his arena, rung 3 weapon models and the Ashen Katana. The ladder's numbers, loot tables, callings and the run
engine already cover all three floors.
