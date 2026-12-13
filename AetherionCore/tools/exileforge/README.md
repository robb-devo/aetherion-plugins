# exileforge: the Exile rebuilt on the world it has

The Exile (`aetherion_exile` on mmo-c) is a hand-built sky island that was pasted once from `exil_gesamt.schem`.
Since then the plugins hang on its coordinates: the spawn, the barge, the lift, the gates, the four boss sites,
1840 rift floors, 106 story lamps, 434 fixtures, 20 Faded, 17 books. So the forge does not build a new island. It
reads the world as the server has it, rebuilds what is **seen** around those places, and hands back only the cells
it changed.

```
survey (a copy of the world's region files)
   └─ forge.py     passes over one block volume, a check at the end
        ├─ <out>/dump, <out>/preview   for the preview renderer (isle toolkit `cast`)
        ├─ <out>/sites.json            what the plugins must know (the lamp posts that became props)
        └─ <out>/stage                 patch.bin + manifest.json (with --export; refused if the check finds a fault)
sites.py           writes the lamp posts into AetherionItems' story-sites.json
swap.py            lays the patch into the live world, on the server (standard library only)
swaptest.py        proves swap.py against the survey in a scratch folder
```

## Running it

```
export MC_CLIENT_JAR=<client-1.21.1.jar>           # block colours for the renderer, as for the isle toolkit
python forge.py <survey world> <out> [--from <pass>] [--to <pass>] [--export]
python sites.py <out>/sites.json ../../../AetherionItems/src/main/resources/story-sites.json
python swaptest.py <survey world> <out> <scratch> ../../../AetherionItems/src/main/resources/story-sites.json
python swaptest.py --live <world as it is live> <out> <scratch>       # a later round's patch (see below)
```

The survey is the world folder with `region/` in it. The one this round was built on is on the branch
`claude/exile-survey-data` (taken 2026-12-10, before the story lamps were swapped). It needs the isle toolkit
(`AetherionTutorial/tools/isle`, found by itself) with numpy and scipy.

## The passes

| pass | file | what it does |
|---|---|---|
| `terra` | `terra.py` | The body. The island was a plate with a thin crust of dripstone under it; it gets a root that drops in a thick collar under the rim and goes down in keels and hanging spires (to y -58 at the deepest), and its straight-cut outer faces grow rock in beds and ledges. Masonry is left as built: no rock grows from or on sandstone walls. |
| `isles` | `isles.py` | What floats round it: 12 rocks that broke off (the big ones planted, some with a length of the moorings' great chain still under them), 46 pieces of debris, six waterfalls that leave the cliffs and fall into the sky, and the cog at the quay. Then roots and dripstone under everything. |
| `lamps` | `lamps.py` | The 123 street lamps that were stacks of blocks and gave no light become `lamps/post` props (story set) with a real light block in the head and two barrier cells, so one still cannot walk through them. 21 special ones (on pillars and slabs) stay as blocks. |
| `court` | `court.py` | The octagon north of the palace was an empty floor with seven loose blocks. It is the Sun Court now: an armillary sphere on a stepped dais (four pylons, three rings, a sun of froglight and gold), sixteen standing stones, seven planted beds with seats, eight lamps. |
| `greens` | `greens.py` | Lawns mended, 9 of the map's ball trees regrown and 108 trees planted with real limbs and crowns (no cherry: its leaves shed particles), a hedge round the garden, shrubs, flowers, ivy on the great walls, boulders along the rim. |

## The second round: what stands on the island (2026-12-10 evening)

Robb walked the first round: body and surroundings strong, the island itself "0 sauber oder polished" where he
looked. The second round is four more passes over the same volume. They build on what the first round brought live
(`forge.py` takes the volume after `greens`, with its connections worked out, as `w.base`), and `--export` writes
only **what differs from that**: 7,602 cells in 116 chunks.

| pass | file | what it does |
|---|---|---|
| `palace` | `palace.py` | Two side flights ran under the statues' plinths into a wall. One stair on the palace's axis now: 14 treads in two flights with a landing, a white runner, stepped cheeks with planted heads and standing lamps. The great doors were one flat board: two leaves of recessed fields in a frame, gilded straps with bosses, studs, a kick plate, a step into the gate hall, sconces. |
| `ironring` | `ironring.py` | The way to the Hollow Sun's bars was a heap of whatever lay there. A paved rim walk, a stair of six treads between cheeks, a sunken court scorched towards the bars with a ring inlaid, the bars between two pylons under a lintel that carries a ring of chain. The bars themselves and where one stands before them are as they were. |
| `quay` | `quay.py` | Paving in bays with a coping; the 54 coloured cubes that marked moorings are bollard props, loose cargo blocks are crate, barrel and sack props; the pen by the hut is a chandler's stall. The Customs House's side to the quay (a bare wall under an open gable) has columns, six windows, the band and frieze of its front and a closed pediment; a lane of rope before its door. The Ferryman's hut is plastered between its posts, its gables closed. The cog's chain hawsers are the rope prop of Morningbell's ferry. The lift: an empty shaft with two guide chains and a head beam, a gate with a barrier in it at the quay and at the top, a copper canopy over the top landing. |
| `dress` | `dress.py` | Every house: a sill under each window that looks outside (249), shutters on the timber houses (665), a hood over front doors that had none, door lamps where it was dark (9), benches, tubs, crates and barrels before the houses (30). The Chapel of the Bells' tower ended in a lump of copper blocks: a cornice, an open bell chamber with a bell, a stepped copper helm with a gilded finial. |

`kit.py` holds the helpers. Lamps are never blocks: `kit.sconce/stand/hang/post` put an invisible light and note a
fixture of the story layer in `w.fix`; `kit.drop(box)` says "this box was rebuilt", which takes the story's old
lamps and fixtures in it away. Props (bollards, benches, stalls, ropes) come from the isle toolkit's `decor`
module and leave the forge as `<out>/decor.json` for Core's `WorldDecor`: **the file belongs into the Exile's world
folder on mmo-c** (120 props, 6 ropes).

`sites.py` writes both into `story-sites.json` and keeps what it wrote in `round2.json` here. The forge reads the
story only through `kit.story()`, which leaves out what the round itself wrote, so a second run gives the same
patch (it does: the patch's sha256 is the same before and after `sites.py`).

A later round's patch is proved against the world it will meet: `swaptest.py --live <world> <out> <scratch>`
reads the patch with a decoder of its own, asks that every cell carries the forge's state, lays it into a copy and
asks that exactly those cells changed, that a second run changes nothing and that `--rollback` gives the files
back. For this round the world was the scratch world `b` of the first round's proof (survey, story lamps as
light, first patch): 7,602 of 7,602 cells, 21 block entities gone with their blocks (the pen's barrels, signs),
one brought (the bell).

After the passes `check.py` looks at what must still be true and counts faults: the anchor boxes unchanged, nothing
new within two blocks of where one walks in a boss district, the theatre untouched, every story lamp still a
lantern (or the light the plugin made of it), every fixture's surroundings unchanged, every Faded's spot free,
every lectern there, every rift floor as surveyed, no walkable region cut in two, no banned block placed (vanilla
lanterns, torches, campfires, end rods, candles, work blocks), all new leaves persistent. `--export` refuses to
write a stage while one fault stands. First round: `0 faults`, 2,699,888 cells changed in 528 chunks.

The second round rebuilt four places the plugins count on, so their boxes left the anchor list and `round2()` asks
what the plugins need there now: the lift cage's way free from the quay's floor to under the head beam, a barrier
in both gates and a floor before them (`ExileLift` is new with this round), the place before the great doors'
leaves free (`ExileDoors` GREAT_DOORS), one can stand before the crater's bars, every lamp of the round has its
light. A bar or a wall that only lost a neighbour counts as unchanged. Second round: `0 faults`.

## The third round: the Hollow Sun's way (2026-12-11 night)

Robb (2026-12-10 23:14 CET): "der weg zum gate, is echt nicht clean." One pass, `ringway` (`ringway.py`): the lane
from the street behind the corner house is paved (x 88-90, z -54..-41, y 114), the heap and colonnade stubs in it
are cleared, a stair of seven treads (z -55..-61, y 115..121) between cheeks climbs to a landing, and the rim walk
(x 85..107, z -65..-63) is level paving at y 122 with a curb on its outer edge and three dark lamp posts; the
round-2 stair goes down from it into the court. `forge.py` picks up after the last pass of `LIVE` (now `greens`,
`dress`) before `--from`, so the patch is what differs from the round that went live: 647 cells in 6 chunks
(`r.0.-1.mca`), `check: 0 faults`, `swaptest --live` ALL GOOD. `sites.py` adds the three posts (594 fixtures).

## What the forge leaves alone

First round: houses, the palace, the walls, the crater, the observatory, the theatre and the garden's own sculpted
trees stay block for block. The second round dresses the houses and rebuilds the four places above; the houses'
shells, rooms and roofs, the statues, the crater, the observatory and the theatre still stay as built. The far gear platform to the south-east keeps its airspace, and the barge's
line of approach (x from 146, z -14..44) stays free of rocks.

## Laying it into the live world (`swap.py`)

The stage is a patch, not a world: for every changed cell its new block state. `swap.py` writes exactly those
cells into the server's own chunks. A cell the forge did not change keeps what the server has there **now**, so the
lanterns the story plugin has turned into light since the survey stay light, and so does anything a fight or a
staff member changed. Block entities stay unless their block is another one afterwards. Light and height maps of a
patched chunk are dropped (the server works them out on load), the chunks' `poi` entries too. Entities are not
touched.

```
python3 swap.py --world <world> --stage <stage> --backup <backup>            # dry run: the whole merge, in memory
python3 swap.py --world <world> --stage <stage> --backup <backup> --apply    # with the server stopped
python3 swap.py --world <world> --stage <stage> --check                      # PROOF line: n of n cells in place
python3 swap.py --world <world> --backup <backup> --rollback
```

`swaptest.py` is the proof it was given before it went near the server: the patch on a copy of the survey gives the
forge's volume cell for cell; a copy in which the 106 story lamps are already light keeps them and takes the whole
patch; a second run changes nothing; `--rollback` gives every file back byte for byte.

## Two commands that must not come back

Both went with the other Exile one-shot tools in the 2026-12 cleanup (#435). Kept here so nobody rebuilds them for
this island:
- **`/exile paste`** (Core `ExileMapPaste`) pasted `exil_gesamt.schem` again. That is the island before this
  round: it would put the old body, the block lamp posts and the empty octagon back over the new one.
- **`/exile tidy apply`** (Core `ExileTidy`) removed every water block in x -161..-41, y -64..62, z -191..196. The
  waterfalls on the west side fall through that box; it would cut them off at y 62.

## The plugins' side

- `story-sites.json` (`exile.fixtures`): 131 entries `[x, y, z, "lamps/post", yaw, size]`. `StorySites` reads the
  sixth value as the prop's size (missing = 1) and draws `lamps/post` at view range 2.0 (128 blocks), because a
  street lamp replaces something that was a block.
- Nothing else of the plugins changed in the first round. Rift floors, lamps, fixtures, Faded, books and place
  names were checked against the new volume, not moved.
- Second round: `story-sites.json` has 105 lamps (the old lift cage's lantern went with the cage), 129 lamp posts
  (two stood in the new stair's foot) and 33 new fixtures (19 sconces, 10 standing lamps, 2 hanging, 2 dark
  posts); 5 old sconces went with the old great doors. Core's `ExileLift` is new (a seat ride in a cage of
  displays, as `MineLift`); it needs the shaft this round cuts, and the shaft needs it: **jar and world go live
  together**.

## Credit

The ship at the quay is the cog "Frieda" by **DieKalteHand** (free to use with credit;
https://www.planetminecraft.com/project/medieval-ship-cog-frieda/), read from the Tutorial module's
`ferry_cog.json` (see `AetherionTutorial/tools/isle/BUILDS.md`). Her red sail bell is gold here.

## What the previews do not show

The renderer draws blocks only. In the pictures a lamp post is a stand-in (a fence post with a lantern); in the game
it is the sculpted prop. Display entities (the story's lamps and Faded) are not drawn at all.
