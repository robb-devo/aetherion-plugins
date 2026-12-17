# The new main island: the design as built

What stands in the stage, district by district, and why it lies where it lies. Coordinates are x / z in mmo-r's
`world`; every spot is in `AetherionHub/tools/mainisle/out/config/places.md`, every number of the plan in
`AetherionHub/tools/mainisle/plan.py`. Pictures: project files `mainisland/status/` (01 the masterplan, 02 to 10 the
districts, 11 the graft, 12 wall map and minimap). Why the old island had to go: `ANALYSIS.md`.

## The idea

A floating island that carries its own sea. A graduate of Morningbell sails into **Anker Bay** in the north, sees
the walled town on its terrace above the quay, and lands at the foot of the street that climbs to it. **Lullvane**,
the capital, is small enough to cross in half a minute and holds every service round one court. From its four gates
four roads go out, each to one skill's country and on to that skill's Leap on the rim, where a pad throws the player
to the isle that lies in that direction. **Mount Skyreach** closes the west. The south-east corner is another
country: the **Borderlands** behind the Long Watch, a ruined king's road through the waste to a broken gate, and a
causeway over the void to the Veil Quay and the Exile.

Direction is destination: north the sea, south the mine and the farm, east the forest, south-east the war.

## Numbers

| | New | Old (surveyed 2026-12-15) |
|---|---|---|
| Land | 510,463 columns (a square of 714) inside x -447..489, z -524..331 | footprint 866,103 columns (a square of 931) inside x -526..511, z -616..364 |
| Blocks | 51.2 million, y -103 to 222 | 41.4 million |
| Sea level / quay / town terrace / summit | 62 / 65 / 78 / 204 (feet) | |
| Roads | 6,302 road cells, 1,693 street, 5,367 path, 2,506 ruined road; six bridges | |
| Props / lamps / seats | 1,363 / 422 / 73; the fullest chunk holds 20 | |
| NPC stages | 55, each with the talk UI's room, 12 blocks apart | |

Robb asked for a core of about 750 x 750. The land's area is that of a 714 square; its outline is wider than 750
because it is not a square: the mountain, the two capes of the bay and the King's Reach stand out from the body.
The frame the generator works in is x -464..575, z -528..335. The whole old box is cut, from the floor to the sky.

**Walks from the capital spawn, in a straight line** (old spawn 0 / -6, new 19 / -163):

| To | New | Old |
|---|---|---|
| Harbour (where everybody arrives) | 136 | 496 |
| Vex's Gate, the Borderlands | 228 | 181 |
| Southridge, the mine yard | 244 | 178 |
| Clucksworth | 343 | 285 |
| The Colosseum | 361 | 315 |
| Forager's Leap | 340 | 493 |
| Angler's Leap | 387 | 605 |
| Miner's Leap | 438 | 312 |
| Farmer's Leap | 536 | 454 |

This is the plan's one real trade: the town stands **beside its harbour** instead of in the island's middle. The
arrival, the first minutes and everything north and east came much closer; the southern rim is 80 to 130 blocks
further from the spawn than before. The roads there are straight and rideable, Temper's horse comes in the first
quarter hour, and each of those countries has a camp to travel to (`mines`, `farm`, `colosseum`, `borderlands`).

## The districts

| District | Centre | What stands there | Who needs it |
|---|---|---|---|
| **Lullvane** | 14 / -158, terrace y 78 | wall with 12 towers and 4 gatehouses; Ledger's Court with the fountain (spawn 19.5 / -163.5, facing Miss Ledger); Ledger Hall with the bell tower; the Exchange (auction, bazaar), the Counting House, the Lucky Anchor (casino) with the wall map, the library with the **Deepgate** (dungeons), storehouse, inn, Temper's forge with the stable; the Anchor Market; 88 houses on a street grid; wall walk, gardens, an orchard | everybody: Ledger's desk, traders, bank, casino, Rook at the Deepgate |
| **Anker Harbour** | 40 / -282, quay y 65 | masonry quay on z -303, the landing pier (the film's lane), the Great Crane, six warehouses, fish hall, harbourmaster's turret with two bells, tavern, shipwright's shed with a hull on the stocks, Ropewalk, the walled ramp to the Harbour Gate, the Gate Belvedere on the scarp; five ships | arrival; the fishing NPCs; 15 harbour people |
| **Gullrest**, **Seawatch Head** | -98 / -372, 104 / -470 | a fishers' hamlet of nine cottages with smokehouse and jetty on the bay's west shore; the light on the headland that closes the bay | Fishing's first steps; the lighthouse keeper |
| **Whisperwood** | -246 / -352 | old wood; Moss's glade, the Toadstool Ring, the Whisper Shrine (seven stones, a bell), Whisper Cape; **Angler's Leap** on the north-west rim | Fishing's pad; the hermit; side quests |
| **Mount Skyreach** | -262 / -104 | the summit path once round the crag to the High Bell (plinth y 204, an open belfry over the bell; two steps down the viewing terrace on its spur of rock: a low wall, a cairn, a stone bench, torn pennants); the Tarn, its falls (the Veil, a grotto behind the water), the Tarn Bridge with the toll hut; the shoulder cairn | camp `summit`, the Summit Glide, the tollkeeper |
| **Clucksworth** | -206 / 122, plain y 70 | great barn, stable, eight stock pens, farmhouse, cottages, Lark's house and paddock, water mill and windmill (both turn), eight fields of real crops, an orchard; the Sedge (a marsh with a boardwalk), the Greenwell; **Farmer's Leap** | Farming FA1/FA2: Farmer, Harlow, Lark, the pens, the pad |
| **Southridge** | 30 / 110, yard y 80 | the mine yard (Shift House, Weigh House, assay office, sheds, spoil tip), the cutting and the adit, a timbered tunnel, the ore hall (level I, 1,100 ore blocks in stone, the one place stone is meant to be mined), under it level II (y 58) and level III (y 40) by two timbered inclines and the ladderway beside the shaft: a haulage drift with its track, two more faces, the crib, the great stope, the flooded sump, a drift that caved in (2,150 ore blocks in all; the cage carries ore, not people), the shaft and the headframe, a miners' row; **Miner's Leap** with the Surveyor's hut | Mining M1: Foreman, the mine and its trolls, Quarry Broker, Assayer, Surveyor, the pad; the crew at the faces (Treve, Senara, Kitto, Jago, Bryn: AetherionMining's MineCrew) |
| **The Colosseum** | 89 / 196 | an eight-sided arena of pale sandstone (podium, five rows, roofed gallery), the Lists (gatehouse) west, the Proctor's box east, a forecourt across the mine road | the boss pad, both proctors |
| **Eastwood**, **Mirror Mere**, **Bloomfield** | 240 / -200, 236 / -100, 196 / -340 | the timber yard at the Eastbrook (sawmill with a turning wheel, clerk's office, lodge, log decks, sawpit), the Cut, the Capwood (eleven great mushrooms round the Forager's hollow), **Forager's Leap**; the mere with its jetty and the Old Mead House above it; flower meadows | Foraging's start: Lumberjack, Timber Clerk, mushroom forager, the pad; the beekeeper |
| **The Borderlands** | 240 / 130, behind the wall | the **Long Watch** (two runs, 13 towers), Vex's Gate (162 / 4), the Mustering Yard (no monsters), Cinder's camp; the King's Road through the Steel Field, the Rite Ring (the powder altar), the toll house, the Ribcage, the Black Teeth, the Holdout, the King's plinth; the **Sinkhole** and the Crypt under it (Descent, Rotunda, nave with the empty tomb, galleries, bone chapels) | Combat K1 to K7, the rites, the Crypt, wrecks and memories |
| **King's Reach** | 420 / 290 | the Last Gate in ruin (352 / 256), heath without monsters, the cut moorings, the **King's Causeway** (five arches on skerries, x 489..557 on z 321) onto the Veil Quay's landing | the crossing to the Exile |

**Roads.** High Street (harbour to the court), then out of the gates: the mine road south past the Crossways and the
Colosseum to Miner's Leap, the farm road south-west to Clucksworth and Farmer's Leap, the timber road east to the
yard and Forager's Leap, the fish road west round the bay to Gullrest and on to Angler's Leap, the border road to
Vex's Gate, the King's Road inside the wall. Paths (earth, stairs where they climb) lead to every wild place; no
place is off a path. Signposts stand at twelve junctions. Roads are four clear cells high for a rider.

**The Leaps.** Each pad sits on a stone pier out over the rim, behind a gate, facing its isle: Miner's 40 / 274,
Farmer's -299 / 268, Angler's -204 / -480, Forager's 356 / -211. All eight arcs (out and back) are clear at the
server's own arc of 30; the return rides land in the court behind each gate.

## How it is built

- **Land.** Height, water and roads are fields; blocks follow from them. Rock is andesite, tuff and cobblestone
  (stone is minable on mmo-r). Soil never shows its side: banks are rock down to the bed. Every water cell is held
  on all sides. The underside is hanging rock down to y -103.
- **Buildings.** One kit (`kit.py`): wings with framed storeys, jetties, roofs in courses with weathering, dormers,
  chimneys, windows with sills and lintels. The districts differ in palette and roof. No building is a pasted
  schematic; the proportions are a player's, not a giant's.
- **Trees** are exsilit's, planted whole as fellable trees; great mushrooms and mangroves are made here. Building
  timber never touches leaves, so nothing built can be felled.
- **Props** carry everything that is not architecture: all lamps (with a light block), signs with pictures, stalls,
  benches, casks, carts, cranes' gear, the names of bridges and Leaps cut in stone or painted on boards. No table,
  bench or lamp is made of blocks. Small things are joined into one model each; almost all are static (two water
  wheels and the mill's sails turn). The fullest chunk holds 20 props. One work block is real on purpose: the
  anvil at Temper's elbow (25 / -93), because the game plays his shoeing scene at an anvil block beside him.
- **People.** Every NPC id of the live game that lives on the island has a stage; side-quest places exist for the
  nine errands; 18 NPCs have a short walk.
- **Pets.** The island is a strict area; 28 painted zones of 12 kinds lie on ground of their kind (meadow pets on
  meadow, marsh pets in the Sedge, mushroom pets in the Capwood). The Borderlands are not painted (their pets come
  with the area).

## What the Origin layer keeps (decision D4)

Fewer, each placed on purpose: 14 districts with a card, 51 landmarks, six vistas (Gate Belvedere, the High Bell,
the Shoulder, Heron Stand, Mere Jetty, Whisper Cape), six real bells, the Summit Glide (from the High Bell down to
Ledger's Court), the Court Fountain. Not rebuilt: glowcap waystones, updrafts, skyways, the Crag Glide, the edge
rescue, the living bay, curiosities, tale chests.

## Nooks (for Robb's own idea instead of tale chests, A9)

Places a player finds only by going there, each with room for something to wait in it:

| Where | At | What it is |
|---|---|---|
| The grotto behind the Veil | -187 / -239, y 94 | a cave behind the falling water, reached by a cut along the cliff's foot; a window to the back of the fall |
| The troll's den | -201 / -221, y 107 | by the Tarn Bridge's west end, below the deck; bones lie there |
| The Greenwell | -335 / 71, y 74 | a warm spring under an old well-head in the jungle hollow |
| The Heron Stand | -208 / 228, y 68 | the end of the boardwalk in the Sedge |
| The Toadstool Ring | -263 / -292, y 70 | a ring of mushrooms in the Whisperwood |
| The shoulder cairn | -216 / -86, y 148 | off the summit path, the long view east |
| The empty hive | 254 / -133, y 73 | the Old Mead House's bee garden; one hive stands empty |
| The Ribcage's skull | 284 / 148, y 67 | off the King's Road, inside the wall |
| The Holdout | 204 / 232, y 67 | the last stand's ruin at the waste's south rim |
| The King's tomb and the Veil window | 336 / 176, y 39 | the end of the Crypt's nave: an empty tomb before three barred lancets in the cliff, the void behind them |
| The harbourmaster's high bell | 25 / -292, y 83 | up the turret, out of reach from the quay |
| The hull on the stocks | 112 / -294, y 65 | the shipwright's yard, the unfinished ship in its shed |

## Where the build leaves the brief

- The outline is wider than 750 (see Numbers). The walks to the southern Leaps are longer than on the old island.
- Ore Ridge is no district of its own: its two NPCs work in Southridge's yard.
- The Colosseum is eight-sided, not round (a block circle of that radius turns every cornice into a sawtooth).
- Moss lives in a glade, not on an islet (the islet west of the rim is 60 blocks off and 30 lower).
- Houses are furnished on the ground floor by their role, with props (`interiors.py`); the upper storeys are
  closed (no stairs) and show one piece where a window looks in.
- Two plaques carry no words yet (the Last Gate's inscription, the toll board): the props are plain bronze.
