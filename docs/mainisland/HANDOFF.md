# The main island: Lullvane's heart, rebuilt by Fable

State 2026-12-15 (cloud session, Opus, read-only scan of `main` 328931d; second pass the same day on `main` 215d350
with Robb's later points and a fresh gap scan; nothing built, nothing live). This is the
work order for **one Fable thread** that starts right after Robb's weekly reset (Wednesday ~02:00-03:00 CET). Opus
rewires NPCs, quests and pads afterwards; nothing goes live in the Fable run.

Robb's words (2026-12-12/13 and 2026-12-15): the main map is "absurd wichtig"; Fable is the build team. "Fable hat
hierbei quasi gefühlt absolut kein Limit ... kann für eine Insel das ganze Wochenkontingent nutzen ... er soll
komplett ausrasten." Deep research first: know everything that is in it, analyse it. "Nicht einfach nur irgendwas
generieren", also look at and use public builds. "Die komplette Topografie der Insel soll wirklich extrem gut sein. Es
soll alles logisch sein ... nicht so unfassbar überdimensioniert ... darf schon gerne groß sein, aber die Insel soll
nochmal alles toppen, was wir bisher hatten." Size: today ~1000 x 1000, "vielleicht eher so 750, weil die aktuelle Map
schon teilweise wirklich unnötig groß ist und extrem viele unnötig große Buildings hat".

Later the same day (11:01-11:12 CET): "alles quasi wirklich auf absolute Perfektion ausgelegt ... aussehen wie geleckt,
als wäre das von Hypixel gezogen, Wynncraft gezogen ... oder von irgendeinem richtig geisteskranken Building-Team":
the paths, bridges where needed, special buildings, the layout, the links to the other isles. NPCs must stand where
our custom dialog is never cut off by a house or blocks; places for NPCs and pet habitats, the habitats clean; "es
soll halt nichts Unnötiges irgendwo rein, was da überhaupt nicht hingehört" (his soul-sand mushrooms were only an
example); own trees, environmental storytelling, "nicht einfach nur Häuser, auch nicht einfach nur ein paar Flowers
oder Gras verteilt". Section 2b turns that into checkable rules.

Read in this order: this file; `TODAY.md` (what exists and the contract of what must keep working); `RESEARCH.md`
(references, numbers, scale, licences); `survey/README.md` (the live copy of the world). Then the pipelines this run
reuses: `AetherionFarming/tools/isle/README.md` (Brightwater Steps, graft), `AetherionFishing/tools/isle/README.md`
(Skywater), `AetherionMining/tools/isle/README.md` (the pillar isle, kit, swap, survey), `AetherionCore/tools/exileforge/README.md`
(rebuilding a surveyed world in place), `AetherionTutorial/tools/isle/BUILDS.md` (library builds with licences).
`docs/UI_SYSTEM.md` is law for anything on screen.

## 0. Decisions

Answered by Robb:

| # | Decision | Answer |
|---|---|---|
| A1 | Budget and effort | **No artificial limit.** The whole weekly Fable quota of the Ultra account may go into this one island. Effort **xhigh** ("sehr hoch"), not max (more look-and-fix rounds per token), no ultracode (parallel work does not help here). Quality over everything; take the time to iterate on what does not look right yet |
| A2 | Size | core about **750 x 750** (his range 750 to 1000; he leans to 750). Big is fine, oversized is not |
| A3 | Public builds | allowed and wanted (look at them, use them), under the licence rules of `RESEARCH.md` section 5 |
| A4 | Order | Fable masterplan of the whole island first (districts, roads, proportions), then district by district; Opus afterwards rewires NPCs, quests, pads |
| A5 | After the main island | leftover Fable budget goes to the Foraging Isle, in a **separate later thread with its own handoff**, not in this run |
| A6 | Masterplan, status | the masterplan with **rough** pictures (top-down plan, a few quick renders), no expensive staged previews; **no stop**, keep going. Send pictures and the state regularly: what you imagine, how it goes |
| A7 | Standard | "wie geleckt", the level of a professional server build team (Hypixel, Wynncraft): section 2b; a final detail pass over the whole island (step 4b) |
| A8 | Order and handover | build in order of importance (capital and harbour plus the main roads first), every district complete and pushed before the next; `docs/mainisland/PROGRESS.md` always says what is done and what is next, so Opus can take over cleanly if the Fable quota runs out |
| A9 | Tale chests | **dropped**: none on the new island, nothing carried over. Robb wants his own idea later (not a plain chest you open and loot). At most, note a handful of good hiding nooks in `DESIGN.md` for that later idea |
| A10 | Our props | the existing props and lamps (`AetherionItems/tools/gen_world_props.py` and its families) may be reused where they fit the overall picture; new ones are wanted. Fable is completely free to do things differently and better than the earlier Opus work |
| A11 | Harbour arrival film | rebuilt **after** the island: by Opus, or by Fable at the very end if budget is left. The masterplan still plans its lane and shots |

Open (the run takes the recommendation for every point Robb has not answered and **says in its report which**):

| # | Decision | Options | Recommendation |
|---|---|---|---|
| D1 | **Identity** | a) keep Lullvane's world: a medieval-fantasy sky island with a sea bay (the ship arrival needs it), the capital as the heart, the strand places keep their names (Anker Harbour, Clucksworth, the Borderlands, the Colosseum: quest texts name them); look and every building new; b) a new theme | **a)**. The quests, the arrival film and the Exile's story already stand on it; the gain is in proportion, topography and quality, not in a new theme. Fable may rename the filler places and give districts a stronger identity |
| D2 | **The Borderlands** | a) rebuilt as part of the new island with every function (wall, Vex's gate, the safe yard, Cinder's camp, the field, the altar with its arena, the far waste, the Sinkhole and the Crypt, 8 wrecks, 8 King's Road sites, the road toward the Veil Quay); b) keep today's Borderlands block and fit the island around it | **a)**. The Borderlands are a large part of the oversized map (radius ~165); keeping them would keep the seam and the proportion problem. The generator writes the ground table (inside/wall/outside) itself instead of the flood fill |
| D3 | **The bought map's own buildings** | a) good, right-sized pieces of today's map may be lifted into the new island by recipe (a ship, the lighthouse, a hall interior ...); b) nothing of the old map | **a)**, only where a piece is the right size and fits the plan; most will go. Robb confirms the map's purchase licence allows modified use on his server (bought maps usually do) |
| D4 | **The Origin extras** (glowcap waystones, vistas, the Seven Bells, updrafts, glides, island moments, the fountain, curiosities, townsfolk, the tour; tale chests are dropped, A9) | a) Fable decides per kind what the new island has, places it on purpose (fewer, better), the rest is retired; b) keep all kinds | **a)**. Opus rebuilds that layer clean afterwards (it still has vanilla particles, fireworks and chat lines); the edge rescue goes (vanilla falls) |
| D5 | ~~Checkpoint after the masterplan~~ | answered by Robb (A6): no stop | |
| D6 | **Where it runs** | a) a cloud thread; the live world comes once, before, through the read-only survey (one short Remote Control run on the PC); previews render in the cloud; downloads of builds through allowed hosts or a GitHub workflow; b) a Remote Control session on the PC | **a)**. Nothing on Robb's PC during the run (no windows, no prompts that stall the night), and the cloud has everything once the survey is pushed |

## 1. The task in one paragraph

Design and generate a new main island for mmo-r's `world` that replaces OriginBuilds' bought map **in place**: about
750 x 750 of land, logical from the rock up (a mountain that makes the watershed, rivers that run to a real harbour
bay, farmland where water and lowland meet, a mine in the hills, forest on the slopes, the Borderlands as a walled,
ruined waste behind a clear edge), a capital that is the heart (Miss Ledger, the services, five spoke roads, one per
strand, each ending on a landmark and its pad or gate), every building in proportion, our props for every lamp and
detail, the underside of a sky island worth looking at from the isles. Output: a generator with previews, the marks
and config for every system, the stage and a rehearsed graft. Not live.

## 2. What the island has to hold (the program)

The contract is `TODAY.md` section 3. As districts (names are today's; the masterplan may merge and rename filler):

| Must | Holds | Notes |
|---|---|---|
| **Harbour** | ship arrival (open water lane, quay, the camera's view of the town), fishing people, the fishing spoke | the arrival film is rebuilt by Opus on the new lane; plan its shots in the masterplan |
| **Capital** | spawn facing Miss Ledger; market and traders, bank and economy NPCs, Lucky Vince's casino with the wall map, Larder, the dungeon gate (Rook), Temper's forge (horseshoes, the first horse), the Great Library or its successor, a square to gather | services grouped like a real town centre; the start NPC of each strand where its road leaves town |
| **Mining spoke** | the mine road, a mine with an ore hall the ore trolls crawl from, the Shaft Foreman, the Quarry Broker, the Surveyor (stamp), Miner's Leap (pad to the Mining Isle) | Mining M1A..M1T run here; the Mining Isle lies south (z 400+) |
| **Farming spoke** | Clucksworth: fields, barn and stable (the first horse is handed over by the Farmer), animal pens, Lark and the pet people, Farmer's Leap | Brightwater Steps lies south-west (x <= -113, z >= 416) |
| **Foraging spoke** | the timber yard, Lumberjack, Timber Clerk, Forager's Leap | the Forage Isle lies east (x >= 500) |
| **Fishing spoke** | a fishing quarter or point, Angler's Leap | Skywater lies far north (z <= -705) |
| **Combat: the Borderlands** | `TODAY.md` table row; one gate; monsters only inside | the K-road from Vex to the Crypt and the Colosseum |
| **Colosseum** | the ring with the boss pad (T2, Crypt vials, the Pathwarden), the Proctor and his people | can sit at the Borderlands' edge (the combat strand ends there) |
| **The crossing to the Exile** | the Ferryman's quay toward the Veil Quay | on the rim beyond the Borderlands (the King's Road leads there) |
| **High ground** | the mountain, a summit with a vista over the whole island, maybe an updraft or glide | the vantage point a newcomer should meet early |
| Wild places | woods, a lake, ruins, shrines: secrets, curiosities, pet habitats (section 2b) | only as many as the island carries without feeling empty; no tale chests (A9) |

Proportion targets (from `RESEARCH.md`, tune in the masterplan): districts 120 to 220 blocks across, the capital the
largest; streets 3 to 5, main roads 5 to 7; houses 7 x 9 to 11 x 15; civic buildings up to ~30; one or two hero
landmarks bigger on purpose; a district's own landmark readable from ~100 blocks, the hero landmark from ~200.
Between houses: alleys, yards and gardens (2 to 4 blocks at least, more where the district is rural), no wall-to-wall
blocks except in a deliberate dense street.

## 2b. The details that make it look like a professional build (Robb's standard, made checkable)

Every point below has hurt us before or is something a strong build team does by habit. `check.py` checks what can be
checked; the rest is in the detail pass (step 4b) and in the report.

- **Roads, paths, bridges.** A hierarchy: main roads 5 to 7 wide (rideable with the Steppe Horse without jumping: no
  single steps, slopes built from slabs and stairs), streets 3 to 5, footpaths 2 to 3. Roads follow the terrain, edges
  are worked (kerbs, verges, worn borders, no straight organic line over seven blocks). Bridges only where water or a
  gorge needs them, built to carry their road's width, with railings and abutments that sit on real ground. Gates and
  arches on riding roads at least 4 blocks clear. Junctions get a reason to stop (a signpost prop, a well, a shrine).
- **NPC stages** (our talk UI, from `AetherionQuests/.../talk/TalkUx.java` and `TalkChrome.java`): the dialog field
  grows from a badge 2.0 above the NPC's feet (2.6 when the NPC wears no badge of its own) and is up to 2.6 blocks wide; the reply column
  stands right of the NPC and the quest card left of it, each from 0.5 blocks out and roughly 1.5 to 2.5 blocks wide,
  their tops at 1.86, all 0.2 blocks toward the listener. When something hides it the whole conversation steps toward
  the listener (at most 3 blocks, never closer than 1.3 to the eyes): a counter or low room is survivable, not a plan.
  So every NPC spot gets a **stage**: about 7 wide by 4 high (from the NPC's feet) of open air on the side the player
  comes from, and 3 to 5 blocks of free floor in front where the player stands; no beams, lamps, signs or leaves in it.
  Ceilings over an NPC at least 4 blocks above its feet; an NPC indoors stands in a hall, not a cupboard. Twelve
  blocks between talking NPCs (rule 9), 10 blocks around Ledger, Lark, Vex and the other quiet NPCs stay pet-free
  (`Aethermobs/.../pet/PetSpawnZones.java`). `check.py` tests every stage in the NPC spot table.
- **Pet habitats** (Aethermobs `pet/PetHabitat.java`, `PetHabitatZones.java`; Items `pet-habitats.yml`): wild pets
  spawn by habitat. Without paint the code guesses from nearby blocks (12 andesite/diorite/granite/tuff blocks within
  14 = MOUNTAIN, any nether fungus or nylium = MUSHROOM, beds/bells/workstations = VILLAGE, crops = FARM, any snow or
  ice = SNOW ...), which is how a mushroom build out of the wrong blocks spawned odd pets. Since 2026-11-27 mmo-r has
  `strict-areas` (only painted zones count) and painted disks (radius 30/50/80/120); nether pets use Items `areas.yml`
  zones of type `borderlands`. The new island: one strict area over all of it, a **habitat map** in the masterplan
  that gives every habitat kind the main island offers today a real, believable place (the survey's live
  `pet-habitats.yml` lists them), each zone's ground and plants made of what it claims to be, zones kept off roads,
  NPC stages and arenas, and the zones written by `places.py`.
- **Nothing out of place** (Robb's general rule; the soul sand was only an example). No block that does not belong
  where it is: no stray or floating blocks, no hidden junk inside hills or under the island, no blocks that act on
  their own or on players: beds (spawn points), unsupported sand, gravel or concrete powder, flowing water or lava,
  fire, magma, campfires that burn, soul sand or magma bubble columns, bee nests, spawners, sculk, farmland that can
  be trampled, non-persistent leaves away from logs (they decay), vanilla chests, barrels and other containers as
  scenery (they open; story crates are props), vanilla work blocks as scenery (rule 9). The generator records what it
  places on purpose; `check.py` runs a block audit over the whole box (a table of block id -> count -> allowed where)
  and fails on anything not on the list.
- **Trees.** Own tree shapes in the generator (like `AetherionTutorial/tools/isle/flora.py`, the isles' `isle.py`),
  species by place (oak and birch in the lowland, spruce high up, willow by water, fruit trees in Clucksworth), sizes
  mixed, never one stamp repeated. Know the felling rule (Foraging `ForagingListener.createJob`): on the main world a
  log with **any** leaves touching it is a fellable tree for players with chopping unlocked, and it regrows from a
  snapshot. So: trees are real, fellable trees (good for the timber spoke), and a building's log beams never touch
  leaves (hedges, planters, vines on leaves). A hero tree that must not fall is made so felling cannot take it (ask
  in the report how Robb wants it if unsure). `check.py` lists every log-leaf group and flags groups that touch a
  building.
- **Environmental storytelling.** Every place tells what happens there: a smithy with coal heaps and quench tubs, a
  harbour with nets, crates, rope and a half-unloaded cart, a farm with tools leaning on fences, worn paths where people
  really walk, repairs on old walls, a lost cart on the King's Road. Ground cover is composed (paths of mixed blocks,
  flowers in drifts by soil and light, rocks with moss on the shaded side), not scattered noise. Props (A10) carry
  most of it; vanilla blocks only where they read right.
- **Links to the other isles.** Each pad is a built place on the rim ("Miner's Leap" ...) that looks toward its isle,
  with a view of it, a name on the plate, and a road from its district. From the capital you see at least the nearest
  isles; the island's underside is worth looking at from every isle landing.
- **Budget for props.** Props are item displays spawned per loaded chunk (Core `WorldDecor`). Brightwater has 656,
  the Mining Isle 422. Count per chunk and in total, keep the dense spots readable at the default view distance, and
  say the numbers in the report.

## 3. The live world (survey) and the pipeline

- **Survey** (`survey/README.md`): before the run, one short read-only Remote Control run on Robb's PC pushes an
  encrypted copy of mmo-r's `world` regions (main island + isles) and the live configs to `refs/mainisland/survey-*`.
  In the cloud: `bash docs/mainisland/survey/fetch.sh` -> `build/mainisland-survey/`. If no survey ref exists when the
  run starts, say so in the first message and work from the repository and `TODAY.md` (the analysis of the old island
  then waits; do not invent live facts).
- **Reading the world**: the Morningbell toolkit reads and writes region files (`AetherionTutorial/tools/isle/`
  `world.py`, `anvil.py`, `nbt.py`, `worldcut.py`); `AetherionCore/tools/exileforge/core.py` loads a surveyed box into
  one array; the farmisle survey (`deploy/farmisle/farm/survey.py`, branch `claude/farmisle-deploy`) tells ground from
  floating pieces; `AetherionMining/tools/isle/survey.py` lists every config line that names a spot in a box.
- **Previews in the cloud**: `views.py` / `render.py` need a 1.21.1 client jar (`MC_CLIENT_JAR`) and the caster
  (`gcc -O2 -fopenmp -o cast cast.c -lm`; gcc is in the cloud image). The cloud cannot reach Mojang, but GitHub works:
  `git clone --depth 1 --branch 1.21.1 --filter=blob:none --sparse https://github.com/InventivetalentDev/minecraft-assets`,
  sparse-checkout `assets/minecraft/blockstates`, `assets/minecraft/models/block`, `assets/minecraft/textures/block`,
  `zip -r client-assets.jar assets` and point `MC_CLIENT_JAR` at it (tested 2026-12-15: a 1.9 MB jar, `blocktex.Jar`
  and `build_tables` read it; a full `views.py` run was not tried).
- **Builds**: Planet Minecraft is blocked by the cloud's network unless Robb allowed its hosts (asked 2026-12-15). Else
  a small GitHub workflow (the runner has the internet) downloads the listed files and hands them back encrypted the
  way `ci/ui-probe/publish-out.sh` does. Keep downloads in `/mnt/project-files/mainisland/builds/` (private, lasts),
  never in the repository; `BUILDS.md` beside the generator lists author, page, licence quote, sha256.
- **The generator** lives in `AetherionHub/tools/mainisle/` (the Hub owns the main island) with its own `README.md`
  like the isles'. It may import the Morningbell toolkit and the Mining kit like Brightwater does.
- **The swap**: the whole box of the old map goes, from the world's floor (y -256) up, like Brightwater replaced
  Eldervale's whole box; every skill isle's box stays byte for byte. Fable writes `export.py` and a graft rehearsal;
  with the survey it can graft into a **copy of the real world in the cloud** and render the result next to the isles.
  Running it on the server is the Opus live round.

## 4. The run, step by step

Push after every step to branch `claude/mainisland` (from `origin/main`); every step leaves something usable and is
finished before the next begins. Keep `docs/mainisland/PROGRESS.md` current after every push (done, next, how to
resume, open problems): if the Fable quota runs out, Opus continues from that file without asking. Post a short note
with pictures in the thread after steps 1, 2 and each district, and in between whenever there is something to see
(what you imagine, how it goes); pictures are working renders, not staged productions.
Helper agents are allowed for research and for independent pieces of work when they raise quality (Robb: heavy
token use is welcome); one mind keeps the masterplan.

0. **Research** (`RESEARCH.md` section 6): fetch the survey; analyse the old island district by district with renders
   (`docs/mainisland/ANALYSIS.md`: what works, what is oversized, which buildings are worth lifting if D3 allows,
   where NPCs and systems really stand, view distance, what else is in the box); references and the build shortlist
   with licences (`docs/mainisland/REFERENCES.md`).
1. **Masterplan** (`docs/mainisland/DESIGN.md` + rough pictures: a drawn top-down plan and a few quick renders, no
   staged previews; then straight on): the decisions taken; two or three layouts drawn and
   compared, one chosen with reasons; the island's outline, mountain, watershed, rivers, bay, cliffs, underside; the
   districts with job, size, height band, palette and landmark; the road network (five spokes + rings), the edges,
   the vantage points; time budgets (walk, sprint, horse) between the capital and every pad and gate; pads on the rim
   with their arcs to each isle checked against the isle boxes; the Borderlands' plan; the arrival film's route and
   shots; where every strand's NPCs stand (a table npc id -> district -> spot with its stage, section 2b); the habitat
   map (section 2b); what each Origin extra becomes (D4).
2. **The landform**: terrain, water, underside, the **main roads** (they come first, everything hangs on them),
   district plates as a generator; `check.py` (every place on a path; rivers run downhill and end in the bay or off
   the rim; no organic straight line longer than seven blocks; the isle boxes and the pads' arcs clear; spawn, harbour
   lane and capital in sight lines; from step 3 on also the NPC stages, the block audit and the tree check of section
   2b); previews (top, oblique from
   the bay and from each isle's landing, a ground walk along each spoke). Fix what reads wrong before going on.
3. **The districts**, in order of importance, one at a time, each complete and pushed (buildings from the shortlist
   and our kit, props, lamps, NPC stages, habitats, people's marks, places, check green, previews, `PROGRESS.md`): the
   capital with the harbour (the first thing everyone sees) -> the mining
   spoke -> Clucksworth -> the Borderlands with the Crypt -> the Colosseum and the crossing -> the timber and fishing
   spokes -> the mountain and the wild places. Then a whole-island pass: silhouettes, sight lines, night look.
4. **Props**: reuse the existing families where they fit (A10), add a main-island family in
   `AetherionItems/tools/gen_world_props.py` from code **8600** (check `gui_icons.json`: `turtle_scute` is used up to
   8567), placed into `decor.json`; seats for benches; every new pack file covered by `build_served_pack.py` COPY
   (snippet in section 7). Props grow with the districts; this step finishes the family and its checks.
4b. **Detail pass** over the whole island, like a build team's last week: walk every road and bridge in renders, fix
   edges, transitions, empty corners, repeated patterns, stray blocks (the audit list), NPC stages, habitat ground,
   lamps at night, silhouettes from each isle. Robb: "wie geleckt".
5. **Places and config**: `places.py` writes everything the systems need into `AetherionHub/tools/mainisle/out/config/`
   (not into any jar yet): Hub spawns, `island-pads`, mainland names, a new `origin.yml` draft for the extras kept;
   Quests `road-spots` and the NPC spot table (with stages); Items places (the district names top right), the
   Borderlands ground table (same format as `borderlands-ground.bin`), wrecks and King's Road sites, the altar and its
   arena, the Crypt zone, the Colosseum pad; `pet-habitats.yml` (strict area + painted zones), `areas.yml` borderlands
   zones for nether pets, animal pens; the minimap sheets' source; the wall map's table (`gen_world_map.py` input).
6. **Stage and graft**: `export.py` (region files of the box, `decor.json`, manifest), a graft rehearsal on a made-up
   world, then the graft into the surveyed copy with the isles beside it and renders of the result.
7. **Report**: a section in `docs/PROJECT_STATE.md`; `docs/mainisland/OPUS.md` = the rewiring list for Opus (every
   file of `TODAY.md`'s coordinate list, what moves where, what is retired, the arrival film, the live round's
   order). List what is only built and never seen in a client.

Then, with budget left: critical passes of your own on the weakest district or view, until you would show it to the
best builders you found in step 0. Stop only when it is the best island we have. Only after that, if budget is still
left: the harbour arrival film on the new lane (A11), else it stays for Opus.

## 5. Left for Opus (after this run)

Rewire every NPC (spots, presets, wipe old placements: no migrations), the strand spots and arrows, the pads (live
config) and their names, the arrival film's lane and spiral (a new harbour arrival scene, unless Fable built it, A11), the camps, the place plate, the Borderlands systems on
the new ground (ground table, wrecks, King's Road, altar, Crypt zone, Vex's yard), the Colosseum pad, the dungeon gate,
the Origin layer rebuilt clean from Fable's choices, the minimap sheets, the Atlas book, the wall map, the Journal's
texts that name old places; then the live swap round (survey, backup, graft, configs, pack, restart). Old Origin
player profiles and anything bound to the old map are wiped, not migrated.

## 6. How to check without a server

Everything above is checked offline: the generator's `check.py`, previews in the game's light, the graft rehearsal on
the surveyed copy, `gen_world_props.py`'s own model checks, `mvn -pl <module> -am package` if any Java is touched (CI
`compile.yml` runs on every push). What only a client or the live server can show (NPC bodies, pads in flight, the
film, crops, mobs): say "only built" in the report.

## 7. Robb's hard rules (every one has been broken before)

1. **No vanilla villagers.** Every NPC is a FancyNpcs person with its own painted skin.
2. **No vanilla title/subtitle text**, nothing in **chat** (NPC talk, quest status, discoveries). Bubbles, place
   card, caption plate; `docs/UI_SYSTEM.md`'s zones.
3. **English by default**, German only for a player who chose it (never by client locale). Place names English.
4. **No vanilla particles.** Effects are display entities (Core `Vfx`, `DisplayVfx`, `LightPillar`).
5. **Vanilla fall damage** everywhere; a fall off the island kills. No rescue, no rails.
6. **Real recorded sounds only**, never synthesized.
7. **No migrations before the beta**: old data is wiped.
8. **Tunable numbers central** (config or the generator's constants).
9. **All lamps are custom props** with a light block; no vanilla lantern or torch as light, no vanilla work blocks
   as scenery, nothing glows through walls. Every place on a path; twelve blocks between talking NPCs.
10. **Proportion**: nothing oversized without a reason; the island compact enough that every district has a job.
11. **Builds**: our own kit or public builds whose licence allows server use (credited); downloads and survey data
    never in this public repository; no hosts, keys, ports or server paths in it either.
12. **No old trash**: what the new island replaces is gone (code, config, world) after the Opus round.
13. Robb is asked before big assumptions: take section 0's recommendations only where he did not answer, and list
    every assumption in the report.
14. Own branch, push after every step, never commit to `main`, never merge, never deploy, never touch a server or
    Robb's PC.
15. Nothing out of place (section 2b): the block audit is green, every NPC has its stage, every habitat zone is made
    of what it claims, no tale chests, no vanilla containers as scenery.
16. Every new or changed resource-pack file must reach the served pack through `build_served_pack.py` COPY:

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

## 8. Not verified from the cloud (2026-12-15)

- Everything live: NPC places, pads, spawns, the Crypt's extent, what else lies in the box: the survey answers it.
- Whether mmo-d's `world` is a copy of mmo-r's (it carries the Borderlands zone): the survey's `info.txt`.
- Whether Planet Minecraft's downloads work without a browser (some pages hand out files only after a click on the
  site): try the hosts if allowed, else the workflow, else list the builds for Robb.
- The bought map's purchase licence (D3).
