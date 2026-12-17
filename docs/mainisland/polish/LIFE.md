# Main island polish: the people's days (2026-12-17)

Robb's walk of the live main island: "es fühlt sich nie an, als wäre das wirklich DEREN spot", "paar blöcke bewegen,
mal kurz so ausschauen, als würde man was abbauen, oder sneaken, sind absolut 0 sonderbar", "sie sollen wirklich in ihr
leben. Eigene wirkliche kleine routinen. plätze und orte, sind passend belebt oder leer. kleine interaktive
ereignisse", "am harbour markt stände ... kein händler ?", "Tackle hat auch ein ganzes village, ohne das was passiert ?"

This file: what the island's NPCs now do over a Minecraft day, where the data comes from, how it goes live, and what
nobody has seen yet. Branch `claude/mainisle-polish-life`. **Nothing of this has been seen in a game.**

## What it does

**Own places.** Every NPC of the island has a *main post* that is its own: its stage (stall, desk, counter, bench,
workbench, boat, door). All but those who stay put by design have one to three more over the day: a second place of
work (the nearest net rack, anvil, hoist, fish table, coop within reach), a break on a bench or at the fountain, the
evening in the tavern (harbour) or the inn (capital), the night at home behind a real door. A few have duties: the
lamplighter walks the harbour lamps at dusk and dawn, the night watch walks Ledger's Court, the baker and the fishwife
are at their stalls before dawn. Miss Ledger, the clerks, the service desks and the counter keepers stay at their
counters all day and work there.

**Places fill and empty.** Six slots of the day (ticks, 0 = 06:00): dawn 22500-1000, morning 1000-6000, noon
6000-7200, afternoon 7200-11500, evening 11500-15500, night 15500-22500. Each NPC follows a day template (worker,
keeper, baker, crier, lamps, sweeper, busker, fisher, idler, innkeeper, tourist, homebody, watch, stay), so the quay
is busy at dawn, the market by day, the benches at noon, the tavern and the inn in the evening, and the streets empty
at night but for the lamplighter and the watch. Each NPC sets off up to 20 seconds after the slot begins (its own fixed
lateness), so a street never empties on one tick.

**Walks.** Every walk between two posts is computed by the generator on the built island's blocks (cell by cell: a
body's width clear, off every prop, through doors, at most one block up or down a step, pulled straight where the
straight line stays on that floor). The jar walks them at a calm pace (0.075 blocks a tick, about 1.5 blocks a
second) with eased turns, feet on the real floor (block collision shapes, slabs and stairs), doors opened in front and
closed behind (only the doors it opened). Only while a player is within `routine-range` (48 blocks; 96 since round
islelife); with nobody near, an NPC simply is where its day puts it, it never walks for nobody. At most
`routine-walkers` (8; 12 since round islelife) walk at once; the rest wait their turn (a quest NPC wanted by a player
never waits).

**Work that reads as work.** 33 works, each with its own gear in the hand (`life_props.py`, 30 models, codes
8970..8999) or a vanilla item where one fits, and our own sounds and sprites only (Vfx.own / Vfx.sprites, no vanilla
particles; silent where no own sound fits). Every NPC has two to four works fitting its trade; between works it pauses
a few seconds; with a player within 4 blocks it stops and turns to them. Examples:

| work | what you see |
|---|---|
| carry / sack | walks a crate or a sack between the post and a second point (a stack, a cart, a door), sets it down there, fetches it back later |
| haul_net / mend_net | hauls a net in hand over hand (a fish on the planks now and then) / knots a net |
| gut_fish | knife strokes over the table, wet drops flying |
| fish_line | casts, waits, a bite, one in three a fish into the basket |
| hammer / saw / sharpen | strikes with sparks / saws a plank / a blade on the grindstone |
| sweep | a few broom strokes, a step on, again |
| ledger / count / serve / arrange | writes, turns a page / counts coins into a purse / sets a mug down, takes a coin / rearranges wares |
| light_lamp | at dusk lights each harbour lamp with the pole (a flame), at dawn puts it out (smoke) |
| ring_bell / announce | rings a hand bell / reads from a scroll, the cry in a bubble |
| feed_hens | scatters seed; up to three hens nearby run to it |
| draw / drink / eat / chat / music | draws a bucket at the fountain / a mug / bread / turns to the nearest NPC and murmurs / lute tunes with notes |
| spyglass / polish / read / paint / chop / weigh / smoke_bees / forage | the trade's own |

Sneaking is gone for every NPC (LivingNpcLife no longer crouches anyone); its pickaxe "strikes" became a hammer.

**Findable quest NPCs.** A quest NPC goes back to its main post and stays there while a player within 96 blocks has
business with it: a quest it offers or waits on (READY, AVAILABLE, ACTIVE), the quest hint pointing at it, a TALK or
DELIVER objective for it in the tracked quest. (Until round islelife a clicked NPC away from a post with the talk
field's room walked back to its main post first; since then it talks where it stands, or a few steps aside where the
talk field has room: `docs/mainisland/life2/QUESTS.md`.) Ambient NPCs talk in bubbles (no talk field), so they need no
talk room.

**Hand-placed NPCs keep their place.** The plan is followed only by a quest NPC whose saved place (npcs.yml) is still
its plan's main post (within 2.5 blocks). One moved with `/questnpc` or an anchor is left alone and logged. A plan made
for another build of the island is not followed at all: ten of its blocks are checked first (7 must match).

## Who lives where

The whole table (every NPC, its day, its posts with coordinates and works, its walks) is generated:
`AetherionHub/tools/mainisle/out/config/life.md`. In short (62 NPCs, 36 of them with walks,
143 walks):

- **Anchor Harbour.** The dock hand, the crane hand and the quay porter carry crates and sacks between the quay and the
  stacks; the shipwright saws and hammers at his slip; the fish scaler and the fry cook at the fish tables; the
  harbourmaster at his desk and on the quay with the spyglass; the town crier rings and cries at the square and the
  wharf; the sweeper sweeps three stretches; the busker plays; the lamplighter walks five lamps at dusk and dawn; the
  fishwife at the fish stall from before dawn. In the evening most of them are in the tavern.
- **Gullrest (Tackle's hamlet).** Tackle mends nets at his shed and hauls them at the boat at dawn; the net mender,
  the fish gutter and the angler (ambient) work the jetty and the racks, eat by the huts at noon and are home by
  evening.
- **Lullvane, the capital.** Ledger's Court: the clerks, the service desks and Miss Ledger stay at their counters; the
  bench philosopher, the chess hustler and the bookie keep their spots, take a bite at noon and go to the inn in the
  evening; the water carrier draws at the fountain; the night watch walks the court at night. The Anchor Market: six
  stall keepers (bread, cloth, spice, pots, herbs, candles) behind their stalls from morning, a porter between the
  stalls and the cellars; nearby the painter at the easel and the tourist between the cross and the sights.
- **Clucksworth.** The hen keeper feeds the hens at the coop and the trough; the farmer and the pet scout are about
  their yards until evening.
- **The rest** (Eastwood, Southridge, the mine, the hermit, the forager, the beekeeper, the lighthouse): at their own
  places, working, mostly staying put.

### The ambient cast

15 new NPCs without a quest, each with a name, a title badge, a skin of its own trade (16 painted skins,
`docs/npc/skins/paint_skins.py`, `life_*`; the smokehouse hand's waits for a smokehouse), three lines in English and German (a click: the next line in a bubble), a
voice, a hand item and a day:

| id | name | trade | skin | where, what |
|---|---|---|---|---|
| court_watch | Warden Brisk | Night Watch | life_watch | Ledger's Court: rounds of the court from dusk to dawn (three posts), home in the morning |
| court_water | Jory Well | Water Carrier | life_carrier | Ledger's Court: draws at the fountain, evening at the inn |
| gull_angler | Sal Brine | Angler | life_fisher | Gullrest: fishes off the shore |
| gull_gutter | Rook Haddock | Fish Gutter | life_gutter | Gullrest: guts fish at the racks |
| gull_netmender | Pell Knotley | Net Mender | life_netmender | Gullrest: mends and hauls nets |
| market_porter | Big Ned | Porter | life_porter | Anchor Market: sacks between the stalls and the cellars |
| quay_porter | Corra Hale | Porter | life_docker | Anchor Harbour: sacks and crates on the quay, evening in the tavern |
| stall_bread | Tam Loaf | Baker | life_baker | Anchor Market: bread stall from before dawn |
| stall_candles | Lumi Wax | Chandler | life_chandler | Anchor Market: candle stall |
| stall_cloth | Ida Bolt | Clothier | life_clothier | Anchor Market: cloth stall |
| stall_fish | Bess Gurnard | Fishwife | life_fishwife | Anchor Harbour: fish stall from before dawn (catch_in) |
| stall_herbs | Old Yarrow | Herb Seller | life_herbalist | Anchor Market: herb stall |
| stall_pots | Mab Kiln | Potter | life_potter | Anchor Market: pottery stall |
| stall_produce | Nell Parsley | Greengrocer | life_grocer | Anchor Harbour: produce stall; no way out from behind the counter, so stays there |
| stall_spice | Amon Pepper | Spice Seller | life_spicer | Anchor Market: spice stall |

They come from the built island: a `stage` note whose name is no live NPC id (`stall_fish`, `gull_netmender`, ...), a
stall nobody keeps, the work places of Gullrest and the capital nobody works at. Their trade is read from the name
(`stall_<trade>`, `gull_<job>`, `quay_porter`, `court_watch` ...). They are not saved in npcs.yml: the jar places them
from the plan at each start and removes them at each stop.

## Events

Five, short, optional, rare enough to stay special, each with a clean end and no chat (bubbles and our notes):

| id | who, where, when | what happens | end, reward |
|---|---|---|---|
| dropped_crate | the dock hand at the quay, morning and afternoon, about every 5 minutes while a player is within 16 blocks | a crate slips off his shoulder and falls: "Blast! Would you give me a hand with that?" | a player who clicks the crate lifts it: thanks, 6 coins; nobody in 30 s: "Fine. I'll manage on my own." |
| runaway_hen | the hen keeper's coop, Clucksworth, by day, about every 6 minutes with a player within 16 blocks | a hen gets out and runs between four spots of the yard (a real hen, ours, silent but for our own panic cluck, removed at the end) | a player who clicks it brings it back: 8 coins; nobody: it wanders home |
| catch_in | the fishwife's stall, at first light, once a Minecraft day, a player within 24 blocks | a horn from the boats, "The catch is in! Fresh from the boats!", people come and stand round | a player who comes within 8 blocks gets a cooked cod, once a Minecraft day |
| street_song | the busker at the harbour, noon and afternoon, about every 3 minutes with a player within 16 blocks | a 20-note tune, up to three NPCs come and stand round, heads turn | who listened to the end and claps (clicks him) gets a share of the hat (4 coins) and an encore |
| crier_news | the town crier, morning and afternoon, about every 4 minutes with a player within 24 blocks | three rings of the bell, then the island's real news: who came ashore today (the newest first join), how many are about, the weather, the hour | ends with the bell |

Coins at most every 20 minutes per event and player. The crowd walks only straight lines that the floor allows (a
body's width, no props in the way), at most 14 blocks.

## Data: `quests-life.json`

Written by `AetherionHub/tools/mainisle/life.py` (called by `places.py` after the rounds) into `out/config/`, the out dir
(for check.py) and `AetherionQuests/src/main/resources/life/` (the jar's bundled copy). A file of that name in
`plugins/AetherionQuests/` wins over the bundled one.

One line: `{version, world, note, slots:[[name,from,to]], acts:{act:text}, hands:{act:"prop:x"|"item:X"|"own"|null},
props:{name:cmd}, proof:[[x,y,z,block]], npcs:{id:{trade, day, stay, ambient?, posts:{key:{at:[x,y,z], yaw, kind, acts,
talk, inside?, aux?:{at,yaw,way}, lamp?, by?}}, hours:[[from,to,[post keys]]], walks:{"a>b":{way:[[x,y,z]], doors:
[[x,y,z]], cells}}}}, cast:{id:{name, title, skin, hand, trade, icon, colour, voice, slim, lines:{en,de}, from}},
events:[{id, actor, post, hours:[from,to], at, every, reward, gift?, run?, crowd?, tables?, note}]}`.

Points are `[x, y, z]` with x and z the cell's middle and y where the feet stand; yaw 0 south, 90 west, 180 north, -90
east. A walk `a>b` is walked back the other way too. `hours` lists the posts of each slot; several posts in one slot are
walked in turn (lamps once through, the watch and the sweeper round and round).

**Check.** check.py's rule `life`: every post a cell a body stands in (floor, two of air, off the props), every leg of
every walk on the floor with a body's width clear, the ambient keepers 6+ blocks from every quest NPC's stage (their
talk room). `LifePlanTest` reads the bundled plan: whole days, walkable hours, events whose NPC is at its post in their
hours, the cast's skins bundled.

**After a re-layout:** run a full build and `places.py` on it (it rewrites the json everywhere); rebuild the
AetherionQuests jar. No code change.

## Code

- Generator: `AetherionHub/tools/mainisle/life.py` (new), `places.py` (calls it), `check.py` (rule `life`);
  `AetherionItems/tools/life_props.py` (new, 30 models 8970..8999, wired into `gen_world_props.py`).
- AetherionQuests, package `npc`: `LifePlan` (the json, pure data, tested), `LifeDirector` (the days, the walks, doors,
  findability, the talk step-back), `LifeWork` (the 33 works), `LifeCast` (the ambient cast: registry, profile,
  skins, voices, lines), `LifeEvents` (the five events). Hooks: `LivingNpcLife` leaves an NPC to the director while it
  owns it (and never crouches anyone again), `LivingNpcInteractListener` asks `LifeDirector.beforeTalk` first,
  `LivingNpcProfile.registerAmbient`, `LivingNpcSkins` aliases (skins shared by id), `NpcPresence.voiceAlias`,
  `AetherionQuests` starts and stops it, `/questnpc life` shows the status.
- AetherionItems: `LandAnimals.KEEPERS` lists `aetherionquests:life_hen` (the runaway hen).
- Skins: 16 new `skins/cast/life_*.png` (painted by `docs/npc/skins/paint_skins.py`).

## Config (`npc-life` in AetherionQuests' config.yml, all read with defaults in code)

| key | default | |
|---|---|---|
| `routines` | true | the kill switch: off, everyone stands where npcs.yml has them, as before |
| `routine-pace` | 1.0 | walking and work tempo, 0.5 calmer .. 2.0 busier |
| `routine-range` | 48 (96 since round islelife) | NPCs work and walk only with a player this close (16..96; 16..128 since) |
| `routine-walkers` | 8 (12 since round islelife) | at most this many walk between posts at once (1..32) |
| `ambient-cast` | true | the keepers and workers without a quest |
| `events` | true | the five events |

## Live steps

1. Merge, then from the clean clone of `main`: the plan must be generated from the **final integrated** island build:
   full build, `places.py` on it (writes `out/config/quests-life.json` and the bundled copy), check.py "0 red", commit.
2. AetherionQuests jar (bundled plan, 16 skins, the classes) and AetherionItems jar (the hen's keeper tag) to every
   backend that loads them; one jar per plugin per server; restart them. The island's NPCs live on mmo-r (and
   mmo-m's copy). If mmo-r's `plugins/AetherionItems/config.yml` lists `land-animals.keepers` itself, patch
   `aetherionquests:life_hen` into that list (the default in code has it).
3. Resource pack: the 30 `life_props` models (`world_props.json`, `gui_icons.json`, models under
   `models/item/world/`) are in the repo's pack; build the served pack with `build_served_pack.py` from the live zip
   and swap it as usual. Without it the gear shows as a turtle scute.
4. No YAML has to change. Patch keys only to change the defaults.
5. Look: `/questnpc life` (how many follow the plan, walking, working, who was left alone because placed by hand). The
   console logs one line at start ("NPC days: ...").

## Pictures

In the project files, `mainisland/polish/life/`: renders of this branch's build (blocks by the caster, props by
`propview.py`, each NPC as a flat stand-in in its skin at the post its day puts it at that hour; walks drawn on the
floor). Not the game.

- `life_01_market_morning.jpg`: the Anchor Market at 08:00, six keepers behind their stalls, three walks drawn.
- `life_02_market_close.jpg`: two keepers behind their counters.
- `life_03_market_night.jpg`: the same market at 23:00: empty but for the two service desks that stay.
- `life_04_harbour_morning.jpg`: the harbour square at 08:00 with the walks of the dock hand, the crane hand, the
  quay porter and the sweeper.
- `life_05_harbour_evening.jpg`: the square at 19:00: emptied into the tavern.
- `life_06_gullrest_morning.jpg`: Gullrest at 09:00: Tackle, the angler and the net mender at work, their walks home.
- `life_07_life_props.jpg`: the 30 work props (prop_preview.py). `life_08_life_skins.jpg`: the 16 skins.

## Only built, never seen in a game

All of it: the walks (pace, eased turns, feet on slabs and stairs, doors), every work's hand pose and prop transform
(a prop in a FancyNpcs hand is a held item: its size and angle in the hand are a guess until seen), the set-down crates
and sacks, the hens running to seed, the events (falling crate, the hen's run, the crowd, the song, the news), the
step-back for a talk, the 16 skins in game (signed on first start like every cast skin), the props' look in the pack.
The generator side is checked on the blocks (check.py rule, picture renders); the Java side by unit tests of the plan
and the bundled data only.

## Decisions taken (in the direction of Robb's words)

- Our own sounds only; works with no fitting own sound are silent (sweep, saw, eat, drink). Doors use the vanilla door
  sounds (it is the door's own sound).
- Ambient NPCs speak in bubbles on a click (three lines, cycling), no talk field: they need no talk room and can stand
  close to the stalls.
- The night watch and the water carrier are added to Ledger's Court so the grand square is not empty at night and in
  the morning; the hen of the runaway event is a real chicken, never saved, removed at the end, stamped as a keeper's
  animal (`aetherionquests:life_hen`) so AetherionItems' LandAnimals (only our animals on the main world) lets it be.
- Rewards are small (4-8 coins, a cooked cod) and rate-limited; nothing is in chat.
- Quest NPCs moved by hand are never pulled back to the plan.
- A walk is computed, never improvised: an NPC without a computed walk to a post only moves there while nobody
  within 24 blocks of either end could see it.

## Notes for the districts (what life.py reads, what would help)

- Keepers come from `stage` notes named `stall_<trade>` (trades: fish, produce, bread, cloth, spice, pots, herbs,
  candles), `gull_<job>` (netmender, gutter, angler, smoker), `quay_porter`, `market_porter`, `court_watch`,
  `court_water`. The harbour helper's `stall_fish`, `stall_produce`/`stall_bread`, `gull_netmender` and the lead's
  capital `stall_<trade>` notes become keepers by their name; where no note exists, life.py finds the cell behind an
  unkept stall itself.
- Buildings with `kit.Building.role` tavern / inn / home are used for evenings and nights where present.
- Would help: a `stage` note behind every market stall that should have a keeper (today the produce stall at the
  harbour square has no way out from behind its counter: its keeper stays there day and night); a `bench` or
  `seat` note where the harbour workers should eat at noon; a `smokehouse` stage for a smokehouse hand.

## Left / for Robb

- See it in a game and tune: pace, how often works change, the prop transforms in hand.
- The notice board stays as it is (contracts later, as Robb said).
- More events (a cart stuck at a gate) once the five are seen.
