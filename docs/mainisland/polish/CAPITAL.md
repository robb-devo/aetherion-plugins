# Main island polish: Lullvane, the spawn and Clucksworth (2026-12-17)

Robb's walk of the live island: the spawn "unnormal überladen", the capital "VIEL zu überladen", every shop five
times, props "überall hingeklatscht" (performance), NPCs placed with no sense, and: rather fewer houses, each one
"extrem krass". Clucksworth is the model ("nahezu perfekt", the mill "top"), maybe one or two houses fewer.

Branch `claude/mainisle-polish-capital`. Generator only (`AetherionHub/tools/mainisle/`) plus seven prop models.
**Nobody has seen any of this in game.** Last full build: `isle.py` + `check.py` 54 checks, 0 red.

## Numbers (full builds, old live build v1 against this branch)

| | before | after |
|---|---|---|
| houses in Lullvane (civic buildings not counted) | 88 | 37 |
| props in the capital (box, y >= 74) | 466 in 117 chunks, fullest 15 | 147 in 60 chunks, fullest 6 |
| street-life notes in the capital | 316 (sign 26, awning 12, cask/sack/crate stores 207) | 51 (sign 12, awning 4, wares 21) |
| props within 24 blocks of the spawn | 20 (two tub trees, casks, the Crystal Desk, the board) | 14 (lamps, three benches, the hall's banners, Ledger's desk) |
| props on the whole island | 1363 | 1033 |
| Clucksworth cottages | 5 | 3 |

## The town

- Fewer, finer houses: `town.fine()` builds eight forms (gable, eaves, corner with a turret, stone with crow gables,
  tower, workshop with a lean-to, cross, hall), each with its oriel, dormers, chimneys and door in the middle bay.
  Lots are wider; landmark houses close the street views (the turret of the timber house east of the court, the
  spires of the apothecary and the jeweller on the High Street, the tower houses on Lantern Walk and Coopers' Lane).
- Lanes that only carried houses are gone (Bell Lane, Hall Lane, the old Scribes' Lane). The wall, the gates, the
  streets (High Street, South Street, Farm Road, Timber Road, Chandlers' Row, Coopers' Lane, Lantern Walk, Guild
  Street) and the civic plots stay; the lanes left are Smith Lane, Tanners' Lane, a short Scribes' Lane to the Guild
  Square and the Garden Walk. Every street keeps its riding width (check.py).
- Three squares where houses stood: the **Hall Garden** behind Ledger Hall (cross walks, a pool, hedges, four fruit
  trees, two benches), the **Well Square** of the crafts by the Farm Road (well, bench), the **Guild Square** before
  the Guild Hall (a tree, a bench, the registry and the notice board).
- Every house has a role (`lot.role`, on its door notes and its building record): 12 `shop:<trade>`, 1 `tavern`,
  1 `office` (the Guild Hall), `workshop:cooper`, `workshop:carpenter`, 21 `home`.

## One shop per trade (door cell, facing)

| trade | door | where | wares by the door |
|---|---|---|---|
| baker | 62 78 -216 north | market, south side | flour sacks |
| butcher | 75 78 -226 west | market, east side | block with cleaver, ham rack (new) |
| apothecary | 47 78 -215 north | market / High Street corner, spire | jars, baskets |
| jeweller | 27 78 -200 east | High Street, corner turret | glass case of gems (new), tub tree |
| clockmaker | 28 78 -193 east | High Street | long clock (new) |
| bookseller | 36 78 -197 west | High Street | book stack |
| tailor | -18 78 -136 north | Farm Road | dress form (new) |
| cobbler | -35 78 -160 south | Well Square | bench of boots (new) |
| potter | -29 78 -156 west | Well Square | jars and crocks |
| chandler | -15 78 -217 south | Chandlers' Row | rope coil, cask |
| saddler | -59 78 -144 south | Farm Gate | hitching rail |
| armourer | 53 78 -100 north | Lantern Walk | weapon rack |

Signs and awnings now go to shop doors only, one sign per shop with its own trade (awnings on four). No other house
carries a sign, in the villages neither (`streetlife.py`). The tavern has none; the inn's name board is civic.py's.
Houses get at most a bench or a flower box by the door; workshops show their stock (barrels, wood, sawdust).

## The spawn and the NPCs

The court keeps the fountain, three benches that look at it, the hall's two banner poles and lamps. The tub tree,
casks and the Crystal Desk are gone. Miss Ledger stands at her new writing desk before the hall. Moved (old feet ->
new feet, facing):

| id | before | after | with |
|---|---|---|---|
| auction_house | 21 78 -170 south (court) | 29 78 -180 east (the Exchange's High Street corner) | tally desk |
| liquidator | 15 78 -148 east (court) | 53 78 -180 east (Guild Square, Counting House) | Crystal Desk |
| isle_clerk | -5 78 -150 south | 64 78 -187 south (before the Guild Hall) | registry desk, notice board |
| bench_cynic | 32 78 -162 north (court) | 17 78 -147 east (his own bench, bell tower shade) | bench |
| fence | -26 78 -123 south | -23 78 -123 south (talk room was cut by a yard wall) | crates |

New: mark `notice_board` 68.5 78 -188.5 (the Guild Hall's board, a place for contracts later). New keeper stages at
the market: `stall_cloth` 70 78 -237 south, `stall_honey` 38 78 -221 north, `stall_flowers` 71 78 -220 north;
`trader` and `gear_trader` keep their stalls (48/62 78 -228 south). Five stalls, each readable from its counter:
produce, gear, cloth, honey (new model), flowers (new model). Unmoved: Ledger 10 79 -164, Temper's anvil 25 78 -93,
the bell 8 113 -148, the Deepgate, the gates, the spawn, fountain and market-cross marks.

## Clucksworth

Lots 60 and 61 of `farm._cottages` are gone: the two cottages west of the road between the farm yard and the
Millrace. They stood between the yard and the water mill and in the view from the south road. The other three keep
their lot ids; the shared random stream now gives them (and the green's oak and the orchard) other draws.

## New prop models (`AetherionItems/tools/capital_props.py`, codes on turtle_scute)

`stall_honey` 8940, `stall_flowers` 8941 (the isle stall with other goods and stripes), `ware_clock` 8942,
`ware_dressform` 8943, `ware_boots` 8944, `ware_jewels` 8945, `ware_meat` 8946. Note keys in `props.SIMPLE`:
`flowerbox`, `longclock`, `dressform`, `bootbench`, `jewelcase`, `meatrack`. They need the served resource pack.

## Files

`capital.py`, `town.py` (`fine()`, door roles; `house()` defaults unchanged), `streetlife.py`, `farm.py`
(`_cottages` only), `props.py` (six SIMPLE lines, `Placer.stall` takes world-prop stalls),
`AetherionItems/tools/capital_props.py`, `gen_world_props.py` (wiring), `world_props.json`, `gui_icons.json`,
the seven models and four stall textures.

## Open

- Live config: after the merge run `places.py` on the integrated build; `quests-npcs.patch.yml` then carries the
  moved auction_house, liquidator, isle_clerk and fence. `IsleCast.SEATS` (Java) still seats bench_cynic at
  32.5 78 -161.5; it should read 17.5 78 -146.5, yaw -90.
- The three new stall stages have no NPC in the live game yet (check.py lists them): keepers to cast.
- Anker's shops: signs now need `shop:<trade>` roles on harbour.py's lots.
