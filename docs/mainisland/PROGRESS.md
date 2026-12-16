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

## Next (in this order)

1. Capital leftovers: stage notes for the remaining NPCs, outer quarters.
2. Borderlands with the Crypt, Colosseum, fishing spoke leftovers, mountain, wild places.
3. Props (family from 8600), `dress.py` (lamp and note marks into props with light blocks).
4. `check.py`, detail pass, `places.py`, `export.py`, graft rehearsal, `OPUS.md`, `PROJECT_STATE.md`.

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
- To look at later (detail pass): roads look patchy at close range inside yards (soft edge mix), the mine yard's edges (a wall or fence), the Leaps' gates, the ramp's parapets, the scarp under the north wall (buttresses), lamps.
