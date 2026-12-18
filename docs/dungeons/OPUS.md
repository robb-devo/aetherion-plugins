# The Deep: handover for wiring and the first live round

State: **LIVE since 2026-12-17 01:47 CET** (PR #469, main `d200c60a`, round `deep`: all 17 jars, the served pack and
the Deep's `config.yml` on mmo-d and mmo-r; all seven backends OK, no rollback). The round's details and what it left
on purpose (no wipe: section 2 is still open, Robb decides after his first test) are in `docs/PROJECT_STATE.md`,
section "The Deep". Not seen in a client yet. This file was the work order for the merge, the wiring and the deploy. What
every part is and why: `DESIGN.md`; the seams between the parts: `CONTRACTS.md`; the log: `PROGRESS.md`; bodies:
`BODIES.md` (Floor 1), `BODIES_F2.md`, `BODIES_F3.md`; sounds to record: `SOUNDS.md`.

## 1. What changed, by module

| Module | What | Servers that load it |
|---|---|---|
| AetherionCore | `DeepAccess`, `DungeonAccess` (services), `BarChrome.Plate.SENTINEL`, `FROSTBOUND` and `SOVEREIGN` | every backend (API additions only, nothing removed) |
| AetherionItems | new `items/dungeon` (ladder, callings, gear, station, tooltip); the old dungeon gear classes are gone | every backend that runs Items |
| BossEngine | `instance/deep/SentinelScript`, `FrostboundScript`, `SovereignScript` + `DeepArena`, the Sentinel's three clips, the Frostbound's eight and the Sovereign's nine, `dungeon_sentinel.yml` and `dungeon_frostbound.yml` (file-version 2), `dungeon_sovereign.yml` (new id: Aetherion stays with the Exile), the old Sentinel rite and the old snowman removed | where BossEngine runs |
| AetherionDungeons | written new: `run/*` (pool, planner, world, mobs, arena acts, loot, features, HUD), `hub/*`, `ui/*`; the pools of all three floors (24, 18 and 22 templates); the old instances and builders are gone | mmo-r (gate) and mmo-d (the Undercroft and the runs) |
| AetherionQuests | `LedgerBriefingGUI` follows the new gear ids | where Quests runs |
| Pack | props `dgn_*`, `dgn2_*`, `dgn3_*` (turtle_scute 9000-9399), bodies `mob_f1_*`, `mob_f2_*`, `mob_f3_*`, weapons `deep_*` (all three rungs, the Key, the Glaive), item pictures `item/deep/*`, `plates_deep.png`, font provider for E979 to E97E | served pack |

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
  `file-version: 2`), and so is `dungeon_frostbound.yml`; `dungeon_sovereign.yml` is new and arrives the same way.
  `dungeon_aetherion.yml` stays as it is: Aetherion is the Exile's. The old Floor 3 elites (`ashen_chainwarden`,
  `cinder_herald`) stay loadable in BossEngine; the Deep does not use them (its Warden is the Cinder Herald monster
  `f3_herald`).

## 3. Config to set on the servers (live YAMLs are patched, never overwritten)

`plugins/AetherionDungeons/config.yml` is new in shape: the old file does not fit. Because the old dungeon data is
wiped anyway, replace this one file and then set:

- `role`: `hub` on mmo-r, `dungeon` on mmo-d; `remote-transfer.enabled: true` on both, with the live values the
  old file had for `target-server`, `return-server`, `shared-dir`.
- `hub-portal` and `home-arrival` on mmo-r: the Deepgate of the **new** main island. In the island's plan the
  Deepgate stands at (56.5, 74, -145.5); take the real numbers from the island's marks once it is live. The gate
  is `enabled: false` in the jar on purpose.
- All three floors have their pools in the jar. A floor without `structures/floor<N>/pool.yml` would show "Not dug
  out yet" on its door (`RunManager.hasPool`). Floor 2 opens to a party once every member cleared Floor 1, Floor 3
  once every member cleared Floor 2 (`HubService`).

**Public repo:** the jar's `config.yml` carried a server path in `shared-dir` since before this work (same line on
`main`). CLAUDE.md forbids server paths in the repo, so the jar's value is blank now (blank = the plugin's own
folder): the live value comes from the old file, as above. `target-server` and `return-server` keep the backend
names, which are the code's defaults too.

## 4. The pack

Everything is registered through `AetherionItems/tools/gui_icons.json` and `world_props.json`;
`build_served_pack.py` copies and merges it (COPY has `item/deep`, `item/weapon`, `item/boss`, `item/world`,
`plates_deep.png`). No hand step in the live pack. After the build, check in the output:

- `assets/minecraft/models/item/iron_helmet.json` ends with overrides 10500, 10504, 10508 (and so on for the
  sixteen armour materials); `prismarine_shard.json` has 10580 to 10588; `iron_axe.json` has 10560, 10561, 10575;
  `iron_sword.json` has 10566, 10567, 10576; `netherite_axe.json` 10562, `netherite_sword.json` 10568,
  `bow.json` 10563 to 10565, `blaze_rod.json` 10569 to 10574.
- `assets/minecraft/font/default.json` has the provider `aetherion:font/bar/plates_deep.png` (E979 to E97E).
- the 335 world prop models incl. `dgn_*`, `dgn2_*`, `dgn3_*`.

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

**Floor 3 (after Floor 2 was cleared once):** `/dungeon start 3 [seed]`. Look at the burnt court's rooms (the
Broken Processional has an abyss between its terraces: whoever falls is set back at the door he came in by;
roofs and walls open to the void sky in several rooms), the Herald's
Court with the Cinder Herald, the Crown Vault, and the Throne of Ashes: the Sovereign on his throne, the head
bowed, until somebody comes up the hall; he rises, the throne falls to ash (`throne_fall`), he comes down the dais.
Greatsword Arcs (forehand and backhand, parry both), Decree (the seal follows its target, then a pillar of
embers), Ember Lances (lines from the platform's edges), Cinder Rain (shadows first), Ash Ring (a gap to run
through). At 66 % the outer ring of the hall breaks away into the void (`ring` 1), at 33 % the inner ring (`ring`
2) and he burns down to his ember core: Ember Claws, faster. A fall into the void sets you back for 12 % of the
bar. The end: on one knee, the crown falls and rolls toward the nearest of them, the ash kneels, the vault's gate
opens. His bar is its own plate (the crown, the greatsword).

Every size, light level, timing and blow is a first guess. Expect a tuning round after the first walk; the numbers
are in `config.yml`, `floors.yml`, `loot.yml`, `DungeonLadder` and the constants at the top of `SentinelScript`,
`FrostboundScript` and `SovereignScript`.

## 6. Known gaps (not blockers for a first test)

- **Sounds** are stand-ins from the recorded library; the list of what to record is `SOUNDS.md` (130 ids).
  `BossGuard.melee` still plays one vanilla sound on the windup (engine-wide, noted there).
- **Worn armour** is vanilla armour of the piece's material plus a vanilla trim (`DeepGear.trimFor`). Own worn
  textures would be armour trims (`gen_armor_trims.py`, data pack + served pack): not done.
- **Reliquaries** look the same for every grade of find.
- **Surface power inside a run:** gear is capped at the entry line (`DungeonLadder.capInside`), a surface off-hand
  counts nothing. What a player has apart from gear (skill tree, pets, potions) is not capped. If the first
  tests show overworld veterans walking through Floor 1, that is the place to look.
- **Ashen Katana** (Floor 3's signature, the Blossom Blade) keeps its old id, its model and its locked stats and
  counts in full (`DungeonLadder.countsInFull`): 86 Damage against the plain rung 3 sword's 81, where the ladder's
  signature rule (x1.15) would give 93; it has crit 15 % / +105 % and its ability on top. Its lore still names the
  Ashen Sheath, which drops it too. Robb's lock stands; if it should move, it is his call.
- **The run map** on the HUD is drawn with plain characters (config `map`): their widths are known exactly to
  `TextWidth`, pack glyphs would not be. A drawn map strip is possible later, it needs its glyph widths in Core.
- **A cage that fell on a Lockdown lane line** may lose its barrier block when the bars sink again (the cage prop
  stays). Cosmetic; seen only in code.
- **Floor 2's ice patches** are slippery on purpose (snow layers do not melt: run worlds have no random ticks).
  If the first walk finds them a nuisance, `f2_kit.frost` lays them.
- `docs/dungeons/DESIGN.md` section numbers D1-D23 name the decisions taken; Robb answered A12-A15 himself, the
  rest are the prep's recommendations as taken.

## 7. What is not built

Everything the brief asked for is built. Left for later: recorded sounds (`SOUNDS.md`), worn armour textures of
the Deep's own (vanilla armour + trim today), Reliquary looks per grade, a drawn run map, the old Floor 3 elites'
fate (unused, still loadable).
