# The old main island, measured

Why the bought map is cut whole and what the new island takes from it. What hangs on the map (NPCs, systems,
coordinates in code) is in `TODAY.md`; this file is the map itself.

**Source.** The survey of 2026-12-15 (`survey/README.md`), read with `AetherionHub/tools/mainisle/surveyload.py`
into one array (box x -576..511, z -656..415, y -64..271). Every number below is a count over that array. At the
start of the run 38 working pictures were rendered from it (each district from the south and the east, one overview,
eight walks at eye height). They are not in the repository and not in the project files: the map is a bought build
and no block or picture of it may be published. Nothing of it was lifted into the new island (decision D3).

## 1. Size

| | Old island | New island |
|---|---|---|
| Columns that hold a block | 866,103 (a square of 931) | 510,463 of land (a square of 714) |
| Outline | x -526..511, z -616..364: 1,038 x 981 | x -447..489, z -524..331: 937 x 856 |
| Share of its outline's box that is filled | 85 % | 64 % |
| Blocks | 41.4 million | 51.2 million |
| Highest block of a column: median / 95 % / top | y 64 / 137 / 253 | y 76 / 137 / 222 |
| Columns whose highest block lies at y 57 to 64 | 38 % | 9 % |
| Live NPCs standing on it | 55 | 55 stages |
| Land further than 60 blocks from every NPC | 71 % | 59 % |
| Land further than 100 blocks from every NPC | 46 % | 27 % |
| Pairs of NPCs closer than 12 blocks | 5 | 0 |

The old island is a filled square: 85 % of a box of 1,038 x 981. More than a third of it is one plain between y 57
and 64, and almost half of the land is more than a hundred blocks from anyone a player has a reason to visit. This
is Robb's verdict in numbers ("teilweise wirklich unnötig groß"). The new island has 59 % of the old one's ground,
gathered in a body with capes, and less of it is far from a purpose. It holds more blocks because it is deeper and
has more relief, not because it is wider.

Distances a new player really walks (straight lines, old against new) are in `DESIGN.md`. The worst one on the old
map: the ship lands 496 blocks from the capital's spawn, so the arrival film has to carry the player half across the
island and the harbour is never seen again.

## 2. Proportion

Measured on the survey's top-down table (a run counts columns whose highest block stays within the floor's level):

- **The capital's plaza** (0 / -61): an open paved floor 82 blocks wide and 35 deep. **Ledger's Court** south of it
  runs flat for 62 x 113. The flat ground between y 56 and 59 that joins them is 18,649 columns: two thirds of all
  the ground inside Lullvane's wall (28,094 columns), for a square and a court. Miss Ledger stands in the middle of
  that floor and the houses stand back from it on every side.
- **Anker Harbour** (300 / -380): the quay's floor runs 90 blocks with tall houses behind it, and three pairs of
  NPCs stand closer than ten blocks to each other on it (the talk UI wants twelve).
- The pictures show the same in both towns: large single buildings set loosely round wide floors, no street with
  two sides, no row, no yard. The new town gets its weight from how close its houses stand, not from their size.

## 3. What the map is made of

2,555 block states of 585 kinds (the new island: 970 states of 247 kinds).

| What | Count | Why it matters |
|---|---|---|
| Stone | 27.8 million | minable on mmo-r: the map's whole body can be dug |
| Diamond blocks | 5.6 million | a hidden layer under the ground (nine tenths of it between y 39 and 56, a median of 24 blocks under the surface; 1,334 touch air above); minable, and a find for anyone who digs |
| Invisible light blocks | 73,594 | the map's own and our softlight pass on top of its lanterns |
| Barrels / chests | 1,353 / 38 | vanilla containers as scenery (rule: none) |
| Lanterns / torches | 634 / 434 | vanilla lights (rule: every lamp is a prop with a light block) |
| Crafting tables / anvils / cauldrons | 414 / 118 / 338 | work blocks as scenery; a free-standing anvil opens the booster menu, a crafting table the workbench |
| Campfires / fire | 255 / 82 | vanilla smoke particles |
| Beehives / bee nests | 219 / 39 | |
| Farmland | 3,388 | |
| Beds / bells | 62 / 7 | |
| Soul sand | 154 | the one block Robb named as out of place |

The new island's same list: 0 chests, barrels, lanterns, torches, campfires, crafting tables, cauldrons, beds; one
anvil (Temper's, which the game looks for); 6 bells; 2,593 farmland under real crops; stone only in the Shabby
Mine's ore hall (`check.py` holds all of this).

## 4. District by district

| District | What works | What does not |
|---|---|---|
| The Capital | a clear axis from the plaza to a great gate in the mountain's foot; timber-framed houses, market awnings | the floors (section 2); the services lie far apart: Temper's forge 131 blocks from the spawn, the dungeon gate 156 |
| Anker Harbour | a real bay with three ships at a timber pier; the best first view on the map | it lies in the far north-east corner, 496 blocks from the capital's spawn |
| The Borderlands | the idea is right and stays: another country behind a wall, a paved road through bones and dead trees to an altar | the altar, the Sinkhole and the far waste lie within 70 blocks of each other; the Colosseum that follows is 553 blocks from Vex's Gate |
| Southwood and the mine | a mine with an ore hall under a wood | "Southwood" is a wood with a mine in it: the Mining strand starts in a place named after trees |
| Clucksworth | fields, a barn, pens | the farm pad is the map's old arch, 166 blocks behind the farm |
| The Colosseum | a round arena with a clear ring | it stands in the far west, away from the Borderlands and the Crypt that lead to it (553 blocks; the new one 204) |
| Mount Skyreach | one great landmark seen from the plaza | its summit stands 207 blocks north of the plaza, between the capital and the north shore; behind it lie Ore Ridge and Bloomfield, which no strand uses |
| Eastwood, Whisperwood, the Meres, Glowcap Crags | big trees, water, quiet | discovery only; the two pads in them (forage, fishing) lie 490 and 600 blocks from the spawn |

One look runs through the pictures: giant red mushrooms across the whole island, pink and blue crowns, bone
arches, a rock underside of spikes. It is a fantasy spawn built for its overview. My judgement, not a measurement:
next to our own isles (the Mining Isle, Brightwater Steps, Skywater) it reads as another game.

## 5. What the new island takes over

- **The cast of places**, because the game's texts and the players' memory hold them: a capital round Ledger's
  Court, Anker Harbour with ships, Mount Skyreach with a bell on top, Clucksworth, the mine, the Colosseum, Eastwood
  with a timber yard, Whisperwood with a shrine, Bloomfield, a mere, and the Borderlands with gate, yard, camp,
  field, altar, waste, Sinkhole and Crypt.
- **The harbour arrival** as the first picture, now with the town above the quay in the same view.
- **The Borderlands' idea**: a wall, a ruined road, bones. Built as a land with relief and a wall that really closes.
- **The great mushrooms**, once: the Capwood round the Forager's hollow and the Toadstool Ring in the Whisperwood,
  as places with a reason, not as the island's ground cover.

## 6. What it does differently

1. The capital stands beside the harbour, not in the middle (136 blocks instead of 496).
2. A town is streets: 88 houses on a grid inside a wall, every service round one court.
3. Direction is destination: each skill's country lies on the way to that skill's pad, and each pad stands on the
   rim that faces its isle.
4. The mountain closes the west instead of dividing the island.
5. The Colosseum stands on the mine road beside the Borderlands (204 blocks from Vex's Gate, not 553).
6. Scenery is andesite, tuff and cobblestone; no minable body, no hidden fill.
7. Furniture, lamps and work gear are props. No vanilla container, light or work block, bar Temper's anvil.
8. Trees are real trees a forager can fell; building timber never touches leaves.
