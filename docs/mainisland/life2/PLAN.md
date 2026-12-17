# The main island comes to life (round `islelife`, from 2026-12-17)

Robb walked the live island after round `islepolish` (2026-12-17 11:39 CET). He likes the interiors, the calmer
capital, Mount Skyreach and the new Shabby Mine ("kranke map"), but the people are still wrong: "im kern geht das
immernoch gar nicht", "VIEL zu random". His standard is Witcher 3's Novigrad: everyone has a place, a reason to be
there and a day; the small routines nobody notices but everyone would miss ("eine brutal geile stille Bestätigung").
He wants 10 to 15 really strong events, one or two per area, absurdly clean and efficient, running as soon as a player
could see them (render distance, not five blocks before).

**Live since 2026-12-17 17:38 CET** (round `islelife`, PR #479, main `1d87a4f4`; `docs/PROJECT_STATE.md`, main island
section); nobody has seen it in a client yet.

This file is the plan everyone in the round works from. The survey behind it: `build/polish-int1` (= the live stage).
What is built: `SCENES.md` (the moving half: cog, crane, slip, boats, lamps, bells), `QUESTS.md` (quest side,
people's engine, errands tracker), `ROSTER.md` (who lives and works where, nights, evenings, checks, the delta stage).

## 1. What the survey found

- 64 NPC stages; **every one stands outdoors**, mostly in front of the building it belongs to: Miss Ledger 5.5 blocks
  in front of the hall (#51), the auctioneer at the exchange's wall (#53), Temper 6.5 blocks from his forge (#59) with
  his anvil outside, the isle clerk, the liquidator, the bazaar, trader and gear trader in the street.
- Homes are **shared** by strangers: Temper and the bookie (#31), the tourist and the clothier (#24), the honey seller
  and the porter (#43), the innkeeper and the painter (#45), the gutter and the angler (#80), the hen keeper and the
  farmer (#96), the lumberjack and the beekeeper (#111). Robb saw Temper "random in a house with another NPC".
- Of 112 buildings, most have **nobody**: 14 of 21 homes in Lullvane, all eleven shops (apothecary, armourer, baker,
  books, chandler, clock, cobbler, jeweller, potter, saddler, tailor), both workshops, the library, the stable, and in
  the harbour the chandlery, customs, net loft, sail loft, cooperage, both warehouses, the lodging house, the butcher.
- A quest NPC clicked away from its post "walks back to its post" first (Temper "rennt zum Anvil").
- Island errands (`IsleErrands`, Hettie Comb's and eight more) show a 10 s note and nothing else: no tracker entry,
  no arrows. They were made "not quests" on purpose.

## 2. Rules (from Robb's words)

1. **One place, one person, one meaning.** Every NPC with a trade works at a place that fits it, inside its own
   building at a counter, desk, anvil or table (a stall keeper behind the stall, a fisher at the water). The building
   shows the trade (sign, interior, wares).
2. **One private building, one owner.** A home, shop or workshop belongs to exactly one NPC, nobody else sleeps there.
   Public houses (tavern, inn, hall, casino, library, fish hall, market) have their staff and, at their hours, guests.
3. **Every building has a use.** A home has a resident who leaves in the morning and comes back at dusk; a shop has
   its keeper and its hours; a workshop its craftsman at work. Ordinary citizens are welcome ("normalos").
4. **Findable always.** Quest NPCs and service desks never leave their own building. Service desks (bank, exchange,
   auction, bazaar, isle clerk, quartermaster, casino, fence, bookie) are open day and night, with a lamp on the
   counter at night. Quest NPCs work at their place by day and sit at it by night, except where a night shift makes it
   better: **Temper sleeps upstairs in his forge and his journeyman keeps the anvil at night** (Robb's idea). A player
   who needs Temper at night is led to his bed; a click wakes him, he sits up and talks.
5. **Talk where they stand.** No NPC walks back to a post before it talks. Every post a quest NPC can be clicked at has
   the talk field's room (`check.py` `stage_room`: 3 cells each side, 4 high, 3 deep in front).
6. **Nobody says their own name first.** The name is on the badge. No line opens with the NPC's own name or "I'm X".
7. **Events: few and very good.** 10 to 15, one or two per area. Each runs while a player could see it and stops
   when nobody can; when a player arrives it is already in the right state for the hour (never starts from zero in
   front of them).
8. **Efficient by construction.** Only what a player can see moves. Displays and NPCs move with client-side
   interpolation, never per-tick block changes. Hard budgets per scene and in total (section 6).

## 3. Who lives and works where (the roster)

The roster is generated (`tools/mainisle/roster.py`, new) from the building records (`w.buildings`: role, door,
rooms, interior posts) and written to `out/config/roster.md` (a table) and into the life plan. The rules it follows:

- Each trade NPC gets the building whose role is its trade; if none fits, a free home nearby is **re-roled** to the
  trade (its interior is furnished for it). Each ambient NPC gets one home of its own in its quarter.
- The work post is an interior post facing the door with the talk field's room; the counter (or desk, anvil, table)
  stands between the NPC and the door where the room allows.
- Homes: an NPC who leaves at dusk goes to its own home; at night it sleeps there (pose `sleeping` on a bed prop) or
  sits by its hearth (pose `sitting`).

### Lullvane

| building | use | owner (and night) |
|---|---|---|
| hall #51 | registry | Miss Ledger at the great table, by night at the same table by lamplight |
| office #20 | isle office | the isle clerk |
| exchange #53 | auction house | the auctioneer |
| bank #54 | bank | the crystal liquidator |
| home → bazaar (near the market) | bazaar | the bazaar keeper |
| storehouse #57 | the Stash | the quartermaster; the market porter fetches from here |
| casino #55 | casino | Vince (host); guests in the evening |
| home → betting office (near the casino) | bookmaker | the bookie |
| home → pawnshop (back street by the west wall) | pawnshop | the fence |
| forge #59 | forge | Temper by day at his anvil **inside**, asleep upstairs at night; his journeyman (new) on the night shift |
| stable #60 | stable | a stable hand (new) |
| tavern #29 | tavern | a tavern keeper (new); guests at night |
| inn #58 | inn | the innkeeper (larder); the tourist rents a room |
| library #56 | library | a librarian (new); Rook plays chess in the reading room by day |
| shop:apothecary, baker, books, chandler, clock, cobbler, jeweller, potter, saddler, tailor | shops | one keeper each (new; the trader takes the chandler's, the gear trader the armourer's) |
| workshop:carpenter, cooper | workshops | a carpenter, a cooper (new) |
| the other homes | homes | the stall keepers, porters, water carrier, painter (studio), bench philosopher, road mender, lamplighters, the watch, and a few citizens (new) |

### Anker Harbour

| building | use | owner |
|---|---|---|
| office #65 | harbour office | the harbourmaster (desk; on the quay with his ledger when a ship comes in) |
| customs #67 | customs | a customs officer (new) |
| warehouse #62 | the merchant's house | the merchant, his sample chest inside (it already is) |
| warehouse #63 | warehouse | the warehouse keeper (new); the cargo goes in here |
| crane #69 | crane | the crane hand at the treadwheel |
| fish hall #64 | fish hall | the fishmonger at his counter |
| tavern #66 | tavern | a tavern keeper (new); the fry cook in its kitchen; the busker in the evening |
| inn #72 | lodging house | a landlady (new) |
| chandlery #61, net loft #70, sail loft #71, cooperage #73 | trades | a chandler, a net maker, a sailmaker, a cooper (new) |
| shipwright #68 | shipwright | Rivet and his apprentice (new) at the slipway |
| butcher #19 | butcher | a butcher (new) |
| the quay | outdoors | dock hand, quay porter, Egon (lines and moorings), fish scaler at the fish tables, town crier, sweeper, lamplighter, the three market stalls |

### The rest

- **Gullrest:** Tackle at his net shed (he never rows out: players need him); five fisherfolk, each with a cottage of
  their own, two of them crew the boats of event 3; the smokehouse is worked in the evening.
- **Clucksworth:** the farmer (farmhouse #96, barn #95), the hen keeper (own cottage), Lark (her house #98), the pet
  scout (cottage #101), a miller (new, the mill #99), a farmhand (new, cottage #102).
- **Eastwood:** the lumberjack (lodge #106), the timber clerk (office #105), a sawyer (new, #103), Hettie Comb at the
  Old Mead House (#111) alone.
- **Southridge:** the foreman (shift house #83), the assayer (assay office #85), the quarry broker (weigh house #84);
  the five miners of the crew live in the miners' row (#89-#93), one house each.
- **Elsewhere:** the surveyor (office #94), the lighthouse keeper (#82), the hermit (his hut #110 and his fire), the
  troll at the toll hut (#109), the Colosseum's proctors with two recruits (new).

New NPCs get a name, a title, a skin of their own trade (painted, `docs/npc/skins/paint_skins.py`), three to five
lines in English and German, a voice, a hand item, works and a day, like the ambient cast of round `islepolish`.

## 4. The fifteen events

Times in ticks of the day (0 = 06:00, 6000 = noon, 12000 = 18:00, 18000 = midnight). "Watched" = a player within the
scene's range (default 144 blocks, the display tracking range is 128).

| # | area | event | moving parts | actors (life plan) |
|---|---|---|---|---|
| 1 | Anker Harbour | **The trade cog.** Comes in through the bay mouth (~1000), moors at the crane's berth, the crane hoists crates out of its hold onto the quay until ~6500, the crates go into warehouse #63; casts off (~8000) and sails out. The harbour bell rings as it comes in. | cog (hull, mast, sail, flag), crane hook and load, crate stacks on the quay that grow and shrink | crane hand at the wheel, dock hand and quay porter carry crates to #63, Egon takes the lines, the harbourmaster on the quay with his ledger |
| 2 | Anker Harbour | **The new boat.** On the shipwright's slip a boat grows over five days (keel, ribs, planking, deck and mast, paint); on the sixth morning it slides down the slip, floats, and sails out of the bay; a new keel is laid. | hull stages, launch slide, the boat sailing out | Rivet and his apprentice saw and hammer at it by day |
| 3 | Gullrest | **The fishing boats.** At dawn two boats row out to their grounds, the crews haul nets and lines all day, row back at dusk; baskets go to the smokehouse, smoke from its chimney in the evening. | two rowing boats with crews, oars, nets, smoke | two fishers per boat (crews sit in the boats while out), Tackle stays ashore |
| 4 | Lullvane and roads | **Lamps.** Lamplighters walk the town at dusk and light lamp after lamp, and put them out at dawn; the lamps along the long roads come on in a wave from the town gates outwards. | lamp props lit/unlit, their light | two lamplighters (capital, harbour) |
| 5 | Lullvane | **Market and shutters.** At dawn the stall keepers uncover their stalls and the porter brings crates from the storehouse; shops open their shutters; at dusk covers and shutters go back. | stall covers, wares, shutters | stall keepers, porter, shopkeepers |
| 6 | Lullvane | **The night watch.** Two watchmen with lanterns walk the walls and the court at night; the change of the guard at the north gatehouse at dawn. | the lanterns they carry | two watchmen, one gate guard by day |
| 7 | Lullvane | **Temper's forge.** By day Temper at the anvil (sparks, the forge glows), at dusk the journeyman takes over, Temper climbs to his bed; by night the journeyman sharpens and stokes. | forge glow, sparks | Temper, journeyman |
| 8 | Clucksworth | **Mill and field.** The mill wheel turns; one field ripens over three days, is reaped on the fourth (farmer and farmhand with scythes, sheaves on the cart) and sown again. | the wheel, the crop's ages (block states), sheaves | farmer, farmhand, miller carries sacks |
| 9 | Eastwood to Lullvane | **Honey to market.** Hettie works her hives (bees, smoke); in the morning a jar crate goes with the porter's cart to the honey stall in Lullvane, which sells out through the day. | bees, the stall's jars | Hettie, the honey seller |
| 10 | Southridge | **The shift.** The shift bell at dawn, the miners walk from their row to the shift house and down, ore carts roll out of the adit to the sorting shed all day, at dusk they come up and go home; one watchman at night. | ore carts on the tracks, the cage | the five miners, the foreman, a night watchman |
| 11 | Seawatch Head | **The lighthouse.** The keeper climbs at dusk, the fire is lit, a beam sweeps the sea all night, out at dawn. | the beam, the fire | the keeper |
| 12 | Mount Skyreach | **The High Bell and the troll.** The summit bell rings at noon (heard far); now and then a traveller crosses the Tarn Bridge and pays the troll his toll. | the bell's swing | the troll, a traveller (new) |
| 13 | the roads | **The carter.** A merchant's cart drives the King's Road by day: harbour, capital gate, Clucksworth and back. | horse and cart | the carter (new) |
| 14 | the Colosseum | **The drill.** The proctor drills two recruits on the forecourt by day (blocks, strikes, a fall, laughter). | wooden swords | proctor, two recruits (new) |
| 15 | Whisperwood | **The hermit's fire.** Moss gathers by day, at dusk he lights his fire and plays a tune; embers at night. | fire, embers | Moss |

## 5. Smaller points

- **Errands are real.** An accepted errand stays top right (title, n/total, the next hint) until done or failed, and
  the purple arrows lead to its next spot. What was accepted last leads; a finished errand hands the arrows back to
  the tracked quest. The hint shimmer stays.
- **Lamps on the long roads and paths** (generator): a lamp post every 24 to 32 blocks on the King's Road and the
  long paths, on the side away from the slope, never in a path's way; at night they are lit (event 4).
- **Signposts in the city** to the skill areas and places (Mining → Southridge, Fishing → Gullrest, Farming →
  Clucksworth, Foraging → Eastwood, Combat → the Colosseum and the Borderlands, the Deep → the Deepgate, Harbour,
  Mount Skyreach): props with painted boards at the gates and the main crossings.
- **Shabby Mine:** every stair between its levels gets one more block of headroom (no bumping the head); the crew
  look like miners (helmet with a lamp, dusty clothes, pick or shovel in hand).
- **Temper's anvil** moves into the forge (it is MountChain's shoeing anvil and the Items booster anvil); the old one
  outside goes.

## 6. Engine, data and budgets

Two halves, one clock (the world's day time):

- **Moving things** (AetherionItems, new package `items.scene`, next to `WorldDecor`): the cog, the boats, the crane's
  load, hull stages, the beam, the wheel, the carts, covers, shutters, crop ages, lamps lit/unlit. Read from
  `scenes.json` (written by `tools/mainisle/scenes.py` from the built island: anchors, paths, the timetable).
  Non-persistent displays spawned only while watched, tagged and swept at start; moved with teleport interpolation;
  a scene that becomes watched is put into the state its timetable says for this tick.
- **People** (AetherionQuests `LifeDirector`): the actors follow the life plan, whose posts and hours for each scene
  role come from `scenes.json` (life.py reads it), so both halves agree by the clock alone. One live link only:
  Core API `LampAccess` (Items implements, Quests calls): the lamplighter's work lights or snuffs the lamp in front
  of him.

### The links between the halves (fixed, all three of us build against them)

- **Core API `SceneAccess`** (`AetherionCore/.../core/api/SceneAccess.java`, `AetherServices.scenes()`): `seat(world,
  scene, seat)` (where a rider of a scene's boat or cart is now, or null while it is not out), `lamp(world, x, y, z,
  lit)` and `lampLit(...)` (a lamp by its light block). Core's `world.scene` implements and registers it.
- **`scenes.json`** (the world folder, next to `decor.json`; written by `tools/mainisle/scenes.py`, carried by
  `export.py` and `graft.py` like `decor.json`): the scenes, their anchors, paths and timetables, the lamps' hours.
- **`out/config/scenes-roles.json`** (scenes.py, for life.py): `{"roles": [{"scene": id, "role": "crane_hand",
  "npc": "<life id or a new id>", "posts": [{"key": "cog_wheel", "at": [x, y, z], "yaw": f, "acts": [...],
  "hours": [from, to], "pose": "stand|sit", "ride": {"scene": id, "seat": n}}], "note": "..."}]}`. life.py makes
  them the NPC's posts and puts their hours into its day.
- **The life plan's posts (quests-life.json, version 2)** may carry, besides `at yaw kind acts talk`:
  `"pose": "sit"` with `"seat": [x, y, z, yaw]` (sits there), `"pose": "sleep"` with `"bed": [x, y, z, yaw]` (lies
  on the bed; a click wakes it, it sits up and talks, lies down again when left alone), `"ride": {"scene": id, "seat":
  n}` (sits in the scene's seat while `SceneAccess.seat` gives one, else stands at `at`), `"lamp": [x, y, z]` with
  `"lamp_on": true|false` (the work `light_lamp` lights or puts out that lamp). Every post a quest NPC can be clicked
  at has the talk field's room; a clicked NPC talks where it stands (it never walks back to its main post first).

Budgets: at most 30 displays per scene and 150 in total; a watched scene does O(its parts) work every 2 to 5 ticks;
no scene changes a block more than once per its phase; NPC routines run within 96 blocks (`npc-life.routine-range`,
the NPC visibility distance) and at most 12 walkers at once.

## 7. The round

- Branch `claude/islelife` from `main` (44cad42b, with the Foraging Isle). Work branches merge into it.
- **The stage holds only the chunks this round changes** (delta against the live stage `18ab8781`) and **never a
  chunk of the Foraging Isle** (chunks x 31..66, z -33..1 = blocks x 496..1071, z -528..31). `graft.py`'s decor
  merge must keep every prop outside the chunks it replaces.
- Live configs patched leaf by leaf (Quests `npcs.yml` positions of every moved NPC; others as they come up).
- Not before the Foraging thread says its round `forageisle` is done.
