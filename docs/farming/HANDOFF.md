# Farming Isle: our own isle, as good as the Mining Isle

State 2026-12-12 (cloud session, Opus, read-only scan of `main` cfe8496c). Nothing here is built; this file is the
map for **one Fable session** (Robb's Bridge app on his PC, budget about 40 to 50 USD, after the UI pass). Robb's
words for it: "soll richtig krass passend sein und professionell". The Mining Isle (our own pillar isle with props,
stations, lift, compass hunt, strand card) is the quality bar. The Farming Isle today is still the **bought Eldervale
schematic**, the same kind of isle Robb called "nicht so professionell" for Mining before it was replaced.

Read before you start, in this order: this file, `AetherionMining/tools/isle/README.md` (how our own isle is made,
checked and swapped in), `docs/UI_SYSTEM.md` (the screen's zones are law), `docs/journal/STRUCTURE.md` (Atlas
pages). Background only when a question comes up: `docs/FARMING_ELDERVALE.md` (the current isle's systems, from
its first build; numbers partly stale), `docs/PROJECT_STATE.md` sections "The new Mining Isle", "The big design
items after the last polish", "The mining road goes straight down".

## 0. Open design decisions (Robb answers these; where he did not, take the recommendation)

Robb wants to be asked before big assumptions. These are the real choices. The session takes the recommended option
for every point Robb has not answered and **says in its report which ones it took**.

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D1 | **Theme and look** | a) a floating **terraced valley**: a spring at the top, the water runs down through stepped fields to the landing, mill and granary town along the stream; b) a cosy flat farm village with hedged fields (Morningbell's Downs Farm, bigger); c) a market estate (manor, walled gardens, orchards) | **a)**. It is the mirror of the Mining Isle: there you go **down** the pit, here you climb **up** with the water, terrace by terrace. Every terrace is a new crop and a new level band, the spring at the top is the strand's end. It reads from far away (waterfalls off the edge, the mill's sails) and each terrace can have its own colour (wheat gold, carrot orange, beet red, cane green, wart cellar dark red) |
| D2 | **Place and size** | a) replace the Eldervale isle **in place** in mmo-r's `world`, keep the landing where the pad drops you; b) a new spot or a world of its own | **a)**. Robb's rule from the Mining Isle: no own world, replace in place, the pads stay. Grid inside the old footprint (x -481..-107, z 420..782), about 320 x 320 like the Mining Isle; **its east edge must stay west of x -112**, where the Mining Isle's swapped chunks begin (section 6) |
| D3 | **Strand length on the isle** | a) about 1 to 1.5 h from landing to Farming 30, four terraces opened one by one; b) short (lesson + one terrace), the rest free; c) long like Mining (2 h + an endgame area) | **a)**. Mining needs 1 to 2 h to the Lullveins; Farming is strand 2 and may be a little shorter. Terrace gates at Farming 5 / 12 / 20 / 30 (tunable), the signature Prize Crop at 20, The Haymaker (T3) at the top |
| D4 | **Endgame area (the Lullveins of farming)** | a) leave a place for it (the spring / a glasshouse at the top), build nothing; b) design it now | **a)**. Not in this session's money. The spring is the end of the strand for now; the place is reserved in the generator |
| D5 | **Crops** | a) today's five (wheat, carrot, potato, beetroot, cane) + **Nether Wart in a cellar** + **pumpkin and melon** on one terrace; b) today's five only | **a)**. Nether Wart is needed for every T5 piece and has no source anywhere (research 03, problem 7). The code already harvests wart, pumpkin, melon, cocoa, berries network-wide (`Crops.TYPES`); only the isle plants five (`IsleCrop.onIsle`, `FarmIsleSeeder`) |
| D6 | **Cast** | a) keep the eight names and roles (Elsie, Hattie, Bram, Gus, Old Wren, Pip, Marta, Tobias), new places, skins repainted where they do not fit; add at most two (a miller at the top, a cellar keeper); b) a new cast | **a)**. Their texts exist in English and German and players have met them (the Mining Isle kept Old Wick and Otto too). Every one stays a FancyNpcs person with a painted skin |
| D7 | **Existing farm systems** | a) keep all and re-home them on the new isle (Ripe Glint, Prize Crops, Crop Mastery, Harvest Orders, Oven House, Bee Bloom / Harvest Moon, bird scare, featured crop); b) cut some | **a)**. They work and are tuned; the new isle gives them places. What is dead today (scarecrow only at DEV anchors, `FarmIslandService.isPasted()` always false, the old portal) is cleaned up later by Opus |
| D8 | **Buildings** | a) all our own, drawn in code from a kit (like the Mining town); b) downloaded builds allowed (Morningbell's windmill is MrBirdy's) | **a)**. The Mining README: "The houses are our own designs, drawn in code from one kit; nothing is pasted from a download." |
| D9 | **This session's scope** | a) design + the isle generator with previews + props + places config, Java systems left for Opus; b) also the strand stages and gates in Java | **a)** (section 4). Fable is worth its money for the look; systems are clear work for Opus afterwards |

## 1. What farming is today

### On the mainland (mmo-r `world`)

- Clucksworth Farmlands, anchor -249.5 62 180.5; the Farmer (FA1: harvest wheat, craft the Furrow Ledger hoe) and
  Harlow ("far end of the barn", points at the pad). Bird scare zone at -211.5 / 183.5 r 90.
- Pad `origin_to_farming` (Hub `island-pads`, **live config only**, not in the repo; the Quests spot `farm_pad` is
  -293.0 55 340.5), return pad `farming_to_origin`. Both fly the seated arc (Hub `IslandLaunchPads`); the start log of
  2026-12-04 read "farming 29 and 26" (arc ids). The isle landing in the Farming config (`farm-island.island-exit`)
  says -303.5 **66** 485.5, Elsie's preset stands at y 109: the live landing is about y 107, the repo default is stale.
- Larder in the Capital: `pantry_run` (3 Compressed Wheat) and `signature_prize` (Farming 20, one Prize Crop).

### The strand code (Quests `listener/Strands.java`)

- `Pick.FARM`: **FA1** = the Farmer, then craft the Furrow Ledger (Recipe Book); **FA2** = the pad, Harlow, the isle
  lesson. After the lesson (`SkillRoads.done(FARM)`, report `ISLE_LESSON_FARM`) the strand shows only a done line
  (`strand.status.farm_done`). **Nothing guides after the lesson.** On the isle while the lesson runs the strand
  is silent (`farm.onFarmIsle(at)`).
- Mining's strand (`mine(...)`, stages M1A..M9, `spot:mine_bell_<stop>`, Core `MiningAccess.rangStationBell`) is the
  pattern for the new FA3..FA7: one stage table, the arrow on a spot, a condition the plugin answers through
  `FarmAccess` (Core `api/FarmAccess.java`, every method with a quiet default).
- The strand rule (Robb 2026-12-09, after PGuy's test): a skill strand runs **straight on its own isle** and never
  points to combat or another skill mid-strand. Switching skill = explore the world or ask Miss Ledger.

### The isle (AetherionFarming, about 11,800 lines)

- **Where**: the Eldervale schematic, pasted in mmo-r `world`, footprint x -481..-107, z 420..782 (config
  `farm-isle-footprint`), a sky isle (people stand at y 91 to 125). The schematic itself is not in the repo.
  Farming also loads on mmo-c (deploy map: Farming on mmo-r and mmo-c); whether mmo-c's `world` holds the isle is not
  known from the repo (Mining had the same question: "tie the isle to its host").
- **Places**: 15 plots in `farm-isle-plots` (circles measured by hand from the schematic: Harvest Hall, Oven House,
  Hive Lodge, Market Barn, Old Granary, Southfield Hamlet, three ponds, five fields). The place plate top right asks
  Farming for the isle's name (Items `AreaService`, owner namers).
- **Cast** (`isle/IsleCast`, `IsleRole`, presets `isle-cast.presets`, skins `src/main/resources/skins/cast/farm_*.png`):
  Elsie (warden, lesson), Hattie (Harvest Orders), Bram (Oven House), Gus (Granary, Crop Mastery), Old Wren
  (Beekeeper, events), Pip, Marta, Tobias (flavor). FancyNpcs bodies through Core `FancyBody` + `CastSkins`; they
  talk in the bubble (`TalkDesk`, Core TalkAccess), boards one chip away (`IsleMenus`).
- **Systems** (`isle/`): `FieldLesson` (MEET -> GLINT -> FIND -> RETURN, pays 400 coins + XP, unlocks the teleport),
  `RipeGlint`, `PrizeCrops`, `CropMastery`, `HarvestOrders`, `Bakehouse` (Oven House), `IsleEvents` (Bee Bloom,
  Harvest Moon), `IsleCompass` (plot discovery), `FeaturedCropService`, `BirdScareEvent`, `ScarecrowEvent`,
  `FarmIsleSeeder` (fills empty farmland, cane banks), `FarmIsleAmbienceLoop` (wind, six bees). Numbers: research 03
  section 4 table (still matches the code).
- **Skill tree** (Items `skill/tree/TreeNode.java`, lanes Harvest / Yield / Prize / Work): Double Crops (emblem),
  Harvest, Faster Regrowth, Harvest Burst, Instant Regrowth; Fortune, Harvest, Fortune, Triple Crops; Longer Shine,
  More Prize Crops, Heavier Prize Crops, Compact Crops; Farming XP, Order Pay, Longer Golden Hour, **Isle Harvest**
  (works on the Farming Isle only). The new isle must keep `onFarmIsle` true over its whole area.
- **Atlas**: the Journal's Atlas has books for Grove, Mine Isle, Origin, Lullveins; **no Farming Isle book**.
- **Minimap**: only the Mining Isle has sheets (`tools/gen_minimap.py`, `minimaps.json`); the Farming Isle shows the
  plain compass.

### What is wrong or dead today (for the design, not to fix in this session)

From research `audit/strang-recherche/03_farming.md` (2026-12-01), rechecked in the code on 2026-12-12 where marked:

- Only five crops grow on the isle (`IsleCrop.onIsle`, checked); Nether Wart has no source anywhere, beetroot has no
  compressed form or use outside two oven foods.
- `FarmIslandService.isPasted()` returns false (checked), so the ambience top-up of animals and farm pets never runs.
- The Seed Stall (`MarketStallGUI`) is opened only from the DEV menu (checked).
- Vanilla particles in `ScarecrowEvent` (CLOUD, HAPPY_VILLAGER, FIREWORK) and in Farming's other classes (47 calls in 9
  files, checked); chat lines in `Bakehouse`, `CropMastery`, `IsleEvents`, `FieldLesson` (checked; Core `ChatGate`
  turns them into notes, but they should be moved at the source).
- Isle texts mostly English only (`IsleText`, menus "EN only" in the UI pass list).

## 2. What the Mining Isle did that Farming mirrors

| Mining Isle | Where | Farming counterpart |
|---|---|---|
| The isle generated in Python, our own kit, previews in the game's light | `AetherionMining/tools/isle/` (`pillar.py`, `town.py`, `works.py`, `kit.py`, `ores.py`), on top of the Morningbell toolkit `AetherionTutorial/tools/isle/` (`world.py` dump, `build.py` Canvas/Mix, `houses.py`, `noise.py`, `paths.py`, `water.py`, `flora.py`, `decor.py`, `render.py` + `cast.c`, `shots.py`) | `AetherionFarming/tools/isle/`: `isle.py` (terrain, terraces, stream, fields), `town.py` (houses, mill, barns), `works.py` (gates, cellar), `check.py`, `places.py`, `export.py`, `views.py`. Reuse the toolkit; Morningbell's `site_farm.py` (hedged fields, yard, barn `_barn`, cart `_cart`) shows how fields are drawn |
| Path check: every place and person hangs on a path | `check.py` (exit 1 otherwise) | same check, walk from the landing; marks `path_NNN` along the main road |
| Places written from the isle's marks, never measured by hand | `places.py` -> config sections, `apply_config.py` patches the YAML | `farm-isle-footprint`, `farm-isle-plots`, `isle-cast.presets`, `farm-island.island-exit`, bird-scare zone, new sections (terraces, gates) all from marks |
| Props: item-display models listed in the world's `decor.json` | Core `world/WorldDecor` (props, ropes), `WorldSeats` (seats); models in `AetherionItems/tools/gen_world_props.py` (material `turtle_scute`, codes 8401..8480 used), placed by `decor.py` | farm props with new codes from **8481**: windmill sails (turning is a plugin job, like the sheave), water wheel, sluice gates, scarecrows, hay bales and stacks, crates, troughs, beehives, a hand cart, field signs, the isle's own lamps (no vanilla lantern anywhere), benches and tables as seats |
| No vanilla work blocks as scenery, nothing glows through walls, lamps are props with a light block | README "Rules the shape follows" | the same rules; no composters, barrels, chests, furnaces as decoration |
| The swap: the isle as region files, put into the live world in place with a backup | `export.py` -> stage (chunks + `decor.json` + `manifest.json`), `swap.py`, `survey.py`, `swap_selftest.py`; deploy template branch `claude/bigdesign-deploy` (`deploy/bigdesign`) | the same tools; `export.py` / `swap.py` take the grid from the generator (check their constants before reuse). Run only by Opus + Robb in a live round |
| Stations on the way down: a bell per station opens the lift stop and is the strand's stage | Mining `isle/MineLift`, `rangStationBell`, Strands D2..D4 | a **gate per terrace** (a sluice the player opens, or a field bell) that the strand reads as its stage, opening at a Farming level |
| People at work, scenes, idle poses | `MineCrew`, `MineScenes`, `CastIdle`, `SceneBody`, `TunnelCrew` | farmhands in the fields, the miller, carts on the road (later, Opus) |
| Compass and hunt | Core `CompassGoal`, Mining `MineCompass`, Lullveins `LullHunt` (daily hunt) | plot discovery exists (`IsleCompass`); a daily "golden field" hunt is a later idea |
| Strand card and side cards | Core `HudTop` (goal), Items `HudSlots.cards` (Otto's contracts as a side card) | Hattie's Harvest Orders as a side card under the goal |
| NPC talk in the bubble, nothing in chat | Quests `TalkUx`, Core TalkAccess, Farming `TalkDesk` | unchanged |
| Atlas page | Mining `isle/MineMenus` (`/mineisle`), Atlas › Mine Isle (`JournalBook` line pages after the UI pass) | a new Atlas › Farming Isle book (Opus) |
| Minimap sheets | `gen_minimap.py`, `minimaps.json` | one sheet of the Farming Isle from above (the generator's top view is the source; Opus) |
| Place names with sub-areas | Mining districts with depth bands; `/place` (`PlaceMap`) | terraces as districts with height bands |

## 3. The Farming strand, condensed (owner doc `audit/MMO-R_SKILL_STRAENGE.md` r5 + Robb's later rules)

The strand plan of 2026-12-03 (FA1..FA7) was written for the old isle. With the straight-road rule of 2026-12-09
it reads:

| Stage | Where | What the player does | Today |
|---|---|---|---|
| FA1 Door | the Farmer, Clucksworth | harvests wheat, crafts the Furrow Ledger hoe | built |
| FA2 Crossing | Harlow, the pad, Elsie | the isle lesson (Ripe Glint, a Prize Crop) | built, lesson re-homed on the new isle |
| FA3 Workbench | Hattie on the isle | Barnstorm Rake + set from carrots and wheat (T2) | old plan; becomes terrace 1 |
| FA4 Delivery | was the Larder in the Capital | 3 Compressed Wheat | **must move onto the isle** (Robb: everything on the isle, as with the Assayer for Mining) |
| FA5 Signature | was the Larder | a Prize Crop at Farming 20 | **onto the isle** (Gus or Hattie) |
| FA7 Onward | the isle | The Haymaker (T3) or Farming 30; outlook: T4 needs a Trophy Fish | the top terrace, the spring |

Proposed new road on the isle (D3 a): landing + lesson (FA2) -> terrace 1 (wheat, carrots; Farming 5; T2 at
Hattie) -> terrace 2 (potato, beetroot, the Oven House; Farming 12; Compressed Wheat delivery) -> terrace 3
(cane by the stream, pumpkin and melon; Farming 20; signature Prize Crop) -> terrace 4 (the mill and the spring;
Farming 30; The Haymaker) + the wart cellar under the granary. Levels and amounts are proposals: they go into one
central table (config), not into code. Farming XP per ripe crop is 4; Farming 30 is about 8,600 XP in total (`SkillProgression`:
30 + 10L + 2L^2/5 per level), about 2,150 ripe crops minus bonuses: with Glint, orders and plots about 1 to 1.5 h of
play (to be measured later, not now).

## 4. This session's scope (about 40 to 50 USD)

The skill-tree pass cost about 51 USD for some 425 steps. Plan for about 350 steps and put the money into the look.
Work top to bottom, **push after every step**, each step leaves something usable.

1. **Design doc** `docs/farming/DESIGN.md` (short, with pictures from step 3 added later): the decisions taken (D1 to
   D9), a top-view sketch of the isle (terraces, stream, road, town, landing, cellar, spring), the strand table with
   levels and amounts as a proposal, the cast with their places, the props list, what is reserved for later.
2. **The generator foundation** `AetherionFarming/tools/isle/` with its own `README.md` like Mining's: terrain of
   the floating valley (outer edge, underside, the stream from the spring to the edge with its falls), the four
   terraces with their fields (real farmland + crops, seeded the way `FarmIsleSeeder` expects), the main road
   (one path, gentle steps, every place on it), the landing at the pad's spot, the town's main buildings from the
   kit (Harvest Hall, Market Barn, Oven House, Granary with the wart cellar, the mill at the top, Hive Lodge), marks
   for every person, plot, gate and the lesson field, and the guard against scenery the plugin would treat as a
   crop. `check.py` green.
3. **Previews**: top view, an iso view from the landing's side, a walk along the road (`views.py` / `shots.py`), into
   `docs/farming/shots/` (small PNGs or JPGs, only a handful). Look at them yourself and fix what reads wrong before
   you go on: this is where the quality comes from.
4. **Props**: the farm family in `gen_world_props.py` (codes from 8481, check that nothing else took them), placed
   by the generator into `decor.json`, seats for benches. Make sure the new model and texture files are covered by
   `build_served_pack.py` COPY (they are, if they stay under `models/item/world/` and `textures/item/world/`; check
   with the snippet in section 7).
5. **Places**: `places.py` writes the Farming config sections from the marks (`farm-isle-footprint`,
   `farm-isle-plots` with the new names, `isle-cast.presets`, `farm-island.island-exit`, the bird-scare zone, a new
   `farm-terraces` section with each terrace's box, crop mix, gate mark and level), into
   `AetherionFarming/tools/isle/out/config/` (not into the jar's config yet).
6. **Only if money is left**: `export.py` for the stage (region files + `decor.json` + manifest) with
   `swap_selftest.py` passing on a made-up world. Not run against any server.

**Left for Opus afterwards** (list it in the report, with what you prepared for it): the Java side of the terraces
(gates, `FarmAccess` stage methods, Strands FA3..FA7, the delivery and signature moved onto the isle), the lesson
re-homed, Nether Wart / pumpkin / melon on the isle (`IsleCrop`, seeder, orders), the Atlas book, the minimap sheet,
turning sails and wheel, farmhands at work, Hattie's orders as a side card, German texts, the cleanups of section 1,
the live swap round (survey on the server, pads checked, backup, rollback).

## 5. How to check without a server

The Bridge agent has no world and no server, and must not reach for one. Everything above is checked offline:

- **Generator**: `python isle.py <out>` -> dump + `isle.json`; `python check.py <out>`; `python views.py <out>`.
  Needs Python with numpy and Pillow, the client jar (`MC_CLIENT_JAR`; on Robb's PC a 1.21.1 client jar is at
  `IdeaProjects\_deploy\client-1.21.1.jar` per the deploy notes) and the compiled ray caster (`ISLE_CAST`;
  `AetherionTutorial/tools/isle/cast.c`, build: `gcc -O2 -fopenmp -o cast cast.c -lm`; on Windows `render.py`
  looks for `cast.exe`). **Not verified from the cloud**: whether Python/numpy, gcc or a built `cast.exe` exist on
  the PC. If the caster cannot be built there, add a small workflow (copy of `.github/workflows/ui-probe.yml`'s
  shape: ubuntu, `apt-get install gcc`, portablemc for the client jar as `ci/ui-probe/run.sh` does, run the
  generator + views on a push whose message contains `[isle]`, hand the pictures back encrypted with
  `ci/ui-probe/publish-out.sh`, fetch with `ci/ui-probe/fetch-out.sh <sha>`). If `fetch-out.sh` cannot decrypt, the
  private key on the PC does not match `ci/ui-probe/out-key.pub`: run `bash ci/ui-probe/new-key.sh`, commit the new
  public key, push again.
- `views.py` cannot draw item-display props (the Mining `pillar.py` writes a post and a lantern into the dump where
  a lamp prop stands, for the preview only; `--export` leaves them out). Do the same for the farm props.
- **Props**: `python gen_world_props.py` checks the model rules itself (coordinates inside -16..32, rotations only
  -45/-22.5/0/22.5/45). A prop can be seen in a real client through the ui-probe only if you extend it (it opens
  chests and HUD scenes today); not needed in this session.
- **Java** (if any is touched): `mvn -pl AetherionFarming -am package` and the module's tests
  (`EldervaleDataTest`). The CI workflow `compile.yml` runs on every push.
- What only the live server can show (the isle in the world, pads, NPC bodies, crops regrowing): say "only built"
  in the report.

## 6. Facts for the generator

- Grid: chunk-aligned like Mining (`X0, Z0, SX, SZ` multiples of 16). The Mining Isle's grid is `X0 = -112`
  (x -112..207, z 400..719): the Farming grid must end at x -113 or less (chunk x -8). The old Eldervale footprint
  reached x -107, so its east edge was already inside the Mining swap.
- Landing: keep it where the pad drops the player today (about -303.5 107 485.5, landing plot circle "-303 485 8");
  the pad's arc on the mainland stays untouched. Put the landing on a flat, free stage with nothing above it.
- Height: the old isle's people stand at y 91 to 125, the mainland at about y 55 to 65 (`world`, floor y -256 since
  the deep-world data pack). Keep the isle in the sky band; nothing of it may block the pad's arc from the
  mainland (Hub `IslandLaunchPads` searches arcs against the terrain at start).
- Crops: farmland must be hydrated or the plugin's regrow must hold it (`FarmingListener` replants in the same tick,
  `Crops.REGROW_TICKS` 18 s; trampling is blocked). Pumpkin and melon need their stem layout; cane needs water
  beside sand or dirt; Nether Wart needs soul sand (any light).
- Fall damage is plain vanilla everywhere (Robb, 2026-12-06): a fall off the isle must kill. No fall protection.

## 7. Robb's hard rules (every one has been broken before; check your work against them)

1. **No vanilla villagers.** Every NPC is a FancyNpcs person with its own painted skin (`docs/npc/skins/paint_skins.py`,
   original pixel art, no player accounts; Core `CastSkins`, `FancyBody`). Wandering traders and villagers never
   appear, also not as scenery.
2. **No vanilla title/subtitle text**, no NPC talk, quest status, quest-done or craft lines in **chat**. NPCs talk in
   the bubble, arrivals get the place card, everything else follows `docs/UI_SYSTEM.md`'s zones.
3. **English by default, German only for a player who chose it** (`t(player, en, de)`, `LangPack`, `IsleText`).
   Never decide by the client's locale. Every new text has both forms.
4. **No vanilla particles.** Effects are display entities (Core `Vfx`, `DisplayVfx`, `LightPillar`).
5. **Vanilla fall damage**, everywhere.
6. **Real recorded sounds only, never synthesized** (the game's own sounds through `sounds_ui.json` events).
7. **No migrations before the beta.** When the isle or a data file changes shape, old data is wiped.
8. **Tunable numbers central**: levels, amounts, timings in config keys or the generator's constants, never magic
   numbers in code.
9. **All lamps are custom props**, no vanilla lantern or torch as light (Robb 2026-12-05: "alles soll custom props
   haben"); light comes from a light block in the prop's cell. No vanilla work blocks as scenery. Every place on a
   path, twelve blocks between talking NPCs, nothing glows through walls.
10. **Our own builds**, drawn in code; nothing pasted from a download.
11. **The open_screen kick guard** (if a menu is touched): never `deepClone()` a packet, every OPEN_WINDOW rewrite
    uses `shallowClone()`, retitle through `InventoryVeil.retitle` / `PageMotion`; `PacketCloneGuardTest` stays green.
12. **Every new or changed resource-pack file must reach the served pack** through `build_served_pack.py` COPY. Check
    before each push:

    ```bash
    git diff --name-only origin/main -- AetherionItems/resourcepack | sed 's#AetherionItems/resourcepack/##' > /tmp/changed.txt
    python - <<'EOF'
    import importlib.util, sys
    sys.path.insert(0, 'AetherionItems/tools')
    spec = importlib.util.spec_from_file_location('b', 'AetherionItems/tools/build_served_pack.py')
    b = importlib.util.module_from_spec(spec); spec.loader.exec_module(b)
    for rel in open('/tmp/changed.txt').read().split():
        if rel.startswith('assets/') and not any(rel == c or rel.startswith(c.rstrip('/') + '/') for c in b.COPY):
            print('NOT IN COPY:', rel)
    EOF
    ```
13. **Robb is asked before big assumptions**: take the recommendations of section 0 only where he did not answer, and
    list every assumption in the report.
14. Work on your own branch, push after every step, never commit to `main`, never merge, never deploy, never touch a
    server. Never commit a key, host, password or port.

## 8. Not verified from the cloud

- The live pad positions and arcs (`island-pads` is live config) and the exact landing height.
- Whether mmo-c's `world` holds a copy of the Farming Isle.
- What the live `isle-cast.yml` / plot data on mmo-r hold (NPCs moved by anchors since the presets).
- Python, numpy, Pillow, gcc or a built `cast.exe` on Robb's PC; whether the PC's ui-probe key matches
  `ci/ui-probe/out-key.pub`.
- Whether the UI pass (branch `claude/ui-pass`, running 2026-12-12) is merged before this session starts. It
  changes the kit menus (Farming's `IsleMenus` included) and adds `JournalBook`; start from `origin/main` after it.
