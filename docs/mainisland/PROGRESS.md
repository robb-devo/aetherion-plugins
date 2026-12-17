# Main island rebuild: progress

Branch `claude/mainisland`. Nothing here is live. This file is kept current after every push so another session can
take over. The brief is `HANDOFF.md`; the generator is `AetherionHub/tools/mainisle/` (its `README.md` says how to
run everything, `BUILDS.md` whose builds are in it). **The island is finished and staged; what follows it is in
`OPUS.md`.** The design as built: `DESIGN.md`; the old island measured: `ANALYSIS.md`; sources: `REFERENCES.md`.

## How to build and look

```
cd AetherionHub/tools/mainisle
export MC_CLIENT_JAR=<client assets jar 1.21.1>           # only for pictures
python3 isle.py <out>                                      # the whole island (about 90 s without districts)
python3 isle.py <out> --window -112 -288 143 -33 --bare    # only the capital, no woods (about 25 s)
python3 isle.py <out> --window -96 -432 175 -225 --bare    # the harbour below it
python3 isle.py <out> --window -160 -528 175 -321 --only shore   # Gullrest and the Seawatch Light
python3 isle.py <out> --window -32 32 143 287 --only mine,leaps --bare          # Southridge
python3 isle.py <out> --window -320 32 -113 287 --only farm,leaps,bridges --bare   # Clucksworth
python3 isle.py <out> --window 144 -304 335 -161 --only timber,leaps,bridges --bare   # the timber yard
python3 isle.py <out> --window -256 -272 -145 -177 --only bridges --bare        # the Tarn, its falls and bridge
python3 isle.py <out> --window 128 0 575 335 --only border,waste,crypt,lastgate   # the Borderlands, reach, causeway
python3 demo.py <out>                                      # the building kit's test street
python3 check.py <out>                                     # the rules, on what isle.py wrote (about a minute)
```

`isle.py` writes `<out>/dump` (the blocks), `isle.json` (marks, lamps, notes, falls), `fields.npz` (height, road
heights, use codes, the tree wood), `decor.json` (the props, as AetherionCore's WorldDecor reads them, and the
seats) and `props.json` (the same props with what each one is, and the placement's report). `check.py <out>` must end with "0 red" before a push; its header lists the
checks, and `check.stage_room()` is the test for an NPC's spot (use it to find a spot: scratch finder in the log
below).

`views.py` renders pictures from `<out>/dump` (`look`, `iso`, `top`, `named`): blocks only. `propview.py <out> look
x y z tx ty tz` (or `set <name>`) lays the props of `decor.json` over the same picture, hidden where blocks stand
before them: use it for anything a visitor would see, a town without it has no lamps, signs or stalls. The trees and rocks come from licensed
packs that are not in the repository (`BUILDS_TO_FETCH.md`, later `BUILDS.md`); without them the island builds bare.
`MAINISLE_TREES` and `MAINISLE_ROCKS` point at the unpacked packs.

## Modules

| file | what it holds |
|---|---|
| `plan.py` | every coordinate: frame, coast, rivers, roads, districts, wall, gates, pads, spawn |
| `land.py` | 2-D fields: height, water, roads, use codes |
| `fill.py` | blocks from the fields: rock, soil, falls, the underside |
| `flora.py` | trees and rocks from the packs, ground cover, small garden trees made here |
| `kit.py` | the building kit: wings, framed storeys with depth, jetties, roof profiles, dormers, chimneys |
| `town.py` | the town planner: streets, squares, lots along frontages, yards, paving, ordinary houses |
| `ramparts.py` | curtain wall, towers, gatehouses |
| `civic.py` | Lullvane's special buildings |
| `capital.py` | Lullvane: streets, plots, court, market, gardens |
| `ships.py` | thebigbaron's ships: cleaned, split, set on the water with a dry hold |
| `harbour.py` | Anker Harbour: quay, pier, Great Crane, warehouses, fish hall, ramp to the Harbour Gate |
| `shore.py` | Gullrest (fishers' hamlet) and the Seawatch Light |
| `mine.py` | Southridge: mine yard, cutting and adit, tunnel, ore hall, shaft and headframe, miners' row |
| `leaps.py` | the four Leaps: stone piers over the rim with the pads, the guides' shelters |
| `farm.py` | Clucksworth: barn, stable, stock pens, farmhouse, cottages, Lark's, water mill, windmill, fields |
| `timber.py` | the timber yard in the Eastwood: sawmill, office, lodge, log decks, sawpit, the Cut, the Forager's hollow |
| `bridges.py` | the six bridges of `plan.BRIDGES`: humped stone arches for roads, timber bridges for paths |
| `border.py` | the Borderlands' wall: the Long Watch (two runs, 13 towers), Vex's Gate, the Mustering Yard, Cinder's camp |
| `waste.py` | the waste along the King's Road: Steel Field, Rite Ring, toll house, Ribcage, Black Teeth, Holdout, King's plinth, shrine, the 16 sites |
| `crypt.py` | the Sinkhole and the Crypt under it: the Descent, Rotunda, nave with the King's tomb, galleries, bone chapels, Long Rows |
| `lastgate.py` | the Last Gate (ruin), the reach's moorings, the King's Causeway to the Veil Quay |
| `colosseum.py` | the Colosseum: an eight-sided arena (podium, rows, roofed gallery), the Lists, the Proctor's box, the forecourt |
| `wilds.py` | the mountain's summit (the High Bell) and the wild places: Tarn toll, the Veil and its grotto, Moss's glade, the Greenwell, the Sedge, the Old Mead House, the mere's jetty, signposts |
| `streetlife.py` | what a town sets before its houses once they stand: tubs, troughs, casks, benches, trade signs, awnings, stores against blank walls, lines of pennants and washing; all optional notes for `props.py` |
| `dress.py` | the last pass before the props: water held, loose sand firmed, every lamp mark seated (wall, post, chain), arrival marks set on the real floor |
| `interiors.py` | the rooms inside: every building one can enter furnished by its role (home, shop by its trade, inn, warehouse, library, forge ...) with the props of `AetherionItems/tools/interior_props.py` (8800..8851); a closed upper storey shows one piece through a window |
| `props.py` | every lamp mark and every note becomes a prop of the pack (lamp families per district, signposts along the roads, seats, light blocks, barriers, posts); nothing may stand in a talk room, on a road or in a block |
| `propview.py` | pictures with the props in them (the caster's depth picture + the models' faces) |
| `check.py` | the rules as a program (blocks, felling rule, water, roads, NPC stages, lamps, marks, arena, pet zones, props) |
| `rockwork.py` | built rock (outcrops, spires, hewn standing stones, skerries) in strata, for one spot each |
| `districts.py` | the list of districts `isle.py` runs |
| `isle.py`, `views.py`, `planview.py`, `assets.py`, `surveyload.py`, `demo.py` | driver, pictures, loaders, kit test |

## Done

- Step 3, the people and the side quests' places (this push). Every NPC id of the live game that lives on the island
  has a stage now (55; `check.ROSTER` is the list), each with the talk UI's room (`check.stage_room`: floor, four
  of air, three clear cells to each side, three of floor before it, no lamp or prop in that space) and twelve
  blocks from the next.
  - Lullvane (`capital.CAST`): `bench_cynic` on the court's north bench, `liquidator` at the Crystal Desk at the
    bell tower's foot, `isle_clerk` (Deed) in the hall's south yard, `trader` and `gear_trader` before their market
    stalls (the stall notes carry `npc`), `lost_tourist` under the market cross, `bookie` behind the casino in
    Smith Lane, `fence` at a back door in Tanners' Lane; `auction_house`, `bazaar`, `booster_tutor` are the live
    ids of the Exchange's two halls and Temper. Marks `spawn_capital`, `market_cross`, `fountain`, `bell_hall`.
  - Anker Harbour: the High Street's ramp runs straight on the gate's axis now (x 32); the **Gate Belvedere**, a
    bastion on the scarp east of the ramp's head (stage `painter`, notes `easel`, `paintbox`, `spyglass`, `nest`;
    marks `belvedere`, `vista_harbour`); three real bells for the errand of the three notes (`bell_wharf` on the
    pier, `bell_tower` and `bell_high` on the harbourmaster's turret); marks `lamp_round_square|pier|fish|yard`
    (four lamps the lamplighter's round lights), `fish_hall`, `shipwright`, `spawn_harbour`.
  - Wilds: the **Whisper Shrine** at the end of `shrine_path` (-306, -370): seven standing stones, a stone canopy
    with a bell, three elder trees (marks `whisper_shrine`, `bell_shrine`, `paint_stone`, `spawn_whisperwood`);
    the road mender's pitch at the Crossways (stage `dust`); the beekeeper's out-yard on the mere path
    (`hive_yard`); a cairn on the summit path's shoulder (`shoulder_cairn`, `vista_shoulder`); `glowcap_0..2` on
    three great caps of the Capwood; `spawn_*` marks for every travel point of the Hub.
  - What these are for (Opus re-points them): `IsleErrands` (nine side quests bound to old coordinates),
    `IsleCast.SEATS` and its FINGERPRINT (three old harbour blocks), `IsleRounds.ROUTES`, the Hub's travel points
    (`HubService.ensureDefaultSpawns`; Ore Ridge is one with Southridge now: mark `spawn_ore_ridge`).
- `check.py` and what it found (all fixed, 29 of 29 green):
  - **The felling rule is wider than the handoff says**: besides logs, a falling tree clears every wooden fence,
    gate, stair, slab, trapdoor, sign and ladder that touches its wood (26 cells round) or its crown (a face),
    and brings them back with the tree. So `flora.guard` keeps trees one block off those too, the packs' own twigs
    (fences) are recorded as tree wood (`flora.grown`, saved as `trees` in `fields.npz`), and `check.py` tells a
    tree's wood from a building's by that record. Mushroom stems count as logs, azalea, mangrove roots, vines and
    glow lichen as crown.
  - Roads: 2-block steps at all four town gates (the gate roads are pinned to the terrace from the wall's apron
    on), 315 cells of junction steps island-wide (`land.settle_roads`: roads agree with roads, paths join them
    within a block, the ground beside follows), a cottage of the miners' row on the south ring street, the
    Greenwell's path through the windmill's foot, a lamp post on the mine road at the Colosseum, branches and
    roots in the head room (`flora.browse`: 4 clear over roads and streets, 3 over paths).
  - Stages: seven of Lullvane's were noted at the floor block instead of the feet; three pairs stood closer than
    12; the tollkeeper, rivet, the fisher, the proctors (on the road's edge) and others moved or got room.
  - Water: 105 cells of the lower sea had air beside them under the cliffs' overhang (`dress.hold_water`).
  - Lamps: 58 marks sat in a block or had nothing to hold them (`dress.settle_lamps`: a wall lamp sits one cell
    out from the wall its `back` points at, a post lamp on the block under it, a hanging lamp under the block
    over it, with a chain of up to 14 if the ceiling is higher).
  - The Colosseum's set-back ring (35 out) is checked as level and empty; the proctors' props keep off it.
  - Pet zones: the strict areas cover the stacks and skerries off the rim as well (16 circles).
- Step 3, the habitat map (commit fae441a): `plan.HABITATS` (28 disks of 12 kinds, each on ground of its kind;
  `check.py` measures it), `plan.STRICT`, the Capwood (11 great caps round the Forager's hollow, `flora.great_cap`)
  and the Toadstool Ring in the Whisperwood, flower meadows painted where the meadows are.
- Step 0-1: research, masterplan (pictures in the project files, `mainisland/status/`).
- Step 2: landform, rivers, falls, main roads, woods, rocks, ground cover.
- Step 3, capital Lullvane (terrace y 77, wall with 12 towers and 4 gatehouses): street grid, 88 houses, Ledger
  Hall with the bell tower, Exchange, Counting House, casino (wall map panel), library with the Deepgate,
  storehouse, inn, forge with stable, Ledger's Court with the fountain, Anchor Market, wall walk, gardens, orchard.
- Step 3, Anker Harbour (flat y 64, water from z -303): masonry quay with fender piles, main pier (arrival), Great
  Crane with a passage, six warehouses, fish hall, harbourmaster's house, tavern, shipwright's shed with a hull on
  the stocks, Ropewalk, walled ramp to the Harbour Gate, rock scarp under the town wall, five ships (carrack, cog,
  two caravels, longboat). West of it Gullrest (9 cottages, smokehouse, jetty, boats); on Seawatch Head the light.
  Stage notes for all 15 harbour NPCs.
- Step 3, Southridge (mine yard y 80 on the mine road): Shift House (foreman), Weigh House (quarry_broker), assay
  office (ore_ledger), sorting shed, cart shed, spoil tip (slag_poet), the cutting and the adit, a timbered tunnel
  with a cart track, the gallery over the ore hall (floor y 76, about 1,150 ore blocks in stone walls), the shaft up
  to the headframe on the hill, five cottages. Marks: `mine_mouth`, `ore_hall`, `shabby_mine` (zone), `headframe`.
- Step 3, Clucksworth (plain y 70 on the Millrace): great barn with the wagon porch, stable (farmer), eight stock
  pens (`pens` mark: name, animal, count, centre, radius 2.5), farmhouse, five cottages, Lark's house and paddock
  (lark), water mill (note `waterwheel`: the spinning wheel prop 8485), windmill on the foothill (note `windsails`:
  prop 8484), Clucksworth Green, eight fields of real crops between ditches and hedges, an orchard. Stages: farmer,
  lark, pet_scout, chicken_keeper; farm_isle_guide stands at Farmer's Leap.
- The four Leaps (`leap_<isle>` marks: pad box, landing, target). Miner's Leap has the Surveyor's hut.
- Step 3, the timber yard (y 70, north of the timber road at the Eastbrook): the sawmill (wheel house with a walled
  race, note `waterwheel`; the open saw hall with the log slip), the Timber Clerk's office (timber_clerk), the
  Lumberjack's lodge, a hand-built log cabin (lumberjack), five log decks, the sawpit, the gate; south of the road
  the drying yard with the seasoning shed (y 71). Up the road the Cut (stumps, felled trunks; mark `the_cut`) and
  the Forager's hollow with its great mushrooms (mushroom_forager; mark `foragers_hollow`).
- The bridges (`plan.BRIDGES`, mark `bridges`): Bellwater Bridge, Sawyer's Bridge and Millrace Bridge in stone,
  Eastbrook Footbridge, Tarn Bridge and Miller's Bridge in timber. Each road crosses on a straight east-west
  stretch (four points in a line in `plan.ROADS`); `land.lay_roads` lifts the deck over the water and ramps up to
  it; `bridges.check(g)` lists road cells over water that no bridge of the plan carries (must be empty).
- The paths at the Tarn: the valley path now climbs east of the falls to the tarn's east shore; the whisper path
  crosses the outflow on the Tarn Bridge above the falls and meets it. The bloom path ends at the Eastbrook
  Footbridge; the way through Bloomfield (`bloomfield_way`) starts at the bridge's far end.

- Step 3, the Borderlands (wall corner x 128 / z 4, ground about y 67-70, savanna biome; commits 33370bf, 1b3f6dd):
  - The Long Watch: a curtain wall in two runs (north along z 4 from the corner to the east rim, west along x 128
    to the south rim), 13 towers, merlons towards the waste. Vex's Gate at (162, 4): two hoarded towers, gate five
    wide and six high. Inside it the Mustering Yard (level y 70, breastwork ring of radius 26.5 round Vex at
    (169, 22); watch house, Vex's post, well, the watch's graveyard). Cinder's camp under a rock at (141, 66).
    Stages: `vex`, `ash_scout`. Marks: `vex_gate`, `spawn_borderlands`, `watch_graves`, `cinder_camp`.
  - The King's Road (a ruined road, `plan.ROADS["kings_road"]`) from the gate south-east to the Last Gate. Along it:
    the Steel Field (184, 104), the Rite Ring (228, 98: sunken paved floor of radius 11.5 at y 67, rim y 69, the
    powder altar in a glass ring with `light[level=12]` over it, eight standing stones, a trilithon; stage
    `rite_keeper` at (210, 93)), the toll house (243, 122), the Ribcage (the road runs under eight pairs of ribs on
    x 254 from z 160 to 196; skull at (272, 148)), the Black Teeth (190, 198), the Holdout (204, 232), the King's
    plinth (302, 232), the wayside shrine (330, 246). Marks for all of them, `wreck_0..7` and `memory_0..7`
    ([x, y, z, yaw]; Opus places the props there), `altar`, `rite_floor`.
  - The Sinkhole (296, 176, radius 11) and the Crypt under it (floor y 36, nothing above y 52, so the code's
    CRYPT_CEILING_Y 55 can stay): the Descent (a stair in half steps round the hole from the rim to the west door),
    the Rotunda (open to the sky through the hole, twelve columns, six tomb niches), the nave east to the King's
    empty tomb before three barred lancets in the cliff, the galleries north and south with tomb bays, a bone
    chapel at each end, the Long Rows back to the nave (no dead end). Marks: `sinkhole`, `crypt_gate`, `crypt`,
    `kings_tomb`, `veil_window`, `crypt_zone` = [x1, z1, x2, z2, ceiling y].
  - The Last Gate at (352, 256): the same gate as Vex's, in ruin (north tower stands broken, the arch hangs to its
    keystone, the south tower is a stump in its own rubble); the road keeps four clear cells. Beyond it the ground
    is heath (`g.heath`), no dead wood, no monsters meant there (ground table: code 0).
  - The King's Reach: the road falls to y 48; at the tip the moorings (paved quay, five bollard footings with cut
    chains: notes `bollard` kind great; two broken jetties), two pylons at the causeway's head.
  - The King's Causeway (`plan.CAUSEWAY` = x 489..557 on z 321, deck block y 48): five arches on four skerries,
    parapets, a lamp pedestal on every pier, the third crown patched in timber (x 521..526). It ends on the Veil
    Quay's own landing (west edge x 558, y 48, z 318..324). The islet's box (x 557..) is not ours: the only cells
    written inside it are the deck's last row at x 557 (mark `causeway_stitch`), and export must write them only
    where the islet has air. The islet's landing has a one-block slot at x 562 (two deep): tell Robb, or fill it.

- Step 3, the Colosseum (commit 6bc5b1f): an eight-sided arena of pale sandstone on a level apron (y 85 to stand
  on) between the mine road and the Long Watch. Pad in the middle of the sand at `plan.COLOSSEUM` = (89, 196),
  sand y 83 to stand on (two steps down from the apron). Four arcaded sides (three arches in two storeys and an
  attic) and four closed, fluted ones with a statue niche; a grey podium five high with a gate on each axis and
  four barred beast pens; five rows; a roofed gallery on a colonnade; an ambulatory under the rows. West, the
  Lists: a gatehouse under a slate roof (portal five wide and eight high on the riding axis, two stairs, the
  heralds' hall with a balcony to the forecourt and a loggia over the rows). East, the Proctor's box under a
  striped canopy. The forecourt lies across the mine road: stages `arena_proctor` (north of the axis) and
  `sphere_proctor` (south), both outside the set-back ring. A round drum was tried twice and dropped: at this
  radius the pixel circle turns every cornice into a sawtooth.
  Marks: `colosseum_pad` [89.5, 83, 196.5], `colosseum_zone` [x, z, 32.5], `colosseum_ring` [x, z, 35.0, y 85],
  `colosseum_gates`, `colosseum_spawn`, `proctor_walk`. The server sets a player who has not been walked in back to
  RADIUS + 2.5 from the pad, so that ring must be open level ground: it is (a player's box fits at every angle;
  `check.py` will keep testing it). Opus sets `ColosseumArena` PAD to the mark and RADIUS to 32.5.
  The roads `arena_road` and `postern_path` are gone (the mine road passes the portal; the wall has one gate).

- Step 3, the mountain and the wild places (commit fce2f9e, `wilds.py`). Each is on a path and is the real ground
  of a pet habitat.
  - **The High Bell** on Mount Skyreach's summit: `summit_path` winds once round the crag to a walled plinth
    (y 204 to stand on) with a bell-cote under a slate spire (top y 222, the island's highest point). A real
    `bell` block hangs in it. Marks `summit`, `vista_summit`, `bell_summit`, `summit_glide`; note `plaque`.
  - **The Tarn toll**: the keeper's stone hut north of the Tarn Bridge's west end; stage `tollkeeper` (the "Bridge
    Troll") at (-209, -225), on a paved apron before the porch; notes `tollbar`, `tollbox`, `trollbones`, `trollprint`; marks `tarn_toll`, `troll_den`.
  - **The Veil**: the mossy dell at the foot of the Tarn's falls (centre (-175, -246)) and a grotto behind the
    curtain (floor y 93, entered by a cut along the cliff's foot on the pool's west side, a window to the back of
    the falling water); note `curio` name `veil_grotto`; marks `veil_dell`, `veil_grotto`.
  - **Moss's glade** in the Whisperwood, at the end of `hermit_path` (-290, -311): a boards cabin, a fenced herb
    bed; stage `hermit` ("Moss") in the glade's middle. The islet west of the rim is 60 blocks off and 30 lower:
    nobody lives there (renamed `wester_rock`).
  - **The Greenwell** in the jungle hollow (-336, 64): a warm spring's pool under an old mossy well-head, bamboo,
    orchids; end of `greenwell_path`.
  - **The Sedge** on the south rim (-203, 227): a marsh of mud, pools and mangroves (made here: stilt roots, lobed
    crowns), a boardwalk on piles from `sedge_path` to the Heron Stand; marks `heron_stand`, `vista_sedge`.
  - **The Old Mead House** above Mirror Mere (247..259, -147..-140) with a walled bee garden; stage `beekeeper`
    (her `IsleCast` group is eastwood), four `hive` notes (one empty: the runaway queen); the mere's jetty at the
    mere path's end (marks `mere_jetty`, `vista_mere`).
  - **Signposts** (note `signpost` with its arms) at 12 junctions, a bench at Whisper Cape (`vista_cape`), mark
    `crossways`.
  - Land changes that came with it: paths climb in stair blocks (`fill.steps`: wherever a path cell is exactly one
    higher than the path cell behind it); mountain paths are stone and gravel, not earth; snow keeps off roads;
    `land.PINNED_AT` pins a path's end to a height (the summit); the plate `tarn_shelf` is a ragged rock shelf in
    ledges that carries the Tarn's outflow to the falls; banks beside a fall step down raggedly; **water is held**
    (`land.finish`: every dry cell beside water is raised to at least the water's level, so no source block ever
    has an open side); trees keep off the very rim (their roots hung down the cliff).

- **The water's edge and the ground's faces** (2026-12-16): soil that would show its side is rock (`fill.ground`:
  below the cap a column is soil only where no neighbour's ground or bed lies lower, so banks are rock down to the
  bed); stretches of open bank lie level with the water as a shelf of gravel, mud and sand, the rest is a low lip,
  part grass, part stone (`land.finish` sets `g.shelf`, `fill.cover` the tops); the lakes have a one-deep wading
  rim; `flora.shore`: lily pads in drifts on the lakes, small dripleaf standing in the rim on clay, fern and long
  grass on the bank; shore stones (`rocks`, class `shore`); the ground mixes come in patches, no salt and pepper.
  No seagrass and no sugar cane (block rules).

- **The props** (2026-12-16, pushed in two steps): the main island's own family is
  `AetherionItems/tools/main_props.py`, 155 models on `turtle_scute` from cmd 8600 to 8754 (the first push's
  message says 163: wrong, it held 140) plus five bases (`shop_sign`, `banner`, `name_stone`, `name_board`,
  `name_plank`); `gen_world_props.py` builds them with the rest. Lamps for town, harbour, pit and farm (post, wall,
  hanging, standing), 16 trade signs with pictures, 22 signpost boards, cloths and crests, benches, tables, the
  yard, camp and waste pieces, a well, wagons with spoked wheels, and names cut in stone or painted on boards
  (a 5 x 7 pixel face: the six bridges, the four Leaps, "THE HIGH BELL", "THE WATCH PROVES ITS OWN").
  `props.py` places them at the end of `isle.py`: 865 props (418 lamps), 53 seats, the fullest chunk holds 20.
  What it sets as blocks is part of the world: a `light` block per lantern, a `chain` in a post, `barrier` in a
  big prop's body. Rules it keeps by itself, moving a thing aside by the least that does (the note or the lamp
  mark moves with it, `moved` in `isle.json`): not in an NPC's talk room (`props.Stages`: the plane at the NPC and
  the standing room before it), no foot, post or body on a road cell, no body in a block. The Colosseum's corner
  banners hang at 45 degrees on the slanting walls; timber bridges carry their name on a board on the rail.
  Clucksworth's mill got a race under its wheel (`farm.plan`, like the sawmill's); the sawmill's wheel is 6 across
  so its rim reaches the water. Far-seen props carry `view` 3.0 (banners, crests, statues, sails, the light).
  The ray caster got an optional depth picture (`CAST_DEPTH`, `AetherionTutorial/tools/isle/cast.c`) for
  `propview.py`.

- **The detail pass** (2026-12-16 afternoon, one push). What a visitor sees at street level:
  - Roofs (`kit.Roofing`): weathering runs along the courses (a few tiles in a row, more over the eaves) instead
    of blots; board roofs are one wood (`SHINGLE`: a darker board read as a hole, tried twice).
  - Lullvane's and Anker's paving has no gravel and no earth (`capital.PAVE`, `harbour.PAVE`); the mine's and the
    farm's yard is a quiet grey (`mine.YARDMIX`), earth only at its ragged rim.
  - Masonry windows have depth: a sloping sill and a lintel of cut stone (`kit.Building.dress`), ground-storey
    shutters; `dress.clear_shutters` takes shutters off again over road cells and in talk rooms.
  - 26 more props (cmd 8755-8780, 181 in the family): 12 trade signs with pictures (`sign_baker` ...), four striped
    awnings, `bunting`, `laundry` (one model stretched across a street: scale = span / 3), `flower_trough`,
    `tub_tree`, `tub_bush`, `pots`, `cask`, `case`, `rope_coil`, `banner_pole_town`.
  - `streetlife.py` reads the built town and leaves **optional** notes: `props.py` sets an optional note only where
    it breaks no rule and never moves it (`dropped` in `isle.json` carries the reason). Lullvane: 317 notes (57
    doors dressed, 26 trade signs, 12 awnings, 208 stores, pennants over the High Street, washing over the
    lanes); the town's standards before the hall, a tall banner on the bell tower, goods behind the market
    stalls. Anker: the old bower anchor on a stepped plinth as the square's monument, two fish-market stalls,
    nets and racks, benches, heaps of landed cargo along the quay behind the bollards, the town's standards.
    Villages (`streetlife.villages`: Gullrest, Clucksworth, Southridge, Eastwood): casks, benches, sacks, pots
    beside the doors, on grass and shingle as well; `props.weed` cuts what would grow up through a prop.
    The trades on the signs are invented street scenery: no NPC stands behind them.
  - Timber bridges (`bridges.timber`): stone abutments, cross beams on piles with knee braces, stringers, tall
    end posts (two carry the lamps), the name board on the rail. `check.py` checks the bridges from the marks now
    (`x1`, `x2`, `half` in `marks.bridges`).
  - Great mushrooms (`flora.cap_cells`): round in plan, red ones a dome with a hanging rim, brown ones a low
    table with a crown; old ones stand on a swollen foot (not beside the forager: `foot=False`).
  - `check.py`: 39 checks. New: no barrier or chain in the riding width of Lullvane's streets; optional notes
    that were left out are listed, not failed; a stage's plane ignores dropped notes (and `props.Stages.beside`
    keeps optional things out of that plane as the check reads it).
  - Numbers after this pass: 1,355 props (418 lamps), the fullest chunk holds 20 (limit 48), 62 seats.

- **The handover** (2026-12-16 afternoon, pushes f9bc451 to the last one on the branch). The island as a thing
  another session can put live:
  - The Leaps' pad floors are slime (the Hub launches only from slime inside a pad's box). `check.py` got `loose`
    (no piece hangs in the air unjoined; it found a wayside shrine 16 blocks up, the Ribcage's neck in pieces, the
    hull's ribs, the High Bell's spire cap) and `dress.sweep` (loose leaf crumbs). Lamps on the landing pier.
  - `places.py <abs out dir>` writes the config drafts into `out/config/` (21 files + `places.md` + `places.png`),
    each spot tested on the built blocks; it must end "0 bad" (323 lines). The plate's names share the whole
    island. Walking rounds for the 18 NPCs that had one (`quests-rounds.json`, every leg walked on the blocks).
    From the last read of the server's code: the Shabby Mine's area zone (the live `areas.yml` has none), the cell
    for the merchant's sample chest, the tier line's far landmark, the altar's boss ground, and the arrival film
    whole (lane, where the cog stops, quay line, the wharf bell, the spiral flown frame by frame against the dump).
  - `export.py` writes the stage (region files of every chunk of the cut box that is ours in whole or in part,
    `decor.json` with props, ropes and seats, a manifest). `graft.py` swaps the old island for the new one in
    place: dry run by default, `--apply` with a backup, `--rollback`; standard library only. `rehearse.py` proves
    it on a made-up world (18 proofs) and on the copy of the surveyed world (19 proofs). Mooring lines from the
    bollards to the ships are ropes in `decor.json`.
  - The wall map is painted from the grafted world (`worldtable.py` -> `AetherionItems/tools/gen_world_map.py`),
    the minimap has the island as six overlapping sheets (`gen_minimap.py --main`).
  - `deep_patch.py` puts a `*.patch.yml` draft into a live YAML leaf by leaf and leaves every other line as it
    was (tried on copies of the five surveyed live files; a second run changes nothing).
  - **The smith's anvil.** Quests `MountChain.findAnvil` looks for a real anvil block within 5 blocks of Temper
    for the shoeing scene, and Items opens the booster socket menu at a free-standing anvil. `civic.forge` sets
    one at his elbow on the apron before the porch (mark `forge_anvil`, 25 78 -93: one back and one aside, where
    the old forge had it, because the scene swings his arm where he stands) with the quench bucket, grindstone,
    work table, coal heap and a hitching rail as props. It is the one vanilla work block on the island;
    `check.py` holds it (exactly that cell, free-standing, at his elbow, behind his talk plane). No crafting table: the
    Journal opens the workbench.
  - `OPUS.md` (what is built, the live round in order, the rewiring file by file, what is retired, decisions
    taken without Robb, what nobody has seen in a client), `README.md` and `BUILDS.md` beside the generator,
    `DESIGN.md`, `ANALYSIS.md`, `REFERENCES.md` with the research notes in `research/`.
  - Numbers of the staged build: 510,463 columns of land, 51.2 million blocks, 1,363 props (422 lamp marks),
    73 seats, 6 ropes, the fullest chunk holds 20 props; `check.py` 42 checks, all green.

- **The interiors** (2026-12-17, branch `claude/mainisle-polish-interiors`). Robb on Lullvane and the harbour: "gibts
  quasi faktisch KEINE inneneinrichtung". Now every building one can enter is furnished, with props only:
  - `kit.Building.build` keeps a record of each building in `w.buildings` (role, district, `made_by`, storeys with
    floor, ceiling and room rects, doors with the cell before them, windows); a room built by hand calls
    `kit.record(...)` (the timber lodge). `isle.json` lists them under `buildings`, each with its `interior` report.
  - The role: `kit.Building.role` (town lots; civic: hall, bank or exchange, casino, library, storehouse, inn,
    forge, stable; farm: barn, mill, home, cottages; timber: sawmill, office, lodge; the Leaps' survey hut), else
    `interiors.MAKER` by the function that built it, else a lit house is a home. A home with a trade's sign at its
    door (street life) is that trade's shop.
  - `interiors.furnish` runs after `dress.sweep`, before `props.dress`: one piece a round per building, so every
    house in a chunk gets its first pieces before any gets its last; as many as the floor holds (`PER`, 9 cells a
    piece), small roles at most 4, warehouses 6 (the floor stays free for carts). A piece needs its cells free, a
    wall behind it where it has a back, its walk cells and every door's way clear, nothing before a window, no NPC
    talk room, nothing near a note another pass furnishes. Shops, workplaces and public rooms get a hanging
    lantern, grand rooms a chandelier. The kit's upper storeys are closed (no stairs): one piece (two in big
    houses) stands where a window looks at it, nothing else up there.
  - 52 models (codes 8800..8851) in `AetherionItems/tools/interior_props.py`, built by `gen_world_props.py`: each
    is one piece of furniture with its small things on it (a table with its bench and plates, a shop's shelves with
    the trade's wares), so a room is 4 to 6 props, and every face nobody can see is dropped when a model is built
    (`interior_props.hide`: undersides on the floor, faces on or in opaque elements; 14% of the quads). Every
    interior prop carries its own `view` (Core's WorldDecor reads it): 0.3, about 19 blocks, enough for the room
    and the street before its windows; up to 0.45 where a great room's far corner needs it (`interiors.view_in`).
    Seats only in public rooms (inn, tavern, library, hall, casino, lodge).
  - `check.py` `interiors`: no building one can enter without a piece on its ground floor (rooms their builder
    furnished, or too small for one, are listed), no piece in a door's way, on a stair, before a window or on
    nothing; the counts by role and the most in one chunk.
  - Numbers (full build of 2026-12-17): 806 interior props in 167 of 182 buildings (4.8 a building: homes 4.2,
    shops 5.3, inn 15, library 13, tavern 13, warehouses 8), 100 seats among them, 123 pieces in upper storeys;
    2,171 props in all, the fullest chunk holds 27 (15 of them inside, limit 48); `check.py` 56 checks, all green.
    What a client draws of the interiors from one spot: about 3,900 quads on average, 13,200 at the most (in the
    capital's densest street), half of what the first cut (view 0.4, every face) had.
    Pictures: `mainisland/polish/interiors/` in the project files.

## Next

Nothing is left for the builder. In this order:

1. Robb looks at the pictures (`mainisland/status/` in the project files) and says what he wants changed.
2. Opus takes `OPUS.md`: code and config on a branch, then the live round on Robb's typed go.
3. Seen and left (small, none blocks the round): the mine yard's edges (a wall or fence), single bank blocks beside
   the mill, the straight east rim of the Borderlands, rim boards crossing red roofs where wings meet; the
   inscription at the Last Gate (302 72 236) and the toll board (241 71 126) carry the plain bronze `plaque`
   without words; the upper storeys of houses are closed (no stairs), furnished only where a window looks in.

## Things a successor must know

- On mmo-r stone, deepslate, ores and metal blocks are minable: scenery uses andesite, tuff, cobblestone, bricks.
- In the main world any log cluster touching leaves is a fellable tree: building timber never touches leaves.
- Furniture, lamps, stalls, signs are props, never blocks. The kit leaves marks (`w.lamps`, `w.notes`) for them.
- NPC spots are notes with key `stage` (name, facing); spawn is `plan.SPAWN`, facing Miss Ledger before the hall.
- A new road goes into `plan.ROADS` and into the `order` list in `land.lay_roads`. A plate's blend width is set in
  `land.shape` (wide for Clucksworth and the timber yard, or the hill beside it turns to bare rock).
- Foot paths are graded twice: with the roads (`land.lay_roads`), then again on the ground the districts left
  (`land.grade_paths`, between `districts.plan` and `land.finish`): a knoll raised after the roads had left its
  path in a trench. A new path also goes into `land.PATH_ORDER` (trunks before the paths that leave them), one that
  must end at a built height into `land.PINNED_AT`. A path's steps are rows of stairs across it (`fill.steps` reads
  `g.path_axis`); a footbridge's deck is levelled there too. `pathscan.py <out>` lists every fault a walker meets.
- A wheel on a wall is a note `waterwheel` with `face` (the wall's outward side); the axle runs along it.
- Decisions D1-D4 and D6 were taken as recommended (no answer from Robb): old names kept, Borderlands rebuilt.
- Rooms are furnished by `interiors.py` from the building records (`w.buildings`, `kit.Building._record`). A new
  building type sets `role` on its `kit.Building` (a key of `interiors.ROLES`, `shop:<trade>` for a shop); a room
  built without the kit calls `kit.record`. A note in a room (a desk, a stall, a scale) keeps the pieces two cells
  off (`SMALL_NOTES` one): its builder furnished that room. Budget: `PER`, `SMALL`, `MOST`, and `BUDGET` per chunk
  with every prop already there; `VIEW`, `VIEW_MOST` and `view_in` set the interior props' view range. Only a
  texture in `interior_props.OPAQUE` hides the faces behind it (add one there only if it has no see-through
  pixel). `check.py` fails a room one can enter that has no piece.
- `flora.guard(w)` remembers all timber set so far (and wooden fences, stairs, slabs, trapdoors, signs); trees
  planted afterwards keep two blocks (one block) away from it. Call it again after a district added timber and
  before planting. Wood set by hand for a tree is told to `flora.grown(w, x, y, z)`.
- A stage note's y is the NPC's feet (the first free cell), never the floor block.
- A lamp mark is where the light is; `kind` and `back` as in `dress.py`'s header. Put it where its kind can hold.
- Roads that end at a town gate are pinned to the terrace height in `land.PINNED`.
- The ore hall's rock is stone on purpose (mined and grows back on mmo-r); its floor and timber are not minable.
- The fields are farmland with grown crops (AetherionFarming protects and replants them).
- Server constants that live in code, not config (`MobZoneService`, `BorderlandsGround`, `ColosseumArena`,
  `PatrolWrecks`, `QuestHint`, `WildlifeLooks`, `BossGrounds` ...): the new values are in
  `out/config/items-constants.json` and `OPUS.md` section 3; `places.py` writes the Borderlands' ground table.
- Lamps in the Borderlands: none work (notes `deadlamp`), except the watch's at the gate and yard, the Crypt's, and
  the causeway's (kept by whoever keeps the crossing).
- Paths behind the wall are trodden earth, not paved (`fill.cover`). Rocks never hang over the rim (`flora.rocks`).
- A cove (`land.shape`, "bite") can run parallel to the rim and cut a rift: a calm point there removes it (the two
  by the Holdout, the two behind the Colosseum: without them a cove cut into the arena's apron).
- For pictures of rooms: `views.light(<out>/dump)` first (the lamps' `light` blocks are in the dump since the
  props are placed), then the shot.
- Water wheels and the mill's sails turn by their cmd (Core's PropSpin, `decor.spin`: 8484, 8485): every copy
  turns the same way. Look at both wheels in the game; a wheel turning against its stream needs a per-prop sign.
- A prop that must stand in blocks on purpose is named in `props.IN_BLOCKS`, one that belongs on a road in
  `props.ROAD_THINGS`; a new note key needs a line in `props.SIMPLE` (or a method) or it is a declared marker in
  `props.MARKERS`. `check.py` fails on a note without a prop.
- To look at later (detail pass): roads look patchy at close range inside yards (soft edge mix), the mine yard's edges (a wall or fence), the Leaps' gates, the ramp's parapets, the scarp under the north wall (buttresses), lamps.
- Habitat zones: the paint service keeps only zones whose key is a UUID (`PetHabitatZoneService`), and inside a
  strict area everyday pets spawn only in a painted zone: `places.py` must write UUID keys and paint most of the
  island, not only the special places. Borderlands pets come from `areas.yml` (type `borderlands`), not from zones.
