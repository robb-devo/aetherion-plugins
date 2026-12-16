# Dungeons overhauled by Fable: our own hub, floors, monsters, bosses, gear and screens

State 2026-12-16 (cloud session, Opus, read-only scans of `main` 91a44ad and, after Robb widened the scope the same
afternoon, e7adf7d; Robb's answers to the widened decisions folded in at 15:45 CET as A12-A15; nothing built,
nothing live). This is the work order for **one Fable thread** that starts only
when Robb says so, **after the current Fable main-island thread is done**, and **before** the Foraging Isle run
(Robb: "Foraging kann erstmal warten"). Effort **high** (Robb). Nothing goes live in the Fable run; Opus runs the
live round afterwards.

Robb's words, the measure for everything below:

- 2026-12-16 10:52 CET (the first ask): a small **Dungeon Hub**, "da ist ja jetzt nur so eine kleine fliegende Insel,
  die null passt. Also da einfach auch ein kleines Dungeon Hub. Das kann ... eine kleine fliegende Insel sein, ein
  kleiner Keller oder whatever." And "dass wir alle Dungeons als unsere eigenen Dungeons nutzen ... für Floor 1
  hatten wir diese ganzen Räume, die sich unterschiedlich zusammenwürfeln. Also dann soll Fable auch quasi diese
  Räume nochmal überarbeiten und krass machen, weil das war ja mit Opus. Dann soll er quasi auch von Floor 2 und 3
  die Räume machen."
- 2026-12-16 15:12 CET: "Dungeons, brauchen ne Menge Arbeit. Daher evt 1 fetten fable thread. Auch gern, mit bossen.
  Und auch den Gegnern, Tools, grob die progression. Einfach mal alles, komplett general überholen und polishen."
- 2026-12-16 15:14 CET: "Fable dungeon startet erst, wenn aktueller fable thread done is. Was du machen kannst, is die
  dungeon prep für fable mit opus zu erweitern auf quasi alles. Auch wie items angezeigt werden, etc. Einfach mal
  alles neu und besser machen. Is ja alles echt alt. Ewig nich angefasst. Kern idee, darf bzw soll erhalten werden.
  Fable hat aber auch kreative freigabe. Lassen wir fable, das auf hoch machen. Dann sollte das passen. Foraging,
  kann erstmal warten."
- 2026-12-16 15:45 CET (his answers to D12-D23): "Bro nein, dungeons is was ganz eigenes. Empfohlen ab so t1-t2 gear.
  Dungeons haben ihre eigene progression. Daher ja dungeon gear und auch dungeon skills und alles." / "Jo klingt
  gut." / "Genau, aetherion haben wir auf Exile. Brauch was anderes. Fable darf gern auch so ausrasten, das die Arenen
  zerstört werden. Er soll uns zeigen, was er kann. Jeder Floor wird größer, schwerer und boss stärker." / "Joa mit
  Ausrüstung is ok. Er soll da aber nen wirklich gutes Konzept machen bzw das mies verfeinern das es bockt und
  passt." / "Rest passt so schon grob ja."
- His standing rules for every Fable build (2026-12-16 01:18 CET): furniture and objects (tables, benches ...) are
  **never** built from blocks, always props; work a lot and cleanly with props, but not so many that the server or
  the clients lag (combine small pieces into one prop, moderate cube and texture size, almost all static).
- His rule for overhauls (2026-12-09, after a boss round shipped only models): "overhaul everything" means **all of
  it** (for a boss: arrival, rite, attacks and their tells, phases, death, sounds, bar, arena); nothing shipped as a
  part with the rest called "next step"; check the result against his original messages before saying done.

The quality bar is the new main island Fable built before this run (branch `claude/mainisland`, or `main` once
merged) and, for monsters and bosses, the boss and Exile rounds Robb was "speechless" about.

Read in this order: this file; `TODAY.md` (what exists, the contracts, what today's dungeons break: sections 1-6 the
maps, 7-12 monsters, bosses, gear, loot, screens and the links into the rest of the game); `RESEARCH.md` (references,
scale, run systems, licences). Then the pipelines this run reuses: `docs/mainisland/PROGRESS.md` and
`AetherionHub/tools/mainisle/` (the kit, the Deepgate, the look), `AetherionTutorial/tools/isle/` (`nbt.py`,
`world.py`, `anvil.py`, `render.py`, the caster), `AetherionMining/tools/isle/README.md` (own isle, kit, swap),
`AetherionItems/tools/gen_world_props.py` (props), `BossEngine/tools/bossforge/` (bodies, `monsters.py`,
`exile_kits.py`, `props.py`, `tools3d.py`, `weapons.py`), `AetherionItems/tools/gen_armor_art.py` (armour icons and
worn trims) and `AetherionItems/tools/hud_preview.py` (HUD screens without a client). The rules on screen and in the
bag: `docs/UI_SYSTEM.md` (law for anything on screen), `docs/ITEM_TOOLTIP_SPEC.md`, `docs/COMBAT_CURVE.md` (tiers,
the damage rule, the tables and tests every number goes through), `docs/journal/STRUCTURE.md` (the menu look).

## 0. Decisions

Answered by Robb:

| # | Decision | Answer |
|---|---|---|
| A1 | Scope | a small Dungeon Hub; Floor 1's shuffled rooms reworked and made "krass"; the rooms of Floor 2 and Floor 3 made new |
| A2 | Whose maps | **all dungeons our own**: no bought or downloaded floor maps any more |
| A3 | Hub form | small; "a small floating isle, a small cellar or whatever" (D1 picks one) |
| A4 | Standard | the new main island; Robb's main-island words apply: "wie geleckt", a professional build team's level |
| A5 | Furniture | always props, never blocks (tables, benches, bunks, shelves, racks, crates ...) |
| A6 | Prop amount | many and clean, but no lag: small pieces combined into one prop, moderate cubes and textures, almost all static |
| A7 | Start | prep now; Fable starts only on Robb's word, **after the current Fable main-island thread is done** (15:14 CET) |
| A8 | Scope, widened (15:12 / 15:14 CET) | **the whole dungeon experience**: hub and floors as before, plus the bosses, the monsters ("Gegner"), the tools, roughly the progression, how items are shown, "einfach mal alles neu und besser machen"; everything is old and has not been touched in ages. "Tools" is read here as the dungeon weapons and what a player uses in a run (calling abilities, the gear station), plus the staff tools (`/dungeon` commands, bench, metrics); Robb can correct that reading |
| A9 | Core idea | **keep the core idea** ("Kern idee darf bzw soll erhalten werden"), with **creative freedom** for Fable (D12 says what the core is) |
| A10 | Effort | Fable on **high** ("Lassen wir fable, das auf hoch machen") |
| A11 | Order of the Fable runs | main island (running) -> **this dungeon run** -> Foraging later ("Foraging, kann erstmal warten") |
| A12 | Progression (15:45 CET, **replaces D13**) | "dungeons is was ganz eigenes": the dungeons are a branch of their own with **their own progression** (dungeon gear, the Dungeon skill and its tree, "und alles"), not floors pinned to stages of the overworld curve; **recommended entry with about T1-T2 gear** ("Empfohlen ab so t1-t2 gear"). How the run turns that into a ladder: section 0b |
| A13 | Bosses (15:45 CET, **D16 taken** with this on top) | Floor 3 needs a boss of its own: "aetherion haben wir auf Exile. Brauch was anderes"; Fable may go all out, **arenas may be destroyed** in the fight ("Fable darf gern auch so ausrasten, das die Arenen zerstört werden. Er soll uns zeigen, was er kann"); **every floor bigger, harder, and its boss stronger** than the one before |
| A14 | Gear (15:45 CET, **D17 / D18 taken** with this on top) | "Joa mit Ausrüstung is ok", but the gear needs **a really good concept, refined hard until it is fun and fits** ("nen wirklich gutes Konzept machen bzw das mies verfeinern das es bockt und passt"): section 0b |
| A15 | Everything else | "Jo klingt gut", "Rest passt so schon grob ja": the other recommendations stand (D12, D14, D15, D19-D23; D1-D11 were never answered one by one, so their recommendations stand too); Fable's creative freedom (A9) still applies |

Open (the run takes the recommendation for every point Robb has not answered and **says in its report which**):

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D1 | **Hub: form and place** | a) **an undercroft at the foot of the Deepgate**: the main island's Scholars' Hall already has the Deepgate (stairs down into the dark behind a grille, Rook in front); you walk down on mmo-r and arrive on mmo-d at the bottom of the same stairs, in a vaulted hall under the capital; b) a small floating isle in the sky; c) keep today's isle and polish it | **a)**. Robb named a cellar as an option, the main island already sends players *down* there, and the hop to mmo-d then feels like walking on, not like a teleport. An enclosed hall needs no sky, no underside and few chunks |
| D2 | **Hub: what is in it** | a) small and clear: arrival stairs (and the way back up = the return), the Dungeon Keeper and the Dungeon Scribe with real stages, **three floor doors** (one per floor, each in its floor's look, room for a party of four in front), a gathering place with benches; since the scope grew: the **gear station** (D19, Robb's parked "second anvil" for Dungeon Cores) and a **records wall** that shows real records (D21); b) a bigger hub with shops and more NPCs | **a)**. Robb said "klein". The three doors make the floors visible before the menu and show which floors a player has opened (D14); the leader starts from the Keeper |
| D3 | **Floor themes** | a) keep the three identities and names: Floor 1 **the Warden's Prison**, Floor 2 **Frostbound** (a frozen fortress or glacier halls), Floor 3 **the Throne of Ashes** (ash, ember and void); each made our own and much stronger; b) new themes | **a)**. Names, bosses, loot (Cores I/II/III, relics), menus and the story bible already use them; the gain is in the rooms |
| D4 | **Floor 1 rework** | a) a **new generator** and all rooms built new; today's 23 titles and ideas (Panopticon, Drowned Cistern, Listening Hall ...) are a list to keep, merge or drop; b) clean up the 23 NBTs (swap beds, lamps, sculk and block furniture for props) | **a)**. The generator that made them (`gen2/build2.py`) is lost (not in the repo, not on the PC), the rooms break the rules everywhere (`TODAY.md` section 2) and Robb wants them "krass": editing old NBTs by hand would stay at the old level |
| D5 | **Floor 2 and 3 structure** | a) **room floors like Floor 1**: own pool per floor, shuffled per run, gates, branches, a boss arena of their own; the downloaded Endless XL schematic and the Ashes world retire; b) one hand-made map per floor with today's "kill 75 %, then the gate" flow | **a)**. That is what Robb asked for ("von Floor 2 und 3 die Räume machen"); one system for three floors is also less code to keep |
| D6 | **Sizes and run length** | a) keep the classes 25 / 31 / 41 / 51; boss arenas sized for the boss's leash and body (starting sizes from today's bosses, the new bosses of D16 set the final ones): Floor 1 ~45-51 (Sentinel, leash 28), Floor 2 ~65-71 (Frostbound, leash 38, 5.4 tall), Floor 3 ~91-101 and open to the sky if its boss flies (today's Aetherion, leash 54); rooms per run 7 / 8 / 9 (tunable); pools of at least ~2.5x the rooms per run (about 18-20 per floor) so runs feel different; b) other numbers | **a)**. Proven sizes, the planner keeps working; the floors grow like Hypixel's (RESEARCH section 1). Fable may propose a new class (for example 61 for set pieces) in the masterplan if a room needs it |
| D7 | **Corridors, doors, gates** | a) Fable designs the joints too: a corridor kit per floor (one fixed gap per floor, for example 9, so a few straight corridor pieces fit every link; a variant or two with a small scene), door frames for the 5 x 4 mouths, a closed-door look for unused sides, and a **gate prop per floor** (portcullis, ice wall, ember veil) that the plugin animates instead of the red/lime glass (D23: Fable writes that code too); b) keep the plain runtime corridors and glass gates | **a)**. The corridors are half of what a player sees between fights; plain boxes with light blocks and stained glass would undo the rooms |
| D8 | **Room mechanics** | *Replaced by D21 since Robb widened the scope.* Rooms keep today's base (pads, waves on unlock, caches, mini-boss rooms, side branches) and get the run systems of D21; puzzle and trap rooms stay marks for later | see D21 |
| D9 | **Bosses and monsters** | *Answered by Robb (A8): in this run.* How: D15 (monsters) and D16 (bosses); the arenas are sized for the new bosses, not today's | in scope |
| D10 | **mmo-d's world** | a) the hub is a **new world** that replaces mmo-d's `world` whole (the old one backed up, then gone: no old capital copy, no Borderlands zone, no nether portal); b) graft the hub into today's world | **a)**. Robb's rule "no old trash"; mmo-d hosts dungeons only, so nothing else lives in that world |
| D11 | **Where and how it runs** | a cloud thread, Fable, effort **high** (A10), no budget cap unless Robb sets one; nothing on Robb's PC (everything is generated, compiled and previewed in the cloud; no survey needed). Order and the code split: D23 | **cloud, Fable high** |

Added when Robb widened the scope (15:12 / 15:14 CET); **Robb answered them at 15:45 CET** (A12-A15): D13 is replaced
by A12, D16 is taken with A13 on top, D17 and D18 with A14 on top, the rest stands roughly as recommended. The run
names in its report where it followed a recommendation and where it found a better answer; Fable has creative
freedom inside A9 and the answers above: where it finds a better answer than a recommendation, it may take it, and
says why in the masterplan.

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D12 | **What "the core idea" is** (A9) | a) these stay: instanced party runs (1-4, the leader starts at the Keeper, extra players scale the monsters); three floors of rising difficulty with the three identities (D3); rooms shuffled per run and cleared one by one behind gates; the Gate Warden's ready check; a boss at the end of every floor; **Reliquaries** that pay every player their own roll; **Dungeon Cores I / II / III**; the **callings**; the **Dungeon skill** and its tree. Everything else is free: look, monsters, bosses, gear numbers and model, item looks, menus, HUD, sounds, texts; b) a narrower core (only the room system) | **a)**. That is what a player would call "our dungeons" today; each piece has links into the rest of the game (`TODAY.md` section 12) that stay valid |
| D13 | **Where dungeons sit in the progression** | *Answered by Robb (A12): a branch of its own with its own progression, entry from about T1-T2 gear.* The first recommendation (one floor per stage of the overworld curve: Floor 1 for T3, Floor 2 for T5, Floor 3 for T6, drops T4 / T6 / T7) is **void**, and so is the T6-entry / T7-top sketch in `docs/COMBAT_CURVE.md` | **A12**, worked out as the dungeon ladder of section 0b |
| D14 | **Opening the floors** | a) Floor 1 open to everyone who reaches the hub; **Floor 2 after Floor 1 is cleared once, Floor 3 after Floor 2** (every member of the party; the Keeper and the floor's door say who has not); the recommended gear shown at the door and in the menu (A12: Floor 1 from T1-T2 gear, the later floors by the step of the dungeon ladder, section 0b); no level gate; b) gates by Dungeon level or account level; c) no gates (today) | **a)**. One clear step per floor that every player understands, nothing invented on top; the floor boss stays the real gear check (Robb's damage rule: wrong gear = few blows) |
| D15 | **Monsters** (A8 "Gegnern") | a) **own bodies for every dungeon monster** (bossforge `monsters.py` + Wardrobe, like the 15 overworld kinds; own thrown models), a **roster per floor** of about five kinds: a melee grunt, a ranged one, a brute, a caster or support, and the room's **Warden** (mini-boss with two or three moves and tells); every kind one readable move; nameplates like the overworld's (tier colour, name, HP, what it does), not HP in the name tag; numbers in one table per floor, set on the dungeon ladder (A12; each floor harder than the one before, A13: trash of Floor 2 no longer stronger than Floor 3's); b) keep vanilla bodies with name tags | **a)**. Robb asked for the enemies explicitly; the overworld already has the look, the dungeons are the last place with vanilla zombies and husks |
| D16 | **Bosses** (A8 "mit bossen") | a) **three floor bosses with the whole package** each, built like the Exile bosses: own body, an arrival (the Gate Warden's room or the arena's door), at least three attacks with their tells in own models, phases with a turning point, a death, own recorded sounds, an own bar plate, `FightSky` / arena light; numbers on the dungeon ladder (A12, section 0b: a `BossCurve` entry, a `BossDamage` reference set for the ladder's gear, damage by gear, only a few fixed-% attacks); each floor's boss stronger than the last (A13); names may stay where they fit (the Sentinel; the Frostbound as a frost creature, **no snowman**); **Floor 3 gets a boss of its own** (the code already calls that fight "the Ashen Sovereign"), so the Exile finale's Aetherion stays unique and untouched; the two Floor 3 elites become room Wardens or go; b) rework today's three (husk, snow golem, the finale's dragon) | **a), answered by Robb (A13)**: taken; Floor 3 a boss of its own ("aetherion haben wir auf Exile. Brauch was anderes"), and Fable may go all out, arenas that break included. Robb's own rule for a boss overhaul lists exactly these parts |
| D17 | **Callings** (party roles) | a) keep the **five callings carried by the armour set** (Tank, Assassin, Soldier, Healer, Shaman), each with **one clear job in a party, one active ability a player sees and uses, and a set bonus**, redone with own looks and effects; **every calling on every floor's tier** (today T2 has only three and T3 another three); b) Hypixel style: a calling picked per run in the lobby, independent of the gear; c) drop the callings | **a)**. Part of the core (D12) and of the vestige -> attune loop; "gear decides" is Robb's combat rule. Fable may argue for b) in the masterplan if a) does not play well, but must say why |
| D18 | **Dungeon gear and its power** | a) keep the idea (dungeon gear is at its strongest inside dungeons, Cores raise it) but as **one rule**: inside, each floor's gear is the step of the dungeon ladder (A12, section 0b) that the next floor is built for, Cores step it up; outside, one fixed share, placed against the overworld tiers; gear levels stay only if they read clearly; all numbers in one table with tests (like `BossGearBalance`, `CombatCurveTest`); b) one power everywhere (dungeon gear = normal gear of its tier) | **a), answered by Robb (A14)**: taken, with a really good concept refined until it is fun and fits (section 0b). Keeps what makes dungeon gear worth farming while ending today's stack of multipliers (38 / 60 / 70 % outside, x1.08 / 1.22 / 1.40, +1 % a level) that no player can read |
| D19 | **Where gear is worked on** | a) **one gear station in the hub** (fills D2's alcove; Robb's parked "second anvil" for Dungeon Cores): a modelled workbench or smith where Cores are infused, relics identified, vestiges attuned and schematics read, in the menu kit, both languages; the right-click-on-the-item menus and the vanilla-anvil route go; b) keep right-click menus and the anvil | **a)**. Robb is rethinking the Core anvil anyway (UI pass 0d); one place in the hub is easier to find than right-clicking items, and it gives the hub a reason to come back |
| D20 | **Loot and how it is shown** (A8 "wie items angezeigt werden") | a) keep the Reliquaries (everyone rolls their own item, nobody takes another's), shown as **modelled chests with their own opening** (no vanilla chest block visible, no vanilla particles or sounds, no chat line: the find is a Feed note), the floor-end chest's quality set by the run's grade (D21); every dungeon item with a **real look**: weapons as 3-D models like the tool families (`tools3d.py`), armour icons and worn trims in the armourpixel style Robb liked, Cores, relics and schematics as own icons; tooltips by `docs/ITEM_TOOLTIP_SPEC.md` with the dungeon value as a clear block of its own instead of `+10 (+32)` suffixes; one clear table per floor in config; b) Hypixel-style paid chests at the end | **a)**. Paying coins for chests would be a sink Robb never asked for; the reveal is the moment a run is remembered by |
| D21 | **The run around the fight** | a) a short set: a **grade** at the end (time, rooms, secrets, deaths; S to D) that raises the floor-end chest and goes onto the hub's **records wall** (best time and grade per floor and party); **secrets** (a few hidden caches, levers or cracked walls per floor, never needed to finish); **deaths**: no item loss, the fallen player waits as a shade and comes back at the next cleared room (the Healer brings them back sooner); **one shrine per run** that blesses the party until the end; puzzle and trap rooms as marks for later; b) today's mechanics only | **a)**. "Alles neu und besser machen"; each part is small and proven elsewhere (`RESEARCH.md` section 6) and gives a run a story and a reason to play it well |
| D22 | **Screens, map and menus in a run** | a) by `docs/UI_SYSTEM.md`: the Goal bar says what to do now (rooms left, then the boss), Side cards show the party (name, calling, alive or fallen) and the run clock, the Feed carries finds and loot; the **floor map in the compass** (the run's rooms as minimap tiles, coloured as they clear) instead of the vanilla map in slot 9 and the map menu; Keeper, Scribe and gear station menus on the Journal leaf in both languages; arrival, boss and end as caption plates; nothing in chat; no glowing outlines; b) keep the bar text, the map item and the chest menus | **a)**. These are the rules every other part of the game was brought to in the UI pass; the dungeons are the oldest screens left |
| D23 | **Who writes the code, and the order** | a) **Fable writes the Java too** (Dungeons, Items' dungeon gear, BossEngine for bosses and monsters, the HUD parts), on its branch, compile and tests green, nothing live; the order is a **vertical slice**: research and masterplan for everything -> kit and checks -> hub -> **Floor 1 complete** (rooms, corridors, gate, monsters, Warden, boss, loot, screens, its gear) -> Floor 2 -> Floor 3 -> gear, items and progression across all floors -> polish; `PROGRESS.md` after every step; Opus does the live round; b) Fable designs and generates, Opus writes all Java afterwards (the split of the first prep) | **a)**. With bosses, monsters and systems in scope, the design lives in the code (Fable built the boss bodies and the Fishing cast in Java before); the slice means that if the weekly budget runs out after Floor 1, players still get one floor that is new from the door to the loot, and Opus continues from `PROGRESS.md` |

## 0b. The dungeon ladder (A12, A13, A14)

Robb's answers make the progression a design task of its own: the dungeons are "was ganz eigenes", entered with about
T1-T2 gear, climbed with dungeon gear, the Dungeon skill "und alles", and the concept has to be "mies verfeinert"
until it "bockt und passt". Fable designs it in the masterplan (section 4, step 1) and proves it with numbers before
it builds the gear. What the concept has to answer, with the starting points this prep found:

| Question | Starting point (Fable decides and says why) |
|---|---|
| **Entry** | a party in T1-T2 gear (Simple from Morningbell, Combat I; the boosters a young player has) clears Floor 1 with effort and a few deaths; the door and the Keeper say so. This also keeps the old links true: every T5 gathering tool needs a Dungeon Core I, which a mid-game gatherer can now earn |
| **The rungs** | Floor 2 is built for a party in Floor 1's dungeon gear, Floor 3 for Floor 2's gear with Cores; each floor bigger (more rooms, larger arenas), harder (monsters) and with a stronger boss (A13). Each floor boss's `BossDamage` reference is set for the ladder's gear, so `BossHits.byGear` judges a player by the step they bring |
| **Overworld gear inside** | one rule for how much it counts in a run (for example: it counts up to the entry step, so an Exile-geared player still climbs the ladder; or the dungeon gear's inside bonus outgrows it by Floor 2). Either way readable in the tooltip and the Status page |
| **Dungeon gear outside** | one share, placed in a table against the overworld tiers of `docs/COMBAT_CURVE.md`, so dungeon gear is a path of its own and not a skip of the overworld ladder (or the concept argues otherwise) |
| **The second rail** | the Dungeon skill and its tree (today +0.2 Defense a level inside and five chest nodes): what a level and a node give must be felt in a run; dungeon levels as a gate only if the concept needs one (D14 recommends none) |
| **Cores I / II / III** | where each drops on the ladder and what it does, told plainly; Core I in the T5 tools and Core III in the Aetherion Summons stay valid or are re-pointed on purpose |
| **The callings** (D17) | every calling on every rung; what changes from rung to rung besides numbers (the ability grows, the set bonus deepens, the look changes) |
| **Proof that it is fun** | a calculator like BossEngine `CombatCurveReportTest`: blows to kill and fight time per floor boss, per party size and per gear step; the bench runs (section 6) for room times. The concept is done when every new piece shows in the fight time, no rung is dead or skippable, and a fresh party feels Floor 1 as a challenge, not a wall |
| **The combat curve** | its section "Room for the dungeons" (T6 entry, T7 top) is void: rewritten to describe the ladder beside the curve with its entry at T1-T2, plus what T7 is now (today the Aetherion set, which stays with the Exile finale); `CombatCurveTest` and `CombatCurveReportTest` follow |

## 1. The task in one paragraph

Make Lullvane's dungeons new from the door to the loot, as our own, keeping the core idea (D12): a small Dungeon Hub on
mmo-d at the foot of the Deepgate (D1, D2), three floors of hand-crafted rooms that the planner shuffles into a new
run every time (Floor 1 the Warden's Prison built new, Floors 2 and 3 as new room floors replacing the downloaded
maps), their corridors and gates; the **monsters** of every floor in own bodies with readable moves (D15); **three
floor bosses** with the whole boss package, each floor bigger, harder and its boss stronger (D16, A13); the
**callings, the dungeon gear and its numbers** as the dungeons' **own progression**, entered with T1-T2 gear and
refined until it is fun (A12, A14, section 0b; D14, D17, D18); the **gear station** (D19); the **loot**, its
reveal and **how every dungeon item looks** in the hand, the bag and the tooltip (D20); the **run around the fight**
(grade, secrets, deaths, shrine, records; D21) and **every screen** of a run (D22). Every room is a set piece that reads
from its door, plays well for a party of four, works in all four rotations and tells what happened there; lamps and
furniture are our props. Output: generators with previews, room NBTs and pool files, the hub world, the props, the
models and icons, the Java on its branch with tests, config drafts, `PROGRESS.md` and `OPUS.md` for the live round.
Not live.

## 2. What has to come out

### 2a. The hub (D1, D2)

| Must | Notes |
|---|---|
| **Arrival** | the party arrives at the foot of stairs that match the Deepgate's (materials and width from `civic.py` `library()` on `claude/mainisland`), looking into the hall; mark `arrival` (x, y, z, yaw) |
| **The way back** | walking back up the stairs (a trigger box near the top under a grille) is the return to mmo-r; mark `return_box`. No nether portal, no vanilla portal blocks |
| **Dungeon Keeper** | a stage (section 2d) where the leader opens the floor menu (D14, D22); a desk, ledger or map table as props; mark `stage keeper` |
| **Dungeon Scribe** | a stage at a reading desk with the floors' charts (props), 12 blocks or more from the Keeper; mark `stage scribe` |
| **Three floor doors** | one monumental doorway per floor in that floor's look (prison iron and stone, frost, ember and ash), with room for four players in front; each door shows whether its floor is open for the player (D14) and opens when the party's run starts; marks `door_f1..f3` |
| **Gathering** | benches (props) and space for a few parties; readable at a glance where to go |
| **Gear station** | Robb's parked "second anvil" for Dungeon Cores, grown into the place where dungeon gear is worked on (D19): a modelled smith's bench or anvil with its NPC or its own menu; mark `stage station` |
| **Records wall** | best time and grade per floor (D21), drawn on the wall (text displays or a painted board the plugin updates); mark `records_wall` |
| Size | small: about 64 x 64 inside, one or two levels, enclosed (no sky needed), every corner with a reason; props about 300 at most |

### 2b. The floors (D3-D8)

| | Floor 1 · The Warden's Prison | Floor 2 · Frostbound | Floor 3 · The Throne of Ashes |
|---|---|---|---|
| Who (A12, 0b) | entry with T1-T2 gear (Simple, Combat I); drops the first rung of dungeon gear and Core I | built for a party in Floor 1's dungeon gear; drops the second rung and Core II | built for Floor 2's gear with Cores; drops the top rung and Core III |
| Identity (D3) | a prison of the old crown: cell blocks, yards, the warden's machinery, chains, damp | a fortress the frost took: ice in the masonry, frozen halls, cold light, snow drifting through cracks | ash and ember under a void sky: a burnt court, slag, obsidian and gold, a throne |
| Pool (D6) | about 18-20 rooms: 1 lobby, ~8 small, ~5 medium, ~3-4 large, ~2 huge, 1 boss | about 18 | about 18 |
| Run | 7 rooms, 2 branches (today) | 8 rooms, 2 branches | 9 rooms, 3 branches |
| Boss arena | the Warden's Throne, ~45-51 (today's Sentinel: leash 28) | ~65-71 (today's Frostbound: leash 38, 5.4 tall) | ~91-101 (today's Aetherion flies, leash 54); sized for Floor 3's own boss (D16) |
| Mobs today (D15 replaces them) | walker (zombie), archer (skeleton), brute (husk), Chamber Warden (wither skeleton x 1.45) | same, archers are strays | walkers are endermen; elites Chainwarden and Cinder Herald |

Each floor gets: its palette and light colour, its corridor kit and gate prop (D7), its lobby with the Gate Warden's
stage, rooms with roles (ordinary fights of three sizes, mini-boss chambers, side rooms that pay for the detour,
marked spots for later mechanics, D8), and a boss arena with a clear entrance and the exit behind it.

### 2c. The room contract (what the plugin can read; the reader is extended to match, D23)

- **Template** = one vanilla structure NBT (`size`, `palette`, `blocks`, `entities: []`), **square**, floor at local
  y 0, x east, z south. Templates larger than 51 may be split into tiles the plugin pastes one per tick (say so in
  the pool entry: `tiles`), so a pre-build never holds the server long (one template per tick today).
- **Door mouths**: centre of a side, **5 wide x 4 high** above the floor (keep it, or change it for a whole floor and
  say so); the mouth's cells free of everything. An unused side is filled by the plugin with the floor's wall
  material up to 6 high (`sealGaps`), so every door frame must also look right **closed**: design that look and
  name the fill block per floor (`seal:` in the pool).
- **Rotation**: the planner turns rooms in quarter turns; every room must look right in all four (check renders).
- **Pads** (mob spawns): on walkable floor with at least 3 blocks of headroom, never inside props or barriers, at
  least ~6 blocks from every door mouth, spread over the room; [x, z] or [x, z, dy] for decks and balconies. Small
  ~8-10, medium ~10-12, large ~12-15, huge ~14-18.
- **Loot anchor**: a free floor cell for the Reliquary (about 3 x 3 clear, a little stage for it is welcome).
- **Lobby**: `spawn` (party spawn) and `warden` (the Gate Warden's stage: x, z, yaw) instead of today's hard-coded
  "centre, 2 east". **Boss**: `boss` (spawn spot; today the centre) and the side of the `exit`.
- **Props**: per template a list in template-local coordinates, WorldDecor's fields (`cmd`, `x`, `y`, `z`, `yaw`,
  `scale`, `lift`), in a file beside the NBT (`<id>.props.json`). Light and collision are real blocks in the NBT
  (a light block in every lamp, barriers where a prop must block). The plugin turns them with the room.
- **Marks**: named spots or boxes; `secret` and `shrine` are used in this run (D21), `trap` and `puzzle` stay for later.
- **Pool file** per floor, `structures/floor<N>/pool.yml`, **version 3** = today's fields (`TODAY.md` section 2) plus
  `floor`, `seal`, `corridor` (the floor's corridor pieces and the fixed gap), `gate` (the prop's cmd and how it
  opens), and per template `spawn`/`warden` (lobby), `boss`/`exit` (boss), `props`, `tiles`, `marks`. Write the
  format down in the generator's README; the reader in `FloorOnePool` (made per floor) matches it.

### 2d. The details that make it look like a professional build

From `docs/mainisland/HANDOFF.md` section 2b, made for dungeons; `check.py` checks what can be checked.

- **Readable fights.** A room reads from its door; cover and height to play with; nothing that traps a player or a
  mob by accident (holes a mob falls into and never comes out, ledges nobody can reach to finish a room: a room is
  only cleared when every mob is dead). Every pad reachable on foot from every door mouth.
- **Storytelling** in every room and corridor: what happened here (a breakout, a flood, a feast left standing, the
  frost taking a guard at his post), told with props and composition, not scattered noise.
- **Furniture and lamps are props** (A5): bunks, tables, benches, shelves, racks, chains, cages, braziers, chandeliers,
  ice lanterns, ember bowls. No vanilla light blocks as light (lanterns, torches, candles, sea lanterns, shroomlight,
  froglights, glowstone): our lamp props with a light block inside; nothing glows through walls.
- **Nothing out of place**: no beds (respawn points), no vanilla containers or work blocks as scenery (barrels,
  furnaces, anvils, grindstones, cauldrons, lecterns: their props instead), no sculk sensors or shriekers (they act),
  no fire, campfires, lava or magma that burn or hurt by accident, no flowing water that pushes a fight around unless
  it is the room's idea and checked, no unsupported sand or gravel, no spawners. The block audit lists every block id
  with its count and fails on anything not allowed.
- **NPC stages** (hub, lobbies): our talk UI needs about 7 wide by 4 high of open air on the player's side, 3-5
  blocks of free floor in front and a ceiling at least 4 above the NPC's feet; twelve blocks between talking NPCs.
- **Prop budget** (A6), counted per room and per run: small about 60, medium 90, large 130, huge and boss 180, a whole
  run about 900 with corridors; the hub about 300. Several runs and two pre-built worlds can stand on mmo-d at once.
  Say the numbers in the report.
- **Words**: place and room names in English (proper names, rule 3); every other line a player reads in English and
  German (2j).

### 2e. Monsters (D15)

| Must | Notes |
|---|---|
| **Roster per floor** | about five kinds each (melee grunt, ranged, brute, caster or support, the room Warden), each fitting its floor's story (prisoners and turnkeys; the frozen garrison; ash-born and void things); every kind one readable move with a tell a player learns in one fight; the Warden two or three |
| **Bodies** | own models through bossforge `monsters.py` and the Wardrobe (rules learned in round monsterlook: silhouette first, 3-9 parts, less speckle; never drop or rename a part that is live); own thrown models (no vanilla arrows); no vanilla flash at spawn; dungeon worlds are void and never saved, so bodies must survive chunk pinning and the warm pool (`TODAY.md` section 1) |
| **Nameplates** | the overworld style (tier colour, name, HP, what it does), not HP written into the name tag |
| **Numbers** | one table per floor (HP, damage, armour, speed, party scale), set on the dungeon ladder (A12, section 0b); every floor's monsters stronger than the floor before (A13; today Floor 2's trash beats Floor 3's); dungeon monsters keep dropping nothing (the Reliquaries are the loot) unless D21's secrets or shrine say otherwise |
| **Placement** | pads per room class as in 2c; waves on unlock stay; the Warden in its mini-boss rooms; the counts per room class are tuned so a party of four clears a medium room in about a minute (Fable checks with the bench, section 6) |

### 2f. Bosses (D16)

Each of the three floor bosses gets, in this order of importance: **body** (own model, BossBody bones, moves),
**arrival** (how the fight begins: the arena's door, a rite or a fall from above), **attacks** (at least three, each
with its tell in own models, `Vfx` / `DisplayVfx` / `WeaponVfx`, never vanilla particles), **phases** with a turning
point, **death**, **sounds** (recorded only; new ids in `SOUNDS.md`, section 3), **bar plate** (`BarChrome.plate`, its
own glyph), **arena** (`FightSky`, the arena's light, `BossGrounds` keeps animals and pets out), **numbers** on the dungeon
ladder (section 0b: a `BossCurve` entry: tier, health, strength; a `BossDamage` reference set for the ladder's gear;
damage by gear, only dodge attacks with `BossHits.fixed`; party scaling), **loot** through the Reliquary of D20.
Floor 3's boss is new (D16; Robb: "aetherion haben wir auf Exile. Brauch was anderes"); the Exile finale keeps
`dungeon_aetherion` as it is. The Sentinel's and the Frostbound's names may stay; their bodies and fights do not.

Robb's answer (A13) raises the bar: "Fable darf gern auch so ausrasten, das die Arenen zerstört werden. Er soll uns
zeigen, was er kann." Arenas that change in the fight are welcome (pillars that fall, floors that give way, a phase
that opens the room to the sky or the void), as long as every blow stays readable and nobody falls out of the fight
by surprise. Whatever breaks must be whole again for the next run: today `DungeonWarmPool` reuses persistent worlds,
so destruction is displays and block changes the plugin undoes, or the arena is pasted fresh per run. Each boss is
stronger than the one before, and each arena bigger (D6).

### 2g. Callings, gear and progression (A12, A14, D14, D17, D18, D19)

| Must | Notes |
|---|---|
| **Placement** | the dungeons' own ladder (A12, section 0b), entry with T1-T2 gear; the floor gates (D14) with the Keeper, the doors in the hub and the Journal saying what is open and what gear each floor wants; `docs/COMBAT_CURVE.md`'s "Room for the dungeons" (T6 entry, T7 top) rewritten as the ladder beside the curve, and its tests to match |
| **Callings** | five, each with one job, one ability (own effect, own sound, cooldown in the Status cooldown rows), a set bonus; every calling on every floor's tier (D17) |
| **Gear** | per floor a full set per calling and the weapons (`DungeonWeaponKind`: sword, bow, wand, maul, staff), names and lines of story per floor; the power rule of D18 in one table with tests, refined until it is fun (A14, section 0b); Cores I / II / III kept and their effect told plainly |
| **Gear station** | in the hub (D19): infuse, identify, attune, read schematics; menus on the Journal leaf; the vanilla-anvil route and the right-click menus removed |
| **Dungeon skill** | its level bonus and tree nodes checked against the new loop (chest nodes still meaningful with D20/D21) |
| **Links** | everything in `TODAY.md` section 12 keeps working or is re-pointed on purpose (Core I in the T5 tools, Core III in the Summons, Rook's lesson, the Boss Journal, the Path ladder) |
| **Old items** | pre-beta rule "no migrations": old dungeon gear may simply be wiped or replaced; say what happens to it in `OPUS.md` |

### 2h. Loot and how items are shown (D20)

| Must | Notes |
|---|---|
| **Reliquaries** | modelled chests per kind (room, Warden, boss, the floor-end chest by grade), their own opening (lid, light, the item rising, a recorded sound), no vanilla chest block in sight, no vanilla particles, no chat line; each player's own roll; the find as a Feed note |
| **Tables** | one per floor and chest kind, in config, with the share of each kind; Floor 1 pays what the mid game needs (Core I for the T5 tools) |
| **Item looks** | dungeon weapons as 3-D models (generator like `tools3d.py`), armour icons and worn trims through `gen_armor_art.py` (the 16 x 16 style Robb liked for armour; the 16 x 16 redraw of tools and items was rejected, so items keep detail), Cores, relics, schematics as own icons; every new model and texture reaches the served pack (rule 16) |
| **Tooltips** | `docs/ITEM_TOOLTIP_SPEC.md`: one stat block; the dungeon value as a small block of its own ("In dungeons: ...") instead of the `§d(+32)` suffix on every line; calling, ability and set bonus short; both languages |

### 2i. The run on screen (D21, D22)

| Moment | Must |
|---|---|
| Choosing | the Keeper's menu on the Journal leaf: floors with their state (open, cleared, best grade), party, start; both languages |
| Arrival | a caption plate with the floor's name; the Gate Warden's ready check as talk, not chat; no wall signs |
| During | Goal bar: rooms left, then the boss; Side cards: party (calling, alive or fallen) and the clock; Feed: finds; the floor map in the compass (tiles per room, cleared rooms coloured) |
| Rooms | gates open with the gate prop (D7) and a sound, no glass, no glowing outlines |
| Death | shade, back at the next cleared room or brought back by the Healer (D21); no item loss |
| Boss | arrival, bar plate, death as in 2f |
| End | the grade and time on a card, the floor-end chest, the way out (a modelled exit, no nether portal); the records wall in the hub updated |
| Texts | every player-facing line in English and German (`UI_SYSTEM.md` rule 7); nothing in chat |

### 2j. Sounds and words

- Recorded sounds only (rule 6). The ElevenLabs route is blocked in the cloud: use recorded stand-ins already in the
  pack (round ownfx did this) and write every new sound the dungeons need into `docs/dungeons/SOUNDS.md` (id, length,
  what plays it, an English prompt) in the format of `/mnt/project-files/sounds/SOUND_LIST_2026-12-13.md`, so the next
  sound run generates them.
- Names and lines (rooms, monsters, bosses, items, NPC talk) in English and German, written for the reader, short.

## 3. The pipeline

- **Where**: the generator in `AetherionDungeons/tools/dungeon/` with its own README (like the isles'): a kit
  (walls, piers, vaults, arches, stairs, galleries, cells, ice and ash variants), one module per floor and one for the
  hub, a structure-NBT writer (`AetherionTutorial/tools/isle/nbt.py` writes and reads NBT), the pool writer,
  `check.py`, `views.py`. The prop family in `AetherionItems/tools/` (a `dungeon_props.py` beside `farm_props.py`,
  registered in `gen_world_props.py`), codes **9000-9399** (main ends at 8567; the main island takes 8600+, the
  Foraging handoff 9400-9599; check `AetherionItems/tools/gui_icons.json` on `main` and open branches first).
- **The hub** is a world: region files written with the Morningbell toolkit (`world.py`, `anvil.py`), its
  `decor.json`, and `hub.json` with the marks (2a). The live swap of mmo-d's world is the Opus round (D10).
- **Monsters and bosses**: `BossEngine/tools/bossforge/` (`monsters.py` for the dungeon roster, `bodies.py` /
  `bossforge.py` or the Exile kit style of `exile_kits.py` for the floor bosses, `props.py` for their modelled
  attacks); custom model codes from the registries the tools keep (`codes.json`, `prop_codes.json`, the boss-body
  range; never reuse a live code). Fight code in BossEngine (`instance/` directors, the rite kit `instance/rite`,
  `combat/BossCurve`, `combat/BossDamage`, `hud/BossBarHud`); monster looks in Items `world/MonsterLooks`.
- **Items**: weapons as 3-D models with a generator in the style of `bossforge/tools3d.py` (rules in
  `docs/items/TOOL3D_EXTEND.md`: no coplanar faces); armour icons and worn trims through
  `AetherionItems/tools/gen_armor_art.py`; icons and new menus' art through the existing generators; every file into
  `build_served_pack.py` COPY (rule 16).
- **Java** (D23): Dungeons (`instance/`, `menu/`, `npc/`, `hub/`, `bridge/`), Items `dungeon/` and `item/DungeonCore*`,
  BossEngine, Core only where a shared kit needs a small addition. Build: `mvn -q -pl <modules> -am package`. The
  cloud cannot reach the Paper and EngineHub Maven repositories; the coordinator's prompt names the ready archive of
  those artifacts for `~/.m2` (Maven Central works). No Paper server runs in the cloud; CI's `compile.yml` is the
  referee, the UI probe (below) is the one place a real server and client run.
- **Previews in the cloud**: the Morningbell caster (`gcc -O2 -fopenmp -o cast cast.c -lm`) and a 1.21.1 client
  assets jar (`MC_CLIENT_JAR`; `docs/mainisland/HANDOFF.md` section 3 says how to build it from GitHub's
  InventivetalentDev/minecraft-assets). Per room: a view through each door, an iso view in all four rotations, a top
  view with pads, loot and marks drawn in. Per floor: **a whole sample run**, stitched with a Python copy of the
  planner (`FloorOnePool.planWith` is deterministic and has no Bukkit calls), from above and walked through. Bodies
  and items: the bossforge previews. Screens: `AetherionItems/tools/hud_preview.py` (HUD scenes) and the CI **UI
  probe** (`.github/workflows/ui-probe.yml`, `[probe]` in a commit message: a Paper 1.21.1 server and a real client
  draw the menu pages and HUD scenes), which may be extended to show a dungeon item, a monster or a room for real.
- **Status pictures** to `/mnt/project-files/dungeons/status/` and into the thread.
- **Sounds**: `docs/dungeons/SOUNDS.md` (2j).

## 4. The run, step by step

Push after every step to branch `claude/dungeons` (from `origin/main`); every step leaves something usable and is
finished before the next begins. Keep `docs/dungeons/PROGRESS.md` current after every push (done, next, how to resume,
open problems). Post a short note with pictures in the thread after steps 1, 3 and each floor, and in between when
there is something to see. Helper agents are allowed where they raise quality; one mind keeps the masterplan. The
order is a vertical slice (D23): Floor 1 is finished as a whole experience before Floor 2 starts.

0. **Research**: read `TODAY.md`, render today's 23 Floor 1 rooms and note what works (`docs/dungeons/ANALYSIS.md`);
   play through today's run in code (planner, encounters, loot, gear loop) and list what a player sees and feels;
   study the main island's look and the Exile bosses; references of your own (`RESEARCH.md` is a start), a short
   build list for Robb if public builds would help (RESEARCH section 4).
1. **Masterplan** (`docs/dungeons/DESIGN.md`, rough pictures, then straight on): the decisions taken; the hub's plan;
   per floor the identity (palette, materials, light colour, sound mood, vertical language), the room list with role,
   class and door set, the corridor kit and gate, the monster roster with each kind's move, the boss with its
   attacks and phases, the arena and how it breaks (A13); the callings with job, ability and set bonus; the dungeon
   ladder and its power table with the calculator's numbers, refined until every rung is felt (A12, A14, section 0b);
   the loot tables; the run systems (D21) and every screen of a run (D22); the pool format v3 (2c); the prop family
   and its budget; the order of work below with what each step delivers.
2. **The kit and the checks**: NBT writer, kit, `check.py` (block audit, door mouths open and 5 x 4, closed-door look,
   pads with headroom and reach, loot anchor free, stages free, prop budget, all four rotations), `views.py`, the run
   stitcher; the Java skeleton the floors share (pool v3 reader per floor, room props through WorldDecor, the gate
   prop, lobby and boss spots from the pool).
3. **The hub**, complete: world, props, marks, Keeper, Scribe, gear station, records wall, check green, previews.
4. **Floor 1, complete as a whole experience**: every room, lobby, boss arena, corridors and gate, pool v3; its
   monster roster and Warden in own bodies; its boss with the whole package; its Reliquaries and loot table; its gear
   of every calling and its looks; the run screens and systems (grade, secrets, deaths, shrine, map in the compass);
   three sample runs rendered; Java compiled and tested.
5. **Floor 2**, complete, the same way.
6. **Floor 3**, complete, the same way (its own boss, D16).
7. **Across all floors**: the gear station, Cores and the power table with tests; the floor gates; the
   `COMBAT_CURVE.md` dungeon section; the Dungeon skill's tree against the new loop; the links of `TODAY.md`
   section 12; old items' fate; the props family finished, the served pack COPY check (rule 16), budgets measured.
7b. **Detail pass** over everything: every room in all rotations, every joint, light at night under the shader's
   look, repeated patterns, stray blocks; every monster and boss move read from a player's distance; every tooltip,
   menu and screen in both languages; every line off chat.
8. **Config and report**: `AetherionDungeons/tools/dungeon/out/` (pool files, NBTs, props lists, hub world and
   `hub.json`, config drafts: arrival, return box, stages, tables); `docs/dungeons/SOUNDS.md`; a section in
   `docs/PROJECT_STATE.md`; `docs/dungeons/OPUS.md` = the list for the live round (section 5) with file names. List
   what is only built and never seen in a client. Check the result against Robb's messages (10:52, 15:12, 15:14, 15:45 CET) before "done".

With budget left: critical passes on the weakest room, monster or screen. Stop when the dungeons are as good as the
main island and the Exile bosses.

## 5. Left for Opus (after this run)

The live round: the hub world swap on mmo-d (backup, new world, NPCs on their stages, arrival and the return box),
the mmo-r gate moved onto the Deepgate (`hub-portal` to the main island's `deepgate` mark, after the main island is
live), the pack, the jars on every server that loads them (Dungeons on mmo-r and mmo-d; Items and BossEngine where
they run; Core if touched), bench runs on all three floors (`/dungeon bench`, `run-metrics.csv`), and retiring the
old: the Endless XL schematic, the Ashes world, the Lerfing pack, the legacy builders, `DungeonHubService`'s portal
and clutter code, old dungeon gear if D18 replaces it. Plus whatever `OPUS.md` lists as not finished (if the budget
ended early, the steps of section 4 that are left, from `PROGRESS.md`).

## 6. How to check without a server

`check.py`, renders in the game's light, sample runs stitched from the real planner logic, NBT files read back,
`gen_world_props.py`'s own checks, bossforge's previews and tests (`MonsterLooksTest`, body tests), the combat-curve
tests (`CombatCurveTest`, `CombatCurveReportTest`: blows and fight times per tier for the new bosses and monsters),
`hud_preview.py` and the UI probe for screens, `mvn -pl <modules> -am package` with tests (CI `compile.yml` runs on
every push). What only a client or a live server can show (mobs on pads, props in a pasted and turned room, gates,
a boss fight, a real run, how many entities three runs cost): say "only built" in the report.

## 7. Robb's hard rules (every one has been broken before)

1. **No vanilla villagers.** Every NPC is a FancyNpcs person with its own painted skin.
2. **No vanilla title/subtitle text**, nothing in **chat** (NPC talk, run status, discoveries).
3. **English by default**, German only for a player who chose it (never by client locale). Room and place names English.
4. **No vanilla particles.** Effects are display entities (Core `Vfx`, `DisplayVfx`, `LightPillar`).
5. **Vanilla fall damage**; no rescue rails.
6. **Real recorded sounds only**, never synthesized.
7. **No migrations before the beta**: old data and old maps are wiped, not carried.
8. **Tunable numbers central** (config, pool files or the generator's constants).
9. **All lamps are custom props** with a light block; no vanilla lantern or torch as light, no vanilla work blocks or
   containers as scenery, nothing glows through walls.
10. **Furniture and objects are props, never blocks** (A5), and props stay light (A6).
11. **Proportion**: nothing oversized without a reason; the hub small.
12. **Builds**: our own designs first; public builds only with a licence for server use (credited); downloads, bought
    maps and anything from Robb's PC never in this public repository; no hosts, keys, ports or server paths in it.
13. **No old trash**: what the overhaul replaces is gone after the Opus round (code, config, worlds, files, items).
14. Robb is asked before big assumptions: take section 0's recommendations only where he did not answer, and list
    every assumption in the report.
15. Own branch, push after every step, never commit to `main`, never merge, never deploy, never touch a server or
    Robb's PC.
16. Every new or changed resource-pack file must reach the served pack through `build_served_pack.py` COPY (the
    check snippet is in `docs/mainisland/HANDOFF.md` section 7, rule 16).
17. **"Everything" means everything** (Robb 2026-12-09): a boss is done when body, arrival, every attack with its
    tell, phases, death, sounds, bar and arena are done; a monster when body, move, tell, nameplate and numbers are;
    an item when model or icon, tooltip and both languages are. Nothing is called "next step" that Robb asked for.
18. **Boss damage by gear** (Robb 2026-12-09): armour, boosters and stats decide; no armour = one blow, good gear =
    you "munch him away"; only a few attacks take a fixed share (`BossHits.fixed`). Never a boss whose normal hits
    are a share of the player's own health.
19. **The UI zones** of `docs/UI_SYSTEM.md`: one goal on the right, what happened on the left, the middle empty,
    no vanilla title, subtitle or boss-bar look, no glowing outlines (they show through walls).
20. **One language per player**: every line in English and German (`Say.t`, `Txt`); a display never mixes them.
21. **Never drop or rename a live model part or code** (the deploy's pack check fails on it): keep the name, move
    the part; new codes from the registries.
22. **No windows on Robb's PC**, no device work for previews or lookups: everything in the cloud.

## 8. Not verified from the cloud (2026-12-16)

- The live Dungeons config on mmo-d (arrival, return portal, menu), where the Keeper and the Scribe stand today, and
  what else lies in mmo-d's `world`: nothing of it is needed for a new hub (D10); the Opus round reads it before the
  swap.
- The origin and licence of the Endless XL schematic and the Ashes world (both retire).
- Whether pasted structures with many props stay cheap with three runs and two pre-built worlds on mmo-d at once:
  the Opus round benches it; the same for many monster bodies at once in a run (Wardrobe cost, `/monsters status`).
- The live BossEngine files on mmo-d and mmo-c (`plugins/BossEngine/bosses/`): live boss YAMLs are never overwritten;
  the dungeon bosses' live copies may differ from the repo (the finale's live `dungeon_aetherion.yml` has rank loot
  the repo's has not, PROJECT_STATE). New bosses get new ids, so nothing live is overwritten.
- How many players hold dungeon gear today and what they have (no migrations, D18 / rule 7: it can simply go).
- Robb's reading of "Tools" (A8): taken as the dungeon weapons, calling abilities and the gear station, plus the staff
  tools; he can correct it before the start.
