# Main island polish: Anker Harbour, Gullrest and the bay's small boats (2026-12-17)

Robb's walk: the harbour has "eine massive reihe häuser, die faktisch, keinen sinn und 0 inszenierung haben", the
houses by the water have no real use, the market stalls look great "aber, wozu? kein händler?", "Tackle hat auch
ein ganzes village, ohne das was passiert?", and the odd boats at Tackle's jetty: "die, weg. durch props wenn dann
ersetzen". The harbour as such, the lighthouse, the water and the ships are what Robb likes: those stay as they
were.

Branch `claude/mainisle-polish-harbour`. Generator only (`AetherionHub/tools/mainisle/harbour.py`, `shore.py`,
`props.py`) and the prop models (`AetherionItems/tools/main_props.py`, codes 8781..8795). check.py on a full build:
54 checks, 54 green, 0 red. **Nobody has seen any of this in game yet**: the pictures are the ray caster with the
props drawn in (`propview.py`).

## Anker Harbour: 28 buildings became 15, each for something

Before: 17 houses without a use and 6 warehouses in two rows, plus fish hall, harbour master, tavern, shipwright's
shed and crane house. Now every building says what it is for (`b.role`, which the interiors pass furnishes by):

| Building | Plot (x, z) | Role | Staging outside |
|---|---|---|---|
| Fish hall | -44..-30, -294..-284 | `fish_hall` | open hall, fish tables, the fishmonger |
| Chandlery | -26..-16, -294..-280 | `chandlery` | chandler's sign, oar rack, rope, casks |
| Store | -13..-5, -294..-280 | `warehouse` | doors open, handcart, sacks |
| Harbour master's office | 18..27, -294..-280 | `office` | the lookout tower (unchanged) |
| Tavern | 53..66, -294..-280 | `tavern` | its ale tables and casks on Anker Square |
| Customs house (new) | 68..76, -294..-280 | `customs` | arched door open under the King's crest, toll sign, beam scale, goods |
| Crane house | 80..90, -302..-295 | `crane` (new word) | the Great Crane's load over a lighter (now a prop) |
| Warehouse | 94..104, -294..-280 | `warehouse` | doors open, crates and sacks |
| Shipwright's shed | 108..120, -294..-282 | `shipwright` | hull on the stocks, timber yard east of it |
| Net loft (new) | -31..-21, -275..-267 | `net_loft` | drying green: nets on poles, racks |
| Sail loft (new) | -17..-7, -275..-267 | `workshop:sailmaker` | a sail spread out half sewn |
| Sailors' lodging (new) | 63..75, -275..-267 | `inn` | benches and a pear tree on the green |
| Cooperage (new) | 112..122, -275..-268 | `workshop:cooper` | the cooper's work, barrels |
| Ropewalk (hand-built) | 78..109, -275..-271 | (no Building) | the jack and the strands over their stakes |
| Boathouse (hand-built) | 95..103, -312..-303 | (no Building) | on piles: a boat inside, oars in the rack |

Where the houses stood: the market square, greens with nets and racks, the cooper's and the shipwright's yards,
three fruit trees, benches. `crane` is a new role word (no word of the list fits a crane house). The ropewalk and
the boathouse are not `kit.Building`s; they are staged as they are and need no furnishing.

## The market: three stalls with their keepers

Where two warehouses stood (square -4..17, -294..-270): a U of stalls round a well, open to the quay. Each stall shows
its trade with a wares prop beside it, its keeper stands two cells before it, facing as it does. The keepers are
the live game's `stall_crumb`, `stall_brine` and `stall_tack` (QuestNPCRegistry: "Anker market square, ambient
stalls"), who had no spot on the new island yet:

| Stage (feet) | Facing | Stall | Wares |
|---|---|---|---|
| `stall_crumb` 0 65 -285 | east | bakery stall -2 65 -285 | `breadwares` -2 -288 |
| `stall_brine` 12 65 -285 | west | fish stall 14 65 -285 | `brinewares` 14 -288 |
| `stall_tack` 6 65 -274 | north | gear stall 6 65 -272 | `tackwares` 9 -272 |

Mark `harbour_market` 6.5 65 -284.5. The old stalls on Anker Square (no one behind them) gave way to the tavern's
ale tables.

## Gullrest: a hamlet at work

9 cottages became 7 (`cottage`) and the smokehouse (`smokehouse`). The two cottages by the landing gave their
ground to a net yard (north of the lane) and a fish yard (south of the smokehouse): a line of nets on poles, a boat
upside down on trestles for her paint, the fire pit with its kettle, woodpile and block; the gutting table, drying
racks, barrels; flakes of fish drying on the shingle; creels on the beach and the jetty. Three fisher folk have
stages at that work, each 12 or more from Tackle and from each other:

| Stage (feet) | Facing | At |
|---|---|---|
| `gull_netmender` -90 67 -380 | south | before the nets |
| `gull_caulker` -74 65 -387 | east | facing the boat on her chocks, tar pot by her |
| `gull_gutter` -83 67 -358 | north | before the gutting table |

Tackle's stage (`fisher` -77 65 -372 east) is unchanged. No other NPC stage moved.

## The boats

The three rowing boats of slabs, stairs and trapdoors at Gullrest's jetty (`shore.dinghy`) and the block-built
lighter at the Great Crane are gone. Props now: 2 moored at Gullrest's jetty, 1 caulked on the shingle, 1 on
trestles; 5 moored at the harbour (the three quay ladders and the fish jetty), 1 in the boathouse, the lighter
under the crane. Mirror Mere's boat was a prop already; the cog, caravels, carrack and longboat are ships and stay.

New models (`main_props.py` `_NAMES`, `gen_world_props.py` writes them): 8781 `boat_moored`, 8782 `boat_beached`,
8783 `boat_trestles`, 8784 `lighter`, 8785 `fire_pit` (lit), 8786 `net_poles`, 8787 `sail_spread`, 8788
`cooper_work`, 8789 `rope_jack`, 8790 `rope_stake`, 8791 `wares_bread`, 8792 `wares_brine`, 8793 `wares_tack`, 8794
`ale_table`, 8795 `oar_rack`. 8796..8799 are free. New textures: `boat_blue`, `boat_red`, `boat_white`,
`boat_tar`, `crust`.

## Kept as the game reads it

The landing pier and the arrival lane (x 40.5), `bell_wharf` 46 66 -301 and `bell_tower` 25 67 -294, the
merchant's sample chest cell -6 65 -296 (air on stone, nothing beside it), every harbour NPC stage, the High Street
ramp to the Harbour Gate, the Gate Belvedere, the ships, the lighthouse and its cap. The town banner pole at x 30
stands one cell further out (-295), clear of the harbourmaster's talk (props.py moved it there before).

## To go live

- Resource pack: the 15 new models and 5 textures must be in the served pack (`build_served_pack.py` from the live
  zip), or the new props show as turtle scutes.
- The six new stages need their NPCs placed: `places.py` drafts (quests-npcs, quests-cast) from a build of `main`
  after the merge; `gull_*` are new ids (the life helper's cast), `stall_*` exist in QuestNPCRegistry.
- Then build the island from `main` and swap the world as usual.

## Pictures

`/mnt/project-files/mainisland/polish/harbour/`: `harbour_01_from_belvedere`, `harbour_02_from_water_east`,
`harbour_03_from_water_west`, `harbour_04_market`, `harbour_05_market_above`, `harbour_06_waterside_east`,
`harbour_07_waterside_west`, `gullrest_01_air`, `gullrest_02_shore`, `gullrest_03_net_yard`,
`gullrest_04_fish_yard`, `boats_01_gullrest_jetty`, `boats_02_caulked_on_shingle`, `boats_03_boathouse`,
`boats_04_lighter_under_crane` (JPG).
