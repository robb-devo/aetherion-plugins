# Main island rebuild: progress

Branch `claude/mainisland`. Nothing here is live. This file is kept current after every push so another session can
take over. The brief is `HANDOFF.md`; the generator is `AetherionHub/tools/mainisle/` (its README is written last;
until then the module list below is the map).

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
```

`views.py` renders pictures from `<out>/dump` (`look`, `iso`, `top`, `named`). The trees and rocks come from licensed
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
| `rockwork.py` | built rock (outcrops, spires, hewn standing stones, skerries) in strata, for one spot each |
| `districts.py` | the list of districts `isle.py` runs |
| `isle.py`, `views.py`, `planview.py`, `assets.py`, `surveyload.py`, `demo.py` | driver, pictures, loaders, kit test |

## Done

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
    Troll") at (-205, -224); notes `tollbar`, `tollbox`, `trollbones`, `trollprint`; marks `tarn_toll`, `troll_den`.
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

## Next (in this order)

1. (done, see above)
2. (done, see above) Left from it: the habitat map (`plan.HABITATS`, 12 kinds, each on real ground; the mushroom
   ground round the Forager's hollow must grow first), fishing spoke leftovers.
3. Capital leftovers: stage notes for the remaining NPCs, outer quarters.
4. Props (family from 8600), `dress.py` (lamp and note marks into props with light blocks; `isle.json` now carries
   `lamps` and `notes`).
5. `check.py`, detail pass, `places.py`, `export.py`, graft rehearsal, `OPUS.md`, `PROJECT_STATE.md`.

## Things a successor must know

- On mmo-r stone, deepslate, ores and metal blocks are minable: scenery uses andesite, tuff, cobblestone, bricks.
- In the main world any log cluster touching leaves is a fellable tree: building timber never touches leaves.
- Furniture, lamps, stalls, signs are props, never blocks. The kit leaves marks (`w.lamps`, `w.notes`) for them.
- NPC spots are notes with key `stage` (name, facing); spawn is `plan.SPAWN`, facing Miss Ledger before the hall.
- A new road goes into `plan.ROADS` and into the `order` list in `land.lay_roads`. A plate's blend width is set in
  `land.shape` (wide for Clucksworth and the timber yard, or the hill beside it turns to bare rock).
- A wheel on a wall is a note `waterwheel` with `face` (the wall's outward side); the axle runs along it.
- Decisions D1-D4 and D6 were taken as recommended (no answer from Robb): old names kept, Borderlands rebuilt.
- Ordinary houses have floors and light but no furnished rooms yet.
- `flora.guard(w)` remembers all timber set so far; trees planted afterwards keep two blocks away from it. Call it
  again after a district added timber and before planting.
- Roads that end at a town gate are pinned to the terrace height in `land.PINNED`.
- The ore hall's rock is stone on purpose (mined and grows back on mmo-r); its floor and timber are not minable.
- The fields are farmland with grown crops (AetherionFarming protects and replants them).
- Server constants Opus must set to the new Borderlands (they are in code, not config): `MobZoneService.
  SURFACE_MAX_Y` 67 -> about 72 (the waste's ground reaches y 70); `BorderlandsGround` YARD (Vex at 169.5 / 22.5,
  radius 28), CAMP (141.5 / 66.5), LAND_PROBE; `PatrolWrecks.SITES`, `story-sites.json` `border.memories`,
  `QuestHint.SPOT_DEFAULTS` (steel_field, waste_far, sinkhole) from the marks. `places.py` will write the ground
  table (wall, yard and graveyard = 1, the reach beyond the Last Gate = 0).
- Lamps in the Borderlands: none work (notes `deadlamp`), except the watch's at the gate and yard, the Crypt's, and
  the causeway's (kept by whoever keeps the crossing).
- Paths behind the wall are trodden earth, not paved (`fill.cover`). Rocks never hang over the rim (`flora.rocks`).
- A cove (`land.shape`, "bite") can run parallel to the rim and cut a rift: a calm point there removes it (the two
  by the Holdout, the two behind the Colosseum: without them a cove cut into the arena's apron).
- For pictures of rooms: put a `light` block at every lamp of `isle.json` in a copy of the dump, then
  `views.light` (a scratch helper did this; `dress.py` will do it for real).
- To look at later (detail pass): roads look patchy at close range inside yards (soft edge mix), the mine yard's edges (a wall or fence), the Leaps' gates, the ramp's parapets, the scarp under the north wall (buttresses), lamps.
- Habitat zones: the paint service keeps only zones whose key is a UUID (`PetHabitatZoneService`), and inside a
  strict area everyday pets spawn only in a painted zone: `places.py` must write UUID keys and paint most of the
  island, not only the special places. Borderlands pets come from `areas.yml` (type `borderlands`), not from zones.
