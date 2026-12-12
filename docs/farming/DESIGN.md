# Farming Isle: the design ("Brightwater Steps")

State 2026-12-12, branch `claude/farming-isle` (Fable session on Robb's PC, after `docs/farming/HANDOFF.md`).
Nothing here is live. The isle is made by `AetherionFarming/tools/isle/` (its `README.md` says how); this file
says what it is and why. Working name of the valley: **Brightwater Steps** (the place plate may keep "Farming
Isle"; the name is a proposal).

## The idea in one picture

A floating valley shaped like a horseshoe that opens to the north, towards the pad. You land at the valley's mouth
on the lowest ground. In front of you the fields climb in four big steps, each step a different colour, and wrap
round to the left and right like the rows of a theatre. One stream comes out of the rock at the very top, runs
down the middle, falls over every step, and leaves the isle beside the landing as a waterfall into the sky. The
Mining Isle goes **down** a pit, ring by ring; this isle goes **up** with the water, step by step.

```
                         N  (pad from Clucksworth arrives here)
                         |
              . - ~ ~ [ LANDING ] ~ ~ - .          edge fall
          . '      Elsie    Harvest Hall   ' . ~~~~~ off the isle
        .'   First Furrow (lesson)    Pip    \  |
       /   ================ step 1 ===========\ |      T0  The Landing        y 107   wheat
      |  w   Market Barn (Hattie)      w  c    ||
      |  w  c  c   GOLDACRE    w  w    c  c    ||      T1  Goldacre           y 114/116  wheat, carrot
      | ================== step 2 ============ ||
 west |  p  b   Oven House (Bram)  Marta  p  b  | east
 rim  |  p  b   ROOTSTEPS   water wheel   Wren  |      T2  Rootsteps          y 123/125  potato, beetroot
 woods| ================== step 3 ============= |
      |  cane  Granary (Gus) + wart cellar      |
       \ cane   CANEWATER   pumpkin melon Tobias/      T3  Canewater          y 132/134  cane, pumpkin, melon
        \ ================ step 4 ============ /                                         (+ Nether Wart, cellar)
         '.    the Mill (miller)   glasshouse .'       T4  Springhead         y 141      the mill, the spring
           ' .      ( the SPRING )         . '
               ' - . _ The Crown _ . - '               rim woods and crags up to y ~158
                         |
                         S
   === step: a dry-stone wall seven blocks high; the road climbs it by one flight; a sluice stands at its head
   ~~~ the stream; it falls over every step beside the road
```

Sizes: the swap box is chunk-aligned x -496..-113, z 416..783 (it covers the whole old Eldervale footprint, so
the old isle is gone after the swap, and it ends west of the Mining Isle's chunks). The isle itself is about
285 x 305 blocks, centre -300 / 620. The landing stays where the pad drops the player today: -303.5 107 485.5.
The lowest rock is above y 64, so the isle never reaches the mainland's ground and the swap can cut at y 64.

## Decisions taken (section 0 of the handoff; Robb: "bei allen Punkten deine Empfehlung")

| # | Taken | What it means here |
|---|---|---|
| D1 | a) terraced valley | the horseshoe above: spring at the top, water down through stepped fields to the landing, the houses along the stream |
| D2 | a) in place | mmo-r `world`, old footprint, pads untouched; east edge x -113 |
| D3 | a) 1 to 1.5 h | the landing + four terraces, gates at Farming 5 / 12 / 20 / 30 |
| D4 | a) reserved only | a walled plot beside the spring (mark `glasshouse_site`) stays empty |
| D5 | a) more crops | wheat, carrot, potato, beetroot, cane + pumpkin and melon on terrace 3 + Nether Wart in the cellar under the Granary |
| D6 | a) keep the cast | the eight keep name and role, new places; two new marks: a miller at the top, a cellar keeper |
| D7 | a) keep the systems | every system gets a place (table below); nothing is cut |
| D8 | a) our own builds | everything drawn in code from one farm kit; nothing pasted |
| D9 | a) look first | design, generator, previews, props, places config; Java is left for Opus |

Assumptions made on top of that (Robb was not asked; say no to any of them):

- The valley opens **north**, because the pad's arc comes from the north (Clucksworth) and must not be blocked.
- Terraces are **height bands**: a crop's y says which terrace it is on. That is what `farm-terraces` hands the
  plugin (plus a box and the gate's spot), so no outline has to be measured.
- The gate of a terrace is a **sluice** at the head of its flight of steps: the player opens it, the water runs
  into that terrace's ditches (a display effect, Opus). A level too low: the sluice does not move.
- The landing level has wheat of its own (the lesson field and one more), so Farming 1 to 5 can be played before
  the first gate.
- Names of terraces, of the two new people and of the valley are proposals.
- The old plot ids the code names stay (`harvest_hall`, `oven_house`, `hive_lodge`, `market_barn`, `old_granary`);
  the others are new.

## The terraces

| Terrace | Stand y | Opens at | Crops | Colour from afar | Buildings and people | Strand stage (proposal) |
|---|---|---|---|---|---|---|
| T0 The Landing | 107 | at once | wheat | gold beside the grey stage | Landing stage, Harvest Hall, the lesson field First Furrow; **Elsie** (warden, lesson), **Pip** | FA2: Elsie's lesson (Ripe Glint, a Prize Crop), as today |
| T1 Goldacre | 114, 116 | Farming 5 | wheat, carrot | gold and orange | Market Barn; **Hattie** (Harvest Orders) | FA3: open the Goldacre sluice; Barnstorm Rake + set at Hattie (T2 gear) |
| T2 Rootsteps | 123, 125 | Farming 12 | potato, beetroot | green and dark red | Oven House with the water wheel, Hive Lodge on the east meadow; **Bram**, **Marta**, **Old Wren** | FA4: open the Rootsteps sluice; 3 Compressed Wheat to Bram (was the Larder) |
| T3 Canewater | 132, 134 | Farming 20 | cane on the stream's banks, pumpkin, melon; Nether Wart in the cellar | tall green, orange dots | Old Granary with the wart cellar under it; **Gus**, **Tobias** (pumpkin patch), the cellar keeper | FA5: open the Canewater sluice; one Prize Crop to Gus (was the Larder) |
| T4 Springhead | 141 | Farming 30 | a show field of every crop | the mill's sails over everything | the Mill, the spring pond, the reserved glasshouse plot; the miller | FA7: open the Springhead sluice; The Haymaker (T3 gear); outlook: T4 gear needs a Trophy Fish |

Levels and amounts are proposals; they stand in one table (`TERRACES` in `isle.py`, written to `farm-terraces`
by `places.py`), not in code. Farming 30 is about 8,600 XP, about 2,150 ripe crops without bonuses.

## The road and the water

- **One road**, the Steps Road: from the landing stage south past the Harvest Hall, up the valley on the stream's
  west bank, over a bridge on every terrace, up each scarp by one broad flight (half a block per block). Every
  house, person, gate and field way hangs on it; `check.py` walks it from the landing and fails otherwise. Marks
  `path_NNN` every few blocks for the strand's arrow.
- **Field ways** leave the road on every bench and run along the foot of the walls; low steps join the two
  benches of a terrace.
- **The stream** is the isle's spine: the spring comes out of a cleft in the Crown, fills the spring pond, turns
  the mill's race, falls over step 4, runs between cane banks, falls over step 3, turns the Oven House's wheel,
  falls twice more and leaves the isle east of the landing (the fall you see from the pad). Ditches one block
  wide branch off along every field band, so **every farmland block is within four blocks of water** (checked).
- Fall damage is vanilla: the walls between terraces are seven blocks (a hurt, no death), the isle's edge kills.

## Where today's systems live

| System | New home |
|---|---|
| Field lesson (`FieldLesson`) | First Furrow, the hedged wheat field beside the landing (marks `lesson_field`, `elsie`) |
| Harvest Orders | Hattie's counter in the Market Barn, T1 |
| Oven House (`Bakehouse`) | T2, on the stream, with the water wheel |
| Crop Mastery | Gus in the Old Granary, T3 |
| Bee Bloom, Harvest Moon (`IsleEvents`) | Old Wren's Hive Lodge and the flower meadow on T2's east flank (mark `bee_meadow`) |
| Prize Crops, Ripe Glint, featured crop | every field; the featured crop's board stands at the Harvest Hall (mark `featured_board`) |
| Bird scare, scarecrow | a scarecrow prop in every field band (marks `scarecrow_N`); the zone is the whole isle |
| Plot discovery (`IsleCompass`) | the plots of `farm-isle-plots`, written from the marks |
| Seed Stall | a stall bay of the Market Barn (mark `seed_stall`) |
| Wart cellar (new) | under the Old Granary: a vaulted cellar on soul sand, reached by a stair inside the Granary |

## Props (our own models, `gen_world_props.py`, codes from 8481)

Built (step 4; shapes and textures in `AetherionItems/tools/farm_props.py`, codes 8481..8503 on
`minecraft:turtle_scute`, drawn by `prop_preview.py`: `shots/props.jpg`):

- Lamps: `farm_lamp` (a crook post on a fieldstone foot, the lantern hanging from its tip), `farm_lamp_hang`,
  `farm_lamp_stand`: no vanilla lantern stands on the isle.
- Work: `mill_sails` (four sails as one wheel; the plugin turns the display), `water_wheel`, `sluice_gate` and
  `sluice_gate_open` (one per terrace; the plugin swaps the model when the terrace opens).
- Fields and yards: `scarecrow`, `hay_bale`, `hay_rick`, `farm_crates`, `farm_trough`, `bee_skep`, `hand_cart`,
  `field_sign_<crop>` (eight crops, at a corner of every field), `farm_bench` (two seats, `WorldSeats`).

No vanilla work blocks as scenery (no composters, barrels, chests, furnaces).

![props](shots/props.jpg)

## The plugin's places (step 5)

`AetherionFarming/tools/isle/places.py` writes the config sections from the isle's marks into
`out/config/farming-config.yml` (footprint, landing, plots, cast, bird-scare zone, the new `farm-terraces` and
`farm-isle-scarecrows`); the README beside it lists what each section holds. Not in the jar's config yet.
Assumptions in it: the field places are named "terrace + crop" (Goldacre Wheat, Rootsteps Potatoes ...); the big
first-visit title only for Harvest Hall and the Mill; the old place ids that no longer exist (Mirror Pond, the
hamlet ...) are dropped without a migration (no beta yet).

## The way into the world (step 6, built and rehearsed offline only)

`export.py` writes the stage (the isle's chunk sections from y 64 up, props, manifest); `graft.py` puts it into a
world in place and keeps everything below y 66 (the mainland under the isle). Rehearsed on a made-up world only
(`graft_selftest.py`). Assumption: on the live world there is a gap between the mainland's top (about y 65) and
the old isle's underside that holds y 66; the dry run of `graft.py` shows it and must be read before any swap.

## Reserved for later (not built)

- The endgame place: `glasshouse_site`, a walled empty plot beside the spring on T4.
- Turning sails and wheel, farmhands at work, carts on the road, the daily golden-field hunt (marks are there).
- The Atlas book, the minimap sheet (the generator's top view is the source), German texts.

## Pictures

From the generator's dump, drawn by the Morningbell ray caster in the game's light (`views.py`). Props are item
displays the caster cannot draw: blocks stand in for them (lamp posts, scarecrows, the mill's sails, the sluices).

| Picture | What it shows |
|---|---|
| ![approach](shots/anflug.jpg) | `shots/anflug.jpg`: flying in from the pad: the landing stage, the Harvest Hall, the terraces rising to the mill, the edge fall |
| ![iso](shots/iso.jpg) | `shots/iso.jpg`: the whole isle as a model, from the north-east |
| ![top](shots/oben.jpg) | `shots/oben.jpg`: from above with the places named (the source for a minimap sheet) |
| ![walk](shots/rundgang.jpg) | `shots/rundgang.jpg`: the walk from the landing to the spring, sixteen stops |
