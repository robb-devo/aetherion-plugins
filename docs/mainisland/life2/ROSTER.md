# Who lives and works where (round `islelife`, 2026-12-17)

Robb after his second walk (2026-12-17, 11:39 CET): the NPCs stood "VIEL zu random"; every NPC its own house or place
that fits it, inside (Miss Ledger at her table, the auctioneer in the auction house, Temper alone in his forge), no two
NPCs in one private house, every house a living use, a city that feels real. This is how the generator does it and
what it checks. PLAN.md sections 2 and 3 are the plan; this is what is built. Numbers from build 7 (`check.py` 61/61).

## 1. The roster (`roster.py`)

- **Every building a use, private ones one owner.** 112 buildings, 0 without a use, 67 owners, 21 public houses with
  staff (hall, exchange, bank, casino, library, inn, both taverns, fish hall, the lodging house ...). Four homes got a
  new use: #21 bazaar, #33 betting office, #50 pawnshop, #72 the harbour's lodging house. One home stands empty (#30).
- **Quest NPCs inside their own building.** 21 stages moved in: isle_clerk #20, bazaar #21, gear_trader #27, bookie
  #33, trader #44, fence #50, ledger #51, auction_house #53, liquidator #54, vince #55, quartermaster #57, larder #58,
  booster_tutor (Temper) #59, merchant #62, harbourmaster #65, rivet #68, foreman #83, ore_ledger #85, farmer #95,
  lark #98, timber_clerk #105. Behind a counter or desk where one stands (talk field: `check.py desk_room`), else with
  the talk field's whole room (`stage_room`). Temper's real anvil block moved in beside him.
- **Five stay in front of their building** (no cell inside keeps the talk field's room): fishmonger #64,
  lighthouse_keeper #82, quarry_broker #84, surveyor #94, pet_scout #101. Seven street desks of the old stages are gone.
- `npcs.yml`: the 21 moved NPCs need their new spot in the live Quests `npcs.yml` (draft
  `AetherionHub/tools/mainisle/out/config/quests-npcs.patch.yml`; patched leaf by leaf, never overwritten).

## 2. Days and nights (`life.py`)

- 103 NPCs with a day (89 walk), 53 of them ambient; 341 walks. At midnight 75 lie asleep in a bed, 4 at a bar,
  3 at work, 6 seated, 9 at a service desk (they never leave it).
- **Own beds.** 72 beds for 99 people housed: owners in their own house, staff in their office or guardhouse, the
  harbour's hands in the lodging house's bunks (#72, the landlady behind her counter by day). Temper sleeps in his
  forge; his journeyman (Corwin Ash) takes the forge from 17:30 to 04:30: at the anvil in the evening, at the
  workbench at night. Never both at the same post (check: 0 ticks together).
- **Findable quest NPCs.** A quest NPC asleep is woken by a click and walks (at most 24 blocks) to the first spot on
  its way to its desk where it can talk. Service desks stay manned day and night.
- **Evenings.** People go to the inn or a tavern, the nearest first, but each guest already there counts ten blocks
  farther (`VENUE_CROWD`): at 19:30 the market inn #58 has 15 guests, the tavern by the forge #29 three (it stood empty
  every evening before), the harbour tavern #66 four. They sit on the chairs or stand at the tables' corners.
- **Work places first.** people.py's cast (the landlady, the journeyman, ...) take their work places before the quest
  NPCs' beds, breaks and evenings are found, so a sleeper's spot never takes the cell behind a counter.

## 3. What the generator checks (`check.py`)

| rule | what |
|---|---|
| `life_posts` | every post a cell a body stands in (334 posts) |
| `life_walks` | every leg of every walk on the floor, a body's width clear (1691 legs) |
| `life_keepers` | ambient people 6+ blocks from every quest NPC's stage at the hours it stands there |
| `life_rooms` (new) | every post in a building (by its pieces, counters, beds, seats) lies in one of its rooms, never beyond its wall (131 posts). Found two mistakes this round: the journeyman's night post stood outside the forge's north wall, four sleepers of the lodging house lay down from the lane through the wall. |
| `stages`, `desk_room`, `bed_room` | every quest NPC talkable where it stands, sits or sleeps |

And in the Quests tests (`LifePlanTest.theBundledPlan`): every walk of the bundled plan, every cast skin bundled AND
listed in `LivingNpcSkins` (an unlisted skin is never signed: the NPC wears the leather outfit), slim arms agreeing.

## 4. Live (with the round's other parts)

- **Island blocks: only the chunks this round changed.** `delta.py <new out> <live out> [dest] [--skip=x1,z1,x2,z2]
  [--also=x,z]` cuts a stage of the chunks whose blocks or biomes differ from the live build (here 237 chunks in 4
  region files, 2.1 MB), minus every chunk touching `--skip` (the Foraging Isle's box x 496..1071, z -528..31 is never
  in it). `graft.py` grafts a delta stage like a full one but leaves the unstaged chunks of the box alone (no entity or
  POI files touched there). Rehearsed on a stand-in of the live world: 16 of 16 proofs (other chunks byte for byte,
  the cut box block for block, the Foraging Isle's 210 props, 6 ropes and 16 seats kept, rollback restores all).
- **decor.json and scenes.json** go into the island world's folder with the stage (graft.py swaps both, keeps the old
  ones for rollback).
- **Merchant chest:** the harbour merchant's chest moves with him (-6 65 -296 -> -8 65 -285): one row of the live
  `merchant-chest.yml` changes.

## 5. Not seen in a game yet

All of this was built, checked by `check.py`, by the Quests tests and by our renderer's pictures
(`/mnt/project-files/mainisland/life2/roster/`). Never on a server or in a client: the walks' timing, the sleepers on
their beds, a woken NPC's walk, the evening crowds.
