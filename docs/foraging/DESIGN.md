# The Foraging Isle: masterplan

Status: masterplan and bare landform (2026-12-17). Built by Opus in Fable's way (Robb 2026-12-16: an Opus run that
learns Fable's tools and method from the main island and tries the Foraging Isle with them). The brief is
`HANDOFF.md` with every open decision taken as recommended (section 1). Nothing is live; nothing leaves the branch
`claude/forage-isle` without Robb.

Every number below lives in one file, `AetherionForaging/tools/isle/plan.py`; the ground is `land.py` + `fill.py`;
pictures come from `views.py` / `planview.py` (status pictures in `/mnt/project-files/foraging/status/`).

## 1. Decisions taken (Robb did not answer them; all as HANDOFF section 0 recommends)

| # | Taken | What it means here |
|---|---|---|
| D1 | a) the main island is the bar and the kit | the generator imports `AetherionHub/tools/mainisle/` (flora, kit, bridges, rockwork, dress, props, check) and the Morningbell toolkit; nothing of the old isle's blocks stays |
| D2 | a) "The Old Heart" (compared with two of my own, section 2) | one mother tree on a summit in the middle; the forests wind round it and climb |
| D3 | a) in place, compact | inside x 500..1070, z -520..20; 96,400 columns (an equivalent square of 310; the old isle had 176,000); ground y 54..174, the Old Heart's crown to about y 250 |
| D4 | a) all seven forests, sized by need | the starter forest (oak, birch) is the biggest and at the landing; tier order = walking order |
| D5 | a) one road in strand order, four gates | Foraging 5 / 12 / 20 / 30 (section 4); levels belong in a central table, Java by Opus |
| D6 | a) a reserve, nothing built | Heartroot Hollow under the summit, door below Gloamwood's summit cliff |
| D7 | a) keep the cast, new homes | Miss Canopy, Pell Ardwin, Tamsin Holt, Juniper Quell, the Canopy Clerk renamed **Hollis Frost**, and one new person: **Old Hazel, the Heartwarden** |
| D8 | a) keep every system | updrafts as built vents (three, gated), no edge rescue (falls kill, drop pools are the way down), lamps are props |
| D9 | a) own kit + the licensed packs | exsilit's trees (filtered to <= 96 logs) and Dannypan's boulders from the project files; own trees for cherry, mangrove, acacia, more dark oak and jungle |
| D10 | Opus instead of Fable (Robb's try) | same stop rule: done + one strong polish pass, then report |

## 2. Three layouts compared

- **A. The Old Heart (chosen).** A summit in the middle carries the mother tree; two terraced rings wind round it
  clockwise and climb, the outer ring first, the inner ring above it, the summit last. The road is one spiral, the
  gates are the steps between forests, the Old Heart is in view from the first step off the pad and grows with every
  forest. One landmark, one direction (round and up), heartwood has its tree.
- **B. Five Shelves.** Shelves stacked on a mountain like today's isle, each forest a shelf, updrafts between them.
  Rejected: the way up depends on updrafts again (today's problem), and the shelves read as separate isles.
- **C. Rootways.** A flat isle, the Old Heart in the middle, forests as spokes along its great roots. Rejected: every
  spoke is a dead end, the road cannot follow the strand without walking back, and there is no height to see from.

## 3. The shape

- **Frame**: x 496..1071, z -528..31 (chunk-aligned; the isle's own box x 500..1070, z -520..20). The strips of the
  frame outside the box (x 496..499, the north strip z -528..-521, the main island's corner x 500..575 z 21..31, x
  1071) are kept as they are by the export (`plan.ISLE_BOXES`).
- **The Heart** at (765, -205); the summit's ground y 172. Bearings (phi) are measured round it: 0 north, 90 east.
- **Outline**: a rough round of about 400 blocks with headlands: the landing's **prow** pointing west at the main
  island, the **Frost Horn** north-north-east, the Crown's lip east, the **Sun Prow** south. Eight loose rocks off the
  rim (silhouette only). Coves are kept to coves (no slot inlets, no holes).
- **Terraces**: the outer ring (r about 110..200, y 89..131), the inner ring (r about 34..100, y 136..165), the summit
  (r < 34, y 172). Between them **mountainsides**, not walls: each one is computed per half degree round the Heart, as
  broad as the room between the two terraces' roads, pools and stages allows (about one block out per block down,
  14..42 wide), with a rock crown at the top, bands of rock with ledges, a talus foot that the outer forest climbs, and
  spurs and gullies down it. Where water falls over it (Brinefall Falls, Blossom Falls, the Petal Falls, the Heart
  Rill) and at the Ember Lift it stands sheer, so the falls hang against rock.
- **The Heart's Spine** (phi 150..195): a rock ridge from the summit down to the Sunscar cliff between Blossom's end
  and Gloamwood's start; its ledged flanks keep the two forests apart. The Old Heart's roots are to spill over it
  (step 3).
- **Borders**: one wobble of the bearing drives the steps between forests, the forests' borders, the spine and the
  Sunscar Wall, so no border is a ruled line and every border runs along its own step; the wobble is still at the
  gates, the lift and the gorge, where the road meets its step.
- **Underside**: an upside-down mountain, deepest under the Old Heart (about 50 blocks more), with hanging teeth;
  the Old Heart's roots are to hang out of it.

## 4. The walk (the strand road, 1,150 blocks from the pad to the Old Heart)

| Order | Forest (wood, tier) | Ground y | Gate | What is there |
|---|---|---|---|---|
| 0 | **The Landing** on the prow | 89..90 | - | the pad drops the player on a free stage (559.5, 90, -208); the return pad aside (556..558, 89, -218..-216, never under the landing; moved two blocks in from the rim so its kerb stands on ground); Miss Canopy (FO2 lesson) in sight; the first sign; the Old Heart ahead; the Landing Falls go off the rim south of it into a hanging pool |
| 1 | **Elderwood Vale** (oak, birch; 1-2) | 89..98 | open | the biggest forest (27,700 columns), the Elderbrook on its inner side, the Sawyers' Clearing with Pell Ardwin's Lumber Board (FO3), Tamsin Holt's yard, the Wayshrine with the rite table and the Heart's sapling; side paths to the Gloam cleft and the Sunscar Draft |
| 2 | **Frostpine Ridge** (spruce; 2) | 104..118 | **The Ranger's Gate**, Foraging 5 (a gatehouse on a step of 8 blocks, the road climbs in a flight) | snow ground, rock crags on the outer lip, the **Frost Horn** headland with a look-out, the Frostpine Lodge with **Hollis Frost** (FO4 delivery), the Brinefall Falls coming down from the inner ring |
| 3 | **Canopy Crown** (jungle, bamboo; 3) | 112..118 | **The Let-Down Bridge**, Foraging 12 (a rope drawbridge over the gorge, its winch house on the Frostpine side) | the gorge with its river off the north-east rim, jungle hummocks, a bamboo camp, the Crown Falls off the east rim, the Blossom Falls coming down from the inner ring |
| 4 | **Sunscar Mesa** (acacia; 3) | 116..124 | same gate as the Crown | banded terracotta buttes, the oasis, the Resin Camp, the Sun Prow arch, the Sunscar Wall standing over the Vale's south end (the Sunscar Draft is the Vale's way up at 12) |
| 5 | **Gloamwood Hollow** (dark oak; 4) | 130..141 | **The Ember Lift**, Foraging 20 (a lift up the sheer cliff at the Spine's foot) | a dark bowl with the Gloam Mere, the cleft where the Gloam Falls drop into the drop pool (the **Gloam Drop**, the way down: water takes the fall), the Gloam Chimney (updraft, 20), Juniper Quell's Ledger House, the Root Door to the reserve |
| 6 | **Brinefall** (mangrove; 4) | 141..150 | same gate as Gloamwood | stepped mangrove lakes (150 / 147 / 144 and two side pools), the stilt house, the Brinefall Falls over the north cliff |
| 7 | **Blossom Shelf** (cherry; 5) | 156..165 | **The Root Arch**, Foraging 30 (an arch of the Old Heart's roots on a step of 6) | the koi pond and the Blossom Falls, the Petal Pool spilling into the gorge's head (the Petal Falls), the Petal Shrine, the Petal Bridge |
| 8 | **The Old Heart** (summit) | 172 | same gate as Blossom | the mother tree (never fellable: an Opus no-fell box), the Heart Spring and its rill, **Old Hazel, the Heartwarden** (FO7), the spring path round the trunk |

Ways down: the road back, the Gloam Drop, and three hanging pools under the rim that take the falls (they are seen
from the rim; nobody is meant to jump there). Ways up besides the road: the **Sunscar Draft** (Vale -> Sunscar, 12),
the **Gloam Chimney** (cleft -> Gloamwood, 20), the **Heart Draft** (Gloamwood -> summit, 30): each a built vent,
gated at its level by Opus.

## 5. Water

Still water everywhere (held by the ground, `land.finish`); every fall is a curtain against rock; every river ends in
a pool or goes off the rim into a hanging pool (`plan.SHELVES`). From the top: the Heart Spring (170) -> the Heart
Rill -> Brinefall's lakes (150 / 147 / 144) -> the Brinefall Falls (to 105) -> the Frost Pool -> the Elderbrook (105,
falls to 95 beside the Ranger's Gate) along the Vale's inner side -> takes the Gloam Falls' water (Gloam Mere 131 ->
cleft -> drop pool 94) -> the Landing Falls off the west rim. Blossom's koi pond (160) -> the Blossom Falls -> the
Crown Pool (113) -> the Crown River (meandering) -> the Crown Falls off the east rim. The Petal Pool (157) -> the Petal
Falls -> the gorge (97 -> 92) -> off the north-east rim. The oasis (118) and the Sawyers' Pond (93) stand alone.

## 6. People and places (stages: 7 x 4 open air, 3..5 blocks of floor in front, 12 blocks between talkers)

| Who | Where | For |
|---|---|---|
| Miss Canopy | Canopy's Post at the landing (574, 91, -200), facing north to the Vale road | the isle lesson (FO2) |
| Pell Ardwin | the Lumber Board in the Sawyers' Clearing (655, 96, -276), facing west to the pond path | the Lumber Board (FO3), skin to paint |
| Tamsin Holt | the Woodwright's yard (671, 97, -317), facing east to the Vale road | Grove Marks, consumables, skin to paint |
| Hollis Frost (was the Canopy Clerk) | before the Frostpine Lodge's porch (785, 116, -326), facing north down the lodge path | FO4 delivery (renamed: "Canopy" clashed with Miss Canopy) |
| Juniper Quell | at the Ledger House's door in Gloamwood (705, 132, -193), facing south to the ledger path | Forest Ledger, Find Cabinet, FO5 signature (moves here from the mainland), skin to paint |
| Old Hazel, the Heartwarden | by her bower where the summit road ends (774, 174, -183), facing east down the road | FO7, the Old Heart (new) |
| the rite table | before the Wayshrine in the Vale (619, 90, -147) | `rituals.grove` |
| Heartroot Hollow | box (724, 150, -232)..(790, 176, -176), sealed | the endgame reserve (D6): nothing built inside |

## 7. Pet habitats (painted per forest, strict area over the isle)

Vale FOREST, Frostpine SNOW, Crown JUNGLE, Sunscar ANY (the live config has no desert kind: Opus decides), Gloamwood
DARK, Brinefall SWAMP, Blossom FLOWER; each forest's ground is made of what its habitat claims.

## 8. Rules the ground follows

- Minable on mmo-r: stone, deepslate, ores, metal blocks. The rock is andesite, tuff, calcite, diorite, cobblestone,
  cobbled deepslate, basalt, blackstone and, on Sunscar, banded terracotta.
- Every biome warm enough that nothing freezes or snows at its height (old growth pine taiga, the coldest, stays above
  0.15 at Frostpine's top); Frostpine's snow is snow blocks.
- A log or wood block touching leaves is a tree: building timber never touches leaves; trees <= 96 logs.
- Placed leaves are persistent; bamboo is placed at stage 1 (it does not grow); no vines (they grow).

## 9. The ways as built (step 2, `ways.py`)

- **The Ranger's Gate** (704, -330): the Vale road climbs a walled ramp (no slope beside it) to the step at 107; two
  fieldstone towers with timber storeys and hip roofs, a passage five wide under a stone arch and a gallery; a
  palisade runs along the step's top. The step itself stands sheer north and south of the road.
- **The Let-Down Bridge** (876, -299 .. -273): a rope bridge three wide over the gorge, deck 114, sagging one block;
  a timber tower at each end (posts, crossbeam, lamps), rope cables and chain hangers, anchor posts behind the towers.
  Java lets it down at Foraging 12 (the gate box is in the marks).
- **The Ember Lift** (724, -106 .. -110): the inner cliff stands sheer here for one cell (base 125, top 139); a timber
  shaft with braces, a cage at the bottom, a winch house with its roof at the top, a lamp post. Java rides it.
- **The Root Arch** (791, -269): the road climbs a walled ramp to the step at 156 and passes under an arch of the
  Old Heart's roots (thick from the south foot, thinner to the north), roots running down the step's face.
- **Bridges**: Crown Bridge (timber, 902, -199), Petal Bridge (stone, 834, -196), Shrine Footbridge (timber, 580, -189),
  Chimney Footbridge (timber, in the Gloam cleft, 659, -207), Spill Bridge (stone, on the Gloam road over the mere's
  spill, 699, -212). Brinefall's ways cross its lakes on **mangrove boardwalks** (posts down to the bed, fence rails
  only where water or a drop lies beside them); a way that only clips the water's edge gets a mud causeway instead.
- **Rails** (walls in each forest's stone) where a road runs along a drop of four or more.

**The gates hold on foot** (`land.seal`, checked by `check.py` "ways"): a walk from the landing with any gate shut
reaches no forest behind it. Where the landform left a border walkable (the Spine's foot beside Sunscar, the gorge's
head), the far side gets a rock step of at least two and a half blocks (150 cells, about 470 blocks). The gorge's
floor belongs to Frostpine, and the foot of a fall cut through the inner cliff to the terrace below. What terrain
cannot stop: swimming up a fall (Minecraft lets a player swim up falling water). That is for the Java district check
(a player in a forest above their level is turned back), listed in `OPUS.md`.

## 10. The places as built (step 3, `sites.py`)

Every place stands on a levelled plot at the end of its path, furniture as notes (props in step 5), lamps as marks.

| Place | Where | What stands there |
|---|---|---|
| Canopy's Post | the landing (570..576, -197..-193) | an open shelter on four dark posts, a hipped shingle roof, the notice board and a bench; Miss Canopy before it |
| The Sawyers' Clearing | the Vale (642..661, -284..-262) | the open saw shed (carriage, saw frame), the Lumber Board under its own roof with Pell, birch and oak log decks, the log pond with a jetty off its north bank and rafts |
| The Woodwright's yard | under the Ranger's Gate (656..672, -327..-312) | Tamsin's two-storey workshop (fieldstone, frame, shingles), the lean-to with bench and grindstone, timber racks |
| The Wayshrine | the Vale's south (622..627, -149..-145) | a small stone chapel with a slate gable roof, its arched mouth to the path, the Heart's sapling inside; the rite table before it |
| The Sunscar Draft | at the Sunscar Wall's foot (676, -84) | the vent: a stone ring round a grate, two lamp posts, the draft's sign |
| The Frostpine Lodge | under the crag (779..793, -324..-313) | stone ground floor, log-framed storey, steep slate roof, two dormers; the porch with Hollis, a woodshed on the east gable, spruce decked in the yard |
| The Frost Horn look-out | the headland's tip (808..812, -398..-394) | a spruce deck on stilts under a hipped slate roof, rails, steps; the signal horn and a spyglass (props). The horn path goes on round the crag's west foot to it |
| The bamboo camp | the Crown's shelf (866..879, -217..-206) | a bamboo hut on stilts with a steep mosaic roof, its deck where the camp path ends, drying racks, cane bundles, a fire pit (prop) |
| The Resin Camp | the Sun Prow (776..790, -36..-20) | a sandstone A-frame tent, an acacia shade over the tapping bench and the resin pots, acacia decked |
| The Sun Prow's arch | over the path before the tip (778..792, -19..-13) | a span of banded mesa rock, 7 wide and 8 high inside; the resin path runs on through it to the tip |
| The Gloam Chimney | the cleft's floor by the Chimney Footbridge (663, -200) | a small vent (5 x 5) in cobbled deepslate (the draft's base moved there from the cleft's wall) |
| The Ledger House | Gloamwood (701..709, -201..-194) | Juniper's three-storey archive of tuff and dark frame under slate, a jetty over the door, the slope cut behind it |
| The Root Door | the summit cliff's foot (725, 155, -196) | a door of dark planks deep in a niche, framed by the Old Heart's roots (dark wood), two lamps; a trail of stone steps up from the Ledger House. Mark `root_door` for the reserve (sealed) |
| The Heart Draft | Gloamwood (716, -176), on a short path off the Gloamwood street | the vent like the others |
| The stilt house | the lower Brinefall pool at the boardwalk's end (731..740, -294..-286) | mangrove planks on stripped mangrove stilts, a deck on its north side, a steep red roof |
| The Petal Shrine | the Blossom Shelf (798..805, -237..-229) | an open cherry pavilion on a pale stone platform, a flared cherry roof, the bell and the offering bowl (props), stone lanterns |
| Old Hazel's bower | the summit (762..772, -191..-185) | a dark wooden lean-to between two boulders, a cot and the staff stand (props), her bench |

Left out: a built oasis rest (no path reaches the oasis; it stays a pool in the mesa for the forests step).

## 11. The forests and the Old Heart as built (step 4: `forests.py`, `gen.py`, `heart.py`, `fell.py`)

**The fell, kept by the generator and tested by `check.py fell` on the dump** (`fell.py` follows
`ForagingListener.collectLogs` / `collectConnectedCanopy` step by step):

- at most 96 logs a tree; no log of a tree beside another tree's wood (the axe would take both as one);
- every log falls, wherever the axe hits up to 6 over the stump (a root end that only joins a step down and across
  turns to rooted dirt; a tree with more of them is not planted);
- the whole crown goes with it: every leaf within the plugin's reach (5 across, 7 up or down of a log); where crowns
  run together the plugin's canopy walk stops at 384 blocks, and what it would leave hanging comes off (143 leaves
  off 16 crowns); building timber stays 2 off every tree (`flora.guard`);
- room to fall: `FellLane.sweep` in 12 directions, at least two clear (reported per forest);
- the gates hold twice: on the ground (step 2's seal) and for a climber hopping from crown to crown (leaves and
  trunks carry a player). `hold_gates` follows every such climb that gets into a district before its gate back to
  where it left the ground and takes the trees it used away (20 trees).

**The trees.** Own generators per wood in `gen.py` (jungle, acacia, cherry, mangrove, dark oak, oak, birch; plain
and Titan; every shape tested against the fell before it is used) and exsilit's pack trees trimmed to the fell's
reach (oak, birch, spruce, one dark oak Titan; 221 pack trees are too big for the fell and stay out). Planted on a
jittered grid per forest (glades from noise), whole or not at all; a thin forest is filled in at random spots
(`least`). The numbers of the final build (check, stumps per forest):

| Forest | Trees | Titans | Fellable within 60 of the road | Wood | Extras |
|---|---|---|---|---|---|
| Elderwood (the Vale) | 300 | 11 (1 in 27; the first forest, few on purpose) | 277 | oak, birch (pack + own) | 24 rocks, fallen trunks |
| Frostpine | 206 | 12 (1 in 17) | 197 | spruce (pack) | 18 rocks on snow, drifts |
| The Crown | 128 | 17 (1 in 7.5) | 120 | jungle (own) | 19 mossy rocks, bamboo 10 stands |
| Sunscar | 76 | 11 (1 in 7) | 76 | acacia (own) | 21 mesa rocks |
| Gloamwood | 65 | 6 (1 in 11) | 61 | dark oak (own + one pack Titan) | 3 rocks, 4 great mushrooms, fallen trunks |
| Brinefall | 75 | 5 (1 in 15) | 73 | mangrove (own, prop roots in the pools) | 12 rocks, lily pads |
| Blossom | 72 | 12 (1 in 6) | 71 | cherry (own) | 8 pale rocks, petals |

922 trees (the final build after the polish pass), 42 fallen trunks (leafless: protected as deco logs), 69 leaf
bushes (2 off any wood), 5,096 plants, 77 lily pads. Floors per forest (needles, leaf mould and moss, mud, petals).

**The Old Heart** (`heart.py`, before the forests: its wood is timber for their guard). Foot (765, 175, -205): a
fluted, twisting bole 30 high, about 11 across at the foot, flaring only toward its 7 buttress roots (tall fins
over the summit that drop into the ground and run on as low, wandering backs; between two roots the bole stays
upright, deep flutes instead of a stepped cone; they stop short of the ways, the spring and the bower), 3 of them
great roots down the mountainside, 16 root strands hanging out of the underside (hanging roots at their tips); 9
great limbs leaving the bole from 14 to 30 up, each with an elbow, two or three forks and a side branch, a leader
above; a broad crown of oak, azalea and flowering azalea leaves to y 238. 7,481 wood, 25,140 leaves, 2,096 twigs
(the polish pass, step 7). **Never fellable, built so:** no leaf stands beside
its wood (the crown hangs on fence twigs), so the axe finds no crown and leaves it (the plugin's "deco log", with its
chat hint, see OPUS.md); marks `heart` and `no_fell` (the box Java keeps).

## 12. Props, config, stage (steps 5 and 6)

68 props of the isle's own (`AetherionItems/tools/forage_props.py`, 9400..9467): firefly-jar lamps, split-log
benches, burnt-letter name boards for the gates, bridges, lift, vents and forests, signposts, the camps' pieces and
the wayside's (axe stumps, sawhorses, cut lengths, mushroom baskets, cairns). 210 placed by the main island's placer
(`decorate.py`, `wayside.py`). The server drafts, the stage and the rehearsals: `PROGRESS.md` step 6, `OPUS.md`.

## 13. The polish pass (step 7)

A walk up the strand at eye height (31 pictures along the main roads) and the places' pictures, then:

- **The Old Heart's foot**: 7 roots instead of 11, the bole flares only over them (section 11).
- **The gates stay in sight**: no trunk within 9 of the last 30 blocks of road up to a gate, 11 and 48 before the
  Ranger's Gate (its towers are the first thing the Vale road shows); only the way up, so the forest behind keeps
  its trees by the road (Gloamwood needs its 60).
- **Snow drifts** on Frostpine's terraces (`forests.drifts`, the last pass): below every whole-block rise of the snow
  cap, snow layers 5, then 3, then 1 eighths, so the terraces read as snow slopes and a step is half a block. Never
  beside a rise of two (the gates' walk stays as checked), never within four cells of a lamp (snow melts at light
  12), never under a prop, a note or a stage, never on a way. About 5,900 cells.
- **Ground in broad patches**: Sunscar's grass, coarse dirt, red sand and terracotta and the summit's grass and moss
  lie in patches of about 20 and 10 blocks (ranked noise, so the shares hold), not a speckle.
- **The bamboo camp**: a roof of jungle boards with a dark oak ridge, jungle floors and gables; the cane yellow only
  in posts, rails and the dado.
- **Old Hazel's bower**: a roof of moss, a bed of herbs before the door, split wood against the east boulder; the yard
  green, not speckled.
- **The Gloam path** no longer ends in the air over water: the Chimney Footbridge's south rail opens over a step down
  onto the vent's shelf.
- **Rails**: a piece of one or two cells is left out (a lone post on a road's edge read as a stray pillar).
