# The new Foraging Isle: what is built, and what Opus does next

Written 2026-12-17 at the end of the Opus run "Rebuild the Foraging Isle in Fable's style" (Fable's method and
tools, `docs/foraging/HANDOFF.md` with every recommendation of section 0 taken). Branch `claude/forage-isle`.
**Done: wired (PR #473) and live since 2026-12-17 12:01 CET (round `forageisle`, see `PROGRESS.md` and `docs/PROJECT_STATE.md`).** This file was the work order for the wiring and the live round.

Read with it: `PROGRESS.md` (the build log), `DESIGN.md` (the isle as built), `AetherionForaging/tools/isle/README.md`
(the generator), `AetherionForaging/tools/isle/out/config/places.md` (**every coordinate, one table per kind; the
numbers here are pointers into it**).

## 1. What exists

| What | Where | State |
|---|---|---|
| The isle as a program | `AetherionForaging/tools/isle/` (`isle.py`, about 90 seconds in the cloud; imports the main island's kit) | `check.py`: 57 checks, 57 green (commit `9454c192`) |
| The isle as blocks, ready to graft | project files `foraging/stage/forage-stage-e994a4ad.tar.gz` (2.8 MB, sha256 `e994a4ad6f7149cfe4c079607e8a470fe2ae0928ed3e839a28d1a98f56cb77e9`); beside it `manifest.json`, `rehearsal.txt`, `README.txt` | 1,260 chunks (1,152 whole, 108 shared with a strip that is not ours), 10,547,668 solid blocks (y -56..238), 210 props, 6 ropes, 16 seats. **Never into the repository** (it holds the licensed trees and boulders). It goes on top of the live world, which holds the new main island since 2026-12-16 (round `mainisle`); the rehearsal grafted that stage first to match |
| The graft tool | the main island's `AetherionHub/tools/mainisle/graft.py` (it now takes `"isle": "forage"` stages), in the stage too | dry run by default, `--apply` with a backup, `--rollback` |
| The rehearsal | `rehearse.py` | made-up world: 18 proofs, 0 bad. Copy of the surveyed world (2026-12-15) **with the new main island's stage grafted first** (the world as live since 2026-12-16): 14 proofs, 0 bad |
| Config drafts | `AetherionForaging/tools/isle/out/config/`, written by `places.py` ("0 bad") | drafts; section 4 |
| 68 new props | `AetherionItems/tools/forage_props.py`, cmd 9400..9467 on `turtle_scute`; `gen_world_props.py` builds them (`world_props.json`, `gui_icons.json` regenerated in the branch) | in the branch; the pack folders are the ones `build_served_pack.py` already copies (check the COPY list once) |
| Not made | a minimap sheet for the isle (section 3, MiniMap) | open |

What the rehearsal on the real copy proved (`rehearsal.txt`): the stage replaced 1,152 whole chunks and 108 shared
with a strip that is not ours (0 live blocks of those strips changed; 1,672 blocks of the old isle on our columns
go); **24,340 other chunks are the same bytes as before** (the new main island, the other isles, the world); the cut
box read back block for block; `decor.json`: 2,082 props of other places kept (the old isle had none), 210 in;
**both pad arcs clear at arc 30** (Forager's Leap to the landing, 203 blocks; the return pad to the Leap, 216);
after `--rollback` every file has its old hash. The tool refuses, and writes nothing, on a shared chunk that is half
generated, a chunk of another data version, or a stage with a chunk missing.

## 2. The live round, in order

`main` equals live (CLAUDE.md). Code, configs, pack and world go in **one round**: the new config names places that
only exist after the graft, and the old configs name places the graft removes.

1. **Wire on top of this branch** (section 3), `mvn -B test` green. Turn the drafts into the round's files
   (section 4). Robb's go, then merge.
2. **Build** from the clean clone of `main` (CLAUDE.md): the Foraging jar (with the new `forage-districts.bin` and
   `forage-isle.yml` resources), Hub, Quests, AetherMobs if touched, the served pack (`build_served_pack.py` from the
   live zip, the new prop folders in its COPY list).
3. **mmo-r down**, then the world: backup of `world/region` and `world/decor.json`, `graft.py --world <world>
   --stage <stage> --backup <dir>` (dry run: it must say what it will do and change nothing), then the same with
   `--apply`. Its own proofs print at the end; `--rollback` with the same backup undoes it hash for hash.
4. **Configs**: `forage-isle.yml` replaced whole (plugin folder), the patches deep-merged (the main island's
   `deep_patch.py <live yml> <patch>`), `forage-isle-players.yml` wiped (no migrations before beta).
5. **Jars and pack** in, one jar per plugin per server, every server that loads a changed jar restarted; the pack
   swapped on the proxy's served zip.
6. Boot log: WorldDecor counts what it had before the round plus 210 (the rehearsal's copy: 2,082 + 210; live had
   2,127 after round `mainisle`, so 2,337 if nothing else changed); GroveMap "loaded" (not "landmarks only").
7. Robb walks it (section 9 lists what nobody has seen in a client).

## 3. Code to change, file by file

**AetherionForaging**
- `src/main/resources/forage-districts.bin` ← `out/config/forage-districts.bin` (AEFD v1, 72 x 39 x 70 cells of 8
  from 496 -56 -528, baked for paste 677 90 -116 rotation 180, so `GroveMap` shifts it by nothing). The png beside it
  shows it per layer.
- `src/main/resources/forage-isle.yml` ← `out/config/forage-isle.yml`. `ForageConfig.mergeDefaults` re-adds every
  key the live file lacks from the jar's copy: with the old resource, the old landmarks come back.
- `ForageIslePaste` and `/forageadmin isle paste`: **retire**. They paste the old bought schematic, over the new
  isle.
- `Traversal`: the **edge rescue goes** (Robb's vanilla-fall rule; `fall-catch-floor-y`). Updrafts: three, from the
  config (`sunscar_draft` level 12, `gloam_chimney` 20, `heart_draft` 30): give each a `level`; below it the vent
  does nothing (no chat, no title; the vent's name board says what it is).
- `ForageIsleLight`: **retire** (every lamp is a prop with a light block; the footprint stays for the isle checks).
- **Gates** (new, `isle-layout.gates` in config.yml; levels are DESIGN.md section 4's central table): a district
  check, because the ground walk is sealed (`check.py` "ways") but **a player can swim up a fall** past any gate.
  A player in a forest whose gate is above their Foraging level is turned back to the gate's `turn-back` point
  (quietly, our display, never chat). The Let-Down Bridge is built down; whether Java shows it raised for players
  below 12 is Opus's call (a per-player view is work; the district check alone already holds). The Ember Lift:
  `isle-layout.lift` (base 724.5 126 -106.5, top 724.5 140 -108.5 on the gangway) needs a ride (the main
  island's seat rides are the pattern); the cliff is sheer there for one cell, no way up on foot.
- **The Old Heart is never felled**: it has no leaf beside its wood, so the fell finds no crown (`hintLeafless`).
  Add the rule in `isle-layout.no-fell`: inside that box, a fell whose log walk reaches the 96 cap is the Old Heart:
  refuse. **Not** "nothing in the box falls": 14 fellable trees of the summit's forests stand in the box.
- `ForagingListener.hintLeafless` sends chat: Robb's rule says no chat. The Heart, the fallen trunks and the great
  mushroom stems are such logs; make the hint our display or drop it.
- `GroveRitualService` places a vanilla enchanting table: the rite table is now a prop (`fo_rite_table`) with a
  barrier in its cell (`rituals.grove`): open the rite on a click on that barrier, place no block.
- `ForageCast`: a fourth role `heart_keeper` (Old Hazel, at the summit; first called Old Wren, renamed because the Farming Isle has an Old Wren). The Canopy Clerk becomes **Hollis Frost** at
  the Frost Lodge (`quests-npcs.patch.yml`); his voice id and name in the texts (EN and DE) follow.
- The ten placeholder NPCs of the `/npc` editor (`mod_*`) on the old isle: remove.
- `/forage` unlocking, the lesson at the new landing (Miss Canopy stands at 574.5 91 -199.5), the stale texts that
  name old places, the Atlas › Grove book: as HANDOFF section 5 lists.
- `BAMBOO_BLOCK` is not fellable (fine: the bamboo camp's hut is building, its cane stands are plants).

**AetherionCore** (AreaService): Foraging registers no `placeNamer` today; the plate then falls back to habitat
names. Register one from the landmarks (smallest box wins, as `ForageIsle` does) and the grid.

**MiniMap** (open): `gen_minimap.py` has no `--forage` sheet yet. One sheet `forage_top` (x0 512, z0 -432, 512 x 512
blocks) covers the land (x 528..980, z -421..12). `MiniMap.sheetAt` takes the first sheet that covers a spot and only
then a deeper one of the same ground: `main_ne`/`main_se` cover x 512..575 (the landing), so it must pick the
deepest of all covering sheets, or the forage sheet starts at x 576.

**Hub**: `hub-config.patch.yml`: `spawns.forage_isle` and both pads. Forager's Leap's target is unchanged (559.5 90
-208, on the landing); **the return pad moved** to the slime at 556..558 89 -218..-216 (beside the landing, not
under it) and flies to 341.5 84 -210.5.

## 4. Live config, draft by draft

| Draft | Goes to | How |
|---|---|---|
| `forage-isle.yml` | AetherionForaging `forage-isle.yml` | whole file (version 2): 19 places and 5 bridges as landmarks, 3 updrafts, the cast (board_clerk Pell, woodwright Tamsin, archivist Juniper, heart_keeper Old Hazel), the jar's tuning tail unchanged |
| `foraging-config.patch.yml` | AetherionForaging `config.yml` | deep patch: return pad, footprint, rite, Miss Canopy, `isle-layout` (gates, lift, no-fell, reserve, landing) |
| `hub-config.patch.yml` | Hub `config.yml` | deep patch: spawn, pads |
| `quests-npcs.patch.yml` | Quests `npcs.yml` | deep patch: Hollis Frost's stage |
| `items-pet-habitats.patch.yml` | AetherMobs `pet-habitats.yml` | deep patch: 5 strict circles over the isle, 117 zones (UUID keys) painting 97 % of each forest; Sunscar left unpainted (= any) |
| `forage-districts.bin` | the jar (section 3) | resource |

Every anchor in them stands on a floor of the built isle (`places.py` proves it: "0 bad").

## 5. What is retired

The old isle's blocks (the graft cuts its whole box from the world's floor up), `ForageIslePaste` and its command,
the edge rescue, `ForageIsleLight`, the vanilla enchanting table of the rite, the `/npc` editor's ten placeholder
NPCs, old landmarks (the new file replaces them; the jar's copy too), `forage-isle-players.yml` (wipe).

## 6. World facts worth knowing

- The strand: landing (Vale, y 89..98) → **Ranger's Gate** (level 5) → Frostpine (104..118) → **Let-Down Bridge**
  (12) → Canopy Crown (112..118) → Sunscar (116..124) → **Ember Lift** (20) → Gloamwood (130..141) → Brinefall
  (141..150) → **Root Arch** (30) → Blossom Shelf (156..165) → the summit and the Old Heart (165..172, crown to y
  ~238). The road is about 1,150 blocks from the pad to the Heart.
- Every fellable tree has 96 logs or fewer, every forest has at least 60 fellable trees within 60 blocks of its road,
  Titans (40..96 logs) about one in ten in the later forests (`check.py` fell, numbers in `isle.json` marks.forests).
- Building timber never touches leaves (the fell would take a house for a tree). Trees stand one cell off wooden
  fences, gates, stairs, slabs, trapdoors and signs (the fell clears those beside its wood).
- Snow layers are drifts on Frostpine's terraces only (5,929 cells), five or more cells (Manhattan) from every lamp
  (snow melts at light 12; a lamp of 15 reaches that three cells out).
- Stone, deepslate and ores are minable on mmo-r: the isle's rock is andesite, tuff, cobblestone, calcite, diorite,
  terracotta and their kin.
- The reserve for a later Foraging endgame (D6): `isle-layout.reserve`; nothing is built there.

## 7. Decisions taken without Robb's word (he can veto each)

All ten of HANDOFF section 0 as recommended (DESIGN.md section 1). Beyond them: the layout "The Old Heart" (three
layouts compared, DESIGN.md section 2); the gate levels 5 / 12 / 20 / 30; the return pad beside the landing; Old
Hazel as the Heart's keeper (the one new person; first called Old Wren, but the Farming Isle has one); the Canopy
Clerk renamed Hollis Frost; Sunscar's habitat left "any"; three updrafts (one per upper gate's level).

The wiring (2026-12-17, after Robb's "Gern live bringen", commits `1f925385` and `9ff574b8` and the one after them)
took on top of that: the strand on the isle as FO3 to FO7 (Windfall Axe, Hollis's samples, the Felling Axe,
Elderbark Heartwood for Juniper, Old Hazel at the Old Heart; each gate a step of its own, "up the road to the
gate"); Juniper takes one Elderbark Heartwood for 1,200 coins and 500 Foraging XP (`tuning.heartwood-ledger-*`, the
mainland's signature quest stays as it was); the Let-Down Bridge stays down (the district check holds the gate);
the Ember Lift is a ride (a display cage on a fixed path, the built cage hidden while it runs); every chat line of
the isle became a note; Hollis Frost and Miss Canopy got painted skins, Pell, Tamsin, Juniper and Old Hazel too;
the guide's tour is three steps in the Vale (Miss Canopy, Pell, Tamsin); the lesson's end unlocks `/forage` (and a
finished profile gets it on its next visit); the players' isle file (`forage-isle-players.yml`) is kept, its old
place ids are harmless.

## 8. Never seen in a client

Everything. Pictures come from the Morningbell caster (`views.py`, `propview`): no entities (NPC bodies), no fell,
no updraft ride, no pad flight, no light levels at night, no sounds. The props are previewed as models, not in the
game. Robb's first walk is the first real look.

## 9. Seen in the pictures and left

- The terraces of the rings still read as terraces from the air (compressed, but stepped).
- Gloamwood is a dark-oak forest by day; how dark it feels in the game depends on its canopy and the light.
- The jungle trees of Canopy Crown are own trees (the pack has none small enough for the fell): branchy, flatter
  crowns than a vanilla jungle giant.
- Sunscar's roads are red sandstone: warm, a little uniform.
- The Old Heart's foot reads as a stepped cone from close by (seven roots, but a block tree that size steps).
