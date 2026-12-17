# Dungeon overhaul: progress log

Branch `claude/dungeons`. Nothing of this is live. Newest entry first. The plan: `DESIGN.md`.

## How to run the generator (cloud)

```
export MC_CLIENT_JAR=<a 1.21.1 client assets jar>        # blockstates, models, textures
export DUNGEON_CAST=<compiled AetherionTutorial/tools/isle/cast.c>   # gcc -O2 -o cast cast.c -lm
cd AetherionDungeons/tools/dungeon
python3 check.py floor1 [room ids]                       # every rule a room must keep; must end "0 failed"
python3 check.py hub
python3 run.py floor1 <seed> [out dir]                   # plan a whole run; with a folder: map, walk, seam views
python3 export.py floor1                                 # check, then write structures/floor1 (nbt, props, pool.yml)
python3 export.py hub                                    # the same for structures/hub
python3 views.py nbt <file.nbt> <out.png>                # any template, old ones too
```

- **check.py** tests a built room: closed hull, door mouths, every pad and mark reachable on foot and no place one
  cannot leave, pad counts per class, light on pads and on the walkable floor, the block audit (no vanilla lamps,
  containers, beds, fire), props (budget per class, a real model, not inside stone, a light block for every lamp).
- **run.py** follows the planner's rules: lobby, spine, Warden, boss, exit, branches on spare doors; a room with a
  `shrine` mark only as a branch and once at most; a room that names `enter` is entered by that door only. It
  prints the run and what it costs (props, placed blocks).
- **export.py** refuses to write when a room fails its check. The two folders it writes are generated: never edit
  them by hand. It gives every prop its view range (`core.view_range`) and thins a floor's repeated props where
  the floor module names them (`THIN`, so far Floor 1 only; `core.Room.thin`).

Props: `python3 AetherionItems/tools/gen_world_props.py` (family `dungeon_props.py`, codes from 9000). Each run
rewrites 23 older textures byte-different but pixel-same: `git checkout -- AetherionItems/resourcepack/assets/
aetherion/textures/item/world/` before a commit, then add only the `dgn_*` files.

## 2026-12-17 afternoon: Robb's second run, the way down and the frame rate (Opus)

Robb's second run (after the first polish went live): "die Performance ist allein schon am ersten Floor extrem
gering ... wenn jetzt irgendwie der gleiche Prop 10-mal drin ist ..., dass wir den halt ein paar Mal rausnehmen"; and
on the way to Floor 1 the arrows went away when he spoke to the Scribe and the smith on the way: "wenn man einen Run
starten möchte, dann kann das Tor auch gerne aufbleiben ... dass das jeweilige Tor nur für den Spieler aufgeht, wenn
er auch wirklich den jeweiligen Dungeon Floor angenommen hat". Built on branch `claude/deep-way-and-props`:

- **Why the arrows went.** The run behind an opened door had nobody in it yet, and an empty run goes down after ten
  seconds (`Run.tick`, 200 ticks); the door's wait (12 s) ended with it, the gate dropped and the arrows ran out,
  without a word. Now the Undercroft holds the run while its door stands open (`Run.hold`).
- **The door stays open** until the party walks through, leaves the Undercroft, or nobody of them walked through for
  `hub.door-hold-seconds` (300); then it falls shut with one line and a run nobody entered is freed at once
  (`RunManager.release`). Nobody is pulled down any more without walking up to the door (before, after 12 s the
  whole party was taken down from wherever it stood). Asking the Keeper again shows the way again; choosing another
  floor first closes the open door.
- **It opens for that party alone** (`hub/HubDoor`): the gate everybody sees stays shut and barriers across its
  mouth make it solid; the party sees a gate of its own that rises for them (per-player displays, as the Chest
  Sight twin). A member goes down 3 blocks before the barriers (the door's reach). The door plate says "Open for
  you · Walk through".
- **The arrows stay**: they lead to the front of the open door for as long as it may stand open and come back when
  a member turns away from it; when the door falls shut they end (Core `TalkAccess.unguide`, Quests
  `HintTrail.unpin`).
- **The frame rate.** Measured (`PropLoadTest`: 200 planned runs per floor, from the middle of every room and
  corridor, the props within their own view range): every prop had the plugin's default view 1.5 (96 blocks) and the
  game draws entities through stone, so a Floor 1 run drew about 400 props at once wherever one stood (653 at the
  worst spot). Now every prop gets its own range at export (its room's farthest corner plus 6 blocks; furniture
  three quarters of that, small things half; 32 to 96 blocks), and Floor 1 thins its repeated props: where a room
  holds a lamp, candle or piece of clutter more than six times, no two copies stand nearer than 6 to 8 blocks
  (lamps keep their light where they stood). Floor 1: 1,232 -> 1,040 props in the pool, 582 -> 497 per run, drawn
  at once 396 -> 109 on average and 653 -> 201 at the worst spot. Floors 2 and 3 got the ranges only (413 -> 158 and
  414 -> 159 on average). Code-set props (gates, shut doors, caskets) 1.5 -> 1.0.
- **Not merged into bigger models:** only 89 of the 1,040 props stand within a block of another, in many different
  pairs, and every prop is already one thing with what lies on it; a merge would win little for a pack change.

Tests: Core 101, Quests 11, Dungeons 41 green (new: `HubDoorTest`, `PropLoadTest`).

**Live 2026-12-17 14:58 to 15:04 CET** (Robb's typed go 14:51 CET; PR #477, main `010b417c`, round `deepway`:
all 17 jars, no pack and no config change, `hub.door-hold-seconds` 300 from the jar; all seven backends OK, no
rollback). Not seen in a client yet.

## 2026-12-17 midday: Robb's first run, the first polish (Opus)

Robb played Floor 1 live ("HOOOLY SHIT das is next level") and named what was missing. Built on branch
`claude/deep-polish`:

- **"hier erklärt niemand irgendwas, es gibt nur stille menüs".** The Keeper, the Scribe and the smith talk before
  their menus open (`ui/Desk`: the Quests bubble, the menu behind a gold chip, a newcomer's questions as chips, an
  answer of one or two lines, the NPC's plate away while the bubble is up). The words: `hub/HubTalk`. The Keeper
  welcomes a newcomer once (three lines); the Gate Warden tells a newcomer how a run goes before "Ready?" (two
  lines) and calls them over with the gold "!". Both are kept in the player's record (`deep_runs`: `heard`).
  Without a bubble (Quests off, classic talk) the menus open as before; never chat.
- **"keinerlei weg weiser".** A newcomer's arrival card says to follow the arrows; ground arrows (Quests
  `guideTo`) and the compass mark lead to the Keeper until he was heard, and to the open floor door once he opened
  it. The NPC plates say what each one is for; an open floor's door says the Keeper opens it.
- **"oben rechts, die anzeige. wirkt etwas wirr".** The run was four HUD cards (goal, party, clock, map) and the HUD
  draws three, so the map never showed. Now ONE mission card (`RunHud`): the thing to do now with an arrow and
  metres to it (the HUD puts them in the header), the clock against par under it (in the lobby: who is ready and the
  countdown). The compass mark points where the arrow does: the Warden, the fighting room, the next open room (the
  spine first), after the boss the player's own Reliquary, then the stair (`Run.next`).
- **Party members with their health under the status tile** (Items `PartyPlate`, any world): heart, name, bar per
  mate on this server; a shade is grey (Core `PartyFrames`).
- **"die map oben rechts ... wenn die funktioniert".** The floor turns in the compass: Core `HudMap` (a plugin hands
  boxes and paints), Items lays them out of plain squares (`MiniMap.plan`, font `aetherion:map` slot 63, 10 paints x
  8 sizes, `gen_minimap.py --font`), Dungeons `run/hud/RunMap` paints rooms by stage (dark, open, fighting, done,
  Warden, arena, way out) and passages lit once open, 3 blocks a pixel.
- **Chests: no marking ("wir haben ja den skill dafür").** The skill's glow was only words on the node: now a casket
  that still holds something for a player glows for them through walls within Chest Sight's reach (12/24/48 blocks,
  `Caskets.sight`, a glowing twin shown only to them). The rank-3 secret marks used `secret-sight-value: 3.0`, which
  every rank passed (the node's value is its reach): now 48.
- Not touched: the restart in his run was another round going live.

Tests: Core 101, Items 175, Dungeons 37 green (new: `MiniMapPlanTest`, `WayArrowTest`, the `heard` record, the
bench walks the compass plan). HUD pictures from the real painter: `hud_preview.py`.

**Live 2026-12-17 13:06 to 13:13 CET** (Robb's typed go 12:39 CET; PR #475, main `0e65232b`, round `deeppolish`:
all 17 jars, the served pack `91b62f31` with the swatch glyphs, `map.secret-sight-value` 3.0 -> 48.0 patched in the
live `config.yml` on mmo-d and mmo-r; all seven backends OK, no rollback). Not seen in a client yet.

## 2026-12-17 night: the test pass (Opus)

Everything that can be tested without a server or a client, after Floor 3 was done:

- **Tests:** `mvn -B -o test` over the whole reactor: 379 tests in 17 modules, none failed.
- **Rooms:** `check.py` on `floor1`, `floor2`, `floor3` and `hub`: 68 rooms and the Undercroft pass every check
  (hull, doors, walk, pads, light, blocks, props).
- **Pools:** `export.py` for all three floors and the hub reproduces every committed file byte for byte.
- **Planner:** 40 seeds per floor through `run.py`'s planner and world builder, none fails. Props per run: Floor 1
  529-649, Floor 2 663-819, Floor 3 955-1,105 (DESIGN's "a run about 900" is passed on Floor 3: its runs have 13
  rooms; every room stays inside its class budget, and one room with its corridors is what is in sight). Placed
  blocks per run 33k-44k, 59k-72k, 117k-139k. The Java tests plan and play 1,000 runs per floor besides.
- **Pack:** all 3,798 rows of `gui_icons.json` have their model and every texture it names, no code is used twice,
  the block 10500-10599 holds only the Deep; the 220 prop codes the pools use are all registered; the bar plates'
  font provider has E979-E97E. Every Deep weapon shows its own model (`DungeonLadderTest`).
- **Sounds:** every sound id in the three boss scripts and in `config.yml` `sounds` is in `sounds_lullvane.json`.
- **Arena acts:** the Throne's ring 1 clears 8,193 blocks in 13 waves, ring 2 5,057: no tick spike to fear.
- **Texts, fixed in this pass:** the 42 room titles of Floors 2 and 3 had no German (the room caption was English
  for everybody); Floor 2 was "Frostbound" on the hub and the ledger but "The Frozen Garrison" on the gear: it is
  the Frozen Garrison now (German "Die Frostgarnison"; the boss stays the Frostbound); German "Ebene" for floor in
  both plugins; the bosses' cards and notes name them in German for German clients; the bestiary knows the Deep's
  eighteen monsters.
- **Public repo:** the jar's `config.yml` held a server path in `remote-transfer.shared-dir` since before this
  work; it is blank now (blank = the plugin's own folder), the live value comes from the old file (`OPUS.md`
  section 3). The backend names in `target-server` and `return-server` stay, they are the code's defaults too.
- **Not testable here:** anything on a server or in a client (no Paper server runs in the cloud). That is the first
  walk's job (`OPUS.md` section 5).

## 2026-12-16 night: Floor 3, the Throne of Ashes (Opus)

**Floor 3 is built as code and art and opens like Floors 1 and 2** (its pool is in the jar). Nothing was seen in a
client.

- **Rooms** (`f3_small.py`, `f3_medium.py`, `f3_large.py` on `f3_kit.py`): the Ash Stair (lobby), the Robing Room,
  the Chapel of the Crown (the shrine: the oaths are sworn before the empty rest), the Rolls Office, the Great
  Kitchen, the Petitioners' Wait, the Tally Hall, the Gallery of Kings (medium), the Outer Court, the Long Dance,
  the Burnt Library, the Banquet, the Council Chamber (large), the Hall of Audience and the Broken Processional
  (huge), the Herald's Court (the Warden's), the Crown Vault (exit, five Reliquaries, the stair out of the Deep),
  the Throne of Ashes (the arena, 97 across) and four corridors of 11. A room may have an **abyss** now: its
  template's lowest row open to the run world's void (`core.Room.abyss`, `check.py` allows it only there); whoever
  falls is set back at the door he came in by, a monster set back onto a pad takes no fall.
- **Pool:** `structures/floor3/` (22 templates, 1,338 props), the planner's table `run.FLOORS[3]` (six spine rooms,
  three branches); tests read the pool, plan it and play 1,000 runs of it.
- **Bodies:** the Ash Courtier, the Cinderling, the Ember Acolyte, the Cinder Guard, the Herald's Page, the Cinder
  Herald (the Warden), the cinder the Rain drops and the Ashen Sovereign, 7.5 blocks (`dungeon_f3.py`, codes
  12299-12396). Sheet: `BODIES_F3.md`.
- **The Ashen Sovereign's fight:** `BossEngine instance/deep/SovereignScript` (a `BossScript` on `DeepArena`), id
  `dungeon_sovereign` (Aetherion stays with the Exile). He sits on the throne with his head bowed until somebody
  comes up the hall, lifts his head, pushes himself up on the throne's arms, the throne falls to cinders behind
  him (`throne_fall`) and he comes down the dais a tier at a time. The court (100-66 %): Greatsword Arcs (a
  forehand and a backhand, parry both), Decree (a seal over everybody, the circle follows them, then a pillar of
  embers), Ember Lances (lines across the platform from its edges), Cinder Rain (shadows, then cinders out of the
  dark), Ash Ring (a ring of fire closing on him with a gap). At 66 % he drives the sword into the platform and the
  outer ring of the hall breaks away into the void (`ring` 1: 91 across becomes 65); at 33 % the inner ring (`ring`
  2: 41 and the two causeways), then the ash bursts off him and he burns down to his ember core: no sword, faster,
  Ember Claws, more of everything. Whoever falls into the void is set back on the nearest whole floor for 12 % of
  the health bar. The end: down on one knee, the head bowed until the crown falls; it lands on its side and rolls
  toward the nearest of them, never over the edge; the ember goes out and the ash kneels where he knelt; the vault's
  gate opens. 32,000 health (`BossCurve` tier 4, +67 % per further player), blows by gear (`BossDamage` reference
  210: three kill in Combat III, rung 2 lives through three). Bar plate `BarChrome.Plate.SOVEREIGN` (E97D/E97E: the
  crown on its cushion, the greatsword, ash heaps). `dungeon_sovereign.yml` is file-version 2.
- **His moves:** nine clips of his own in `BodyMoves.sovereign()` (enthroned, arise, decree, arcs, summon, plant,
  kindle, crownfall), solved against his rig with `posekit.py` (`sovereign_moves.py` prints them): on the throne
  his fists are on its arms and his feet on the top tier; `BodyMovesTest` holds the greatsword where his blows land.
- **Arena acts** `throne_fall` and `ring` (AetherionDungeons `run/arena`, numbers in `floors.yml` `arena:`), the
  contract in `CONTRACTS.md` section 5; sounds to record in `SOUNDS.md` section 1c (24 `boss.sovereign.*` ids)
  and two arena events.
- **Rung 3 weapons** as models (`deep_weapons.py`, codes 10562/10565/10568/10571/10574): Throneguard's Brazier
  Maul (a throne-room brazier still burning, its grate glowing, the court's sun on the strike face), Cinder Knife's
  Smoke Bow (charcoal limbs glowing in their cracks, a rag of smoke at the grip), Ash Marshal's Court Blade (the
  sun for a guard, the fuller banked like a coal), Almoner's Thurible (the thurible hung in the court's sun, the
  alms ribbon with a coin), Pyre Augur's Firebrand (a brand from the Sovereign's pyre, still burning). Every code of
  the Deep shows its own model now (`ALIASES` is empty; `DungeonLadderTest` holds it). Floor 3's signature stays the
  **Ashen Katana** (Blossom Blade, its own model and stats, locked by Robb's call): 86 Damage counted in full
  against the plain rung 3 sword's 81 (by the ladder's signature rule it would be 93), with crit 15 % / +105 % and
  its ability.

## 2026-12-16 late evening: Floor 2, the Frostbound (Opus, from where Fable stopped)

**Floor 2 is complete as code and art and opens like Floor 1** (its pool is in the jar). Nothing was seen in a
client. Fable's quota ran out after the first rooms; Opus finished the floor in the same thread, alone.

- **Rooms** (`f2_small.py`, `f2_medium.py`, `f2_large.py` on `f2_kit.py`): Frozen Gate (lobby), Armoury, Horn
  Tower, Cold Store, Postern (the shrine), Watch Post (small), Barracks, Drill Yard, Kitchens, Wall Walk, Chain
  Gallery (medium), Ice Bridge, Muster Hall, Frozen Falls (large), Windlass (huge), Marshal's Hall (the Warden's),
  Treasury (exit, five Reliquaries), the Anchor Chamber (the arena, 71 across) and four corridors. Every room
  passes `check.py`, which now also refuses a prop standing on a seam.
- **Pool:** `structures/floor2/` (22 templates, 1,217 props), the planner's table `run.FLOORS[2]`; tests read the
  pool, plan it and play 1,000 runs of it.
- **The Frostbound's fight:** `BossEngine instance/deep/FrostboundScript` (a `BossScript` on `DeepArena`): he
  wakes in a tomb of ice, Glaive Sweep (a forehand from his right to his left), Icefall (shadows first), Frost
  Breath and its walls, Stomp and its cracks, the Leap; at 60 % the thaw (the rime flies off), at 30 % the lake
  breaks into floes; the end on one knee. 14,000 health (`BossCurve`, tier 3, +67 % per further player), blows by
  gear (`BossDamage` reference 120). His own bar plate (`BarChrome.Plate.FROSTBOUND`, E97B/E97C). The old snowman
  code is gone; `dungeon_frostbound.yml` is file-version 2.
- **Arena acts** `tomb_break`, `floe_break`, `floe_mend` (AetherionDungeons `run/arena`, numbers in `floors.yml`
  `arena:`); the contract is `CONTRACTS.md` section 5. Sounds to record: `SOUNDS.md` section 1b (22
  `boss.frostbound.*` ids; stand-ins from the library until then).
- **Bodies:** six monsters, the Frostbound and the icicle they throw (`dungeon_f2.py`, codes 12204-12298); long
  weapons and the mantle split into parts a model can hold. Sheet: `BODIES_F2.md`.
- **His moves:** eight clips of his own in `BodyMoves.frostbound()`, solved against his rig (`posekit.py`,
  `frostbound_moves.py` prints them) so the glaive is where his blows land; `BodyMovesTest` holds it there and
  checks that every move the Sentinel's and the Frostbound's scripts call exists.
- **Rung 2 weapons** as models: Gatewatch's Portcullis Maul, Whiteout Icicle Bow, Winter Lancer's Sabre,
  Hearthkeeper's Brazier, Rimeseer's Icicle Wand, and the Frostbound Glaive (codes 10561, 10564, 10567, 10570,
  10573, 10576). Only rung 3 still borrows rung 1 (`deep_weapons.ALIASES`).
- **Fixed on the way:** a thrown hook or icicle is shown at last (`MoveKit.shot`: the Chainlasher's hook of
  Floor 1 was asked of the wrong body and never appeared).
- **Settled:** snow layers do not melt beside lamps in a run world (`RunWorlds` sets random ticks to 0); the ice
  patches are slippery on purpose (the lake, frozen floors): the first walk decides whether to keep them.
- Pictures: `/mnt/project-files/dungeons/status/20_f2_*` (rooms, Fable), `21_f2_weapons.jpg`,
  `22_f2_frostbound_moves.jpg`, `23_f2_anchor_chamber*.jpg`, `23_f2_rooms.jpg`, `24_f2_bodies_lineup.jpg`,
  `25_f2_frostbound_bar.jpg`.

## 2026-12-16 night: Floor 1's art (boss bar, weapons, item pictures)

**The Deep's items have a code block of their own: 10500 to 10599**, on every material they use, and nothing else
uses it (`DungeonCalling.MODEL_BASE`). The old numbers (27xx to 29xx, taken over from the old tiers) lay between
live codes of other sets: the pack's override merge (`merge_gui_overrides.py`) cannot place a code below a live
one, and without a row of its own a piece shows the picture of whatever stands below it on its material (a Bulwark
helmet would have worn the icon of code 2501). Now every row comes from `gui_icons.json` and
`build_served_pack.py` merges them like any other; no hand step in the live pack.

| what | codes | where it is drawn |
|---|---|---|
| armour, 5 callings x 3 rungs x 4 pieces | 10500 + calling x 12 + (rung - 1) x 4 + piece | `AetherionItems/tools/gen_deep_items.py` (16x16, the armour art's language) |
| weapons, 5 kinds x 3 rungs | 10560 + kind x 3 + (rung - 1) | `BossEngine/tools/bossforge/deep_weapons.py` (models in the hand) |
| the Sentinel's Key, Frostbound Glaive, (Ashen Katana) | 10575, 10576, (10577) | same |
| sigils, Tally, Core shards 1 to 3 | 10580 to 10584, 10585, 10586 to 10588 | `gen_deep_items.py` |

- **Weapons drawn:** rung 1 (Turnkey's Cell Maul, Escapist's Shortbow, Riot Warden's Breaker, Chaplain's Censer,
  Whisperer's Rod) and the Sentinel's Key. Rung 2, rung 3 and the Glaive are rows that point at rung 1 of their
  kind (`deep_weapons.ALIASES`) until their floors are built. (Rung 2, the Glaive and rung 3 drawn since: entries
  above.)
- **Armour drawn:** all 60 icons; a calling has its cut, a rung its matter (prison iron, rime, ash and ember).
  Leather pieces carry their picture on the second layer (the game dyes a leather item's first).
- **Worn armour** is still the vanilla armour of the piece's material with the trim `DeepGear.trimFor` gives it.
  Worn textures of their own would be trims (`gen_armor_trims.py`, needs the served pack and the data pack): not
  done, a pack step for later.
- **The Sentinel's bar plate:** `BarChrome.Plate.SENTINEL`, glyphs E979/E97A on `plates_deep.png` (E979 to E97E are
  kept for the three floor bosses), a barred window with tallow light behind it; red from Lockdown on.
- A test holds the pack to the code: `DungeonLadderTest.thePackHasAPictureForEveryPieceOfTheDeep`.
- Pictures: `/mnt/project-files/dungeons/status/14_f1_sentinel_bar.jpg`, `15_f1_weapons.jpg`,
  `16_deep_item_pictures.jpg`.

## 2026-12-16 evening: the plugins, the bodies and the Sentinel

State of the branch after this entry (all pushed, nothing live, nothing ever run on a server):

| Part | Where | State |
|---|---|---|
| Run engine | `AetherionDungeons` (`run/`, `hub/`, `data/`, `ui/`; `config.yml`, `floors.yml`, `loot.yml`) | written new, old instances removed; 29 tests green |
| Gear, callings, bench | `AetherionItems/.../items/dungeon/` (`DungeonLadder`, `Callings`, `DeepStation`, ...) | written new, old gear removed; ladder and tooltip tests green |
| Contract | `AetherionCore` `DeepAccess`, `DungeonAccess` | arena marks and acts, callings, Tallies, shards |
| Monster bodies | bossforge `dungeon_f1.py`, `BODIES.md` | six monsters, the Sentinel, hook and chain; the run dresses monsters by `mob_<id>` |
| The Sentinel | `BossEngine/.../instance/deep/SentinelScript.java`, `bosses/dungeon_sentinel.yml` | the whole fight as a scripted boss; clips `chainsweep`, `rollcall`, `dooropen`; arena acts `bars_up`, `bars_down`, `roll_call`; prop `dgn_lock_bars` |
| Numbers | `BossCurve` (6,000, tier 2, strength 40), `BossDamage` (60), `DeepArena.PARTY_HEALTH` 0.67 | ladder report: Sentinel 3:27 alone / 2:36 for four against 4:00 / 3:00 |
| Sounds | `SOUNDS.md` | 78 ids to record, each with its stand-in from today's pack |
| Floors 2 and 3 | `floor2.py`, `floor3.py`, kits, props `dgn2_*`, `dgn3_*` | only the look: corridors, four rooms each; no monsters, no boss, no pool |

**The Sentinel's fight in one paragraph.** Lamps go out row by row, the far gate lifts, it walks out with only its
keyhole lit, the gate drops, the rows light. To half health: Key Slam (yellow "!", then a ring along the floor to
jump), Chain Sweep (red "!!", low through 200 degrees, jump or be out of reach), Lockdown (the floor's lines are
drawn, bars shoot up along them and stand five to seven seconds), Roll Call (it reads a player's name, Shackled
climb out of the floor grates). At half health it tears four cages out of the vault (shadows first; they stay as
cover), every second lamp row stays dark, a slam beside a pillar breaks the pillar, more cages follow. The end: it
kneels, the cell door in its chest swings open, the light behind the bars goes out, the armour falls apart, the
gate behind it lifts.

**Decisions taken here.** The Sentinel's body is `mob_f1_sentinel` (the boss bodies' code range is full). The
dungeon bosses keep the design's health and scale by +67 % per further player (not the surface's +35 %), which holds
both of the design's fight times. The prototype's boss file on a server is replaced on start (`file-version: 2`).
The old Overload Lance, the prototype's death and its `CombatTheatrics` cases are removed. A floor grate is never
left open (a hole nobody climbs out of): Roll Call opens one, lifts the called out and shuts it.

**Open, in the order they matter for a first test of Floor 1.**
1. Nothing was seen in a client: every size, light, timing and blow is a first guess to be walked.
2. Item art: done for Floor 1 (see the entry above this one). Rung 2 and 3 weapons show their kind's rung 1 model
   until their floors are built.
3. The Sentinel's bar plate: done (`BarChrome.Plate.SENTINEL`).
4. Public repo: `AetherionDungeons/src/main/resources/config.yml` carried `target-server`, `return-server` and a
   server path in `shared-dir` before this work; they are unchanged and want a decision (CLAUDE.md: no server ids
   or paths in the repo).
5. Snow layers of Floor 2 melt next to lamps unless the run world cancels the fade; packed ice floors are slippery.
6. `docs/PROJECT_STATE.md` is not updated yet (it still describes the old dungeons).

## 2026-12-16, Floor 1 and the hub reviewed as a whole

**What Floor 1 is now.** The Warden's Prison: 20 rooms and 4 corridor pieces, all new, 1232 props in the pool.
A run is the lobby, three spine rooms, the Warden's hall, the arena, the exit and two branch rooms.

| id | title | class | side | doors | pads | props | lamps | marks |
|---|---|---|---|---|---|---|---|---|
| f1_intake | The Intake | LOBBY | 31 | MAXX MAXZ | 0 | 48 | 16 | spawn, warden |
| f1_guard_post | Guard Post | SMALL | 25 | MINZ MAXX MAXZ | 10 | 41 | 9 |  |
| f1_oubliette | The Oubliette | SMALL | 25 | MINZ MAXZ MINX | 9 | 37 | 14 |  |
| f1_records | Records Vault | SMALL | 25 | MAXZ MINX | 10 | 55 | 22 | secret |
| f1_solitary | Solitary Row | SMALL | 25 | MINZ MAXX MINX | 10 | 49 | 16 | secret |
| f1_sump | The Sump | SMALL | 25 | MINZ MAXX | 10 | 34 | 15 |  |
| f1_unstruck | The Unstruck Name | SMALL | 25 | MAXX MAXZ | 8 | 40 | 18 | shrine |
| f1_cell_block | Cell Block D | MEDIUM | 31 | MINZ MAXX MAXZ MINX | 12 | 88 | 25 |  |
| f1_chain_forge | Chain Forge | MEDIUM | 31 | MAXX MAXZ MINX | 12 | 48 | 14 |  |
| f1_chapel | Turnkeys' Chapel | MEDIUM | 31 | MAXX MAXZ MINX | 11 | 41 | 16 | secret |
| f1_cistern | Drowned Cistern | MEDIUM | 31 | MINZ MAXX MAXZ MINX | 12 | 46 | 21 |  |
| f1_collapsed_wing | Collapsed Wing | MEDIUM | 31 | MINZ MAXZ | 13 | 50 | 17 |  |
| f1_mess_hall | Mess Hall | MEDIUM | 31 | MINZ MAXZ MINX | 12 | 64 | 19 |  |
| f1_question_room | The Question Room | MEDIUM | 31 | MINZ MAXZ MINX | 11 | 49 | 13 | secret |
| f1_execution_yard | Execution Yard | LARGE | 41 | MAXX MAXZ MINX | 15 | 86 | 27 | secret |
| f1_great_stair | The Great Stair | LARGE | 41 | MAXX MAXZ MINX | 14 | 92 | 42 |  |
| f1_panopticon | Panopticon | LARGE | 41 | MINZ MAXX MAXZ MINX | 13 | 118 | 40 |  |
| f1_turnkeys_hall | The Turnkey's Hall | WARDEN | 41 | MINZ MAXX MAXZ | 11 | 86 | 32 | key, warden |
| f1_counting_hall | The Counting Hall | BOSS | 51 | MINZ MAXZ | 0 | 115 | 59 | lane x14, grate x8, pillar x6, cage x9, cage_end x9, lamp_row x7, gate, gate_box, boss, boss_from |
| f1_strongroom | The Strongroom | EXIT | 25 | MINZ | 0 | 31 | 16 | reliquary x5, exit |
| f1_cor_chains | Chain Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 6 | 1 |  |
| f1_cor_drain | Drain Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 2 | 1 |  |
| f1_cor_fallen | Broken Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 3 | 1 |  |
| f1_cor_vault | Passage | CORRIDOR | 9 | MINZ MAXZ | 0 | 3 | 1 |  |

**Changed in this pass.**
- The Counting Hall (arena) has its idea: the count itself cut into both end walls in sheaves of strokes a man
  high (the last one over the gate has two strokes), the rostrum over the entrance with the lectern on its rail,
  lamps on the end walls that stay lit when the seven rows go dark. All marks as before. The inner gate's prop row
  carries `role: arena_gate`. New pool key `enter: "MINZ"`: the arena is entered under the rostrum only; its other
  door lies behind the gate and leads to the exit.
- Solitary Row: a slot as high as it is long, a second tier of shut cells on a ledge, three lamps down the middle.
- The Strongroom: wider, coffers behind grilles, a stone in the dais for each reliquary (same five marks, new
  coordinates), braziers round the dais.
- Guard Post: the jammed gate is the `dgn_portcullis` prop (duck under it), ribs in the guardroom.
- The Great Stair: 42 lamps instead of 50. Panopticon: the beacon at scale 1, a lamp between every pair of lower
  cells. The Question Room: rolls and cloth on the wall behind the clerks. Collapsed Wing: rib stumps and tilted
  floor slabs on the hill. The Sump: only a new hero view.
- The Undercroft: the four bays have a dark foot, a course and a rib; the Reliquary Bench stands under a hood
  between two cheeks, with a second casket; the stair hall has ribs, the Deepgate's cloth and a chandelier.
  134 props, 54 lamps.
- Rooms that stayed as they were: The Intake, The Oubliette, Records Vault, The Unstruck Name, Cell Block D,
  Chain Forge, Turnkeys' Chapel, Drowned Cistern, Mess Hall, Execution Yard, The Turnkey's Hall, the corridors.

**Shared kit.** `core.on_wall` now sets a scaled wall prop OUT from the wall by (scale - 1) / 2 (it pushed it in);
the rooms' own `big_wall` / `wall_prop` helpers are gone. `Room.roof` and `pendant` start on a raised floor.
`kit.bars(only_air=True)` / `kit.bars_air` fill an opening and leave the arch's stone. New: `Room.wall_cell`,
`Room.ground`, `Room.enter`. Cut-away views take the roofs off low cells (`views.unroof`).

**Whole runs** (`run.py`, three seeds drawn; of 40 seeds every one plans; props 521 to 636 of about 900, placed
blocks 33 000 to 45 000; the shrine room came up in 11 of 40, always as a branch):

| seed | rooms in order | branches | props | blocks |
|---|---|---|---|---|
| 7 | Intake, Turnkeys' Chapel, Chain Forge, Mess Hall, Turnkey's Hall, Counting Hall, Strongroom | Guard Post, Solitary Row | 547 | 33 387 |
| 12 | Intake, Drowned Cistern, Cell Block D, Collapsed Wing, Turnkey's Hall, Counting Hall, Strongroom | Records Vault, The Unstruck Name | 604 | 37 341 |
| 21 | Intake, The Question Room, The Great Stair, Chain Forge, Turnkey's Hall, Counting Hall, Strongroom | The Unstruck Name, Records Vault | 589 | 38 773 |

Corridors join the rooms' door mouths without a seam; unused mouths are walled and get the shut door; props turn
with their rooms (seen in the walk views of turned rooms).

**Still weak.** Collapsed Wing still reads as a hill of rubble more than as a fallen floor. Drowned Cistern's sunk
corner is easy to miss. The walls of the whole floor are one tuff brick colour; the rooms differ by shape and
props, not by colour. Corridors are plain. The Great Stair's flight up is not what one sees first.

**Only built, never seen in a client: everything.** The pictures are the ray caster's; light, prop sizes, the
feel of a room at eye height and every fight are unproven until Robb walks it.

## 2026-12-16, step 0 and 1: analysis, kit, masterplan

- `ANALYSIS.md`: the 23 old Floor 1 rooms drawn and judged; the run as it is today.
- `DESIGN.md`: the masterplan (fiction, ladder, callings, run, rooms, monsters, bosses, loot, hub, code, order).
- Generator `AetherionDungeons/tools/dungeon/`: `core.py` (Room: carve, line, props, lamps, pads, marks, structure
  NBT, pool row), `kit.py` (volumes, set pieces, the Floor 1 theme), `views.py` (door views, cut-aways, plans; bars
  drawn as bars, props lit by their cell), `floor1.py` (first room: Cell Block D).
- Props: `AetherionItems/tools/dungeon_props.py`, 28 models (cmd 9000-9027): cage lamps (hanging, bracket), brazier,
  candles, bunks, table, bench, stool, bucket, straw, shackles, chains, hanging cage, rack, key board, winch,
  stocks, skeleton, bones, crates, casks, sacks, barricade, desk, notice, door, portcullis.
- `AetherionTutorial/tools/isle/cast.c` and `blocktex.py` are the main island branch's versions (depth picture for
  props), taken over unchanged so both branches merge without a conflict.
- Only built, never seen in a client: everything.
