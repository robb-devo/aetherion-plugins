# The Foraging Isle: progress log

How to resume: read `HANDOFF.md` (the brief), `DESIGN.md` (the masterplan), this file (what is done and next), then
`AetherionForaging/tools/isle/README.md` (how to build and look). Branch `claude/forage-isle`; push after every step.

## Done

- **2026-12-17 00:58 CET, step 0 + 1 + bare landform.** Studied Fable's main island generator and the dungeon kit;
  measured the old isle (`ANALYSIS.md`); masterplan with three layouts compared (`DESIGN.md`); generator files
  `plan.py` (every coordinate), `land.py` (terraces as profiles round the Heart, mountainsides kept clear of roads,
  pools and stages, wobbled borders, spine ridge, water), `fill.py` (rock per forest, cover, roads, falls, biomes),
  `isle.py` (driver), `views.py` (named shots), `planview.py` (2-D plan). Bare build: 96,400 columns, 24 falls,
  34 s. Status pictures `/mnt/project-files/foraging/status/00_*`, `01_*`.

- **2026-12-17 ~01:55 CET, step 2: the ways.** `ways.py` builds the landing stage and return pad, the four gates
  (Ranger's Gate, Let-Down Bridge, Ember Lift, Root Arch), five bridges, Brinefall's boardwalks and rails;
  `land.seal` makes the gates hold on foot; `check.py` (29 checks on the main island's `check.py`: boxes, blocks,
  pads, loose pieces, held water, rivers, roads, the walk per gate, trees, lamps, marks) all green. Bare build 30 s,
  check 15 s. Status pictures `/mnt/project-files/foraging/status/02_*`.

- **2026-12-17 ~02:30 CET, step 3: the places.** `sites.py` builds 17 places on levelled plots (table in
  `DESIGN.md` section 10) and the six NPC stages (all 12+ apart, 7 x 4 room); `isle.py --sites` = bare + places.
  New plan pieces: the horn path goes on round the crag to the headland's tip, the resin path on through the Sun
  Prow's arch, a short path to the Heart Draft (`draft2_path`), the Gloam Chimney's base on the cleft's floor,
  CAST and WAYSHRINE moved to the built stages. `check.py`: 33 checks (new `stages`), all green; rails on half steps
  are marked (`marks.rails`) so the road check knows them. Status pictures `/mnt/project-files/foraging/status/03_*`.

- **2026-12-17 ~03:50 CET, step 4: the forests and the Old Heart.** `gen.py` (own trees per wood, tested against
  the fell), `forests.py` (keep-out, floors, rocks, fallen trunks, great mushrooms, planting, head room, crowns
  settled and capped, gates held against crown climbing, bamboo, bushes, plants, fell lanes and counts), `heart.py`
  (the Old Heart, never fellable), `fell.py` (the plugin's fell, shared by generator and checks). 945 trees, every
  forest over 60 fellable trees near the road (table in `DESIGN.md` section 11). `check.py`: 48 checks (new `fell`;
  `ways` walks twice: on the ground and over the crowns), all green. Full build 75 s, check 40 s. Status pictures
  `/mnt/project-files/foraging/status/04_*`.

- **2026-12-17 04:15 CET, step 5a: the Foraging props.** `AetherionItems/tools/forage_props.py`, 60 models on
  turtle_scute 9400..9459 (registered in `gen_world_props.py`; `world_props.json`, `gui_icons.json` regenerated):
  firefly-jar lamps (staff, wall, hanging, stand), the split-log bench, burnt-letter name boards in four mounts for
  the gates, bridges, lift, updrafts and forests, signpost boards and trade signs, the camps' and the wayside's
  pieces. Previewed sheet by sheet with `prop_preview.py`.

- **2026-12-17 04:39 CET, step 5b: the placer.** `decorate.py` hands the main island's placer the isle's tables
  and its own cases; `sites.dress` runs Fable's dress passes (loose ground, shutters, lamp seats, marks, sweep; not
  `hold_water`, the rim's falls are open on purpose) and then the props. Free-standing lamps are now the crooked
  staff with its jar over the way (`sites.lamp_post` sets the mark on the ground; posts on bridges, walls and
  pillars keep the jar on top). Fixed on the way: the timber bridge built a bank and a lamp at y -1 where no road
  goes on (Chimney Footbridge's east end), the Heart door's lamp posts floated, the Lumber Board had no boards behind
  it. 136 props (20 staff lamps), 16 seats; `check.py`: 57 checks (new `props`, the main island's without its
  capital), all green.

- **2026-12-17 04:51 CET, step 5c: the wayside.** `wayside.py`: the forests' names on T-posts where the climb's
  road first enters each (Elderwood's beyond the landing's own posts) and the Old Heart's at the summit road, eight
  signposts at the forks (eight more boards, 9460..9467: draft, ledger, camp, stilts, shrine, heart, arch, Let-Down;
  the Wayshrine's board now shows a candle), 35 foresters' traces by the forest roads (axe stumps, sawhorses, cut
  lengths, mushroom baskets, trail cairns). Snow layers count as ground cover for the props. 210 props, 57 checks
  green. The stilt path's fork has no dry corner (Brinefall's water), so no signpost there.

- **2026-12-17 ~05:20 CET, step 6: config drafts, stage, rehearsal.** `places.py` writes the server drafts into
  `out/config/` and proves them (58 lines, 0 bad): `forage-isle.yml` whole (19 places + 5 bridges as landmarks, the
  three updrafts seated on reachable dry tops with their rides modelled clear, the cast with the new `heart_keeper`),
  the Foraging `config.yml` patch (return pad 556..558/89/-218..-216, light footprint, the rite at the Wayshrine's
  prop, Miss Canopy at the landing, `isle-layout`: gates, lift, no-fell rule), the Hub patch (spawn, both pads), the
  Quests patch (`canopy_clerk` = Hollis Frost at the Frost Lodge), the pet habitats (5 strict circles, 117 zones, 97 %
  of each forest painted; Sunscar unpainted = any) and `forage-districts.bin`, the plugin's grove grid (72 x 39 x 70
  cells of 8 from 496 -56 -528, baked for paste 677 90 -116 rotation 180 so the plugin shifts it by nothing).
  `export.py`: 1,260 chunks (1,152 whole, 108 shared with strips that are not ours) in 9 region files, 7.0 MB,
  10.5 M blocks y -53..237, 210 props, 6 ropes, 16 seats; the main island's `graft.py` takes it (`ISLES`).
  `rehearse.py fake`: 18 proofs, 0 bad. `rehearse.py real` on the survey of 2026-12-15 with the new main island's
  stage grafted first (the world as live today): 14 proofs, 0 bad (24,340 other chunks the same bytes, the cut box
  block for block, decor 2,082 kept + 210 in, both pad arcs clear at arc 30, rollback hash-same). Three pictures of
  the grafted copy (`rehearse.py views`): from Forager's Leap, the flight, the landing looking back.

- **2026-12-17 06:06 CET, step 7: the polish pass.** A walk up the strand at eye height (`diag` tour, 31 pictures
  along the main roads) and the places' pictures, then (DESIGN.md section 13): the Old Heart's foot (7 roots, the
  bole flaring only over them), the gates kept in sight (trunks off the last stretch of road before each gate; the
  Ranger's Gate's towers now show from the Vale road), snow drifts on Frostpine's terraces (`forests.drifts`, the
  last pass, ~5,900 cells, never near lamps, props or gate-sealing rises), Sunscar's and the summit's ground in broad
  patches, the bamboo camp's roof in jungle boards, Old Wren's bower (moss roof, herb bed, split wood), the Gloam
  path onto the vent's shelf (the Chimney Footbridge's south rail opens over a step), rail pieces of one or two cells
  left out, and the Ember Lift's top stand moved onto the gangway (it stood on such a rail post). Windowed builds
  skip `hold_gates` (it needs the whole isle). Found on the way: Gloamwood fell to 54 fellable trees by its road
  when the sight corridor also cleared the road behind the lift: corridors now only on the way up to a gate.
  Final build: 922 trees, 210 props, 57 checks green; drafts, stage and rehearsals again (see the next entry).
- **2026-12-17 ~06:15 CET, step 8: the stage and the report.** The final build (commit `9454c192`) again through
  `places.py` (58 lines, 0 bad), `export.py` (1,260 chunks, 10,547,668 solid blocks) and both rehearsals (18 + 14
  proofs, 0 bad); the stage packed into project files `foraging/stage/forage-stage-e994a4ad.tar.gz` (2.8 MB, with
  its manifest, proofs and README); `OPUS.md` written; `PROJECT_STATE.md` has a section; the report to Robb with
  six pictures (project files `foraging/status/10_*.jpg`). The run stops here: Robb's walk comes first.

- **2026-12-17 10:33 CET, Robb's word: "Das sieht doch schon hammer aus! Gern live bringen."** The live round
  waited for the main island's polish (round `islepolish`, live 10:46 CET); main (`a945e8ba`) merged into the
  branch, and the real rehearsal ran again on the polished world: 14 proofs, 0 bad (2,380 props of other places kept,
  210 in; both pad arcs clear).
- **2026-12-17, the wiring (OPUS.md section 3), commits `1f925385` and `9ff574b8`:** `ForageGates` (gates with the
  district check, five samples before a turn-back, staff pass), `EmberLift` (the ride), updraft levels, no edge
  rescue, the Old Heart never felled, the rite on the prop table, notes instead of chat; then the cast with painted
  skins (Old Wren renamed **Old Hazel**: the Farming Isle has an Old Wren), the strand on the isle (FO3 to FO7, gate
  by gate, `Strands.forageIsle`), `/forage` after the lesson, the isle's minimap sheet (`forage_top`; `MiniMap`
  prefers a sheet with a painted tile under the player), the texts without the old isle's places, the jar's
  defaults for the new isle (`isle-layout`, the guide placed). 404 tests green.

- **2026-12-17, the live round `forageisle`:** PR #473 merged (main `44cad42b`), the bundle rehearsed on a made-up
  network of seven servers (a failing start on mmo-r puts every file back byte for byte; a clean run; `rollback.sh
  --all`), then run from Robb's PC: live 11:55-12:01 CET on all seven servers, no rollback (numbers in
  `docs/PROJECT_STATE.md`). After it Pell, Tamsin and Juniper still stood at the old isle's spots: the cast only
  created missing keepers. Moved at 12:10 CET with FancyNpcs' console commands, no restart; PR #474 makes a keeper
  walk to its anchor on start.

## Next

Robb's walk on the live isle; his findings first. PR #474 goes live with the next round that ships Foraging.

Seen in the pictures and left (OPUS.md section 9): the rings still read as terraces from the air; Gloamwood is a
dark-oak forest by day (its gloom is the game's light); Canopy Crown's own jungle trees are branchy with flatter
crowns than a vanilla jungle giant; Sunscar's roads are red sandstone (warm, a little uniform).

How to build and check (from `AetherionForaging/tools/isle/`, env as in README): `python3 isle.py <abs out>` (all),
`--bare` (ground, water, ways) or `--sites` (and the places), `python3 check.py <out>`,
`python3 views.py <out> set <shot ...>`.
