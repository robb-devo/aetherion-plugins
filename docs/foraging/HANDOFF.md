# The Foraging Isle: a new territory, built by Fable

State 2026-12-16 (cloud session, Opus, read-only scan of `main` 91a44ad, of the live world survey of 2026-12-15 23:52
UTC (`refs/mainisland/survey-20261215T2352Z`, which already holds the Forage Isle and its live configs) and of the
main island branch `claude/mainisland` at fae441a as the quality reference; nothing built, nothing live). This is the
work order for **one Fable thread** that starts **after** the main island run has finished. Opus wires the systems
afterwards; nothing goes live in the Fable run.

Robb's words (2026-12-16 10:52 CET): "was wir dann noch bräuchten, wäre halt zum einen definitiv die Foraging-Insel.
... die Forage-Insel braucht dann zumindest erstmal ihre Art neues Territorium, ihren neuen Aufbau. Die ist zwar
aktuell schon echt cool, aber irgendwie sind teilweise diese Wege und Brücken komisch und auch der Aufbau ein
bisschen. Also einfach quasi einmal vorbereiten, dass ein Fable Run dann danach so gesehen anfangen könnte, die
Foraging-Insel heftig zu machen." And on the reference: "ich weiß nicht, ob wir das, was jetzt schon existiert, als
Art Referenz nutzen sollten. Oder dass er die neue Insel dann als Referenz nutzt, sobald sie fertig ist." (D1)

His quality bar for the main island, which this isle has to meet (2026-12-16 03:37 CET): "es soll absolutes top notch
level sein. nix amateur oder so. nich hobby server. abartig brutal cleanes building team soll sprachlos sein."

Read in this order:
1. this file;
2. `docs/mainisland/HANDOFF.md`: its **section 2b** (the detail standard: roads and bridges, NPC stages, pet
   habitats, nothing out of place, trees, storytelling, links, prop budget) and **section 7** (Robb's 16 hard rules)
   apply here unchanged; this file only says where Foraging adds to them;
3. `docs/mainisland/PROGRESS.md` and the generator `AetherionHub/tools/mainisle/` (on `main` once merged, else on
   `claude/mainisland`): the toolkit this run builds on, with its gotchas;
4. `docs/FORAGING_ELDERVALE.md`: the isle's systems (written 2026-09-29; parts are stale, the code wins);
5. `/mnt/project-files/audit/strang-recherche/04_foraging.md` (project files, not the repo): the Foraging strand end
   to end with a problem list (2026-12-01);
6. the isle pipelines this run copies from: `AetherionFarming/tools/isle/README.md` (Brightwater: generator, places,
   graft), `AetherionFishing/tools/isle/README.md` (Skywater), `AetherionMining/tools/isle/README.md` (export, swap,
   survey); `docs/UI_SYSTEM.md` is law for anything on screen.

## 0. Decisions

Answered by Robb:

| # | Decision | Answer |
|---|---|---|
| A1 | Now or later | Opus prepares now (this file); the Fable run starts later, **after the main island run** (Robb 2026-12-16 10:52 CET: "noch nicht anfangen mit Fable") |
| A2 | Budget | what is left of this week's Fable quota after the main island (Robb expects it to use 50 to 70 %), shared with the Dungeons run (its own handoff in `docs/dungeons/`) |
| A3 | What changes | a **new territory and a new layout**; today's isle is "echt cool", but its paths, bridges and layout are off. Make it "heftig" |
| A4 | Furniture and objects | **always props, never blocks** (tables, benches, crates, barrels, tools, carts ...). Many clean props, but not so many that server or clients lag: combine small pieces into one prop, moderate cube and texture sizes, almost all static (Robb 2026-12-16 01:18 CET) |
| A5 | Size | compact and proportionate (Robb 2026-12-12: "some isles were too big and lacked proportion") |
| A6 | Language | everything a player reads is English; German only as the optional layer for players who chose it |

Open (the run takes the recommendation for every point Robb has not answered and **says in its report which**):

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D1 | **Reference** (Robb's question) | a) the **new main island** is the quality bar and the toolkit (its generator modules, building kit, flora and tree loader, bridges, rockwork, props, renders, `check.py`); the old Forage Isle is analysed only for its ideas and for what its systems need, none of its blocks stay; b) rework the old isle in place (keep its terrain, fix paths and bridges); c) start from nothing, ignore both | **a)**. Robb's complaint is the layout, and patching paths keeps the layout. The old isle is a bought schematic with a solid core of 16.5 million nether bricks, 455 vanilla lanterns, 129 barrels and NPCs without skins (section 1); none of that fits our rules. The main island is the newest and best work, and building with its kit makes both islands read as one world |
| D2 | **Identity** | a) **"The Old Heart"**: one ancient mother tree in the middle of the isle, seen from Forager's Leap, never fellable; the seven forests sit round it in strand order and the road climbs from the landing (low, oak and birch) to the high crowns (cherry, jungle). Heartwood, the isle's rare drop, is the Old Heart's: the story is told by the place; b) a concept of Fable's own from its research; c) today's idea (shelves stacked on a mountain) in a new build | **a) as the starting idea**, and the masterplan compares it with at least one alternative of Fable's own before choosing (like the main island's step 1). It gives the isle one landmark, one direction (up and inward) and a reason for heartwood |
| D3 | **Place and size** | a) **in place**, inside today's box (x 500..1070, z -520..20 in mmo-r `world`), a compact core of about **300 to 360 blocks** across, standing in about y 70..240, the landing on the west side facing the main island near today's (559.5, 90, -208); b) as big as today (556 x 512 blocks, y -29..319) | **a)**. The Mining Isle grid is 320 x 320 and Brightwater about the same; today's isle is 176,000 columns (an equivalent square of ~420) and 350 blocks tall. If the landing moves, Opus re-aims the pad (`plan.PAD_TARGETS["forage"]` on the main island and the live `island-pads`) |
| D4 | **Forests** | a) keep all **seven forests with their nine woods** (Grove Mastery, Crown Finds, the Ledger cabinet, weather tables, district names and the heartwood recipes are all per wood), sized by need: the woods of the early tiers biggest and nearest the landing; b) merge forests | **a)**. Today the tier-2 wood (spruce, 2,243 log blocks) is the rarest and the tier-3 jungle (43,000) the most common, and the tier-4 dark oak stands 89 blocks from the landing while the tier-2 spruce is 216 to 291 out. The new layout fixes that order |
| D5 | **The strand on the isle** | a) **one road through the forests in strand order, opened forest by forest at Foraging levels** (proposal 5 / 12 / 20 / 30, in one central table), each opening a built place on the road (a rope bridge that is let down, a ranger's gate, a lift); FO3..FO7 all on the isle (the straight-road rule: FO5, today at the Timber Clerk on the mainland, moves onto the isle); Java by Opus; b) no gates, every forest open, the road only suggests the order | **a)**, the pattern of the Mining stations and the Farming terraces. Consequence for the balance run: the heartwood of a later forest (dark oak for combat T4, oak for mining T4, bamboo for fishing T4/T5, cherry for summons) then needs that forest's Foraging level |
| D6 | **Endgame** | a) reserve a place (inside or under the Old Heart, or in its crown) for a later Foraging endgame and build nothing there; b) design it now | **a)**, like Farming's spring and Fishing's reserve |
| D7 | **Cast** | a) keep Miss Canopy (lesson), Pell Ardwin (Lumber Board), Tamsin Holt (Woodwright), Juniper Quell (Forest Ledger) and the Canopy Clerk (rename him: "Miss Canopy" and "Canopy Clerk" share a word and a voice id), new homes along the road, painted skins for the three who have none; retire the ten placeholder NPCs of the `/npc` editor that stand on the isle; at most two new people (for example a keeper of the Old Heart); b) a new cast | **a)**. Their texts and systems exist (English and German); every NPC is a FancyNpcs person with its own painted skin |
| D8 | **The isle's systems** | a) keep every system (list in section 1) and give each a place on the new isle; updrafts stay as the way up, fewer and on purpose; the **edge rescue goes** (Robb's vanilla-fall rule); the invisible light fill goes (lamps are props with a light block); b) cut some | **a)**. They work and are tuned; the layout is what changes |
| D9 | **Builds and trees** | a) the main island's own kit, plus the licensed packs already in the project files (exsilit's tree repository, Dannypan's boulders); own trees for the woods the pack lacks (cherry, mangrove, bamboo, more birch and acacia); no new downloads unless Robb clicks them himself; b) look for more public builds (only through Robb's own clicks, Planet Minecraft blocks every automated download) | **a)**. The pack is old-format and has no cherry or mangrove at all, and about half its trees are too big for the fell (section 2b); Fable is free to search and to list builds for Robb, but never waits for them |
| D10 | **How the run goes** | a) Fable at effort **xhigh** in a cloud thread (like the main island), no dollar cap, and the main island's stop rule: when the isle is done and one strong polish pass on what Robb would notice is done, **stop** and report; what is left stays for the Dungeons run; b) effort high; c) a Remote Control session on the PC | **a)**. The survey already holds the isle, so nothing has to run on Robb's PC |

## 1. What Foraging is today

### On the mainland (and in the new main island's plan)

- **Strand** (Quests `listener/Strands.java`, `forage(...)`): **FO1** = the Forager (`lumberjack`, "Lumber Camp"),
  then craft the Kindling Hatchet (Recipe Book); **FO2** = the jump pad, the isle lesson with Miss Canopy. After the
  lesson (`SkillRoads.done(FORAGE)`, report `ISLE_LESSON_FORAGE`) the strand shows only a done line
  (`strand.status.forage_done`). **Nothing guides after the lesson.** On the isle while the lesson runs the strand is
  silent (`forage.onForageIsle(at)`, Core `api/ForageAccess`).
- **The strand plan** (owner doc `/mnt/project-files/audit/MMO-R_SKILL_STRAENGE.md`, r5, written for the old isle):
  FO3 workbench (Pell, Windfall Axe and set from birch and spruce, tier 2), FO4 delivery (Canopy Clerk: one
  Compressed oak, birch and spruce log), FO5 signature (Timber Clerk on the mainland: an Elderbark Heartwood at
  Foraging 20), FO7 onward (The Felling, tier 3, or Foraging 30; tier 4 needs a Crystal Find from Mining).
- **The new main island** (`claude/mainisland`, `plan.py`): the timber yard in the Eastwood (sawmill, Timber Clerk's
  office, Lumberjack's lodge, the Cut, the Forager's hollow with `mushroom_forager`), **Forager's Leap** at (346, -211)
  on the east rim (a stone pier with the pad and the guide's shelter), pad target `PAD_TARGETS["forage"]` =
  (559.5, 90.0, -208.0); `ISLE_BOXES["forage"]` = (500, -520, 1070, 20) is kept free and its `check.py` tests the air
  between. The main island's east rim near the Leap is at about x 354, so 150 to 200 blocks of sky lie between.
- **Live pads** (survey, Hub `island-pads`): `origin_to_forage` box 435..441 / 54..56 / -237..-231 -> target
  559.5 90 -208 (arc-height 45, speed 2.9); `forage_to_origin` box 558..560 / 89 / -211..-206 -> 438.5 57 -233.5.
  The landing target is the middle of the return pad's slime: a newcomer who steps off may be launched home at once
  (research 04, problem 16). Opus moves both pads with the new main island.
- **Spawn** `forage_isle` (`/forage`, `/forageisle`): 564.0 90 -209.1, "Wooded chop loops. Find the lumberjack.",
  never unlocked by any code (research 04, problem 6).

### The isle today (live survey, 2026-12-15)

- **The map**: OrioniX's bought "Foraging Eldervale Island" schematic, pasted by `/forageadmin isle paste` at
  677 90 -116 rotated 180. Measured in the survey: blocks from x 509 to 1064, z -490 to 21, y -29 to 319 (its falls
  pour down to y -64); 176,000 columns; tops at y 89 to 319, median 164. Inside: **16.5 million nether bricks** as the
  mountain's core, 1.2 million sandstone, 0.8 million stone, 0.36 million end stone, 0.33 million coal ores.
- **Wood**: 102,000 log and wood blocks: jungle 43,400, dark oak 10,800, mangrove 10,500, cherry 8,300, acacia 7,700,
  oak 7,600, birch 3,500, spruce 2,200; bamboo 9,000.
- **Against our rules** (block audit of the box): 455 vanilla lanterns, 247 torches, 30 campfires, 129 barrels, 8
  chests and an ender chest, 96 beehives, 120 looms, 30 lecterns, 14 crafting tables, 11 brewing stands, 2 enchanting
  tables, 66 decorated pots, 18,000 concrete powder, 3,700 gravel, about 22,000 invisible `light` blocks (the fill of
  `island/ForageIsleLight`).
- **Places** (`forage-isle.yml`, 15 landmarks), **updrafts** (8), the **cast** (live positions):
  Miss Canopy (FancyNpcs `ae_forage_grove_guide`, own skin) 586.5 90 -210.5; Pell Ardwin 564.5 90 -180.5; Tamsin Holt
  763.5 92 -44.5 (261 blocks from the landing); Juniper Quell 693.5 200 -243.5 (110 blocks up); the Canopy Clerk
  (Quests `npcs.yml`, quest `canopy_sample`, painted skin `canopy_clerk.png`) 567.5 90 -204.5; the rite table
  (`rituals.grove`) 587.5 91 -219.5. **Pell, Tamsin and Juniper have no skin** (Steve/Alex). **Ten placeholder NPCs**
  from the `/npc` editor stand on the isle (Quests `editor-npcs.yml`: `mod_robin`, `mod_luke`, `mod_snoker`,
  `mod_sanjo`, `mod_rob`, `mod_mike`, `mod_steph`, `mod_laura`, `mod_crauser`, `mod_ali`; each says only "Hello
  there.", skins "Alex" or "Grian").
- **Footprint in code**: `forage-isle.light` x 500..1070, y 50..**220**, z -500..30 (every isle check uses it; the old
  crowns reach y 293).
- **Pet habitats**: mmo-r's strict areas `main_3` and `main_6` (radius 232) reach to x ~573 and so cover the isle's
  west edge and the landing, where no zone is painted (no wild pets there); the rest of the isle lies in no strict
  area, so pets are guessed from nearby blocks.
- A top view of the live isle with every place, updraft, NPC and the pad marked:
  `/mnt/project-files/foraging/old-isle-top-live-2026-12-15.png` (a render of the bought map: project files only).

### The systems (AetherionForaging, about 16,400 lines)

`docs/FORAGING_ELDERVALE.md` describes them; rechecked in the code on 2026-12-16:

- **The fell** (`ForagingListener`, `FellAim`, `TreeFall`): a number of hits by axe tier, a glowing gold spot, the
  tree falls away from the cutter and tries other sides when that lane is blocked; it regrows from a snapshot after
  20 s. What counts as a tree is in section 2b.
- **Forests** (`isle/Grove`, `Wood`, `GroveMap` + `forage-districts.bin`): seven forests, the district grid baked
  from the schematic (format `AEFD`, gzip, 8 x 8 x 8 cells; bake tool `docs/tools/forage_grove_bake.py`), a landmark
  with `grove:` overrides the grid inside its box. TAB, weather and loot read the grid.
- **On the isle**: the first lesson (`GroveLesson`: MEET -> FELL three clean -> FIND a Crown Find -> RETURN, 400
  coins), Grove Mastery per wood, Crown Finds, District extras, the Widowmaker / Deadfall, Titans (40+ logs, two
  stages), the Lumber Board (Pell), Grove Marks and consumables (Tamsin), the Forest Ledger and Find Cabinet
  (Juniper), Warden Standing, isle events (Golden Sap, Windfall, Blossom Storm, Bark Blight), critters (display
  entities), the Grove Compass and tour, player-local weather (TAB and loot only), rites at the table, heartwood (3 %
  per paid isle log).
- **Getting around** (`isle/Traversal`): updrafts (measured clear shafts; 8 s of no fall damage after a ride) and an
  **edge rescue** that puts a player who drops below `fall-catch-floor-y` (70) back on the isle. The rescue breaks
  Robb's vanilla-fall rule (2026-12-06: a fall off an isle must kill) and goes with the new isle (Opus).
- **Skill tree** (Items `skill/tree`): lanes Chop / Yield / Air / Work; the **Air lane** gives Double Jump at Foraging
  10, Higher Jump, Speed, and Triple Jump at 100. A vertical isle can reward it with shortcuts (never required).
- **Atlas** › Grove book (`/grove`) exists; there is **no minimap sheet** of the isle.

### What is wrong today (for the design; the code fixes are Opus's)

- Robb's points: paths and bridges are odd, the layout is off. The top view shows long straight boardwalks with
  right-angle turns over the canopy, the cast scattered over 260 blocks, no road that leads anywhere.
- Too big for its job (section above), tier order and geography disagree (D4), nothing guides after the lesson (D5).
- The edge rescue, the invisible light fill, the block audit above, NPCs without skins, the ten placeholder NPCs.
- `Particle.` calls in ten Foraging classes (updraft vents, effects): check each goes through display effects (rule
  4); 128 `sendMessage` calls (most in admin commands; isle lines belong in the UI zones, Core `ChatGate` only catches
  some); stale texts that still describe the retired aim bar (research 04, problems 7 to 9); the "Canopy" name clash;
  `/forage` never unlocks; a veteran with 5 isle fells skips the lesson without the road ticking (problem 18).

## 2. What the new isle reuses

| From | Where | For the Foraging Isle |
|---|---|---|
| The main island generator | `AetherionHub/tools/mainisle/`: `plan.py` (all coordinates in one file), `land.py` (2-D fields), `fill.py` (blocks, falls, underside), `flora.py` (trees and rocks from the packs, own small trees, ground cover), `kit.py` + `town.py` (houses with depth), `bridges.py` (stone arches, timber bridges; `bridges.check`), `rockwork.py` (strata outcrops, spires), `wilds.py` (glades, marsh boardwalk, mushroom ground), `leaps.py`, `views.py` | the new generator `AetherionForaging/tools/isle/` imports these the way Brightwater imports the Morningbell toolkit; the Sedge in `wilds.py` already makes mangroves (stilt roots, lobed crowns) and the Capwood great mushrooms |
| The survey | `docs/mainisland/survey/fetch.sh` + `surveyload.load(survey, out, box=(480, -544, 608, 592, -64, 416))` | the old isle's box loads in about 10 s (used for this file) |
| Isle pipeline | Brightwater (`AetherionFarming/tools/isle/`), Skywater (`AetherionFishing/tools/isle/`): `places.py` -> `out/config/`, `export.py`, graft rehearsal, the farmisle `survey.py` (ground vs floating pieces, the cut) | the same chain for the forage box |
| Props | `AetherionItems/tools/gen_world_props.py` (material `turtle_scute`), placed via the world's `decor.json` (Core `WorldDecor`, seats `WorldSeats`), spinning props (Core `PropSpin`, the Farming mill) | a Foraging family in codes **9400..9599** (agreed with the Dungeons prep: main uses up to 8567, the main island 8600 up, Dungeons 9000..9399; re-check `gen_world_props.py` on `main` and `claude/mainisland` before taking a code) |
| NPC stages | main island 2b (`TalkUx`, `TalkChrome` numbers): 7 wide x 4 high open air, 3 to 5 blocks of floor in front | every cast spot and every gate keeper |
| Pet habitats | main island 2b (`PetHabitatZones`; zone keys must be UUIDs, strict areas) | a strict area over the isle and one painted zone per forest (section 2b) |

## 2b. What Foraging adds to the detail standard

Everything in `docs/mainisland/HANDOFF.md` section 2b applies. On a Foraging Isle the trees are the product, so:

- **What the game treats as a tree** (Foraging `ForagingListener.createJob`, `collectLogs`, `isLog`): in mmo-r's
  `world`, any block in `Tag.LOGS` or named `*_WOOD` (bark blocks, stripped ones too) that is connected to **any**
  leaves is a fellable tree; it regrows from a snapshot 20 s after the fell. So: building timber never touches leaves
  (hedges, planters and vines stay clear of beams), and the Old Heart (D2) must not be made of logs or wood blocks
  connected to leaves (build its trunk from props and non-wood blocks, or have Opus add a no-fell box; say which).
- **Tree size**: `collectLogs` stops at **96 logs** (`MAX_LOGS`), so a bigger tree is only partly taken. Every
  fellable tree has at most 96 logs; Titans (two-stage fell, `tuning.titan-logs` 40) have 40 to 96. In exsilit's 370
  trees (old block ids: oak 133, spruce 90, jungle 69, dark oak 45, acacia 18, birch 13, no cherry, no mangrove)
  about half have more than 96 logs: filter or trim them.
- **Room to fall**: the tree falls away from the cutter; when that lane is blocked by a trunk, a wall or a hill it
  tries other sides, and only when all are blocked it hangs up (a rough fell that resets the streak). Leaves, grass
  and flowers never block. Give each tree a free lane about its own height on at least two sides; dense thickets are
  for looks (and unfellable scenery is built so, not left to chance).
- **Enough trees where people work**: each forest has a stand worth felling right by its stage and the road (a
  proposal: 60 or more fellable trees within 60 blocks of the road per forest, Titans about one in ten in the later
  forests), so six foragers at once do not queue. Say the counts per forest in the report.
- **Each forest is a place, not a colour**: its own ground, rocks, water, light, a landmark and a small scene that
  tells who works there (a sawpit, a resin camp, a snow lodge, stilt huts, a petal shrine). The forest's pet habitat
  (FOREST, SNOW or DARK for spruce, DESERT or ANY for the acacia mesa, SWAMP, FLOWER, JUNGLE, LUSH, MUSHROOM:
  `Aethermobs/.../pet/PetHabitat.java`) is painted over it and its ground is made of what that habitat claims.
- **Vertical travel, vanilla falls**: no rescue any more. Railings wherever a path runs along a drop; bridges with
  abutments on real ground and rails; updrafts (fewer, at the right places, each a built vent) and stairs or lifts as
  the way up; nothing that needs a jump over a deadly drop on the strand road. Optional double-jump shortcuts (Air lane)
  are a bonus, never the only way.
- **The landing**: a free stage where the pad drops the player, the return pad a few blocks aside (never under the
  landing spot), Miss Canopy's stage in sight, the road's first sign, a view of the Old Heart.
- **Paths and bridges** (Robb's complaint): one main road from the landing through the forests in strand order; side
  paths to each forest's stage and loops back; no long straight boardwalks with right-angle turns; bridges only where a
  gorge or water needs them, and then built to be looked at (stone arches low down, rope and timber bridges high up),
  checked with `bridges.check`.
- **Seen from outside**: the isle's silhouette and underside from Forager's Leap and the main island's east coast
  (the Old Heart on the horizon), the falls off its rim, and the main island seen back from the landing.

## 3. The strand on the isle (proposal for D5 a)

| Stage | Where | What the player does | Today |
|---|---|---|---|
| FO1 Door | the Forager at the main island's timber yard | fells oaks, crafts the Kindling Hatchet | built (the main island run moves him) |
| FO2 Crossing | Forager's Leap, the pad, Miss Canopy at the landing | the isle lesson (three clean fells, a Crown Find) | built; the lesson moves to the new landing |
| FO3 Workbench | Pell's Lumber Board, forest 1 open (oak, birch) | Windfall Axe and set from birch and spruce (tier 2) | the recipe exists; the gate to forest 2 (spruce) opens at Foraging 5 |
| FO4 Delivery | the Canopy Clerk (renamed), forest 2 | one Compressed oak, birch and spruce log | exists; Foraging 12 opens forests 3/4 |
| FO5 Signature | **on the isle** (Juniper or the Old Heart's keeper) | an Elderbark Heartwood at Foraging 20 | today on the mainland at the Timber Clerk: moves |
| FO7 Onward | the high forests, the Old Heart | The Felling (tier 3) or Foraging 30 | exists; the place for the endgame stays reserved (D6) |

Levels and amounts are proposals in one central table (config), never in code. The masterplan decides which forest
opens at which gate (two forests may share one), with the tiers: oak and birch first (tiers 1 and 2), spruce
(tier 2), acacia and jungle (tier 3), dark oak and mangrove (tier 4), cherry (tier 5).

## 4. The run, step by step

Branch `claude/forage-isle`: from `origin/main` if the main island is merged by then, else from the last commit of
`claude/mainisland` (so its generator can be imported); never push to `claude/mainisland`. Push after every step;
`docs/foraging/PROGRESS.md` always says what is done, what is next and how to resume, so Opus can take over if the
quota runs out. Post a short note with pictures in the thread after steps 1 and 2 and after each forest, and whenever
there is something to see (working renders, not staged productions). Helper agents are allowed where they raise
quality; one mind keeps the masterplan.

0. **Research and analysis**: fetch the survey and load the forage box (section 2); `docs/foraging/ANALYSIS.md` with
   renders of the old isle (what works: the seven forests, the stacked shelves, the updrafts; what does not: section
   1); references (strong forest and sky-isle builds, MMO forest zones, real old-growth forests, fantasy world trees;
   our own isles as the family look); what the main island's kit and flora already give.
1. **Masterplan** (`docs/foraging/DESIGN.md` + rough pictures, then straight on): the decisions taken; two or three
   layouts drawn and compared, one chosen; outline, height bands, underside, water and falls; the Old Heart (or the
   chosen landmark); the forests with wood, tier, size, height band, palette, landmark, scene and pet habitat; the road
   and its gates (section 3); where every NPC stands with its stage; updrafts; the endgame reserve; the views from
   Forager's Leap and back.
2. **The landform**: terrain, water, underside, **the main road and gates first**, forest plates; `check.py` (every
   place on a path, every forest reachable in strand order, nothing in the main island's box or another isle's,
   rivers end in pools or off the rim, the pad's arc from Forager's Leap clear, the landing stage free; from step 3 on
   the NPC stages, the block audit, the tree check of section 2b and the habitat zones); previews (top, oblique from
   Forager's Leap, a walk along the road).
3. **The forests**, in strand order, each complete and pushed (trees, ground, the forest's scene and buildings from
   the kit, props, lamps, NPC stages, habitat zone, places, check green, previews, `PROGRESS.md`): the landing and
   forest 1 -> ... -> the high forests -> the Old Heart. Then a whole-isle pass: silhouettes, sight lines, night look.
4. **Props**: the Foraging family from code 9400 (A4: combine small pieces, static, moderate size), placed into
   `decor.json`; seats for benches; every new pack file covered by `build_served_pack.py` COPY (snippet in
   `docs/mainisland/HANDOFF.md` section 7, rule 16).
4b. **Detail pass** over the whole isle: walk the road and every bridge in renders, fix edges, transitions, empty
   corners, repeated trees, stray blocks, NPC stages, habitat ground, lamps at night, the view from each side.
5. **Places and config** into `AetherionForaging/tools/isle/out/config/` (not into the jar yet): `forage-isle.yml`
   (landmarks with `grove:` boxes, updrafts with clear shafts, cast anchors), the `forage-isle.light` footprint
   (height band to the isle's real top), a new `forage-districts.bin` written from the generator's forest map in the
   `AEFD` format (see `GroveMap.load`), the gates table (box, forest, level, mark), the rite table's spot, the return
   pad box and landing target, the `forage_isle` spawn, `pet-habitats.yml` zones (UUID keys) and a strict area, the
   minimap sheet's source (top view).
6. **Stage and graft**: `export.py` (region files of the forage box, `decor.json`, manifest), a graft rehearsal on a
   made-up world, then into the surveyed copy, with the new main island beside it if it exists by then, and renders of
   the result from Forager's Leap.
7. **Report**: a section in `docs/PROJECT_STATE.md` and `docs/foraging/OPUS.md` = the wiring list (section 5) with
   every file and line to touch; list what is only built and never seen in a client.

Then, with budget left: a critical pass of your own on the weakest forest or view. Stop (D10) when the isle is done
and polished; the rest of the quota is for the Dungeons run.

## 5. Left for Opus (after this run)

The gates and strand stages (`ForageAccess` methods with quiet defaults, `Strands` FO3..FO7 on the isle, FO5 moved),
the cast re-homed (presets, anchors, skins for Pell, Tamsin, Juniper; the ten editor NPCs removed; the Canopy Clerk
renamed), the lesson at the new landing, the edge rescue and `ForageIsleLight` removed, the new grid and configs
applied, the Old Heart's no-fell rule if Fable chose a box, `/forage` unlocking, the stale texts, the Atlas › Grove
book and a minimap sheet, the pads (Forager's Leap target, return pad), the live swap round (survey, backup, graft of
the whole forage box from y -256 up, configs, pack, restart). Old isle profiles that point at old places are wiped,
not migrated (pre-beta rule).

## 6. How to check without a server

As the main island: `check.py`, previews in the game's light (`views.py`; the client assets jar from GitHub
InventivetalentDev/minecraft-assets 1.21.1 as in `docs/mainisland/HANDOFF.md` section 3, the caster built with
`gcc -O2 -fopenmp -o cast cast.c -lm`), the graft rehearsal on the surveyed copy, `gen_world_props.py`'s own checks,
`mvn -pl AetherionForaging -am package` if any Java is touched (CI `compile.yml` runs on every push). What only a
client can show (NPC bodies, a fell, an updraft ride, pads in flight): "only built" in the report.

## 7. Rules

All 16 rules of `docs/mainisland/HANDOFF.md` section 7 apply. In short: no vanilla villagers, NPCs with painted skins;
no vanilla titles and nothing in chat; English by default; no vanilla particles; vanilla fall damage (no rescue); real
recorded sounds only; no migrations; tunable numbers central; all lamps are props with a light block, no vanilla
work blocks or containers as scenery; proportion; builds by licence, downloads and survey data never in this public
repository (no hosts, keys, ports, server paths); no old trash; Robb is asked before big assumptions (take section 0's
recommendations only where he did not answer, and list them); own branch, push after every step, never merge, never
deploy, never touch a server or Robb's PC; nothing out of place; every pack file through `build_served_pack.py` COPY.
Added here: furniture and objects are props, never blocks (A4); trees follow section 2b.

## 8. Not verified from the cloud (2026-12-16)

- Whether the main island's export will leave the forage box untouched: its frame (x -464..575) overlaps the forage
  box (x 500..1070) between x 500 and 575; its rule is that every isle box stays byte for byte. Check before grafting.
- How a tree of more than 96 logs behaves when felled (the rest of the trunk may stay hanging): keep every tree at 96
  or fewer.
- Whether the old isle's players' profiles (`forage-isle-players.yml`) hold anything worth keeping: the pre-beta rule
  says wipe.
- The live pad arcs (the survey's `info.txt` has no arc lines for them).
