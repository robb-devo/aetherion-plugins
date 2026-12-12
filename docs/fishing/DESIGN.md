# Fishing: the design (the cast, the Fishing Isle "Skywater", the boards)

State 2026-12-12, branch `claude/fishing-overhaul` (Fable session on Robb's PC, after `docs/fishing/HANDOFF.md`).
**Nothing here is live.** No server has seen any of it. This file says what was built and why; the handoff says
what fishing was before.

## Decisions taken (section 0 of the handoff; Robb: "bei allen Punkten deine Empfehlung")

| # | Taken | What it means here |
|---|---|---|
| F1 | a) minigame, then the isle, then the boards | the order of this file and of the commits |
| F2 | a) one reel, alive and readable; a tug only for rare and legendary fish | part 1 |
| F3 | a) a crater lake in the sky | part 2 |
| F4 | a) in place | mmo-r `world`, the old footprint, the landing where the pad drops you |
| F5 | a) four waters opened at Fishing 5 / 12 / 20 / 30 | the waters table in part 2, `fish-waters-gates` |
| F6 | a) reserved only | the grotto under the Sky Eye is a mark, nothing is built |
| F7 | a) keep the four, add two | Maren, Tilly, Odile, Old Finn + a pier warden and a smoker |
| F8 | a) keep every system and the water ids | one new id, `sky_eye` |
| F9 | a) the boards keep their jobs | part 3 |
| F10 | a) no sea encounters in the lesson and below Fishing 5 | left for Opus (Java in `FishingEncounterListener`) |

Assumptions made on top of that (Robb was not asked; say no to any of them):

- **The tug is played with the eyes.** A rare or legendary fish runs left and right on the track and the angler
  turns the view after it. No extra key, no second click: the server reads where the player looks every tick, so
  it is the one input that is certain to work with a rod in the hand, it forgives ping (the window is 5 to 6 of
  21 cells wide) and it cannot collide with the grappling hook (sneak is its "let go"). Left-click and sneak were
  the other candidates; a fight of several reel clicks was ruled out because nobody has proven that a cancelled
  reel leaves the float out on 1.21.1 Paper.
- **A reel during the tug loses the fish** (`minigame.fight.reel-ends-it: true`), as a reel before the bite always
  did. `false` makes the reel do nothing until the fish is tired; that needs the live check named above.
- **Falling for a nibble costs the cast, not the streak** (`minigame.nibbles.break-streak: false`): Robb's friend
  was overwhelmed, a nibble should teach, not punish.
- **The wait shows no countdown.** The old bar counted seconds down, which is what made it a loading bar. Now the
  bar only rocks; the fish under the float is the tell, the bite is a small surprise inside a known range.
- The wait is **7 s** with a plain rod (was 14 s), 1.5 s at the least. Fishing 30 comes nearer to 1 to 1.5 h; measure
  on the server.
- German words of the cast are mine (Zupfer, Biss, "folg ihm mit dem Blick"); change them in `FishingHud`.

## Part 1: the cast

One cast is five beats. Everything the angler must read is in the **Focus** element under the crosshair, where the
eyes are; what happened goes to the **Feed** on the left; nothing goes to chat or to the place banner.

| Beat | What the angler sees | What decides it |
|---|---|---|
| Cast | the float flies; if it is not in water after 36 ticks: "Cast into water." on the Lane | as before |
| Wait | the Focus bar rocks quietly ("Fishing • waiting", the water's name, the streak); a little fish (our own model) wanders under the float. Up to two **nibbles**: the float dips, a soft tick, the bar flashes "a nibble… wait" | `minigame.wait`, `minigame.nibbles`; a reel within 14 ticks of a nibble: "Too early. That was only a nibble." |
| Approach | the fish that will bite turns into what it is (small and plain, dark and big for a rare one, gold or pale for a legendary, silver in the herring run) and swims in; the bar fills, "ready…" | 32 to 56 ticks (`approach-ticks`) |
| Bite | the float goes under, a pale ring and a wave on the water (display shapes), the bar becomes the **track**: 21 cells, a green window with the gold spot in its middle, **the fish itself rides the track** as the marker. The bite's words stand at the label ("Bite!", "Something heavy!") | window = `3 + Fish Catch / 28` cells (max 8, +1 on a 5-streak), the water's temper, Easier Reeling, Easy Catch |
| Tug (rare, legendary only) | before the reel the fish **runs**: the green window now follows your eyes, the strip under the track is your grip. Keep the fish in the window until the grip is full ("It's tired!"), then reel as usual; an empty grip or a fight that drags on: "It tore free." | `minigame.fight.rare` / `.legendary` |
| Reel | right-click while the fish is on green = landed, on gold = perfect; anywhere else "Too early." / "Too late."; after 72 % of the window the label reads "slipping", at its end "It let go." | `strike-ticks` 70 (up to 110 with Fish Speed), `minigame.strike` |
| Result | one Feed note, rewritten catch after catch: the fish and its weight (on the isle), "Perfect reel ✦5", the Fishing skill's bar. First catch, trophy, new best, isle record, heat steps (Hot water 5, Boiling 10, Whirlpool 20) are Feed notes of their own. A legendary landed is the one `burst` banner with a pillar of light | Core `HudNotes`, `HudStage.burst`, `Vfx` |

![the cast under the crosshair](shots/hud_cast.png)

`shots/hud_cast.png`: the wait, a nibble (German), the bite, the reel on gold, the tug off the fish and on it
(German), drawn by `hud_preview.py` from the real painter.

### The numbers (`AetherionFishing/config.yml`, `minigame.*`; read by `Minigame.java`)

| Key | Default | Meaning |
|---|---|---|
| `wait.base-seconds` | 7.0 | the wait with a plain rod |
| `wait.per-fish-speed` | 0.05 | seconds off per point of Fish Speed |
| `wait.min-seconds` / `max-seconds` | 1.5 / 9.0 | bounds after every bonus |
| `wait.jitter` | 0.2 | each cast is up to a fifth shorter or longer |
| `nibbles.max` / `chance` | 2 / 0.55 | how many nibbles a wait can have, each with this chance; never in the first second, never in the last second and a half |
| `nibbles.trap-ticks` | 14 | a reel this soon after a nibble ends the cast |
| `nibbles.break-streak` | false | whether that also ends the streak |
| `strike.marker-cells-per-tick` | 0.5 | the fish's pace on the track (21 cells: end to end in 2 s) |
| `strike.fast-factor` | 1.34 | a thrashing fish (legendary) |
| `strike.perfect-xp` / `streak-xp-cap` | 4 / 3 | Fishing XP on top of the catch's 8 |
| `fight.view-degrees` | 44 | turning the head this far sweeps the whole track |
| `fight.tired-cells` | 1 | green cells a tired fish gives back |
| `fight.reel-ends-it` | true | a reel during the tug loses the fish |
| `fight.rare` | hold 6 cells, 0.34 cells/tick, grip from 0.40, 50 ticks on the fish to tire it, 45 off it to lose it, 200 ticks at most, rests 8 | about 1.5 s of clean following |
| `fight.legendary` | hold 5, 0.50, 0.35, 70, 36, 260, rests 4 | about 2.3 s, faster, shorter rests |
| `tempers` | calm, nervous, heavy, wild | per water: factor on the wait, nibbles more or fewer, factor on the fish's pace, green cells more or fewer |
| `water-tempers` | water id -> temper | Lantern Cove and the Wishing Fountain calm (a wider window: the lesson's water), the reeds nervous, the deep heavy, the Sky Eye wild; no entry = plain |

### What every skill-tree node does in it (no id renamed)

| Node | In the cast |
|---|---|
| Faster Bites | its share off the wait (`Minigame.waitTicks`) |
| Fish Speed (stat) | 0.05 s off the wait per point; a longer reel window (up to 110 ticks) |
| Fish Catch (stat) | a wider green window; a second and third fish under the float at 20 and 70 |
| Easier Reeling | the green window bigger by its share, **and the tug's window bigger by the same share** |
| Easy Catch | the whole track green: any reel lands it, **and no tug** |
| Streak Saver | spares that many misses; a lost tug counts as a miss and is spared the same way |
| Fishing Burst | bites at once for its seconds; no nibbles while it runs |
| Double Catch, Fishing XP, Compact Fish, Trophy Pay, Isle Catch, Shoal Sight, Heavier Fish, Rare Bites, Legendary Bites | unchanged (paid by Items and the isle after the reel) |

### What changed in the code

- `Minigame` (the numbers), `Fight` (the tug, pure logic), `LureLook` (the fish models), `Feed` (notes instead of
  chat, both languages), `FishingController` (nibbles, tempers, the tug as a phase between bite and reel, display
  shapes instead of particles, no banner title), `FishingHud` (the labels in English and German, the fish as the
  marker), `CastSession` (API added: `pull`, `whole`, `look`; nothing removed), `CastHooks` (two default methods:
  `biter`, `waterId`).
- The isle's `TheLine` rolls the species when the fish starts to swim in (so the model can show it), asks for the
  tug (`session.pull`), and its eight chat lines, three banner titles and three particle puffs are Feed notes,
  one `burst` and display shapes now.
- Core `HudFocus.Focus.markerIcon` + Items `HudSlots.track`: a track's marker can carry a small icon (the fish on
  the lit tick). No art changed: the icon is the family icon `FISH` that the pack already has.
- The fish under the float: `AetherionItems/tools/fish_props.py`, world props `lure_dace` .. `lure_silver`
  (codes 8504..8510 on `minecraft:turtle_scute`), `shots/lures.jpg`.
- Tests: `MinigameTest` (window, gold, Easy Catch, Easier Reeling, Streak Saver, the marker's pace, the wait,
  nibbles, the tug won, lost, dragged out, the window following the eyes, the jar's tempers); HUD scenes
  `fish_wait`, `fish_nibble_de`, `fish_bite`, `fish_strike`, `fish_fight`, `fish_fight_de`.

Only built, to be seen on the server: how the tug feels with ping, the fish models under water (size, facing), the
display shapes on the water, the sounds' mix. Still old (for Opus): chat lines in `AnglerLog`, `Shoals`,
`LakeEvents`, `LakeLesson`; the lesson's boss bar; the leaping shoal fish are still player heads (`Shoals`).

---

# Part 2: the isle (Skywater)

Built by `AetherionFishing/tools/isle/isle.py`, checked by `check.py` (green), pictures in `docs/fishing/shots/`
(`isle_oben.jpg`, `isle_anflug.jpg`, `isle_iso.jpg`, `isle_rundgang.jpg`). Nothing is in the world yet.

## The idea

One strong picture instead of scattered ponds: **a crater lake hanging in the sky, with a hole in its middle**.
The pad brings you in from the south over the harbour roofs; the whole lake lies in front of you, the lighthouse
stands on its crag to the right, and far out the water runs white over a lip and falls through the isle (the Sky
Eye) into a hanging pool underneath. Progress is a walk out over the water: quay, reed boardwalks, the Long Pier to
the first rock, bridges to the rocks of the deep, the last ring round the Eye. The further out, the darker the
water, the bigger the fish, the wilder the bite (the tempers of Part 1).

```
                         N
              . - ~ Skyfall Tarn (20) ~ - .
          .      crags, spruce   |fall        .
       .        _____________________           .
   Westcliff   /   Bellwater (20)    \     Eastridge
   Pools (12) |  Old Light o          |    Tarns (12)
      .       |  Heron  o   (EYE 30)  o Gull Rock
      .       |  Rock       o Bell Rock  Mirror Reach (12)
       .      | Westwater(12) South Deep(20) |
        .     |~reeds (5)~         ~reeds (5)~|    . Lighthouse
          .    \__ mole |Lantern Cove (0)| mole __/   Tower Pools (12)
            .   Bait Shack [ basin ] Smoke House  Boat Shed
              .  Harbourmaster's  (fountain)  Trophy House
                 '  -  .  cottages  LANDING  cottages  . - '
                                     ^ pad
```

Size: the swap box is 368 x 352 blocks (x -576..-209, z -1056..-705), the isle about 300 x 250, the lake about
145 x 130. Quay and shore at y 90 (stand), water surface y 89, crags up to y 105, the hanging pool at y 47-51.
The landing did not move (-380 90 -816).

## The waters (one table: `isle.py` WATERS, written to the config by `places.py`)

| Water | Level | Temper | Where | How you get there |
| --- | --- | --- | --- | --- |
| Lantern Cove | 0 | calm | the harbour basin | the quay; the lesson is fished here |
| Wishing Fountain | 0 | calm | the plaza | at the landing |
| Reedwater | 5 | nervous | west reed belt | boardwalk from the west quay, gate |
| Boathouse Reach | 5 | nervous | east reed belt | boardwalk below the boat shed, gate |
| Mirror Reach | 12 | plain | open water, east | the Long Pier to Gull Rock, gate |
| Westwater | 12 | plain | open water, west | pier from the reed stage to Heron Rock, gate |
| Westcliff Pools | 12 | plain | west crag | crag path from the shore way, gate |
| Eastridge Tarns | 12 | plain | east ridge | crag path, gate |
| Tower Pools | 12 | plain | lighthouse crag | the lighthouse path, gate |
| South Deep | 20 | heavy | dark water | bridge Gull Rock to Bell Rock, gate |
| Bellwater | 20 | heavy | dark water | bridge Heron Rock to the Old Light, gate |
| Skyfall Tarn | 20 | plain | the high tarn, north | crag path, gate; its water falls back into the lake |
| The Sky Eye | 30 | wild | the lip of the fall | pier from Bell Rock to the ring, gate |

The ids are the old ones (species homes keep working); the levels are a proposal and live in one place.
Where two circles overlap, the water with the higher level wins (`places.py` writes them deepest first).

**The lock.** The lake is one body of water; reeds and open lake are within a cast of the open shore, and a player
can swim. So the lock is not a wall. It is a rule, to be written in the plugin (Opus): *nothing bites in a water
you have not opened* (the bobber sits, a Feed note says which level opens it), and the gate prop stands closed with
a body until then. The gates are marks `gate_<water>` with the level.

## The strand, as a proposal (FI3 .. FI7; texts and Java are Opus's)

| Step | Opens at | Task (amounts are a proposal) | Reward idea |
| --- | --- | --- | --- |
| FI3 Into the Reeds | fishing 5 | talk to Old Finn on the west mole; catch 8 fish in Reedwater or Boathouse Reach; strike 3 bites in the gold window | reed lure, the reed gates |
| FI4 The Long Pier | 12 | talk to the Pier Warden; catch 12 fish from Gull Rock or Heron Rock; land 1 rare | the Long Pier's gates, bait pouch slot |
| FI5 The Rim | 12 | fish each of the three crag waters once (Westcliff, Eastridge, Tower Pools) | a trophy board slot at Odile's |
| FI6 The Deep | 20 | win 3 fights; catch 10 fish in South Deep or Bellwater; ring the bell on Bell Rock in a lake event | heavy line, the deep's gates |
| FI7 The Sky Eye | 30 | win a legendary fight at the Eye; bring Maren a fish of every water | the title of the isle, the grotto under the Eye stays for the endgame (mark `grotto_site`) |

## The cast and their places

| Who | Where | Mark |
| --- | --- | --- |
| Maren, harbourmaster (lesson, strand) | in front of the Harbourmaster's Hall, west of the plaza | `maren` |
| Odile (Angler's Log, trophies) | Trophy House, east of the plaza | `odile` |
| Tilly (Bait Shack) | the shack on the west quay | `tilly` |
| the smoker (fish shop / selling) | smoke house on the east quay | `smoker` |
| Old Finn, new (reeds, FI3) | head of the west mole | `old_finn` |
| the Pier Warden, new (piers, FI4 and FI6) | head of the east mole, at the Long Pier | `pier_warden` |

All stand on a way, twelve blocks apart or more, a lamp within twelve blocks (check 3). Other marks: `landing`,
`lesson_quay` / `lesson_water` (the lesson's spot on the basin), `reed_stage_west/east`, the four islets,
`lighthouse`, `skyfall`, `sky_eye`, `wishing_fountain`, `bell_1..6` (lake events), `path_000..` (the strand's
arrow from the landing to the Eye), `mole_west/east`, the eight buildings.

## Props (step 4 draws them; until then blocks stand in for them in the previews only)

Lamps: `harbour_lamp` (post), `harbour_lamp_stand` (deck), `harbour_lamp_hang` (eaves). Harbour: `pier_gate`,
`pier_gate_open`, `buoy`, `net_rack`, `eel_trap`, `smoke_rack`, `trophy_board`, `harbour_bench` (seat),
`bait_barrel`, `harbour_bell`, `lighthouse_lamp`. Already there and reused: `rowboat`, `bollard`, `fish_rack`,
`creels`, `sacks`.

## Assumptions (isle)

- The isle's box may grow from the old footprint to x -576..-209, z -1056..-705, y 46..175; nothing else stands there.
- The twelve water ids stay (every species home of `Species.java` still exists: `out/config/species-homes.md`);
  levels, tempers and circles are mine. `sky_eye` is a new, thirteenth water: no species calls it home yet, the
  legendaries should move there (Opus, with the fish tables).
- Cast presets keep the plugin's keys: `harbourmaster` = Maren, `bait` = Tilly, `taxidermist` = Odile,
  `lakewatcher` = Old Finn's place on the west mole; `pier_warden` and `smoker` are new keys.
- The Eldermaw's three swim circles lie in the deep ring between the Eye and the rocks (`places.py` proves them).
- The smoker is the existing fish buyer moved to a smoke house; if the buyer is Maren today, the mark is just a free place.
- The Eldermaw swims two circuits (`isle.json` circuits: open lake, the deep); its body is not built.
- Chimney smoke, the fall's spray and the lighthouse beam are Core `Vfx` work for the plugin, not blocks.
