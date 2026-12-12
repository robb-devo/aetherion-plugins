# Fishing overhaul: the minigame, the boards and our own Fishing Isle

State 2026-12-12 (cloud session, Opus, read-only scan of `main` 56a40139 = PR #413, the Farming Isle built in).
Nothing here is built; this file is the map for **one Fable session** (Robb's Bridge app on his PC, budget about
**22 to 25 USD**). Robb's words: fishing is "mega alt", the minigame and its menus were never overhauled, and the
money is better spent on Fishing than on Foraging (Foraging waits for a bigger run). He would rather wait for money
than get a half-finished result, so **the step order in section 5 is strict and every step must end complete**.

The Farming Isle is the pattern: Fable built it in one session (about 20 USD, six steps in about 45 minutes) with
`AetherionFarming/tools/isle/` (generator, checks, previews, props, places, graft), and Opus built the systems in
(PR #413). Reuse that pipeline; do not invent a second one.

Read before you start, in this order: this file, `AetherionFarming/tools/isle/README.md` (how our own isle is made,
checked, previewed and grafted), `docs/farming/DESIGN.md` (what a design doc looks like here), `docs/UI_SYSTEM.md`
(the screen's zones are law), `docs/uipass/HANDOFF.md` sections "The building blocks to reuse", "Hard rules",
"Checking". Background only when a question comes up: `docs/FISHING_ELDERVALE.md` (the current isle's systems,
partly stale), `audit/strang-recherche/05_fishing.md` in the project files (research of 2026-12-01; the talents it
names are skill-tree nodes now).

## 0. Open design decisions (Robb answers these; where he did not, take the recommendation)

Robb wants to be asked before big assumptions. The session takes the recommended option for every point Robb has
not answered and **says in its report which ones it took**.

| # | Decision | Options | Recommendation |
|---|---|---|---|
| F1 | **Order inside the session** | a) the minigame first (small, played every ten seconds), then the isle, then the boards; b) the isle first; c) minigame + boards only, the isle in a later run | **a)**. The minigame is the oldest and most-seen part, it is one plugin and can be finished for about 5 USD. The isle is the showpiece and the Farming pipeline makes it cheaper than Farming was. The boards already have the Journal look since the UI pass (only content and German are missing), so they are the part Opus can finish if money runs out |
| F2 | **Minigame feel** | a) keep the single reel at the right moment, but make it alive and readable: a shorter wait with fake nibbles, a fish you see coming, the bite told in the Focus element (not the place banner), and a short **tug** only for rare and legendary fish; b) a tug-of-war for every fish (Stardew-like); c) only a new look | **a)**. Robb's friend (MC newbie) was overwhelmed; a common fish must stay one clean click. The fight is the reward of a rare bite. Every skill-tree node keeps its meaning (section 2) |
| F3 | **Isle theme** | a) a **crater lake in the sky**: the harbour town on the rim at the landing, the lake in the bowl with piers, a reed belt, islets and boardwalks; the deep middle where the lake pours through a hole in the isle as a waterfall into the sky ("the Sky Eye"); highland tarns on the crags of the rim. You fish your way **out** across the water, from the shore to the middle (Mining goes down, Farming goes up, Fishing goes out); b) an archipelago of small isles linked by bridges; c) a coastal harbour and open sea | **a)**. It reads from far away (the fall out of the middle, the lighthouse on the rim), every ring is a new water with its own fish and colour (warm shallows, green reeds, dark deep, white water at the Eye) |
| F4 | **Place** | a) replace the bought Eldervale isle **in place** in mmo-r's `world`, keep the landing where the pad drops you; b) a new spot or world | **a)**. Same rule as Mining and Farming. Old footprint x -572..-212, z -1056..-706; landing -380.0 90.0 -815.5, yaw 180 (facing north, away from the pad); lake level y 89 |
| F5 | **Strand on the isle** | a) about 1 to 1.5 h from landing to Fishing 30: four waters opened one by one at Fishing 5 / 12 / 20 / 30 (a pier gate each), the two mainland deliveries (Dock Scaler: 3 Compressed Cod at Fishing 10, a Trophy Fish at Fishing 20) move onto the isle, T2 Ripple Rod and T3 The Keelhaul as stages; b) everything open from the first minute (as today) | **a)**. Robb's straight-road rule (2026-12-09): a skill strand runs on its own isle, never sends you to the mainland or another skill mid-strand. Levels and amounts go into one table (config), not into code |
| F6 | **Endgame area** | a) reserve a place (the grotto under the Sky Eye), build nothing; b) design it now | **a)**. Not in this money, as with Farming's glasshouse |
| F7 | **Cast** | a) keep the four (Maren Hollowtide, Tilly Brinewater, Odile Marsh, Old Finn) with new places; add at most two (a pier warden at the gates, a smoker / net-mender who takes the deliveries); b) a new cast | **a)**. Their texts and skins exist (`skins/cast/lake_*.png`), players have met them |
| F8 | **Existing isle systems** | a) keep all and re-home them (The Line, heat, 18 species, the shoal, Silver Run, the Eldermaw, the Angler's Log and ranks, bait, trophies, the Wishing Fountain, water discovery); b) cut some | **a)**. They work. **Keep the water ids** (`mirror_reach`, `south_deep`, `lantern_cove`, `reedwater`, `westwater`, `boathouse_reach`, `bellwater_cove`, `wishing_fountain`, `skyfall_tarns`, `westcliff_pools`, `eastridge_tarns`, `tower_pools`) for the new waters wherever a name fits, because `Species` homes, the Log and stored discoveries use them. A water that changes character gets a new id and the species homes are moved in the same commit |
| F9 | **Boards (menus)** | a) the four boards keep their jobs, get German and clearer content; the Angler's Log becomes a real book page per species with own 16 x 16 fish icons; the Harbourmaster's angler card becomes the Atlas › Fishing Isle book later (Opus); b) rebuild every board now | **a)**. They already draw through the kit with the Journal leaf (UI pass, `kit_fish_harbour` seen in the probe) |
| F10 | **Sea encounters** (drowned and guardians pulled out of any water, 12 to 18 % per catch) | a) none during Maren's lesson and below Fishing 5 (tunable), as they are elsewhere; b) as today | **a)**. A newbie with the lent rod meets a mob on every seventh catch in the lesson today. Java for Opus, unless the minigame step touches it anyway |

## 1. What fishing is today

### Where the code lives

| Part | Where | Size |
|---|---|---|
| The cast minigame (wait, approach, strike), lure fish, streak, HUD | `AetherionFishing/src/main/java/de/aetherion/fishing/`: `FishingController` (815 lines, the state machine), `CastSession` (one cast, the API the isle uses), `StrikeBar` (21 cells, zone, gold, words), `FishingHud` (Core `HudFocus`), `LureSchool` + `LureHead` (lure fish as ItemDisplays of fish heads), `CatchStreak`, `FishingStats` (wait from Fish Speed), `FishingSkills` (bridge to Items: XP, coins, tree nodes), `CastHooks` (where the isle plugs in) | about 2,700 lines |
| Sea encounters | `FishingEncounterListener`, `FishingEncounterTier` (10 bands: Dock Dredger 8 HP ... Leviathan Bait 110 HP; drowned and guardians, dressed by Items `MonsterLooks` Place SEA / SEA_DEEP) | 700 |
| The isle (Fishing Eldervale) | `fishing/isle/`: `FishIsle` (owns all loops), `TheLine` (species at the bite, heat, perfect chains, second chance), `Species` (18), `Waters` (12, circles from config), `Shoals`, `LakeEvents` (Silver Run, Eldermaw), `AnglerLog` + `AnglerProfiles` (`isle-anglers.yml`), `Trophies`, `Bait` + `BaitShack`, `LakeLesson`, `LakeCast` + `LakeRole` (FancyNpcs bodies), `TalkDesk` (bubble desk), `LakeMenus` (the four boards), `LakeCompass`, `LakeWorld` (footprint), `LakeDev`, `LakeText`, `QuestBadge`, `FishAccessImpl` | about 6,900 |
| Loot, rod XP, treasure rolls, the plain bite without the plugin | Items `listener/FishingListener`, `FishingLootPool`, `item/FishingRodProgress`, `item/FishingItems` | 1,700 |
| Dock stall (T1 rod + armour) | Items `economy/FishShopService` (kit, FISH theme, 27 slots, EN only) | 200 |
| DEV pages | Items `menu/dev/FishIsleDevPages` (staff; leave alone) | |
| Skill tree | Items `skill/tree/TreeNode` lanes Catch / Reel / Luck / Work (section 2) | |
| Core API | `api/FishAccess` (only `onFishIsle` + DEV hooks today) | |
| Config | `AetherionFishing/src/main/resources/config.yml`: `strike-ticks`, `approach-ticks`, encounter chances, `fish-isle` (footprint, landing, lake-surface-y), `waters`, `shoals`, `lake-events`, `isle-cast.presets`. **`copyDefaults(true)`: new keys reach the live configs on boot, existing values are never changed** | 140 lines |

Fishing loads on mmo-r and mmo-c (deploy map). Unit test: `FishingEldervaleDataTest`.

### The minigame, step by step (`FishingController.tick`, every tick per live cast)

1. **Cast** (`PlayerFishEvent` FISHING, survival only): a `CastSession`; the plugin owns the wait and holds vanilla's
   own timers off (`suppressVanillaWait`, reflection on the hook's `nibble` / `biting` fields in `keepNibble`).
   If the bobber is not in water within 36 ticks: "Cast into water." on the Lane, the cast ends.
2. **Wait**: `14 s - Fish Speed / 10`, times (1 - Faster Bites), 1 to 14 s (`FishingStats.waitTicks`); the isle's
   hooks scale it (shoal x0.5, Silver Run x0.35, bait). One lure fish (an ItemDisplay of a fish head) wanders round
   the bobber, more with heat / Fish Catch 20 and 70. HUD: a notched bar under the crosshair (`HudFocus.bar`, icon
   BOBBER, label `Fishing • 7.2s ✦3 · Mirror Reach`), vanilla BUBBLE particles every 12 ticks.
3. **Approach** (28 to 56 ticks): the biter swims in, the bar fills, "ready..." with a hat tick.
4. **Strike**: a track of **21 cells** (`HudFocus.track`), a green window of `3 + Fish Catch / 28` cells (max 8,
   +1 on a 5-streak), a gold cell in its middle (1 to 3 wide), the marker ping-pongs one cell every 2 ticks (a
   third faster for a "thrashing" fish). The window lasts `strike-ticks` 70, up to 110 with Fish Speed. The bite
   is announced through `HudStage.title("Bite!", "Reel on green · gold is perfect")`, which lands **in the place
   banner** (the zone for place names). The player **right-clicks** (reel): on green = landed, on gold = perfect
   (+4 XP), anywhere else = "Too early." / "Too late." and the fish scatters. After 72 % of the window the bar
   reads "slipping" (a low tick), at the end "It let go."
5. **Result**: the Lane over the hotbar gets `Perfect reel. ✦5 │ <isle line> │ <skill credit>`; Items pays loot +
   8 XP at MONITOR; vanilla HAPPY_VILLAGER / WAX_ON / SPLASH / ELECTRIC_SPARK particles (through `Vfx.puff`, which
   turns them into display shapes when the renderer runs); a 5-streak and every tenth catch write a **chat** line
   ("Hot water...", "The dock is taking bets on you").
6. On the isle `TheLine` reshapes the strike through `CastSession` (rare: window 1 cell narrower, "Something heavy!";
   legendary: quiet, fast marker), weighs the fish, writes the Log, trophy, records; heat steps (Warm 3, Hot 5,
   Boiling 10, Whirlpool 20) announce themselves through `HudStage.title` (banner again) and new bests, first
   catches and trophies through **chat** (`TheLine` 8 `sendMessage`, `AnglerLog`, `Shoals`, `LakeEvents`, ...).

What is old about it (what Robb means by "mega alt"): the same text-built bar as the Foraging fell bar, a 12 to 14 s
wait with nothing to do, the fish is a floating head, the bite and the heat land in the place banner, results are a
long Lane line, streak / trophy / best are chat lines, effects are vanilla particle names, every water feels the
same until the isle's words say otherwise, and the 21-cell ping-pong never changes with the fish.

**Inputs a server sees while a player holds a rod** (the minigame can only be built from these):

| Input | Event | Note |
|---|---|---|
| Right-click (cast / reel) | `PlayerFishEvent` (FISHING, REEL_IN, CAUGHT_FISH, FAILED_ATTEMPT, IN_GROUND) | A reel normally ends the cast (the bobber comes home). Cancelling the event keeps the cast going (the controller does that on a miss before it removes the hook itself). **Not verified from the cloud** whether a cancelled REEL_IN leaves the bobber where it was on 1.21.1 Paper; prove it before building a multi-click fight on it |
| Left-click (arm swing) | `PlayerAnimationEvent`, `PlayerInteractEvent` LEFT_CLICK_AIR / BLOCK | Foraging uses it (`ForagingListener.onArmSwing`) |
| Sneak press / release | `PlayerToggleSneakEvent` | free while fishing |
| Looking (yaw / pitch) | `PlayerMoveEvent` rotation | e.g. follow the fish with the eyes |
| Hotbar scroll | `PlayerItemHeldEvent` | the rod leaves the hand, the cast dies |

The **grappling hook is a fishing rod** (Items `GrapplingHookListener`, `fishing_rod` CMD 9007): it cancels the fish
events at HIGH, and the controller listens at MONITOR with `ignoreCancelled`. Any new listener (left-click, sneak)
must skip the hook (`isHook`), and sneak is the hook's "let go". Ping is 50 to 150 ms: windows must forgive that.

### The boards (menus)

All draw through Core `ChromePage` with `Theme.FISH` and, since the UI pass (live 2026-12-12), the Journal's leaf,
plate, folded-corner Back and page motion. Content is English only and written as grids of seals.

| Board | Opened by | Class | What it shows |
|---|---|---|---|
| Harbourmaster (angler card) | Maren | `LakeMenus.openHarbour` (54) | rank I..X, waters found, records, wayfinder to people and waters |
| Bait Shack | Tilly | `LakeMenus.openBait` + `BaitShack` | five baits (Breadcrumb Mix, Glow Grubs, Silver Spinner, Heavy Sinker, Emperor's Feast) from plain fish |
| Trophy House (Angler's Log + trophy sales) | Odile | `LakeMenus.openLog` | 18 species: count, heaviest, sell trophies by weight |
| Lakewatcher | Old Finn | `LakeMenus.openWatch` | what bites now, the shoal, the next event |
| Dock stall | Fishmonger (Anker Harbour, mainland) | Items `FishShopService` (27) | T1 rod + armour, 104 coins |

The NPCs talk through `TalkDesk` (bubble, reply chips, "Board..." opens the chest); TalkDesk has German, the boards
and `LakeText` do not. Species have no item art of their own (`LureHead.Look` COD / SALMON / TROPICAL heads), trophies
are player heads.

### The isle (Fishing Eldervale)

- **Where**: the bought `Fishing-Eldervale-Island.schem`, pasted in mmo-r `world` (Hub `aether-paste.fishing`, the
  doc says re-pasted to -382 90 -900); schem local (x, y, z) = world (x - 597, y - 42, z - 1115), so the schem's
  floor is world y -42. Its real lowest block is **not known** (the schem is not in the repo). Footprint
  `fish-isle.footprint` x -572..-212, z -1056..-706. Lake surface y 89, landing -380.0 90.0 -815.5 yaw 180.
- **Pad**: `origin_to_fishing` at about -365.5 63 -488.5 in the Whisperwood Wilds (Quests spot `fish_pad`); its
  config is **live only** (Hub `island-pads`); the arc search picked arc 30 both ways (log of 2026-12-04). The pad
  lies **south** of the isle (z -488 against the isle's z -706..-1056): the rider comes in from the south over the
  isle's south part to the landing.
- **Waters** (config `waters`, circles fitted to the schem): seven lake waters at y 89, four tarns above it, the
  Wishing Fountain. Shoal spots per water (`shoals.spots`), Eldermaw circuits + six bell spots (`lake-events`).
- **Cast** presets (`isle-cast.presets`): Maren (Harbourmaster's Hall, north), Tilly (Bait Shack, west boathouse),
  Odile (Trophy House, east), Old Finn (Lakewatcher, south pier to the lighthouse). FancyNpcs bodies with painted
  skins, no villagers.
- **Lesson** (`LakeLesson`, "Act VI"): land -> to Maren -> three isle catches in a row -> "Something heavy!" (a forced
  rare) -> back to Maren: 400 coins, 120 Fishing XP, report `ISLE_LESSON_FISH`. Its guide is a lesson **boss bar**
  (`HudTop`) and cards through `HudStage.title`.
- **Events**: every 18 min with anglers on, alternating; bells, one shared bar (`HudTop` EVENT), Silver Run (2 min,
  herring), The Eldermaw (3 min, a **glowing vanilla Elder Guardian** circling a big lake, every catch heaves).
- Nothing is gated: every water is open from the first minute.

### The strand (Quests `listener/Strands.java`, `Pick.FISH`)

- **FI1**: the Fishmonger (Fish Market, Anker Harbour) sells the Nibble Rod; Tackle wants five fish (`a_good_catch`).
- **FI2**: the pad (`fish_pad`), Maren's lesson. After the lesson only a done line (`strand.status.fish_done`:
  "Odile keeps the Angler's Log ...; the Dock Scaler at Anker Harbour takes Compressed Cod from Fishing 10").
  **Nothing guides after the lesson**, exactly like Farming before PR #413.
- Mainland service quests at the Dock Scaler: `scale_sample` (Fishing 10, 3 Compressed Cod), `signature_trophy`
  (Fishing 20, a Trophy Fish). Under the straight-road rule both belong on the isle.
- The pattern for FI3..FI7 is Farming's new `Strands.farmIsle` + `FarmAccess` stage methods (`farmIsleSpot`,
  `terraceLevel`, `terraceOpen`, `farmIsleStep`, `farmIsleAmount`) + Farming `isle/Terraces.java` (a level per
  terrace, the flight held below it, a step in the profile) and the config section `farm-strand`.
- Fishing XP: 8 per catch (+4 perfect, +up to 3 streak), plus discoveries (25, Waterfinder 400), first catches (20 /
  40 / 90 / 300), rank-ups (100 x rank). Fishing 30 is about 8,600 XP in total (`SkillProgression`): with the bonuses
  about 500 catches, 1.5 to 2 h at today's wait. A shorter wait (F2) brings it toward 1 to 1.5 h; measure later.

### Dead or stale (for the design; Opus fixes these later unless a step touches them anyway)

- The `fishing_eldervale` teleport never unlocks (Farming's lesson unlocks its own; Fishing's does not).
- Vanilla particle names in 7 files (35 calls), chat lines in 9 files (27 calls), `HudStage.title` used for bite,
  heat, arrival and lesson cards (they land in the place banner), two `HudTop` boss bars (lesson guide, events).
- `encounter-despawn-seconds` is never read (code uses 120 s); `approach-ticks: 28` is clamped to 32.
- Fortune on fishing gear is read by no fishing code; Water Dragon chance is 0 for rods T4 and T5.
- `LakeWorld` Javadoc and `aether-paste.fishing` still name the old paste point.

## 2. What must keep working (the minigame's contract)

- **Skill-tree nodes** (Items `TreeNode`, looked up by id from Fishing through `FishingSkills`; never rename an id):
  Faster Bites (emblem, wait shorter), Fish Catch / Fish Speed (stats), **Double Catch**, **Easier Reeling** (window
  bigger by a share, `CastSession.resizeZone`), **Streak Saver** (misses spared), **Fishing Burst** (every 20 catches
  instant bites for some seconds), **Easy Catch** ("the whole bar green": `CastSession.wholeBar`, any reel lands
  it), Shoal Sight / Heavier Fish / Rare Bites / Legendary Bites (isle only), Fishing XP, Compact Fish, Trophy Pay,
  Isle Catch. A new minigame keeps a "zone" that Easier Reeling grows and that Easy Catch fills.
- **`CastHooks` and `CastSession`'s public methods** (`zoneSize`, `resizeZone`, `wholeBar`, `perfectWidth`,
  `fastMarker`, `tag`): `TheLine` reshapes the bite through them. Extend the API, do not break it.
- Items pays loot and base XP on the vanilla CAUGHT_FISH at MONITOR; the controller decides land or miss at HIGH by
  cancelling. Keep that split (Items has a fallback bite when Fishing is missing).
- The streak and heat words are shared with the isle (Warm 3, Hot 5, Boiling 10, Whirlpool 20).
- The Foraging fell bar (`AetherionForaging`) shares `StrikeBar`'s vocabulary today; leave Foraging alone (its run
  comes later). The fishing minigame may leave that shared shape.

## 3. What to reuse

| Need | Use | Where |
|---|---|---|
| The moment under the crosshair | Core `HudFocus` (`Focus.bar`, `Focus.track` with zone, `best`, marker, `Tint`, priority), drawn by Items `hud/HudSlots` (`FOCUS_Y`, the well x 12..118) with `HudPen` and `PanelPalette`; art in `AetherionItems/tools/gen_carrier.py` (the text shader) | A new shape (a fish icon on the track, a tension meter) = a new `Focus` kind + its painter + art; mirror any `rendertype_text.vsh` change in `hud_preview.py`'s `place` |
| What happened (catch, weight, first catch, trophy, rank) | Feed: Core `HudNotes.show / whisper / tally` (left column) | not the Lane, not chat |
| Goal and running things | `HudTop` (one goal), Items `HudSlots.cards` (side cards: event timer, shoal, heat) | the lesson boss bar and the event bar become a goal / side card |
| A big moment (legendary landed, rank up) | `HudStage.burst` (the banner with the ring) or the scroll card (Quests `HudCards`) | sparingly; never the plain place banner for a bite |
| Effects | Core `Vfx` shapes (`ring`, `burst`, `wave`, ...) drawn by Items `DisplayVfx`; `LightPillar` | no `Particle` in new code |
| Fish in the world | ItemDisplays with own item models (new CMD codes on a material whose range is free; check `AetherionItems/tools/gui_icons.json` for that material first) | instead of player heads |
| Sounds | the game's recorded sounds, or events in `sounds_ui.json` that name them | never synthesized |
| Pages | `JournalPage.leaf`, `JournalBook` (Atlas books: Farming `IsleMenus`, Mining `MineMenus`, Grove, Origin), `ChromePage.Mark`, own icons from `gen_gui_icons.py` (16 x 16 pixel art like `lullvane-item-art`) | German through `AetherServices.german(player)` / `Say.t` |
| The isle | Farming's `AetherionFarming/tools/isle/` (`isle.py`, `farmkit.py`, `town.py`, `works.py`, `check.py`, `views.py`, `places.py`, `export.py`, `graft.py`, `graft_selftest.py`) on top of Mining's `kit.py` (`Hall`) and the Morningbell toolkit (`AetherionTutorial/tools/isle/`: `world.py`, `build.py`, `houses.py`, `noise.py`, `paths.py`, `water.py`, `flora.py`, `decor.py`, `render.py` + `cast.c`) | copy the shape into `AetherionFishing/tools/isle/` (put that folder first on the path, as Farming does, since Mining and Farming have `town.py` / `works.py` too) |
| Props | `AetherionItems/tools/gen_world_props.py` + a `fish_props.py` like `farm_props.py`, material `turtle_scute`; **codes from 8504** (turtle_scute is used up to 8503; the casino's 8504..8516 are on glass panes, another material). Existing harbour props to reuse: `rowboat`, `fish_rack`, `creels`, `lamp_quay`, `bollard`, `mooring_rope`, `board_harbour`, `sacks`, `signpost`, `lamp_*` | new: pier gate open / closed, buoys, net racks, eel traps, crab pots, the smoke house's racks, the lighthouse lamp, a trophy board, harbour lamps, benches (seats), a bait barrel that is not a vanilla barrel |
| Gates on the strand | Farming `isle/Terraces.java` + `FarmAccess` stage methods + `farm-terraces` / `farm-strand` config | a pier gate per water instead of a sluice per terrace (Opus) |
| Minimap and Atlas | `gen_minimap.py --farm` (sheet `farm_top`), `JournalBook` | `--fish` and an Atlas › Fishing Isle book (Opus) |

## 4. Design direction (proposal, F2 and F3 a)

### The minigame

One cast should feel like fishing, not like a loading bar:

- **The wait is short and has life**: 4 to 8 s at T1 (one central number), the float bobs, one or two **nibbles**
  (the float dips, a soft tick) that are traps: a reel on a nibble is "too early". The fish you will catch is a
  real little model you see under the surface, its colour and size hinting at its rarity on the isle.
- **The bite is one clear moment in the Focus element** (not the banner): the float goes under, a splash shape,
  the track lights up. A common fish = one reel in the green window (as today, but drawn with a fish on the track
  instead of a text cell). Gold = perfect.
- **Rare and legendary fish fight** for a few seconds before the reel: the fish runs left and right on the track,
  the player keeps the line on it (left-click pulls, sneak gives line, or following it with the eyes; pick what the
  probe proves works and what reads at once), then reels on green. Legendary: faster, one more run. Losing it keeps
  today's second chance (40 s in that water).
- **Results go left** as Feed notes (fish, weight, "new best", first catch, trophy), the streak / heat as a side
  card or a small badge on the Focus element, a legendary as a `burst`. Nothing in chat, nothing in the banner.
- **Each water feels different**: the isle's hooks already change the window and speed; give each water a
  "temper" (calm shallows, nervous reeds, heavy deep, wild white water at the Eye) in one table.
- Every number (wait, nibble count, window cells, fight length per rarity, marker speed, perfect width, XP bonus)
  in `config.yml` under one key (`minigame.*`), new keys reach the live config on their own.

### The isle

A crater lake that hangs in the sky (F3 a): you land on the south rim (the pad's side), the harbour town around
you (Harbourmaster's Hall, Bait Shack, Trophy House, smoke house, boat sheds, the lighthouse on the rim's crag),
the lake opens in front of you, and the water gets deeper and darker towards the middle, where it pours through
the **Sky Eye** into the void in one big fall. The strand goes out across the water ring by ring:

| Water (proposal; keep old ids where they fit) | Opens | Fish (from today's 18) | How you get there |
|---|---|---|---|
| The harbour basin + Wishing Fountain (`lantern_cove`, `wishing_fountain`) | at once | commons, Lantern Eel, Wishing Koi | the quays; Maren's lesson here |
| The reed belt (`reedwater`, `boathouse_reach`) | Fishing 5 | Reed Pike, Bell Snapper | the first pier gate, boardwalks through the reeds |
| The open lake (`mirror_reach`, `westwater`) | Fishing 12 | Glasswing Dace, Mirrorback Sturgeon | the long pier, islets with bridges |
| The deep (`south_deep`, `bellwater_cove`) | Fishing 20 | Deepwater Gar, Old Whiskers | the far islets, the old lighthouse of the deep |
| The rim tarns (`skyfall_tarns`, `westcliff_pools`, `eastridge_tarns`, `tower_pools`) | Fishing 12 / 20 | trout, Cliff Grayling, Ember Koi, Cloudscale Char | stairs up the crags |
| The Sky Eye (new id `sky_eye`) | Fishing 30 | Goldscale Emperor, The Pale Ghost (legendaries) | the last pier ring at the lip of the fall |

A gated water must be **out of cast reach** from any open ground (a rod throws about 20 to 30 blocks): `check.py`
proves it, or the Java side treats a cast into a closed water as "nothing bites here yet". Fall damage is vanilla:
the Eye and the rim kill.

## 5. This session's scope (about 22 to 25 USD), strict order

Each step ends **complete**: built, checked, committed, pushed. If the money runs short, finish the step you are in
cleanly, push it, and write the report instead of starting the next. Rough split: step 1 about 5 USD, steps 2 to 5
about 13 to 15 USD, step 6 the rest.

1. **The minigame** (F2). Short design part in `docs/fishing/DESIGN.md` (what one cast is, the numbers, what each
   node does in it). Then the Java in `AetherionFishing` (controller, session, bar, HUD, lure fish) and what the
   Focus element needs in Core / Items (`HudFocus`, `HudSlots`, art). The bite cue moves out of the banner, results
   to the Feed, streak / heat out of chat, no `Particle` in the cast's code. Fish models for the lure (own item
   models). Unit tests for the bar's logic (zone, gold, Easy Catch, Easier Reeling, Streak Saver, fight timing) in
   `AetherionFishing/src/test`. HUD scenes `fish_wait`, `fish_bite`, `fish_strike`, `fish_fight` in
   `HudSceneSamplesTest` and a `[probe]` push, so the ui-probe shows them as `hud_fish_*` in the real client.
   `mvn -pl AetherionFishing,AetherionItems,AetherionCore -am package` and their tests green.
2. **The isle design and generator** (F3 to F8): the isle half of `docs/fishing/DESIGN.md` (top-view sketch, the
   waters table, the strand table with levels and amounts as a proposal, the cast with places, the props list),
   then `AetherionFishing/tools/isle/` with its own `README.md`: rim, underside, lake bowl with depth (water deep
   enough to fish everywhere it is meant to), the Sky Eye's fall (the water must not run on into whatever lies
   below: a hanging pool or a fall that ends, as Farming's edge fall does), reed belt, piers, islets, boardwalks,
   the harbour town from the kit (our own builds), lighthouse, gates, the landing on the south rim at the pad's spot
   with open sky over it, marks for every person, water (circles + shoal spots + Eldermaw circuits + bell spots),
   gate, and the lesson's quay. `check.py` green (paths, every place on a path, gated waters out of cast reach,
   twelve blocks between talking NPCs, the landing's sky and the pad's corridor from the south free).
3. **Previews** (`views.py`): top view, approach from the pad's side, iso, a walk along the road, into
   `docs/fishing/shots/` (a handful of JPGs). Look at them yourself and fix what reads wrong before you go on.
4. **Props**: the fishing family from code 8504 in `fish_props.py`, placed by the generator into `decor.json`,
   seats for benches; preview stand-ins (`--export` skips them). COPY check (section 7, rule 12).
5. **Places** (`places.py`): writes `fish-isle` (footprint, landing, lake-surface-y), `waters` (circles, kinds,
   blurbs), `shoals.spots`, `lake-events` (circuits, swim-y, bells), `isle-cast.presets` (+ the new people), and a
   new `fish-waters-gates` section (per water: level, gate mark, the pier's box, the strand step) into
   `AetherionFishing/tools/isle/out/config/`, plus a table that maps every species home to a water that exists.
6. **The boards, only if money is left** (F9): German for `LakeMenus` / `LakeText` / `FishShopService`; the Angler's
   Log as book pages per species with own 16 x 16 fish icons (18 species + trophy look); clearer Bait Shack and
   Lakewatcher content. Seen through `render_title.py` and a `[probe]` push (`kit_fish_*` pages).

Not in this session: `export.py` / graft rehearsal (Farming's `graft.py` reads the stage's manifest; Opus checks
its constants and the cut against this isle), any Java for gates or the strand.

**Left for Opus afterwards** (list it in the report, with what you prepared for it): pier gates in Java (like
`Terraces.java`), `FishAccess` stage methods, Strands FI3..FI7 (the deliveries and the Trophy Fish on the isle, T2 /
T3 rods as stages), the lesson re-homed and its guide off the boss bar, species homes on the new waters, the
`fishing_eldervale` teleport unlocked at the lesson's end, encounters off in the lesson (F10), the Eldermaw in its
own body, the Atlas › Fishing Isle book, the minimap sheet (`gen_minimap.py --fish`), remaining chat / banner /
particle lines at their source, export + graft + the live round (survey on the server first: the old schem's floor
is world y -42, so a cut above the mainland may not fit; then Mining's whole-chunk `swap.py` if nothing else stands
in those chunks), the pad's arc, the pack with the props, the config from `places.py`, mmo-c (only if its world
holds the old isle).

## 6. How to check without a server

The Bridge agent has no world and no server, and must not reach for one.

- **Java**: `mvn -pl AetherionFishing -am package` (and Items / Core where touched) with the tests;
  `PacketCloneGuardTest` (Core) stays green. CI `compile.yml` runs on every push.
- **HUD without a client**: `mvn -pl AetherionItems test -Dtest=HudSceneSamplesTest -Dhud.scenes=<file>` then
  `python AetherionItems/tools/hud_preview.py <file> <out> <client jar> --crop`.
- **HUD and pages in the real 1.21.1 client**: the ui-probe. Commit message with `[probe]`, push, then
  `bash ci/ui-probe/fetch-out.sh <sha12+>` -> `build/ui-probe-out/<sha12>/build/ui-probe/pages/`. `hud_*` pages are
  HudSceneSamplesTest scenes on a boss bar; `kit_*` are menus. A run takes about 10 to 15 minutes; the workflow keeps
  one pending run, so a newer `[probe]` push replaces an older pending one. If `fetch-out.sh` cannot decrypt, run
  `bash ci/ui-probe/new-key.sh`, commit the new public key, push with `[probe]` again. Display entities (lure fish,
  splashes) are not in the probe: say "only built".
- **The isle**: `python isle.py <out>`, `python check.py <out>`, `python views.py <out>`, `python places.py <out>`
  (numpy, Pillow, the 1.21.1 client jar and the compiled caster `cast`; all of this ran on Robb's PC in the Farming
  session, see `AetherionFarming/tools/isle/README.md` for the paths).
- **Props**: `python gen_world_props.py` checks the model rules (coordinates -16..32, rotations -45/-22.5/0/22.5/45).
- **Menus**: `render_title.py` (no client) and the probe's `kit_*` pages.
- **Waiting**: when you wait for a build or the probe, wait **inside your answer** (one command that sleeps and
  polls, e.g. `git ls-remote origin "refs/ui-out/<sha12>*"` every minute), never end the answer to wait. An ended
  answer leaves the Bridge blocked from pushing until Robb writes again.
- What only the live server can show (the isle in the world, the pad's arc, NPC bodies, how the fight feels with
  ping): say "only built" in the report.

## 7. Robb's hard rules (every one has been broken before; check your work against them)

1. **No vanilla villagers.** Every NPC is a FancyNpcs person with its own painted skin (`docs/npc/skins/paint_skins.py`,
   original pixel art; Core `CastSkins`, `FancyBody`).
2. **No vanilla title/subtitle text**, no NPC talk, quest status, quest-done, catch or craft lines in **chat**.
   `docs/UI_SYSTEM.md`'s zones decide where a thing goes; the place banner is for places.
3. **English by default, German only for a player who chose it** (`AetherServices.german(player)`, `Say.t`,
   `LangPack`). Never decide by the client's locale. Every new text has both forms; a display never mixes them.
4. **No vanilla particles.** Display effects only (Core `Vfx`, Items `DisplayVfx`, `LightPillar`).
5. **Vanilla fall damage** everywhere; the isle's edge and the Sky Eye kill.
6. **Real recorded sounds only, never synthesized** (the game's own sounds, `sounds_ui.json` events).
7. **No migrations before the beta.** When the angler profile or a data file changes shape, old data is wiped.
8. **Tunable numbers central**: config keys or the generator's constants, never magic numbers in code.
9. **All lamps are custom props**, no vanilla lantern or torch as light; no vanilla work blocks as scenery; every
   place on a path, twelve blocks between talking NPCs, nothing glows through walls.
10. **Our own builds**, drawn in code; nothing pasted from a download.
11. **The open_screen kick guard** (if a menu is touched): never `deepClone()` a packet, every OPEN_WINDOW rewrite
    uses `shallowClone()`, retitle through `InventoryVeil.retitle` / `PageMotion`; `PacketCloneGuardTest` stays green.
12. **Every new or changed resource-pack file must reach the served pack** through `build_served_pack.py` COPY.
    Careful: `textures/font/hud/*` and `font/hud.json` (the HUD's fonts), `textures/font/bar/*`, `sprites/hud/*` are
    **not** in COPY today (see `docs/uipass/HANDOFF.md`, rule 8); a minigame art change there must add them (after
    checking the live zip's versions) or it never ships. Check before each push:

    ```bash
    git diff --name-only origin/main -- AetherionItems/resourcepack | sed 's#AetherionItems/resourcepack/##' > /tmp/changed.txt
    python - <<'EOF'
    import importlib.util, sys
    sys.path.insert(0, 'AetherionItems/tools')
    spec = importlib.util.spec_from_file_location('b', 'AetherionItems/tools/build_served_pack.py')
    b = importlib.util.module_from_spec(spec); spec.loader.exec_module(b)
    for rel in open('/tmp/changed.txt').read().split():
        if rel.startswith('assets/') and not any(rel == c or rel.startswith(c.rstrip('/') + '/') for c in b.COPY):
            print('NOT IN COPY:', rel)
    EOF
    ```
13. **The grappling hook is a fishing rod**: no new input or cast logic may act on it (`GrapplingHookListener.isHook`).
14. **Robb is asked before big assumptions**: take the recommendations of section 0 only where he did not answer,
    and list every assumption in the report.
15. Work on your own branch, push after every step, never commit to `main`, never merge, never deploy, never touch a
    server. Never commit a key, host, password or port.

## 8. Not verified from the cloud

- What lies under and around the old isle in mmo-r's `world` (mainland, void, other builds), its lowest block, and
  so whether a graft cut above the mainland fits or a whole-chunk swap is needed.
- The live pad entries `origin_to_fishing` / `fishing_to_origin` (position, arc, landing height) and whether the
  landing in the live config still matches the repo default.
- What the live `isle-cast.yml` holds (NPCs moved by DEV anchors) and whether mmo-c's `world` holds the isle.
- Whether a cancelled REEL_IN keeps the bobber out on 1.21.1 Paper (matters only for a multi-click fight).
- Whether the PC's ui-probe key still matches `ci/ui-probe/out-key.pub`.
