# Farming Isle (Brightwater Steps): generator

Our own Farming Isle, made from code like the Mining Isle (`AetherionMining/tools/isle/`) and Morningbell. It
replaces the bought Eldervale schematic in place (main world of mmo-r, the old footprint, the pad's landing spot
unchanged). Design and decisions: `docs/farming/DESIGN.md`; the work order: `docs/farming/HANDOFF.md`.

State 2026-12-12: **only built, nothing live.** No server has seen it. The Java side (gates, strand stages, new
crops on the isle, the lesson's new home) is not written; see "Left for the systems round" below.

    python isle.py <out>        # <out>/dump (blocks + palette + marks) and <out>/isle.json (fields, flights, marks)
    python check.py <out>       # paths, closed terraces, water for every field, people, the landing (exit 1 if not)
    python views.py <out>       # <out>/shots: oben, anflug, iso, rundgang (needs the client jar and the caster)
    python places.py <out>      # <out>/config: the Farming plugin's config sections, written from the isle
    python export.py <out>      # <out>/stage: the isle's chunk sections from y 64 up, decor.json, manifest, the tools
    python graft_selftest.py <out>   # export + a rehearsal of graft.py on a made-up world (exit 1 if not)

`views.py` needs a 1.21.1 client jar (`MC_CLIENT_JAR`; it also looks for `client-1.21.1.jar` beside the clone) and
the compiled ray caster of the Morningbell toolkit (`gcc -O2 -fopenmp -o cast cast.c -lm` in
`AetherionTutorial/tools/isle`; `ISLE_CAST` points at another binary). Python needs numpy and Pillow.

| File | What it makes |
| --- | --- |
| `isle.py` | the ground: outline and underside, benches and their dry-stone walls, the stream and its falls, the Steps Road and its flights, field bands with ditches and crops, woods, the orchard, meadows; the rules (`guard`) |
| `farmkit.py` | the farm's materials (fieldstone, cream plaster in an oak frame, thatch, red tile, boards), lamps, props, and the blocks that stand in for props in the preview |
| `town.py` | the houses: Harvest Hall, two cottages, Market Barn, Oven House with its wheel, Hive Lodge, hay barn, Tobias's shed, Old Granary, the Mill, the walled plot kept for the glasshouse |
| `works.py` | the landing stage, the terrace gates and sluices, the well, the spring, the wart cellar, road lamps, scarecrows, field signs, ricks, skeps |
| `check.py` | the checks |
| `views.py` | the preview pictures in the game's light |
| `places.py` | the plugin's places, written from the marks |
| `export.py` | the stage: region files with the isle's sections, `decor.json`, `manifest.json` (cut height, hash) |
| `graft.py` | puts the stage into a world in place, keeps everything below the cut; backup and rollback (standard library only, uses the Mining Isle's `swap.py`) |
| `graft_selftest.py` | the rehearsal on a made-up world |

The houses use the Mining kit's `Hall` (`AetherionMining/tools/isle/kit.py`) with the farm's materials; `isle.py`
puts this folder first on the path, because the Mining Isle has a `town.py` and a `works.py` too.

## Shape

The swap box is x -496..-113, z 416..783, y 56..199 (chunk-aligned; it covers the old Eldervale footprint and ends
west of the Mining Isle's chunks, which begin at x -112). The isle is about 285 x 305, centre -300 / 620. No rock
lies below y 66, so the swap can cut the chunks at y 64 and leave what is under the isle alone.

| Terrace | Ground block (stand one higher) | Gate (the road's flight) | Opens at | Crops |
| --- | --- | --- | --- | --- |
| T0 The Landing | 106 | | | wheat |
| T1 Goldacre | 113, 115 | z 536 | Farming 5 | wheat, carrot |
| T2 Rootsteps | 122, 124 | z 589 | Farming 12 | potato, beetroot |
| T3 Canewater | 131, 133 | z 647 | Farming 20 | cane, pumpkin, melon; Nether Wart in the cellar |
| T4 Springhead | 140 | z 699 | Farming 30 | a show field of the four field crops |

One table holds all of it: `BENCH_U`, `BENCH_Y`, `TERRACES` in `isle.py`. A terrace is a height band: a crop's y
says which terrace it grows on.

## Rules the shape follows

- **The valley opens north.** The pad's arc comes from the north (Clucksworth), so the landing stage is the isle's
  prow: open sky over it, nothing higher to its north, no tree within reach (`check.py`, check 5).
- **One road.** The Steps Road runs from the landing to the mill, three wide, half a block per block up every wall.
  Every house, person, gate, sluice and field hangs on it (check 1); marks `path_NNN` every six blocks.
- **Terraces are closed.** The walls between terraces are seven blocks, the walls between a terrace's two benches
  two (stone steps where a field way meets them). With a gate's flight blocked, nothing above it can be reached
  (check 2). So a plugin that holds the flight holds the terrace. Nothing climbable hangs on a wall (no vines).
- **Water.** The stream is still water three wide with falls at every wall; ditches one wide run along every field
  band. Every farmland block has water within four blocks on its own level (check 3; `isle.drain` turns rows a
  ditch no longer reaches back to grass). The edge fall lands in a hanging pool under the isle's edge, so it does
  not run on into whatever lies below.
- **Crops are counted.** Every block the Farming plugin harvests (`Crops.TYPES`) is noted when a field sets it;
  `guard` stops the build when one stands anywhere else, when a block the Mining plugin mines in the main world
  (`stone`, `deepslate`, ores, mineral blocks) is used, or when a vanilla work block or light stands as scenery.
- **Lamps are props.** The pieces write a lantern where a lamp belongs; `own_lamps` turns each into a lamp prop
  with a light block in its cell. `farmkit.standins` puts blocks back for the preview only (`--export` skips it).
- **People** are marks (`elsie`, `pip`, `hattie`, `bram`, `marta`, `old_wren`, `gus`, `tobias`, and the two new
  ones `miller`, `cellar_keeper`), each with free ground and twelve blocks to the next (check 4).
- Fall damage is vanilla: a wall hurts, the isle's edge kills. No rails, no fall protection.

## The places (`places.py`)

`<out>/config/farming-config.yml` holds whole top-level sections for `AetherionFarming/config.yml`; `places.md` is
the same as a table. Nothing is in the jar's config yet (the Java side of the terraces comes first). To put it in:
`python ../../../AetherionMining/tools/isle/apply_config.py <config.yml> <out>/config/farming-config.yml`.

| Section | What changes |
| --- | --- |
| `bird-scare` | the isle's zone moves to the new isle (middle and reach of the footprint); every other key as in the jar |
| `farm-isle-footprint` | the box round every block of the isle |
| `farm-island` | only `island-exit`: the landing, facing up the valley (yaw 180) |
| `farm-isle-plots` | 11 landmarks, 2 waters, 11 fields (one per terrace and crop). The ids `harvest_hall`, `market_barn`, `oven_house`, `hive_lodge`, `old_granary` are kept. A field is a curved band, so it is covered by many circles of 6 (`cover` in `isle.py`); `places.py` runs the plugin's own lookup over every plant and stops if the circles do not fit (today 93 % of the plants stand in their crop's field, 4 % in a landmark's circle, none in no place) |
| `isle-cast` | the eight presets on their new places, plus `miller` and `cellar_keeper` (no `IsleRole` yet) |
| `farm-terraces` (new) | per terrace: name, level, crops, `crop-y` and the height band, box, gate, foot, the flight's box, sluice and its water cell, every field with crop, y, box and plants; the lesson's field; the wart cellar's box and stair |
| `farm-isle-scarecrows` (new) | where a scarecrow prop stands, with its field |

A plot is circles on the map and knows no height: the wart cellar lies under the Old Granary and is part of that
place. Terraces overlap on the map too (they are horseshoes), so the Java side should tell them apart by `crop-y`
or the height band, not by the box.

## The stage and the graft (`export.py`, `graft.py`)

The Mining Isle's `swap.py` replaces whole chunks down to y -256. This isle hangs in the sky over the mainland, so
`graft.py` works inside each chunk: below the cut height (y 66, the isle's lowest block) the live chunk stays block
for block, with its block entities, entities, points of interest and props; from the cut up the stage replaces
everything (the old isle goes, air where the new one has nothing, up to the top of the world). Chunks outside the
grid are carried over byte for byte. It grafts everything in memory first and writes only if every chunk is safe
(there, fully generated, the same data version); every file it changes goes to the backup folder first, and
`--rollback` puts them back.

**What the live round found (2026-12-12):** there is no mainland under the isle. The box was void around the old
Eldervale isle, and that isle was one piece from below y 30 up to y 199, so no cut at y 66 could part anything. The
round's `deploy/farmisle/farm/survey.py` reads the box and tells ground (joined to a block at or below y 40) from free
pieces. If no block lies on the box's north, south and west edges and no piece besides the largest is bigger than 5000
blocks, the whole box goes: the cut is the world's bottom (`--cut -256`). Otherwise it looks for a flat cut between
ground and free pieces. On mmo-r it found the whole box. The rest of this section is Fable's plan from before that
survey.

The dry run prints how many live blocks lie on each height round the cut. **The mainland's top and the old isle's
underside must show a gap that holds the cut** (`--cut <y>` moves it down, never above y 66). If the mainland under
the isle reaches y 66 or higher somewhere, or the old isle hangs lower than that, the cut does not fit: stop and
decide there, do not guess. That survey on the real world is the first step of the live round and has not been
done: only the made-up world of `graft_selftest.py` has been grafted (552 chunks, every block read back, refusals,
rollback). Not known from here either: whether the pad's arc from the mainland clears the new isle, and what else
stands in the sky inside the box x -496..-113, z 416..783 (it would be removed).

## The systems round (Opus, 2026-12-12)

Done in Java: the four terrace gates (`isle/Terraces.java`: a Farming level per terrace, the sluice opens when the
player walks to it, a step `gate_<terrace>` in the profile; below the level the flight sends you back to its foot),
`FarmAccess` stage methods (`farmIsleSpot`, `terraceLevel`, `terraceOpen`, `farmIsleStep`, `farmIsleAmount`,
`prizeCropsCarried`), Strands FA3..FA7 (Quests `Strands.farmIsle`: Goldacre, Barnstorm Rake, Rootsteps, three
Compressed Wheat for Bram, Canewater, a Prize Crop for Gus, Springhead, The Haymaker; amounts and pay in
`farm-strand`), the lesson on its new field (mark `lesson_field`), Nether Wart, pumpkin and melon on the isle, orders
only from terraces the player has opened, the miller and the cellar keeper with painted skins, a quiet-particle zone
over the footprint, the Atlas book (`/brightwater`, Atlas › Farming Isle) and the minimap sheet `farm_top`
(`AetherionItems/tools/gen_minimap.py --farm <isle.py output>`). A new `farm-terraces.layout` wipes old plot and
step data and moves every NPC to its preset once (no migrations before the beta).

The sails and the wheel turn since 2026-12-12 (Core `WorldDecor` + `PropSpin`, keyed on cmd 8484 / 8485, config
`decor.spin`). The live swap round: survey with the dry run
of `graft.py`, the pad's arc, backup, graft, the config from `places.py`, the pack with the farm props.
