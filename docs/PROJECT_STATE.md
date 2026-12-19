# Aetherion — Project state (read this first)

**Current state, 2026-12-19 13:18 CET:** `main` `8c42f055` is **live on all ten servers** since round **polish1219**
(13:08-13:18 CET, all OK, 0 players, only the known Essentials and `deep_undercroft` errors; Helm NOT deployed, Robb:
panel later): PRs #497 (Bazaar payouts, booster off transfers, BossEngine attribute cache; Helm part not live), #498
(locked teleports show the way, the Hollow's flicker, smooth mills, swinging Fishing gates, `/scifi`), #499 (inn roof
/ dormer depth, double doors to the walls, turret houses, cherry trunks), #500 (custom doors, `DoorSwing`), #501
(land animals off network-wide, Undercroft polish). Pack `5b0233dd`. mmo-r: livepatch (449 cells, 6,428 acacia ->
cherry, decor patch); mmo-t: Morningbell sails and wheel as turning props. Bundle `staging/polish1219`, rollback
`rollback.sh --server <alias> | --blocks mmor|mmot | --pack | --all`; doors back: `world/mmor.doors-rollback.rcon`.
mmo-r holds 4 force-loaded chunks ([-1,-13], [1,2], [2,2], [3,2]), not from this round's patch.

Before it, **2026-12-19 03:28 CET:** `main` `69d2f314` is **live on all ten servers** (hub, mmo-t, mmo-r, mmo-i,
mmo-c, mmo-m, mmo-d, mmo-d1, mmo-d2, mmo-d3) since round **robblist** (03:17-03:28 CET, all OK, only the known
Essentials and `deep_undercroft` errors): Robb's list after walk2 (one quest card and at most one more under the
compass, one note at a time; Bark Blight and the beetles deleted; the Beta courier at Miss Ledger's corner, home-rev 2;
the Forage pad lands on the return pad, mmo-r Hub YAML `origin_to_forage.target` 557.5 90 -217, patched live) and the
zfight tool fix. Served pack `99fc499a` (02:55 by hand: 27 world props walk2's flicker pass had pushed outside the
model box -16..32 drew black and purple). **#496 "Turret houses" is reverted on `main`** until its island graft is
built (its NPC posts sit in rooms only the new doorways open); the cherry trunks of the bloom trees (flora.py, acacia
-> cherry) are in the generator but not in the live world either: both need a delta stage from
`AetherionHub/tools/mainisle` (tree library, cloud). Bundle `staging/robblist`, rollback
`bash staging/robblist/rollback.sh --server <alias> | --all`. Sections below that still say "NOT live" were written
before their round; this paragraph and "Live rounds since 2026-12-13" win.

Older snapshot: **2026-12-10** (the Exile's lamps, the Faded, the island's books and names, the King's Road in the Borderlands, section "The Exile at the isles' level; what the Exile and the Borderlands tell"; before it every Exile boss in its own modelled matter, section "Every Exile boss in its own matter; the rifts' shades, the site rites"; before it the summoning round). Older: **2026-12-09** (Mining strand nearly done: last polish live 2026-12-09, the big design items live the same day at 12:22 CET, section "The big design items after the last polish"; next Combat, then the other skills). Older: **2026-11-22** (live table below, handoff folder, beta work list); older sections keep their dates.
Newest section: **Robb's fourth run, round 2** (2026-12-06, after his test at 05:01 CET; at the end: EXP inside the status tile, the mission first top right, keys in words, the caption over the item name, the crab alone and dug out of the sand, sparrows on the Bell Steps, the map on Vince's lantern wall). Before it: **Robb's fourth run** (2026-12-06, PR #327, live since 04:03 CET; at the end: one place for each kind of screen info, EXP slower
and told in one spot, no vanilla XP bar, the lift's cage on its rope, the Haul Road repaired before the first
station, a stall for the gear trader, the wall map by the casino). Before it: **Robb's third run, round 3: the gaps closed** (2026-12-05, PR #318 + #321, live since 19:14 CET; at the end: the hub's moon gate at five wide, the chat net on the hub, the wipe's last stores). Before it: **Robb's third run, round 2: one display language, no chat, what really moved the camera** (2026-12-05, PR #316, live since 15:22 CET; at the end). Before it: **The private island's start, tidied** (2026-12-05; at the end). Before it: **Robb's third run: a wipe that reaches every backend, the first path, gallop, chest plates** (2026-12-05, PR #314, live since 13:26 CET; at the end). Before it: **The new Mining Isle: a pillar, 300 blocks down** (2026-12-04, live on mmo-r since 22:17 CET, own mine props since 22:52 CET; at the end). Before it: **Place names top right, and /place** (2026-12-04, live since 21:36 CET; at the end). Before it: **Round 5: Brann's anvil, old loadouts wiped, the last isle chat** (2026-12-04, live since 19:55 CET; at the end). Before it: **Brann's anvil: a drop hammer instead of the stone frame** (2026-12-04, live since 19:55 CET; at the end). Before it: **Mining test round 4: loadouts rebuilt as a wardrobe** and **Mining test round 3: the isle's set pieces and the specimen clutter** (2026-12-04, live since 19:11 CET; at the end). Before it: **Mining test round 2: guidance you can see** (2026-12-04, live since 18:46 CET; at the end). Before it: **Mining test round 1: quiet chat, every isle NPC in the bubble** (2026-12-04, live since 17:46 CET; at the end). Before it: **Jump pads: one fixed arc** (2026-12-04, live on mmo-r since 17:17 CET, the flatter arcs since 17:40 CET; at the end). Before it: **Temper's horseshoes have their own look** (2026-12-04, live since 15:37 CET; at the end). Before it: **Kip's ore line is a ride** (2026-12-04, live since 15:37 CET; at the end). Before it: **Three more hands at work on the Mining Isle** (2026-12-04, live since 14:59 CET; at the end). Before it: **Recipe Book: all armour under Armor, one shelf per skill** (2026-12-04, live since 14:59 CET; at the end). Before it: **Brann's forge house** (2026-12-04, live since 14:05 CET; at the end). Before it: **Lullveins package 3: Kalle's chain shaft** (2026-12-04, live since 13:10 CET; at the end). Before it: **Hilde's combat lesson, and the swing made visible** (2026-12-04, live since 12:31 CET; at the end: a ring at the crosshair for the swing's timing, a straw dummy, real monsters at a small graveyard on Morningbell). Before it: **Playtest fixes after the first run with a friend** (2026-12-03 evening, live since 22:59 CET). Before it: **Skill strand 1: Mining first, combat attached** (2026-12-03; see its section). Before it: **Private island round 5: an island that explains itself** (2026-12-01: Corin's talk never cut or under a card, a Shift + scroll lesson, faint suggested spots for the first production line, the island screens ring what the tour wants, models of the islands in the Isle Dock gates, clean starters, quarries 16 a minute and rising, spheres come back on mmo-i; live since 2026-12-02 03:39 CET). Before it: **Morningbell round 4: the island's own props, Dobb's quarry, the Aetherlex pays** (2026-12-01: every lamp a prop with real light, the quarry's adit, prop track and Dobb's working cart with a shove for coins, finger posts, boats and racks, a cleaner Flat and ring, thirteen wild pet kinds, Aetherlex sphere rewards network-wide; live since 05:16 CET). Before it: **Hub polish: a smooth sky and a guided first minute** (2026-12-01: smoother dragon and ship, the dragon greets newcomers through the moon gate, the welcome after the pack and the language, arrows to the moon gate, the tab list like on the game servers, Robb's track as the hub's music; live since 04:27 CET). Before it: **Morningbell round 3** (2026-12-01: calmer lessons, the first booster made by hand, the Aetherlex, a
drill one thing at a time, Old Clanger says what to do under the crosshair, block lamps with real light, Wren on the
Tower Meadow, a rolling quarry cart, six hidden chests). Before it: **Morningbell look: library builds** (2026-11-30: the isle's landmarks are professional builds from
Planet Minecraft, the harbour's ferry is the cog "Frieda", a wandering escarpment, rock islets, a working quarry; the
whole isle is live on mmo-t since 2026-12-01 01:07 CET). Before it: **NPC name badges and the talk field** (2026-11-30: every quest NPC and the Morningbell cast wear
one badge right over the head, the quest coin is pinned to it, and the talk field grows out of it, three rows a
page). Before it: **Onboarding fixes before the friends' playtest** (2026-11-30: films wait until their ground is
on the client, a calmer capital camera, the boat in open water, the mount comes to you, the arrows follow
the step you are at, back to Miss Ledger after the horse). Before it: **DEV wipe resets Morningbell** (2026-11-29
evening: the Full Player Wipe and the new "Restart MY Morningbell" button send a wiped player back to the
first bell). Before it: **Tutorial feedback and the hub in German** (2026-11-29 evening: the call ring that marks what a
lesson wants, gifts handed over like on the main world, 15 spheres that come back on a miss, Robb's own rubber duck,
the hub scrolls cut to fit). Before it: **Three hub fixes** (one language for the whole network, asked once on the
hub; sky events clear of the island; the gate always awake) and **Robb's night list** (2026-11-29 afternoon: island orders with prizes, land always for sale, the
airship and the Dock Marks decorations, chat rank once, titles that fit, Wendell and the higher sky ship at the hub,
Morningbell routed like every backend). Before it: **Tutorial isle Morningbell** (2026-11-28, new backend mmo-t, new
module AetherionTutorial) with its **polish round** of 2026-11-29 (farm and pet lessons, one booster, free visits) and
**Pet bodies 2.0** (same day: all 75 pets as modelled creatures, tool `Aethermobs/tools/petforge`).
Newest island state: "Private island round 5" (2026-12-01), on top of "Robb's night list" (2026-11-29) and "Island
round 4" under "Private island as its own game" (2026-11-28).
One page so a new session does not have to rescan the repo. Update the dated sections when they change.
Open work: the **beta work list** A-01..A-72 (Claude Doc "Aetherion: Beta-Arbeitsliste", copy in the project files
and in Robb's handoff folder, see "Where the truth lives"). Work it in A-number order, one item at a time.
Code health, the 2026-12 cleanup and its open decisions: [CODE_AUDIT_2026-12-12.md](CODE_AUDIT_2026-12-12.md) (the
2026-11-10 audit stays as history). Older beta list:
[BETA_AUDIT_2026-10-19.md](BETA_AUDIT_2026-10-19.md).
Ops, hosting and access details are deliberately **not** in this repo; they live in
the private `aetherion-ops/` folder on Robb's PC (`docs/OPUS_SESSION_BIBLE.md`,
`docs/LIVE_STATE_*.md`, `docs/BETA_AUDIT_OPS_*.md`).

## What this is

Minecraft MMORPG network "Lullvane" (called "Aetherion" until 2026-11-29; the code, the plugins and the lore keep that name) on Paper 1.21.1 behind a Velocity proxy.
17 Maven modules in the root reactor (one plugin each), SamuraiBoss and the Velocity plugin AetherionProxy with their
own poms, and AetherionHelm (staff panel, own builds): ~608k lines of Java in 1,826 files (2026-12-09), 55 unit test
classes (2026-12-13). CI (`.github/workflows/compile.yml`) compiles the reactor, AetherionProxy and SamuraiBoss, runs
every reactor test (`mvn verify`) and compiles the UI probe plugin (since the 2026-12 cleanup).

| Module | Role | Java LOC |
|---|---|---|
| AetherionCore | Shared API, network transfer, persistence, shutdown, exile content | 21k |
| AetherionItems | Items, combat, HUD, economy UI, recipes, resource pack source | 146k |
| AetherionQuests | Quests, onboarding acts, TalkUx, Codex | 55k |
| BossEngine | Boss framework + 43 boss YAMLs | 86k |
| Aethermobs | Mobs, pets | 37k |
| AetherionGuilds | Guilds, private/guild islands | 29k |
| AetherionDungeons | Dungeon gate (mmo-r) + instances (mmo-d) | 17k |
| AetherionHub | Hub pads, spawns, warps | 18k |
| SamuraiBoss | Standalone boss | 16k |
| AetherionMining / Foraging / Farming / Fishing | Gathering isles (Eldervale) | 20k / 16k / 11k / 9k |
| AetherionGnomon | Adaptive boss encounter. A test boss to check a concept, not part of the story or the game (Robb, 11-10): no work goes into it | 9k |
| AetherionBeta / Pit | Beta tooling, the hub (sky isle) | 3k / 2k |
| AetherionTutorial | Morningbell, the tutorial isle (role isle on mmo-t, role main on mmo-r) + its world generator | 7k (+ 6k Python) |
| AetherionProxy | Velocity plugin: sends the resource pack once per session (own build, JDK 25) | 0.3k |

Backends: **hub** (lobby + Pit), **mmo-r** (main world, capital, isles, bosses, market),
**mmo-d** (dungeons only: since round deepsplit 2026-12-17 the Undercroft alone; each floor of the Deep runs on its own
small backend **mmo-d1 / mmo-d2 / mmo-d3**, see "The Deep on floor servers" below), **mmo-c** (exile/story), **mmo-i** (private + guild islands), and since late October
**mmo-m** (the mine server; since the 2026-12 cleanup Jawcamp and the old mines are gone, and since 2026-12-13 it
hosts the Lullveins, section "The Lullveins move to mmo-m"), and since 2026-11-28 **mmo-t** (the tutorial isle, world
`morningbell`; every new player starts there, see "Tutorial isle Morningbell"). On 11-02 mmo-m was behind `main` on Core, Items and Quests, had no
Helm agent and lacked the `aetherion-armor` datapack the other backends carry; nothing there is meant for players yet.

## Island fixes 2026-12-19: the inn's roof, double doors, turret houses, cherry trunks (cloud session, branch `claude/island-fix-1219`, NOT live)

- **Live = generator**: the capital's building cells on live match a bare build of `main` (24 of 341,677 differ, no
  cluster). Robb's hole in the inn's roof by the north wall was the generator's: a dormer ran back half the wing's
  *longer* side and opened the back slope (`kit.py _dormer_part`, now measured across the wing).
- **Double doors** (`kit.py _door`): both leaves swung into the middle; a pair now hangs on its outer jambs like
  vanilla's own pairing (the leaf whose partner is on its counterclockwise side: hinge right). 20 pairs.
- **Turret houses** (#496) back in.
- **Cherry trunks**: the bloom forest x 150..307, z -464..-315 stands on acacia live (~6,500 logs); no building on
  the island uses acacia log or wood, so `fill ... replace` per axis turns it to cherry.
- **Live without a graft**: `livepatch.py <live out> <new out> <dir> --skip 496,-528,1071,31 --cherry
  150,70,-464,307,102,-315` from two bare builds: 441 setblocks in 38 chunks plus the cherry fills
  (`apply.rcon`/`rollback.rcon`, forceload around each chunk) and `decor_patch.json` (18 props moved in the turret
  rooms; `livepatch.py --decor` patches the live decor.json, restart). Bundle in the project files
  `polish-1219/island-patch/`. Deploy: Quests jar (#496's quests-life.json), the rcon lines, the decor patch, restart
  mmo-r.

## The Hollow, creepier (2026-12-19 evening, cloud session, branch `claude/hollow-creepier`, NOT live)

Robb: "Das Licht in dem Tunnel, wirklich immer flackern machen", "abartig creepy sounds", "krasser Hall", a more
cryptic terminal, no vanilla monster sound at the orb (the sculk click), the hum stays, a very faint heartbeat. All in
Items `HollowLife`, sounds are recordings of the game (pitched, layered), no pack change.
- **Flicker** (`state`): every lamp stutters all the time (2-tick steps: ~48 % on, ~22 % weak glow, ~30 % off), and
  about one window in seven it drops out for half a second to two. Tube props swap lit/dead with it; the catch click
  plays on one catch in three.
- **The hall** (`echo`): every Hollow sound repeats 2 to 5 times, later, quieter, a little lower, from further in the
  rock. Your own steps (every 2 blocks walked on the ground, not sneaking) answer from behind you; rarely, after a walk,
  2 to 4 steps go on behind you once you stop.
- **Tunnel** (`creep`, not within 12 blocks of the orb): a low portal drone every ~6 s and every 10 to 25 s one of:
  knocking on iron, a scrape, a slowed allay lullaby, a far trapdoor, a number station, breath right behind you, a
  creak, a soul-valley whisper, a ringing in the ears.
- **Orb**: beacon hum kept; the sculk click is gone; a warden heartbeat at 0.05-0.18 volume within 16 blocks,
  quicker closer in; every 8 to 21 s a glitch (wrong notes dying into a beacon power-down, a breath in, a stuck relay,
  something deep turning over).
- **Terminal**: pressing blacks out every lamp for the presser (~1.3 s) with a power-down, then the surge; the note is a
  `whisper` (no chime) with cryptic lines (binary "wake", 1.23.1.11.5, "OBSERVERS: n+1", the name backwards, a
  server-wide countdown from 4096, ...), sometimes a hex row.
- Deploy: Items jar, restart every server that loads it.

## Polish 2026-12-19: locked teleports, the Hollow, turning things (cloud session, branch `claude/polish-1219`, NOT live)

Robb's picks from the polish list (English first, German at the very end; the HUD stays as it is).
- **Locked teleports** (Hub `LockedPlaces`): `/farm`, `/mining`, the Teleports page & co. on a locked place show one
  note: "<place> · locked", how it opens, "/farm again: the way". The same command within 30 s puts the camp or the
  isle's Leap pad on the compass (`CompassGoal`) with ground arrows for ~20 s. Southridge (`mines`) opens on a walk-in
  (radius 30) like the other camps.
- **The Hollow** (Items `HollowLife`): office-tube flicker (`state`, same for everyone), the tube prop swaps to
  `secret_beacon_off` (9639, new pack model) while out, a relay click when it catches; the figure turns to face a
  player whenever nobody looks at it; Core `PropSpin` turns the rings round the seed (9629, -27 deg/s).
- **Turning things**: Guilds `MachineFx` mills, wheels, stones and reels glide 30 ticks ahead like `PropSpin`
  (no halt per second). The Morningbell windmill/forge-wheel patch is generated (project files
  `polish-1219/morningbell-turning/turning_patch.json`, 266 cells, 2 props); apply with `apply_turning.py` on mmo-t
  at deploy (rcon lines + decor.json, restart).
- **Fishing Isle gates** (Fishing `FishGates`, models `fish_props.py` 8526 frame, 8527 leaf): the frame stands, the
  leaves swing open over 16 ticks with a door sound; each gate reads its walkway at runtime (recentred, piles on the
  outer walkway cells, +0.5 on bottom slabs), so no pile over air and no gate sunk in a slab.
- Deploy: Hub, Items, Core, Guilds, Fishing jars; the served pack (new models 9639, 8526, 8527).

## Round islewalk: the island walked through (2026-12-18, cloud session, branch `claude/islewalk-final`; live 2026-12-18 13:42-13:54 CET, round islewalk, PR #484-#487)

Nine branches of the round in one PR on `main` `f2ed029`. Built and checked in the cloud, live since round islewalk (2026-12-18 13:54 CET). The bullets
"Turret houses", "Beta courier" and "Round walk2" further down are later rounds: walk2 and the courier are live since
2026-12-19 02:12 CET, the turret houses (PR #496) are not live yet.

- **Island** (`AetherionHub/tools/mainisle`): the crane's slewing head on the crane house and the cog under it; the
  Tarn toll bar across the bridge head with its path level; Anker Harbour's west end eased; prop placement rules
  (nothing on water, on another prop's post, in a doorway, no twins, no seat before a wall; 12 seats fewer); Lucky
  Vince's as a noble house (brick on a blackstone plinth, gilded sconces, `w.marks["casino"]`: 6 slots, 2 roulette);
  Clucksworth's wheel at yaw -90; Heronmere (the marsh behind Clucksworth) on the place plate; the Foraging Isle's
  sawyer's desk (`AetherionForaging/tools/isle/sites.py`) and one tree, one wood.
- **Turret houses** (round walk3): `town._open_turret` opens a two-wide doorway in the walls of a corner turret / tower house where they stand inside the house, on every storey (no tower walls across the rooms).
- **Beta courier** (round walk2): `BetaNpcService.moveHome` moves the capital's stored anchor once into the plaza's NW corner (`npc.home-rev` 1); later admin placements stay.
- **Round walk2** (2026-12-19, Robb's second walk, 13 points; branch claude/walk2): essence count = chip line top right (`PlaceChip.source`, SpiritCatcher); respawn at the area camp of the last death (HubListener.areaCamp); Rook no longer speaks at the Deep gate; Scribe text lower; Beta menu names without italics; city signposts strict, benches take their sitters (`life.seat_fix`), stray open trapdoors off, vanilla rails = pack `rail` props and carts kept off tracks, Shabby Mine flights reach the top, wall/Borderlands towers vary their caps, pack build raises coplanar prop faces (`tools/zfight.py`, flicker), Hollow: cold `secret_beacon` lamps (9638), figures, wider spiral, `HollowLife` (flicker, orb hum, pressable terminal; `hollow.marks` from hollow_cols.py).
- **The Hollow** (`secret.py`, models `AetherionItems/tools/secret_props.py` 9620..9637): a long hidden way from a
  crack under Skyreach's west rim to a small room; check `secret` walks it (`Walker`).
- **island.json** (`islandfile.py`; export, graft, delta and rehearse carry it like scenes.json, manifest
  `island_file`): 1 notice board, 8 casino machines, 13 herds (25 animals, `fauna.py`), 15 hidden chests (`hidden.py`;
  the three grotto chests hang a vine curtain, which check.py counts as theirs). Items and Quests read it from the main
  world's folder; no file, nothing happens.
- **Items**: `IslandFile`, `IslandCasino` (Vince's machines from the file), `IslandFauna` + `FaunaRules` (herds only
  into chunks with their entities; hold, release, stray; config `island-fauna.*`, default on), `SafeGroundWard`
  (Borderlands safe ground hurts instead of despawning).
- **Quests, notice board and hidden chests**: source: the generator's `island.json` in the main world's folder (`isle/IslandFile`; no file or section, nothing
  happens): `boards` and `chests`. Config `notice-board.enabled`, `island-chests.enabled` (both default true).
- **Notice board** (`isle/NoticeBoards`, `BoardJobs`, `BoardDay`, `BoardLedger`, `BoardMenu`, `BoardJob`): a click box
  (Interaction, tag `aeq_notice_board`, not saved, swept before it is put up) over each board's face; the board is a
  guest speaker of the talk and its menu stands beside it in the quest card's look (`TalkUx.menu`): today's three jobs
  (hook, ask, pay, taken or done) and a slip per job (Take/Back, Hand in/Drop/Back). Jobs: `board/jobs.yml` (18 for
  the pool `lullvane`, gather/kill/deliver/craft/find; a copy in the plugin folder wins; checked on load and by
  `BoardJobTest` against the repository). Three a day, the same for everyone, the day turns 06:00 Berlin; each job once
  a day, one held at a time; the held job is a card top right and takes part in the errands' lead (arrows, compass);
  deliveries are a reply in the NPC's small talk; pay through the purse and the skills' EXP, said in a note.
  Per-player day: `board-jobs.yml`.
- **Hidden chests** (`isle/IslandChests`): an exploration chest on every `chests` cell (spot `main_<id>`, idempotent,
  stale `main_` spots removed), its name plate placed where it is seen whole (`chest/PlateSpot`); "Hidden chest 3 of 15"
  in a note, 250 coins once for all. Finds: `island-chests.yml`.
- **The people's walk and work** (Quests): `Gait` walks
  them at an even pace with eased starts and stops and corners walked round (GaitTest simulates the client's glide and
  limb swing), a wide turn on the spot is a pivot shuffle, the last step onto a post comes along its facing. Every
  work of the plan has its thing in front (`mainisle/acts.py`, check `life_acts`, `test_acts.py`); a thing beside the
  post turns the NPC (`work_yaw`), a thing a few steps off is walked to and back (`work_way`). Shipwrights' tools are
  pack models (`AetherionItems/tools/ship_tools.py`, turtle_scute 9690..9698); `life.py REST_HAND` gives quest NPCs a
  fitting tool between works.
- **Voices**: the NPCs type in the rhythm of speech (Quests `NpcVoice`, `NpcPresence`), soft key strokes from the
  game's own recordings (`gen_npc_voice.py`, events `aetherion:npc.key.*`); Wendell on the hub the same (Pit
  `HubGreeter`).
- **Motion** (Core): mill sails and water wheels turn without a halt (`PropSpin`/`WorldDecor`, at most 144 degrees a
  second); street lamps light and go out over a few seconds (`LampFade`, config `scenes.lamp-fade.*`, dim models
  `fade_props.py` 9660..9679). The Morningbell windmill patch (`AetherionTutorial/tools/isle/turning.py`,
  `apply_turning.py`) is not part of this round's deploy.
- **Waving cloth** (pack): `cloth_props.py` moves the flags' cloth in two core shaders
  (`rendertype_entity_translucent_cull`, `rendertype_item_entity_translucent_cull`; `newer_clients.py` overlay,
  `build_served_pack.py` copies them), 22 flag models anew; `cloth_props.py --audit` must find 0 marker pairs.
- **Two asks of 2026-12-18**: no animal comes on its own on any server (Core `NoWildAnimals`: natural and chunk
  generation spawns of land animals refused in every world, wild leftovers by Paper's kept spawn reason removed on
  chunk load and at boot unless tamed, named, ridden, leashed or a pet; our CUSTOM spawns, eggs, commands, breeding
  and water creatures stay; `no-wild-animals.enabled`, default true; Items' `LandAnimals` keeps locking mmo-r's
  `world` further). The lobby reads "the Hub", never "the Harbour Lobby" (`ServerNames.display`).
- **Build and stage**: check.py 77 of 77 green, scenes.py 0 warnings, places.py 0 bad (drafts in `out/config`, the
  bundled life plan anew); a delta stage onto the live island (`delta_of` `3cfe791c`, `blocks_sha256` `1fc1ce9e`,
  473 chunks, none of the Foraging Isle's box; 1866 props, 6 ropes, 215 seats; scenes.json, island.json) in the
  project files, `mainisland/stage/walk/`, rehearsed (made-up world 20 proofs, stand-in of the live island 9 proofs,
  0 bad).

## The Deep on floor servers (PR "each floor on a server of its own", round deepsplit)

A Minecraft server ticks its worlds on about one core, so three runs at once on mmo-d shared one. Since 2026-12-17
the Undercroft (hub of the Deep) stays on mmo-d and each floor has its own backend: Velocity names `mmo-d1`,
`mmo-d2`, `mmo-d3` (ops aliases `mmod1..3`, folders `mmod1..3` next to the others), copies of mmo-d's folder without
its worlds, each with a void main world `deep` and the antechamber at its spawn.

- Roles in AetherionDungeons' config: mmo-d `role: dungeon` with `floors.servers: {1: "mmo-d1", 2: "mmo-d2", 3:
  "mmo-d3"}` (blank = mmo-d runs that floor itself, the old way); a floor server `role: floor`, `floor.number: N`,
  `remote-transfer.this-server: "mmo-dN"` (Core: `network.this-server` the same).
- The way down: the Undercroft's door opens a ticket in the shared folder `<shared>/deep/tickets/` (party, seed, hold
  time). Each member walking through hops to the floor server with the floor pending; the floor server matches the
  ticket by UUID, the first arrival starts the run in the warm world (`run.prebuilt` 1 per floor), the others join.
  When the run ends the ticket is marked ended, the door falls, and members go back up to the Undercroft (party formed
  again there). A run state is restored before any hop (Core `CharacterHost.beforeSend`).
- Each floor server writes `<shared>/deep/floors/floor<N>.yml` every 5 s (runs, max, ready); the Undercroft counts a
  floor older than `floors.stale-seconds` (20) as closed and says so at the door, a full one as full.
- Records: `<shared>/deep/records/floor<N>.yml`, seeded once from mmo-d's old `records.yml`.
- Heap (Robb 2026-12-17): mmo-r 12 GB, each floor 4, mmo-c 5, mmo-i 5, mmo-m 4, survival 4, mmo-t 3, mmo-d 3, hub 3,
  proxy 2 (53 of 62 GB). Takem Titans was removed from the host in the same round.

## Where the truth lives

- **GitHub `main` = live code.** Every jar on the servers is built from it.
- Build source: a clean clone of GitHub `main` at `IdeaProjects/_deploy/aetherion-plugins` (fast-forward it,
  build, deploy). Work happens on a branch in a worktree beside it, merged by PR before any deploy. The old ship
  worktree `mining-eldervale-progression-65660c` stopped on 10-21 and is not a source any more.
- Helm (staff panel, `AetherionHelm/`) is on `main` since PR #98; its jars come from the `aetherion-helm` release.
- The `IdeaProjects/` root checkout (branch `claude/polish-pets`) is **stale (09-28)** with
  ~6000 dirty files. Do not build or commit from it.
- The old agent prompts and briefs in `docs/prompts/` were removed in the 2026-12 cleanup (git history keeps them);
  `docs/prompts/texturepack_briefing/` (the October live-pack snapshot) stays.
- **Handoff folder** (since 2026-11-21): `Desktop\Aetherion-Handoff` on Robb's PC is the shared interface between all
  sessions (cloud and PC). Its `HANDOFF.md` is a log, newest on top: every session adds 3 to 5 lines after its work
  (date, what was done, where it lives, what is open) and puts copies of what it produced (plans, lists, reports)
  beside it. A cloud thread that cannot reach the PC parks its lines in the project files under `handoff/` and moves
  them over on its next PC access.
- Live jar hashes, deploy times and backups are logged per deploy in `aetherion-ops/docs/LIVE_STATE_*.md` on Robb's PC
  (newest on top); the table below is the summary.

## Live rounds since 2026-12-13 (newest first; details and rollbacks in `aetherion-ops/docs/LIVE_STATE_*.md`)

Since round deepsplit (2026-12-17) a full round covers ten servers; before it seven. Every round below was clean in
the logs (no stack line of ours) and nothing was rolled back. "Not seen in the game" holds for most of them.

| Round | When (CET) | PRs | What changed on the servers |
|---|---|---|---|
| polish1219 | 12-19 13:08-13:18 | #497 (no Helm), #498-#501 | all 10; Dungeons only mmo-d/d1-d3; pack `5b0233dd`; mmo-r livepatch 449 cells + cherry fill + decor patch; mmo-t turning props |
| robblist | 12-19 03:17-03:28 | Robb's list, zfight fix, #496 reverted | all 10, jars only + mmo-r Hub YAML (Forage pad target); pack `99fc499a` by hand at 02:55 |
| walk2 | 12-19 02:00-02:12 | #494, #495 | all 10; Core `320fe741`, Items `07c018b3`, Quests `93b4ab22`, AetherMobs `069abf1c`, BossEngine `dc6c654e`, Dungeons `dc7e7b81`, Beta `4e87b2e4`, Hub `1d849b96`, Pit `df5e50a0`; pack `f6774dc3`; 81 chunks grafted on mmo-r |
| deeptactics | 12-18 23:13-23:26 | #493 | all 10, jars only; Dungeons `b80dfbc0`, BossEngine `c9de7f71`, Items `bf11a891` |
| hollow | 12-18 19:50-20:02 | #488-#492 | all 10; Core `a1938f29`, Items `af3362e7`; no pack |
| islewalk | 12-18 13:42-13:54 | #484-#487 | all 10; Core `a4910847`; pack `931a979d` |
| vexfirst | 12-18 01:25-01:34 | (direct commit `d3bcef12`) | Quests `cd07c6ac` on the nine backends with Quests |
| questplaces | 12-18 01:13-01:23 | #483 | all 10; Core `6fe0731c`; pack `5d9e501b` |
| nickirun | 12-18 00:04-00:17 | #482 | all 10, jars only; Core `9d45ebf7` |
| hubmap | 12-17 21:21 | #481 | hub only; pack `4c66e360` |
| liftfix | 12-17 20:58-21:11 | #480 | all 10, jars only |
| deepsplit | 12-17 17:45-18:14 | #478 | the Deep's floors on mmo-d1/2/3 |
| islelife | 12-17 17:32-17:38 | #479 | all 7; pack `d13e8bdd`; 237 chunks grafted on mmo-r |
| deepway | 12-17 14:58-15:04 | #477 | all 7, jars only |
| deeppolish | 12-17 13:06-13:13 | #475 | all 7; pack `91b62f31` |
| forageisle | 12-17 11:55-12:01 | #473 | all 7; pack `d11c8e98`; new Foraging Isle "The Old Heart" |
| islepolish | 12-17 10:40-10:46 | #471 | all 7; pack `858d78fe` |
| deep | 12-17 01:41-01:47 | #469 | all 7; pack `70f1dcb4`; the Deep (dungeons rebuilt) |
| fishmode | 12-16 22:47-22:51 | | the six MMO backends; Fishing fix |
| mainisle | 12-16 16:22-16:27 | direct push `b40c3bab`, with #457-#462 | all 7; pack `70bb5eb1`, Items `a9f3a2cd`; new main island on mmo-r, the Stash, one combat curve |
| smoothbody | 12-14 00:30-00:33 | #455 | BossEngine `beee68b1` |
| mbfix | 12-13/14 | #454 | mmo-r/c/t/d only; the rest came with the later full rounds |
| lullsounds | 12-13 20:54-21:00 | #453 | all 7; Core `237a71fe`, Items `3a5d56f2`; pack `8425ccbc` |
| mbv2 | 12-13 19:38-19:46 | #451 | all 7, jars only |
| deadcontent | 12-13 | #448, #449 | all 7 |
| lullmove | 12-13 14:16-14:22 | #440, #442 | all 7; Core `3bce590a`, Mining `67b4e0b0` |

The tables of rounds 1 to 12 below are history.

## Live plugin builds (sha256 prefix, 2026-12-05 03:24 CET)

**Round 12, 2026-12-05 03:14-03:24 CET (round `fullrun2r2`, `main` `0294ff48`, PR #312, section "Robb's second full
run, round 2"):** all seven servers (six MMO backends and the hub), each restarted once, all empty: Core `e2ac99e1`
on all seven, Items `05279c74` and Quests `c040cc7a` on the six MMO backends, Mining `da5a856f` on mmo-t/r/c/m, Hub
`c5960d72` on mmo-r and the hub, Guilds `0992c0a1` on mmo-i; every other jar stays at round 11. Served pack
`b6498e53` (was `84c78ae8`; 5483 to 5522 files, 39 new, 18 changed, none removed). On mmo-r the Lullveins world was
generated anew ("the shape changed (4 -> 5)", "Lullveins ready ... (admins only)"). No rollback. After boot the
only ERROR line is the known Essentials "unsupported server version"; no stack line of ours. Not seen in the game.
Backups `backups/fullrun2r2`, rollback `staging/fullrun2r2/rollback.sh` (`--all`, `--server <alias>`, `--pack`; the
old Mining jar would generate the Lullveins anew in shape 4); the bundle is the never-merged branch
`claude/fullrun2r2-deploy`, folder `deploy/fullrun2r2`. Its first dry run stopped at the bundle's own pack check,
which looked for the carrier font and the text shader at the pack's root: `newer_clients.py` keeps both in
overlays only (`v1_21_1`, `ae_hud_*`), so a pack check must look there.

**Round 11, 2026-12-05 02:16-02:27 CET (round `fullrun2`, `main` `3284d381`, PR #310, section "Robb's second full
run, round 1"):** all seven servers (six MMO backends and the hub), every jar that changed, each server restarted
once: Core `8b56deee`, Items `0d76e862`, Quests `f9e599dc`, Mining `f51f3c96` (holds round 10), Hub `7baa3efd`,
AetherMobs `6a5ed64e`, Tutorial `a552f3db`, Farming `fbd53c82`, Fishing `f2161949`, Foraging `97807d4e`, Guilds
`b80df212`, BossEngine `c1e03d04`, Dungeons `cb4e5d00`, Beta `f058a99e`. Served pack `84c78ae8` (was `715a9d1f`;
5472 to 5483 files, the isle's models kept). No rollback. After boot the only ERROR line is the known Essentials
"unsupported server version". Not seen in the game. Backups `backups/fullrun2`, rollback
`staging/fullrun2/rollback.sh` (`--all`, `--server <alias>`, `--pack`); the bundle is the never-merged branch
`claude/fullrun2-deploy`, folder `deploy/fullrun2`.

**Round 10, 2026-12-05 01:53-01:59 CET (round `islepolish-20261205`, `main` `d681d5e5`, PR #309, section "The new
Mining Isle"):** Mining only: `484e2a7b` (was `5f22d0d6`) on mmo-t, mmo-r, mmo-c, mmo-m. Served pack `715a9d1f` (was
`3ff01424`): five world props (8454 to 8458) and the texture `lantern_glass_soul`. On **mmo-r** the isle's 400 chunks
swapped again (`tools/isle/swap.py`; the region files belong to the server's user now), `decor.json` (162 props
dropped, 422 new), and the live Mining `config.yml` patched (`mine-isle-districts`: one anchor; `mine-scenes`: the
crew spot `hale`). mmo-r was down 27 s; mmo-t, mmo-c, mmo-m restarted once. Boot clean: "WorldDecor: 422 props",
"Mining Isle: 22 districts, 6 NPCs placed", no new warning of an Aetherion plugin. Not seen in the game. Rollback
`staging/islepolish-20261205/rollback.sh` (the swap's backup lies outside the staging folder, behind the link `swap`).

**Round 9, 2026-12-04 22:45-22:52 CET (round `isleprops-20261204-2245`, `main` `7e52bf51`, PR #307, section "The new
Mining Isle"):** no jar. Served pack `3ff01424` (was `8360091e`): the mine's own world props (pit lamps 8450-8452,
station bell 8453, textures brass and bronze). On **mmo-r** `decor.json` of the main world swapped
(`tools/isle/swap.py --decor-only`: 162 props dropped, 162 new, same spots; 8452 x106, 8403 x27, 8401 x17, 8451 x8,
8453 x4) and one restart (25 s), since Core reads the prop list only at start. No chunk changed. Boot clean, "WorldDecor:
162 props", the proxy announced the new hash. Not seen in the game. Rollback `staging/isleprops-20261204-2245/rollback.sh`
(old `decor.json` and old pack back).

**Round 8, 2026-12-04 22:17-22:22 CET (round `isleswap-20261204-2220`, `main` `3330cbda`, PR #304, section "The new
Mining Isle"):** Mining only: `5f22d0d6` (was `3f700554`) on mmo-t, mmo-r, mmo-c, mmo-m; every other jar and the pack
as in round 7. On **mmo-r** also the world: the new isle's 400 chunks swapped into the main world's four region files
(`tools/isle/swap.py`, every other chunk untouched), the data pack `lullvane-deep-world` (overworld floor at y -256
for `world` and `lullveins`), `decor.json` (162 props), and the live YAMLs patched (Mining `config.yml` isle sections
and `mine-lift`, `lullveins.yml` `shaft-isle`, `mine-cast.yml` reseeded, Quests `forge-site.yml` at the new anvil).
mmo-t, mmo-c, mmo-m got `mine-lift.enabled: false` in their live Mining config. Rehearsed first on an isolated copy
of mmo-r (deeper floor, swap, jar, rollback byte for byte, a boot after the rollback). Boots clean: no stack line at
`de.aetherion`, no new ERROR; about 2,000 "Ignoring heightmap data" warnings on mmo-r are the chunks' first load under
the new height and do not repeat. Checked by console: blocks at the landing pad, the forge anvil and the shaft floor,
22 districts, 6 NPCs placed, forge station at 110,90,605, all four reachable through the proxy. Not tested: anything
that needs a player (lift ride, bells, Kip's line, mining, a walk). Rollback `staging/isleswap-20261204-2220/rollback.sh
--server mmor` (or `--all`): region files, YAMLs, `level.dat` and jar back; sensible only soon after the round, since
it also takes back whatever else changed in those four region files.

**Round 7, 2026-12-04 21:26-21:36 CET (round `placetool`, `main` `b4e19906`, PR #303, section "Place names"):** pack
unchanged `8360091e`. Core `7969f56d`, Items `fe47c70e`, Quests `ea8c78c4`, AetherMobs `af91cee5` (all six MMO
backends); Mining `3f700554` (mmo-t/r/c/m); Hub `1a237425` (mmo-r); Tutorial `62c3cabd` (mmo-t/r); Farming `ba13da4f`,
Fishing `915fb417` (mmo-r/c); Foraging `d7bc3421` (mmo-t/r/i/c); Guilds `9f24c5fc` (mmo-i). No Aetherion errors.

**Round 6, 2026-12-04 20:12-20:21 CET (round `placenames`, `main` `e868b30a`, PR #302):** pack unchanged. Core
`e4b27814`, Items `2ac40dde`, Quests `e4acc80c`, AetherMobs `9d9baf7d`, Mining `197af7c1`, Hub `41f18480`, Tutorial
`4e3e431d`, Farming `c3fb96d1`, Fishing `ab47cb1f`, Foraging `7609e1b5`, Guilds `06490783` (same servers as round 7).

**Round 5, 2026-12-04 19:45-19:55 CET (round `brannforge2`, `main` `79456b57`, PR #298, #299, #300, sections "Brann's
anvil" and "Round 5"):** pack unchanged `8360091e`. Core `018aa7a8`, Items `d102c9bc`, Quests `ec486d67`, AetherMobs
`cb1bbd20` on all six MMO backends; Mining `e8df2f97` (mmo-t, mmo-r, mmo-c, mmo-m); Hub `64085653` (mmo-r); Tutorial
`e1b4cae8` (mmo-t, mmo-r); Farming `8f553e9b`, Fishing `ddc676f3` (mmo-r, mmo-c); Foraging `57487a30` (mmo-t, mmo-r,
mmo-i, mmo-c); Guilds `2a029b4b` (mmo-i). Clean boot, only the known Essentials line on mmo-r, mmo-d, mmo-c. On mmo-r
Items took out exactly the 22 frame blocks round Brann's anvil (list in `plugins/AetherionItems/blueprint-forge-frame-removed.yml`;
log "the old stone frame round the anvil is gone (22 blocks...)", station hammerY 92.30); forge displays 108 -> 110,
texts 7 -> 6, shaft 53 unchanged, Lullveins `open: false`. Not tested in-game. Rollback: `rollback.sh --all` in the
brannforge2 staging folder (the frame blocks and wiped loadout files do not come back with it). The earlier staged
`brannforge` round (from `5173fc65`) was never run.

**Mining test rounds 3 and 4, 2026-12-04 19:02-19:11 CET (round `minetest3`, `main` `9115c738`, PR #295, #296 and
#297, sections "Mining test round 3" and "Mining test round 4"):** served pack `8360091e` (was `98133411`; the Pocket
Press medallion). Core `d0472fb7`, Items `72004ff6`, Quests `bc1800cf`, AetherMobs `78c870ad` on all six MMO backends;
Mining `eadad848` (mmo-t, mmo-r, mmo-c, mmo-m); Hub `838c6221` (mmo-r); Tutorial `1bf3d64b` (mmo-t, mmo-r); Farming
`80a0be9c`, Fishing `0bf16022` (mmo-r, mmo-c); Foraging `65358d3c` (mmo-t, mmo-r, mmo-i, mmo-c); Guilds `0d524523`
(mmo-i). One Java process per server, no player online, no stack line at `de.aetherion`, only the known Essentials
version line on mmo-r, mmo-d and mmo-c. Forge house 108 block displays + 7 texts and shaft 53 parts unchanged,
Lullveins `open: false`. The frame survey round Brann's anvil came back (copy in the project files,
`mining-test/brann-forge-frame-survey-20261204.txt`). Not tested in-game. Rollback: `rollback.sh --all` in the
minetest3 staging folder.

**Mining test round 2, 2026-12-04 18:36-18:46 CET (round `minetest2`, `main` `06bbdc1a`, PR #294, section "Mining
test round 2"):** served pack `98133411` (was `be9a825f`). Core `99c3cab9`, Items `8b0f3425`, Quests `7633cb19`,
AetherMobs `3cefbeca`, Mining `5c3f55c6`, Hub `1f4f7993`, Tutorial `99fe1b55`, Farming `fcb38ff0`, Fishing `34d9a945`,
Foraging `0ff4d459`, Guilds `71216313`, same servers as above. Clean boot, same Essentials line. Not tested in-game.

**Mining test round 1, 2026-12-04 17:37-17:46 CET (round `minetest1`, `main` `ae5829bb`, PR #292 with the flatter pad
arcs of PR #291, section "Mining test round 1"):** served pack `be9a825f` (was `659b7fd6`; the Canopy Cleaver
blueprint's parchment). Core, Items, Quests, Mining, Hub, Farming, Fishing, Foraging and Guilds built from that main on
mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m wherever each loads (AetherionHub `8abe2e91` on mmo-r replaces `949aa401`;
its boot log names the pad arcs 11, 17, 20, 20, 29, 26, 30, 30). One Java process per server, no player online, no
stack line at `de.aetherion`, only the known Essentials version line on mmo-r, mmo-d and mmo-c. Forge house 108 block
displays and shaft 53 parts unchanged, Lullveins `open: false`. Not tested in-game. Rollback: `rollback.sh --all` in
the minetest1 staging folder on the PC.

**Jump pads, 2026-12-04 17:08-17:17 CET (round `padarc`, `main` `039c36a0`, PR #290, section "Jump pads: one fixed
arc"):** AetherionHub `949aa401` (was `58fa16c3`) on mmo-r only. One player was online and got the countdown. Boot
clean, no stack line at `de.aetherion`. The way back from the Mining Isle flies 119 blocks high in this build; the
fix is in that section and not live. Not tested in-game. Rollback: `rollback.sh --all` in the staging folder
`padarc-20261204-1545`.

**Kip's ride and the horseshoes' look, 2026-12-04 15:28-15:37 CET (round `ridehoof`, `main` `79b909a9`, PR #288 and
#289, sections "Kip's ore line is a ride" and "Temper's horseshoes have their own look"):** served pack sha1
`659b7fd6` (was `300b1a0c`; 4 new files: the horseshoes' model and sprite, the item model and item definition of
`minecraft:iron_nugget`; none changed, none removed). Quests `491a0a1d` (was `308e95ef`) on mmo-t, mmo-r, mmo-i,
mmo-d, mmo-c, mmo-m; Mining `ab9e5a39` (was `5862d7a0`) on mmo-t, mmo-r, mmo-c, mmo-m. Items `50b9594f` and Core
`ccfea32f` unchanged. No world, no YAML by hand. No player online, no stack line at `de.aetherion`, only the known
Essentials version line on mmo-r, mmo-d and mmo-c. On mmo-r the forge house kept its 108 block displays and the
shaft its 53 parts. Not tested in-game. Rollback: `rollback.sh --all` in the staging folder
`ridehoof-20261204-1517` (backup of the same name; `--pack` puts the old pack back).

**Small points of the playtest plan, 2026-12-04 14:50-14:59 CET (round `smallpoints`, `main` `2c96a868`, PR #285 and
#286, sections "Recipe Book: all armour under Armor" and "Three more hands at work on the Mining Isle"):** Items
`50b9594f` (was `5d6e5072`) and Quests `308e95ef` (was `c6bd26e2`) on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m;
Mining `5862d7a0` (was `55da3cae`) on mmo-t, mmo-r, mmo-c, mmo-m. Core `ccfea32f` unchanged. No pack, no world, no
YAML by hand (the three crew spots came out of the jar's config defaults into mmo-r's `config.yml`). No player
online, no stack line at `de.aetherion`, only the known Essentials version line on mmo-r, mmo-d and mmo-c. On mmo-r
the forge house kept its 108 block displays and the shaft its 53 parts; text displays near the anvil 5 -> 7. The
console cannot run `/mineisle dev scene:status` (players only), so the three bodies are confirmed by the config
keys and the clean boot only. Not tested in-game. Rollback: `rollback.sh --all` in the staging folder
`smallpoints-20261204-1426` (backup of the same name).

**Kalle's chain shaft and Brann's forge house, 2026-12-04 (sections "Lullveins package 3" and "Brann's forge
house"):** Mining only, on mmo-t, mmo-r, mmo-c, mmo-m, two rounds. Round `chainshaft` 13:06-13:10 CET: `82cf51bc` ->
`6f70772c` (`main` `fb73d5b5`, PR #279 with #281). Round `forgehouse` 14:00-14:05 CET: `6f70772c` -> `55da3cae`
(`main` `d8cd3caf`, PR #282 with #283). No pack, no world, no YAML by hand (`shaft-isle` came out of the jar). No
player online, boots clean. On mmo-r the shaft stands at `18.5 90 590.5` (53 parts) and the house round the anvil at
`51 90 499` (block displays there 11 -> 108). The Lullveins stay `open: false`. Not tested in-game.

**Hilde's combat lesson, the swing ring, the Lull Drill's look, 2026-12-04 12:22-12:31 CET (`main` `442d4ba5`, PR #277
with #276, sections "Hilde's combat lesson, and the swing made visible" and "Lullveins package 2"):** served pack
sha1 `300b1a0c` (was `34c35fd0`; 12 new files: ten swing glyphs, the drill's model and sprite; 10 changed: the
carrier fonts of the base pack and its overlays, the netherite pickaxe's item model and definition; none removed).
Items `5d6e5072` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (was `2c0e4c4a`); Mining `82cf51bc` on mmo-t, mmo-r,
mmo-c, mmo-m (was `9949393e`); Tutorial `47e1485c` on mmo-t and mmo-r (was `951c03c1`). Core `ccfea32f` and Quests
`c6bd26e2` unchanged. Then the old graveyard on mmo-t's Morningbell, cell by cell over rcon: 220 set, 2 already
there, none differing (the spot was untouched on the live isle; the world's `isle.json` does not know the graveyard,
its marks and way come from the jar). No player online; boots clean (no stack at `de.aetherion`; the known
Essentials line on mmo-r, mmo-d, mmo-c and FancyNpcs' farm-island line on mmo-r; on mmo-d one vanilla "POI data
mismatch" line while Dungeons pre-built a floor world, origin not checked). Nothing tested in-game. The PC slept
through the first try in the night; the round ran once, at noon. The round's closing ERROR/SEVERE count reads the
whole latest.log, which also held the night's start: count per start instead. Rollback
`staging/hildering-20261204-015759/rollback.sh` (`--all`, `--pack`, `--cells back`; scripts: branch
`claude/hildering-deploy`, `deploy/hildering`).

**One forge, Lullveins packages 1 and 2, 2026-12-04 01:54 CET (`main` `582e25a6`, PR #272 with #271, #273, #275,
sections "One forge on the Mining Isle", "Lullveins package 1", "Lullveins package 2"):** Items `2c0e4c4a`, Quests
`c6bd26e2` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (were Items `5e06fc25`, Quests `94fe0e9c`); Mining `9949393e`
on mmo-t, mmo-r, mmo-c, mmo-m. Core `ccfea32f` unchanged; no pack. No player online during the round; boots clean
(no stack at `de.aetherion`; the known Essentials line on mmo-r, mmo-d, mmo-c and FancyNpcs' farm-island line on
mmo-r). What the jars did on their own at the first start: on **mmo-r** (the Mining Isle's host) Brann moved up to
the Forgehand's anvil (`forge-up: true` in `mine-cast.yml`, `forge-site.yml` written by Quests, the Forgehand's row
gone from `npcs.yml`); the other backends have no forge to merge (mmo-i and mmo-m still carry a Forgehand row for a
world they do not load, which is harmless). `economy.yml` is version 5 on all six (old file kept as `.v4.bak`). The
Lullveins world on mmo-r was generated anew (shape 2 -> 4, 16 old files removed) and is open to admins only, as
before. The drill's own look (PR #276) is NOT in this round. Nothing tested in-game. Rollback
`staging/forgelull-20261204-005959/rollback.sh --all` (jars only; scripts: branch `claude/forgelull-deploy`,
`deploy/forgelull`).

**Mining road, shared special ranks, Bonegraft carry, 2026-12-03 23:36-23:44 CET (`main` `0b1c0673`, PR #264 + #267 +
#268, section "Mining progression, one road front to back"):** Items `5e06fc25`, Quests `94fe0e9c` on mmo-t, mmo-r,
mmo-i, mmo-d, mmo-c, mmo-m (were Items `214f4232`, Quests `718c7f5d`). Core `ccfea32f` unchanged; no pack, no config.
Every server empty before its restart; boots clean (no stack at `de.aetherion`; the known Essentials line on mmo-r,
mmo-d, mmo-c and FancyNpcs' farm-island line on mmo-r). Shared rank records after the round: four (admin, coowner,
citrus, mvpplusplus). Nothing tested in-game. Open to look at: mmo-t's whole log counts 3709 ERROR/SEVERE lines, none
of them from this start; origin not checked. Rollback `staging/miningroad-20261203-232823/rollback.sh --all` (scripts:
branch `claude/miningroad-deploy`, `deploy/miningroad`).

**Playtest fixes, 2026-12-03 22:50-22:59 CET (`main` `c6ef6acb`, PR #263, section "Playtest fixes after the first run
with a friend"):** Items `214f4232`, Quests `718c7f5d`, AetherMobs `1a416f6e` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c,
mmo-m (were Items `9856d6fa`, Quests `cac5629e`, AetherMobs `953e5a65`); Mining `e4387fff` on mmo-t, mmo-r, mmo-c,
mmo-m (was `2d540f4b`); Guilds `134b45af` on mmo-i (was `5b61dafa`); Pit `b725c299` on the hub (was `348e4bad`). Core
`ccfea32f` on all seven, unchanged; no pack, no config. Every server empty for a minute first, mmo-t first; boots
clean (no stack at `de.aetherion`; the known Essentials line on mmo-r, mmo-d, mmo-c and FancyNpcs' farm-island line on
mmo-r). Nothing tested in-game. Rollback `staging/playtestfix-20261203-224430/rollback.sh --all` (scripts: branch
`claude/playtest-fixes-deploy`, `deploy/playtestfix`). **Found at the check: `plugins/AetherionItems/player-ranks.yml`
is one own file per backend, not shared** (mmo-t and the hub hold no rank rows), so the join overlay of this round
does not bring a rank given on another backend; ranks on the hub and mmo-t still need a shared file.

**Denser ground arrows and a hub sky without lanterns, 2026-12-02 22:41-22:54 CET (`main` `a7eeffbb`, PR #240 +
#241):** Pit `a9377cf2` on the hub (was `02032320`: the rising lanterns out of the sky's rotation), then Core
`45e43203` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (was `502a20bb`) and on the hub (was `fe58197b`): ground arrows
every 1.8 blocks, eight ahead, and with it the tilt on stairs on the hub too. **All seven servers run the same Core
again.** Every server empty for a minute first; boots clean (no stack at `de.aetherion`; known Essentials line on
mmo-r, mmo-d, mmo-c, FancyNpcs' farm-island lines on mmo-r, one vanilla "POI data mismatch" on mmo-d). Rollback
`staging/hubnolant-20261202-2240/rollback.sh --hub`, `staging/arrows2-20261202-2243/rollback.sh <alias>` (scripts:
branches `claude/hub-nolanterns-deploy`, `claude/arrows-denser-deploy`).

**The first minutes on MMO-R, 2026-12-02 20:17-20:24 CET (`main` `7f00d643`, PR #234, section "The first minutes on
MMO-R: arrival, Temper, camels, casino, quest offer"):** served pack `4adef661` (sha1, was `c143a0f2`: 56 new files,
the three casino pages and the 19 casino items, and 25 changed, `font/default.json` with glyphs E02D-E02F plus the item
models and item definitions of `gold_block` and eleven stained glass panes for CMD 8500-8522); Items `12e307ab`, Quests
`1fe6fd13`, AetherMobs `953e5a65` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (were Items `3edb226b` of the console
wipe round, PR #236, about 19:50 CET; Quests `67b5c010`, AetherMobs `781b8bcc`); Tutorial `e4fbfd1d` on mmo-t and
mmo-r (was `87c5f495`). Core, the hub and the proxy unchanged. Pack first, then every backend once it was empty for a
minute (all were), mmo-t first; boots clean (no stack at `de.aetherion`; only the known Essentials "unsupported server
version" on mmo-r, mmo-d, mmo-c and FancyNpcs' farm-island lines on mmo-r; mmo-r says "role main", mmo-t still "role
isle", 148 props and the summit bell). Backup `backups/mmorfix-20261202-2016`; rollback
`staging/mmorfix-20261202-2016/rollback.sh --server <alias> | --pack | --all` (the scripts: branch
`claude/mmor-first-minutes-deploy`).

**Copper in the Morningbell quarry, 2026-12-02 17:34-17:36 CET (`main` `e61ae671`, PR #233, section "Copper in the
Morningbell quarry: the island's own way to iron"):** Tutorial `87c5f495` on mmo-t and mmo-r (was `a5b0c46b`). Nothing
else changed (no Core, Items, Quests, pack or config). On mmo-t the quarry was patched in place: 9 cells set to copper
ore, none changed by hand before. Both backends were empty for a minute first, mmo-t first; boots clean (no stack at
`de.aetherion`; only the known Essentials "unsupported server version" and FancyNpcs' farm-island line on mmo-r).
Backup `backups/mbcopper-20261202-1629`; rollback `staging/mbcopper-20261202-1629/rollback.sh --server <alias> | --all
| --cells back` (the scripts: branch `claude/morningbell-copper-deploy`). An earlier, unused upload
`staging/mbcopper-20261202-1513` lies beside it.

**The summit bell and notes under the compass, 2026-12-02 14:07-14:15 CET (`main` `3fae8ec4`, PR #227, section "The
summit bell and notes under the compass"):** served pack `c143a0f2` (sha1, was `b1f43dc6`: adds
`models/item/world/bell_frame.json` and `morning_bell.json`, changes the two `turtle_scute` files for 8445/8446);
Core `ab34d567`, Items `dc617471`, Quests `67b5c010` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (were Core
`fe58197b`, Items `2b7fde8c`, Quests `73480951`); Tutorial `a5b0c46b` on mmo-t and mmo-r (was `fa9b80ec`). **The hub
keeps Core `fe58197b`** (nothing there draws notes). On mmo-t `decor.json` gains the bell frame (148 props) and the
summit was patched in place, cell by cell (28 cells set, none changed by hand before); the boot says "The summit bell
hangs at -50 102 -54". Every backend was empty for a minute first, mmo-t first; boots clean (no stack at
`de.aetherion`; only the known Essentials "unsupported server version" and FancyNpcs' farm-island line on mmo-r).
Backup `backups/summitbell-20261202-1305` (old jars, old `decor.json`, old pack); rollback
`staging/summitbell-20261202-1305/rollback.sh --server <alias> | --pack | --all | --cells back` (the scripts: branch
`claude/morningbell-bell-deploy`).

**Cleaner ground arrows and Wendell's "!", 2026-12-02 12:50-12:59 CET (`main` `a4a87b0b`, PR #230, section "Hub polish:
a smooth sky and a guided first minute"):** Core `fe58197b` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (was
`c4e3f8b5`) and on the hub (was `1a534949`: **the hub now runs main's Core like the game servers**); Pit `02032320` on
the hub (was `5c252c78`). One restart per server, each empty for a minute first; boots clean (no stack at
`de.aetherion`; only the known Essentials "unsupported server version" on mmo-r, mmo-d, mmo-c and FancyNpcs' farm-island
lines on mmo-r); the hub music data pack still enabled. Backup `backups/arrows-20261202-1248`; rollback
`staging/arrows-20261202-1248/rollback.sh <alias>` (the scripts: branch `claude/arrows-deploy`).

**Quiet hub sky, 2026-12-02 12:07-12:08 CET (`main` `b0333591`, PR #228, section "Hub polish: a smooth sky and a
guided first minute"):** Pit `5c252c78` on the hub (was `d2f1ee51`): the shooting stars and the rising lanterns make
no sound any more (Robb heard their chimes at random pitches as odd note-block music). Nothing else changed. The hub
was empty for a minute first; boot clean (no ERROR or SEVERE, no stack or warning from Pit, the hub music data pack
still enabled). Backup `backups/hubquiet-20261202-1206`; rollback `staging/hubquiet-20261202-1206/rollback.sh --hub`
(the scripts: branch `claude/hub-quiet-deploy`).

**Morningbell round 5, 2026-12-02 11:14-11:21 CET (`main` `61831b93`, PR #225, section "Morningbell round 5: a calmer
crab, a quiet isle, guidance inside menus"):** served pack `b1f43dc6` (sha1, was `230f9cad`: only
`models/item/world/weapon_rack.json` changed); Core `c4e3f8b5`, Items `2b7fde8c`, Quests `73480951`, AetherMobs
`781b8bcc` on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m (were Core `ac31ba75` on mmo-t and `1a534949` elsewhere, Items
`79c07f28`, Quests `146599c4`, AetherMobs `084f2bbd`); Tutorial `fa9b80ec` on mmo-t and mmo-r (was `c68e8f33`); the
regenerated island world on mmo-t (147 props in `decor.json`, 114 named spots, six hidden chests). **The hub keeps
Core `1a534949` on purpose** (nothing there asks the journal for a focus; the next hub round can take main's Core).
Every backend was empty for a minute first, mmo-t first; boots clean (no stack at `de.aetherion`; only the known
Essentials "unsupported server version" on mmo-r, mmo-d, mmo-c and FancyNpcs' farm-island NPC lines on mmo-r). No
probe. Backup `backups/morningbell5-20261202-1112` (old jars, old mmo-t world, old pack); rollback
`staging/morningbell5-20261202-1112/rollback.sh --server <alias> | --pack | --all` (the scripts: branch
`claude/morningbell-round5-deploy`).

**Private island round 5, 2026-12-02 03:38-03:39 CET (`main` `f19361c5`, PR #222, section "Private island round 5:
an island that explains itself"):** Guilds `5b61dafa` on mmo-i (was `1bc89a5f`; parked on mmo-r and mmo-d,
untouched). The three extracted starter templates were still the old bundled ones and were replaced on the first
start (grove `ecee620b`, quarry `a823bf62`, tide `3805b018`); the Isle Dock previews built 167, 127 and 121 boxes. No
Core, Quests, pack or config change. mmo-i was empty for a minute first; boots clean (no ERROR or SEVERE, no warning
from Guilds, all seven own plugins enabled, mspt 1.1-1.7 on average). Before the swap the live jar matched main's
Guilds entry for entry (267 entries, `drift.py`). No probe (single-plugin round). Backup
`backups/islandpolish-20261202-0319` (old jar, `plugins/AetherionGuilds` packed); rollback
`staging/islandpolish-20261202-0319/rollback.sh [--data]` (the scripts: branch `claude/island-intuitive-deploy`;
without `--data` it lists parts still waiting in `dock.owed` and puts the old starters back).

**Hub polish, 2026-12-01 04:25-04:27 CET (`main` `951741b0`, PR #219, section "Hub polish: a smooth sky and a guided
first minute"):** Pit `d2f1ee51` on the hub (was `223caa69`); the hub's TAB sorted by `%aetherion_tab_sort%` with
`%aetherion_tab_prefix%` for `_DEFAULT_`, `default` and `admin` (the two own prefixes in users.yml kept) and Core
`network.language-picker: false` (`tools/skyisle/patch_hub_config.py`); the data pack
`world/datapacks/aetherion_hub_music.zip` (54 overworld biomes, enabled); served pack sha1 `5c9c1ca5` (was
`253ff86f`: adds `assets/aetherion/sounds/hub/hall_of_realms.ogg`, `sounds.json` gets `hub.music`); AetherionProxy
`1d596d71` (was `d59f360e`, the `aetherion:pack` words). One hub restart and one proxy restart, the whole network
empty for a minute first. Boots clean: no ERROR or SEVERE, nothing from Pit but its own lines; TAB warns about four
missing optional config sections (refresh interval, date and time format, time offset) and uses its defaults. Before
the restart two proxy java processes ran in the proxy folder; the restart stopped both and started one. No probe
(hub-only round). Backup `backups/hubpolish-20261201-0421`; rollback
`staging/hubpolish-20261201-0421/rollback.sh --hub | --pack | --proxy` (the scripts: branch `claude/hub-polish-deploy`).

**Morningbell round 4, 2026-12-01 05:07-05:16 CET (`main` `f4b3a776`, section "Morningbell round 4"):** the served pack `230f9cad` (was `5c9c1ca5`: + world props, `turtle_scute` 8401..8440), AetherMobs `084f2bbd` on the six mmo backends (was `2b6eebe4`), Tutorial `c68e8f33` on mmo-t and mmo-r (was `173bfb75`), the regenerated island world on mmo-t (117 marks, 145 props in `decor.json`). Live probe (`probe6.mjs live`) 35/35. Rollback `staging/round4-20261201-0506/rollback.sh --server <alias> | --pack | --all`.

**Morningbell round 3, 2026-12-01 03:04-03:13 CET (`main` `1d0e7a26`, section "Morningbell round 3"):** Items
`79c07f28` and Quests `146599c4` on the six mmo backends (were `118ff5f9` / `1c711d95`), Tutorial `173bfb75` on mmo-t
and mmo-r (was `9f3b50d8`), the regenerated island world on mmo-t (109 marks, 16 props in `decor.json`, six hidden
chests seeded). No Core, pack, hub or config change. Every server was empty for a minute first. Live probe
(`probe6.mjs live QaTut01 --fresh`): 36 checks, 0 failures. Backup `backups/round3-20261201-0303` (old jars, old
mmo-t world); rollback `staging/round3-20261201-0303/rollback.sh --server <alias> | --all`.

**Morningbell look, complete, 2026-12-01 01:07-01:08 CET (`main` `fc1ba93`, PR #217, section "Morningbell look:
library builds"):** the regenerated island world on mmo-t (98 marks, 62 props in `decor.json`; the 11 "Tile entity
outside of the chunk" warnings are gone) and Tutorial `9f3b50d8` on mmo-t (was `27833c61`) and mmo-r (was
`a5a23cae`; the arrival film's ship, `ferry_cog.json`, is the cog "Frieda" now). No Core, pack, hub or other
backend change. Both servers were empty at the swap. Backup `backups/isle-part2-20261201-0110` (old mmo-t world and
jar, old mmo-r jar).

**Morningbell look, first part, 2026-11-30 ~20:35 CET (`main` `23e19d1`, PR #216, mmo-t only, section "Morningbell
look: library builds"):** the new island world on mmo-t (98 marks, 55 props in `decor.json`), Core `ac31ba75` and
Tutorial `27833c61` on mmo-t only (the other backends keep their Core and Tutorial: WorldDecor does nothing in a world
without `decor.json`), served pack `253ff86f` (was `762e5261`, adds the four market stall models 8322-8325). mmo-t
empty for a minute first. Backup `backups/isle-interim-20261130-2030`.

**Wendell click hint and update notices off, 2026-11-30 16:21-16:29 CET (PR #214, hub only):** Pit `223caa69` on the hub.
Wendell shows only his name at first; an action-bar hint ("Right-click Wendell to talk") repeats every 80 ticks until the
player has clicked him, and only then his dialog opens. Plugin update notices are off on all backends (FAWE
`notify-update-ingame`, Vault, GrimAC, PlaceholderAPI, DeluxeHub/Menus; 27 lines true to false, no restart, `fawe reload`
done). Players and OPs see no plugin messages. Backup `backups/fawe-noupdate-20261130-1628`.

**Wendell with the badge and the round talk field, 2026-11-30 15:59 CET (`main` `9f094b67`, PR #212, hub only):** Pit
`26ec5639` (was `0bd63be8`) on the hub; the hub's own Hub jar stays. The hub has no Quests, so Pit repeats the badge
and the field (`hub/HubBadge`, `hub/HubField`, same font `aetherion:npc` and geometry as Quests' `NpcBadge` /
`TalkField`); `HubGreeter` types three rows a page, a right-click turns the page, FancyNpcs shows no name. The badge
sits `greeter.badge-height` (default 1.6) over his seat; `HubPanel` stays for the outfitter stall. One hub restart,
empty for a minute first, boots clean; probe `probe4.mjs live QaTut01 --fresh`: 34 checks. Backup
`backups/wendell-20261130-1558`, `staging/wendell-20261130-1558/rollback.sh --server hub`.

**Badge for every NPC, round talk field, island choice only through the gates, 2026-11-30 15:17-15:22 CET (`main`
`feb885f7`, PR #209 + #210, section "NPC name badges and the talk field"):** 19 jar swaps, each server empty for a
minute first, mmo-t first, boots clean (only this morning's known lines). Quests `1c711d95` on mmo-t/r/i/d/c/m;
Fishing `69670885` and Farming `575c0e74` on mmo-r/c; Mining `c7f483ff` on mmo-r/c/m/t; Foraging `8f5695d9` on
mmo-r/c/i/t; Guilds `1bc89a5f` on mmo-i. No pack or config change. Live checked with `probe4.mjs live QaTut01
--fresh`: 34 checks, no failure. Backup `backups/polish-20261130-1515`, `staging/polish-20261130-1515/rollback.sh
--server <alias> | --all`.

**NPC name badges and the talk field, 2026-11-30 12:38-12:45 CET (`main` `607f99ef`, PR #207, section "NPC name
badges and the talk field"):** 8 jar swaps, each server empty for a minute first, mmo-t first, boots clean (only the
known Essentials, FancyNpcs, POI, Forgehand anvil, "Could not restore quest NPC" on mmo-i/mmo-m and "major version
69" lines). Quests `13d9a557` (was `43346152`) on mmo-t/r/i/d/c/m; Tutorial `a5a23cae` (was `9e122716`) on mmo-t
and mmo-r; live matched `main` before. Served pack `762e5261` (sha1, was `ba0fc3c8`) built from the live one with
`build_served_pack.py`: 13 new files (font `aetherion:npc`), nothing else changed; swapped 12:38:55, the proxy sent
it 12:39:33. Checked live with `probe4.mjs live QaTut01 --fresh`: 34 checks, no failure; no "NPC badge spawn
failed", no "Talk UI spawn failed", no exception from Quests or Tutorial. Backup `backups/badges-20261130-1240`,
`staging/badges-20261130-1240/rollback.sh --server <alias> | --all | --pack`.

**Served pack without the old Catch Sphere CIT rules, 2026-11-29 20:16 CET (`main` `7e1d21d9`, PR #204):** pack
`ba0fc3c8` (sha1) built from the live `d4a9efd2` with `build_served_pack.py`; only the eight
`catch_sphere_*.properties` (citresewn/ and optifine/) are gone, nothing else changed. No jar, no restart. Backup and
the way back: `aetherion-ops` `backups/pack-cit-20261129/README.txt`. Seen on the way, not touched: two Velocity
processes run (the one from 11-27 holds the player port and logs into a deleted file; today's 13:50 one failed to
bind and keeps writing latest.log), so the Helm gateway flips between connected and unreachable.

**DEV wipe resets Morningbell + Robb's data to zero, 2026-11-29 19:43-19:46 CET (`main` `6afe25e6`, section "DEV
wipe resets Morningbell"):** Items `118ff5f9` on the six mmo backends (Core stays `1a534949` everywhere, hub without
Items). All seven stopped once, empty for a minute, boots clean (only the known Essentials, FancyNpcs and quest NPC
lines). Robb's own data (one UUID) wiped while they were down, no backup (his call): 40 files, his entries out of 13
multi-player YAMLs, nothing named after him left; ranks, LuckPerms, TAB, configs and the QA account QaTut01
untouched. Scripts `aetherion-ops` `staging/wipe-20261129-1945` (`wipe.py plan|apply|verify <uuid>`), old Items jars in
`backups/wipe-20261129-1945`, `rollback.sh` (jars only).

**The first Grappling Hook from the Borderlands, 2026-11-29 18:20-18:25 CET (`main` `602d724e`, section "The first
Grappling Hook from the Borderlands"):** 20 jar swaps on the six mmo backends (hub and Pit untouched), each empty for
a minute first, mmo-t first, boots clean (only the known Essentials, FancyNpcs and POI lines). Items `5a20937e`,
Quests `fa942e15`, AetherMobs `6f5bac70` on mmo-t/r/i/d/c/m; Tutorial `c2a29f2a` on mmo-t and mmo-r. Checked on
staging first (`hook_stage.sh`: drops in and outside the Borderlands with real kills, Cinder with too little and
with everything, the hook pulls, `/morningbell ferry`, the Craftsman card only after the film), then live
`probe4.mjs live QaTut01 --fresh`: no failure. Backup `backups/hook-20261129-1825`,
`staging/hook-20261129-1825/rollback.sh --server <alias> | --all`.

**Ship arrival film, 2026-11-29 17:21-17:24 CET (`main` `70d33694`, section "Ship arrival film"):** 2 jar swaps,
each server empty for a minute first, mmo-t first, boots clean (only the known Essentials, FancyNpcs and Paper
reflection lines). Tutorial `4753092c` on mmo-t and mmo-r (was `6cbc32ac`); nothing else changed. Checked on staging
first (the live harbour's region files, the real client), then live `probe4.mjs live QaTut01 --fresh` (probe3 plus
the film: the newcomer sees the cog as 198 parts on one anchor, they are gone afterwards, the newcomer stands on the
quay in survival, the welcome ran): no failure. Backup `backups/ferry-20261129-1725`,
`staging/ferry-20261129-1725/rollback.sh --server <alias> | --all`.

**One HUD for the network, 2026-11-29 17:07-17:09 CET (`main` `468a1eb1`, section "One HUD for the network"):**
50 jar swaps on all seven backends, each empty for a minute first, one restart each, boots clean (only the known
Essentials and POI lines). Core `d8f0cf14` on all seven; Items `cceb22b5`, Quests `065da65e`, AetherMobs `fc8090f3`
on the six mmo backends; BossEngine `b8152a46` on hub/r/d/c/t; Mining `497b76a9` r/c/m/t; Foraging `137c3828`
r/c/i/t; Tutorial `6cbc32ac` r/t; Farming `863ccdd9` and Fishing `ecae8f55` r/c; Dungeons `21bc42ca` r/d; Guilds
`04d330de` mmo-i; Hub `33ea1ac3` and SamuraiBoss `fbf71cd3` mmo-r; Pit `2882c35f` hub (the hub's own Hub jar
stays). Served pack `d4a9efd2` (was `01eb2f82`): the cards, the focus element and the text shader's new codes.
Checked on the HUD staging copy first (real client), then live `probe3.mjs live QaTut01 --fresh`: no failure.
Backup `backups/hud-20261129-1720`, `staging/hud-20261129-1720/rollback.sh --server <alias> | --all | --pack`.

**Mounts and the first horse, 2026-11-29 16:44-16:51 CET (`main` `329c44aa`, section "Mounts and the first horse"):**
12 jar swaps on the six mmo backends (hub and Pit untouched: they belong to the hub thread this round), each empty
for a minute first, mmo-t first; boots clean. AetherMobs `2a302b1d` and Quests `a89e2801` on mmo-t/r/i/d/c/m. Checked
on staging first (real client, bench, a test bot through forge and stable), then live `probe3.mjs live QaTut01
--fresh`: no failure. Backup `backups/mounts-20261129-1643`, `staging/mounts-20261129-1643/rollback.sh --server
<alias> | --all`.

**Mainland after Morningbell, 2026-11-29 16:05-16:13 CET (`main` `e1293f91`, section "Mainland after Morningbell"):**
15 jar swaps, one restart per backend, each empty for a minute first, mmo-t first, boots clean (only the known
Essentials, POI and quest-NPC lines). Items `463d77b0` and Quests `686b304e` on the six mmo backends; Tutorial
`ec02dc17` on mmo-r and mmo-t; Pit `5011d1d8` on the hub; Core, AetherMobs and the pack unchanged. mmo-r live files
patched while it was down: Tutorial `main.spawns: []`, the Craftsman in `npcs.yml` at Temper's forge (52.5 60 116.5).
Checked: staging chain (newcomer lobby → isle → ferry → mmo-r, the stamp comes along; newcomers wait in the lobby
while the isle is down, twice), then live `probe3.mjs live QaTut01 --fresh`: no failure. Backup
`backups/mmor-20261129-1603`, `staging/mmor-20261129-1603/rollback.sh --server <alias> | --all`.

**Hub /language and Wendell's skin, 2026-11-29 17:19 CET (`main` `698ab924`, hub only):** Pit `0bd63be8` on the
hub (the HUD build `2882c35f` before it differed only in `AetherionPit`, `HubGuide`, `HubHolograms`, `HubScrolls`
and `plugin.yml`). `/language`, `/sprache` (also `/lang`, `/sprachewahl`) open Core's language picker on the hub, or
set en/de straight away; a new choice refreshes the hub's scrolls, plaques and signs for that player at once (Core
lang listener). Live config: the hub's `FancyNpcs/config.yml` `remove_npcs_from_playerlist_delay: -1` (was 2000):
the greeter stays in the player list (unlisted, not in TAB), so a client that had not drawn him within two seconds
of his arrival (pack loading after the join, culling mods) no longer falls back to the default skin. Checked live
with a probe join: signed skin sent, no removal. Backup `backups/langwendell-20261129-1720`.

**Hub sky loop and modpack text, 2026-11-29 16:54 CET (`main` `cfa05ec2`, hub only):** Pit `06f85ad1` on the hub
(one restart, empty for a minute, boot clean); the live Pit before it (`e76525c8`) differed in `HubEvents*` and
`HubGuide` only. The sky ship circles the island the whole time somebody is on the hub (`HubEvents.ShipLoop`, one lap
in three minutes); the dragon comes out of a ring of light every three to five minutes (`events.dragon-seconds`,
default 180..300), does its round inside the ship's ring, crosses it only high above the ship and flies into a
second ring (`Dragon`, `Portal`: three effect-font glyphs per ring); `/pit event check` and the log ("Sky: the
dragon keeps N blocks from the ship's way") measure the gap (34/33 on the hub copy, 30 wanted). The hub's modpack
book, `/modpack` and the join card say the Lullvane modpack is still in the works and completely optional, no
launcher link; a `modpack.modrinth`/`curseforge` URL in the hub config brings the link back by itself. The scrolls
stay as they went live at 15:50 (Robb). Backup `backups/skyloop-20261129-1700`.

**Hub gate ring, 2026-11-29 16:18 CET (`main` `04732513`, hub only):** Pit `e76525c8` on the hub (one restart,
empty for a minute, boot clean); the live Pit before it (`5011d1d8`, main `e1293f91`) differed in `HubGate.class`
only. Backup `backups/gate-20261129-1620`.

**Tutorial feedback and the hub in German, 2026-11-29 15:48-15:50 CET (`main` `09cf2abb`, section "Tutorial
feedback and the hub in German"):** 28 jar swaps, one restart per backend, each empty for a minute first, boots
clean (only the known Essentials, POI and quest-NPC lines). Core `2bb5d4f0` on all seven; Items `9cea39af`, Quests
`7e2021d2`, AetherMobs `96113a03` on the six mmo backends; Tutorial `9dc83727` on mmo-r and mmo-t; Pit `83ba573d` on
the hub. Served pack `01eb2f82` (was `1029d9d6`): the call-ring glyphs and the duck's squeeze, the old quack files
gone. Hub live config patched: DeluxeHub join/quit lines without "Connected"/"Disconnected". Checked live with
`probe3.mjs live QaTut01 --fresh`: 30 checks, no failure (Wren's 15 spheres arrive with the character). Backup
`backups/tut-20261129-1600`, `staging/tut-20261129-1600/rollback.sh --server <alias> | --all | --pack`.

**Three hub fixes, 2026-11-29 14:35-14:38 CET (`main` `64c351bd`, section "Three hub fixes"):** Core `ec89ae1b` on all
seven, Quests `af0b4b55` on the six mmo backends, Pit `36644f06` on the hub, Beta `c77363eb` on mmo-r and mmo-d; no
pack, no config. Backup `backups/three-20261129-1440`, `staging/three-20261129-1440/rollback.sh`.

**Lullvane launch + full wipe, 2026-11-29 13:35 CET (`main` `12f0bb64`, all seven backends, one restart):** the
network is called **Lullvane** for players (Aetherion stays the king, the lore and every internal name: packages,
plugin names, commands, the Manager, the level). Core `8d2ab95c` on all seven, Items `8afd6bbd` on the six mmo
backends, Mining `244a7ad1` on mmo-r/c/m/t, Pit `1351d0a7` on the hub; served pack `1029d9d6` (only the hub emblem
glyph is new: the L, the dragon and the ring from the logo). Live files patched, not replaced: TAB header, layout and
sidebar title animation on all seven, the hub signpost, the proxy MOTD, `server-icon.png` and the pack prompt. Every
player's progress was wiped (Robb's too, he asked for it): vanilla player files, all plugin player stores, islands
(both island worlds made new), shared transfer/ledger/tutorial tickets/badges. Ranks stayed (player-ranks.yml,
LuckPerms, TAB), so did ops, bans, NPCs and chest spots. Scripts, backup and rollback: `aetherion-ops`
`staging/lullvane-20261129-1333` and `backups/lullvane-20261129-1333` (`rollback.sh --name | --data | --all`).
Domain (13:40): play.lullvane.com is an A record on the server host (Cloudflare, DNS only, no SRV; no forced hosts).
The website is **https://lullvane.com** since 14:15 (main `1919230b`): name, play.lullvane.com, logo files
`website/public/brand/lullvane-*`. Since 2026-12-15 (Robb) no address outside Lullvane is used any more: the old
domain is gone from the repo, the Bridge panel moved to panel.lullvane.com. In-game names on the site stay as the game
shows them (Aetherion Manager, Aetherion level, lore).

**Hub sky round, 2026-11-29 13:30 CET (`main` `360edff2`, hub only):** Pit `85822f15` on the hub (one restart, empty
for a minute, boot clean), served pack `36bc093b` (10 new files, 11 changed, all under `item/hub` plus the
`disc_fragment_5` overrides). The sky ship and the dragon have new models (see "Robb's night list"), the ship
leaves a wake of cloud puffs, the dragon chases a pearl. Backup `backups/sky-20261129-1330`,
`staging/sky-20261129-1330/rollback.sh --all` (old Pit, one restart, old pack) or `--pack`.

**Newest round, 2026-11-29 12:42-12:49 CET (Robb's night list, `main` `a2c77197`, section "Robb's night list"):**
46 jar swaps on all seven backends, one restart each, every server empty for a minute before its turn, boots clean
(only the known Essentials and POI noise). Core `8858450c` everywhere; Items `aa0f76c5`, Quests `11576975` and
AetherMobs `ec0abe28` on the six mmo backends; Guilds `5c03505b` on mmo-i; Pit `a3f8b838` on the hub; BossEngine
`bfc9787d` on hub, mmo-r, mmo-d, mmo-c, mmo-t; Mining `064f5d55` on mmo-r, mmo-c, mmo-m, mmo-t; Tutorial `d3cc6e09`
on mmo-r and mmo-t; Dungeons `f30efd8c` on mmo-r and mmo-d; Farming `760a6407` and Fishing `adb70c46` on mmo-r and
mmo-c; Hub `c36e446d` and SamuraiBoss `95284ddb` on mmo-r (the hub keeps its own Hub build). Served pack `7e0f8f2f`
(the live zip plus 51 files for the island props and the airship, five new quack sounds; nothing removed). mmo-t's
Core config: `network.routed-commands.everywhere` and `network.islands.route-commands` now `true` like the code
default every other backend uses. With this round Quests is one build everywhere again (r/d/c/m/t were one round
behind main). Before the swap a survey showed the live jars differed from main only there and in AetherionGnomon on
mmo-r (a CRLF build, resources only, left untouched); after it, every swapped jar equals main entry by entry. Backup
`backups/night-20261129-1250`; `staging/night-20261129-1250/rollback.sh --server <alias>` puts one backend back
(mmo-t with its old config), `--all` every backend and the old pack, `--pack` only the pack.

**Round of 2026-11-29 06:45 CET (Morningbell polish and Pet bodies 2.0, `main` `f742babb`):** Core `4f1df10a`
on all seven backends, Items `8a862fde` and AetherMobs `c1ad38f0` on the mmo backends (AetherMobs is new on mmo-t;
mmo-r, mmo-d, mmo-c, mmo-i, mmo-m had it), Tutorial `e3ac55fd` on mmo-t and mmo-r, the served pack `783a601b`. One
restart each, every server empty for a minute before its turn, boots clean. With this round Items is the same build
everywhere again (the island dupe fix of 2026-11-28 was on mmo-i only). mmo-t also got the rebuilt island world
(region files, data pack, `isle.json` with 98 marks; `entities` and `poi` start empty, `level.dat` and the player
data stay), chunk load and send rate 300 in `paper-global.yml`, and the data pack `aetherion-armor` in its world
(a copy of the main world's: it was the only backend without it, so worn armour had no look there and every
trimmed piece a visiting character brought logged "Tried to load invalid item" and lost its trim until it was worn
on another backend again). Before the swap a survey showed the live jars differed from this build only in the
classes this round and the island dupe fix changed. Checked on the real servers with the test player (`QaTut01`,
`aetherion-ops/tut-stage/bot/probe2.mjs`): newcomer → island (Hob's field and the catch are lessons, the rabbit is
in the collection) → ferry → mmo-r with everything and the pet; "play" as a veteran; the replay from the lobby
without the character; the free visit from mmo-r with the character and the pets, and back unchanged. Backup
`backups/polish-20261129-0635`; `staging/polish-20261129-0635/rollback.sh --isle` puts mmo-t back (old jars, old
world, AetherMobs parked), `--all` every backend and the old pack, `--pack` only the pack. World follow-up the same
day, 10:50 CET (`main` `144a45bc`, mmo-t only, no jar changed): the island of the second building pass (the wrecked
cog on the Flat, sea stacks, the tower mill, the keeper's cot), swapped while mmo-t was empty
(`staging/isle-world-20261129-1050/world.sh`, `rollback.sh` puts the 06:45 island back); boot clean, the test
player's whole way passed again. The table below and the paragraphs after this one are older.

**Newest round, 2026-11-28 12:35 CET (tutorial isle, `main` `b324b5e6`):** Core `9f155161` on all seven backends
(the new mmo-t included), Items `0948087b` and Quests `c091584d` on the six mmo backends, Tutorial `dd4adc22` (new) on
mmo-t and mmo-r, Pit `e901ac93` on the hub with `tutorial.enabled: true` in its config. mmo-t also runs Foraging,
Mining and BossEngine from the same build (same entries as the live jars elsewhere). Before the swap a survey showed
the live jars differed from this build only in the classes this round changed. Backup `backups/tutorial-20261128-1230`;
`staging/tutorial-20261128-1230/rollback.sh --gate-only` switches only the lobby gate off (newcomers land at the
harbour as before), `--all` puts the old jars back. The table below is older than this round and the rounds of
2026-11-27 for Core, Items, Quests and Pit. Follow-up the same day, 13:11 CET (`main` `da336662`): Tutorial `37cbe724`
on mmo-t and mmo-r (camera flights can no longer strand a player: the first chunk of a flight is loaded before the
lens goes there, a lost lens ends the film properly, a scene with no film behind it is released after three seconds).

**Island round 4, 2026-11-28 15:11 CET (`main` `a861dbe3`), mmo-i only:** Guilds `ceb7286f`, Quests `20d47a3d` and
AetherMobs `c926c573` on mmo-i (one restart, nobody online). Compared entry by entry with the jars they replaced:
Quests differs only in `HudCards`, `LivingNpcSkins` and the new `skins/cast/isle_hand.png`, AetherMobs only in
`DungeonWorlds`; Core `9f155161` and Items `0948087b` stay. The other backends keep Quests `c091584d` and their
AetherMobs, so there `main` is ahead by exactly those classes (a new, default-off card option, one more cast skin,
no wild pets on the Isle Dock): harmless whenever they next go out. mmo-i's Quests config now reads
`hud-cards.big-stay: true`, `big-stay-close: sneak`, `toast-hold-ticks: 100`; `skins-signed.yml` there carries the
signed `isle_hand` entry (made on the staging copy from the same PNG). Backup `backups/island-round4-20261128-1515`
(`rollback.sh`; `--island` also puts the island data back, which the new Guilds rewrites: `island_guide.yml`
version 4, old Overflow Gates saved as Splitters).

**Hub round 5, 2026-11-28 20:51 CET (`main` `527cc23d`), hub only:** Pit `c643ef68` on the hub (one restart,
nobody online), its config patched by `tools/skyisle/patch_hub5.py` (`tutorial.enabled: true` untouched: the lobby
gate still sends newcomers to mmo-t), DeluxeHub without test announcements, join firework and level-up sound,
`spigot.yml` display tracking range 160, the hub world with the round-5 delta placed on it, the served pack
`352a6102`. `parkour.yml` and `ducklings.yml` start empty (new course, new duckling spots). WorldGuard: `pvp: deny`
on the whole `hub` region, set right after the restart with `rg flag` (half of the Sky Path and the bell islet lie
outside `hub_safe`, where PvP was still allowed for the old arena). Round-4 world kept as
`world-skyisle-r4-20261128-2050`; backups and `rollback.sh` in `backups|staging/hub-110-20261128-2050`.

**Island + hub fixes, 2026-11-28 23:43 CET (`main` `e37ad31a`), mmo-i and hub:** Items `5ee6be58` and Guilds
`02815bbd` on mmo-i, Pit `23d554ba` on the hub (one restart each, nobody online). The other backends keep Items
`0948087b`: the only difference is `HarvestRules.plainWorld` (private, guild and test islands and the Isle Dock dig like
plain Minecraft: no Fortune payout, Spread, Ore Vacuum, sealed bedrock that grows back, tool gates or skill XP from
blocks), which never triggers there. This was the island dupe of 2026-11-28 (a placed block paid out again with
Fortune; Spread broke and paid the neighbours and let them grow back from bedrock). Guilds: `islands.always-day`
(default on) keeps every player's sky on the islands in the tour's long day, the Isle Dock at noon; the tour and the
island bar never say "right next to" any more. Hub: no welcome scroll at the spawn, three benches moved in the live
config (duck, rune circle, round garden; `gen_hub5.py` matches), the duck's quack on the NEUTRAL sound category.
Backup and `rollback.sh` in the ops backups `island-hub-fix-20261128-2342`. Checked on the island staging copy with a
bot (`bot/dupetest.js`): a placed coal block broken with a stone pickaxe drops one coal block on the ground, nothing
goes into the pack, the neighbours stay and nothing grows back.

Summary of the deploy log (LIVE_STATE). Deploy round A-04 to A-61 (2026-11-23 19:09-19:11 CET) put `main` `f069314`
(PRs #159 to #187) on every backend. The round of 21:21-21:22 CET added `6f592a1` (#189: A-58, A-54/A-55, A-59,
A-13: Core, Items, Quests, BossEngine, SamuraiBoss), and Quests followed with `6b2c6f9` (#190) at 22:55 CET. mmo-i alone got
`969d94b` (#192, Aether Journal) on 2026-11-24 00:17 CET and `aba7c1c` (#194, journal polish) at 21:01 CET. The network
rollout of `7400453` (#196, journal final polish) at 22:58-23:04 CET put Core on all six backends, Items and Quests on the
five mmo backends, Guilds on mmo-i, Hub on mmo-r and Farming on mmo-r and mmo-c, and patched `journal.enabled: true` into
the Items config of mmo-r, mmo-d, mmo-c and mmo-m (mmo-i had it already). mmo-i alone then got `c0c6d7d` (#199, Guilds
+ Quests) on 2026-11-25 02:03 CET and `1e7c08f` (#200, Guilds + Items) at 21:08 CET. The ship-all round of 2026-11-25
(main after #197) put Items and Quests of that `main` on mmo-r, mmo-d, mmo-c and mmo-m, Hub (#197) on mmo-r, and
switched paged talk + screen cards on there (a new `plugins/AetherionQuests/config.yml` with both switches, as on
mmo-i). **`main` equals live** on every backend; the hub server keeps its own Hub jar, mmo-r keeps its Gnomon jar.

| Plugin | Live build | Backends |
|---|---|---|
| Core | `6c3dbe10` | all six (#196) |
| Items | `0936666a` / `e1ab49c9` | mmo-r, mmo-d, mmo-c, mmo-m (ship-all) / mmo-i (#200), same entries; `journal.enabled: true` on all five; economy.yml patched to v4 on start on mmo-r, mmo-d, mmo-c, mmo-m, `economy.yml.v3.bak` kept |
| Quests | `3b562c2b` / `9064489b` | mmo-r, mmo-d, mmo-c, mmo-m (ship-all) / mmo-i (#199), same entries; paged talk + cards on in every mmo backend's Quests config |
| BossEngine | `50cbbc16` | hub, mmo-r, mmo-d, mmo-c (no LuckPerms player group grants `*` or `helios.*`) |
| AetherMobs | `68472a44` | every mmo backend |
| Mining | `7646c17a` | mmo-r, mmo-c, mmo-m |
| Farming / Fishing / Foraging | `04ae6c20` (#196) / `4761955f` / `d3949dac` | mmo-r, mmo-c |
| Guilds | `0dac6d3e` | mmo-i only, #200 (parked on mmo-r and mmo-d, untouched) |
| Hub | `6c4fe397` | mmo-r (#197, ship-all); **hub keeps `d1a097e7` (10-05)** |
| SamuraiBoss | `16210290` | mmo-r (`arena.bell-challenge: true` patched live; no dojo is built there right now, see below) |
| Pit | `23d554ba` | hub (main `e37ad31a`, 2026-11-28 23:43 CET: round 5 plus no spawn scroll, three benches moved, quack on NEUTRAL) |
| Dungeons, Beta, Gnomon | `main` of 11-16 (unchanged since) | as below |

mmo-i has run newer island jars since: `main` `1e7c08f` (#199, #200) from 2026-11-25 21:08 CET, so its rows above are
older; the hashes are in LIVE_STATE.

Which backend loads which plugin: Core on all six (hub, mmo-r, mmo-d, mmo-c, mmo-i, mmo-m); Items, Quests,
AetherMobs on every mmo backend; BossEngine on hub, mmo-r, mmo-d, mmo-c; Mining on mmo-r, mmo-c, mmo-m; Foraging,
Farming, Fishing on mmo-r and mmo-c; Dungeons and Beta on mmo-r and mmo-d; Guilds on mmo-i only (parked on mmo-r and mmo-d);
Gnomon and SamuraiBoss on mmo-r; Pit on hub; Helm agent on all, `AetherionHelmProxy` on the proxy. Since
2026-11-28: Tutorial on mmo-t and mmo-r; mmo-t loads Core, Items, Quests, Foraging, Mining, BossEngine and Tutorial
(no AetherMobs, no Helm agent yet).

Backups of the replaced jars and configs: `backups/beta-a04-a61-20261123-190456` and
`backups/beta-a54-a59-20261123-211821` (with `quests-190` for the #190 swap; rollback scripts inside and in the matching staging folder),
`backups/journal-mmoi-20261124-0010` (the replaced mmo-i jars and Items config; the old pack sits next to the served zip as
`*.bak-pre-journal-*`; `rollback.sh` in the matching staging folder), `backups/journal-polish-mmoi-20261124-2058` (the #192
jars of mmo-i; old pack as `*.bak-pre-journal-polish-*`; `rollback.sh` in the matching staging folder),
`backups/journal-network-20261124-2258` (one folder per server with the replaced jars and Items configs; `rollback.sh` in
`staging/journal-network-20261124-2258`), `backups/ship-all-20261125-2320` (one folder per server with the replaced
jars; `rollback.sh` in `staging/ship-all-20261125-2320`, `--config-only` switches paged talk + cards off again).
Not merged on purpose (2026-11-25): #153 (stress bots network-wide: an offline test-bot door in the proxy, a proxy
restart, bot dialog loops written before paged talk) and #145 (exile round 2: conflicts with `main` in `ExileDoors`,
needs world edits on mmo-c and mmo-r and a story decision).

Live look of 2026-11-23 (things the repo does not show):
- mmo-r has **no Samurai dojo** (both were removed with `/samurai remove` on 10-31; boot says "0 Dojo(s)"). The temple
  bell starts fights only after staff run `/samurai build` + confirm somewhere.
- The live `plugins/BossEngine/bosses/dungeon_aetherion.yml` on mmo-c has real rank loot (rank 1: an Aetherion armor
  piece for sure, chances on Void Stick, Terminus, Portal Gun, Void Vacuum Charm, Ashen Katana; ranks 2 and 3 lower;
  95,000 XP). The repo copy's loot section is empty (it is only written when missing). Quests' `FinaleSpoils` adds
  coins only, so nothing is paid twice.
- On the hub, `/hub` comes from AetherionPit (aliases lobby, spawn), `/spawn` from AetherionHub (alias hub), `/lobby`
  from DeluxeHub (for A-63).

Deploys swap jars by plugin name only where a server already runs that plugin, back the old ones up and
restart each backend once (graceful RCON stop). The host also runs a standalone vanilla server (own port,
not behind the proxy). Crafty and the Mineflayer stress-bot service were switched off on 10-25: Crafty
auto-started a second, idle Velocity on its restart of 10-24.

The proxy runs **AetherionProxy** `44947554` (Velocity 4, built on JDK 25, see "Resource pack").

The bold cell is drift on purpose: a newer Hub would switch on Origin systems (props, chests, NPCs) in the
lobby. Hub and Fishing left mmo-d on 10-20 (jars in `plugins.bak-pre-mmod-cleanup-*`, data folders kept);
there Dungeons registers `/spawn` and `/hub` itself and sends players back to the main world. StressBots left mmo-r and mmo-d on 10-19 (jar in the ship backup, data folder kept).
Old Farming left mmo-d on 10-19 (it piled ~283k ambient mobs into one chunk).

## The Stash replaces the sacks (2026-12-15, cloud session, branch `claude/stash`, PR #461; live since round mainisle, 2026-12-16)

Robb 2026-12-15: the backpacks (Hypixel-like sacks) go; in their place a Stash in the Journal under Storage, laid
out like the skill pages (every category, click one, a page of its resources), led to by the red thread on mmo-r,
250 of each item at first and doubling every 20 levels of the matching skill, the Recipe Book crafting from it, and
a switch per category "inventory first" / "Stash first" with pickups going there on their own.

- **Sacks gone, code and data:** the skill sacks, Resource Sack, Booster Sack, Leather Bag, their menus, recipes,
  prices, dev kits and `SackListener` are deleted. Old sack items are swept from the inventory and the ender chest
  on join and from Storage pages when they open; the `sacks/` data folder is deleted at start (pre-beta: no
  migration). The old overflow stash (`OverflowStash`, `/stash` "Ablage") is part of the Stash now: its page
  "Waiting" holds what a full bag could not take (rewards, crafts, purchases, loot; 270 stacks).
- **Code:** Items `stash/` (`StashTable` reads `stash.yml` from the jar: categories Mining, Foraging, Farming,
  Fishing, Combat, their rows of raw, compressed and compacted keys, `capacity.base` 250, `double-every` 20,
  `max-doublings` 7, so a shelf holds 32,000 from skill level 140; `StashService` keeps the shelves, switches and
  waiting stacks in `stash/<uuid>.yml` and travels between backends as player-data part `stash`; `StashMenu` draws
  the overview, the category pages and the waiting pages in the Journal's leaf look with page motion;
  `StashListener` does pickups, the sweep and join/quit). Core `api/Stash` is the door for other plugins
  (`give`, `count`, `take`); `InventoryDrops.give`, `AutoPickupListener` and the vanilla pickup go through it.
- **Use:** Journal › Character › Stash (row under Storage, flag `STASH`, slot 7 in the gates) or `/stash` (aliases
  `/vorrat`, `/ablage`; `/stash all` takes what waits). Left click a shelf takes a stack, right click one, shift
  click all; shift click in the bag stores, "Put all in" stores everything that fits. Right click on a category of
  the overview flips its switch; the category page has the switch too. Pickup with "Stash first" goes into the
  shelf until it is full; with "inventory first" (default) only what the bag cannot take.
- **Counts everywhere:** the Recipe Book's crafts take from the bag first, then the Stash; quest hand-ins
  (`PlayerItems`, `HookChain`, `MountChain`) and the red thread's counters (`Strands.Inv`) count and take Stash
  items too.
- **Unlock (Quests):** right after Miss Ledger's stamp and the pick, on every road, the strand first points at the
  Quartermaster behind the small market (`Strands.stashStep`, stage `STASH`). His first talk hands it over
  (`StashDesk`: three lines, a big card, flag `STASH`); then "Open your Stash" (stage `STASH_OPEN`, Journal tile
  STASH) until the page was opened once (`strand_stash_seen`), then the road goes on where it stood. Later talks
  with him open the Stash. Dev menu "unlock Journal" unlocks it too; player wipe and the Morningbell sandbox clear it.
- Built and unit-tested in the cloud, not seen in a client. A live round needs Core, Items, Quests, Tutorial and
  BossEngine on the servers that load them and one restart; no pack change.

## Own particles and recorded sounds (2026-12-13, cloud session, round `ownfx`)

Robb 2026-12-13 after the critical playtest: vanilla particles "müssen natürlich weg ... was Custom Eigenes passt
besser"; and his sound rule (never synthesize).

**LIVE 2026-12-13 14:31-14:37 CET on all seven** (PR #441, built from main b291ffb2 = #441 + #442), nobody online, not
seen in a client. SERVED PACK 300825c0 -> 9063805f (27 round files, 16 synthesized sounds gone, 16 events on recorded
sounds, sounds.json the only other change, nothing lost). Every backend logs "Vanilla particles OFF network-wide".
Core 3e0ed30a, Items 35c5794c, Mining b5bfd7bb, Quests c7c71e5c, BossEngine 3793e63c, Hub b36dd803, Pit f618b8b7.
0 stack lines of ours; only the known Essentials "unsupported server version" line. Backup `backups/ownfx` 74 MB,
rollback `staging/ownfx/rollback.sh --server <alias> | --pack | --all`.

- **Every particle call is ours.** All ~710 `spawnParticle` / `ParticleBuilder.spawn()` calls of every plugin now call
  Core `Vfx.particle(receiver, ...)` (same arguments; a Player receiver draws for that player only). It hands them to
  `Vfx.puff`, which draws our own pack art through the registered renderer (Items `DisplayVfx`, Pit `HubVfx` on the
  hub) and never spawns a vanilla particle, also without a renderer. Mapping in `Vfx.Shape`: smoke and campfire
  smoke = rising puffs that swell, splashes = droplets thrown up plus a ring, bubbles, drips, cherry leaves = petals
  fluttering down, hearts, notes, growth (HAPPY_VILLAGER, COMPOSTER) = green stars, souls/glints = motes, fire =
  flame tongues, sparks, star bursts with a shockwave, block crumbs = real chips, single DUST points = dots (lines
  keep their shape). At most 64 shapes a tick network-wide per server (`Vfx.BUDGET_PER_TICK`), repeats on one spot
  thinned; DisplayVfx keeps its cap of 480 live displays. `OwnParticlesTest` fails the build on any new
  `spawnParticle`.
- **New sprites** (`gen_vfx_art.py`): E51A smoke, E51B drop, E51C bubble; `Vfx.Renderer#sprites(kind, ...)`
  (DisplayVfx draws smoke, drops, petals/leaves/feathers, stars/hearts/notes/bubbles/motes).
- **The net under it**: Core `ParticleDiet` with `particles.vanilla` false (the default, also when the key is missing
  in a live config) drops every server-sent particle on every server, the entity events that make the client spray
  vanilla particles (death and spawn puffs, love/taming hearts, teleport swirls) and other players' crit stars.
  `particles.vanilla: true` brings back quiet places / none-servers / diet.
- **What the client still draws by itself** (no packet): the own crit stars, torch flame/smoke, real campfire
  smoke. Repainted in the pack (`gen_particle_skins.py`, `assets/minecraft/textures/particle`). Block-break crumbs stay
  the game's (they are our block textures).
- **Sounds**: the 16 synthesized files are gone (ui click/open/confirm/deny/quest_ping/levelup, combat
  slash/heavy/ring, boss telegraph/impact/rune/appear, hub bell/chime/horn). Their events name recorded sounds of
  the game (`sounds.json` from `gen_panel.py`, `sounds_hub.json`); `build_served_pack.py` merges `sounds.json` too and
  drops `sounds/ui|combat|boss`. Our own files left: Robb's rubber duck and "Hall of Realms". `RecordedSoundsTest`
  holds the rule. Real recordings (the ElevenLabs list) can replace any event later without code.

## The Lullveins move to mmo-m (2026-12-13, cloud session, round `lullmove`)

**LIVE 2026-12-13 14:16-14:22 CET on all seven** (retry after the PC dry run caught the wipe bug; built from
fcb4a10c = PR 440 + PR 442, without PR 441; Core 3bce590a, Mining 67b4e0b0), nobody online, not seen in-game.
Right after, round `oldworlds` (same ssh, bundle `deploy/lullmove/oldworlds/` on branch claude/lullmove-deploy): mmo-m's
old worlds jawcamp, aether_veins, swallowed_isles deleted (49 MB); mmo-m's default world is now `mines` (void,
AetherionCore generator, no nether/end; jawcamp's datapacks incl. the armour trims, playerdata, advancements, stats,
data moved in). mmo-c's old aether_veins (11 MB) only renamed to aether_veins.moved-20261213 until Robb says "weg". Known small hole: `/lullveins` from mmo-c/mmo-t before a
player's first snapshot from mmo-r shows an empty Lullveins state.

Robb (2026-12-13): "dafür haben wir das velocity Netzwerk", the sphere takes its load off the main world. mmo-m was
empty since round `jawout`.
- **Host**: `lullveins.yml` `host: auto` now means the mine server (Core `network.mines-server`, mmo-m); `host: main`
  puts it back on the main world (a rollback without jars), `here` / a server name / `'off'` as before. The world
  `lullveins` is generated on mmo-m at its first start (from `LullShape.VERSION`); mmo-r's old `lullveins` folder is no
  longer loaded and stays on disk. `MinesPassThrough` stands aside while the sphere is hosted on mmo-m.
- **Way down**: Kalle's chain shaft stays on the Mining Isle (mmo-r; its default spot counts on the main server now).
  At the bottom of the long ride the rider stays seated in the dark while Core packs the character, and the route
  `lullveins arrive` lands them in the cage over the Kernring on mmo-m (the spawn is set straight into the cage,
  `PlayerSpawnLocationEvent`; the greeting comes once the character is in place). `/lullveins` on any other server
  with the Mining jar does the same. A hop that never starts lets the rider off at the headframe after 20 s.
- **Way up**: `/lullveins leave` or Kalle's "Back to the surface" on mmo-m: dark, chain, the route `lullveins landing`
  puts them two steps out of the cage at the headframe on mmo-r. The landing only works with the `lull_up` ticket the
  sphere's server wrote right before the hop (5 minutes), so it is no free teleport to the foot of the shaft. Whoever
  joins mmo-m without a route comes into the sphere (where they logged out, or the Kernring); not allowed in = back to
  their place in the main world (never the shaft's foot).
- **State across servers**: Core `network/CarriedTags`: the player's PDC marks `aetherionmining:lull_*` (been there,
  run, finds, crew, Ysolde, intro, drill made, resonance, hunt of the day, the tickets) travel in the v6 snapshot
  (`carried-tags`); an older snapshot without the list leaves them alone. Before the move the marks lived only on
  mmo-r, so a snapshot is WHOLE (`carried-tags-whole`) only when taken on mmo-r or on a backend that got a whole one
  since (PDC `aetherioncore:carried_whole`): whole replaces the arriving backend's copy, partial only adds marks it
  lacks (the first hop from the hub/mmo-t can never wipe a player's Lullveins state; caught before the live round,
  PR 442). A hop back up asked for while the character still settles waits until it is free (`whenFree`). So
  Quests M8/M9 and the Journal's Lullveins page see the same marks on mmo-r; the Journal page now opens on every server
  with the Mining jar (`LullJournal`, `LullRun`, `LullFinds` as readers). Mining profile, skills, coins, splinters and
  the drill travel as before (player-data parts, network files, items).
- **Admin**: `/lullveins admin tp <where>` on a server without the sphere hops to the host and lands there.
- Deploy: Core (all seven) + Mining (mmo-t/r/c/m); mmo-m restarts first so the host is up before the senders.

## Playtest numbers and old texts (2026-12-13, cloud session, round `playtestfix1`)

From the overnight critical playtest (code walk). Robb's answers: Pufferfish a bit less, Exile ferry stays at Level 75,
bosses give account XP, no diamonds on the Mining Isle, falls vanilla (no skill perk softens a fall).
- Fishing T3 (`fishing_*_3`, The Keelhaul): ONE Compressed Pufferfish (128) instead of two (shape ` V `/`HCH`,
  `registerLadderMixLeanTop`); Strands FI6 text/counter match. Pufferfish drop rate untouched; the full curve comes later.
- Boss XP: `BossEngine` `loot/BossAccountXp`: first win 250..500 account XP (from the old `experience` value, /60),
  every later win a fifth (50..100); Codex `bossKills` decides first/repeat; the recap shows the account XP + "(first win)".
  The vanilla `giveExp` (pets only) is unchanged.
- No diamonds on the Mining Isle: Stonejaw burst/crystal, cave-in, rubble, Foreman contracts 40+, Hearth Geode Broth (now 8 emerald).
  ForgeWorks marks keep Compressed Diamond (comes from the Lullveins).
- Falls: Wind Step lost "half fall damage" and "the canopy always catches you" (now limbs -10..-50%).
- Texts: Soil/Lake Sense -> the tree nodes, PathLadder Level 20, Crypt Spirit everywhere, five roads on the card, Pathwarden
  "hard alone, easier with three", combat strand end + ferry level hint point at the islands.
- Language: English unless the player CHOSE German (IsleRules, HubHolograms, ReportCommand no longer read the client locale).

## Robb's second full run, round 1 (2026-12-05, cloud session, PR #310, live since 02:27 CET, round 11)

Robb's list from a fresh run through hub, Morningbell, mainland, the new Mining Isle and the Lullveins. Not in here
(round 2, larger builds): the cutscene frame, the place banner, the Lullveins lifts that run by themselves, shaft
entrances, bigger mines, sky beams, the lamps quest, the Ore Troll's own model, the Surveyor's table prop. The look of
the new isle itself belongs to the isle's own work. Nothing below was seen in the game: no Paper server runs in the
cloud. Needs a pack swap (blue bar, Pet Biscuit, Journal covers).

- **The blue bar on top** was the HUD carrier's own boss bar: its hiding relied on a core shader
  (`position_tex`), which stopped holding after a pack push in the middle of a session. Now the pack makes the blue
  bar's texture clear (`boss_bar/blue_background.png`, alpha 0) and the shader is gone from pack and build
  (`gen_carrier.py`, `build_served_pack.py` drop list). BLUE is the carrier's alone: the five real BLUE bars were
  recoloured, `HudFocus` falls back to WHITE.
- **Hilde's golem under the straw dummy:** `WildlifeLooks.attach` made every golem visible again; training dummies
  (tag `aetherion_training_dummy`) are left alone, and `TrainingDummy` re-hides its golem each tick.
- **Strike Rhythm** is back under the crosshair, small (`HudFocus.slim`, a thin strip and one label line); the top
  card is gone. Robb had asked for smaller, not removed.
- **Horse:** the click that mounts also "used" the horseshoes and sent the mount away (`MountService`, 10 tick
  guard); an unmounted horse now waits 15 s.
- **Arrows** walk a found way: `WayFinder` (Core, A* over standable blocks, built ground preferred, never loads
  chunks, partial way when the budget ends) and `HintTrail` (one draw per compass tick, re-search when one strays).
  They stay while riding a horse. `HintTrail.pin` / `TalkAccess.guideTo` lay a guide's own way for up to two minutes.
- **Hint cards say what to do** (verbs: "Mine ore here until an Ore Troll crawls out"), and M3 off the isle names
  the pad and why. **M7:** without a Pocket Press or Forge charm the card leads to the press recipe first. **M8**
  names the lift to the Last Lamp.
- **Swing ring on mmo-r:** shows with a melee weapon as soon as a monster is within nine blocks, not only after
  the first hit.
- **Surveyor and Brann** speak first; the desk opens from one chip under their line (`NpcListener.thenOpen`). The
  Surveyor desk's result is a drawn pocket.
- **After Old Wick:** Quests asked a hardcoded old-isle spot for Otto and the chain shaft; it asks Mining now
  (`MiningAccess.isleSpot`). **Maren is back as the isle's guide** behind the gate (`mine-guide.maren` in Mining's
  jar config, placed by `LandingMerge`): where first (arrows to Otto), the way down (arrows to the Haul Road,
  `mine-guide.haul-road`), the lift, the forge, what bites. Old Wick keeps his place. If the isle is generated anew
  with another layout, the two `mine-guide` spots must follow (they are not written by `places.py`).
- **Lift board:** a book page, the stops in one column like the shaft; a shut stop is the next goal (call ring),
  says how it opens, and a click lays arrows to the Haul Road; a bell counter shows the station bells rung.
- **Death** on the Mining Isle brings one back to the opened lift stop at that depth (else the landing), on the
  Farming and Fishing isles to their landing (`RespawnWhere`, Core, runs after the Hub's rule). The Forage Isle has
  no landing in its API yet and keeps the Hub's rule.
- **Lullveins:** `/lullveins` inside returns to Kalle on the Kernring, and Kalle says so on arrival. The Vein
  Siphon's ore gives voices (`LullRun.harvested` from `MiningListener.sealForVacuum`). The run bar says the next
  step where one stands ("Mine ore here: Sky Voices 2/4", "ready, right-click a pillar", "Heaven sings, Kalle's lift
  takes you down"), and a caught voice says what it counts toward.
- **Armour blueprint:** after a craft the see-through recipe of the next missing piece shows at once
  (`LessonGhostListener.onCraft`).
- **Pet Biscuit:** own sprite (cookie CMD 3210, `gen_pet_biscuit.py`), and AetherMobs in the Recipe Book has two
  pages (Catch Spheres, pet food), so the lesson's call ring sits on the page button first.
- **Charms:** shift + left click in the plain inventory swaps a charm into the off hand (`CharmQuickSwap`).
- **Overflow stash:** `Stash` (Core) with its keeper in Items (`OverflowStash`, `stash/<uuid>.yml`, 270 stacks).
  What the game hands a player with a full bag (rewards, crafts, purchases, loot; 76 give sites rewritten) waits in
  `/stash` (alias `/ablage`) and a note under the compass says so. Mined blocks with a full bag still drop.
  (2026-12-15: folded into the Stash as its page "Waiting", section "The Stash replaces the sacks".)
- **Full bag:** the Journal's hotbar book wears an ember cover with a lit frame round the slot (book CMD
  7920-7922, `gen_journal_cover.fulls`), its name turns red.
- **Films:** the lens's yaw and pitch reach the client in 1.4 degree steps; with a 3 tick glide slow pans
  twitched. `CineCam.GLIDE` 12 with frames fed `LEAD` ticks ahead: Morningbell's films, the ferry (ship and lens
  alike), the opening orbit, the island landing. The exile films keep their own glide (their barge is tied to it).
  The departure from Morningbell shows one held caption instead of four quick ones.
- **Not possible from the server:** locking the inventory key, F5 and the chat key during a film. They are client
  keys; the Lullvane client mod can lock them (a film flag over a plugin channel), the server cannot.
- Cloud leftovers: branches `claude/m2-cache` and `claude/m2-jars` (Maven artifacts for cloud builds) cannot be
  deleted from the cloud; they are never merged.

## Robb's second full run, round 2 (2026-12-05, cloud session, PR #312, live since 03:24 CET, round 12)

The bigger builds from the same list (Robb's message of 2026-12-04 23:16 UTC). Nothing of it has been seen in a
client: the cloud cannot run one. What could be checked without one is named per point.

- **Lullveins shape 5** (`LullShape.VERSION` 5: the Lullveins world on mmo-r was generated anew at the start of round 12).
  The six beams run free (notches where rock stood in the way; an offline walk finds 0 cells in a beam). The mines
  are larger, with stope rooms and ramps between the pillars; every level is reachable from the plaza. The lift is
  a paternoster in two lanes (up on the left, down on the right, a short stop at every level, riders are set down
  before a cage leaves through the roof or the floor), with a pit under it in Hell and a timber winding house over
  it in Heaven (`LullShape.liftEnd`, `LullLift`). The resonance pillars are set pieces (plinth, banded shaft with
  rune lights, capital, crown round the crystal). **Every lantern is a light block with a lamp prop on it**
  (`LullLamps`, 683 of them, spawned per loaded chunk; the cage lamp and the two lamp finds are props too): Robb's
  rule that all lamps are custom props holds in this world as well.
- **The finds are Kalle's task** (`LullFinds`, PDC `lull_crew`): a find before the task only shows its note card.
  With a drill Kalle waves the player over, his dialogue reacts to what was already found, and from then on a hint
  bar inside the galleries names the level and the direction of the nearest missing find, roughly. Nothing of it in
  the chat.
- **The Surveyor's table**: a prop of his own in front of him (`gen_quest_items.py`, iron nugget 8612; Quests
  `NpcProps` places it where three cells are free, with one barrier block, switch `npc-props.surveyor.enabled`).
- **The island pads on the mainland** carry names on the place plate instead of "Wilderness" (Hub
  `MainlandNames`: Miner's, Forager's, Farmer's, Angler's Leap, read from `island-pads.pads.origin_to_*`).
- **The Tiny Ore Troll has its own body and voice.** Still the baby zombie underneath (walking, hits, hit box),
  unseen and silent; six item displays ride it and `BipedBody` (style `TROLL`; the class was `OreTrollLook`) poses
  them every tick (waddle by speed, head towards its target, fists on a hit, a flinch when struck, climbing out of
  the ground, falling to rubble; the zombie is removed a tick after death, so no vanilla puff). Models
  `gen_mob_models.py` (codes 8701 to 8707 on `popped_chorus_fruit`, folder `item/mob`). Voice: events `mob.troll.*`
  in the hand-written `sounds_mob.json`, merged by `build_served_pack.py`; since 2026-12-09 they are recorded game
  sounds (piglin, higher), the synthesized files and their generator are gone. Its lines left the chat (notes,
  action bar).
- **The film frame and the place banner** (Core `HudStage`, Items `ScreenArt`, `gen_carrier.py`). The text shader
  decodes a fourth colour, `(79, 16 * mode + p, 64 * fade + palette)`: glyphs set to a corner, an edge or the middle
  of the screen, stretched between the corners or out of the middle, at four fade steps. The frame (thin gilded
  line, corner ornaments, two pendants, a soft letterbox shade) stands while a film runs: `CineCam` raises it by
  itself, the guild landing and the opening orbit say so too. The banner writes a place's name under the top bar
  when a player arrives somewhere new (the place plate's name once it held 16 ticks; never "Wilderness"; the same
  place again after two minutes at the earliest; switch `hud.place-banner`); `HudStage.banner` lets a plugin raise
  one with a second line. Checked without a client: the real pen output, laid out like a boss bar title and drawn
  through the shader (ported to GLSL ES) in headless WebGL at 720p, 1080p and 1440p and three GUI scales.

Told Robb as limits: keys cannot be locked during a film from the server (inventory, F5, chat); only the client mod
could, by a film flag. A pack generator run on another machine rewrites the bytes of unchanged PNGs: check the
pixels and revert those.

## Resource pack (2026-10-21)

**One pack for the whole network, sent once by the proxy.** `Aetherion_texturepack.zip` sha1 `5c9c1ca5` (2026-12-01 04:26 CET,
the hub's music: `assets/aetherion/sounds/hub/hall_of_realms.ogg` and the event `aetherion:hub.music`, 1 new file, 1
changed; before: `253ff86f` of 2026-11-30 ~20:35 CET, the market stall models; the swaps between 2026-11-29 and
then are logged under "Live plugin builds"; before them: `783a601b` of 2026-11-29 06:36 CET,
Pet bodies 2.0: 1720 pet part models and atlases under `assets/aetherion/{models,textures}/item/pet`, their codes
20001-21570 on `minecraft:phantom_membrane`, and the first-person transform of the five Catch Sphere models; 1722
new files, 5 changed; before: `352a6102` of 2026-11-28 20:51 CET,
hub round 5: 17 prop models on `disc_fragment_5` CMD 8119-8135, glyphs E512-E519 in the `aetherion:vfx` font, the
sounds `aetherion:hub.*`, 41 new files; before: `c5058216` of 2026-11-27 17:58 CET; before: `03d839d7` of 2026-11-27 00:20 CET, owl,
chest and storm orb models CMD 8110-8118 added; before: `f88c204d` of 2026-11-26 16:29 CET, hub props
added: `minecraft:disc_fragment_5` CMD 8101-8109 from `gen_hub_props.py`, 13 new files, nothing else changed; before: `f6ad1a14`
of 2026-11-24 23:02 CET, the three journal covers added: book CMD 7900-7902, the Aether one animated; before: `d7d99510`, the 50 journal icons `j_*` and paper
CMD 7800-7824 / 7850-7874, then `2f055c74`, journal art, and `03ab6779`).
The Velocity plugin `AetherionProxy` offers it when a player first reaches a backend (required, hash read
from the served zip); no backend advertises a pack any more (`resource-pack=` empty everywhere), so moving
between hub, mmo-r, mmo-d, mmo-c and mmo-i never reloads resources. The hub has the full pack too: vanilla
hearts are hidden network-wide, and the Pit shows HP as text on the ActionBar.

Pack swap: build with `AetherionItems/tools/build_served_pack.py <live.zip> <out.zip> <1.21.1 client jar>`
(the client jar on Robb's PC: `IdeaProjects\_deploy\client-1.21.1.jar`, copied 2026-12-01 from the Modrinth App's
`%APPDATA%\ModrinthApp\meta\versions\1.21.1-0.19.5\` jar, the official client; the old launcher's `.minecraft` is gone)
(the live zip plus exactly the HUD/GUI paths the generators own; never copy the repo pack's item models or
textures, they are stale) and upload it over the served zip. That is all: the proxy re-reads the zip's hash
every minute and sends a changed pack to everyone online. No `server.properties` edits, no restarts.

HUD (10-21): status frame top left and radar top right ride an invisible BLUE boss bar
(`de.aetherion.items.hud.HudCarrier`), not the ActionBar, so they no longer fade on lag or vanish when
something else writes to the ActionBar. Art, font and shaders: `tools/gen_carrier.py`; the text shader also
caps the HUD's size on large GUI scales. Manager and menu icons: `tools/gen_gui_icons.py` (16 px objects in
each menu's accent colour; locked tabs keep their picture, greyed with a padlock).

## Robb's list (2026-10-21, cloud session)

One PR, deployed with `deploy-robb-list.ps1` from Robb's PC (build of `main`, served pack, jars by plugin name only where a
server already runs them, AetherMobs on mmo-r only, one restart per backend, backups under `backups/robb-list-<time>`).
- Pack: HUD frame + radar on clients newer than 1.21.1 (`newer_clients.py`), rank and level badges (font `aetherion:badges`,
  U+EA00..EAFB, referenced from every `minecraft:default`), every Manager page as a book page (`gen_gui_chrome.py` PAGES,
  page glyphs E000..E02C added to the default fonts by `build_served_pack.py`).
- Items: Owner rank for Robb (group key still `admin`), pink Co-Owner bound to Shuminite's UUID (`bound.coowner` in
  `player-ranks.yml`), BookPage captions on Shop, Codex front page and Recipe Book index.
- Guilds: `/insel` warps to an existing island and never claims again (records restored from factory saves).
- Core: raid menu for moderators (`/raidban`, aliases `raidmenu`, `antiraid`; heads of the whole network in join order,
  click = barrier, confirm = IP ban on every backend with the bot-raid message); Ferryman always answers on the quay and
  explains what the crossing still needs; `/exile repairquay [apply]` (removed in the 2026-12 cleanup, #435);
  one-time exile void trim (`plugins/AetherionCore/exile-void-trim.armed` on mmo-c, needs
  `worlds.aetherion_exile.generator: AetherionCore` in bukkit.yml).
- BossEngine: `/boss stage sweep <world> <x1> <z1> <x2> <z2> [apply]` for Seraphine stage leftovers; Helios returns
  people to the Star Ring; Quests: boss kill credit 128 blocks, Lark's pet catch is part of tutorial Act II.
- AetherMobs: pet bodies polished (cow and mooshroom patches, upright blaze rods, framed hacker terminal, 12-spike
  guardian, glow squid teal, dolphin slate, cat tail, butterfly wing borders).

## Aetherion Helm, staff panel (live since 2026-10-22)

`AetherionHelm/`: own Maven builds outside the root reactor plus a web app, see its README. Gateway (Javalin, SQLite,
login with mandatory 2FA, roles, audit log, host monitor) on the Hetzner host behind a Cloudflare tunnel on a panel
subdomain; Paper agent `AetherionHelm` on every backend and Velocity agent `AetherionHelmProxy` on the proxy talk to it
over loopback. React PWA in liquid-glass style; the Android app is a Capacitor shell that opens the live panel.
`.github/workflows/aetherion-helm.yml` publishes everything as the release `aetherion-helm`; `deploy-helm.ps1` installs
it from Robb's PC. Accounts: Robb (Owner) and Shuminite (Co-Owner, everything except managing staff accounts).
Language (2026-12-13): the Bridge is English by default everywhere (web, Windows app popups, gateway messages, command list
`commands.json` has `what_en`/`notes_en`/`where_en` next to the German originals). Settings still offers a German switch
(`helm.lang`), which only covers the older `t()` pages. Sealed private lists, Lull's own prompts and the in-game ban/kick/
warn screens (agent jars) stay German.
Claude Time (2026-12-15): Windows-app page with Robb's hours in the Claude desktop app on this PC (counted by the app from
install on, estimated before that from the Claude app's local logs) and a Discord Rich Presence "Working in Claude";
code in `AetherionHelm/desktop/usage/`, see `AetherionHelm/README.md`.

## Exile, ferry, islands, routing (2026-10-22, cloud session, PR #99)

Deployed with `deploy-exile-isles.ps1` (Core, BossEngine, Hub jar on mmo-r; islands moved by `ae-islands-migrate.py`).
- Veil Quay: the PR #99 turn was refused live (the recorded origin 600 51 322 was wrong); the turn really ran on
  2026-10-22 23:07 with PR #103's locator, see below.
- Exile void: the trim deletes every terrain chunk (bedrock or half-generated). Its premise was WRONG: the map's core
  stands on old terrain chunks, so the 10-23 run cut it out (repaired the same night, see below). Never re-arm
  `exile-void-trim.armed` as the code stands.
- Islands live on mmo-i only: mmo-r's Guilds jar parked, data moved; `/island` `/insel` `/guild` `/friend` on mmo-r, mmo-c,
  mmo-d cross to mmo-i (IslandLink), from the hub via mmo-r.
- Routing: `network.routed-commands.everywhere: true` arms travel commands on every backend but mmo-r; built-in labels
  always count, `/harbor` `/hafen` replay as `/harbour`; hub hops to mmo-r only for labels it does not answer itself.

## Exile void, islands on mmo-i, /exile from anywhere (2026-10-23, cloud session, PR #106 + #107)

Deployed 03:08 server time with `deploy-exile-void-isles.ps1` (main `6ed0008`: Core everywhere, Items, BossEngine,
Quests, Guilds on mmo-i; one restart of all five). The tutorial on mmo-r and mmo-i was already the newest code.
- Islands: mmo-r's data won. mmo-i's old island data is in `<mmo-i>/_retired/pre-island-move-<time>` (6 islands that
  only existed there, incl. david679964, can be restored one by one). Guilds jars on mmo-r and mmo-d are parked in
  `plugins/_disabled-network`; the old island worlds there bounce players to spawn (`network.islands.old-worlds`).
- `/exile go` crosses from the main world when the ferry gate passes (since A-52: Aetherion Level 75 and the Pathwarden
  beaten once, flag `pathwarden_down`; the story is no longer the lock; at the quay it boards the ferry); the hub routes
  it through mmo-r. The arrival barge hangs on a per-rider cable; the white screen holds until the line chunks are loaded.
- Exile void: the plugin trim cut the map's core (229 built chunks). At 03:24 a one-off script restored the 21 region
  files from `aetherion_exile.void-backup-20261023-030928`, then deleted only the 2998 terrain chunks outside the box
  around the map (blocks x -272..351, z -368..463, built chunks + 2). Inside the box the old terrain stays. Also gone:
  a small wooden hut (chunks 26..28 / 11..12) and cocoa far out. Copies: `aetherion_exile.trimmed-20261023-032447`
  (after the first trim) and `aetherion_exile.retrim-20261023-032447` (before the second).

## Harbour and ferry (2026-10-22, cloud session, PR #103 + #104)

Deployed with `deploy-harbour-ferry.ps1` (Core, Quests, Items, BossEngine, Hub; one restart of all five) and
`deploy-harbour-ferry-2.ps1` (Hub on mmo-r, quay turn, underside fill; one mmo-r restart).
- Veil Quay: `/exile turnquay [apply]` (ExileQuayTurn, removed in the 2026-12 cleanup, #435) finds the islet by voting on the schematic's rare blocks around the
  recorded origin, then turns it around the deck's middle. Live: found at 620 51 322 (97 % in place), now origin
  562 51 322, `exile.quay.facing: east`, bell in place, no causeway recorded. The jump pad reaches the quay once the
  gangway is solid at the recorded origin.
- Ferry: fog from the first step on deck, gantry and cable with slings (CABLE_TAG displays, purged by UUID), the
  Ferryman walks each passenger aboard (ExileFerryEscort: a per-player FancyNpcs copy, the real one hidden for them).
- Anker Harbour: displays are tracked by UUID and swept (stale ones survived in resting chunks); the boatmen and the crane's
  lighterman are FancyNpcs (OriginHand) rowing with oar displays; the Halcyon berths at a sky pier (`courier.sky-pier: auto`).
  `/origin dev underside [apply]` fills thin seabed over open air (9466 blocks placed live).
- mmo-r's `latest.log` is not cut at a restart and holds most lines twice: deploy scripts must find answers by content
  (lines after the last start line), never by counting lines.

## 10-25 rounds (PR #118, #119)

- Exile arrival: `CineCam` attaches the lens once its chunk has reached the client and `rebind()`s it before
  the white peels, so every rider opens on the same frame (before, the camera packet beat the entity and the
  player floated wherever they had joined). Every way aboard the King's Ferry (talk, bell, sneak, `/exile go`)
  has the Ferryman walk ahead; the shot starts a second after both are on the deck.
- The old Gate Warden (Closed Road) is retired; the Colosseum Proctor is the only Pathwarden quest.
- Onboarding: spine NPCs say at most three lines, task first (EN + DE). Chopping opens with the Forager's axe
  (the demo no longer blocks). Spheres bounce off NPC companions (Lark's parrot) unspent. Vex credits the kit
  on accept and posts the drill keys as keybind components. Temper's first booster is a pick of three
  (`tutorial/BoosterPick`). Mining starts at the Shaft Foreman, then the Surveyor's first blueprint tool; the
  Mining pad reads Quests' story flag `mine_road_open` instead of Ledger's stamp (veterans keep it via
  `MiningAccess.knowsIsle`). The Farm Isle road starts at the Farmer.

## Exile boss altars, harbour gaps (2026-11-02)

- Exile boss sites take a **vial** instead of a story talk (`exile/ExileVials`, key `aetherion:exile_vial`, staff:
  `/exile vial <boss|all> [player] [amount]`; players get them from the Keeper of The Last Bell since A-53, see below). Sites: Caedmon's sword
  (Hollow Sun), the music box (Seraphine), the star ring (Helios), the Maw (Nihil & the Unbroken), the Great Doors
  (Aetherion; the four lullaby seals and Orrin no longer gate anything). No vial: one action-bar line. A refused
  spawn or portal gives the vial back.
- Exile loop (A-53): the Keeper of The Last Bell (Quests `story/ExileBrewer`) brews a boss vial from isle finds plus
  coins (`exile-loop.vial-finds` 2, `exile-loop.vial-coins` 5000 in the Quests config): Hollow Sun = Crystal Finds,
  Seraphine = Prize Crops, Helios = Heartwood, Nihil = Trophy Fish. Each of the four bosses leaves an Echo
  (`aetherion:exile_echo`) with everyone who hit it; one Echo of each brews the Aetherion vial. Set pieces drop without
  doubles per player (BossEngine `loot/SetPieceLedger`, round mask `aetherion:set_round_<set>` on the player).
- Caedmon's sword is a display prop (`exile/HollowSword`): the vial makes it climb into the sky and flare into the
  Hollow Sun's falling star; it comes back down a few seconds after the fight. The old block sword stood on the
  boss's spawn column (its pommel became the arena floor); `/exile tidy apply` (removed in #435) removes it and the water curtain
  the void trim left west of the island (x -160, rows z -190 / 195).
- Seraphine spawns at -20.5 220 69.5, so her own stage hangs in open air over the Little Theatre (inside the
  hall it never fit and built itself on the roof). People falling from it are lowered back into the hall.
- Anker Harbour: `/origin dev underside gaps [apply]` fills the air layer between the seabed and the rock under it
  (bay columns only, natural blocks only).
- Gnomon and SamuraiBoss run on mmo-r only (Gnomon's mmo-c copy parked in `plugins/_disabled-network`).

## Cleanup round 1 (2026-11-10, cloud session, not deployed yet)

First round from [CODE_AUDIT_2026-11-10.md](CODE_AUDIT_2026-11-10.md). No behaviour change for players.
- Core: `ExileVoidTrim` and its `onLoad` hook are gone, with the three one-off scripts under `tools/deploy/`. A leftover
  `exile-void-trim.armed` file now does nothing.
- Every state file that was written with a plain `save` goes through `AtomicYaml` (temp file, then rename), 63 places in
  Items, Quests, Hub, Mining, AetherMobs, Guilds, Dungeons, BossEngine, Farming, Fishing, Foraging, Pit, Beta and Core:
  codex, recipe and blueprint unlocks, XP boosts, pets, hub players, friends, mob zones, spawners and more. A kill in
  the middle of a save can no longer leave a cut-off file. Not converted: the one-off exile tools, three NPC position
  files and the two dev arena configs.
- Items: `/bloodstonearena` and `/ashenvoid` need `aetherion.dev` or op for the teleport too (they dropped any player
  into the boss arenas). Side features (casino cabinets, millstone, root cellar, market stall, ambient props, Colosseum
  gate and escort, crypt discovery, wildlife looks) start through `startSafely`: a failure is logged as
  `[Startup] ... failed to start` and the rest of the plugin keeps starting.
- Repo: binary assets are marked in `.gitattributes` (the `*.nbm` CRLF trap), CI compiles SamuraiBoss and runs the
  Core, Farming and Fishing tests, the stale `helios-jars` workflow is gone.
- Deploy: nearly every plugin changed, so this is one round on all backends. Between 11-09 and the arrival of Robb's
  new PC nothing can be deployed (the ssh key lived on the old one), so the PR stays unmerged until then.

## Cleanup round 2: gear stats (2026-11-10, cloud session, not deployed yet)

Audit item C1. Same PR as round 1. No balance change: every number comes out as before.
- `de.aetherion.items.manager.EquippedGear` keeps, per player and equipped slot, what was read off the item (id,
  stats per capability for overworld and dungeon, any other item-only fact). An entry is dropped as soon as the item
  in the slot no longer equals the one it was read from, so a swap, an upgrade or a new booster counts on the very
  next read. There is no timer and no event to forget; an unchanged item costs one comparison instead of a meta copy.
- `ActiveEquipmentStats.getStat` sums the six slots from there. Providers that depend on place or time (skills, pets,
  isles, events) are still evaluated live.
- The set checks on the stat path read ids from there too: `UndeadCombat.wearingFullSet` (gear set bonuses),
  `DungeonArmor.wornPieces` and `DungeonGearProgress.wornLevelMultiplier` (dungeon callings), the coal ring in
  `ProgressionEffects`, the HUD's held item, and the two 2-tick set loops (`AetherionSetListener`,
  `HollowSunSetListener`, `DungeonCore.wornAetherionSetTier`).
- Before: around 80 item meta copies every 2 ticks for a player in full gear who is standing still (counted from the
  code). Not measured yet; take a spark profile on mmo-r after the deploy.
- New code that asks "what is this player wearing" should use `EquippedGear.itemId` or `EquippedGear.fact` instead of
  `itemManager.getItemId(player.getInventory()...)`. Slower set listeners (diving, healer, World Eater, Helios) still
  read the items directly.
- Deploy: Items only (mmo-r, mmo-d, mmo-c, mmo-i).

## Cleanup round 2: transfer and save timers (2026-11-10, cloud session, not deployed yet)

Audit items B2 (step 1) and B3 (first part). Same PR.
- Transfer: the Dungeons copy of `NetworkPlayerDataSync` is gone. Dungeons' `TransferSnapshotStore` uses
  `de.aetherion.core.network.NetworkPlayerDataSync`, so the list of files and keys a character carries, and how
  they are merged on arrival, exists once. The two copies only differed in comments and in when a storage warning
  is logged. Dungeons calls nothing in Core that the live Core does not already have. Its two own steps (staging
  files before login, repairing pre-v6 keys) live in `bridge/PendingSnapshotFiles`.
- Still open on the transfer (needs a build and test hops on every server pair, see the audit, B2): Dungeons'
  `TransferSnapshotStore` and Core's `CharacterStore` are two implementations of the same v6 character, and Core
  still starts the v5 `TransferSnapshotStore`.
- Save timers: the eight shared files in Items (coins, skills, progress, codex, recipes, blueprints, shards, XP
  boosts) each still save once a minute, but `core/SaveSlot` spreads their first run over 49 seconds so they no
  longer all write in the same tick. Still open (audit, B3): writing off the main thread and saving only the
  leaving player on quit.
- Deploy: Dungeons (mmo-r, mmo-d) and Items (mmo-r, mmo-d, mmo-c, mmo-i).

## Cleanup round 3: one character host (2026-11-14, cloud session, not deployed yet)

Audit item B2, step 2. Branch on top of the round 1 and 2 PR.
- The v6 character exists once: Core's `network/CharacterStore` (pack, claim, apply, outbox, quarantine, ledger)
  and `network/CharacterHost` (hop, quit, shutdown, join wait, redirect, guest). Where the two backend families
  differ on purpose, `CharacterStore.Policy` says so: `plain()` for mmo-c / mmo-i / mmo-m (travel as SURVIVAL,
  never merge leftovers, park legacy files), `gate(role)` for mmo-r / mmo-d (role as `from-server`, leftover
  adoption, legacy v4/v5 apply), exactly as the two copies behaved before.
- Dungeons builds that host in `bridge/RemoteServerBridge` from its `remote-transfer` config (same keys, same
  folder, same server name) and registers it as the network transport. `HubPortalBridge` calls `host.arrive` on
  join and keeps the gate's arrival teleports and pending-floor entry. Dungeons' `TransferSnapshotStore`,
  `TransferLedger`, `TransferGuard`, `CharacterSync`, `PendingSnapshotFiles` and `DungeonCharacterTransport` are
  deleted (about 2,000 lines).
- Small visible changes: the gate says "Crossing to the Dungeon Hub" instead of the server id, and a few error
  lines use Core's wording. `/aetransfer` on mmo-r / mmo-d shows "v6 via Dungeon Gate" and the guest flag.
- Still open: Core still starts the v5 `TransferSnapshotStore` (B2 step 3, after checking live that no v5 files
  are left).
- Deploy: Core (all five backends) and Dungeons (mmo-r, mmo-d) together; a new Dungeons jar does not run on an
  old Core. Test hops on every server pair before calling it done.

## Cleanup round 4: chunk loads, travel, leftovers (2026-11-15, cloud session, not deployed yet)

Audit items C3, A3 (one file missed), D6 and a new find. No balance or content change.
- Timers no longer load chunks. `Location.getChunk()` and `Block.getChunk()` load the chunk, so checks written as
  `getChunk().isLoaded()` were always true and pulled the chunk in on every run: animal zones, pet habitats, the
  shabby mine guard and world maps in Items (every 5-10 s, on every backend with Items), the forage isle guide (every
  4 s) and every merchant chest in Quests (twice a second). They now ask `world.isChunkLoaded`; the Items and
  Foraging ones also wait for the chunk's entities (`ZoneMarkers.ready`), so nothing is re-spawned next to a
  marker or display that is still loading. Content in chunks nobody is near now simply waits until someone comes.
  Startup restores and removal paths still load on purpose (one-off).
- Hub: spawn travel (`HubService.teleport`, used by the spawn menu and `/spawn goto`) and glowcap travel use
  `teleportAsync`; sound, message, compass and slow falling run on arrival. Origin profiles are saved through
  `AtomicYaml`.
- Removed eight unused classes (Quests `OpenRoadsGUI`, `QuestNPCManager`, `MiningQuestListener`, `QuestConfig`;
  Items `CraftCurve`; AetherMobs `PetEquipmentChangeEvent`; BossEngine `BossEngineConstants`, `SpawnTriggerFactory`).
  `TabScoreboardRebind` stays (rank system, has a test).
- Deploy: Items (mmo-r, mmo-d, mmo-c, mmo-i), Quests (mmo-r), Hub (mmo-r), Foraging (mmo-r), AetherMobs and
  BossEngine only for the deleted classes (can ride with the next deploy of those).

## The Hush, showcase boss (2026-11-14, cloud session, NOT live)

New instanced boss in BossEngine (`bossengine/hush/`, `bosses/the_hush.yml`, `hush.yml`), built without a
server to test on: it compiles, it has never been fought. Design, entry, admin commands and what is missing:
`BossEngine/docs/THE_HUSH.md`. `/hush enter` needs `hush.enter` (op by default) until the boss has a place in
the world. Its void world `aetherion_hush` is only created on the backend where somebody first enters.

## Private island as its own game (2026-11-21, cloud session, PR #155 + #156, Guilds only)

Plan: doc "Private Insel: Onboarding-Konzept", tab "Umsetzungsplan" (v2, four packages). P1 (PR #155) live on mmo-i
since 2026-11-21 17:03 CET. PR #156 adds P2-P4, deployed to mmo-i with one restart (see LIVE_STATE).
- Stages 0-3 on personal islands (`island/Stages.java`): First Shift, Werkhof (Workyard since 2026-12-01), Foreman's Hall, Grand Hub. The Hub
  tier and Island Tier follow the stage (no coin upgrades there); guild islands keep the Hub-tier ladder.
- Hand press at the Hub (128 Cobble -> 1 Compressed), stage-0 ramp (`stages.ramp-multiplier`, default 10; gone since 2026-12-01, see "Private island round 5").
- Dock (`island/DockService.java`, `menu/DockMenu.java`, Role.EXPORT): phase contract = stage gate, a daily, two
  regular contracts, a Guild Order when the owner's guild has its Guild Hall (coins to the guild bank), surplus
  sold for Dock Marks (1 per 512 raw-equivalent, stage 1+). Dock Marks buy cosmetics only. Airship is cosmetic;
  rewards are booked at ship start. Saved in each island file, section `dock`.
- Look and feel: build thunk, own tops for Splitter/Sorter/Overflow, island sound bed (`ambience.enabled`),
  five-second landing sweep on a new island (`landing-camera.enabled`, spectator camera, game mode restored on
  quit/next join), first-pick cards in the Build Tool.
- Guild: Harbour Beacon gives members' own quarries +10 %; project board "Give from my island"; guild joining from
  Level 20 in Guilds (`/guild` on mmo-i), founding still Level 75. Core IslandLink and the Items Manager tile still
  gate `/guild` at 75 on the other backends (follow-up needs a Core + Items deploy).
- Not done: building hologram snapping, Southwood broker board, account XP and booster rewards.

Compact buildings (2026-11-22, PR #157, Guilds only): every new building is a display-prop body on a small barrier
shell (`structure/Props.java` `prop_v2_*` templates, bodies in `logistics/CompactBodies.java`, no resource pack).
Mill, Forge, Depot and Storage Hut 2x2, Hub 4x2 (real lectern at local 0,1,1), Dock 3x2 (you walk on its deck).
Anchor = back-right cell, so the chute stays at (0,1,1) and belts start at (0,1,2). Older 3x3/5x5 props keep their
templates and bodies (props keep their template on upgrade); effects, tags and reach use `PlacedStructure.centerX/Z`.
Looks: calcite smock windmill (sails, fantail and sack hoist at tier 2), brick smithy (chimney, blast furnace over
the chute, anvil yard, copper hood at tier 2), half-timbered store that grows a storey per tier (Warehouse: brick
base, slate roof, crane), market-hall Hub (copper roof whose patina grows per tier, clock turret, turning gem, gold
at the Grand Hub), raised quay Dock (mooring mast, crow's nest, crane, contract board). The Build Tool has a Quarry
part (hologram = the rig, the tour hands the first quarry through it) and centres compact footprints under the
crosshair.

Compact quarries and conveyor polish (2026-11-22, Guilds only, follow-up to PR #157): new quarry housings use
`prop_v2_quarry` (2x2, minion on the anchor cell, chute (0,1,1), port (0,1,2)); bodies in `logistics/QuarryBodies.java`,
one look per trade and four tiers (`PropBodies.quarryTier`: timber / iron / copper / crowned): mine headframe with
winding house, farm barn + silo (crops, paddock or coop by product), grove saw shed under its tree, fishery hut on
stilts by a pond, mob keep with a grinder pit. The slim rig got the same lattice tower. Old 3x3 housings keep their
template and body. The Build Tool hologram shows the carried quarry's trade and level. Conveyors
(`logistics/BeltBodies.java` look, `BeltVisuals` motion): timber rails with copper caps, iron posts per joint, drums
with bearings, end walls, chamfered bends, inlet hood with chain curtain; chevron cleats run at the cargo's pace
(`BeltBodies.TICKS_PER_TILE`, also `CargoVisuals`) in one long interpolation per loop and dive into the drums; gold
marker cleats glow while the line is live (the old text chevrons are gone).

Island tour in flow order (2026-11-22, branch `claude/island-chain-onboarding`, Guilds only, after Robb's test):
- `island/IslandGuide.java`: Hub, then Corin's starter kit (Cobble Quarry into the hand, the Mill unlocked through
  `FactoryProgress.unlock`, `guide.kit-belt-tiles` free belt tiles, default 32; the first hut is always free), then
  quarry, Mill in front of its chute, belt into the Mill (he tops the Mill's hopper up to 128 once, so the first
  block comes at once), hut behind the Mill, belt into the hut, the "First chain running" card, then the Hub
  lectern: the Dock unlock costs 1 Compressed Cobble (was 4), the First Shipment 2 (was 4). Every piece is placed
  once; nothing is pre-built and there are no marked spots. The hand press stays at the lectern but is out of the tour.
- Corin never walks: he greets where the owner lands and takes a fixed post beside the Hub once it stands
  (a puff, he appears there). Too far for the bubble, his lines go to chat with clickable chips.
- Saves: `island_guide.yml` has `version: 2`; older files (hut-first tour) keep DOCK/SHIP, every other tour step
  restarts at HUB and `advance()` skips what the island already shows. Old quarry→hut belts get a "Pull up old
  belt" chip in the Mill-feeding step.
- Build Tool board (`structure/PartBoard.java`, shown by `PlacementService.showBoard` and `beltSpec`): a small sign
  on a post beside the hologram, never in it (dark panel in a copper frame, the part's name on a copper tab, a copper
  arrow toward the hologram, real items for In and Out, the cost, and the tour's hint via
  `IslandGuide.boardHint`). It stays while the part is held, turns to the player and grows with distance. It replaces
  the old first-pick notes. Belts get one too, beside the start chute.
- Machine tags: Mill/Forge show "128 Cobblestone → 1 Compressed" and "▸ 37/128 in the hopper"; a quarry without a
  belt shows its rate and "belt its chute". Personal factory goals: the first chain means quarry → Mill → hut
  (`mill_line` and the old `press` goal are guild-only or gone), bar total counts only the island's own ladder.

Island polish after Robb's run with a friend (2026-11-25, branch `claude/island-polish-101`, Guilds + Quests):
- Island choice: `island/StarterGates.java` stands three gates on the Isle Dock (display entities, one per starter,
  icon and name in the arch, a banner behind). Walking through opens `StarterSelectMenu.openGate` (one yes, the
  choice is for good); a crossing is caught per step, and whoever steps off the dock is set back on it. Config
  `starter-gates.enabled` (default true), `.forward` (3.0), `.spacing` (3.0). Needs Core's `islandsHost()` (mmo-i).
- Build Tool lesson: after the kit Corin no longer switches the tool; the player holds sneak and scrolls to the
  Quarry once (`PlacementService.attachSwitched`, a `coach` line on the tool's action bar, "Switch it for me"
  chip, kits bit `TOOL_TAUGHT`). Tour steps wait 2 s after the "done" toast (`guide.step-pause-ticks`, default 40).
- Splitter, Sorter, Overflow: a run counts as an exit when it leaves the cell (also a corner right after the cut or
  a belt laid sideways); free sides are marked orange and start a belt; the tool jumps to Belt after a cut; the
  goal bar says the next step for this island (`FactoryGoals.howNow`).
- Honest rates: Mills and Forges convert 128:1 in the flow (`LogisticsService.flows`), full quarries send nothing,
  the hut screen lists every feeder ("idle, nothing coming"), trickles read "1 every 11 min".
- Props without shaders: body parts take their light from the open air above the building (`MachineFx.lightFor`).
- Port markers only with the Build Tool in hand (Belt mode draws its own): `logistics.markers-with-tool-only`
  (default true). Green pads sit on the middle cell of each side, never on the chute's side.
- Costs pay from storage first, then the pack (`StructureService.available` / `pay`); the hut screen takes goods
  from the pack (`MenuKit.PackClick`, "Put everything in").
- "Pick up" everywhere, two clicks to confirm (`MenuKit.confirmPickUp`): a picked-up building keeps its tier and
  free status for the next of its kind (`picked-up.kept` in each island file); what it held moves to the other huts
  and the rest comes back with the next one. The Hub screen moves the Hub (pick up, Build Tool in hand).

Island round 2 after Robb's note on #199 (2026-11-25, branch `claude/island-polish-102`, Guilds only):
- First landing as one film shot (`island/LandingCamera.java`, `landing-camera.enabled`): the player spectates an
  item-display lens moved every tick with `teleport_duration` 4. It opens in white cloud until the lens's chunk and
  the island's chunks are on the client (`Player#isChunkSent`; the old armor-stand sweep showed nothing because the
  camera packet came before the client knew the stand), sends the lens once more inside the cloud, then 10 s:
  high and wide on the far side, a 170° descending circle, down into the player's own eyes on the spawn. The body
  comes back one eye height under the last frame, so there is no cut. Smootherstep in time, the path lifts over
  anything solid, sneak skips, quit/crash give the game mode back. Without the camera the old slow-fall drop runs.
- Honest storage, the rest of it: a machine that takes nothing right now (still being built, a full hut, a
  backed-up Mill) gets nothing in the flow and sends nothing on; a splitter shares only among exits that take; the
  hut screen says "waits, this one is full / still being built"; without AetherionItems a Mill passes all through.
- Land at the Hub: a Land tile on the Hub screen (slot 44) opens the land map. The map says when land is locked
  ("Land opens on Stage 3 · Grand Hub.") instead of glowing "buy" and refusing on the click.
- Tour step `LAND` after the first ship (tour is 9 steps now): Corin offers the first parcel as a gift
  (`LandService.attachGift`, kits bit `LAND_GIFT`), free and past the stage gate, once. Players already done with
  the tour don't get it. Land itself still opens at stage 3 for everything after that.
- Permanent border (`island/IslandBorder.java`, `island-border.enabled`): a slim rail at knee height (light blue
  glass round a sea-lantern core) along the build zone's edge (tier square + parcels), a crystal post at each
  corner. Display entities, never saved, built while someone is on the island, rebuilt (it draws itself in) when
  the land changes, gone a minute after the last person left.

Round 2 went out as PR #200 together with a DEV tile "Reset MY Island" (Items `DevHubs` slot 30, runs
`/island admin wipe`, island server only): live on mmo-i since 2026-11-25 21:08 CET (Guilds + Items, `main` `1e7c08f`).

Island round 3 after Robb's playtest (2026-11-25, branch `claude/island-round-3`, Guilds only):
- Isle Dock as a place (`island/IsleDock.java`): a small floating isle of real blocks under the dock spawn, built
  once per spot (`isle-dock.yml`), only into air, after taking up Core's quartz landing; skipped (and logged) when
  something else stands under the spawn. Grass and moss, a stone path from the arrival stone to the gates, an inlay
  in each gate's colours, lantern posts on the rim, a rock cone with roots and dripstone below.
  `starter-gates.build-dock` (default true).
- Gates (`island/StarterGates.java`): 3.4 high with rounded inner corners, a double lintel and a crown, their own
  feet blocks; a light wave runs through each gate sheet; the name sits on the lintel. The "Choose your island"
  banner now stands in front of the spawn at eye height, the gates behind it (`.forward` 7, `.spacing` 4).
- Corin stands at the spawn's height (`IslandGuide.spotNear` tries the spawn's floor level first), no more logs.
- Tour order, 11 steps, `island_guide.yml` version 3: Hub, Storage Hut (the Build Tool lesson is on the hut now),
  Corin's quarry, belt quarry → hut (goods flow, the hut counts), then Corin's second kit (Mill and Splitter
  unlocked, the first of each free): Mill beside the belt, Splitter cut into that belt, belt Splitter side → Mill,
  belt Mill → hut (the first Compressed), Dock, First Shipment (now 1 Compressed + 64 Cobble), first land. A chain
  already standing jumps to the Dock. Older saves keep Dock/Ship/Land; every other step restarts at the Hub and
  `advance()` skips what the island already shows.
- Calm chat: Corin speaks in his bubble only. Too far away, the owner gets one "Come over to me" line (at most every
  2 min, with a bell) and the talk waits until they come. The Build Tool's how-to chat lines stay off during the tour
  (`PlacementService.attachCalm`). Chapter parts still arrive on their own about 2 s after a step is done.
- Ladder: Splitter at stage 0, Overflow Gate at stage 1 (Werkhof), Forge and Sorter at stage 2. The ship step shows
  a one-time card of what the Werkhof brings; the stage beats name the new parts. Personal goal "Keep the Mill fed
  first" (Overflow) after "split"; the old Overflow goal is guild-only.
- Out of the beta on purpose (Robb, 2026-11-25): a machine that makes something new out of several resources. Kept
  as an idea for after the beta.

Island round 4 after Robb's list of 2026-11-28 (branch `claude/island-110`, Guilds + Quests + AetherMobs, mmo-i
only; played end to end three times on a private staging copy with a real client, English and German):
- The gate is the choice (`island/StarterGates.java`, `StarterSelectMenu.claimGate`): walking through a gate from
  the front claims that island at once, no screen. Corin's welcome offers "Wrong island?" while nothing is built
  (twice at most): the island is given back and the player stands at the gates again. Signs on the Isle Dock are
  fixed in place (`Billboard.FIXED`, English and German twins shown per reader). Nothing wild lives on the dock:
  Items' ambient wildlife is told to stay away (`WildlifeLooks.quietWorld`), AetherMobs spawns no wild pets there
  (`DungeonWorlds.isIsleDock`), and Guilds takes off whatever is left (a camel is "tame" from birth: only an owner
  makes a pet).
- Talk-and-task tour (`island/IslandGuide.java`, 12 steps, `island_guide.yml` version 4 with `briefed`): a step is
  explained and its part handed over only in a talk with Corin: on the owner's click, or as his reaction when the
  task before it is done. He speaks of his own accord only while he is on the player's screen (`inView`); else one
  bell, a gold "!" over his head and the bar's "Talk to Corin (he has your next step)". A moment that is playing
  (Hub ritual, first ship) has the floor first (`Hand.quietUntil`). The landing looks at him, so his first line
  opens in view (`UnlockService.faceGuide`; the camera takes the stand's pitch). The whole tour is one long morning
  for its owner (`UnlockService.skyTick`, a quarter of the usual pace, kept in the player's `tour_sky`).
- Corin has his own face: cast skin `isle_hand` (`docs/npc/skins/paint_skins.py`, bundled in Quests, signed once
  per server through `LivingNpcSkins`; `guide.skin: aetherion:<cast id>` or an account name). The old default
  `MHF_Villager` no longer resolves and left him a random default body on every start.
- Quarries are built, not handed out: the First Shipment pays a Quarry Core and eight Compressed of the island's
  trade good (`DockService` extra `kit:<type>`), tour step `CRAFT` has the owner build it in the recipe book
  ("Ready to craft", `AetherionItemsAccess.openReadyRecipes`) and set it down. The tour's first quarry is always
  the Cobble Quarry, whatever else is carried (`IslandGuide.wantedQuarry`).
- Fixed on the way, also for islands outside the tour: Quarry Cores, quarry parts and the Compressed bundles could
  not be made by id (`ItemFactoryAccess.create` does not know them), so stage contracts paid no core and the Coin
  Shortcuts for parts sold nothing; `AetherionItemsAccess.create` asks `CompressedResource.fromId` as well. The
  tour's gift parcel no longer pays the 40k "buy land" goal (`FactoryGoals.attachGifted`).
- Overflow Gate is retired: old pieces load as Splitters (`StructureType.byId("overflow")`, the block is swapped),
  nothing unlocks or builds it any more.
- Build Tool: Corin hands it over with a card; it lives at the Hub (lectern tile, and a tool rack outside,
  `island/ToolRack.java`). Anything but the player's own Q brings it back with its part (rejoin, death, a trip
  away: `PlacementService.restoreTick`, PDC `build_tool_out`); a wiped island takes it along. Orange chutes carry
  "OUT", green pads "IN"; the colours card comes once when the first quarry stands. A piece aimed at a belt lands
  in the belt even when the look passes over its plate (`beltUnderCrosshair`), and the Splitter step only counts
  once a Splitter is fed (a Splitter beside the belt used to strand the tour). The tool's glowing markers step
  aside while a big card is up.
- Cards: `hud-cards.big-stay-close: sneak|both` in Quests (with `big-stay: true`): only the sneak key closes a big
  card, and only once it has come in. mmo-i runs `big-stay: true`, `big-stay-close: sneak`,
  `toast-hold-ticks: 100`. The Mill gets two starter batches, so neither the Dock's price nor the first shipment is
  a wait.
- No vanilla pop-ups on islands (`world/QuietVanilla.java`, `quiet-vanilla-toasts`): advancement criteria and
  recipe discoveries of the `minecraft` namespace are not counted in the island worlds and on the Isle Dock.
- Staff test rig: `/island admin puppet <player> ...` (gate, click, next, pick, use, left, scroll, part, drop, slot,
  open, menu, state, wipe) does exactly what the player's own click would; the staging copy and its camera client
  are described in `aetherion-ops` (`isle-stage/`).
- Open, on purpose: menus, machine tags, the tool's action bar and the goal toasts are English only (Corin, his
  cards and the bar are bilingual). Aetherion recipes still raise the game's "New Recipes Unlocked!" toast
  (`BukkitRecipeService.discoverRecipes`, every backend). Vanilla advancements are on for every other world.

## Paged talk and screen cards (2026-11-22, cloud session, Quests + Guilds, mmo-i first)

Robb's ask: far less text. Two switches in the Quests config, both off by default, so a server only changes when
its live config turns them on (first mmo-i; on every mmo backend since 2026-11-25, Robb's OK).
- `paged-talk.enabled` (`talk/TalkUx.java`): a bubble line waits for the player's click (left/right-click the NPC
  or its bubble, or left-click while looking at them); a click while typing shows it at once; a breathing ▾ means
  more is coming; reply chips come once the last line is read. NPC lines no longer go to chat: one grey log line
  per conversation (hover = transcript, click = book of the last 12 talks, `/aetalk log`), "had more to say · N
  unread" when the player walks off. Callers hand paged lines over at once (`DialogManager.DialogRun`,
  `LivingNpcProfile.say`, `TalkAccessImpl.say`, Corin's `IslandGuide.pump`); follow-ups that must wait use
  `DialogPace.whenFree`. A LOW-priority FancyNpcs bridge (`LivingNpcInteractListener.registerPagedTalk`) turns a
  click on the talking NPC into "next line" and cancels it, so no click handler restarts the talk.
- `hud-cards.*` (`talk/HudCards.java`): a small toast at the top (step done, what's next) and a big animated card
  above the middle (quest done, island milestone: rows tick in, real item icons, "+250" counts up), then one summary
  chat line. Display entities at the player's eye with billboard CENTER, so the camera-space translation keeps them
  in front however the head turns; only the owner sees them; probed every tick across the whole card (nine rays:
  blocks, block and item displays by their drawn box, bodies, the talking NPC) and pulled closer (same size on
  screen) in front of whatever is nearer. Big cards hold paged lines back; a left-click sends one away.
- Card look (second pass, same evening, Robb: "aktuell einfach nur ne box"): the big card is a crest with the
  moment's item turning in it, a fan of rays behind it, a ribbon with the header across a framed plate with a point;
  rows with an icon and "+N" become reward slots whose number counts up, other rows a list with icons. The toast is
  a slim plate with a check (or gem) badge on its left edge and a bar that runs down while it stays. Every shape is a
  `" "` text display (its background quad scaled and turned about the view axis). Crest item: the card's emblem
  (`Cards.big(..., emblem)`, quest complete = nether star), else the first block among the row icons.
- Quest moments (`feedback/QuestFeedback.java`, `QuestManager.cardRewards`): objective done and "ready" are toasts,
  quest complete is the big card with the rewards as rows instead of reward chat lines.
- Other plugins: `de.aetherion.quests.api.Cards` (plain types; false = cards off, say it the old way). Guilds reaches
  it only through `island/IslandUi` (soft hook, provided dependency on AetherionQuests): Corin's tour steps get
  toasts, first chain / Hub founded / Compressed Cobble / stage-ups get big cards, ship, factory goals, upgrades and
  first-pick part notes are toasts, the hand press and "built" lines go to the action bar.

## Aether Journal, phase 1 (2026-11-23, cloud session, PR #192, switch off by default, on network-wide since 2026-11-24)

Robb's ask: the Manager is too overloaded; make it one clean book that grows with the player. Backup of the old
Manager: branch `backup/manager-pre-journal-2026-11-23` (= main `8326dea`). Concept: the Claude Doc linked in the PR.
- Switch `journal.enabled` in the Items config (default false, read on start). Off = the Nether Star Manager, every
  text unchanged. On = slot 9 is a book (Worn / Bound / Aether Journal, same `ItemKeys.manager()` key),
  `AetherionManager.open` opens `menu/JournalMenu.java`, `/journal` is an alias of `/aetherion`.
- The page is one inventory title: `core/api/JournalPage.java` (frame, spread, ribbons, gold line, plate, line texts
  in the fonts `aetherion:jrn_line_1..4`). Art: `tools/gen_journal_art.py` via `gen_gui_kit.py`, kit glyphs
  0xE400..0xE443; codepoints and the Chapter order are mirrored there.
- Chapters: Today, Character (Stats, Skills, Pets, Storage, Loadouts), Journey, Atlas, Workshop, Market, Codex,
  Company, Settings. Visibility follows the Manager gates (`AetherionManagerGUI.gates`); tile clicks reuse
  `AetherionManagerListener.handleManagerClick` via `runTile`. PDC `journal_seen` marks chapters already opened.
- Texts: `core/api/JournalText.t` rewrites "Nether Star → Skills" into "Journal › Character › Skills" while the
  switch is on. Sinks: `LangPack`, `TalkText.fill`, `DialogueRuntime.fill`, `UnlockToast`, `ProgressionService.hint`;
  other Manager strings are wrapped where they are sent. New Manager-pointing texts: write them as today, the
  rewrite follows, and keep JournalText.TILES in step with the chapters in JournalMenu.
- Live on mmo-i since 2026-11-24 00:17 CET (main `969d94b`, one restart, log clean; backup and staging
  `journal-mmoi-20261124-0010` with `rollback.sh`; pack `03ab6779` -> `2f055c74`, only the 18 journal files added).
  Rest of the network only after Robb's test: Core on every backend that gets Items, Quests, Hub, Farming or Guilds
  (they call JournalText), the switch off there until he wants it.
- Polish after Robb's first test (2026-11-24, PR #194, live on mmo-i since 21:01 CET, main `aba7c1c`): pages fill from the top (`JournalMenu.pack`, Atlas
  without Teleports on non-Hub servers left row 1 empty); Today's first line is the quest's step as the quest bar says
  it (`QuestProgressDisplay.step`, shared), with where and how far, and a click shows the way (a comet of light, only
  the player sees it); without a quest it is the island's goal (`IslandAccess.nextGoal`, Guilds `IslandBar.goal`:
  tour step or factory goal), else the guide's tips. Second line adds Codex rewards to claim. A sub-menu's Back turns
  to the chapter the player came from (`AetherionManager.back`, `ManagerNav`). Every journal line has its own icon
  (`menu/JournalIcon.java`: paper, CMD 7800 + i, locked 7850 + i; art in `gen_gui_icons.py` `JOURNAL`, append only).
- Final polish before the network rollout (2026-11-24, after Robb's second test): the hotbar book has its own cover
  per stage (BOOK, CMD 7900 + `JournalMenu.coverStage`: Worn tan leather, Bound brown leather with brass and a strap,
  Aether = the old Manager book with the A rune breathing light, 8 frames; `tools/gen_journal_cover.py`, written by
  `gen_gui_icons.py`). `menu/JournalSounds.java`: one sound family from vanilla foley (open by cover stage, a page
  turn per ribbon a shade higher each chapter, enchanting ink + two chimes for a new chapter, a muffled clasp for
  locked lines, a chime from the target when the way light arrives, a book set down on Escape). `JournalText` now
  also catches "§eManager" (Lark said "Manager → Pets"), smooths the sentences that only fit the star, and Quests runs
  cards, the quest bar, hints and the journal's step line through it, so texts from other plugins and live YAML read
  as the journal too.
- Live on every backend since 2026-11-24 23:04 CET (main `7400453`, switch on in all five Items configs, one restart
  each, logs clean; pack `d7d99510` -> `f6ad1a14`, only the covers added; backup and staging
  `journal-network-20261124-2258` with `rollback.sh`). A scan of every live plugin text file found no "Nether Star" or
  "Netherstern"; "Aetherion Manager" was left only in Ledger's Court's blurb (#197, live on mmo-r since 2026-11-25; the
  hub server keeps its own Hub jar and runs no journal) and in a DeluxeHub config comment players never see.

## Journal sub-pages (2026-11-27, PC session)

The menus the journal opens (Skills with Overview and Presets, Storage, Stats, Loadouts, Pets with Aetherlex and
details, the Codex books, Recipes, Anvil, Shop, Bazaar, Auction, Teleports) were still the old Manager pages: a
frame per menu, a flat page. While `journal.enabled` is on they are now pages of the journal:
- `core/api/JournalPage.leaf(chapter, rows, label)` builds the title: the chapter's frame (`JournalPage.theme`, the
  same as the chapter page), the journal's leather and paper with a soft fold in the middle (no hard spine: grids and
  captions run across it), the folded corner under the bottom-left slot (Back; a small seal there is left out), the
  chapter's ribbon hanging out under the book (`TAIL`), kit pockets/seals per slot, gold under the picked slot (mark
  18 pocket, 19 seal; mark 20 is the recipe arrow), the path on the plate ("CHARACTER · SKILLS") and captions in
  ink. Art: `gen_journal_art.py` (leaf 0xE451..0xE456, tails 0xE460 + 16 * (rows - 1) + chapter) and the three
  extra marks per row in `gen_gui_kit.py`.
- Items: `util/ManagerChrome.title(Page, captions, label, picked...)`; every `Page` carries the old page's marks as
  one word per row, so slots stay where they were; the Codex pages gold their own tab. Off = the old overlays,
  byte for byte. Plate paths are dynamic for storage pages, recipe lists/details and Codex entries.
- AetherMobs (Pets collection via `ManagerChrome.PETS`, Aetherlex and details via `JournalPage.open`) and Hub
  (`SpawnMenu`, Atlas › Teleports, gold under the chosen /spawn) use the same.
- Check art without a client: `ManagerChromeTest` writes every page with `-Djournal.samples=<file>`, then
  `tools/render_title.py <file> <dir>` renders them with the pack fonts (client layout rules, stand-in items).
- Not converted (own books, not journal sub-pages): isle journals (Origin/Grove/Mine isle), island and guild menus,
  beta checklist, dev/staff menus, traders and other kit (`ChromePage`) menus.

## Soll-Bild rounds (2026-11-27, PC session, main `bfac5da2`)

Robb's target picture (`aetherion-ops/docs/audit/SOLL_UND_AUDIT_2026-11-27.md`, rules in `GRUNDLAGEN_2026-11-27.md`) is
being worked step by step; every round is live and listed in `aetherion-ops/docs/LIVE_STATE_2026-10-19.md`.
- Level system v2 (skills always level, talents scale with their skill, slots at Aetherion Level 1/5/10/20/35/50/75),
  anvil handling, one booster of each kind, felling by hits + notch + gold spot (no aim), screen cards instead of chat,
  pet `strict-areas` + painted zones, animal pens (`/aepen`, `animal-pens.yml`), curiosities 66 → 20.
- Area pass, main island: pet zones repainted (mmo-r `pet-habitats.yml`), Clucksworth Barn = 8 pens,
  `world.natural-animals: false` on mmo-r, 4 path-middle chests moved, 4 chat-only harbour NPCs removed, Ore Ledger →
  Assayer, prop anvils inert. Tools: `aetherion-ops/tools/area-pass/`.
- Dialogs: teachers explain their whole system (Forager, Miss Ledger, Craftsman, Tackle, Temper, Lark); the word list is
  applied in Quests, the isle plugins, Hub and Items (Journal, talents, Amboss, Rezeptbuch, Fangkugel, Mining/Farming/
  Foraging/Fishing Isle); residents open with one sentence, the rest behind topics; isle desks (TalkDesk) speak German.
  Check DE with `python docs/dialogs/tools/validate_de_overlay.py` (pip pyyaml, PYTHONIOENCODING=utf-8).
- Journal as handbook: `progress/PathLadder` (nine milestones from existing gates + next three goals, "Path n/9" on
  Today), `menu/HandbookBook` (written book, `/handbook` `/handbuch`), `menu/JournalDe` (the whole Journal in German at
  render time, unit-tested). Dialog paths name the real Journal path ("Journal › Workshop › Recipes").
- Source files of Quests/Items/isle plugins are CRLF: patch with `newline=''`.

## Dungeons measured and fixed (2026-11-27, PC session, main `54b3dbce`)

Beta list A-06 to A-12. Numbers come from bench runs with a test player on mmo-d.
- Measurement: `instance/DungeonRunMetrics` logs one `[DungeonRun]` line per run (build time, tick work, stalls as the
  gap between tick starts, most mobs/entities/chunks, slowest step) and appends `run-metrics.csv`; any stall of
  `run-metrics.stall-ms` (150) is logged as `[SlowTick]` with what ran in it. `/dungeon metrics` lists recent runs.
- Bench: `/dungeon bench <player> <1|2|3> [seconds]` (console or admin) plays a run with a test player: readies,
  moves it room to room or pack to pack, kills what is left, then the boss (`instance/DungeonBench`).
- Dungeon worlds never save (autosave off). Anything in a chunk that unloads is gone, and anything on their disk is
  left over from a restart save. So: run chunks are loaded off-thread and pinned (`instance/DungeonChunks`), and
  dungeon mobs, bosses and minions read from an `aedun_` disk are removed on `EntitiesLoadEvent` (Dungeons) or never
  adopted (BossEngine `staleDungeonBody`).
- Floor 1 is built ahead of time by the warm pool (`instances.prebuilt-floor1`, 2 worlds; one room template per tick
  via `LerfingTestBuilder.pooledSteps`). The on-the-spot build (1.6 s freeze) is only the fallback.
- Floor 2 archers are strays (`AbstractSkeleton` cast); spawn errors are caught; the kill target follows what really
  spawned and drops to "everything left" if mobs are lost.
- Floor 3: recycles despawn bosses before removing entities, BossEngine's `despawnInWorld` also takes bodiless
  encounters, and mmo-d's stationary `dungeon_aetherion_home` spawner is off (it put the boss on the throne early).
- Parallel runs: `instances.max-runs` (3). Floors 2 and 3 use their base world, and while it is in a run the warm pool
  copies it off-thread (no lock, no uid) as the spare for the next party. mmo-d's `dungeon_aetherion` allows 4.
- Damage numbers on dungeon mobs: the hit goes to the PDC HP pool and is left as `aetherion_boss_hit` metadata, which
  Items' `DamageNumbers` reads (as for BossEngine bosses).
- Instance worlds are created with `keepSpawnLoaded(FALSE)` (no spawn-area preparation, was ~0.7 s each).

## Tutorial isle Morningbell (2026-11-28, PC session)

The last big piece before the beta: every new player starts on **Morningbell**, an island of its own on the new
backend **mmo-t** (world `morningbell`), learns each core system when it is first needed, beats a first boss and sails
to Anker Harbour (mmo-r) with tools, armour, boosters, a talent and the first lessons filed as done. Concept: Claude
Doc "Morningbell: Konzept für die Tutorial-Insel" (project files). Robb's rules: each step needs the one before it,
the boss comes last, texts a ten-year-old understands, nobody skips it the first time ("the short way" exists only
for players who rang the bell before).

- **Order** (`isle/Step`): arrival flight before sunrise → ring the bell (the sun rises) → Oda: Journal → Burr: fell a
  tree, first skill XP, trade, workbench: Simple Pickaxe → Grett: stone and coal, iron is too hard (Mining Power) →
  Ansel: stone armour at the forge bench, wear it, Simple Sword, one booster of each kind, socket one at the anvil →
  Hilde: a talent (Journal › Skills), golem drill (parry, roll, three full swings) → the Flat: **Old Clanger** (a
  hermit crab wearing the harbour bell; he gives up, nobody dies) → Captain Wim: the ferry.
- **Module `AetherionTutorial`** (`role: auto`): on mmo-t `isle/Director` runs the lessons (EN + DE per player, beats
  start on the NPC click or on the finished task, never on reading), `Guide` (bar, glow, the trail of light on the
  ground, cards), `Scenes` (arrival, sunrise, departure), `Boss` + `ClangerRig` (private display rig, own fight),
  `Cast` (7 teachers + 8 islanders, painted skins shipped signed), `IsleRules` (nobody dies, nothing breaks but lesson
  blocks, command list), `Notes` (wraps `AetherServices.quests()`: sees what the gameplay plugins report, answers
  `isQuestActive("lesson_combat")` during the drill, feeds the Journal's Today page), `Sandbox`, `Ambient`. On mmo-r
  `main/MainArrival` welcomes a graduate (purse, teleports capital + mines, a card) and sends anyone who is still in
  the middle of the island back to it. Staff: `/morningbell status|step|next|reset|skip|boss|tp|marks|visit|poke`.
- **Who goes there**: the lobby's "play" (AetherionPit `TutorialGate`, config `tutorial.enabled`) sends a player
  without a character (no transfer ledger entry, no main-world Quests file) to mmo-t; everyone else to mmo-r as
  before. State per player in `<shared>/tutorial/<uuid>.yml` (new / in_progress / graduating / done, step,
  completed-once; the beta wipe does not touch it). The island not answering twice within ten minutes lets a newcomer
  through to mmo-r (the old harbour lessons still work as the fallback).
- **Hand-over**: the isle stamps `tutorial_graduation` at join (keeps Egon's welcome quiet), and when the ferry casts
  off files `welcome_aboard`, `gather_wood`, `lesson_manager`, `lesson_boost`, `lesson_combat` as completed and lifts
  the stamp, so Miss Ledger's stamp is the first thing the mainland asks for. The character crosses by the normal
  transfer snapshot; mmo-t has **no** shared player folders.
- **Visits**: `/tutorial` (lobby or mmo-r) takes a player who has a character to the island **without** it: Core
  `CharacterHost.guestPass` lets them in with nothing staged, applied or packed, `Sandbox` clears what an earlier
  visit left on mmo-t (it refuses when any player folder there is a link to shared storage), `/tutorial leave` or the
  ferry ends it. The character is never touched.
- **Small changes elsewhere**: Core `ServerNames.TUTORIAL` (a character backend), `guestPass`, no exile quay on
  mmo-t; Quests `PlayerQuestStorage.clearStarterKit` and `hud-cards.big-stay` (big cards stay until sneak or
  left-click, hint in the card's foot; off by default, on on mmo-t); Items `AreaService.placeNamer` (HUD place names
  from another plugin) and `WildlifeLooks.quietWorld` (no ambient wildlife in that world).
- **mmo-t setup** (not like the other backends): no AetherMobs (biotope titles), Items `combat-system.yml` with the
  learner timings and `tutorial.enabled: false`, Quests `hud-cards.big-stay: true`, vanilla advancements switched off
  in `spigot.yml`, Tutorial `isle.open: false` (only ticket holders get lessons). Details and the build script:
  `aetherion-ops` (private).
- **The world is generated**, not hand-built: `AetherionTutorial/tools/isle/` (`python isle.py <out>` writes region
  files, the data pack with the island's own biome, and `isle.json`: the named spots and the lesson trail the plugin
  reads). Change the island there and build it again; do not edit the live world by hand. Skins:
  `tools/skins/paint_cast.py`.
- **Tests** (private staging copy of the chain lobby → mmo-t → mmo-r, bots plus a real headless client): the whole
  way with the character crossing, quit and resume, landing on mmo-r half-way, classic chat talk, a visit with the
  short way, after a wipe, the island down, and armour / boosters / talent / drill with real clicks. Scripts in
  `aetherion-ops/tut-stage/`.
- **Found on the way** (worth knowing elsewhere): a see-through TextDisplay is drawn before block displays and gets
  painted over by them; Items' `NaturalSpawnGuard` removes hostile mobs outside combat zones and `WildlifeLooks`
  un-hides and labels every mob without the scoreboard tag `NPC`; the Journal's tile is called "Skills" (talents are
  its bottom row), so dialogs must say that.
- **Live since 2026-11-28 12:35 CET.** Verified on the real servers with a test player (`QaTut01`, an offline test
  identity that plays its own proxy: `aetherion-ops/tut-stage/bot/probe.mjs`): newcomer → island → ferry → mmo-r with
  the whole inventory and the welcome; then "play" straight to mmo-r; `/tutorial` as a visit without the character
  and back. TAB runs the network config on mmo-t minus `belowname-objective` (it wrote "NPC" under every cast name)
  and minus the pet lines of the tab list.
- **Open**: Helm (staff panel) does not list mmo-t yet; fights are private (other players see a fighter swing at
  air); world polish list (quarry floor, a bigger wreck on the Flat, village interiors) in the ops notes.

### Polish round: farm, pets, one booster, free visits (2026-11-29, PC session)

Robb's list after his first play-through and the friends' test (project files `audit/NEXT_TUTORIAL_POLISH_ROBB_*` and
`NEXT_POLISH_ROBB_*_EVENING`). Where this differs from the bullets above, this is the current state.

- **Order now** (`isle/Step`): arrival → bell → Oda: Journal → Burr: tree, trade, Simple Pickaxe → Grett: stone,
  coal, iron too hard → Ansel: armour, sword, **one** booster picked from a page, socket it → **Hob (Downs Farm):
  cut ten ripe wheat with the hoe, trade them for a Pet Treat** → **Wren (the fold): craft a Catch Sphere, catch the
  rabbit on the meadow, send it out, feed it** → Hilde: talent, drill → Old Clanger → Captain Wim.
- **Farm**: the wheat by mark `wheat_field` can really be cut (ripe wheat, hoe in hand, lesson reached); it is
  replanted in the same tick and ripe again after `isle.crop-regrow-seconds`. mmo-t has no AetherionFarming; Items
  pays the drop.
- **Pets on the isle**: mmo-t now runs AetherMobs. The isle is a "quiet world" (`PetAccess.quietWorld`): no random
  wild pets, no biotope titles, no dragon rolls; only scripted pets live there. `isle/Wildlife` keeps a few at the
  marks `wild_<species>` (they stay near their spot and come back `isle.wild-pet-return-seconds` after a catch); the
  lesson's rabbit is a scripted pet reserved for its player, calm, and a guaranteed catch. AetherMobs reports
  `PET_CATCH` and `PET_TREAT` through `QuestProgressAccess.noteUsed` (equipping already reported `AETHER_PET`).
  Lark's `pocket_zoo` on the mainland is deliberately not filed at graduation: it stays an optional first catch.
- **Boosters**: `isle/BoosterGift` shows all twelve, each with what it does and which carried piece takes it; one
  click, one booster. A kind that fits nothing the player carries cannot be picked.
- **Old Clanger** is a test of the drill in three thirds: only jabs (the way in is the parry), only slams (roll
  through), then both. His health stops at the end of each third, he shuts himself in the bell between them, and
  whoever keeps missing gets more time and after four misses an opening anyway. Still nobody dies.
- **First minutes**: the newcomer spawns where the flight begins and waits inside the white mist until the ground
  about that spot is on the client (`isle.flight-preload-chunks`, at most `flight-preload-ticks`), then the film
  flies one curve at an even, eased pace timed by the clock. On the Landing a card names the one goal; Tolly calls
  from 13 blocks away, arrows lead back, at 46 blocks the player is put back by the bell. mmo-t's
  `paper-global.yml` sends chunks faster (`player-max-chunk-load-rate` and `-send-rate` 300).
- **Effects**: nothing on the isle is a vanilla particle any more. Core `Vfx.only(player, draw)` draws for one
  viewer, `Vfx.mark(key, centre, colour, radius, fill)` is a named ground mark that follows its owner (Old
  Clanger's slam), Core `GroundArrows` is the main world's chevron trail as a class of its own; Items `DisplayVfx`
  draws all of it. The lesson trail on the isle is that chevron trail.
- **Who gets what on the isle** (`IsleRules.plan`): the tutorial file says in progress or graduating → the lessons;
  somebody with a character of their own (transfer ledger) and `isle.visits` → a **free visit**: the own character
  comes along like on any other backend, no lesson, the house rules still hold (nobody dies, nothing breaks but
  lesson blocks), people talk, the wood, the pit and the field work, Hilde offers the golem and Old Clanger again,
  Captain Wim or `/tutorial leave` goes back. A free visit leaves no trace in the tutorial file. Anybody else is
  walked to the main world (staff may stay).
- **Commands**: on the main world `/tutorial` is the ferry to the isle with the own character (free visit) and
  `/tutorial replay` walks the lessons again with empty pockets (the old "visit": `guestPass`, `Sandbox`). In the
  lobby `/tutorial` is still the replay. Staff: `/morningbell free [player]` starts a free visit for somebody on the
  isle, `/morningbell poke wheat|sphere|catch|equip|feed|... [player]` does a lesson's task for a player.
- **Why Robb could not dodge on 2026-11-28**: he had typed `/gamemode creative` (the combat kit is off in creative
  by design). The isle now says so when staff switch to creative there. The real faults behind it are fixed: a
  quit during the ferry film left the body at the camera's place (now the pier), and a player without a lesson got
  no arrival handling at all (now the free visit). Items' `WorldRulesListener` switched the daylight cycle back on
  every minute; `WorldRulesListener.exempt(world)` keeps the isle's morning.
- **World** (generator `AetherionTutorial/tools/isle`): the Bell Steps reach the trail (they ended four blocks up),
  plank footbridges where a way crosses the stream, the ground eases up to the Old Watch ring (it stood on a
  four-block cliff), Hob's field, Wren's bench and meadow, ten wild-pet spots. `check_cast.py` now runs inside
  `isle.py`: every person is settled on solid, free ground facing the open side (`settle`), the trail is checked
  for drops and water, and a build with a problem is refused unless `--force`. 98 marks.
- **Buildings, second pass** (after a look at all 16 places in the client, same day): the Flat got its story, a
  cog driven ashore outside the weir (stern on the sand, bow down in the shallows, heeled over so the deck faces
  the arena, broken deck, a hole that shows the ribs, the snapped mast; its top, the yard and the torn striped sail
  on the beach, cargo at the tide line) and weathered sea stacks; the small boat ribs inside the ring are gone, so
  the fight has the whole ring. The windmill is a tower mill with a stage on brackets, a whitewashed upper tower,
  a tail pole and four lattice sails (two with cloth, two reefed). The keeper's cot is wider, with a store, his
  upturned boat on trestles and crab pots; a red flag flies on the lighthouse gallery. Marks and trail unchanged.
- **GUI scale**: the cards and the talk bubbles are drawn in the world in front of the eye, so their size does not
  depend on the GUI scale (it depends on the field of view). Chest menus, titles, the bars and tooltips are the
  client's GUI and grow with it: with the default "Auto" a six-row page fills the screen top to bottom (the
  virtual screen is then about 427 x 240), and the server can neither see nor change that setting. So: the isle's
  titles and flight captions are short enough for that screen (a title is drawn at four times, a subtitle at two
  times the scale and neither is fitted), and after the first look into the Journal one chat line says where the
  GUI scale is. Open network-wide: about forty titles and subtitles in other plugins are too wide for an Auto
  screen (Mining, Dungeons, Guilds, Fishing, Farming, BossEngine); a page with fewer rows is the only way to make a
  menu smaller.
- **Tests** (staging chain, bots plus the real client): `bot/chain2.js` (newcomer with a pet → main world with the
  pet; veteran; replay from the lobby; free visit with the character and back; replay from the main world),
  `bot/edge2.js` (quit and resume, landing on the main world half-way, classic talk, short way, after a wipe, isle
  down), and the lessons in the headless client (`polish/steps.sh` with `walk*.txt`, `catch.sh`, `gui.sh` for
  other GUI scales). `/pet parade` does not work on the isle (quiet world removes unscripted pets).
- **mmo-t setup now**: AetherMobs is there (the isle is its quiet world), the world carries the data packs
  `morningbell` and `aetherion-armor`, chunk rates 300; the Tutorial config needs none of the new keys (the
  defaults are the tested values).
- **Live since 2026-11-29 06:45 CET** (see "Live plugin builds"). A player who was in the middle of the lessons
  when the island was rebuilt comes back where they left; where the new build raised the land, they come back on
  the surface above (`IsleRules.surfaced`).
- **Open**: Helm still does not list mmo-t; fights stay private; the title audit above; German pet texts.

## Pet bodies 2.0: every pet a modelled creature (2026-11-29, PC session)

Robb asked for bodies that leave players speechless without costing the server anything. The catch flow, odds,
rarities, habitats, the rig and the gaits stay as they were; what changed is what a pet is made of.

- **Before**: a body was a handful of block displays (vanilla blocks stretched into boxes) and a player head.
  **Now**: every one of the 75 species is a set of modelled parts with its own painted texture, one item model per
  part on `minecraft:phantom_membrane` (CustomModelData 20001..21570, append-only in `codes.json`, registered in
  `AetherionItems/tools/gui_icons.json`), one atlas per species plus a shiny atlas. 712 parts in all, 2 to 24 per
  pet, fewer display entities than the old boxes.
- **Tool**: `Aethermobs/tools/petforge`. Bodies are cuboids on bones in "pet pixels" (32 per block, dragons and
  wyrms 24), painted per face with colour ramps; `kit.py` and `kit2.py` hold a template per body plan (quadruped,
  biped, hopper, bird, insect, spider, shelled, slug, mushroom, floater, orbiter, fish, squid, drake, wyrm) and the
  face, ear, patch and band helpers; the species live in `species_isle.py`, `species_quads.py`,
  `species_ground.py`, `species_air.py`, `species_water.py`, `species_dragons.py`.
  `python build.py preview <dir> [ids]` renders contact sheets without touching the repo, `python posecheck.py
  out.png` shows every body mid-stride with the same bone turns as `Gaits.java`, `python build.py write` exports
  the models and atlases into `AetherionItems/resourcepack/assets/aetherion/{models,textures}/item/pet`, the codes,
  and the catalog `Aethermobs/src/main/resources/pet-bodies.json`.
- **Plugin**: `pet/body/ForgedBodies` reads the catalog (a `pet-bodies.json` in the plugin's data folder wins over
  the jar's, for trying a body without a build); `PetBodies.create` uses it first and falls back to the old boxes
  for a species the catalog does not know. The catalog names each species' skeleton, and that drives the gait.
  Templates name the bone roles the gaits move (body, head, jaw, neck, tail, legs, arms, wings, ears, fins,
  tentacles, orbit, segments, spikes). `Rig.Part.alt` and `Rig.look("blink")` swap a part for a moment (blinking).
  Dev commands: `/pet pose <id> [rarity] [shiny]` (a still pet facing you), `/pet equip <id>`, `/pet parade
  [skeleton]`, `/pet bodies`.
- **Cost**, measured on the staging isle with one real client watching: the whole catalog walking about (75 pets,
  about 760 item displays) adds roughly 1 ms per tick, three catalogs (225 pets) about 4 ms. A player normally has
  a dozen wild pets around.
- **Also in this round**: the Catch Sphere is held as its own model (snowball CMD 3601..3605 on the item; the
  served-pack builder sets the first-person transform; stacks made before carry no model and do not stack with new
  ones), the last raw particle calls go through `Vfx`, the hint after the first catch points to the Journal, and
  the Forest and Nature Dragon no longer roll on logs and crops broken in worlds without wild pets (private and
  guild islands, the Isle Dock, the tutorial isle): a block a player set down there could be farmed by place and
  break. Core `PetAccess` grew what the isle needs (`quietWorld`, `spawnWild`, `removeWild`, `wildAlive`,
  `wildLocation`, `petCount`, `hasEquipped`, `isCatchSphere`, `isPetTreat`, `catchSphere`, `petExpTreat`).
- **The pack must match the jar**: without the pack's pet models a part shows as a phantom membrane.
- **Old sphere sprite on modded clients** (2026-11-29 evening): the served pack still carried the first pack's CIT
  rules (`citresewn/` and `optifine/cit/aetherion_items/catch_sphere_*.properties`, matched on the item name), so a
  client with CIT Resewn (Robb's modpack) drew the old flat sprite over the whole-sphere model in hand and bag.
  `build_served_pack.py` drops those eight files; the models decide alone.
- **Live on every backend since 2026-11-29 06:45 CET.**
- **Open**: rarity looks beyond the shiny atlas and the effects (a crest or the like per rarity is not modelled),
  menu icons are still heads, German pet texts.

## Neko, a hidden pet for two players (2026-12-18, branch `claude/neko-pet`, PR #486 live since round islewalk, PR #490 since round hollow, both 2026-12-18)

Robb's wish for Nicki: her black-and-white cat as a pet. Only `/neko` brings her, and only for two accounts.
- **Bond**: `pet/NekoBond` holds the two account ids as SHA-256 of `"lullvane-neko:" + uuid` (public repo). No rank,
  permission or console bypass. Guards: `PlayerPetCollection.addPet/equipPet` refuse her for anybody else (covers
  catches, loads, grants), dev `/pet spawn|pose|equip`, `giveShopPet`, `spawnDevPet` and `PetAccess.spawnWild` refuse
  the id, and `/neko` is hidden from other players' command list and answers like an unknown command.
- **Hidden**: `PetRegistry.registerHidden`: `get("neko")` works (saves load), `getAll()` leaves her out (no spawn
  table, Aetherlex, parade, shop, PetAccess catalog). No first-catch EXP or Aetherlex entry.
- **Look**: petforge `species_neko.py` (tuxedo coat, white bib/paws/muzzle/tail tip, black chin spot, yellow-green
  slit eyes, violet collar with a glowing crescent charm, three moon-green motes on the orbit role). Codes
  21571..21603 (`neko/icon` = menu icon: `export.py` now writes `<id>/icon.json` for a body with `icon` parts, the
  catalog carries `icon`, `ForgedBodies.icon(id)`, `PetHead` uses it for Neko). BodyFx element MOON.
- **Stats**: MYTHIC inside, rarity line "Neko" in her own colour (#C6DC4A, `NekoBond.LEGACY` reads hex). Core =
  percent on ALL stats everywhere (`PetDefinition.everywhereAura`, `PetStatProvider.getMultiplier`): roll 12.0-12.6,
  so about +12 % at level 1 and +24 % at level 100.
- **Skill** (`pet/skill/NekoSkill`): Pounce every 15 s at the foe her owner last hit (10 s memory, 8 blocks) or a
  foe within 5 blocks targeting them, 2 + 0.03 x level damage; Nine Lives: once per 10 min (player PDC) a lethal hit
  from a foe leaves the owner at 30 % health; never falls/void/kill, honours `NO_SET_SAVE`, Second Chance first.
- **The pack must match the jar** (new pet models + gui_icons).

## One HUD for the network (2026-11-29, PC session, branch `claude/hud-manager`)

Robb (11-29): too much stacked in the boss bars at the top; at most one thing up there (boss HP, tutorial progress
make sense), other things under the compass on the right, quick-time moments (in the tutorial the fell stacked under
the progress bar) somewhere smarter; network-wide, "brutalst polishen, höchst professionell".
- **Core is the HUD manager every plugin reports to** (`core/api`):
  - `HudTop`: at most ONE boss bar under the carrier. Plugins claim their bar with a tier instead of
    `showBossBar` / `addPlayer`: BOSS > EVENT > PROGRESS (same tier: higher weight, then newest). Bars that lose the
    top stay alive and come back; meanwhile they are **cards under the compass**. Card-only tiers: DETAIL (a boss's
    second bar: Helios' movement line, Hush's dread; first card), STATUS (island production line, a visit), HINT
    (quest hint, grove way-finder). Never show / hide a claimed bar by hand; `HudTop.hide` / `hideAll`. A Bukkit bar
    switched invisible steps aside. The carrier registers itself (`HudTop.carrier`) and stays the first bar.
  - `HudFocus`: one short-lived element **under the crosshair**: `Focus.bar(...)` (fill, notches) or
    `Focus.track(...)` (cells, window, `best` sweet spot, marker), `time(...)` strip, the label at full length under
    it. Posts live 40 ticks unless refreshed (`show(player, focus, ticks)` for meters). `show(player, owner, icon,
    BossBar, ticks)` takes a bar that keeps a rite's state.
  - `ActionBarLane`: the one line above the hotbar. Every `sendActionBar` of our plugins posts there now (380 calls);
    lines are refreshed while they live and then fade like vanilla; `show(..., priority)` for lines that must not be
    replaced by chatter.
  - `HudCanvas`: the painter hook (Items' `PlayerHud`). Without it (Items off, classic HUD) cards and focus fall back
    to boss bars, so nothing is lost.
  - `/aehud status|demo <boss|event|progress|detail|hint>...|focus <fell|catch|strike|rite>|clear [player]` (op).
- **Who claims what**: BOSS: BossEngine `BossBarHud`, Helios main bar, Samurai, Old Clanger, Borderlands rite,
  Colosseum escort. EVENT: isle events (farm, lake, grove, mine), scarecrow and bird raids, dungeon clearance (Ashes,
  Endless), the Sky Path run, the NPC editor's input bar (staff, weight 50). PROGRESS: Morningbell guide (20), dungeon
  floor (15), island tour / next goal / line problem (12-13), isle lessons (10), quest bar (0). Focus: fell (`fell`),
  cast and strike (`fishing`, priority 10), pet catch window (`pet-catch`, 20), strike rhythm, amethyst resonance
  (gone with the Amethyst Mine in the 2026-12 cleanup), ripe glint (meters, 60 s posts cleared by their owners),
  millstone and blueprint-forge rites. QuestBars leases stay only where the quest bar should vanish entirely
  (tutorial isle, islands, dungeons, Helios / Hush / World Eater).
- **Drawing** (Items, `hud/HudSlots`, `HudText`, `HudPen`): cards = a quiet plate per bar (1..3 lines, wrapped to
  even lines at up to 168 px, ellipsis only past three lines), the bar family's accent on the left, its icon, a thin
  strip in the bar colour for its progress (none for hints); at most 2 cards (the scoreboard sidebar sits below).
  Focus = frame 120 x 11 at 20 px under the screen middle, icon socket, fill / window / sweet spot / marker, time strip,
  label with an ink shadow. Text is vanilla-font text inside the carrier title (any language and symbol), coloured from
  the palette's chat row. Pack: `gen_carrier.py` (card plates, accents, the bar icons once more at ascent 0, focus
  frame and marker; shader codes `(77, 64*state+palette, y)` cards, `(78, palette, y+128)` focus; the text shader now
  looks at GUI y 1.5..100 because vanilla glyph tops sit at y 3). Same size rules as the rest of the HUD.
- **Test rig**: `aetherion-ops/hud-stage/` (a copy of the tutorial backend with its own shared folder and its own
  camera client HudCam, details there); a newcomer ticket in `shared/tutorial/<uuid>.yml` makes HudCam a tutorial
  player, left clicks arrive (`xdotool click 1`), `/aehud demo` shows every card and focus kind.
- **Live since 2026-11-29 17:09 CET** on all seven backends (main `468a1eb1`, pack `d4a9efd2`).
- **Open / next**: vanilla toasts ("New Recipes Unlocked!") still slide in over the compass on the mainland; the
  scoreboard sidebar repeats area and coins the HUD already shows and limits the cards to two.

## NPC name badges and the talk field (2026-11-30, cloud session, PR #207)

Robb's call of 11-30 (decision 3 of the plan `audit/MMO-R_WELT_UND_FUEHRUNG_PLAN.md` in the project files, then
"machs direkt für alle"): the name is a badge right over the NPC's head, and the talk field grows out of it. Quests,
Tutorial and the served pack; no config change.

- **Badge** (Quests `talk/NpcBadge`, `ui/QuestMarkerManager`): one per NPC at feet + 2.0 (`TalkChrome.BADGE_Y`),
  scale 0.7, shared by every player: a capsule in the NPC's accent (grey glyphs tinted by the text colour: the rim in
  the accent, the body a dark glass of the same hue), the emblem of what the NPC holds (`LivingNpcProfile.hand()`)
  and the name in the accent lifted towards white. Editor-placed quest NPCs (any mob) wear it 0.2 over the body.
  Capsule and label are two displays with the `quest_npc_name` key; one purge pass per refresh removes strays.
- **Quest coin**: per player, pinned to the capsule's left end: gold "!" (offer), green "?" (hand in), grey "?"
  (in progress, a bit smaller, still). Offers and hand-ins breathe (1.0 to 1.13 over a second, neighbours out of
  phase), a change bumps once, the coin tucks into the badge while the player talks with that NPC or it says an
  ambient line, and pops back after. Replaces the old floating marks and nameplate.
- **Talk field** (`talk/TalkField`, used by `talk/TalkUx` for talks and ambient lines): grows out of the capsule
  (from a slab hidden behind it, 4 ticks, the text 2 ticks later) and keeps the capsule on its bottom edge as the
  name tab. Layers: soft shadow, rim in the accent, ink body (`BUBBLE_ALPHA` 232, ambient `BARK_ALPHA` 214), a faint
  sheen under the top edge, the text. Three rows a page (`TalkUx.PAGE_ROWS`); the ▾ cue breathes while more is
  coming, a click turns the page (paged talk; unpaged, the next page comes after the read gap plus a second). A page
  turn: the text steps out, the field resizes in 3 ticks, the text comes back. At the end it folds back into the
  capsule. The bubble, its tail and `talk-ux.show-previous-line` are gone.
- **Guests** (`api/NpcBadges`): `claim(speakerId, hand)` gives a Core `TalkAccess` speaker the same badge (name and
  colour from the speaker), `release` takes it off. The Morningbell cast claims one and its FancyNpcs name is
  `<empty>` while Quests draws badges (`Tutorial isle/Cast`, soft hook: without Quests the old name stays).
  Since PR #209 every NPC wears it: `NpcBadges.claim(id, name, color, hand, feet)` takes any NPC; the skill isles'
  casts (fishing, farming, mining, Miss Canopy) and the Guilds island hand call it by reflection (`QuestBadge` in each
  plugin) and empty their own hologram, editor NPCs use it directly. The island hand keeps his status line, over the
  badge. A field without a badge of ours still brings its own capsule at feet + 2.6 (`TalkChrome.BADGE_Y_FREE`).
- **Round field, pop from the badge** (PR #209, Robb's test): rim and body are opaque, three overlapping rects each
  that step the corners round (rim radius 5, body 4, field px); no sheen line (it read as a gap under the top edge)
  and no shadow. The field pops out of the badge's middle (dot, then 0.62/0.9/1.03/1.0 over 9 ticks) and shrinks back.
- **Island choice** (Guilds, PR #210): `/island` or the journal's island tile without an island takes you to the Isle
  Dock (`StarterGates.toGates`); on the dock no picker screen opens, walking through a gate is the choice.
- **Pack**: font `aetherion:npc` from `AetherionItems/tools/gen_npc_badges.py` (capsule caps and fills of 1 to 64
  px, three coins, 67 emblems that use the vanilla item textures; code points mirrored in `NpcBadge`, append only),
  copied into the served pack by `build_served_pack.py`. A tint never has red 76..79 (the HUD shader's codes,
  `NpcBadge.safe`). Text widths come from Core `TextWidth` when present, so the field fits its text exactly.

## Onboarding fixes before the friends' playtest (2026-11-30, PC session, branch `claude/onboarding-fixes-1130`)

Robb's playtest notes of 11-30 (a friend with an older PC saw the tutorial film half loaded; on mmo-r the boat came
out of the land, the capital camera was too fast and missing chunks, Temper's hint pointed at him while you were
supposed to mine; the mount should come to you; after the horse not straight to the hook). Scope: the concrete fixes;
NPC nameplates, the smart journal and the NPC rework belong to a design thread.

- **Films wait for their ground** (Tutorial `main/FerryArrival` + `main/Preload`, `isle/Scenes`): each shot waits in
  the white until every chunk within ten of the lens (capped by the client's and the server's view distance) has
  reached the client, then 36 ticks more for the client to build it, 200 at most (`main.ferry.preload-chunks|
  -settle|-ticks`); before, only the lens's own chunk (bay) or the spawn's chunk (capital, 4 s at most). The isle's
  flight in: 99.5 % and 50 ticks, 280 at most (was 97 %, 24, 200; `isle.flight-preload-settle`). `main.ferry.debug`
  logs each wait. mmo-r's `paper-global.yml` chunk load and send rate went to 300 a second (was 100 / 75; mmo-t has
  had 300 since 11-28): on staging at 75 a second each white took about seven seconds for 317 chunks.
- **Capital camera**: a quarter turn in 210 ticks with a sine ease (start and landing at rest, peak 1.57 times the
  mean), was one and a quarter turns in 170 ticks with an ease of twice the mean (`main.ferry.spiral-turns|-ticks`).
- **The boat**: lane x 310 from z -516 (was 306 from -548: the cog's stern, 13 blocks behind her anchor, stood in
  the headland of the bay's north shore). Checked with the region files (open water for the whole hull) and on
  staging.
- **Grett** (Morningbell): at the quarry mouth where the way comes down, facing it (`isle.json` mark -20 71 -17,
  yaw -100; generator `site_quarry.py`); was 7 blocks south by the lodge behind the end of the bank, turned away.
- **The arrow in the air** (Tutorial `isle/SkyArrow`): over the step's target a yellow painted arrow (the ground
  chevrons' colour), three block displays per player, turned to the player, bobbing, larger from further away, gone
  within 4.5 blocks of a person (the talk bubble) or 3 of a spot. It replaces the glint and the flashing light
  pillar; the ground ring stays. No vanilla particles any more in `Guide`.
- **Mounts** (AetherMobs `mount/MountService`): the saddle calls the mount about three steps ahead on the same
  ground (room for a horse, dry), turned towards the rider; it grows out of a breath of mist (Core `Vfx` mist, ring
  and spark; body `presence` over 12 ticks) and waits standing (speed 0) up to 45 s or 24 blocks. Right-click it,
  or the saddle again within 8 blocks, to climb on. Stepping off, the saddle's "go home" and a mount that waited in
  vain shrink away with a puff (`leave`); quit, death, world change, teleport and a hit still take it at once. No
  room ahead: as before, under the rider. Steppe Horse speed 0.34 (was 0.30), Forest Stag 0.36.
- **Temper and the arrows** (Quests `listener/MountChain`, `listener/MineWay`, `ui/QuestHint`, `ui/QuestCompass`,
  `api/QuestProgressAccessImpl`): Temper says three lines (six iron; the Mining Pickaxe 2 through the Foreman's
  first shift; copper mining armour and a booster, "marked in your Journal"). `MountChain.horseHint` is the
  thread's current step, kept as the soft arrow by `QuestHint.followThread` (it only replaces its own arrows, side
  trails stay): Temper, the Foreman, the first shift itself (quest bar), the Recipe Book (no place), iron ore n/6,
  Temper. Ore steps point through `MineWay`: from outside at the tunnel's mouth (34.5 57 200.5), under the rock at
  the ore hall's floor (46.5 54 226.5; `road-spots.mine_mouth|ore_hall` can move them, mmo-r only); the first
  shift's quest arrow does the same while ore is missing. The radar draws the soft hint's target when no quest is
  active (`questTarget` falls back to `QuestHint.shownTarget`). The Journal gets the thread as a line ("A horse from
  Temper": the step, where, Temper's tips) and calls the Recipe Book tile with his tip during the pick and iron
  steps (`journalCall`). `debug.targets: true` (Quests config, off) logs every arrow change (`ui/TargetDebug`).
- **After the horse** (`listener/FirstSteps`, steps HORSE, LEDGER, OPEN): Temper and the horse card send you back
  to Miss Ledger; she says two lines (the island is open, ask her for a road), then her desk. The hook is no longer
  a step of the thread (Robb: upgrades should be felt); Vex still sends you to Cinder after his lesson.
- Staging rig `/root/aetherion-ops/staging/onb-20261130/` (`stage.sh film|chain|both` on the mmo-r stand-in,
  `chain30.mjs` checks every arrow and the mount, `isle_stage.sh` on the hud-stage copy of mmo-t).

## The first fifteen minutes on mmo-r (2026-11-29 evening, PC session, branch `claude/first15-capital-start`)

Robb (11-29, after playing the start): Egon said the same thing again and again, a long empty walk to Temper,
recycled lines, ore asked for without saying where. Design `aetherion-ops/docs/audit/MMO-R_ERSTE_15_MINUTEN_2026-11-29.md`;
his answers: short boat, then a spiral down onto the capital spawn; Miss Ledger receives; Orla Vane goes; no two
NPCs side by side; the rest as designed.

- **Arrival** (Tutorial `main/FerryArrival`): the cog sails in for 170 ticks, three breaths of white take the
  harbour, the same lens jumps high over the capital and turns down in one and a quarter turns (170 ticks, radius
  58, height 72; `main.ferry.boat-ticks|spiral-ticks|spiral-radius|spiral-height`) onto the Hub's capital spawn
  (`HubAccess.location("capital")`), last frame = the player's eye looking at Miss Ledger. The lens is sent again
  (`CineCam.rebind`) while the town arrives on the client. Welcome card says Lullvane · the capital.
- **Start, rejoin, respawn in the capital** (Hub `HubService.startSpawn`): new config key `start-spawn` (mmo-r:
  `capital`), used when a player has no chosen spawn; the capital is unlocked by default on mmo-r. The harbour stays
  open for everyone (the Hub forces it). Players who already chose a spawn keep it.
- **The thread** (Quests `listener/FirstSteps`, `MountChain`, `HookChain`): Miss Ledger welcomes once after the film
  (two lines) and sends you to Temper; Temper is the only smith in the forge (the Craftsman is gone, his pick check,
  `a_simple_craft` and his coins are Temper's now); the Foreman's first shift is 16 ore (was 32) and still pays 32
  iron bars for the Mining Pickaxe 2; Temper shoes and hands over the horse himself for six iron (was sixteen, no
  stable trip), the card, then the arrow to Cinder; Cinder ties the hook for six silk, one barb and six iron (was
  twelve; the recipe keeps twelve); after the hook Miss Ledger's first click says the island is open, then her desk
  as before. Every line on the way is said once (marks `fs_*` in the quest file), later only a status line. Egon
  says one harbour line once. German lines in `lang/de.yml` (`talk.first_steps`, `talk.booster_tutor.horse_*`).
- **NPCs on mmo-r** (data, `staging/first15-*/first15_patch.py`): the Craftsman removed, Orla Vane (Hub cast role
  `guide`) removed, the Quarry Broker out from under the wooden mine building to the open square at the mine mouth
  (33.5 57 167.5), Haul down the pier away from Quill (330.5 63 -379.5), Fry Gossip's home outside the fish stall
  (280.5 63 -364.5; she walks her rounds). Read-only audit tools: `npc_audit.py` (feet/head blocks, way out to open
  sky, pairs within five blocks), `spot_find.py`, `ore_count.py` (Southwood mine: 1,427 iron ore within 90 blocks of
  the Foreman).
- Staging: `staging/first15-*/first15_stage.sh` (live terrain for capital, forge, mine, harbour, Borderlands; film
  shots by the headless client; `chain15.mjs` plays the thread with classic talk).

## The first Grappling Hook from the Borderlands (2026-11-29, PC session, branch `claude/mmor-hook`)

Robb (11-29): the hook needs materials you find in the Borderlands, woven into a quest; every unlock earned in the
world.

- **Materials** (Items): `borderland_silk` (string look, `createBorderlandSilk`) and `raider_barb` (tripwire hook
  look, `createRaiderBarb`), both stack, German names in `lang/de.yml`. They drop only inside the Borderlands disk
  (`world/BorderlandsSalvage`, `MobZoneService.containsBorderlands`) for the killer, straight into the bag with an
  action-bar line: spiders and cave spiders 75 % silk (35 % a second), pillagers 30 % and vindicators 55 % a barb.
  On staging 16 spiders gave 13 silk, vindicators about every second a barb, spiders outside the disk nothing.
- **The quest** (Quests `listener/HookChain`, `ui/TieScene`): after his steel lesson Vex sends you to Cinder (ash
  scout, FLAVOR, 141.5 62 118.5 live) and pins her. Cinder names six silk, one barb and twelve plain iron; with all
  of it she takes them and ties the hook in a four-second scene only the player sees (the barb turns at hand height,
  a pale silk spiral, three knots with a tug and a click, it becomes the hook and flies over), then a card, and the
  arrow goes to the Rite Warden. Marks in the quest file: `cinder_hook_asked`, `cinder_hook_paid` (taken; leaving
  during the scene hands the hook over on the next talk), `cinder_hook` (handed over). A lost hook is not replaced.
- **Recipe** (Items `RecipeRegistry`): Grappling Hook = 1 Raider's Barb + 12 iron + 6 Borderland Silk (was string
  and spider eyes); still shown once the Borderlands are discovered.
- **No hold** (Items `GrapplingHookListener.noHold`, AetherMobs `MountService.blockedWorld`): no hook and no mount on
  Morningbell, on the dungeon floors (`aedun_*`) and in the instanced boss arenas (`helios_requiem`, `world_eater`,
  `ashen_void`). The mount check only knew `dungeon*` names before, so mounts could be called on dungeon floors.
- **Also in this round**: Quests `GraduateLanding` waits while the player is a spectator (the arrival film), so the
  Craftsman card comes after the film (staging: none during it, the card about seventeen seconds after the join);
  Tutorial `/morningbell ferry [player]` plays the arrival film for staff without touching any ticket (it ends on
  the quay).
- Staging rig: `/root/tut-stage/hook_stage.sh` + `bot/hookchain.mjs` (Cinder in the stand-in, the live Borderlands
  disk in its mob zones, `spawn-monsters` on for the run), `bot/hitdbg*.mjs` (real melee kills; a console
  `/damage ... by` does not count as the player's kill here).

## Ship arrival film (2026-11-29, PC session, branch `claude/mmor-ferry`)

Robb (11-29): you leave Morningbell on a normal boat, so you arrive on one; at least the harbour spawn with a great
camera ride that shows where you are; an own boat-arrival animation would be "chefs kiss".

- **Tutorial `main/FerryArrival`** (main role only): a graduate's first arrival plays a film of about seventeen
  seconds before the welcome card. The ship is the isle's own ferry cog: `tools/isle/export_ferry.py` records
  `site_harbour._ship` and merges full cubes into boxes (801 blocks as 198 block displays, `ferry_cog.json` in the
  jar), all riding one anchor that glides a little every tick; only the newcomer sees them. The departure film on the
  isle ends in white mist; here the mist lifts over open sea, the cog sails south through the harbour mouth (lane
  x 306, z -548 to -452, open water checked), the camera follows off her starboard quarter, rises behind her for the
  bay, the moored ships and the town, then sinks onto the quay where the player stands when it ends (the harbour
  spawn, 298.5 63 -400.5). Bells, captions in EN and DE (titles, no boss bar or action bar), chunk tickets along
  the lane.
- Leaving during the film puts the body on the quay; any failure goes straight to the welcome card. `main.ferry.*`
  (enabled, lane, timing, feet) is optional in the config; the defaults are in code, so live configs need no entry.
- Uses Core `CineCam` (camera and white mist). Checked on staging with the live harbour's two region files and the
  real headless client.
- Known: the quest hint card for the Craftsman already shows during the film; the fix (`GraduateLanding` waits while
  the player is a spectator) is parked for the next Quests round.

## Mounts and the first horse (2026-11-29, PC session, branch `claude/mmor-mounts`)

Robb (11-29): a mount system as a general prototype, bodies like the new pets but cheap; for the beta one or two
mounts; earned in the world ("go get iron, craft it with a cool animation, then get your mount"); a stable of your own
later (island or guild), flying, swimming and diving mounts later too.

- **AetherMobs `mount/`**: `MountService` calls the mount with its owner-bound saddle (right-click, or `/mount`,
  alias `/reittier`). Underneath a vanilla horse (invisible, invulnerable, tamed, never saved, tagged `PET_ENTITY` so the
  spawn guards, the Borderlands animal cull and the wildlife labels leave it alone); on top a pet body (`PetBody.mount`:
  the species' modelled body scaled to a standing height) riding an ItemDisplay anchor that rides the horse, so the
  client moves the body with the horse and the server only writes keyframes under the pet bodies' shared budget.
  `Rig.baseY` drops the body from the saddle point to the feet (measured on the second tick; 0 for every pet).
  Dismount, quit, death, world change, teleport or a hit (either way) send it away; one per rider, 40 per server; no
  mounts on Morningbell or in dungeon worlds; leftovers swept on start. Ownership: a list in the player's PDC
  (`aethermobs:mounts_owned`, travels with the character). `/aemount grant|list|call|bench` for staff.
- **Types** (`MountType`): Steppe Horse (horse body, 2.15 tall, speed 0.30, jump 0.72), Forest Stag (deer body, not
  handed out yet).
- **The way to the first horse** (Quests `listener/MountChain`, `ui/ForgeScene`): after the Mining Pickaxe 2 the
  Craftsman sends you to Temper; sixteen plain iron become horseshoes in a short forging scene at his anvil (only the
  player sees it: glowing iron, four strikes with Core `Vfx` sparks, the shoes fly over); the Farmer at Clucksworth
  keeps the stable and trades the horseshoes for the Steppe Horse (`aemount grant`), with a card; then the arrow goes
  to Vex. Marks in the quest file: `craftsman_iron_pick_gift`, `temper_horseshoes`, `stable_first_mount`. The
  horseshoes are an iron nugget with a name for now (no pack model yet).
- Checked on staging: the body in the real client (the rider sits on its back, the head shows in front), 20 bench
  bodies plus a rider add about 2 ms per tick; a test bot went from sixteen iron through the scene and the stable to
  riding; stepping off removes the horse.

## Mainland after Morningbell (2026-11-29, PC session, branch `claude/mmor-cleanup`)

Audit and target: `aetherion-ops/docs/audit/MMO-R_AUDIT_UND_ZIEL_2026-11-29.md`; a compact index of mmo-r (places,
NPCs, every quest, travel, bosses, pickaxe powers) is `MMO-R_INDEX_2026-11-29.md` next to it (both private ops docs,
also in the project files). Robb's decisions on 11-29: Morningbell is mandatory and always on; the hook is earned in
the world, plus a mount (beta: one or two, bodies like the pets, cheap for the server); a real ship arrival with a
smooth film; nothing gifted on arrival.

- **Arrival**: the ferry keeps the orientation stamp (Tutorial `isle/Director` no longer lifts it), the card names the
  Craftsman at Temper's forge, `main.spawns` is empty (default and live mmo-r config), so the Capital and the Mines open
  on the first walk-in. Quests `listener/GraduateLanding` stamps anybody who joins with the orientation filed (safety net
  for older graduates), drops retired errands that still run and points at the Craftsman.
- **Lobby** (Pit `service/TutorialGate`): newcomers are never sent to the main world any more; when the isle does not
  answer they wait in the lobby and keep the ticket. The old harbour lessons on mmo-r (Egon, Forager, Ledger's stamp
  ceremony, Vex's gear check, `HarbourOnboardingGate`, `OpeningOrbit`) are dormant now, because nobody without the
  orientation reaches mmo-r. Deleting their code is a later cleanup.
- **Retired errands** (`GraduateLanding.RETIRED`): forge_coal, first_hunt, farm_hand, gravel_ambition, sidewalk_survey.
  Their NPCs are FLAVOR with new lines (`*_flavor` dialogs, EN + DE); the quests stay registered so stored progress
  reads. Lark's `pocket_zoo` is "First Wild Catch" with a graduate intro (`lark_intro_grad`).
- **Iron chain**: iron ore needs Mining Power 24, Simple and Mining Pickaxe have 14. `first_shift` pays 32 iron ingots;
  the Foreman sends graduates to the Craftsman; the Craftsman explains the Mining Pickaxe 2 and, once shown one
  (`craftsman_iron_pick_gift`), files `a_simple_craft` if open, pays coins and points at Vex. The Craftsman stands at
  Temper's forge (live `npcs.yml` 52.5 60 116.5, moved by the round's patch while mmo-r was down).
- **Grappling Hook**: 12 iron + 3 spider eyes + 16 string (spiders only spawn in combat zones); the recipe unlocks with
  the Borderlands camp (`HubSpawnUnlockRequirement("borderlands")`). Vex says so after his first lesson.
- **Next in the same plan**: the mount (horseshoes forged at Temper's anvil with a short scene, a stable, a whistle, a
  Rig body on an invisible horse, a load test with 5 to 10 riders), then the ship arrival film.

## Console player wipe (2026-12-02 evening, live)

Robb (12-02): "wenn ich sage wipe, dann wipe" - he and his friends replay Morningbell until it is solid, and Claude
must be able to wipe one player on his word without the menu.
- `devmenu wipe <name|uuid>` (console and rcon only; in-game `/adev` is unchanged) runs the same
  `PlayerWipeService.wipe` as the DEV menu's Full Player Wipe. A name must be online on or known to that server
  (`getOfflinePlayerIfCached`), else give the UUID. No backup, no confirm. Ranks stay.
- Run it on all six mmo backends, mmo-t first (`deploy/playerwipe/wipe.sh <name|uuid>` on branch
  `claude/console-player-wipe-deploy`): each backend empties what it holds of the player in RAM (the multi-player
  YAMLs such as coins.yml), which closes the gap named under "Limit" below; the first run already deletes every
  file named after the player. Never while another deploy restarts backends: one that is down keeps the rows.
- Live since 2026-12-02 19:54 CET (PR #236, main `d2c6fdbc`, Items `3edb226b` on the six mmo backends; the MMO-R
  first-minutes deploy at 20:24 CET carries it on in Items `12e307ab`). Robb (A3therion) wiped with it at 20:41 CET.
- Not cleared for a player who is offline: the Eldervale, Angler and Mine isle profiles (multi-player YAMLs that
  only reset through the online path) and the hub's Pit games.

## DEV wipe resets Morningbell (2026-11-29 evening, cloud session, Items only)

Robb (11-29): wiped himself to test the tutorial again, but the lobby still sent him to the main world. Why: the
old wipe cleared this server's stores, then the kick ran the quit hooks, which wrote the character snapshot, the
ledger and the quest file once more; the Morningbell ticket was never touched. The lobby (Pit `TutorialGate`) reads
exactly those: ticket in progress, or ledger / main-world quest file present = has a character.
- `PlayerWipeService` (DEV menu, Danger, Full Player Wipe): this server's stores live as before plus market
  listings and returns (`MarketService.wipePlayer`), NPC memory, beta milestones, isle profiles (farm, fish, mine,
  forage) and the private island where Guilds holds it; then kick; then, before the kick, 2 ticks and 1 s after it,
  every file named `<uuid>…` in the shared folder (`transfer` with ledger, guest passes and archives, `progress`,
  `tutorial`, `lang`, `badges`) and in the per-player folders of every backend under `crafty/servers` that runs
  Core (vanilla playerdata/stats/advancements, Items storage/loadouts, Quests players/data, pets, Hub players and
  origin-players, Beta players, Core carry, Dungeons transfer-snapshots, Essentials userdata). The 1 s pass leaves
  `tutorial` alone so the lobby's fresh ticket stays. Ranks never (player-ranks.yml, LuckPerms, TAB).
- Danger page: slot 15 is **Restart MY Morningbell** (`tutorial:reset`, confirm screen): the same wipe on yourself;
  join again, Play, the first bell. **Reset MY Quests** moved to slot 16 (no more harbour text).
- Limit: rows other running backends keep in RAM inside shared multi-player files (coins.yml and the like on a
  server the player is not on) stay until that server's next wipe; a new character arriving there overwrites what
  it carries. Hub games (Pit players/parkour/brawl files) stay too.

## Tutorial feedback and the hub in German (2026-11-29 evening, PC session)

Robb played Morningbell and the hub in German and sent a list; all of it in one round (branch
`claude/tutorial-polish-1129`).

- **The call ring** (Core `ChromePage`/`JournalPage`, art `AetherionItems/tools/gen_journal_art.py` `call_ring`, kit
  glyphs `0xE4C0 + row`, 28x28, drawn after the marks): a white-hot ring with a violet glow and four sparks round the
  one slot a lesson wants clicked, from the pack, next to the glint. `ChromePage.call(item)` marks an item (PDC
  `aetherion:call` + glint); `ChromePage.open` and `JournalPage.open` draw the ring under every marked item;
  `JournalPage.Leaf.call(slot)` and `ManagerChrome.title(page, captions, label, picked, called)` for pages whose title
  is made before the items. Used by: the Journal (the glowing line of any lesson, Today and its chapter), the Skills
  page (every open talent not in a slot while a lesson wants one and a slot is free; the page reopens when that
  changes), the pet collection (every pet while a lesson wants one sent out and none is out) and the pet's Equip
  button.
- **A lesson names its Journal tile**: `QuestProgressAccess.journalCall(player)` (default null) returns tile + tip;
  the Journal asks it before its own harbour guides. The isle answers it for Hilde (`SKILLS`) and Wren (`PETS`) in
  the player's language (before, the isle's pet step showed the harbour's "Lark wants your catch equipped").
- **Tutorial (AetherionTutorial)**: every teacher hands things over with the main world's scene (Quests
  `StarterKitCeremony.handOver(player, from, items, line)`: out of the hands, laid out, into the bag); after the
  pet lesson Wren gives 15 Catch Spheres (`isle.sphere-gift`, once per run, not on a free visit); on the isle a sphere
  that catches nothing rolls back (AetherMobs `ForgivingWorlds`, asked for through `PetAccess.returnMisses(world)`;
  spheres that never run out are not returned); the booster line says which pieces it fits and that the player picks;
  the pet waits outside every camera film (AetherMobs `ActivePetManager.hide`: teleports no longer call it back
  during the film); Hilde points at the glowing talents.
- **Spheres keep their model**: AetherMobs `SphereModelFix` gives every Catch Sphere its own model number (3601..3605)
  when crafted, picked up, taken in hand and at join (crafted spheres showed the old look).
- **Hub**: the duck squeaks with Robb's own rubber duck (`AetherionItems/tools/sounds_src/rubber_duck.mp3`, cut and
  levelled by `gen_hub_sounds.py duck` into `sounds/hub/squeeze*.ogg`; the events `hub.quack`/`hub.quack2` stay, so
  no code change); the scrolls keep their text inside the parchment's inked border (`HubScrolls.BORDER`, it scales
  with the paper; German lines ran over it) and the long lines are shorter in both languages; the gate's crossing
  line and the transfer error in German; DeluxeHub's join/quit lines without words (live config).
- **German leftovers fixed on the way**: the unlock toast ("Freigeschaltet"), the Journal's tile texts (translated as
  whole sentences before they are wrapped: `JournalMenu.GERMAN_PAGE`), Core's "the way is closed" lines.
- **Language picker**: English flag left, German right (Core `LanguagePicker`, Quests `LangMenu`).
- Checked on the staging copies (aetherion-ops `tut-stage`, hub5): ring in the Journal, on Skills (gone after the
  first talent), on the pet and Equip; 16 spheres, one thrown at nothing, 16 again; a sphere without model number got
  3601 when taken in hand; during the departure film 2 displays near the player instead of 10 (the pet), after it 10
  again; scrolls inside the border in German; picker with the English flag left.

## Three hub fixes (2026-11-29 afternoon, PC session, `main` `64c351bd`, live 14:35-14:38 CET)

- **One language for the whole network, asked once on the hub**: Core `network/NetworkLang` keeps the choice in
  `<shared>/lang/<uuid>.txt` (`de`/`en`), `LanguagePicker` asks a player without a file on the hub (a chest page with
  two flags; HubRulesListener lets its holder through), every backend reads it (Quests `PlayerLang` takes the
  network's choice, Beta `langOf`, Pit `HubHolograms.german`); the wipe clears the folder.
- **Sky events clear of the island**: Pit `HubEvents` lifts the ship's and the dragon's paths over whatever stands
  in the way (`clearOfBuildings`, a flat grid of the highest blocks, cached per path, warmed after the first join;
  5 ms for all four paths); the dragon flew through the big arch before.
- **The Lullvane gate is always awake**: `HubGate` keeps its rune circle lit and turning at every distance (it was
  shifted and dark until a player came within ten blocks) and chimes once when one comes near.
- **The ring measured again (16:18)**: a client measures a text display's line once and keeps that width until the
  text changes. Whoever saw the gate before the server pack had loaded (the proxy sends it after the join) measured
  the ring glyph without its font, so the ring hung half a ring to the right; the old sleep/wake recolour hid this by
  making clients measure again. `HubGate.tick` now swaps two shades no eye can tell apart every two seconds
  (`RING_TWIN`). The same holds for any long-lived text display drawn with a pack font: change its text now and
  then, or it keeps a pre-pack width. Reproduced on the hub copy: `aetherion-ops tools/hub-test-rig/hub5`, camera
  joins with `resourcePacks:["vanilla"]`, looks at the gate, then selects the pack in the client's menu.

## Robb's night list (2026-11-29, PC session, `main` `a2c77197`)

Everything Robb listed in his messages of the night before (summary in the project files:
`audit/NEXT_POLISH_ROBB_2026-11-29_NIGHT.md`) and two add-ons of the same morning (more wild pets on the tutorial
isle, the isle wired into the network like every backend). Live on every backend since the same day (see "Live
plugin builds").

- **Chat, rank once**: on the mmo backends a chat line showed rank and name twice (the format put the name tag in
  front of a display name that already carried it). `ChatFormatListener` writes the name tag once. Items also
  writes each player's badge prefix to `<shared>/badges/<uuid>.txt` (`rank/BadgeShare`); on the hub, Pit serves it
  to PlaceholderAPI as `%aetherion_chat_prefix%`, `%aetherion_tab_prefix%`, `%aetherion_nametag_prefix%`
  (`placeholder/HubBadges`), so the hub chat shows the same badges instead of a raw placeholder.
- **Titles that fit a big GUI scale**: about forty titles and subtitles (Dungeons, Farming, Fishing, Guilds, Mining,
  Pit, AetherMobs, BossEngine with its German boss titles, SamuraiBoss, Quests `de.yml`, OrientationWatch and
  SkillRoads no longer bold, the Hub's German starter-hint subtitle) were cut to fit: a title is drawn 4x, a subtitle
  2x on a virtual screen about 427 px wide. `python AetherionItems/tools/title_audit.py .` measures every title and
  subtitle literal with the vanilla glyph widths and lists the ones too wide (0 after this round). Live YAMLs keep
  their own texts: mmo-r's starter hint has no German subtitle of its own and takes the jar's.
- **Islands (Guilds)**:
  - Orders: the phase contracts end at stage 3; from then on the board never runs dry (two regular orders, each back
    a minute after it ships, the daily, the guild order), and big orders pay a prize from the broker on top of coins
    and Dock Marks (rarity ladder, the Legendary one is the Gilded airship paint).
  - Land: every parcel can be bought at any stage (`Stages.landOpen`), each one dearer
    (`LandService.priceFor`: base x (n+1) x (1 + n/4), rounded to 250). A purchase raises the ground with a ring of
    light and fireworks (`LandService.celebrate`).
  - Airship: a modelled ship (envelope in the island's paint, gondola, turning propeller; `IsleModels`) sweeps in
    over the Dock, lowers a rope, lifts the crates and leaves with a small firework in its paint (a second burst for
    a rare prize). About twelve seconds.
  - Dock Marks shop: modelled decorations (lamp post, stone and paper lantern, bench, telescope, bell post, anchor,
    crates, net barrel, bollard, planter, ship's wheel, flag, buoy, globe, golden anchor, airship model) with a
    preview in front of the player; set down on the island, used (they move, ring, light up), picked up with sneak
    (`IslandDecor`), and real fireworks to buy. Models: `AetherionItems/tools/gen_isle_props.py` writes
    `assets/aetherion/{models,textures}/item/isle` (armadillo scute, CMD 8301..8341, in `gui_icons.json`).
  - Staff test rig: `/island admin puppet <player> stage|marks|land|ship|decor|preview|useprop|build` (build puts a
    building where the puppet stands, free, for a test island without the tour).
- **Hub (Pit)**: Wendell, an ironic old man on the spawn bench (FancyNpcs, sitting; own painted skin from
  `AetherionPit/tools/skins/paint_greeter.py`, the signature FancyNpcs made ships as `greeter-skin.yml`), greets
  whoever looks his way in a speech bubble (the HubPanel look, only that player sees it); right-click for the next
  line, quips after the last. The sky ship sails bigger and higher (from the spawn about 23 to 29 degrees over the
  horizon, clear of the cherry trees; lower it hid behind them) and the dragon passes right over the spawn; mspt on
  the staging copy unchanged (about 1.5 ms before, during and after). Same afternoon (Robb: "polish them too"), new
  models from `AetherionItems/tools/gen_hub_props.py` (round 6): the ship's hull is built from two-pixel slices
  (`_hull`, `hull_slice`: uv from the model coordinates so the planks run on), dark cherry planks, gold rails, strake
  and keel, lit windows, a stern cabin, a swan figurehead, crystals and lanterns under the keel, three sails and a
  jib, feathered wings (`ship_fin_r`, CMD 8137, is the left wing mirrored: the plugin turns the right wing round, so
  an asymmetric wing needs its own model); a wake of at most ten cloud puffs behind the stern. The dragon: round
  segments, a swept flame fin, belly plates, clawed legs, open jaw, horns, whiskers, mane, fanned tail (`fin_box`
  maps the whole fin texture on every face so each fin shows its gradient), and `dragon_pearl` (CMD 8136) a few
  blocks ahead of its nose. `aetherion-ops` `tools/hub-test-rig/hub5/showcase.sh` puts the models down still in
  front of the spawn for close shots. A new quack
  (synthesized by `AetherionItems/tools/gen_hub_sounds.py`, nobody has heard it on real speakers yet).
- **Morningbell (Core + Tutorial)**: mmo-t's live Core config routes commands like every other backend
  (`network.routed-commands.everywhere` and `network.islands.route-commands` were `false` there, now `true`, the
  code default); `NetworkRouter.hold` keeps a newcomer who is in the middle of the lessons on the isle (visitors
  leave as anywhere). Twice the wild pets (`isle.wild-pets-per-spot: 2`), back 20 s after a catch.
- **Checked on the staging copies** (aetherion-ops `isle-stage/night_isle.sh extras`,
  `tools/hub-test-rig/hub5/night_hub.sh` and `aim_events.sh ship|dragon`, the latter aims the camera from the spawn at
  the event): a fresh island with a free Dock at stage 3 shipped a daily and two regular orders (prizes 1, 2, 3),
  bought a parcel (2.5k, the next one 6.3k), set down fourteen decorations, used four, showed the preview; chat
  showed the level pill and the name once.
- **Checked live** after the swap with the test player (`probe3.mjs live QaTut01 --fresh`, probe2 plus two travel
  checks), 30 checks, no failure: a newcomer who types `/spawn` in the middle of the lessons stays on the isle and
  the lesson stays where it was; a free visitor leaves the isle with `/spawn` for the main world with the character
  and the pets unchanged; the whole newcomer way, the veteran's "play", the replay and the free visit as before.
  The hub logs "Greeter: Wendell sits at 16 65 -4" and the badge placeholder; the proxy sent the new pack at once.

## Stacked entities: crypt hologram, farm isle, trolls, fishing (2026-11-22, cloud session)

mmo-d lagged (MSPT spikes to 1.4 s with nobody online): `CryptHologramService` (Items) re-spawned its saved
text display every 10 s whenever the spot's chunk was unloaded, so 293k displays sat in one chunk of `world`
(311 MB, saved every 10 s). The crypt holo belongs on mmo-r only (Borderlands, behind the altar); the yml had been
copied to every backend. Cleaned live on 11-22 (backup `crypt-holo-cleanup-20261122-152432` in the ops backups).
Rule for every keep-alive loop: never spawn into a chunk whose entities are not loaded (`ZoneMarkers.ready`), and
prefer non-persistent displays that are put up on chunk load. Fixed in the same PR:
- Crypt holo: non-persistent, spawned only while its chunk is loaded, saved leftovers removed on `EntitiesLoadEvent`.
- `FarmIslandAmbience` (Farming): tops up animals and pets only while players are there and the area is loaded
  (same pattern as the ~283k mobs on mmo-d in October).
- Ore trolls (Items) and fishing encounter mobs (Fishing): untracked ones coming back with a chunk are removed.
Known, left as is: Dungeon Keeper / Guide villager fallback can add one villager per restart if FancyNpcs is not ready.

## Sky-isle hub world (2026-11-26, PC session)

The hub world is a new map since 2026-11-26 (old world kept on the server as `world-pre-skyisle-<ts>` next to
`world`). Floating cherry-blossom island in the void, golden hour (time 11500, no daylight cycle), plaza with a
reflecting pool and four colonnades, the big Aetherion star gate on the west terrace, smaller gates for Discord
(north), Modpack (south), Pit-Shop (north-east) and The Pit (east). The Pit is its own island further east
(x 125..180) with a return gate; the safe box and WorldGuard `hub_safe` cover the main island only.

- Gate surfaces are end gateway blocks; vanilla portal events are cancelled in the hub world. Walking in runs the
  old NPC action (AetherionPit `portals.*` boxes). `npcs-enabled: false` keeps the FancyNpcs stations off.
- Falling into the void or onto a cloud throws players back to spawn (or the Pit entrance) with a joke title.
- The giant rubber duck in the lagoon squeaks on click or when stood on; the count lives in
  `plugins/AetherionPit/fun.yml`.
- AetherionHub on the hub: `join-at-selected-spawn` and `respawn-at-selected-spawn` off, island pads off.
- Generator, preview renderer and config patch: `AetherionPit/tools/skyisle/` (README there).

### Round 2 (same night, 02:46 CET, after Robb's feedback)

The hub world is now a smaller elven island built around three free-to-use SkyblockSquad builds (Elven Shrine,
Elven Tower, Elven House, Planet Minecraft, "free to use anywhere"). Only two portals, both normal size:
Aetherion at the end of the shrine bridge under the big tree, The Pit at the east edge. Discord = the bell on the
plaza, Modpack = the spell book at the tower, Pit-Shop = workshop blocks inside the elven house (AetherionPit
`props.*`). Animated floaters (crystals, sword, book, lanterns) via AetherionPit `floaters`. Round-1 world kept as
`world-skyisle-r1-<ts>`; `rollback.sh` in `staging/hub-round2-<ts>`. Generator: `tools/skyisle/gen_hub2.py`.

### Round 3: polish pass (2026-11-26 16:29 CET)

Same island and builds, redone after a newcomer walkthrough with a real client on a local hub copy. Text boxes are
now parchment scrolls that unroll (custom models, `HubScrolls`), slim lamp posts replace the lanterns on walls,
moon gate for Aetherion, pointed Pit gate with soul-fire braziers, bell arch (Discord), spell book (Modpack), signpost,
rowing boat, the Sky Path jump and run around the tower (timer, checkpoints, best times in `parkour.yml`), seven hidden
ducklings (`ducklings.yml`), vanilla cherry/azalea trees, a cleaner Pit arena. Pack: hub props on `disc_fragment_5`
CMD 8101-8109. Round-2 world kept as `world-skyisle-r2-20261126-1628`; backups and `rollback.sh` in
`backups|staging/hub-polish-20261126-1628`. Generator: `tools/skyisle/gen_hub3.py` + `patch_hub3.py` (README there).
Hub players are in survival: DeluxeHub's join action `[GAMEMODE] survival` wins over the WorldGuard `game-mode: adventure`
flag (checked with a bot). All hub props were tested in survival; in adventure the client sends no left clicks on blocks,
so test them again before switching. The "You have changed gamemode" lines in test screenshots come from DeluxeHub's
`/gamemode` (camera moves by RCON), not from joining.


### Round 4: final run (2026-11-27 00:20 CET)

The Pit is gone: **Sky Brawl** (`AetherionPit/.../brawl/`) is a knockback arena on a storm platform east of the island
(storm gate at x=43, lobby ledge with the way home, the disc at 152/0, four stepping stones, clouds below). Stepping off
the ledge gives a gust rod and three wind charges that refill; nobody takes damage, a push over the edge scores a
knock-off (+5 shards, streaks), a storm orb in the middle charges the next hit. Stats and cosmetics in
`plugins/AetherionPit/brawl.yml`; the outfitter (elven house barrels, `/pit shop`) sells six knock-off effects. Pit
combat, shop, HP bar and XP bar classes were removed (`players.yml` and the placeholders stay). Discord is a blurple
owl on a perch (`HubOwl`: head follows players, blinks, flies a letter over), the modpack a chest whose lid opens
(`HubChest`). Scrolls hang centred at eye height on light parchment; the Sky Path time is a YELLOW boss bar; benches
seat players (`HubSeats`). **Item displays draw custom models turned 180 degrees**: every custom model uses
`HubModels.flip()` as right rotation (this fixed the round-3 lamps whose lanterns floated beside the arms). World from
`tools/skyisle/gen_hub4.py` (sun 12550, sparse meadow patches), config `patch_hub4.py`. Round-3 world kept as
`world-skyisle-r3-20261127-0019`; backups and `rollback.sh` in `backups|staging/hub-final-20261127-0019`.

### Round 5: the last ten percent (2026-11-28, PC session)

Robb's hub list of 2026-11-28 and a critical pass over a test copy. The world was edited, not rebuilt
(`tools/skyisle/gen_hub5.py` reads the live world and writes the difference as a sparse template; README there).

- **Sky Brawl is gone** (island, storm gate, `brawl/` package; `brawl.yml` is no longer read). Robb's bar was "real
  fun or it goes", and alone there is nothing to do in it.
- **The Sky Path is the hub's game** and left the tower for its own place in the east: gold plate under a blossom
  arch at 48/65/0, stepping stones, a wind gust to a rest rock, star stones, four clouds that throw from one to the
  next, a landing deck, the wind bell on the north-east islet. Ringing it ends the run (without a run it just calls
  the cloud) and a cloud carries the player home to the plaza. Feathers for a run: 10 the first time, 6 for a
  record, 3 otherwise. Wind and clouds are boxes with a landing spot (`to`) and a flight time (`ticks`);
  `HubParkour.throwPlayer` throws in steps (straight up, the aimed push, two more aims), timed by the clock so that
  a hanging server does not throw anybody into the void. `tools/skyisle/skypath.py` flies every throw the way a
  client does, and `gen_hub5.py` refuses a world in which one misses.
- **The outfitter has no chest menu**: six trails stand on the counter as wares (`HubStall`), looking at one opens a
  panel in the talk-bubble look (`HubPanel`), a click buys, puts on or takes off. Feathers and trails live in
  `plugins/AetherionPit/trails.yml` (`HubTrails`); the Sky Path and the ducklings pay feathers. No chest inventory
  opens for players on the hub at all (`HubRulesListener` cancels them, the DeluxeHub and DeluxeMenus example menus
  included).
- **Scrolls**: three (welcome, Aetherion, duck) and the Sky Path board, hung in a stand, standing still, readable
  from both sides; Discord, modpack and outfitter have small plaques. **Benches** are props that seat two (13).
  Sitting turns the player the way the bench looks; a teleport while sitting or riding the cloud goes through.
- **No vanilla particles from the plugin**: `hub/fx/HubVfx` draws the glyphs of the pack font `aetherion:vfx` as
  text displays and registers as Core's `Vfx` renderer on the hub (Items is not there). The duck quacks
  (`aetherion:hub.quack`, synthesized by `gen_hub_sounds.py`).
- **The moon gate** carries its name, a band of light and nine circling runes (`HubGate`).
- **Sky events** (`HubEvents`, `/pit event <ship|dragon|lanterns|stars|stop>`): a sky ship, a dragon, paper
  lanterns, shooting stars. One about 18 s after somebody arrives in a quiet hub, then every 150 s (config `events`).
- **Places on the lawns**: sunset balcony with a telescope (west), rune circle (north-west), dry garden with bamboo
  (north), lantern grove (north-east), the big cherry with blankets (south), round garden (south-west), meadow
  patches and paths between them; butterflies and fireflies (`HubAmbient`).
- A left click on a prop's click box no longer prints WorldGuard's "you can't hit that here" (the damage question
  for Interaction entities is answered in `HubRulesListener`).
- Live since 2026-11-28 20:51 CET (see "Live plugin builds"). Rebuilding or undoing it: `tools/skyisle/README.md`,
  `staging/hub-110-20261128-2050/rollback.sh`. The test rig (copy of the live hub, headless real client, bot tests
  `test5.js`, `voidtest.js`, `ridetest.js`) is in `aetherion-ops/tools/hub-test-rig/hub5/`.
- Tested on a copy of the live hub: a bot plays 41 checks (props, bench, stall, duck, the whole Sky Path, void, the
  gate to the tutorial), a real client took the screenshots. The Sky Path was also played hands off, holding W,
  steering the wrong way, jumping in, right after a restart and with the server slowed to 12 ticks a second. The new
  sounds were measured, not heard.

## Content state (verified against live 2026-10-19)

Live and committed: onboarding v2 (Acts I–VII incl. skill-isle lessons), exile crossing,
explore-chest scatter, pet bodies, Saitama main island (parts 1–3 + harbour), Codex/Skills
overhaul, GIGA texture pack, German overlay, player HUD + boss bars, HUD frame + radar on the boss-bar carrier
(10-21, radar quest marker shows above/below), Manager GUI icons (redrawn 10-21) and invisible fillers,
combat system (guard, cadence, mobility, stamina HUD), SamuraiBoss.

Known gaps:
- AetherMobs: the status check of 11-02 found every backend on the `main` build (the 10-04 build on mmo-c/mmo-i is gone).
- 18 newer Quests lines lack German (`validate_de_overlay.py`: `ui.roads.*`,
  `dialogs.amethyst_mines_guide_intro`; that dialog is gone with the Amethyst Mine, 2026-12 cleanup).
- Veins reset fixed 10-20 (PR #71): the schematic is pasted in place on FAWE's async queue (~1 s, no
  main-thread stall). mmo-c has `veins.daily-reset: false` (dead config since The Veins went in the 2026-12
  cleanup). The Eldervale and Forage isle pastes moved to the same queue (PR #73, Mining `d55c57f6` / Foraging
  `8d58797b` on mmo-r and mmo-c). Exile, Hub, Pit and Guilds already paste async; Dungeons endless stays synchronous
  until mmo-d has FAWE.
- ServerWaypoint 2.8.4 on mmo-r fails to enable (its data file has the wrong format); third-party.
- ~~`AetherionItems` test sources do not compile~~ Fixed in the 2026-12 cleanup: all 117 Items tests compile and run in CI
  (only `rank/**` stays excluded: `CelestialDyeTest` tests a rank change that never shipped).
  `CelestialDyeTest` asserts an unshipped rank change (Monkey/Citrus/Beta/MVP++ no longer LuckPerms
  parents, which would drop Monkey's content kit); see closed PR #74. Needs a product decision.
- Quests on `main` drops two unused `de.yml` keys (PR #72); live Quests still carries them until the
  next Quests deploy. No behaviour difference.

## Uncommitted work in other worktrees

| What | Worktree |
|---|---|
| Pet bodies WIP | `aethermobs-pokemon-pets-bdadef` (40 dirty) |
| Dialog voice | `dialog-voice-german-localization-651358` (13 dirty) |
| Website | `aetherion-website` (49 dirty) |

29 worktrees exist, 14 with uncommitted files. All branches were mirrored to
`origin/backup/2026-10-02/*` on 10-02.

## Website (lullvane.com; rebuilt 2026-12-01 with real screenshots, cloud session)

`website/` is lullvane.com, EN and DE. Start with `website/README.md`.
Robb (12-01): the 3D take looked artificial ("nicht echt gerendert"), scrolling was too fast and too busy; he wants a calm
small site about the server plus the wiki, and a friend missed the older feeling of exploring something. So:
- **No more 3D.** `src/world/`, `public/world3d/`, `public/posters/` and the bake scripts in `forge/` are gone (they stay in
  git history before this change; `island.wasm` was never in git). Normal native scrolling; the only motion is a short
  fade as a section comes into view (`.reveal`, off with reduced motion). Inner pages sit on one still night sky
  (`public/ui/stars.png`).
- **Home = the way a new player goes**, six stops (`components/home/Journey.jsx`): lobby, Morningbell, Anker Harbour and
  the Capital, skill isles, pets, your own island. Each stop is a postcard with a real screenshot that opens a small
  gallery (arrow keys, swipe, Escape). Pets show three Aetherlex tooltips instead of a photo; your own island shows the
  three starter islands (Grove Camp, Quarry Outpost, Tide Dock) rendered from `AetherionGuilds` templates. Then
  "Further on" (dungeons, Exile) and the join steps over the lobby's moon gate at dusk.
- **Screenshots** (`src/shots.js`, `public/shots/`): 26 real client shots (vanilla 1.21.1, served pack, HUD off, no
  shaders) from private offline copies of hub, mmo-t and mmo-r on the box, taken 2026-12-01. The script and spot list are
  private (`aetherion-ops/site-shots/`). Raw JPGs of that run: branch `claude/site-shots-20261201` (not for main). Four
  mmo-r spots were inside the cloud layer (y 208) and need a lower camera if wanted: capital_a, fields_a, southwood,
  summit. `forge/shots.py` makes the served widths.
- **Wiki** brought up to date: FAQ (lobby, Morningbell, Journal Today page, `/language`), Skills (Morningbell, Journal,
  Ansel's booster), World page now lobby → Morningbell (all nine teachers in order) → Anker Harbour and the Capital
  (Miss Ledger, Temper, Cinder) → skill isles → Amethyst Mines → your own island → Throne of Ashes, with pictures.
Deploy: build from a clean `main` with the deploy clone's `website/.env.production.local`, copy `dist/` over the web root
(launcher kept); old `world3d/` and `posters/` folders can go from the web root. Still open:
- Impressum and Datenschutz: put aside by Robb on 11-19; a German site with accounts usually needs them.
- A live map (BlueMap or similar) was Robb's optional idea; it needs a plugin on a live server, so later.
- Real pet screenshots for the pets stop, and the four cloud-layer spots.

## Morningbell look: library builds (2026-11-30, cloud session)

Robb's rule for the isle: its landmarks are professional builds (Planet Minecraft, free licences), not shapes the
generator makes; own designs only where no build fits (Bell Steps, stone and timber bridges, the Overlook). Plan in
the project files (`TUTORIAL_INSEL_POLISH.md`). Tutorial logic and texts stay as they were (one agreed exception: Oda
points to the bell tower instead of the red tower).
- Builds: TheHyperboloid's church on the summit (great bell added), Meowbeard's lighthouse at the harbour mouth,
  MrBirdy's windmill by Hob's field, Itzz_Aspect's crane at the quarry, Dannypan's tents and log wagon at Burr's
  camp, DieKalteHand's cog "Frieda" as the ferry (red bell on her sail), also in the arrival film on the mainland
  (`ferry_cog.json`, written by `tools/isle/export_ferry.py`). Credits, licences and checksums:
  `AetherionTutorial/tools/isle/BUILDS.md`; one recipe per build in `library.py`.
- The downloads are not in the repo: Robb's PC `Desktop\Aetherion-Handoff\morningbell-builds`. Generate with
  `python isle.py <out> --builds <that folder>`; without it the run stops.
- Ground (PR after #216): the escarpment wanders east of the falls and below the church (rock noses and bays,
  `layout.SCARP_NOSES`), cliff crowns are grass on rock with vines, fallen rock at the feet; the west slope rolls,
  with copses, stones and flower drifts; six rock islets at sea (`layout.ISLETS`); the quarry's benches wander,
  with spoil heaps, a timber scaffold and a cart track; the bakery and cloth stalls on the village square.
- Live since 2026-12-01 01:07 CET (PR #217, `main` `fc1ba93`): the mmo-t world (region + `decor.json` +
  `isle.json`) and the Tutorial jar (new `ferry_cog.json`) on mmo-t and mmo-r; no Core or pack change after the
  first part. Hashes and backup in the live entry above.
- Not done: bunting, a clothesline and minecarts in the village and quarry. Plain blocks do not look right for them;
  they would need new prop models.

## Morningbell round 3: calmer lessons, a real drill, the isle's own lamps and secrets (2026-12-01, PC session)

Robb's list after the look rounds (thread "Polish the Morningbell tutorial island"), plus what a tester's visit on
11-30 showed (Zinogre: cards vanish while mining, talk pages clicked away unread, iron mined on the isle and the
mainland's horse three minutes after landing). Branch `claude/morningbell-round3`.
- Quests (network-wide jar): a staying big card (`hud-cards.big-stay`, only mmo-t uses it) closes only on a calm
  click or sneak, never on a held or repeated swing (`big-stay-calm-ticks` 20), and not before it was up for two
  seconds (`big-stay-read-ticks` 40). Paged talk: a page ends at a sentence end where one fits (no stray "up." page;
  `TalkUx.cutPage`), and a page that has just typed out cannot be clicked away in its first moment
  (`paged-talk.min-read-ticks` 12 + its length / 5, at most 34 ticks).
- Items (network-wide jar): `CombatSystem.drillGolem(player, at, mode)` / `drillMode`: the training golem can stand on
  a given spot and do one thing only (`idle`, `jab`, `slam`); a dash is reported to a running drill
  (`COMBAT_DASH`). Without a mode everything is as before.
- Tutorial: every teacher says one thought per page (EN + DE). Steps: `CRAFT_BOOSTER` (the first booster is pressed
  at Ansel's bench from nine oak logs: Burr's bundle tops the logs up to nine; Ansel's twelve-kinds page is now a
  shelf to look at), `OPEN_LEX` (Wren shows the Aetherlex; the house rules see its page open), Hilde's drill in four
  steps in the middle of the ring: three full swings at a golem that stands still, two parries (only jabs), two
  rolls (only slams), a dash, with stamina explained and the move under the crosshair (HudFocus). Old Clanger: the
  move to make (and NOW when the mark turns white, "hit him" while he is open) under the crosshair the whole fight,
  no jump in the claw's third, the player's own key bindings in every prompt (`Txt.keys`, tokens `{swap}`
  `{sneak}` `{jump}` `{sprint}`). The pet sits fights out (ring and Flat). Ore other than stone and coal stayed in
  the wall for lesson players (`IsleRules.onLessonOre`; gone in round 5: no artificial limits, the pickaxe's tier
  decides). One log line per finished step: `[Morningbell] <name>: <STEP> <seconds> s, next <STEP>`.
- World (`tools/isle`): lamps are block posts (stone foot, spruce post and arm, a real hanging lantern;
  `decor.lamp`), no longer the small Harbour Lamp prop (`decor.json` keeps 16 props: stalls, benches, telescope).
  Wren and her fold moved to the Tower Meadow under the Old Watch (`site_fold.py`, 66 blocks from Hob; the trail
  goes Hob, back through the village, up to the fold, on to Hilde; the farm's paddock keeps two cows). The quarry
  track runs from the coal face to a tip with a coal stage, and a real cart rolls it there and back, loaded one way
  (`QuarryCart`, marks `cart_a` / `cart_b`). Six hidden chests (`site_secrets.py`: a cave beside the waterfall, the
  top of the Old Watch, the wreck's lee, the castaway islet, the quarry's west bench, a ring of stones in the north
  wood): marks `secret_*`, the plugin seeds an exploration chest on each (Quests `ExploreChestService.seed`), counts
  the finds ("2 of 6", tutorial file flags `secret:<name>`) and pays 150 coins for all six.
- Tests (staging `/root/tut-stage`, scripts in `aetherion-ops/tut-stage/round3/`): `round3.js` plays booster,
  anvil, Aetherlex, the four drills and Old Clanger with real inputs (all green: drills 78 s / 15 s / 18 s / 3 s for
  a bot, boss 96 s); `round3b.js` plays Wren at the new fold, the iron that stays in the wall, a hidden chest
  (green; the bot's own view shows the cancelled ore as air, the server keeps it).

## Morningbell round 4: the island's own props, Dobb's quarry, the Aetherlex pays (2026-12-01, PC session)

Robb after round 3 (12-01 03:37): lamps as custom prop models, not blocks; a prop cart and track for the mine, ideally
with a miner at work (maybe a small side quest); buildings at a top server's level, nothing that reads as generated;
props that look great and cost little; a few more wild pets; the pet lesson says the Aetherlex pays off, maybe
spheres every few catches. Branch `claude/morningbell-round4`.
- Pack: world props (`AetherionItems/tools/gen_world_props.py`, `minecraft:turtle_scute` 8401..8440, models and
  textures under `item/world`, copied by `build_served_pack.py`): street lamp, twin lamp, wall lantern, low stone
  lantern, quay lamp on a mooring pile, post-top lantern (all with their lanterns' centres in `world_props.json`, so
  the generator puts a light block there), rail, buffer, mine cart and its load, coal bunker, tool rack, stone
  pallet, wheelbarrow, finger post with picture boards (bell, harbour, quarry, forge, village, farm, fold, watch,
  light, flat, camp: vanilla item icons), rowboat, fish rack, creels, sacks, weapon rack. Element rotations only in
  22.5-degree steps; a prop's own yaw is free (curved track = straight pieces turned a few degrees each).
- World (`tools/isle`): `decor.put` / `lamp` / `lamp_wall` / `signpost`; every lamp is a prop with a light block and a
  chain hidden in its post (a thin thing to bump into): 41 street lamps, a wall lantern by 11 front doors
  (`houses.dress_front`), post-top lanterns on the arch bridges and the pier's piles. The quarry: an adit (timber
  sets, a portal with a little roof) at the end of the seam's notch, the track as props on one smooth line from the
  face to a buffer and the coal bunker (`isle.json` "lines": {"cart": [...]}, read by `Marks.line`), tool rack,
  stone pallets, wheelbarrow; the coal lesson's mark moved off the line (`coal_seam` at the west stretch of the
  seam). `site_props.py` (after the plants): six finger posts at the forks, rowboats (one on the beach, two on the
  water), fish racks, creels, sacks at the mill, market and farm. The wreck in tarred dark planks with pale frames
  and deck (it read as a heap), the Flat's clay only as a rim round the pools, the sparring ring of packed mud
  (dirt paths sank into a pattern of pits), weapon racks at the Old Watch. Six more wild pet spots (cat, pigeon,
  deer, hawk, turtle, a rabbit): thirteen kinds on the island. `decor.json`: 145 props.
- Tutorial: `QuarryWorks` (replaces `QuarryCart`): Dobb (cast member `dobb`, own skin from Grett's, signed on
  staging, in `skins-signed.yml` once the live server signs it) hacks at the face in the adit, heaps the load into
  his tub, pushes it along the line, tips it into the bunker and pulls the empty tub back by its bar; the tub and
  load are item displays moved every other tick with teleport interpolation, tipping is a transformation about the
  front axle. Every third loop (`isle.dobb-stick-every`) with somebody near, the tub sticks at the bend and Dobb
  calls for a shove; a right click on the tub (an Interaction box) rolls it on and pays `isle.dobb-thanks-coins`
  (25) once (tutorial file flag `dobb:shove`, visitors once per server run). Nothing exists unless somebody is
  within 64 blocks. Wren: filling the Aetherlex pays, thirteen kinds live on the island.
- AetherMobs (network-wide jar): every third new Aetherlex entry pays `aetherlex.milestone-spheres` (2) Common Catch
  Spheres (`aetherlex.milestone-every` 3), every tenth a Rare one on top; a bar under the crosshair says how far
  the next reward is, the Aetherlex tab has the same line; `/pet lexreward` (dev) runs the reward for tests. A
  failing reward never undoes the catch.
- Tests (staging `/root/tut-stage`, `bot/round4.js`, scripts in `aetherion-ops/tut-stage/round4/`): props listed
  (129 world props) and shown (41 displays round the quarry), the Aetherlex reward fills the bag, the shove pays 25
  coins once, the new wild pets live; `round3.js` / `round3b.js` still green. A bot's click on an Interaction
  must send interact-at before interact (Grim's PacketOrderC, watch-only, swallows the bare one); a real client
  does that by itself.

## The summit bell and notes under the compass (2026-12-02, cloud session)

Robb, 2026-12-02 11:30-11:36 CET: his brother did not recognise the bell on the mmo-t summit ("ne eigene art prop
bauen ... minimal markieren"), and the small yellow popups in the middle of the screen ran into Tolly's talk ("nur so
subtile kleine pop-up infos" under the compass, pulsing once; big things stay in the middle; the boss bar stays the one
lasting objective). Branch `claude/morningbell-bell`.

- Live since 2026-12-02 14:15 CET (see "Live plugin builds"), PR #227.
- **The summit bell** (`isle/MorningBell`, `tools/isle/site_bell._ring_bell`): a bell house of its own instead of a
  game bell in fences and stairs. The frame is a world prop (`turtle_scute` 8445 `bell_frame`, scale 1.25: two timber
  posts on stone plinths one block either side, knee braces, a gabled roof with its gable to the Landing, a lantern on
  the east post with a light block), listed in `decor.json`; chains hide in the posts, barriers under the bell and its
  rope, a paved pad. The bell is the tutorial's own item display (8446 `morning_bell`, drawn in the frame's model space:
  a gold bell three times the game's, copper bands, an iron clapper, a pull rope with a red grip at hand height); it
  reads the frame's spot, turn, scale and lift from `decor.json`. A click box round bell and rope rings it (right or
  left click; a click on its barriers too): three full swings about the hinge on the sunrise's beat (0, 44, 88 ticks),
  then it dies away; others near hear the tolls from the bell, the ringer from the sunrise. The mark, only for whoever
  still has to ring it: a soft gold outline (a second, outlined bell shown only to them, the plain one hidden from
  them) and a slow sway of 3 degrees; the bell is lit at full brightness before sunrise. The sky arrow over it rises
  higher (lift 1.8) so it clears the roof (the old roof slab swallowed its tip). Without a frame in `decor.json` the
  old block bell still rings.
- **Notes under the compass** (Core `api/HudNotes`, Items `hud/HudSlots.notes`, Quests `HudCards.underCompass`):
  every small card (`Kind.TOAST`: `Cards.toast`/`Cards.note`, the quest step toasts, the isle's `Guide.note`, the
  island's toasts) is drawn under the compass by the pack HUD instead of in front of the eyes, wherever the pack HUD
  draws for that player (else the old card). A title plate (its mark, the bold title in the note's colour) over a body
  plate (each row on its own line, up to three lines; too long: the last row, usually "Next: ...", goes, then it
  flows together), newest first above the cards, at most two. It comes in with one pulse (bright, softer, its own
  colour), a strip runs down while it stays (the old hold plus 26 ticks, plus 16 per extra row), it dims for the last
  10 ticks. `hud-cards.toasts-under-compass: false` (Quests config) puts them back in front of the eyes. Big cards,
  talk and the boss bar are unchanged.
- **Pack**: `models/item/world/bell_frame.json`, `morning_bell.json` and their `turtle_scute` codes (8445, 8446).
- **World**: only the summit changes (28 cells: the old frame, the bell, the pad, chains, barriers, one light block)
  and `decor.json` gains the frame (148 props). The live world is patched in place, cell by cell and only where a cell
  is still as round 5 left it, instead of swapping the world (Robb's hand edits stay).

## The first minutes on MMO-R: arrival, Temper, camels, casino, quest offer (2026-12-02, cloud session)

Robb's mmo-r list (`audit/ROBB_FEEDBACK_2026-12-01_DAY.md` in the project files, mmo-r part and the 14:27 addendum).
Branch `claude/mmor-first-minutes-fixes`, PR #234; live since 2026-12-02 20:24 CET (see "Live plugin builds").

- **Arrival** (Tutorial `FerryArrival`, `MainArrival`): a graduate used to stand on the Capital for a moment (the hub
  join teleport), then the film started 30 ticks later and set them down again. Now the join spawn is the film's
  opening shot, the film starts in the join, a guard keeps other teleports off the camera while it runs, and the white
  holds until the character transport has delivered: one spawn. One or two frames of sea can still show before the
  white sheets.
- **Temper** (Tutorial `MountChain`, `lang/de.yml`): takes six iron from anyone who has them; no hidden Mining Pickaxe
  2 gate. The pick-2 line only says where iron comes from. After paying, pick 2 still needs its own iron.
- **Camels out** (Items `AnimalZoneService`, `NaturalSpawnGuard`, `WildlifeLooks`; AetherMobs `PetFactory`): no camels
  in the desert pool or the animal-zone mix, the spawn guard cancels and culls strays (pets and protected mobs stay),
  the camel pet's wild weight is 0 until there is a desert or beach. Caught camels stay.
- **Casino** (Items `CasinoGames`, `CasinoService`; art `tools/gen_casino_art.py`, drawn through `gen_gui_chrome`):
  the floor, Slots and Roulette each have their own page (THEMES `casino`, `casino_slots`, `casino_roulette`, glyphs
  E02D-E02F): night velvet with gold inlay, brass sockets, a reel window, the roulette wheel drawn into the page. The
  glass items are pack art on the same panes (`gui_icons.json`, CMD 8500-8522: bulbs that breathe out of step as
  animated textures, payline lamps, WIN lamp, empty reel, gold felt after a win, a veil after a loss); without the pack
  the old glass shows. The server still only moves colours every 1.5 s. Run `gen_casino_art.py` after
  `gen_gui_icons.py`.
- **Quest offer** (Quests `talk`: new `RoundPanel`, `TalkChrome`, `TalkUx`; `TalkPanel` is gone): replies and the
  quest card are opaque round panels with a rim in the NPC's colour, popping in like the talk field, in the NPC's
  plane (0.2 forward instead of 0.92). The lit reply is the one the crosshair ray meets on the drawn box (exact, the
  panels face the camera; rows touch, no dead band), and every click takes what is under the crosshair at that moment.
  Click boxes are rows of narrow Interaction tiles (a wide square box reached toward the player). Minecraft's limits:
  an empty-hand right-click reaches entities only within 3 blocks (beyond that nothing is sent; left-click and scroll
  work), and third person aims imprecisely.

## Copper in the Morningbell quarry: the island's own way to iron (2026-12-02, cloud session)

Robb, 2026-12-02 14:25 CET: no hard wall at the iron on Morningbell ("man kann doch auch eine Mining-Rüstung machen
... mach doch meinetwegen auch noch ein bisschen Kupfer hin, dann kann man sich halt die erste Rüstung machen ... man
soll ja auch auf dem Tutorial auf der Island ein bisschen rumexperimentieren können"). Iron stays at 24 Mining Power
network-wide; the island now has the whole way there. Branch `claude/morningbell-copper`.

- Live since 2026-12-02 17:36 CET (see "Live plugin builds"), PR #233.
- **The way**: the first pickaxe has 10 (copper 14, iron 24); eight coal round it make the Mining Pickaxe (14), which
  takes copper; copper ore pays a copper ingot; the Mining Chestplate from eight copper adds 10, so pickaxe and
  chestplate are 24 and take iron. Mining Armour I is vanilla copper shapes, no gate.
- **World** (`tools/isle/site_quarry._seams`): the east end of the quarry's north face, under the crane, is a copper
  seam two blocks high (`COPPER_CELLS` 6, 12 copper ore; was 3 in the corner); the coal seam keeps the rest of the face
  (24 cells). Live it is patched in place: 9 cells (`deploy/mbcopper/cells.txt`), no world swap.
- **Grett** (`Director.grett`, TRY_IRON): the real numbers (his line said the first pickaxe had 14; it has 10), the
  way above, where the copper is, "Abbaukraft" in German like the item tooltips (also in the booster gift's line). A
  player who breaks the iron at that step (`Director.onBroken`, fed by Mining's break note) gets "It gave way!" and
  its own opening line instead of "Didn't budge"; only a swing Items refuses (`IsleRules.onSwing`) is the lesson's
  "Didn't budge" (a swing it lets through only starts the dig).

## Morningbell round 5: a calmer crab, a quiet isle, guidance inside menus (2026-12-02, cloud session)

Robb's tutorial notes of 2026-12-01 11:22-11:50 CET (`/mnt/project-files/audit/ROBB_FEEDBACK_2026-12-01_DAY.md`, mmo-t
part) and the BBNecraft playtest (the Aetherlex tab never rang). Branch `claude/morningbell-round5`.

- Live since 2026-12-02 11:21 CET (see "Live plugin builds"), PR #225.

- **Old Clanger** (`isle/Boss`): slower and readable. One prompt at a time under the crosshair, held 3-4 s
  (`HOLD` 60 ticks), long windups, an opening after every attack (`OPEN` 1.6 s); the jump is one attack of three
  patterns (`PATTERN`: jab; slam, jab, jab; jab, jab, slam), not the main one. No instruction lines in the action bar.
- **A quiet isle** (`isle/Director.hint`): a helper nudges at most twice per step (the first after
  `isle.hint-after`, default 45 s without progress, the second after at least 180 s), as a talk bubble over the
  helper when the player is within 24 blocks, in chat only when not. Captain Wim's call after the fight, Wren's gift
  line and Tolly's call-back go the same way (`react`). Dobb's coins, the sphere hit and breakout, "ran away" and the
  Aetherlex reward go to the action bar; a catch is one chat line with a hover card.
- **No artificial limits**: `IsleRules.onLessonOre` is gone (any ore the pickaxe can break drops; iron still needs
  the tier-2 pickaxe, that is the tool's rule, not the isle's), Grett no longer says to save coal for the main
  island. The Aetherion Level stays only where it is a real gate (private island 20, exile 75).
- **Catch Spheres, network-wide** (Robb 2026-12-02 10:35 CET): a sphere that hits no pet rolls back onto the very
  stack it was thrown from (`BetaSphereManager.returnToStack`: same slot if it is empty or holds the same sphere,
  else the bag, else the ground; offhand is slot 40; "No pet hit: the sphere rolls back to you."); a sphere that
  hits a pet is spent, caught or broke free. `ForgivingWorlds` / `PetAccess.returnMisses` (Guilds' `SphereMercy`)
  still register but change nothing any more. The Aetherlex reward is worded as one ("Aetherlex reward · N kinds
  found · +2 Catch Spheres") so it does not read as spheres coming back.
- **Pets**: wild pets in areas, not single spots (`isle.json` marks `wilds_<name>` with `radius`, `count` and
  `kinds`; `Wildlife` keeps the count alive on open ground inside the radius): Burr's wood (radius 22, nine:
  squirrel, deer, fox) and the downs (radius 15, five: rabbit, butterfly); the single squirrel, fox, deer and one
  rabbit spot are gone. Wild pets are calm until they broke out of a sphere (`PetEntity`: `wary` once
  `catchAttempts > 0`). Own pets follow with eased speed (`followPace`, never faster than the owner's own pace
  allows), no zooming up blocks.
- **Guidance inside menus**: Core `QuestProgressAccess.JournalCall` has a third field `focus` (the old two-field
  constructor stays). The Recipe Book rings the way to the wanted recipe (category, page buttons, the entry, the
  craft button: `RecipeBookGUI.focus`/`wanted`); the Pets menu rings the Aetherlex tab (`PetMenu.guidesLex`, focus
  `aetherlex`). The tutorial's recipe lessons focus their recipe (pickaxe, the armour pieces still missing, the
  booster, the sphere); `MountChain` focuses `mining_pickaxe_2` until one is in the bag.
- **Journal Path** (`PathLadder`) follows the real flow: Morningbell's lessons, the ferry, Miss Ledger, the horse,
  the Borderlands and the hook, the first iron, the private island at Aetherion Level 20. Milestones read
  `PlayerQuestStorage` starter-kit flags through `QuestProgressAccess.isQuestCompleted("mark:<flag>")`
  (`tutorial_graduation`, `stable_first_mount`, `cinder_hook`). The Handbook's recipe line explains Insta Craft.
- **Benches and telescope** (`isle/IsleProps`): every isle bench (cmd 8304) is a seat like the hub's (right click,
  sneak to stand up); the telescope (8305) gives a spyglass view for 30 s for 1 coin (`isle_lens`), the click box
  hides while looking.
- **World** (`tools/isle`): the purple-yellow cloth stall and its crates are gone from the square; finger posts keep
  2.5 blocks from every prop and lamp and 3 from the people (`site_props._post_keep`; Nell's post and the one in the
  forge-bridge lamp moved); no "Wren's Fold" sign (Robb took it out live); the forge lamp hangs over the yard, not
  into the bridge; Burr's workshop is a timber lean-to (log posts and back wall, pitched roof, the tool rack with
  its lantern over the bench, crates and charcoal sacks; no grindstone or barrel); the burning kiln has a turf skin,
  a charcoal-dust floor and sacks. `decor.json`: 147 props; 14 wild pet marks (12 spots, 2 areas).
- **Pack**: the weapon rack model has no coplanar faces any more (weapons at their own depths, the shield's twin
  inside the square, posts on the beam). Dobb's badge follows him every move (no stutter).

## Hub polish: a smooth sky and a guided first minute (2026-12-01, cloud session)

Robb's ask: the hub should feel like no other hub, newcomers really well guided, the ship and above all the dragon
smoother without costing performance. Hub, proxy and the served pack; no block of the world is touched (the hub
world gets one data pack for the music).

- **Smooth motion**: the client glides between the server's updates over a longer window than the gap between them
  (dragon updates every 4 ticks, glides over 8; the ship 10 / 15, its wings 4 / 6; the gate's runes glide 14; the
  lanterns 52), so a late packet no longer stops a part for a frame, with fewer packets than before. The dragon is a
  chain of 25 shorter links that bend at the joints instead of boxes with kinks, banks into its turns (at most 28°),
  and its sway dies down smoothly towards both ends of a flight.
- **The dragon greets newcomers** (`HubEvents.greet`, `/pit event greet`): a second after a newcomer's welcome it comes
  out of a ring behind the spawn, flies twelve blocks over the plaza, through the great arch, down the shrine bridge
  and into the moon gate (the ring opens before the head, the body shrinks into the gate). Flown low and never
  lifted, so it was measured against the island at a desk: `tools/skyisle/scan_axis.py` (the live island's columns and
  the room over the path, scan of 2026-12-01 beside it) and `flightplan.py` (no block within the body's reach, 31
  blocks from the ship's lap). After a newcomer's join no round dragon starts for 200 s, so the sky is theirs; a
  dragon already in the air when they are welcomed is waited for (up to a minute). The sky's sounds (rings, growl,
  wing beats, the gate, the lanterns' start) now reach the whole island: a far one plays ten blocks off in its
  direction. Before, they were put 18 blocks away, beyond the game's hearing range of 16 blocks, and nobody heard them.
  Since 2026-12-02 the shooting stars and the rising lanterns make no sound: their chimes at random pitches (one per
  star, about one a second for 26 s, and one for every sixth lantern) then reached the whole island too and sounded
  like odd note-block music (Robb). Since 2026-12-02 evening the rising lanterns are out of the sky's rotation (Robb:
  with the ship and the dragon at once it was far too much); only the shooting stars come between the dragons, and
  `/pit event lanterns` still starts the lanterns by hand. The lanterns on the ground stay. `events.greeting: false` switches it off, `events.greeting-way` replaces the way when the island is rebuilt.
- **Arrival in order** (`HubArrival`): the resource pack first, then the language question (only for somebody who
  never answered it), then the welcome. Before, the welcome came two seconds after the join and the language menu half
  a second later, whatever the client was doing: a first-time player still had the pack's question or its loading
  screen up, missed the title, and the menu could take the place of the pack's question. The proxy now tells the
  backend a player stands on how far the pack is (AetherionProxy `PackStatus`, plugin channel `aetherion:pack`, one
  word: offered, accepted, downloaded, loaded, declined, failed; the last word again on every server switch). Without
  a word (older proxy, lost word) the first look round counts; nobody waits longer than three minutes, and whoever may
  still face the pack's question then gets the welcome without the menu. Core no longer asks by itself on the hub
  (`network.language-picker: false` in the hub's Core config); Pit opens the menu once the pack is in. Wendell's
  "right-click to talk" hint waits until eight seconds after the welcome.
- **Arrows to the moon gate** (`HubWay`, replaces the wisp): newcomers get the network's own way-finding as on
  Morningbell, Core `GroundArrows` painted a few steps ahead along `guide-path` (only they see them; none when more
  than 24 blocks off the way or within 6 blocks of the gate) and a bar at the top (Core `HudTop` PROGRESS with the
  quest frame): "Walk into the moon gate", an arrow that leads round the bends, the metres. It steps aside in the gate
  and goes when the player leaves the hub.
  Since 2026-12-02 (Robb: the arrows sat partly in the ground) every `GroundArrows` arrow, hub and Morningbell alike,
  lies on even, open ground: the height clears the ground under its whole outline at the pulse's size (tip, arm ends,
  arm middles), 0.035 over it; it slides up to 0.4 blocks (0.8 until the evening) along the route to find a spot without a step, a plant or
  snow, bridges at most half a block, and is left out where a wall or a stair edge would cut it.
  Since 2026-12-02 night the arrows lie closer (Robb wanted the direction clearer): one every 1.8 blocks (was 2.4),
  eight ahead (was six), so they read as one trail and still reach about 14 blocks.
- **Wendell's gold "!"** (2026-12-02, Robb: he needs a sign that he can be talked to): the network's quest coin
  (`aetherion:npc` U+EC10, as Quests' `NpcBadge.coin` AVAILABLE) on the left end of his badge, breathing slowly, for
  everyone who has not clicked him yet (not during their welcome, not while his field is open for them). The action
  bar's "Right-click Wendell to talk" when looking at him stays.
- **The tab list like on the game servers**: Pit answers `%aetherion_tab_sort%` (rank letter, then 9999 minus the
  level, from the shared badge), and the hub's TAB sorts by it and shows `%aetherion_tab_prefix%` for every group
  (`tools/skyisle/patch_hub_config.py`). Before, the hub's list showed no badges and sorted only admin before the
  rest.
- Staff: `/pit welcome` gives yourself a newcomer's whole welcome (title, card, arrows and bar, the dragon),
  `/pit hubtest <player> welcome` from the console.
- **The hub's own music** (Robb's track "Hall of Realms", 90 s, sent 2026-12-01): the game plays it by itself as
  the music of the hub's biomes, the way vanilla plays biome music. The hub world's data pack
  `aetherion_hub_music.zip` (`tools/skyisle/hub_music_datapack.py`) is every vanilla overworld biome with only
  `effects.music` set to `aetherion:hub.music`, 5 to 15 s between two plays, replacing whatever music ran. So the
  Music slider works, no vanilla track plays on top, the plugin times nothing, and the hub looks as before. The
  sound is in the served pack (`AetherionItems/tools/gen_hub_sounds.py music`: stereo Vorbis q5, 1.8 MB, a 2 s
  swell at the start, 3 dB down from the file's loud master, played at volume 0.7, about -17 LUFS); a client
  without the pack simply hears nothing. Creative flyers get the game's creative music instead (vanilla rule).
  Clients newer than 1.21.1 get the biomes in full through ViaVersion, which converts biome music for 1.21.4
  (weighted list) and 1.21.11 (background music attribute). Undo: remove the zip, restart the hub.
- Live since 2026-12-01 04:27 CET (see "Live plugin builds"). To see it: `/pit welcome` (a newcomer's whole
  welcome on yourself), `/pit event greet` (the greeting flight), the tab list, and the music in survival with the
  Music slider up (creative flyers hear the game's creative music, a vanilla rule).

## Private island round 5: an island that explains itself (2026-12-01, cloud session, Guilds only)

After the first island of the tester Zinogre (2026-11-30 evening; Robb's notes of 2026-12-01 02:33 CET): Corin's
talk came out jumbled, spheres thrown on the island were gone, nobody told him how to switch the Build Tool's part,
he thought everything had to stand tight and the Dock had to be belted to a hut, finishing the Dock's first stage
gave no parts for the second quarry, the quarry made 60 a minute and then 6, the airship sank into the Dock.
Branch `claude/island-intuitive`, AetherionGuilds only, mmo-i only.

- Live since 2026-12-02 03:39 CET (see "Live plugin builds"), PR #222.

- **Spheres come back** (`island/SphereMercy`): on the island server every world asks AetherMobs to roll a Catch
  Sphere that caught nothing back to its thrower (Core `PetAccess.returnMisses`, as on the tutorial isle). No wild
  pets live there, so a throw could only ever lose the sphere.
- **Workyard**: stage 1 is called "Workyard" (was "Werkhof"; the stages' names are names, so German keeps it, like
  First Shift, Foreman's Hall and Grand Hub). Contract "Workyard Order".
- **Clean starter islands** (`tools/clean_starters.py`): the three personal starters lose the hut or tent, the boat,
  the pier and the house; natural ground, water and plants fill in. Names: Mossy Grove, Quarry Ridge, Tide Lagoon
  (`StarterLayout`). `TemplateLibrary.RETIRED` lists the previous bundled hashes, so an extracted copy nobody touched
  is replaced on the first start (a re-authored one stays). Islands already claimed keep their ground.
- **Quarry pace without a cliff**: the stage-0 ramp is gone (`stages.ramp-multiplier` is no longer read; it made 60
  a minute during the tour and 6 at the Workyard, which read as a bug). A quarry digs at its own pace from the start:
  16, 24, 36, 60, 96, 288 and 768 a minute for levels 1 to 7 (`QuarryType.PER_STEP`, fractions carried over in
  `QuarryMinion`). Level 1 to 2 costs 8 Compressed (about an hour at level 1); the Workyard Order (32 Compressed)
  takes about four hours with one level-1 quarry (was about eleven at 6 a minute); the Foreman's Order stays a grind
  of days, on purpose.
- **The second quarry's parts can't be lost**: the First Shipment's kit (Quarry Core and 8 Compressed of the trade
  good) waits at the broker when the bag is full (`dock.owed` in the island file) and comes once there is room
  (`DockService.deliverOwed`); Corin can put the second quarry together on the spot (always a new quarry from the
  parts); an island past the Workyard with one quarry and no parts gets a spare set once (`spare:` in `dock.owed`
  while it waits; kits bit `SPARE_KIT` only once it reached the bag, `DockService.onSpare`). The kit listener gets
  the shipping island, so shipping from the Dock screen off the island keeps the CRAFT step. Islands without Corin
  (classic, restored) get no tour objective or "talk to Corin" anywhere; their screens show the factory goals.
- **Airship**: hovers 6.5 blocks over the deck, clear of the mooring mast and the Dock's status tag.
- **Corin's talk** (`IslandGuide`, Quests' paged talk through `IslandUi.pagingBusy` / `whenFree`): a step's reaction
  waits until his lines are read and no big card is up (three minutes at most) instead of ending the talk; nothing
  new opens under a card or over unread lines; one talk at a time; lines cut short (walked off, left the island,
  quit) count as not explained, so the mark and the talk come back. Every bubble line is at most three rows in
  English and German; the Dock's stage beats, the stage card, the ship's messages and the prizes are bilingual;
  `resume()` writes no system chat.
- **Shift + scroll, taught where the eyes are** (`PlacementService.coachPart` / `lessonFocus`, `IslandGuide`
  `wantedSwitch`): the Storage Hut is the part the owner picks himself. Corin's last line of that step says "hold
  Shift (sneak) and turn the mouse wheel to the Storage Hut", with a gold "Show me all parts (F)" chip ("Switch it
  for me" moved to the reminder's grey chips). Once his lines are read and no card is up, a HudFocus track under the
  crosshair shows the parts with the wanted one lit and the held one as the marker (after 15 s it alternates with a
  line for players without a wheel: F opens all parts); reaching it shows a ✔. Every scroll of the tool now shows a
  short parts wheel "previous « current » next" in the same place (owner `island-tool-wheel`, 30 ticks) instead of
  the game's subtitle, for everybody; a one-notch scroll without Shift while a switch is wanted gets "Off the tool ·
  hold Shift while you scroll". An owner who never switched by hand meets the lesson once more at the Mill (kits
  bit `SWITCHED_SELF`, 1<<15): the island screens' tiles, the tool rack and `/island build` hand over the Belt then,
  so the Mill is reached with Shift + scroll or F. "Sneak" reads "Shift" in the tool's lore, the board and the menus.
  The tool's own bar posts nothing while Corin's lines are being read, so Quests' "Click to continue" stays.
- **Island screens ring what the tour wants**, like the Journal (`menu/MenuCall`, `MenuKit.call` / `pulse`, Core
  `ChromePage.call`): the Hub screen, `/island`, the Build Tool's picker, Production, Storage, the Dock and the land
  map show the one tile wanted now (Corin's objective, else the next factory goal) with the call ring, a glint that
  blinks every 8 ticks and a gold ◆ line in the viewer's language; the page's own "next" glints rest meanwhile. The
  land map suggests the green square nearest the player.
- **Isle Dock previews** (`island/StarterPreview`): each gate shows a 1/24 model of its island in the arch instead of
  the turning icon (167, 127 and 121 block displays for Grove, Quarry and Tide: 2-block voxels, the paste's own
  plant rule, closed crowns, banded rock, a greedy box merge), leaning 30° toward the dock spawn and swaying ±6°
  (eased by the client). Only while somebody is within 30 blocks of the dock spawn, grown in rock first, healed when
  pieces go missing, gone a minute after the last person left; never loads a chunk. Config
  `starter-gates.preview.{enabled, scale, tilt, sway}`; the icon stays as the fallback.
- **Suggested spots for the first production line** (`island/YardPlan`, `structure/Spot`, `structure/GroundFrame`,
  `GhostView.suggest`): while the tour is at a part and its owner holds it in the Build Tool, a faint frame on the
  ground (only they see it) shows a clean spot: the Hub seven blocks ahead of the landing, the Storage Hut beside
  it, the quarry out on the hut's pad row, the Mill on its other side, the Splitter's tile on the belt, the Dock on
  the Hub's other side under open sky, the second quarry beside the first. With the Belt in hand it shows the run
  the step asks for, exactly as the tool lays it. The frame turns gold when the hologram sits in it and its arrow
  orange when only the turn is off; the board says so in English and German and warns when a chute would point into
  something. Nothing is reserved: every part still builds anywhere it fits. `guide.suggest-spots` (default true).
  The Dock needs no belt (it loads from the huts): its blurb, Corin and the objective say so.

Rolling back by hand (deploy bundle `deploy/islandpolish/rollback.sh` on `claude/island-intuitive-deploy`): without
`--data`, parts still waiting in `dock.owed` would be dropped by the old jar's first save, so the script lists them
in the backup (`owed-at-rollback.txt`) to hand out by hand, and it removes the untouched cleared starters so the old
jar extracts its own (its texts describe the hut, tent and boat). `--data` puts the whole data folder back instead.

Superseded by this round: "Werkhof" and the stage-0 ramp under "Private island as its own game", "no marked spots"
in the tour of 2026-11-22, the sneak + scroll coach on the tool's action bar of 2026-11-25.

## Mining Isle at work: Kip's ore line, the crew, Wick's lost lamps (2026-12-03 night, cloud session, NOT live)

Robb (2026-12-03 ~01:30 CET): the Mining Isle should be as nice as the tutorial or better, with characters like
Dobb. Branch `claude/mining-isle-polish`, AetherionMining only (no pack change: every prop is a Morningbell world prop
already in the pack). Everything is config under `mine-scenes` (merged into the live config on start), off with
`mine-scenes.enabled: false`, and placed in-game with `/mineisle dev scene:<kip|bors|edda|jory>:here`,
`scene:lamp:<n>:here`, `scene:status`, `scene:reload`.

- **Kip's ore line** (`isle/KipLine`): below the Landing cliff (dig face 66.6 72 535.5, track z 535.5 east). Kip
  Rattlecart digs, loads Grumble (his tub) and pushes her to a switch: straight on to the ore bin, round the bend to
  the spoil heap. He calls the load (ore 60 %, rubble 40 %); the points lever (block display, 75 73 537, icon over it:
  raw iron = bin, gravel = heap) can be thrown by any player before she gets there. Right: thanks, 25 coins once
  (`scene_kip_points`), 40 coins once for five in a row (`scene_kip_job`, mine profile marks). Wrong: Kip groans.
  Nobody within 16 blocks and the points wrong: he walks over and throws them. A player on the rails ahead stops
  her. Rails, buffers, bin, heap, rack, wheelbarrow, tub and lever exist only while somebody is within 72 blocks.
- **The crew** (`isle/MineCrew`): Bors (67.5 72 531.5, slow heavy swings, hums a work song), Edda (68.5 75 523.5,
  quick threes, counts), Jory (111.5 77 547.5, the apprentice, misses every fifth swing). Greet within 5 blocks
  (4 min cooldown), a true tip on right-click. Work only while somebody is within 40 blocks.
- **Cast idle** (`isle/CastIdle`, from MineCast's tick): between 7.5 and 20 blocks away the cast works (Brann turns
  to the Deep Forge and hammers, Nan stirs, Otto stamps, Ilse taps a specimen, Wick trims his lamp, Hollis rattles
  his chain); closer they turn to you. `mine-scenes.cast-idle`.
- **Sounds of the place** (`mine-scenes.ambience`): forge crackle and lava pops at the Deep Forge, drips in the
  Weeping Cistern, Glimmerwater, the Emberseam, cave sounds at the Fangs and Rootdeep, a far pick in the Great Works.
- **Old Wick's lost lamps** (`isle/LostLamps`): seven lanterns on their side (North Pit 20 35 454, Crown Lookout
  18 146 521, Tinker's End 136 94 592, Sunder Cut 159 46 547, West Hollow -84 52 579, Hearth -65 98 622, Last Lamp
  100 2 577; spots picked by a walkability search from each district anchor, not walked in-game yet). Within 12
  blocks one you haven't found glints for you alone; right-click counts it (`lamp_1..7`), all seven pay 150 coins
  and a line from Wick. Wick's barks mention the lamps.
- **Skins**: `mine_kip`, `mine_bors`, `mine_edda` (slim), `mine_jory` (paint_skins.py, signed on first start).
- **Bedrock fix** (`SealLedger`): every ore sealed as bedrock is kept in `plugins/AetherionMining/pending-seals.txt`;
  a clean stop restores them at once, a crash on the next start. The 74 blocks already stuck on Eldervale (17 of
  them on the Landing at 51-58 89 494-501) are listed in the jar (`stuck-bedrock.txt`) and become stone or
  deepslate on the next start, only where at least 10 of the listed spots are bedrock (fingerprint).
- **Not checked in-game**: positions come from the 2026-12-03 world backup and a voxel renderer, not a walk. First
  look: the line from the Landing cliff edge, the lever reach, the heap on the rising floor, Edda's ledge.

## Skill strand 1: Mining first, combat attached (2026-12-03, cloud session, NOT live)

Design: `/mnt/project-files/audit/MMO-R_SKILL_STRAENGE.md` (owner) and `MMO-R_SKILL_STRAENGE_BAU.md` (builder; its
"Vorrang" section on top overrides older text). Robb approved E2 (strand 1 fully, the other three up to their island
lesson), E3 (signature quests at 20) and E5 (the few new story lines), plus the round-5 amounts.

- **One road holds the arrow** after Miss Ledger's stamp (`quests/listener/Strands`): Mining (recommended), Farming,
  Foraging, Fishing or none. Ledger closes the intro once (stamp film, card "THE ROADS ARE OPEN", the step, four
  chips); players who passed her before the closing existed get it on their next visit. Switch at Ledger, in the
  Journal (row 4 is the road tile while a road runs; the Path entry steps aside) or `/aquest strand [pick <road>|menu]`.
  Config `strands.enabled` (default true; false gives the arrow back to the old desk roads).
- **Strand 1 stages**: M1A Foreman/Surveyor/ore trolls → M1B copper Mining Armour + Survey Token → M1C Mining
  Pickaxe 2, then an own Coal Booster socketed at the anvil → M1D iron for hook and blade (38, or 6 once the iron
  sword exists) → B1 Vex (lesson_steel, Combat Sword) → B2 Cinder's hook (field near Vex's gate: 3 silk, barb,
  16 bones; iron; Iron Combat Sword) → B3 first rite boss (done when a T1 rite boss is in the Codex) → M2 Mining
  pad and Old Wick → M3 Diamond Mining Pickaxe → M4 coal_audit (3 Compressed Coal) → M5 signature_crystal at
  Mining 20 → M7 Mining 30. Farming FA1/FA2, Foraging FO1/FO2, Fishing FI1/FI2 end at their island lesson.
- **Arrow layers**: on a skill isle whose lesson is not done the strand is silent; a held quest keeps the compass
  (no quest target → the strand's); otherwise the strand. QuestHint shows the strand only while no quest is tracked.
  SurveyorMineHintListener only keeps its craft backup; the harbour forage tip is for the Foraging road only.
- **Amounts and luck**: Cinder takes 3 silk and pays in one visit when everything is there; the first raider barb is
  sure once per player (Items `BorderlandsSalvage`, player PDC `barb_sure`, not after `cinder_hook_paid`); the Iron
  Combat Sword takes 16 bones; coal_audit 3 Compressed Coal; the Rite Warden hands the first spirit once (V16).
- **Altar (V13)**: one waiting boss per caller and no second copy of a living boss; the spirit stays in hand
  (`BorderlandsRiteService.callerBossAlive`). The ignition shows "Yellow ! parry, red !! roll."
- **Surveyor**: the first stamp of a strand-1 player before B3 sends them to the ore hall first; every stamp names
  the tool's best place (V4).
- **Crossings (PR B)**: a rider on a pad hears "Off the horse first" instead of a fake launch; a launched player
  steps off the landing pad once before any pad lifts them again; the sealed Mining pad names the Surveyor's stamp.
  The four isle lessons report ISLE_LESSON_* for veterans and earlier finishers once per server session, and their
  teachers add the keep line (signature find) and the way back.
- **Not in this round**: the classic chest-desk entries at Ledger, a card line on Cinder's hook card without a
  spirit (V16 covers it), the Mining Isle ore thinning (own thread: no diamond or netherite there).

## Lullveins 1.0: the mining endgame sphere (2026-12-03 night, cloud session, branch `claude/lullveins-v1`, NOT live)

Robb's concept (cockpit "Lullveins"): a sphere split into Heaven (top) and Hell (bottom), a huge turning crystal in the
middle, a run whose finale beams the crystal until shards fall off as loot, one drill built step by step at one forge.
First playable version, compiled but **never run on a server** (cloud sessions cannot start Paper).

- **World**: own world `lullveins` on the main server (`host: auto`), made by `LullGenerator` from `LullShape`
  (pure Java, no Bukkit, renders offline). Sphere centre y 128, inner radius 112. Hell: bowl surface y 76, crater
  under the Heart, basalt spikes, shroomlight veins. Heaven: floating slab y 166-180 with a hole (r 24) over the
  Heart, stalactites under it, the upside-down city hanging from the dome over it. Kernring (walk y 127) round
  the Heart with balconies: east = Ysolde's Heart console, south = Gorm's Core Forge, west = free (shard vault later).
  Same layout for both halves, different palette. Biomes The End / Nether Wastes (no ambient particles).
  Only Lullveins ore breaks (own scenery guard on top of the MiningBlocks allowlist, seal regen as everywhere;
  Heaven's decor is large amethyst buds, not clusters): Heaven lapis 48, diamond 80, emerald 140, diamond block 160;
  Hell nether gold 30, quartz 42, debris 250, netherite block 320. No bone meal. Items' world-rules timer and
  ambient wildlife leave the world alone (WorldRulesListener.exempt, WildlifeLooks.quietWorld).
- **Way in**: `/lullveins` (+ `leave`). `lullveins.yml`: `open: false` = admins only (default, for Robb's look);
  `open: true` needs Mining 30. The switch is per server: on the host it opens the world, on every other server
  with the Mining jar it decides (with that server's `min-mining-level`) whether `/lullveins` sends someone over.
  `host: 'off'` must be quoted (plain off is YAML false; both are read as off). No fall damage, slow falling after 12 blocks, keepInventory, no buckets, peaceful.
- **Resonance Run** (`LullRun`): start at Ysolde. Ore drops Sky Voices (Heaven) / Ember Voices (Hell) by tier
  (10/22/50/100%). Six pillars (3 per half) take 4 voices each and beam into the Heart (only the runner sees their
  beams). All six: Ysolde lets the Heart ring (it races, shards fly to the player): 8-12 Lull Splinters, 2500 coins,
  1500 Mining XP, 12% a drill module. State on the player (PDC), survives logout. HUD: HudTop PROGRESS bar.
- **Lullbohrer + Kernschmiede** (`LullDrill`, `LullForge`, `LullItems`): one netherite-pick item with its parts in PDC.
  Head I-V power 110/150/200/260/330 + fortune 20-90 (Items stat provider), Motor I-IV +15..75% break speed (own
  modifier added after Items' speed), Tank I-III Resonance 100/200/400 for the Vein Burst (sneak + right-click ore:
  6/10/16 connected ores, 50 Resonance), module slots at Head III and V (Glutkern, Himmelslinse, Kompressor,
  Funkenfänger). Costs: splinters + Heaven/Hell drops (table in `LullForge`). Head and Motor work on every server
  with the Mining jar; Resonance and the Vein Burst only in Lullveins. The burst skips ore Items' Mining Power gate
  refuses and stops when the drill leaves the hand. Forge: plain left/right clicks, 300 ms debounce; payment accepts
  drops carrying Items' harmless tags (nether_mined, lore_cache, lore_lang).
- **Cast** (`LullCast`): Ysolde, Meister Gorm, Kurbel-Kalle (FancyNpcs, skins `lull_*` painted by paint_skins.py,
  Quests badges, talk bubble with chat fallback). Kalle's chain lift (`LullLift`): Hell jetty, Kernring, Heaven
  jetty, boards at each rail, ride on a display seat with a cage, ~6 blocks/s, winch turns while it runs.
- **Admin**: `/lullveins admin status|open|close|tp ring|heaven|hell|city|drill|splinters|module|fill|reset|respawn|reload`.
- **Review (2026-12-03 night)**: four independent reviewers (API, gameplay, exploits, lifecycle), each finding checked
  by a skeptic: 19 distinct bugs confirmed (one crash, a repeatable finale payout, forge double-buys, Vein Burst
  past the power gate, bone meal, Items resetting the world's rules, ...), all fixed on the branch; a second check of
  the fixes found nothing new. Still compiled only, never run.
- **Open / not done**: no entry from the Mining Isle or the capital yet (only the command); no forge merge yet
  (Deep Forge marks stay as they are; the Heartforge went with Jawcamp in the 2026-12 cleanup); balance untested; the
  Heart needs the display tracking range (spigot.yml `entity-tracking-range.display`, default 128) to be seen from
  both districts.

## Lullveins 1.1: the Stollen, mines to walk through (2026-12-03, cloud session, branch `claude/lullveins-mines`, NOT live)

Robb (2026-12-03): Lullveins was "just a circle"; it should be like the Crystal Hollows, mines and tunnels to walk
through with small things to discover. 1.1 digs the same mine layout under both districts (Heaven: birch timber,
Hell: crimson timber; nothing walkable upside down). Compiled and checked offline only, never run on a server.

- **Shape** (`LullMines`, pure Java like `LullShape`): `LullShape.VERSION` 2, the district slab is 30 deep
  (Heaven y 150-180). Three levels (Sohlen) under each surface, floors at surface -9 / -17 / -25:
  - Upper level: a rail loop at ±48 with four drifts running outward (each ends at a find).
  - Hall level: three domed halls (radius 9) under the three pillars, each with its own rock and glow
    (Heaven amethyst / packed ice / raw gold, Hell magma / warped wart / gilded blackstone), joined by galleries.
  - Deep level: the Herzblick galleries along z 0 that open onto the hole over the Heart (parapet), a U of railed
    galleries, the Lullknappen's old camp (table, benches, shelves, hay), a low crawl (2 high) into a small vault with a
    2x2 prize ore.
  - Ways in: four ramps from the surface (one from the plaza, one by each pillar) with a timber gate and a lantern;
    ladder shafts between the levels. Only ore breaks, as before; timber, rails, ladders and lanterns are scenery.
  - Ore: the mine walls carry ore like the caves (boost halved right on a walkway), prize ore 1.6x below -20,
    0.09 in the vault. The old cave band reaches the deeper slab; its chambers use warped noise (no boxy rooms).
  - Offline check (`walk.py` on the dumped shape): every mine floor cell of all three levels is reachable from the
    plaza on foot in both districts, and every find stands on a walkable cell.
- **Finds** (`LullFinds`): 8 per district (16), the Lullknappen's lost things (Mira, Jost, Fenna, Bolle, Ute; lines
  EN/DE that tie into Kalle and Gorm). An item lying on the floor, seen only by players who have not found it,
  a soft chime within 7 blocks. Right-click: a line, 2 Lull Splinters, "Fundstück n/8" on the action bar. All 8 of a
  district: +12 splinters and a Kalle line; all 16: one drill module. State: player PDC `lull_finds` (bit mask).
  `lullveins.yml` `finds.*` (enabled, splinters-each, splinters-set, module-for-all). Text signs over the gates
  ("Stollen") and at each ladder (level name), up while someone is near.
- **Rebuild**: the world folder gets `lullveins-shape.txt` with the shape version. On the first start of a jar with
  another version (and `rebuild-on-shape-change: true`, the default), everything in the world folder except
  `uid.dat` is deleted before the world loads, so 1.0's world is generated anew as 1.1. Players who logged out
  inside and stand in rock on join are put on the Kernring. A world another plugin loaded first is left alone (warning).
- **Admin**: `/lullveins admin tp stollen|hallen|tiefe` (the three levels), `finds [reset]`; HOT_FLOOR damage is
  cancelled (Hell's magma hall).
- **Open**: never run; walk it and judge the size of the halls and the light. Lullveins 1.0's four open decisions
  stand unchanged.

## Playtest fixes after the first run with a friend (2026-12-03 evening, live since 22:59 CET)

Robb and a friend (an experienced Hypixel player) played hub, Morningbell, the Mining Isle, the Lullveins and a
private island. Their list and the evening's logs gave these fixes (PR #263, `main` `c6ef6acb`; live on all seven
servers since 2026-12-03 22:59 CET, see the live builds on top). Nothing tested in-game.

- **Tutorial no longer restarts on re-entry** (AetherionPit `TutorialGate`, `TransferBridge`): the lobby's
  `/tutorial` wrote a fresh replay ticket on every call, so the lessons began at the first bell each time. Now
  `/tutorial` from the lobby is a plain visit with the own character (as from the mainland), `/tutorial replay`
  plays the lessons again and goes on where a running replay stopped. Newcomers are sent to their lesson as before.
- **World pace says so** (Items `SkillService`): the +36 % walking speed from Aetherion Level 3 was silent, so it
  felt random. It applies at the level-up as before and now shows a small note under the compass (`HudNotes`).
- **Hints stay in their world** (Quests `QuestHint`): a soft hint whose target is in another world is hidden
  (Temper's hint stood in the Lullveins).
- **Lullveins speak one language per player** (Mining `lullveins`): signs are two text displays, each shown only to
  readers of its language (`LullLabels`); splinters, modules and the drill are rewritten to the holder's language
  (`LullItems.speak`, PDC `lull_lang`); shared NPC names are English with German per reader. The pillar beams no
  longer glow (the glow outline showed through walls).
- **Private island belts on tight ground** (Guilds `LogisticsService.computeRoutes`): flush handovers of belt
  pieces are decided after all belts are known. A piece never hands back to the building that feeds it, and two
  pieces side by side pass goods one way only (along their fronts), never back and forth.
- **The hologram shows IN as well** (Guilds `GhostView.ownInputs`, `PlacementService.hologramInputs`): green IN pads
  beside a machine's hologram (the same cells as on the standing building), a belt piece shows its back.
- **Ore trolls** (Items `OreTrollListener`): ore pulled in by Vein Siphon rolls the plain chance only. The quick
  first-page chance (12 % per ore) ran for every pulled ore, so the first troll stood there at the first strike.
- **Catch Sphere back onto its stack** (AetherMobs `BetaSphereManager`): the returned sphere is matched by its kind,
  not by `isSimilar` (a stack whose text was redrawn no longer matched and the sphere went to another slot).
- **Special ranks on the tutorial isle and the hub** (Items `RankBadgeService`): the join overlays the player's
  rank from `player-ranks.yml` on disk (before, only a transfer import did). **This does not fix the hub and mmo-t
  yet:** the deploy check showed the file is one per backend, not shared. **Fixed with PR #267 (live 2026-12-03
  23:44 CET):** every special rank has one small record per player in the network's shared folder (`ranks/<uuid>.txt`
  next to `badges/`). Giving or clearing a special rank writes it, each backend seeds it once from its own file, and
  the join reads it, so the hub and mmo-t see a rank given anywhere. A wipe keeps the record.
- **Empty Bonegraft socket kept on a craft upgrade** (Items `ItemManager.carryBoneGrafts`, PR #264, live 2026-12-03
  23:44 CET): boosters and sockets stay on the item through every upgrade (Robb's rule).
- **Insta Craft with Shift** (Items `RecipeBookListener`): Shift-click crafts as many as the ingredients allow
  (cap 576; things that do not stack stop when the bag is full).
- **Inventory full** (Items `FullBagNote`): one small note under the compass that the Storage holds more (at most
  once a minute), and the Journal marks its Storage tile while the bag stays full.
- **`/report` in English** (AetherionHelm paper agent): its four lines were German only; they follow the client's
  language now (the agent has no Core). Ships with the next Helm agent build.
- **Open (plan before building)**: the second forge on the Mining Isle, Lullveins look and progression, the jump
  pad between Mining Isle and mainland, combat feel (Hilde's lesson on Morningbell). The one clean mining progression
  is built and live, see the next section.

## Mining progression, one road front to back (2026-12-03 late evening, PR #268, LIVE 2026-12-03 23:44 CET)

Robb's order after the playtest with David: arrival (Miss Ledger, Temper's six iron, the horse, Ledger's stamp), then
Mining as one road, combat as the second chapter. Items + Quests on the six MMO backends, nothing tested in-game.

- **Temper and the iron** (`MountChain`, new `LoanPick`): Temper first checks whether the player's own gear breaks
  iron ore (Mining Power 24: best own pickaxe plus everything worn). If it does, straight to the ore. If not, he
  lends `temper_pickaxe` (Items `CustomItem#createTemperPickaxe`, Mining Power 26, no profile, so no boosters and no
  recipe): first free hotbar slot and into the hand, with a full hotbar the held item moves into the bag, with a full
  bag he asks for room. The pick cannot be dropped, stored, framed or put into a menu, stays through a death, and
  goes back when Temper takes the six iron. The Foreman and the Recipe Book are no longer part of the way to the horse.
- **Strand 1 order** (`Strands`): M1A the Foreman's first shift, M1P the Mining Pickaxe 2 from his iron, M1B copper
  Mining Armour + Survey Token, M1C an own booster in the pick, M1T ore trolls, the first page and the Surveyor's
  stamp (builds the blueprint tool, opens the Mining pad), M2 Old Wick on the Mining Isle, M3 the Diamond Mining
  Pickaxe. Then steel: M1D 38 iron, B1 Vex, B2 Cinder's hook, B3 the first rite boss. Then M4, M5, M7. The stamp and
  the crossing are never skipped, the three kit steps go one by one, mining and steel never skip each other.
- **Trolls only for a kitted miner**: Items `OreTrollListener` asks Quests `Strands#trollsReady` (reflection): on the
  Mining road trolls start at M1T, never before Ledger's closing; off the road the old rule (from the first shift).
  Players the Surveyor already sent hunting stay open. The Surveyor tells an unkitted miner what is missing instead of
  opening the hunt. The first troll and the first page get a small popup, and the arrow points at the living troll
  (`spot:ore_troll`).
- The Surveyor's first stamp now always opens the pad and points to it (`Strands#mineBeforeBoss` is false and only
  kept for an older Items jar). Blueprint tools stay items of their own (Robb 2026-12-03); nothing is built from the
  player's pickaxe.
- Leftover found the same evening: the Recipe Book still holds a September recipe `vein_siphon` (4 iron, 4 redstone,
  a Mining Pickaxe in the middle) that shows after the stamp. It contradicts the rule above and goes with the next
  Items round.

## One forge on the Mining Isle (2026-12-04 night, cloud session, live since 2026-12-04 01:54 CET)

Robb after the playtest: two forges on the isle are one too many, merge them, and whoever gets a blueprint tool must
be pointed to the smith. Items + Quests + Mining, compiled, German overlay check green, nothing tested in-game. The
forge house as a building is not in this round (it needs a look at the isle map first).

- **Brann does all three jobs** (Mining `MineMenus#openForge`, `ForgeWorks`): one menu, three pages. Tools: every
  blueprint tool in the bag, one click puts it on the anvil with the matching Upgrade Stone (Items ritual, 10 to 30
  seconds, boosters stay). Marks: the five lines as before. Wares: Upgrade Stones II to IV, flare, canary. Opens on
  Tools when the miner carries a blueprint tool.
- **Brann moves up, the Forgehand goes** (Mining `MineCast#moveBrannUp`, Quests `ForgeMerge`): once per server Brann
  is placed on the Forgehand's saved spot (flag `forge-up` in `mine-cast.yml`). Only after that Quests keeps the spot
  in `plugins/AetherionQuests/forge-site.yml` (Items finds the anvil by it) and removes the Forgehand's row and body.
  A server without the isle or with an older Mining jar keeps its Forgehand. The Deep Forge in the pit stays as
  scenery (props and district), its plate and district line say so.
- **Upgrade Stones are forged, not crafted** (Items `RecipeRegistry`, Mining `ForgeWorks#stoneCost`): the three
  Recipe Book recipes are gone (Stone II asked 131,072 iron and 128 diamond; the isle has no diamond ore). New prices,
  isle ore only: II = 8 Compressed Iron, 4 Compressed Copper, 4 Compressed Redstone, 5,000 coins, no rank. III = 24
  Compressed Iron, 12 Compressed Gold, 8 Compressed Lapis, one Flawless specimen, 25,000 coins, Journeyman. IV = 2
  Compacted Iron, 1 Compacted Gold, 16 Compressed Emerald, one Perfect specimen, 100,000 coins, Smith.
- **Listed values follow** (Items `economy.yml` version 5, `ItemValueService`): the stones list at 16,641 / 76,539 /
  715,257 instead of 1.28 to 3.18 million (a cheap stone with the old value would print coins at the buyback). A live
  file gets only these three values patched in, the old file is kept as `economy.yml.v4.bak`.
- **Pointed to the smith**: Old Wick's closing lines name Brann's forge and offer an arrow to him, a miner with a
  blueprint tool gets one small note under the compass (`MineLesson#forgeNote`), Maren and Wick's desk speak of one
  forge. The Vein Siphon's old recipe (built from a Mining Pickaxe) is gone as well (PR #271, same deploy).
- Open, noted for Robb: several Forge Marks still ask Compressed Diamond although the isle has no diamond ore.
- Deploy: Items + Quests on the six MMO backends and Mining on mmo-t, mmo-r, mmo-c, mmo-m, together, on Robb's go.

## Lullveins package 1: understand it, and what things are for (2026-12-04 night, cloud session, live since 2026-12-04 01:54 CET)

Robb and David stood on the Core Ring and did not know where to start (playtest 2026-12-03). Plan package 1 of 3.
Items + Mining, compiled, German overlay check green, nothing tested in-game.

- **Kalle says the loop once** (`LullCast#welcome`, flag `lull_intro` on the player): on the first arrival, three
  sentences in his bubble (chat without bubbles): ore gives voices, six pillars, Ysolde rings the Heart, splinters go
  to Gorm. Then one small note under the compass that points at the Journal. He repeats it on the chip "What do I do
  down here?". Admin test: `/lullveins admin intro`. Whoever has rung the Heart before is not greeted.
- **Lullveins page of the Journal** (`LullJournal`, `/lullveins journal`, listed under Atlas once the player has stood
  in Lullveins: Mining sets `aetherionmining:lull_seen`, Items' `JournalMenu` reads it): the three steps with where the
  player stands on each, the finds (n of 16, by half), what the ore is for, the ways around.
- **One small line top right, only in Lullveins** (Items `hud/PlaceChip`, set by Mining's `LullChip` once a second):
  splinters carried and finds n/16, on the chip under the place plate (the forage weather's chip). Cleared on leaving.
  Any plugin may use `PlaceChip` for a place's two numbers; the forage weather wins where both would show.
- **Every item says its use** (`LullItems`): the splinter and the modules lead with what they are for and where; the
  drill names Gorm. The wording has a version (`lull_lang` = "en2"/"de2"), so items players already carry are rewritten
  on join and stack with new ones. The first find explains what the sixteen are for. Checked: every ore drop in
  Lullveins is something Gorm takes (debris pays netherite ingots directly), so nothing had to go.
- **Gorm's forge is a book page** (`LullForge`, `ChromePage` theme FORGE): drill on top, head / motor / tank in one
  row with what each does now, what the next stage brings (the head names the ore it opens) and the cost with what is
  missing, module slots that list the modules in the bag, a how-it-works tile, the splinter count. Gorm works on the
  drill wherever it sits in the bag (it had to be in the hand). An upgrade keeps the stored Resonance (it was reset).
- **Bigger veins** (`LullShape#ore`, `VERSION` 3): the same amount of ore (56,312 against 55,949 blocks over the whole
  sphere), 63% of it in veins of four or more (before 36%), the average vein 3.0 blocks (before 1.9). **The Lullveins
  world is generated anew on the host's next start** (`rebuild-on-shape-change`), as with shape 2.
- Not in this package: the drill's own texture. It needs a pack swap and comes with package 2 (look), which changes
  the pack anyway (lift model).

## Lullveins package 2: the look (2026-12-04 night, cloud session, live since 2026-12-04 01:54 CET; the drill's look since 12:31 CET)

Robb after the playtest: the design "noch etwas krasser", the shafts too, a nicer lift, two lifts so two can ride, the
run's end animated harder, the beams not visible through walls. Plan package 2 of 3. Mining only, compiled, German
overlay check green, looked at in the offline renderer only, nothing tested in-game.

- **Two hanging cities of real houses** (`LullCity`, new): cottages, houses, towers and halls with walls, a timber
  storey, gable roofs with eaves, chimneys, windows and a lantern on a chain under the ridge, all upside down and
  without an interior (backdrop). Heaven's hang from the dome (quartz, birch, copper and purpur roofs), Hell's hang
  from the underside of Heaven's slab (basalt, blackstone, crimson, nether brick roofs). One lot per 15-block cell; the
  cubes are gone. Hell's city uses its own block codes (`CITY_U`) that are the same in both palettes, because it hangs
  across the middle.
- **Rune bands in the shell** (`LullShape#shell`): three belts (below, equator, high) of framed 5x7 rune glyphs, 14
  signs, the count per belt fitted so the band closes without a seam. The equator band replaces the single glow row.
  The organic glow veins stay.
- **The Kernring has ribs** (`LullShape#ring`): every 30 degrees an arch over the walk (posts on both parapets, lintel,
  lantern) and a fin under it with a glowing tip. None within 20 degrees of the lift, Kalle and the winch.
- **Shafts and ways into them** (`LullMines`): each shaft mouth is a gateway (bases, four-high piers, corbels, lintel,
  keystone, lantern), the trench has lamps, shaft corners are posts with a glow every fourth row, stations and portals
  have braces where the wall is rock. Heaven's galleries hang soul lanterns, Hell's plain lanterns.
- **The lift carries two** (`LullLift`): the shaft is one block wider (`LIFT_WIDE`), three chains, and each player gets
  an own cage on an own side of the middle chain (the freer side; on a tie the side the player stands on). The cage is
  new: dark oak deck, copper rim and stepped roof, posts, thin rails, a lantern, a yoke with iron shoes on the chains.
  Built from block displays, so no pack swap. Kalle and the winch moved one block out of the way.
- **Beams** (`LullRun`): a glass sheath with a bright core and a bead that runs to the Heart, lit one after another,
  breathing slowly (faster and wider in the finale). No glow outline any more, so nothing shows through walls; the core
  makes up for the paleness.
- **The run's end** (`LullRun#ring`, `LullHeart#flash`, `#shed`): rising chimes, the Heart flashes white and throws a
  flat wave over the ring floor, shards break off on the player's side, tumble, and fly to the player one by one while
  the action bar counts the splinters; then the reward appears line by line under the title, with a chat summary.
- **Ore** after the changes: 55,707 blocks (56,312 before), 62% in veins of four or more.
- `LullShape.VERSION` 4: **the Lullveins world is generated anew on the host's next start.**
- **The drill has its own look** (follow-up, PR #276, live since 2026-12-04 12:31 CET): a 32 px handheld sprite
  (grip, copper collars, steel motor housing with a violet resonance window, the tank, a spiral bit), drawn by
  `AetherionItems/tools/gen_lull_items.py`, CustomModelData 8601 on `minecraft:netherite_pickaxe`
  (`LullItems.CMD_DRILL`; registered in `gui_icons.json`, paths in `build_served_pack.py`'s COPY). Drills forged
  before are redrawn on join; Gorm holds one, the forge's and the Journal's drill tiles show it. **Needs the Mining
  jar and a pack swap**; with the jar alone the drill shows the pack's highest pickaxe model below 8601.
- **Open**: walk it and judge the size of the houses from the ring, the light in the galleries and the finale's timing.

## Hilde's combat lesson, and the swing made visible (2026-12-04 night, cloud session, live since 2026-12-04 12:31 CET)

Robb after the playtest (2026-12-03): "man lernt alles im tutorial ... dann mach doch einfach das combat tutorial bei
hilde neu bzw besser? evt erst ne art puppe. Evt kann ja auch neben ihm ne art kleiner friedhof sein ... das man
erstmal alles grob an nem dummy durch geht. und dann sagt er, man solle bei echten monstern testen. DANN is man echt
für den boss gewappnet." Plan step 4 (proposals 1 and 2, no rule changes). Items and Tutorial, compiled, German
overlay check green, nothing tested in-game.

- **The swing ring** (Items, network-wide; `CombatSystem#swing`, `hud.HudSlots#swing`, `HudPen#swing`): a ring round
  the crosshair that fills with the attack charge and closes white once a swing counts in full (`melee.timed-charge`).
  A clean hit flashes it gold with one fixed ping (`HitFeedback#clean`), a swing that came too early on a stamped
  weapon flashes it red, with "Too early" under it the first six times (PDC `combat_early_words`). Shown only in a
  fight (ten seconds after a hit dealt or taken) or while a lesson asks (`CombatSystem.showSwingRing`), and only with
  a melee weapon in hand. Ten new glyphs in the carrier font (`gen_carrier.py`: `swing_0..8`, `swing_flash`,
  U+E9C0..E9C9), so **it needs a pack swap**; without the new pack the ring is simply not drawn. Switch:
  `melee.swing-ring` in combat-system.yml (default on, no YAML patch needed). The rules of the cadence are untouched.
- **The straw dummy** (Items, `DummyPuppet`): Hilde's drill golem is now a quintain: a post in a stone foot, a hay
  body with a target, a pumpkin head, a shield arm and a padded lance, twelve block displays on an unseen, silent
  golem that still takes the hits and deals the jab and the slam. The lance draws back and thrusts for the jab, the
  body winds back and swings round once for the slam, a hit rocks it. `CombatSystem.drillGolem(player, at, mode,
  true)`; `/combat dummy` and Vex's drill keep the plain golem.
- **Real monsters** (Tutorial, new step `FIGHT_RESTLESS` between `DRILL_DASH` and `GO_FLAT`, class `Graveyard`): after
  the dash Hilde sends the recruit to the old graveyard under the Old Watch. Four of the dead have to be put back;
  they rise out of the graves two at a time (no particles: the earth is heard and they come up through it). They are
  the mainland's plain T1 zombies (`WildlifeLooks.lessonMob`: same plate, health and blows, no sun burn, never culled
  by `NaturalSpawnGuard` or claimed by a mob zone), each belongs to one player (hunts only them, only they can hurt
  it), they drop nothing and leave with the player. A near-death sends them back into the ground for eight seconds.
  The ring is up during the drills and in the graveyard; parry, roll and full swings are confirmed in the action bar.
  Then the old "LEARNT: How you fight here" card and the line about the bell. Staff: `/morningbell step
  FIGHT_RESTLESS`, `/morningbell poke restless` counts one.
- **The graveyard** (`tools/isle/site_graves.py`, marks `graveyard`, `graveyard_gate`, `grave_1..4`): a walled yard of
  8 by 8 on the lawn at x 81..90, z -1..8, y 66, where the lane to the lighthouse passes below the tower: a lychgate
  onto the lane, four graves, a tomb chest under the spruce, a low retaining wall towards the shore. Built in
  `after_flora` on the finished ground, so no tree of the island moves. The lesson trail walks the lane out and back
  from the ring (`layout.GRAVES_SPUR`).
- **A live isle is patched, not swapped**: `tools/isle/graves_cells.py` prints the 222 cells as
  `x y z before after` for a deploy bundle's `cells.txt` (same way as the masons' lodge, round "mbevening": each cell
  is set only while it still holds what stood there before) and writes `isle/graveyard.json` into the Tutorial jar:
  the marks and the way, which `Marks.adopt` adds while the world's `isle.json` does not know them. Until the lychgate
  stands (`Graveyard#open`, looked for every half minute), the lessons go from the dash straight to the Flat as before.
- **Texts**: the "golem" of the drill is the "dummy" / "Puppe" everywhere, the hints name the ring instead of the
  attack bar. Old Clanger already speaks the drill's language (yellow "!", red "!!", full swings); nothing of his
  changed.
- **Deploy** (needs Robb's typed go): the served pack first (carrier glyphs; together with the Lull Drill's sprite),
  Items on the six MMO backends, Tutorial on mmo-t and mmo-r, then the cells on mmo-t.
- **Open**: walk it. How hard a T1 zombie hits a recruit in stone armour, whether four are the right number, the
  ring's size against the vanilla attack indicator at other GUI scales, the dummy's look in motion.

## Lullveins package 3: Kalle's chain shaft (2026-12-04, live since 13:10 CET, the shaft stands since about 13:17 CET)

The plan's third package (Robb 2026-12-03): the way down belongs on the Mining Isle, not behind a command. Mining
only, compiled, German overlay check green, nothing tested in-game.

- **`LullShaft`** (package `lullveins`): a timber headframe over a shaft mouth, a winding wheel on top, a cage on a
  chain, two lanterns, amethyst at its feet and a plate ("Kalle's Chain Shaft / Down to the Lullveins / Mining 30").
  All display entities like the isle's other set pieces (`MineProps`), no block is placed. Footprint about 4 x 4
  blocks, 6.5 high.
- **The ride**: whoever stands in the cage for under a second is wound down: Kalle calls up (action bar), the wheel
  turns, the cage sinks into the mouth, the view goes dark, and they arrive on the Kernring exactly like with
  `/lullveins` (`Lullveins#enter(Player, Location)`; the same gate: `open` and `min-mining-level`). One rider at a
  time; stepping out while it goes sends the cage back up empty. Someone who is turned away is told why once and
  not asked again until they have stepped off.
- **Back up**: `/lullveins leave` and Kalle's "Back to the surface" bring a rider to the foot of the headframe
  (two steps out of the cage), not into the cage.
- **Where it stands**: `shaft` in `lullveins.yml` (world, x, y, z, yaw = the way out of the cage). Admin:
  `/lullveins admin shaft` (stand on the spot, look the way people walk out; quarter turns), `shaft remove`,
  `shaft status`; `/lullveins admin status` names it too. Works on every server that has the spot's world, whether
  or not the sphere is hosted there (a server that does not host it sends the rider over). No spot: no shaft.
- **The default spot** (2026-12-04 afternoon, branch `claude/chain-shaft-spot`): `shaft-isle: "18.5 90 590.5 180"` in
  `lullveins.yml`, the middle of Lantern Row's square on the Mining Isle (on the tuff inlay at the end of the street
  from the north, way out to the north, the big house behind it). Chosen from a read-only survey of
  `Mining-Eldervale-Island.schem`: a 7 x 7 field (x 15..21, z 587..593) that is level at y 89, paved, with open sky and
  nothing of ours on it; lanes of five and six blocks stay free to the west (the porch door) and the east. The default
  counts only where the Lullveins are hosted and the isle is (mmo-r); a hand-placed `shaft:` section wins, and
  `shaft remove` empties the default too. The survey script is on the never-merged branch
  `claude/shaftspot-survey` (`deploy/shaftspot/survey.py`: free flat spots, top-view windows and block boxes of the
  schematic as text; the schematic itself lies only in the FAWE folder on mmo-r).
- **Still closed**: `open: false` stays; `/lullveins admin open` lets everyone with Mining 30 in.
- **Live** (round `chainshaft`, 2026-12-04): Mining `6f70772c` on mmo-t, mmo-r, mmo-c and mmo-m since 13:10 CET
  (from main `fb73d5b5`; rollback bundle on the never-merged branch `claude/chainshaft-deploy`, `deploy/chainshaft/`).
  The shaft stands on mmo-r at `18.5 90 590.5` (53 display entities counted over rcon); nobody has seen it in-game yet.
- **The lesson of that round**: after the restart the shaft was not there. `getString("shaft-isle", "")` returned the
  empty fallback, because Bukkit skips a configuration's defaults when a fallback argument is passed, and the key
  existed only as the jar's default: `copyDefaults` had written it to the file, but the loaded configuration did not
  hold it as a set value. `/lullveins admin reload` (a second read of the file) drew the shaft. Fixed in the code
  (PR #283, live with Mining `55da3cae` since 14:05 CET): a key that relies on the jar's default is read without a
  fallback argument.
- **Open**: whether the square is the right place (one command moves it); the ride's timing and the headframe's size
  seen in-game.

## Brann's forge house (2026-12-04, live since 14:05 CET)

The open point of the isle forge (Robb's plan, 2026-12-03: "its own building up top by the path, in sight of the
Landing"). Mining only, compiled, German overlay check green, nothing tested in-game.

- **Where the forge really stands** (read from mmo-r, 2026-12-04): the anvil block at `51 90 499` (Items
  `blueprint-forge.yml`), a small frame of blocks round it, Brann at `53.5 90 500.5` looking west at it
  (`forge-site.yml`, `mine-cast.yml`). The plaza south of the Landing is level at y 89; the bank rises one block to
  the west (x 49 and less) and the south (z 502 and more), a tree stands at `46 499`, the cliff edge runs at x 59.
- **`MineProps.Piece.FORGE_HOUSE`** (`forge-prop.house`, default `51.5 90 499.5` = the anvil's block at the feet): an
  open smithy of display entities like the isle's other set pieces, no block is placed. Four spruce posts 6.7 apart,
  eave and tie beams, a slate roof of stair displays (four courses a side, ridge north to south over the anvil, eaves
  at 3.2, ridge at 5.4), a hearth with glowing coals and a chimney through the roof on the bank in the north-west
  corner, bellows that breathe, a quench trough and a smithing bench with ingots on the bank at the back, two lanterns
  and the sign "Brann's Forge" on the gable that faces the Landing. About 100 display entities. Open to the north (the
  Landing) and the east (the path); the bank is its back and side wall, so it is built for this one corner and does
  not turn.
- **Where it shows**: with no `forge-prop.house` line the default counts only where an anvil block stands at that
  spot (the isle's server; a server that carries a copy of the config draws nothing). `/mineisle dev
  prop:forge_house` moves it to where one stands, `props:rebuild` redraws it.
- **Life**: while someone is within 48 blocks the bellows pump, the coals flicker, a small flame and chimney smoke
  rise; faster while a blueprint ritual or a Mark roars.
- **Live** (round `forgehouse`, 2026-12-04 14:00 to 14:05 CET): Mining `55da3cae` on mmo-t, mmo-r, mmo-c and mmo-m
  (from main `d8cd3caf`, which also carries the chain shaft's read fix; before: `6f70772c`). No player online, clean
  boots, no stack line at de.aetherion. On mmo-r the block displays within 8 blocks of the anvil went from 11 to 108
  and the text displays from 4 to 5; the chain shaft kept its 53 parts through the restart. Rollback bundle on the
  never-merged branch `claude/forgehouse-deploy` (`deploy/forgehouse/`).
- **Open**: seen in-game by nobody yet (proportions were checked in a block preview against the schematic's
  terrain only); whether the roof sits well under the tree's crown.

## Recipe Book: all armour under Armor, one shelf per skill (2026-12-04 afternoon, cloud session, live since 14:59 CET)

A small point of the playtest plan (David, 2026-12-03: armour as one category, sorted by skill; it makes the skill
pages shorter). Items only, nothing tested in-game.

- **Where a recipe is filed**: `RecipeCategory.shelf(id, registered)`, applied in `RecipeDefinition`. The 100 armour
  pieces of the five skill sets (`combat|mining|farming|foraging|fishing` + `_helmet|_chestplate|_leggings|_boots`,
  tiers I to V) and the four diving pieces now stand under **Armor**, whatever category they are registered with in
  `RecipeRegistry` (the registrations are untouched). The catcher set stays with the Aethermobs, whose category has
  its own lock. Recipes, unlocks and ids do not change, only the page a recipe is found on.
- **Armor has shelves** (`RecipeBookGUI`): six tabs in the top row round the header (slots 1, 2, 3, 5, 6, 7; page
  layout `ManagerChrome.Page.RECIPES_SHELVES`): Everyday (Simple, Rotten, Bone, Webweave, the four one-off pieces in
  one column), Combat (I to V, Ironhide, Healer), Mining, Farming, Foraging, Fishing (I to V and Diving). Every shelf
  starts a page (today each is exactly one page); a set is a column, helmet to boots, tiers left to right. The open
  tab wears gold; the page buttons still turn through all shelves.
- **The lesson's ring** follows by itself: the index rings Armor when the wanted recipe is an armour piece, and
  inside Armor the tab of its shelf rings until that shelf is open.
- **The skill pages** keep tools and specials (the sacks went 2026-12-15). Mining and Combat pack them four to a
  column by tier; Farming, Foraging and Fishing show their set tools in a row. Their header says where the armour
  went.
- **Temper swings** (Quests, same branch; the plan's point "he visibly works the anvil"): `ForgeScene.play` takes a
  `strike` callback, and `MountChain#forge` lets Temper's arm come down on each of the four blows
  (`LivingNpcLife#strike`, a swing that ignores the talk lock and the greeting's gap). The horseshoes are still an
  iron nugget with a name; their own texture needs a pack swap and is not in this branch.
- **Open**: seen in-game by nobody; whether "Everyday" should come first (it holds the Simple set a newcomer makes
  first).
- **Live** (round `smallpoints`, 2026-12-04 14:50 to 14:59 CET): Items `50b9594f` and Quests `308e95ef` on the six MMO
  backends.

## Three more hands at work on the Mining Isle (2026-12-04 afternoon, cloud session, live since 14:59 CET)

A small point of the playtest plan (Robb, 2026-12-03: more working NPCs on the isle, in the style of the crew and
the cart driver). Mining only, nothing tested in-game. They stand at the three things that went live the
same day, so those places are not empty.

- **`MineCrew`** got three members and three ways of working (`Style.PUMP`, `GREASE`, `WASH`; a `reach` is an arm
  swing with the work's sound, no rock face needed). Like Bors, Edda and Jory they work only while somebody is
  within 40 blocks, greet within 5 blocks (4 min cooldown) and give a tip on right-click, English and German.
  - **Pip**, Brann's bellows boy, in the forge house (`mine-scenes.crew.pip: "51.5 90 496.9 90"`, facing the bellows):
    a pull every second, a breather after eight. Empty hands (`Member.bare`). Tips: blueprint tools and Upgrade
    Stones at the anvil, the five Marks, Brann's wares page.
  - **Marta**, who keeps the chain of Kalle's shaft, east of the headframe on Lantern Row's square
    (`marta: "21.6 90 590.5 90"`): two strokes with the brush, a tug at the chain. Tips: the shaft leads to the
    Lullveins, stand in the cage and hold still, Kalle decides who rides (true while the sphere is closed and
    after), where you step out coming back up.
  - **Hanne**, who washes ore at the basin east of the square (`hanne: "27.5 90 585.5 -90"`, on the ground at the
    west rim, facing the water; the rim there is stone bricks with a slab on top, so her pan sits on the coping):
    three swirls of the pan, now and then a glint. Tips: deeper is better, Ilse buys crystals, Otto's contracts, no diamonds on
    the isle and emerald deepest.
- **Skins**: `mine_pip`, `mine_marta` (slim), `mine_hanne` (slim), painted by `docs/npc/skins/paint_skins.py
  --modules` (the other skins come out byte for byte as before), signed on first start like the rest.
- **Moving them**: `/mineisle dev scene:<pip|marta|hanne>:here` (the command now takes every crew id from
  `MineCrew.ALL`).
- **Open**: the three spots come from the schematic's survey and the forge house's plan, nobody has stood there
  in-game; Pip's pulls are not tied to the bellows' own breathing.
- **Live** (round `smallpoints`, 2026-12-04 14:50 to 14:59 CET): Mining `5862d7a0` on mmo-t, mmo-r, mmo-c and mmo-m.
  Before the round the three spots were probed on mmo-r: ground solid, body space free (a plant at Hanne's feet).

## Kip's ore line is a ride (2026-12-04 afternoon, cloud session, live since 15:37 CET)

A small point of the playtest plan ("Kips Lorenstrecke als Fahrt, die man selbst nehmen kann"). Mining only
(`isle/KipLine`, a dismount listener in `MineScenes`), compiled, nothing tested in-game. No pack change, no config
key, no block touched.

- **Hop in**: right-click Grumble while she stands empty at the face (Kip digging, walking to or from her, or before
  the load shows). The player sits in the tub on an unseen marker stand (tagged like the line's props, never saved),
  a little behind the middle and sunk into the box (`SEAT_BACK` 0.22, `SEAT_UP` 0.56). Kip grumbles, puts the pick
  away and pushes: no load is rolled, no cargo call, no thanks or streak for this trip.
- **The points decide**: at the switch the lever sends the rider straight on to the ore bin or round the bend to the
  spoil heap, and Kip says which. While somebody sits in her the tub's own click box is gone, so the rider can throw
  the lever in passing (about two blocks from the track, a couple of seconds of reach); anybody else can as before.
- **The end**: Grumble tips and the rider hops out forward (a small push, about two blocks: into the bin or onto the
  heap), with a line from Kip. Then she is pulled home as always.
- **Climbing out**: sneak anywhere on the way; Grumble goes home empty. The same when the rider logs off or is
  taken away. One rider at a time.
- **Finding it**: every second click on Grumble while she cannot be boarded, and one of Kip's own lines, say how.
- **Open**: seen in-game by nobody (how the player sits in the box, the hop at both ends, the lever from the seat).
- **Live** (round `ridehoof`, 2026-12-04 15:28 to 15:37 CET): Mining `ab9e5a39` on mmo-t, mmo-r, mmo-c and mmo-m.

## Temper's horseshoes have their own look (2026-12-04 afternoon, cloud session, live since 15:37 CET)

A small point of the playtest plan (the horseshoe scene: until now the Iron Horseshoes were an iron nugget with a
name). Pack + Quests, compiled, nothing tested in-game.

- **The sprite**: `AetherionItems/tools/gen_quest_items.py` draws a 32 px horseshoe (arch up, three nail holes a
  side, heel calks) to `assets/aetherion/textures/item/quest/horseshoes.png` with its model, and writes
  CustomModelData `8611` on `minecraft:iron_nugget` into `gui_icons.json`. `build_served_pack.py` copies the two
  `item/quest` folders.
- **The item**: `MountChain#horseshoes` sets the code (`CMD_SHOES`), so the shoe on Temper's anvil, in the bag and
  at the stable shows the sprite. Horseshoes forged before stay a nugget and still count (the stable checks the
  item's mark, not its look). Without the pack the item is an iron nugget as before.
- **Open**: seen in-game by nobody.
- **Live** (round `ridehoof`, 2026-12-04 15:28 to 15:37 CET): served pack `659b7fd6`, Quests `491a0a1d` on the six MMO
  backends.

## Jump pads: one fixed arc (2026-12-04 afternoon, cloud session, live on mmo-r since 17:17 CET; the flatter arcs since 17:40 CET)

Robb after the playtest (2026-12-04 15:27 CET): the pads should work like Hypixel's, step on and be sent to the next
island in one smooth arc. Ours shot the player far up, moved oddly forward and could be steered the whole way, so
coming back from the Mining Isle one could walk onto the hill above the mine instead of landing down at it.
AetherionHub only (`pad/IslandLaunchPads`), compiled, nothing tested in-game. No config key changes.

- **The ride**: a pad with a `target` seats the player on an unseen marker stand (tag `aetherion_pad_seat`, never
  saved) and the server moves that seat along a parabola from where the player stood to the target, one step a
  tick. Nothing can be steered, sneaking does not climb out, and at the end the player is set down exactly on the
  target, looking the way they looked. The player is turned to face the target at take-off.
- **The arc**: straight over the ground, `4 * h * u * (1 - u)` over the line between pad and target. `h` starts
  gentle (16 % of the way, between 6 and 30 blocks) and is measured once per pad against the terrain five seconds
  after the plugin starts (or at the first launch): while a sample of the way sits in something solid, the next
  arc is tried, 3 blocks flatter, 3 taller, 6 flatter, 6 taller and so on (never under 6, up to 96 over the gentle
  one); the log names each pad's arc, and warns when none clears.
- **The speed**: 1.4 to 3.2 blocks a tick along the ground, about 95 ticks for a way between 133 and 304 blocks
  (Origin to the Mining Isle, 180 blocks: under five seconds); longer ways take longer at 3.2.
- **What the old keys do now**: `arc-height`, `boost-ticks`, `horiz-speed` and `velocity` only shape the plain push
  that is left for a pad without a target, or when the seat cannot be taken. Live configs need no patch.
- **Kept**: the stamp lock, the cooldown, "step off the landing pad first", no pad for riders, no fall damage
  after landing, Origin's skyway card and discovery.
- **Not changed**: Origin's scripted flights (`origin/OriginFlight`: the two long skyways and the glide rings) still
  push the player with a velocity every tick. If they feel as rough, they can ride the same seat.
- **Live** (round `padarc`, 2026-12-04 17:08 to 17:17 CET, Robb's line "go live pads."): AetherionHub `949aa401`
  (was `58fa16c3`) on mmo-r only (the hub runs its own Hub build with the island pads off). One player was online
  and got the countdown; boot clean. Rollback: `rollback.sh --all` in the staging folder `padarc-20261204-1545`.
- **What the first live version got wrong**: its search only went up from the gentle arc, in steps of 6. The log
  at start: `origin_to_forage` and back 20, `origin_to_farming` and back 29, `origin_to_fishing` and back 30,
  `origin_to_mining` 59, and `mining_to_origin` 119 with "no arc clears the terrain". So the very pad Robb named
  shot its rider high again.
- **Why, measured** (read-only: `deploy/padsurvey/survey_pads.py` on branch `claude/padsurvey`, never merged; it
  reads copies of the world's region files on Robb's PC and flies the plugin's curves through them): a rim of
  trees on the Mining Isle (leaves from y 94 to 107, some 20 to 50 blocks before the pad) stands in the gentle arc,
  and a stone-brick arch stands over the Origin pad (y 61 to 63, six blocks of room under it), so every arc tall
  enough to clear the trees comes down too steeply for the arch. Under the trees the way is free.
- **The fix** (PR #291, live on mmo-r since 2026-12-04 17:40 CET): the search order above. Against the same region
  files it picks 11 for `origin_to_mining` (clear: 11, 59, 62) and 17 for `mining_to_origin` (clear: 14, 17): the
  rider leaves the Mining Isle almost level under the trees and comes down into the arch at about 30 degrees. The
  other six keep their arcs. The survey guesses which blocks let a player through by name; the plugin's own log at
  start is what counts, and it agrees: the Hub jar `8abe2e91` came to mmo-r with round `minetest1` of the mining
  test fixes (built from `main` `ae5829bb`), and the log at 17:40:11 CET reads `origin_to_mining` 11,
  `mining_to_origin` 17, forage 20 and 20, farming 29 and 26, fishing 30 and 30, with no "no arc clears" line. The
  staging folder `padflat-20261204-1729` on the server holds an older build of the same fix and was never run;
  leave it unused.
- **Open**: seen in-game by nobody (how it looks to others that the rider sits, how the low flight under the trees
  feels, GrimAC on mmo-r with a seated flight). If the flight to the Mining Isle should rise more, the trees on
  its rim have to go; that is Robb's call.

## Mining test round 1: quiet chat, every isle NPC in the bubble (2026-12-04 evening, cloud session, branch `claude/mining-test-round1`, NOT live)

Robb's in-game run of the Mining strand (2026-12-04 17:07 CET, long list with four screenshots) plus the findings in
`audit/mining-done/BEFUNDE_MINING_2026-12-04.md`. Round 1 of four; compiled, nothing tested in-game.

- **Chat spam out**: the combat tip block on the first troll hit (only the parry line over the hotbar; `/combat`
  keeps the full text), the tempo line over the hotbar on every weapon switch (tempo is an item stat), the
  wrong-tool line, the unlock toast's chat line, "New to Origin? /origin", Origin's new-area / skyway lines, the
  Mining Eldervale arrival title and chat, Crystal Finds (one card under the compass), Stonejaw and isle events
  (over the hotbar). Old Wick never talks in chat for bubble players (`MineCast.far`: over the hotbar; classic chat
  players still get chat).
- **One talk model on every isle**: Mining, Farming, Fishing, Foraging and Origin's cast talk in the TalkAccess
  bubble; their board is one chip away; ambient barks over their heads, never chat. The four `TalkDesk` copies are
  identical again. Old Wick's loop and Kalle's dialog stuck after one choice: the Core FancyBody bridge handled a
  click the Quests paged talk had already used (`FancyBody.consumeClick`), and a running script is held 30 s.
- **Maren and Wick**: Maren (`eldervale_welcome`) retires once Mining moved Old Wick onto her spot at the landing
  (`mine-cast.yml` `wick-landing: true`; `npc/LandingMerge`). Wick calls new arrivals from there in his bubble.
- **Amethyst leftovers**: the Amethyst Mines guide NPC is retired (`npc/RetiredNpcs`), Prospector's Flare and the
  Assay Plate name the Mining Isle and the Lullveins, no amethyst contracts or menu lines, `/amethyst` for players
  says the shaft is Kalle's now, Heartstones come from the Undercroft. (`/amethyst` itself is gone since the 2026-12
  cleanup.)
- **Strand hint (top right)**: on the isle it first points to Otto until the player talked to him, then shows what
  the Diamond Mining Pickaxe needs (the contracts are named as separate jobs); M1D says "anywhere" on the isle; a new
  last step M8 points to Kalle's Chain Shaft on Lantern Row after Mining 30 (spot `chain_shaft`; done once the
  player was down there, skipped while the Lullveins are closed to them); off the isle the hint names `/mining`.
  New Core API defaults: `MiningAccess.metIsleNpc`, `lullveinsOpenFor`, `knowsLullveins`.
- **Other**: "Aetherion Level" is "Level" everywhere (Aetherion bosses and pets keep their name); Ilse's Sell sells
  Rough specimens on a click, everything only on a second shift-click; Brann says diamonds only grow in the
  Lullveins; the Canopy Cleaver's blueprint drew the axe itself (its model used `canopy_cleaver.png`), now its own
  parchment (`build_served_pack.py` copies the png and model, needs a pack swap).
- **Needs**: Core, Items, Quests on the six MMO backends (the hub keeps its Core), Mining on mmo-t/r/c/m, Hub on
  mmo-r, Farming/Fishing/Foraging where they run, Guilds on mmo-i (Level text only), and the pack swap.

## Mining test round 2: guidance you can see (2026-12-04 evening, cloud session, PR #294, live since 18:46 CET)

Robb's Mining-strand report of 2026-12-04 16:07 UTC, second batch. Round 1 is live (see "Live plugin builds").

- **Recipe Book, Mining:** one family per row (pickaxe ladder; compressed then compacted tools; other set tools; the
  rest), columns read top to bottom (`RecipeBookGUI.miningRows`).
- **The Journal calls from the hotbar:** while a lesson or a quest tip wants the Journal, the book in slot 8 wears a
  breathing gold ring (pack: `journal_call_{worn,bound,aether}`, CMD 7910 + cover stage; `AetherionManagerListener.syncCalls`).
- **Magenta ground arrows to every hint** (`Quests ui/HintTrail`): on by default, `/arrows` (`/pfeile`) or Journal
  Settings › Ground arrows switches them per player (PDC `aetherionquests:hint_arrows_off`). A feature's own route
  (key without `hint:`) always wins. Lullveins: arrows and a top-right card lead to Ysolde until the player talked to her.
- **Lex spheres stack** onto the spheres already in the bag (`BetaSphereManager.freshen`).
- **Horse item = Temper's horseshoes** (IRON_NUGGET CMD 8611, old saddles convert on use); the horse fades in over 14
  ticks instead of growing out of the ground.
- **Smaller charms in the hand** (`build_served_pack.charms_in_hand`).
- **Pet Biscuit:** four wheat in a square (AetherMobs recipe `pet_biscuit`, COOKIE, +120 pet EXP). Hob keeps six ears,
  the player keeps four and bakes it once before feeding the pet (Recipe Book call + ghost recipe). Breaking the
  village gardens on Morningbell says why it is refused.
- **Booster sockets:** the call ring sits on the gear in the player's own inventory that takes a carried booster;
  with a piece on the seal it moves to the fitting boosters and the first free socket (kit glyphs `0xE4C6..0xE4C9`,
  only under six-row chests; `ChromePage.playerSlot`).
- **Teleports page** is a list (icon and name per line; left page Harbour, Ore Ridge, Mines, Clucksworth,
  Borderlands; right page Capital, Colosseum, Foraging, Farming, Mining Isle; font `aetherion:jrn_line_0` for row 0,
  `JournalPage.Leaf.line`). Each place names its shortcut; a newly unlocked teleport names its command over the hotbar.
- **`/goto <name>`**, aliases `/gotootto`, `/gotobrann`, `/gotoilse`, `/gotonan`, `/gotowick`, `/gotohollis`: in front
  of an isle person the player has met (Mining).
- **Pocket Press** (`charm_press`, compressed cobble + coal + copper): compresses only; the Pocket Forge is made round
  it (no vanilla blast furnace any more). Full pockets of raw resources point to the Press, at most every 12 minutes.
- **Place plate top right:** owners name their places first (`AreaService.placeNamer(owner, fn)`); Mining Eldervale
  shows its district, the depth band below the surface, else "Mining Eldervale"; the Lullveins world "Lullveins".
- **Crafting table:** a lesson's wanted recipe appears see-through in the grid (`Core GhostRecipe` via ProtocolLib's
  place-ghost-recipe packet); the vanilla recipe book shows our recipes only (vanilla ones are un-learnt on join and
  not learnt again, except planks, sticks, crafting table, torch, chest, ladder).

Needs a pack swap (call covers, ring glyphs, `jrn_line_0`, charm hand transforms) and Core, Items, Quests, Mining,
Hub, Aethermobs, Tutorial on the MMO backends. Not tested in-game.

## Mining test round 3: the isle's set pieces and the specimen clutter (2026-12-04 evening, cloud session, PR #295 + #296, live since 19:11 CET)

Robb's Mining-strand report of 2026-12-04 16:07 UTC, third batch. Round 2 waits for Robb's typed go.

- **Deep Forge gone:** the old set piece and its place name (`MineDistricts.RETIRED`); the forge burst comes from
  Brann's forge house. Forge coals and Pip's lava light by brightness only, no glowing outline through walls.
- **Strike Rhythm** is a small HudTop card (`StrikeRhythm.paint`): "⚒ Strike Rhythm N" or the tier with its Fortune,
  and the chain as "Copper in a row 3/8" (DE "am Stück"). The lesson bar takes its place while it is up.
- **Specimen Satchel** (`isle/SpecimenSatchel`): every Crystal Find goes into a satchel on the Mining profile while it
  has room (135; YAML key `satchel`, base64 item bytes, travels with the character). `/satchel` (`/specimens`), the
  Mining Journal and Ilse's Specimen Cabinet page open it; click takes one out, shift-click stores one, "Store all".
  Ilse's sale, Otto's specimen contracts, Nan's broth and Brann's costs count and take from pockets and satchel
  (`MineItems` helpers, `ForemanContracts.sellSpecimens`). T4/T5 crafting still wants the specimen in the inventory.
- **Pocket Press look:** own copper medallion (`tools/gen_charm_press.py`, `minecraft:item/charm_press`; piston CMD
  3203 added by `build_served_pack.press_charm`).
- **Hilde's ring:** a visitor's round with Hilde uses the straw dummy in the middle with the whole pattern (was a
  plain iron golem beside the player); two players' dummies never stand inside each other (`TrainingDummy.clearOf`).
- **Kalle's chain shaft:** the plate is FIXED to the headframe; the rider sits on a seat and sinks 1.45 blocks with
  the cage before the dark (no hopping off); below, `Lullveins.enter(player, exit, true)` puts them in a lift cage 9
  blocks over the Kernring that glides down and lets them out in front of the lift (`LullLift.arrivalStart/arrive`).
  The lift shaft in the Lullveins has a timber scaffold from Hell to Heaven (LullCast group `scaffold`, display
  blocks; skipped where rock is solid; front and back panels leave every stop open).
- **Surveyor desk** reads left to right (blueprint ① → stamp ② → tool ③ with labels), collection centred with a found
  count, the stamp reports over the hotbar instead of two chat lines.
- **Not in this round:** Brann's old stone frame and the hanging anvil round his anvil (51 90 499). The blocks need a
  read-only survey first (`survey.py ... box 46 88 494 56 97 504` on the isle schematic); the swap follows with round 4.

Needs a pack swap (Pocket Press) and Items, Tutorial (mmo-t, mmo-r), Mining (mmo-t/r/c/m). Not tested in-game.

## Mining test round 4: loadouts rebuilt as a wardrobe (2026-12-04 evening, cloud session, PR #297, live since 19:11 CET)

Robb 2026-12-04: "ich will doch nur geil, clean, professionell und zuverlässig das man sets zuweisen und swappen
kann ... wie machts hypixel". `LoadoutListener` is rewritten on Hypixel's wardrobe rule: **every armour piece has one
home** (a set's slots, the body, or the inventory; never two). The old loadouts kept the worn set as a copy in its
loadout and guessed which set was on (worn capture, strip to empty, enforce/reclaim, restore on join).

- Same six columns and button row (chrome `LOADOUTS` unchanged). Button: wear the set (what is worn goes back into its
  set, or into the inventory when it is in no set: needs room); on the worn set: take it off (pieces back into its
  slots); on an empty set while wearing loose armour: that armour becomes the set. The worn set's column shows the
  body's pieces and is locked.
- Slots work like a chest: a piece on the cursor goes in (the stored one comes to the cursor), click picks up,
  shift-click moves to the inventory, number keys swap with the hotbar; shift-click armour in the own inventory puts
  it into the last filled set or the first set with that slot free; shift-click a set's number empties it.
- `loadouts/<uuid>.yml`: `active` names the worn set, whose slots stay empty while it is on; `model: 2`. An old file
  moves over once on join or when the menu opens: the worn set's copy is dropped when it matches the body, else
  nothing counts as worn.
- Death: the worn set is kept like before (back on after the respawn); loose armour follows the server's rules.
  Transfers write nothing back any more (`flushWornLoadout` is empty): the worn pieces travel with the inventory.
- Messages over the hotbar (`ActionBarLane`), no chat. Needs Items on the six MMO backends. Not tested in-game.

## Brann's anvil: a drop hammer instead of the stone frame (2026-12-04 evening, cloud session, PR #298, live since 19:55 CET)

Robb's Mining test: "diese ursprünglichen blöcke mit dem amboss ... ersetze das, durch custom prop schmiede / amboss".
Round 3's survey showed what stood round the anvil at 51 90 499 on mmo-r: two stone-brick pillars a block north and
south of it, a beam four up, a wall cap with two stairs on top, a plinth of stairs and slabs at its feet, and a whole
anvil hanging in it on chains as the hammer (Items' display).

- **The frame goes, once** (`BlueprintForgeStation.clearOldFrame`): only where all eleven stone bricks of the pillars
  and the beam still stand round the anvil, and only with AetherionMining enabled (its forge house stands over the
  anvil). The trim goes only where it is still stone-brick stairs, slab or wall. Every block taken out is written to
  `plugins/AetherionItems/blueprint-forge-frame-removed.yml` (x y z blockdata) so it can be put back by hand. The
  ground under all of it is solid (survey layer y 89).
- **The drop hammer** (displays, tag `blueprintForgeProp`): a stripped-spruce purlin under the forge house's ridge,
  lying on its two gable collars (4.2 over the anvil's feet, 6.7 long), a small pulley under it, a chain, and the ram:
  an iron block 0.56 wide and 0.5 high with a dark basalt cap. The ram rests 2.3 over the feet and strikes at 1.2; the
  chain stretches and shortens with it (interpolated transformation, 10 ticks), so nothing floats. Where an old frame's
  beam still hangs two to four blocks over the anvil, the chain hangs from that instead and no purlin is built.
- The rite (`BlueprintForgeRitual`) is unchanged apart from the wording when no anvil is found.
- Mining: the floating name plate "The Eldervale Forge" over the anvil (piece `FORGEHAND`) is gone; the forge
  house's gable sign names the forge. The four lanterns on chain poles round the anvil stay.

## Round 5: Brann's anvil, old loadouts wiped, the last isle chat (2026-12-04 evening, cloud session, PR #299 + #300, live since 19:55 CET)

From the second code check after the fix rounds (`/mnt/project-files/audit/mining-done/CHECK2_NACH_FIXRUNDEN_2026-12-04.md`).

- **Old loadouts are wiped, not moved over** (`LoadoutListener.migrate`, model 3). The first wardrobe build kept the
  old copy of a worn set whenever its lore differed from the worn pieces (lore is refreshed 20 ticks after join), so
  the set existed twice. Robb 2026-12-04 19:23: "wipe uns doch einfach ... wir sind noch nichmal in der beta". Any
  file older than model 3 is deleted on join (`LoadoutManager.wipePlayer`) and starts fresh; the body keeps what it
  wears. Every join also puts pieces stranded in the worn set's slots (a death off keep-inventory and a restart before
  the respawn) back on the body. Rule from here on: no data migrations before the beta; wipe instead.
- **No "Tour · Next" chat line** after each new face on the Mining Isle (`MineCompass.met`); the whole-crew line goes to
  the action bar. `/mineisle tour` still points the compass.
- **Brann in the forge rite speaks in his bubble** (`BlueprintForgeRitual.brannSay` -> `MiningAccess.forgeSay` ->
  `MineCast.say` for the Forgemaster): bubble near him, else over the hotbar; chat only for classic chat or off the isle.
- **Otto's contracts on the strand card** (`Strands` M3, `MiningAccess.contractsReady`): on the isle, after meeting Otto,
  the card points at Otto as soon as a contract can be handed in ("Otto · 2 contracts ready to hand in", German keys
  `strand.label.m3_ready*`, `strand.status.m3_ready`). Otherwise it stays on the Diamond Mining Pickaxe.
- Already fine on main before this round: the "Isle record!" line for other visitors goes over the hotbar, not chat.
- Still open from the check: the top-right zone names on mmo-r were not checked place by place.

## Place names top right, and /place (2026-12-04, PR #302 + #303, live since 21:36 CET)

The place plate top right (`AreaService.nameAt`, Items) asks in this order; the first answer wins:
1. Drawn places (`PlaceMap`, `places.yml` per server, created on the first save). Circle or outline, optional height
   band; where two overlap the smaller wins, so sub-areas (skill isle corners, rooms) read right.
2. Owner namers: Mining Isle districts (with depth bands), Morningbell, Farming Isle, Fishing Isle (its waters).
3. Area Tool disks (`areas.yml`) and the forage habitats.
4. Dungeons, guild and player islands.
5. mmo-r mainland fallback (Hub `MainlandNames`, 10 fixed circles: Capital, Harbour, Farm, Timber Yard, Ore Ridge x2,
   Borderlands, Shabby Mine, Skyreach Summit, Whisperwood Shrine).
6. "Wilderness".

`/place` (permission `aetherion.dev`): `here` (name + source), `circle <radius> <name>`, `start <name>` -> `point` at
each corner -> `finish`, `undo`, `height <min|-> <max|->`, `cancel`, `list`, `remove <id>`. No deploy needed for new
names. Open: other servers have almost nothing named yet; Farming and Foraging isles have no sub-areas yet.

## The new Mining Isle: a pillar, 300 blocks down (2026-12-04, PR #304, live on mmo-r since 22:17 CET; polish PR #309 live 2026-12-05 01:59 CET)

Robb 2026-12-04 after his test of the bought Mining Eldervale schematic: our own isle, above Morningbell's quality,
going down. It replaces the old isle **in place** in mmo-r's main world (same footprint x -104..198, z 410..710, same
landing, the Origin's pad unchanged); the old isle is gone. Concept doc: "Neue Mining-Insel: Konzept",
https://claude.ai/artifact/GVjuyhwXNawn1VspsFAqRs.

- **Made from code** (`AetherionMining/tools/isle`, on the Morningbell toolkit; its README has the file table, the
  commands and the swap runbook). `pillar.py` builds it, `check.py` proves every place and person hangs on a path,
  `places.py` writes the plugin's config sections from the isle's marks, `export.py` writes the chunks, `swap.py`
  puts them into a live world with a backup and a rollback, `survey.py` reads a server first.
- **Shape:** rim town at y 90 (landing, gate, winding house and Headframe, ring street with Otto's Contract Office,
  the Forge, the Assay Office, the Hearth, the ore yard, cottages), the Terraces (open pit), stations at y 55, 10,
  -35 and -80 (Terrace Station, Galleries, Deep Works, the Undercroft) with the halls Long Cut, Needle Gallery, Great
  Works, Sunder Cut, Rootdeep, Emberseam, then the dark cavern and the floor at y -210 (Last Lamp, Kalle's Chain
  Shaft, Marta). On foot down to the Undercroft (Haul Road), the floor by lift only.
- **World height:** the isle needs the overworld's floor at y -256. The data pack `lullvane-deep-world` in mmo-r's
  main world overrides the overworld dimension type (min_y -256, height 576); it applies to **every** normal
  overworld on that server (`world`, `lullveins`). Other servers are unchanged.
- **Ore:** only in rock faces a player can reach, better the deeper (Terraces coal/copper/iron; S2 halls iron, copper,
  coal, redstone; S3 gold, lapis, redstone, iron; S4 gold, lapis, redstone, a little emerald; no diamond, no
  netherite). Scenery uses no block the plugin pays for (`ores.py` guards it).
- **Lift** (`MineLift`, config `mine-lift`): step onto a stage, pick a stop in a small menu, ride a cage of display
  entities. A stop opens for a player once they rang that station's bell on foot (profile mark `lift_<stop>`); the
  floor opens with the Undercroft's bell. A fall on the isle never kills.
- **Forge:** one real anvil at 110 90 605 under a timber gallows (Items' blueprint forge finds the anvil near Quests'
  `forge-site.yml` and hangs its drop hammer from the first solid block over it). No display forge house on this isle
  (`forge-prop: {}`).
- **Gone:** the schematic paste (`EldervalePaste`, `/veins eldervale`, the auto-paste on start, the `eldervale:`
  config section).
- **Unchanged on purpose:** Items' mob zone and pet habitat "eldervale" (centre 47.5 89.5 563.5, radius 200): hostiles
  only below y 24, which is now the Galleries and the Deep Works.
- **Polish after Robb's first walk (2026-12-05, PR #309, live since 01:59 CET, round 10):** Robb walked the isle
  ("richtig hardcore gut") and named five build points. (1) The Headframe is rebuilt: four legs square over the cage,
  girts, raking braces, two backstays, the sheave (`sheave_wheel` 8457) and the hoist rope (`hoist_rope` 8458) as
  props under a copper hood; a masonry head on the rib, buntons and lamps down the lift's line. (2) The pit walls are
  rough: each step its own outline, rockfall scars with rubble, a soil band, old adits. (3) **The Haul Road was
  broken:** it winds round the shaft more than twice and only the first lap was built, so it ended in the rock at
  depth 104. Every lap is built now, lit every ten blocks, and `check.py` walks to a mark every five blocks of depth.
  (4) No vanilla lantern is left ("alles soll custom props haben"): every lantern block becomes a prop
  (`pit_lamp_hang` 8454, `pit_lamp_stand` 8455, `pit_lamp_stand_soul` 8456), also in the cages of `MineLift` and
  `LullShaft`. (5) Kalle's chain shaft is a real shaft (38 blocks under the pad, which stays whole); `LullShaft`
  finds it and rides the player down in a cage only they see, about seven seconds, before the dark takes them to
  the Lullveins. Also: the waiting cage of the lift no longer stays behind when a ride starts, and Hale, the
  banksman (`MineCrew`, skin `mine_hale`), stands beside the top gate and explains "walk down once, ring the bell".
  None of it seen in the game yet. 36 campfires (chimney smoke) are still vanilla particles.
- **Known and open:** nothing was walked in-game yet (lift, bells, Kip's Siding, mining, the cast). Below the rim the lamps
  and the station bells are the mine's own props since round 9 (PR #307: `pit_lamp_wall` 8452 on the walls,
  `pit_lamp_twin` 8451 on the Undercroft's plaza, `station_bell` 8453 at the four lift stations, `pit_lamp` 8450
  free to use; the town on the rim keeps Morningbell's street lamps); judged from flat previews only, not seen in
  the game.
  On mmo-t and mmo-c the isle's district and footprint code runs although they carry no isle (it did before this
  round too; no NPCs, lift off): the isle should be tied to the server that hosts it. A player who logged out on the
  old isle wakes up wherever that spot is now. `AetherionStressBots` default spots still name old-isle places.
- **Trap found in the rehearsal:** a copy of a backend writes into live shared data unless Core's
  `network.shared-dir` and Dungeons' `remote-transfer.shared-dir` are set to the copy's own folder.

## Robb's third run: a wipe that reaches every backend, the first path, gallop, chest plates (2026-12-05, cloud session, PR #314)

Robb's third full run (his list of 2026-12-05 11:36 CET). Three points he had reported before had not taken; each
had a cause in code, not in the deploy. Nothing of this section was seen in the game: compiled, the German overlay
validated, models looked at in a flat preview.

**Why three earlier fixes did not take**
- **Boat camera in steps.** An entity's yaw and pitch go to the client as bytes (1.40625 degrees a step). A slow
  pan therefore moves in steps no matter how finely the server writes it. Rule for every film: **slow shots only
  translate; they turn fast or not at all.** `FerryArrival` holds one heading on the byte grid and glides.
- **Old cutscene text.** Films said their lines through the vanilla subtitle. `HudStage.place(player, title, sub)`
  is the place card on top, `HudStage.caption(player, [speaker], text, ticks)` a plate at the bottom of the film
  frame (drawn with the carrier font's existing glyphs; both fall back to the old title where the pack HUD is not
  up). Used by Morningbell's films, the harbour arrival and the Exile ferry. Chat does not show through a film:
  `FilmQuiet` (ProtocolLib) holds system lines back and sends them after it, `FilmQuietChat` takes film watchers
  out of player chat. Switch `hud.film-quiet-chat` (Core, default true).
- **"Pickaxe III" as the capital's first hint.** The player wipe cleaned only the server it ran on:
  `WipeLayout.peerServerFolders()` started from a relative path whose parent is null, so no sibling server was ever
  found, and data in memory on other backends was never touched. A Mining profile on mmo-t came back with the next
  transfer; `SkillRoads.mineOpen` saw a known isle and the strand skipped to M3.

**The player wipe, network-wide** (`de.aetherion.core.wipe.PlayerWipes`)
- A wipe writes a mark for the player into the shared folder (`<shared>/wipe/players/<uuid>`). Every backend
  honours it before that player's next login (`AsyncPlayerPreLoginEvent`, LOWEST, before the character snapshot is
  staged): it runs the hooks plugins registered (`PlayerWipes.register(name, uuid -> ...)`: `items`, `mining`,
  `farming`, `fishing`, `hub`) and sweeps the per-player files of that server, then notes the mark as done in
  `plugins/AetherionCore/wiped/`.
- The wiping server also sweeps the sibling server folders directly (found by canonical path).
- Folders that are links into shared progress are left alone when a wipe is honoured later (a fresh character may
  already have written there).
- **Not covered yet** (small per-player stores without a wipe method): habitat discoveries, crypt discoveries,
  Exile arrivals, isle errands, hub parkour and secrets, the Gnomon journal.
- **Seen, not changed:** the full network `/wipe` (`BetaWipe`) builds its paths the same relative way and has
  probably the same weakness.

**The first path in the capital** (`FirstSteps`, `MountChain`, `Strands`)
- Steps are MEET, HORSE, LEDGER, OPEN: Miss Ledger, Temper, Miss Ledger, then free. Nothing greets by itself at
  landing; the hint points at Miss Ledger.
- Miss Ledger's closing is one line ("every road is open, I would start with Mining"), then the choice. The strand
  computes nothing while the choice is open; the Shaft Foreman is named only after Mining is picked.
- The Shaft Foreman asks for a Mining talent before he hands out the first shift (the Journal rings Skills).
- Once the Mining set is made a note points at Loadouts (flag `strand_loadout_told`).

**NPCs**
- Talk bubbles follow a moving speaker every second tick (`TalkUx`), barks re-anchor every two ticks.
- `TalkAccess.notice(npcId, viewers)`: a gold mark beside the NPC's name for 70 ticks and a soft call of two fixed
  notes from the NPC. Used when Dobb's cart sticks and at Kip's lever.
- FancyNpcs' "You're currently on cooldown" line is off: config `disable_interaction_cooldown_message: true`
  (patched on every server in the round) and `FancyNpcFacade.quietCooldownMessage()` at start.

**Morningbell**
- The Journal's hotbar slot is marked while Oda asks for it. Stone, coal, copper and wheat count what is in the
  bag (heartbeat), not what was broken. Wheat goal: one stack. New step `BAKE_BISCUIT` after `TRADE_HOB`: Hob
  leads through the Recipe Book (shelf, page arrow, entry, Insta Craft). "The Old Graveyard" is a place.
- The ferry's two mooring lines are a bollard and a hanging line each (props; rows of chain blocks before).

**Fight**
- The swing ring shows only for real weapons (`CombatSystem.realWeapon`: our items with damage, vanilla sword,
  mace, trident).
- Straw dummy (`DummyPuppet`, `TrainingDummy`): a held pose before each strike with a coloured outline (gold =
  parry, red = roll away), a white beat at the strike, ten ticks more wind-up, no orb or burst on the puppet.

**Mounts** (`MountService`, `MountType`, Core `RideInput`)
- Gallop: double-tap forward or left-click. A burst for half a second, then the gallop's pace, while forward is
  held and there is breath. Breath comes back at a trot; an emptied mount needs 40 percent back first.
- Per kind: `gallop`, `dash`, `dashTicks`, `stamina`, `recover` (Steppe Horse 1.30 / 1.70 / 10 / 140 / 200).
- The client does not send its sprint key while it sits on a horse, and the XP bar is replaced by the horse's jump
  bar there. So the input is the steering packet (`RideInput`, ProtocolLib) and the display a slim strip under the
  crosshair (`HudFocus`, owner `mount`), shown only while breath is missing.
- No mount hearts: the horse's max health is 1 (under 1.5 the client draws none); it takes no damage anyway.

**Chat**
- Pet treats and pet levels: ActionBar sum and one note per level. Chest refusals: ActionBar.
- Rule from here on: chat is for people and for receipts one wants to read again. A sweep of the remaining plugin
  lines is its own piece of work.

**Exploration chests** (`ExploreChestProp`, `ExploreChestService`)
- Feet, fittings on the corners, a lock plate, a crowned lid. The name hangs on a plate of its own (pack model
  `world/chest_plate`, 8462 on turtle_scute), fixed in the world, facing the way the chest does, lettered on both
  sides, the chest's gem in the crest. The old text that turned with the player is removed where it still floats.
- No vanilla particles: Core `Vfx` burst, spark and pillar.

**Props and pack** (three new codes on turtle_scute: `bollard` 8460, `mooring_rope` 8461, `chest_plate` 8462)
- The hub's lamps are the world props' street lamp (`HubDecor`; `decor-old-lamps: true` brings the old pole back).
- The hub bench (and the island decoration that inherits it) is reworked: leaning back, spindles, crest, cushion.
- `WorldDecor` reads a second list `"ropes"` from `decor.json`: a line between two points, hanging through.

**Open after this section**
- The hub's moon gate at five blocks wide (Robb: the spawn stands on a block's middle, the gate on a seam). The
  stairs, the bridge and the gate of the shrine are all four wide: a rebuild of those three, its own round.
  Surveyed 2026-12-05 (gate plane x -20, opening z -3..2, floor row z -2..1, deck at y 67).


## The private island's start, tidied (2026-12-05, cloud session, thread "Polish the private island start")
Robb's list after his third run. Guilds only (mmo-i), plus one pack change and one Quests config line. Built, not seen in game.
- **Order of the first parts**: Hub, Storage Hut, quarry, belts. After the Hub the tool now holds the Storage Hut
  (`PlacementService.afterBuild` asks `suggested`, it used to jump to the Belt). The forced "Shift + scroll to the
  Storage Hut" lesson is gone (`IslandGuide.lessonPending` is false); the wheel is taught at the Mill step (`millReprise`).
- **Belt and Pick up have their own look**: `AetherionItems/tools/gen_isle_tools.py` (models `isle/tool_belt`,
  `isle/tool_pickup`, `minecraft:string` CMD 8801, `minecraft:flint` CMD 8802, mirrored in `PlacementService.CMD_BELT/CMD_PICKUP`).
  `Part.stack()` is the item everywhere (tool, board rows, kit cards). With the Belt in hand a left-click on a belt takes
  it down (refund); Pick up takes belts and buildings with a left- or right-click (a building still asks once more).
- **Island preview**: each starter model in the gates turns slowly all the way round about its own axis
  (`starter-gates.preview.spin-seconds`, default 45, 0 = the old sway); `StarterPreview.pose` / `fitSpin`. The lean toward the dock stays.
- **Film**: the island bar goes down the moment a landing film opens and stays down (`IslandBar`, `LandingCamera.onOpens`);
  no "Island claimed" chat line, big cards leave no chat summary (`IslandUi.big`), and every vanilla `sendTitle` in Guilds is now
  `HudStage.place` (or the action bar for the Build Tool's part names).
- **Click or sneak (tester Vlad)**: mmo-t closes a big card with a calm left-click OR sneak, mmo-i's Quests config said
  `hud-cards.big-stay-close: sneak`. The round sets it to `both` on mmo-i, so the whole network behaves alike.

**Live (round `thirdrun`, 2026-12-05 13:14-13:26 CET, all seven servers, main 1b504d54):** served pack 8cf85f09 (5530
files), Core 8ae9190d, Items a63ae776, Quests 56683970, Tutorial 14908c9f, Mining a284d299, Farming a9da860d,
Fishing 6ba643aa, Hub e6c15829, AetherMobs b8589b52, Pit e32d4c7d. Rollback `staging/thirdrun/rollback.sh`.

## Robb's third run, round 2: one display language, no chat, what really moved the camera (2026-12-05, cloud session)

Robb and a friend tested round `thirdrun` the same hour. Several fixes had not landed for the third time. This time
the live servers were read first (three read-only surveys, `deploy/thirdrun-survey2..4` on branch
`claude/thirdrun-survey2`), then the code was changed. Nothing of this section was seen in the game.

**Standing rules from this round (Robb, 2026-12-05)**
- **One display language.** No vanilla title or subtitle anywhere. A headline is the place card
  (`HudStage.place`), a spoken or told line is the caption plate (`HudStage.caption`), talk is a bubble, results are
  cards and notes. New code never calls `showTitle` / `sendTitle`: it calls `HudStage.title(...)`, which routes a
  title to the card and a lone subtitle to the plate (pack art in another font still goes out as a title).
- **Chat is for people.** No NPC line, quest status, quest-done, craft or level message in chat. Something an NPC
  says where no bubble can carry it goes through Core `Spoken.line(player, speaker, text)` (a queue on the caption
  plate, waits while a film runs).
- **A fight's tell is one signal everywhere:** the answer's colour means "get ready" (yellow parry, red roll),
  bright green on a dark plate means "now" (`TrainingDummy`, the crab `Boss`, `BossTells`).
- **Arrows only where nobody finds the way alone.** Gathering ore in a mine has none.

**What the live logs showed (verified)**
- Boat film on mmo-r: the server logged "moved too quickly" for both testers during `FerryArrival`. That line only
  exists when a client sends its own movement, so the clients were **not** spectating the lens; the server dragged
  the free player after it and snapped it back every ten blocks. That was the stepping. (The byte-grid theory of
  PR #314 explains a slow pan, not this.) Why the client lost the lens is not known.
- ProtocolLib works on the six MMO servers (its start-up stack is one Paper remapper WARN). Not on the hub.
- `paged-talk.enabled` and `hud-cards.enabled` are true on all six; `hud-cards.big-stay` was set on mmo-t and
  mmo-i only, so elsewhere a mining click closed a big card.
- The Surveyor's table never stood: "no free spot in front of or beside him" at both starts (mmo-r). The model is
  in the served pack.

**Camera** (`CineCam`, `CineCamGuard`, `FerryArrival`, `Scenes`)
- `hold()` checks every tick that the viewer stands on the lens; any other place is a stray. The lens is sent
  again every 10 ticks while a white sheet is up, and at once (at most every 20 ticks) after a stray.
  `CineCamGuard` cancels the client's attempt to stop spectating while a film holds.
- One log line per film: `[Proof] film <name>: client stayed on the lens | client LEFT the lens, N stray moves, sent
  again M times`. Read it after the next test before claiming anything.
- The boat shot is one rigid offset behind the boat (`rig`), no rise. White comes as `cam.fadeWhite(ticks)`.

**Titles and chat**
- 152 title calls in all plugins (SamuraiBoss too) go through `HudStage.title`. `HudStage.place/caption` no longer
  fall back to a vanilla title (ActionBar where the pack HUD is not up). The film mode of the status panel draws
  the place banner.
- 76 NPC chat lines in about 50 files go through `Spoken.line`. Quests: no chat copy of a bubble, no quest accepted
  / progress / ready / complete lines, reply chips not mirrored (`talk-ux.replies-in-chat`, default false), no talk
  log row (`paged-talk.log-in-chat`), no card summary (`hud-cards.summary-in-chat`). Vex's key line is over the
  hotbar.
- Core `ChatGate` (ProtocolLib, `hud.chat-gate`, default true): a system chat line reaches chat only within three
  seconds of a command the player ran, when it is clickable, when it is the game's own (translatable), or when it
  holds an allowed piece (`hud.chat-gate-allow`). Everything else is told on the caption plate and logged once as
  `[Proof] chat>plate <player>: <text>`: that log is the work list for the lines still to be moved by hand.
- Big cards stay until the player sneaks, by default (`hud-cards.big-stay`, `big-stay-close: sneak`).

**Journal** (`AetherionManagerListener`, `JournalMenu`)
- **Item loss fixed:** a cancelled click on the Journal's slot ran `restore()`, which cleared the cursor whatever
  it held. It now clears the cursor only when the Journal itself is on it.
- The book opens on the chapter of a lesson's tile, else on the page it was left on, else Today.
- Oda's step calls the book through its own highlight (`JournalCall("JOURNAL", ...)`); the arrow over the hotbar
  is gone.

**Mining strand** (`Strands`, `MineWay`, `SkillMenu`, `NpcProps`)
- Order: shift (M1A), Mining Armour and Survey Token (M1B), Loadouts (new M1L: the page opened once, flag
  `strand_loadout_seen`), Mining Pickaxe 2 (M1P), booster (M1C), trolls.
- `MineWay.target` is the mine's mouth from outside and nothing inside; the hint card stays without arrow.
- The foreman's talent step names its skill (`JournalCall` focus `MINING`): the Skills page opens on Mining, rings
  only Mining's talents (or the Mining tab), plain slots otherwise, and swaps the last other talent out when no
  slot is free.
- The Surveyor's table tries more spots, a step up or down, and at last a spot with room for its middle only.
  Log: `[Proof] Surveyor's table stands at ...`.

**Mining Isle** (`MineLesson`, `StrikeRhythm`)
- Old Wick teaches in three steps, each said when needed: power (his first talk), rhythm and the bar under the
  crosshair ("Show me how."), the find when a series ends (on Steady Pick, on the caption plate). The closing names
  what comes next in order.
- The rhythm meter under the crosshair also runs during the lesson (it was held back there).

**Fight** (`TrainingDummy`, `DummyPuppet`, `Guard`, Tutorial `Director`, `Boss`, BossEngine `BossTells`)
- The "now" beat comes 10 ticks (jab) and 12 ticks (slam) before the blow instead of 4 and 8; on bosses 9 and 10
  instead of 5 and 8. The mark turns green on a dark plate, grows, and on the dummy names the player's own keys.
- On the lesson's straw dummy a guard raised anywhere in the beat counts as the clean parry.
- No instruction bar under the crosshair in Hilde's drills.

**EXP** (the account level; `SkillService.addBonusXp`)
- Morningbell: 20 per lesson step, 40 per talk step, once each (`Director.stepExp`). Every skill level: 20
  (`SkillService.SKILL_LEVEL_EXP`, a row on the level card). First craft of an item: 5 / 10 / 20 / 35 / 60 / 100 by
  rarity, with a note under the compass (`FirstCraft`). Craft messages are over the hotbar.

**Mounts**: the horse gallops by itself once forward has been held for half a second (the client sends no sprint
key on a horse, and sneak dismounts); double-tap and left-click still spur at once. Log `[Proof] mount ...`.

**Small**: Morningbell's hidden-chest count comes three ticks after the click (70 before).

**Live (round `thirdrun2`, 2026-12-05 15:12-15:22 CET, all seven servers, PR #316, main 62585890, jars only):**
Core 02c31c09, Items 7f4c5582, Quests 670f5a6c, Tutorial 54bdf0c9, Mining 65b02a3e, Farming 9a816f51, Fishing
603283b9, Hub c48ecad0, AetherMobs a33a4c4b, Pit 66f81c34, Dungeons 49553c6e, Foraging 34202819, Gnomon 24b97610,
Guilds fb4bcbbc, BossEngine d294a3ee, SamuraiBoss 402083d4. Served pack unchanged (bbea1cc6, the island round of
15:07). No rollback; rollback `staging/thirdrun2/rollback.sh`. The chat gate's line stood in the start log of the
six MMO servers, not the hub's (no ProtocolLib there); no Surveyor's table line (his chunk was not loaded).

**Open after this section**
- Read the `[Proof]` lines after Robb's next test (film, mount, chat gate, chat>plate, table).
- The lines the chat gate catches are still sent as chat at their source (about 2,800 `sendMessage` calls, most of
  them answers to commands). Move the ones the `[Proof] chat>plate` log names, after a test produced that log.

## Robb's third run, round 3: the gaps closed (2026-12-05, cloud session)

Robb, after round 2 went live: every point of his lists has to be done before he tests again. Open were the hub's
moon gate at five wide (list 1), the chat net on the hub, a proof that the Surveyor's table stands, and the small
stores the player wipe did not reach. Read first (two read-only surveys, `deploy/thirdrun-survey5..6` on branch
`claude/thirdrun-survey2`: the hub's middle block by block, the blocks round the Surveyor), then built. Bundle:
`deploy/thirdrun3` on the never-merged branch `claude/thirdrun3-deploy`.

**The hub's moon gate at five wide (a world step, no code)**
- Measured: the hub's whole middle (the ring, the shrine with the moon, the gate, the bridge and its deck, the
  stairs, the great arch; x -45..-3) is built round the line between two blocks (mirror z <-> -1-z), so its walk
  was four wide (z -2..1). The spawn (25.5 65 0.5), the plaza, the lawn in front of the stairs and the far west
  sit on a block (z 0). That half block was the "not symmetric" Robb saw.
- The step: everything in x -45..-3, y 64..112 from z 0 northwards moves one block north
  (`clone -45 64 0 -3 112 20 -45 64 1 replace force`, 44,247 cells); the row z 0 stays and so stands twice. The
  walk, the stairs and the gate's foot are five wide (z -2..2), the gate's oval seven, all with the spawn's block in
  the middle. Five cells are set by hand afterwards (an arch detail in the shrine, the tip of the great arch). The
  old row z 21 (ground, a few cherry leaves) is gone. Nothing below y 64 moves.
- The Pit config's lines for the moved half move along (`gate_config.py`: `portals.aetherion.max` z 3, the bridge's
  north lamp z 3.5, the floating lantern z 5.5, the duckling behind the gate z 6.5, `guide-path` on z 0.5). The gate's
  runes, ring and the way's arrows are computed from that box and path.
- Checked without a client: `gate.py` reads the region files and compares all 46,354 cells of the band with the
  survey before the step (it only runs on the surveyed world) and with the plan after it; if that check does not
  hold, the hub's region files and config go back by themselves. `rollback.sh --gate` does the same by hand.
- If the hub is ever re-pasted from an old copy: its middle is on block z 0 now; do not move it back.

**Chat net on the hub**: the hub got ProtocolLib (the very jar mmo-r runs, 5.4.0). The Core then installs
`ChatGate`, `FilmQuiet`, `RideInput`, `RecipeToasts` and the heart cap there by itself. The hub has no pack-drawn
HUD, so a caught line is told over the hotbar.

**The Surveyor's table**: `NpcProps` only works out the spot once his chunk is loaded, so a start without players
logs nothing. The round loads his chunk once after mmo-r's start and prints the `[Proof] Surveyor's table stands at`
line. Worked out beforehand from the surveyed blocks: the spot one step ahead and one to his right, on his own
stone step (-79 50 267).

**The wipe's last stores** (`PlayerWipes.register`): discovered habitats (AetherMobs `HabitatDiscovery.forget`),
discovered crypts (Items `CryptDiscoverListener`), Exile arrivals (Core `ExileArrival`), the isle's errands (Quests
`IsleErrands`), the lobby's ducklings and Sky Path times (Pit `HubSecrets`, `HubParkour`). The Gnomon "journal" is a
list of temporary blocks, nothing per player. `/wipe` (`BetaWipe`) and `WipeLayout` take the server's folder from
`PlayerWipes.serverRoot()` (a canonical path; the relative one had no parent, so no sibling server was ever found)
and the shared folder from the Core's own setting.

**Said to Robb as it is**: the sprint key cannot start the gallop on a horse in 1.21.1 (the client does not send
it while riding one); the roll is still Sneak + Jump; the Mining Isle's "overhaul" is Old Wick's lesson, no new
place. Nothing of this section was seen in the game.

**First attempt, 2026-12-05 18:16-18:20 CET: stopped at mmo-t, nothing live.** PR #318 (main 01f83105) held an endless
loop at start: `WipeLayout.sharedRootCandidate` asked `ServerNames.snapshotDir`, which asked it back, on every server
without `network.shared-dir` (StackOverflowError while the Core enabled, so every plugin that needs the Core fell
after it). The round's own check saw mmo-t not come up, put its old jars back and stopped; the other six servers were
never touched, the hub's world step never ran. Fixed in the next PR: `ServerNames.snapshotDir` asks
`WipeLayout.ownSharedRoot()` (the layout's own answer, as before PR #318), and `SharedFolderNoLoopTest` runs that
question with a registered Core (it reproduces the overflow on 01f83105). Lesson: a fake server with a fake `java`
proves the bundle, not the jars; a change on a start path needs a test that really calls it. The rerun stages the
same bundle into `staging/thirdrun3b` (the bundle takes its round name from its folder; `thirdrun3` has a go.log).

**LIVE 2026-12-05 19:04-19:14 CET on all seven servers** (round `thirdrun3b`, main 40d9a33f = PR #318 + the fix
PR #321; Robb's go in the project thread). Read from the round's own log, nothing seen in the game: every server
empty, restarted once, OK, no rollback, no stack line at de.aetherion, only the known Essentials ERROR on mmo-r,
mmo-d and mmo-c. Core 8cb97fa8 (all seven), Items 506f95ec, Quests bee56519 and AetherMobs dc72b623 (six MMO
backends), Pit 10a5a910 (hub). Served pack unchanged (bbea1cc6).
- Hub: ProtocolLib 5.4.0 (mmo-r's jar, ee2e7ab9) is in; the Core's start log says the chat net is on. Eight Pit
  config lines moved. Moon gate five wide: `clone` moved 44,247 blocks in one go (block limit 60000 for it, back
  to 32768 after), 46,354 cells checked against the plan, 0 hold another block, 23 hold the planned block in
  another state (not looked at one by one), all eight look cells right.
- mmo-r: `[Proof] Surveyor's table stands at -79 50 267 (he stands at world,-79,50,266,-51)`.
- Before the start: no `pending-beta-wipe` file in the shared folder's `wipe` directory nor in any server's
  `plugins/AetherionCore` (since PR #318 the Core really finds the shared folder when it loads, so such a file
  would now start a wipe; worth the same look before any later round after a `/wipe` test).
- Backups `backups/thirdrun3b` (50 MB), rollback `staging/thirdrun3b/rollback.sh` (`--gate` | `--server <alias>` |
  `--all`). Output on the PC: `IdeaProjects\_claude_out\thirdrun3b-go.txt`.
- Open: Robb's test; then the `[Proof]` lines (film, mount, chat gate, `chat>plate`) with a read-only survey, and
  the chat lines that log names move to the plate at their source.

## Robb's fourth run (2026-12-06, cloud session)

Robb's fourth test (list in the project thread, 37 points, "high-polish feedback"; he likes the films, Hilde, the
crab, the mmo-r arrival and the Lullveins). Read first: survey 7 (branch `claude/fourthrun-survey`, read-only: logs,
NPC spots, block boxes, Morningbell's ropes, a top-down table of mmo-r's main world), then built. One PR, one live
round (`fourthrun`, bundle `deploy/fourthrun` on the never-merged branch `claude/fourthrun-deploy`). **Nothing of
this section was seen in the game; the isle build and the wall map were made without a picture** (no client jar in
the cloud, so `views.py` cannot draw).

**LIVE 2026-12-06 03:52-04:03 CET on all seven servers** (round `fourthrun`, main ca747eeb = PR #327; Robb's go in
the project thread). As reported from the round's own log, nothing seen in the game: every server restarted once,
OK, no rollback, no `!!` line, no line at de.aetherion in a stack trace or ERROR; only the known Essentials ERROR on
mmo-r, mmo-d and mmo-c and one vanilla "POI data mismatch" on mmo-d. Served pack bbea1cc6 -> 89fd2155 (8 files new,
5 changed, none lost). Core 8cb97fa8 -> e1f59700, Items 77eac2a0, Quests 544ba7f2, Tutorial 966c451e, Mining
5aac5d74, Farming 5f6cefdf, Fishing 2f9b668b, Foraging 36f3fb6d, Hub 94bdda0d, AetherMobs cf28af70, Pit 2534cf4e
(each server only what it loads).
- mmo-r: the isle swapped in place (400 chunks; 422 old props out, 421 in, the wall map kept: `WorldDecor: 422 props
  in 'world'`; `Mining Isle: 22 districts, 6 NPCs placed`). `npcs.yml`: gear trader -16.5 58.4 9.5 -> -21.5 58.0 10.5,
  yaw -90. `world/decor.json`: the wall map (prop 8463). Mining `config.yml`: `mine-lift.rope-top: 116.5`.
- mmo-t: `morningbell/decor.json`: the ferry rope's end [31.0, 65.55, 90.5] -> [32.0, 65.9, 90.5]
  (`WorldDecor: 159 props in 'morningbell'`). No `dobb.skin` was shipped: Dobb has no signed set in the jar.
- The chat gate's start line stands in all seven logs.
- Not in the start logs, they need a player on the spot: `[Proof] stall of gear_trader` (NpcStalls waits for the
  trader's chunk) and the `[Proof] skin ...` lines of Morningbell's cast. Read them after Robb's test.
- Backups `backups/fourthrun` (76 MB), rollback `staging/fourthrun/rollback.sh` (`--all | --server <alias> | --pack`).
  Output on the PC: `IdeaProjects\_claude_out\fourthrun-go.txt`. The bundle's SHA256SUMS listed a stray
  `__pycache__` file of the rehearsal; that one line was dropped on the server before the run (write the sums from
  a clean tree next time).

**One place for each kind of screen info**
- Top left, the status panel: crest with the level, the EXP row; an EXP gain is told beside that row with an
  `EXP` tag (callers no longer write their own "+N EXP" line). The vanilla XP bar is held empty
  (`AetherionXpBarSync`; `hud.vanilla-xp-bar: true` brings the mirror back). The word is `EXP` and `Level`
  everywhere ("Aetherion EXP" is gone).
- Top centre: only a boss or event bar. The permanent objective (HudTop tier PROGRESS) sits under the compass
  (`hud.progress-on-top` moves it back).
- Under the compass: quiet notes (`HudNotes.show/whisper`). A system line the chat gate takes becomes one note per
  block of lines, a repeat is told once in half a minute; the log token is `[Proof] chat>note`. Join and leave
  lines ("+ [Member] name") stay in the chat. Otto's orders stand there as a card once his board was opened
  (`contracts.card-under-compass`).
- Bottom centre: ONE line in the caption plate's hand. The short line over the hotbar (`ActionBarLane`) is drawn by
  the pack in the caption's place with a minimum hold (`hud.lane-drawn`), the caption queue is slower. A pet catch
  has one display.
- Middle: cards ride the player and stand still on the screen (`ScreenRide`, `hud-cards.ride`).
- A level-up raises the banner with a ring and its own sound (events in `sounds_ui.json`; Robb records the sounds
  with ElevenLabs, they come in by a pack swap; prompt list `fourthrun/ElevenLabs-Prompts.md` in the project files).

**EXP**: slower on Morningbell, a skill level pays 12 EXP (was 20). The Journal always opens on Today. A reward
names its item as read ("32 Iron Ingot", not `IRON_INGOT`). `/origin` and the Codex stay quiet for newcomers.

**Wood**: a tree gives its own wood (`foraging.own-wood`), the woodcutter has his own rhythm strip (`AxeRhythm`),
the fell shows in the slim strip, the gold spot has our own look (no vanilla particles).

**Horse**: the gallop starts only on input (double-tap forward or left-click). The sprint key cannot work on a
horse in 1.21.1 (the client does not send it).

**Mining Isle**
- Lift (`MineLift`): the cage hangs on a rope (model 8461, drawn from the cage up to `mine-lift.rope-top`, the axle
  of the Headframe's wheel; the generator no longer hangs a chain there). A waiting cage is a display without a
  floor: walking into it now boards it (Robb fell through to the bottom). A station bell swings when rung. Falls on
  the isle leave half a heart by design (`mine-lift.falls-kill`).
- Old Wick says less, then sends to Otto (compass), and after Otto's board to the lift (`MineLesson.onOtto`).
- Booster call ring marks only the wanted piece (`BoosterSocketMenu.wantedGear`).
- Haul Road: Kip's hut stood in the road's last ramp before the first station: its roof lay four blocks long in the
  ramp and left a drop of two and a half blocks (nobody could walk up there). The hut moved two blocks north and is
  one lower; `pillar.road_proof` now stops the build when a later step builds into the road. The rope dormer of the
  winding house sits on the roof (its timbers hung a block over it). 251 cells differ from the isle that was live.
- Lullveins: `open: false` on mmo-r, so only staff pass; staff now get a note at the door saying what a player
  would need. Opening is `/lullveins admin open` (Robb's call). Paternoster cages are drawn to 128 blocks, not 256.
  No other cost was found in the lift's code; the FPS drop was not measured.

**mmo-r, capital**
- `NpcStalls` (Quests, config `npc-stalls: {<npc id>: produce|fish|bakery|cloth|gear}`, default `gear_trader:
  gear`): a market stall of our own (isle props 8322 to 8326, `stall_gear` is new) stands behind a trader, three
  by three, with barriers and a light; logs `[Proof] stall of <id> ... stands at`. The gear trader floated 0.4 over
  the ground at -16.5 58.4 9.5; the round moves him to -21.5 58 10.5 facing east (a line of the live `npcs.yml`).
- The wall map: `AetherionItems/tools/gen_world_map.py` paints the map from the surveyed world (survey table
  `map_mmor.bin.gz`), prop `world_map` (world prop 8463, 2 by 2.5 blocks at scale 1). The round adds it to the
  main world's `decor.json` on the casino's front wall (x 5, y 62, z 81.9, scale 1.84); moving it is one line there.
- Arrival film: the client wears a pack overlay (white `pumpkinblur.png`) until the lens holds it, so nobody looks
  around in the first moment (`CineCam.coverUntilAttached`).

**mmo-t**: the ferry's first mooring line ended a block before the hull (a wall sign counted as hull): the round
moves its end in Morningbell's `decor.json`. The skinless worker is Dobb in Grett's quarry (his skin had no signed
entry); `Skins` now prefers the jar's signed entry and logs `[Proof] skin <id>: ...` for a bare body.

**Said to Robb as it is**: Hollis Underhill is the isle's current hermit at the bottom, not a leftover. The boss
bar stays top centre. Achievements replacing the Codex are parked (his word, earliest Wednesday).

## Robb's fourth run, round 2 (2026-12-06, cloud session)

Robb tested round `fourthrun` and sent 15 points at 05:01 CET (numbered R1..R15 in the project file
`fourthrun/NOTES.md`, section "ROUND 2"; R15, an Achievements prompt, belongs to another agent). All built in one
round, branch `claude/fourth-run-round2`. Nothing of it seen in game yet.

- **Status tile (R1):** the EXP bar is part of the plate now (row XP_Y 24, info row 34, cooldowns from 46; plates 46 /
  59 / 71 / 83 px). It eases towards its value (22 % of the rest per tick), runs to the end at a new level, glows and
  starts again; the part just earned shows bright under the bar's own colour and "+N" stands where "into/need" stands.
  New plate art in `gen_carrier.py`: body gradient, lilac inner line, corner brackets, a gilded cartouche over the
  bars, three sunk fields for defence, coins and shards; the crest has a double gold rim and a gem.
- **Top right (R3, R12, R14):** `HudSlots.cards` draws the mission first (first card of tier PROGRESS, else HINT) on a
  gilded header plate ("MISSION") with the task under it, at least 118 px wide; other cards follow, the short notes
  come last. The bottom line "ores mined x/y" of `QuestFeedback.playProgress` is gone (the mission card shows it).
  Pet EXP is a counting note top right on every server: Core `HudNotes.tally(player, key, ...)` rewrites one note in
  place while it is up or waiting.
- **Felling (R2):** `AxeRhythm` is deleted (tones and bonus EXP were the mine's idea, not his); the fell keeps the slim
  strip with the axe and one notch per hit.
- **Level up (R5, R6):** `HudStage.burst(player, title, sub)` raises the banner with a gold ellipse that flares out
  behind the name (screen art burst_0..3, drawn at twice the size) and rays round it while it stands. Miss Ledger's
  level 5 line is gone (the level card already names auto pickup).
- **Caption vs item name (R7):** the shader's mode 9 with p >= 4 is placed in GUI px (5 + 6p over the bottom), so it
  holds at every GUI scale; the caption sits over vanilla's held-item name (low line 64, rows 90 / 78, one row 84, top
  line 97) with its own line, gem and cloud glyphs (caption_line_top/low, caption_gem, caption_shade). The short line
  at the bottom stays at 48..40.
- **Keys (R8):** the HUD cannot ask the client for a binding, so Tutorial's tokens `{swap} {sneak} {jump} {sprint}
  {use} {attack}` become "Swap hands [F]", "Sneak [Shift]" ... (German too) everywhere, and Items' `HudText` draws a
  keybind component as its default key instead of dropping it. Over the straw dummy the mark carries the real keys
  (keybind components, the client's own binding) for the whole windup, not only at NOW.
- **Crab arena (R9, R10):** Core `SoundVeil` (+ `SoundVeilNet`, ProtocolLib) drops sound packets for a viewer that start
  nearer to a veiled-off player than to the viewer or their own boss; Boss puts it up while the fight lives and hides
  the other players' pets (PDC `aethermobs:pet_entity`). Old Clanger lies 2.9 blocks under the sand (`Mode.EMERGE`):
  sand stirs over him, he digs out rocking when the player comes within 10.5 blocks, a clang, then the old wake. Idle:
  he blinks and flexes and clacks the claw.
- **Birds (R4):** Tutorial `Birds`: six sparrows (props 8464 sit, 8465/8466 wings up/down) beside the Bell Steps
  between marks `steps_top` and `steps_foot`; one flies off away from a player within 5 blocks and is back 50..80 s
  later when nobody is near. Config `isle.birds`.
- **Wall map (R11):** the map belongs on the 7 x 7 sea-lantern wall next to Vince's casino on mmo-r (x 5..11, y 58..64,
  z 77, facing the plaza north). The sheet is square now (1024 x 1024, pin at 8 76); the model is 2 x 2 blocks; the
  decor entry is `x 8.5, y 58, z 76.8, yaw 180, scale 3.5, lift 3.5, view 2.5` (replaces the one at 5 62 81.9).
- **Loadouts (R13):** the three steps in colour everywhere: yellow ① fill (free slots, empty buttons), green ② wear,
  light blue ③ worn. A plain left click on armour in the own inventory (empty cursor) goes into the next free slot
  that fits (the set last filled first); right click still picks it up.


**LIVE 2026-12-06 05:47-05:57 CET on all seven servers** (round `fourthrun2`, main 1fc0ed4b = PR #330; Robb's go in
the project thread). As reported from the round's own log, nothing seen in the game: every server OK, no rollback, no
`!!` line, no error from de.aetherion; only the known Essentials line on mmo-r, mmo-d and mmo-c and FancyNpcs' note
that an NPC in `aether_farm_island` is not loaded on mmo-r. Served pack 89fd2155 -> ca4dd33d (15 files new, 27
changed, none lost). Core e1f59700 -> ba2b28d8 (all seven), Items 0c73a4af, Quests 339d6c61, Tutorial 99ec4269
(mmo-t, mmo-r), Foraging 2e71706c (mmo-t, mmo-r, mmo-i, mmo-c), AetherMobs b513cd32. Boot lines: "Sound veil on" on
all seven; mmo-t `WorldDecor: 159 props in 'morningbell'` and `[Morningbell] 5 birds sit beside the Bell Steps` (one
of six random spots found no ground; the spots are drawn anew each start); mmo-r `WorldDecor: 422 props in 'world'`
with the wall map at 8.5 58 76.8. Backups `backups/fourthrun2` (47 MB), rollback `staging/fourthrun2/rollback.sh`
(`--all | --server <alias> | --pack`). Bundle: never-merged branch `claude/fourthrun2-deploy`.

## The tab list in one style (2026-12-06)

Round 1 (PR #333, live 2026-12-06 13:3x CET) styled TAB's header and footer as text; Robb rejected it ("nicht einfach nur
Text"). Round 2 draws the header and footer as pack art:
- Art: `AetherionItems/tools/gen_tab_art.py` writes fonts `aetherion:tab` (head plate 232x76 with the Lullvane wordmark,
  foot plate 232x21, U+E000..E003), `aetherion:tab_name` (big gold letters for the server name) and `aetherion:tab_stat`
  (small letters + people, ping bars, gem icons) plus `textures/font/tab/`. `tab_preview.py` renders a mock tab list.
  The layout constants (9 GUI px per line, line counts, tops) are mirrored in `TabFrame`; change both together.
- Code: `AetherionCore` `de.aetherion.core.tab.TabFrame` sends header/footer itself every second (only on change):
  server name (hub HUB, mmo-r THE REALM, mmo-d DUNGEONS, mmo-c EXILE, mmo-i ISLANDS, mmo-m THE MINES, mmo-t MORNINGBELL;
  `tab-frame.name` overrides), network player count (BungeeCord `PlayerCount ALL`), the player's ping with 1-4 coloured
  bars. Off with `tab-frame.enabled: false`.
- TAB keeps the player list, layout and rank prefixes (`%aetherion_tab_prefix%`); its header-footer is switched off by
  `AetherionPit/tools/tab/patch_tab_style.py` (`--check | --apply`, or `--network <brand.py> --backup <dir>`; designs kept,
  only `enabled: false`), else the two would fight. Test: `python3 -m unittest test_patch_tab_style` in that folder.
- Hub: the top bossbar that pointed to the moon gate is gone (`HubWay` keeps only the ground arrows). In its place
  `HubCompass` draws the pack's radar compass (carrier bossbar, same look as the MMO compass) with one target, the moon
  gate, and a plate "MOON GATE <n>M" / "MONDTOR <n>M"; shown only after the arrival, off with `compass.enabled: false`.
  Since 2026-12-17 (round hubmap, Robb: "eine Sprache, gleich ausschauen") it is the game servers' compass part for
  part: dark face, the hub's own map (`HubMap`, sheet `hub_top` painted by `gen_minimap.py --hub <region>` from a
  survey of the live hub world; Pit reads `hubmap.json`, the sheet stands in Items' registry under world `@hub`, which
  no game server has), the ring over it, marks at 0.5 px a block turning in the map's 128 steps; under it the place
  plate (LULLVANE HUB inside the red line, THE PIT outside, MOON GATE within 14 blocks of it) and a chip with the way
  arrow and the gate's metres. The survey: `docs/mainisland/survey/pull.sh <hub folder>` (read only, one ssh).
- Round 2 live 2026-12-06 14:30 CET (PR #334, round tabframe). Round 3 (Robb 17:16: grey box away, the other servers'
  lists cleaner, no level on the hub, an arrow on Morningbell's mission):
  - Pack `rendertype_gui.vsh` (1.21.1 overlay only): inside the HUD layers (pose z > 100) the tab list's frame fill
    (0x80000000) is dropped and its row fill (0x20FFFFFF) becomes violet glass, one px taller so rows close up.
    `gui/sprites/icon/ping_unknown.png` is blank: TAB's info rows get latency -1 (`empty-slot-ping-value: -1`).
  - Font `aetherion:tab_row` (gen_tab_art.py): 5x7 heading letters, 23 stat icons (U+E020..), heading gem U+E01F,
    ornament U+E03F. `patch_tab_style.py` rewrites the layouts' fixed slots into it (headings, dividers, stats; TPS,
    RAM, version, status and LULLVANE rows leave), unknown lines stay. `TAB_LAYOUT=1 tab_preview.py` shows it.
  - Hub `HubBadges`: tab/chat/nametag prefix = the rank pill only (no level pill); the level still sorts.
  - Items `HudSlots.mission`: a way written into a card ("· ↗ 42m", as the lessons do) moves into the MISSION
    header as a drawn gold arrow (carrier U+E748..E74F, 8 directions) and the metres.

## Hub texts, friends page, tutorial done, birds (2026-12-06 evening, cloud session)

Robb's message of 2026-12-06 18:43 CET (thread "Fix hub texts, friends button and tutorial skip"). Not live until
the round `hubfriends` ran; jars Core (all seven), Tutorial (mmo-t, mmo-r), Guilds (mmo-i), Pit (hub). No pack change.

- `/morningbell done` off the isle (Robb on the capital: nothing happened, journal locked): now graduates fully
  wherever the player stands: `Director.packKit` (simple tools and armour, unlocks WORKBENCH/ANVIL/SKILLS/PETS), the
  lessons filed, and on the main world `MainArrival.graduateHere` (purse, teleports, welcome card, no film). The
  player's own run shows the card, no chat line; a staff run for someone else answers with one line.
- Hub flood at the bottom after the language pick: `LanguagePicker.pick` sends no lines (sound only),
  `HubGuide.welcome` sends no chat card (the place card stays: one action-bar line on the hub), and `ChatGate` drops a
  caught line where the pack HUD does not draw (the hub) instead of queueing it on the caption plate.
- Friends: Core `social.FriendBook` keeps one file per player in the shared folder (`<shared>/friends/<uuid>.yml`),
  read fresh on every look; Guilds' `FriendService` uses it when it is there. Core `social.FriendsPage` is `/friend`
  on every game server (IslandLink's `FriendShim`): requests (click accept, right-click decline), friends with
  network online state (proxy `PlayerList ALL`), click = visit their island (only that crosses to the Isles),
  shift + right-click = remove; `add/accept/deny/remove` work locally. Old `friends.yml` on mmo-i is not carried
  over (pre-beta, no migration).
- Morningbell birds: they sit at the first bench of the Bell Steps (`IsleProps.firstBenchPerches`: the bench nearest
  the top along the steps, its two seats and two spots in front) and the flock takes off together at 9 blocks.
- Core `world.AmbientBirds`: per world, now and then (100-260 s) a flock of 1-3 flies past high near a player under
  open sky, and less often (150-360 s) 1-3 land 12-22 blocks away, peck, and fly off at 5 blocks or after 90-180 s.
  Item displays of the bird models 8464-8466, not saved. Config `ambient-birds.enabled`, `.skip-worlds` (default
  `aedun_`, `lullveins`, `aetherion_exile`, nether, end), `.fly-by-seconds-min/max`, `.perch-seconds-min/max`.

## Theo's mining run: falls, stray lines, Otto (2026-12-06 evening)

Read from the logs: eleven deaths in an hour on the Mining Isle, a fall from the rim to the floor survived.

- **Falls are vanilla everywhere.** `MineLift` cut a deadly fall on the isle to half a heart (`mine-lift.falls-kill`,
  gone), the Lullveins had no fall damage and slow falling (gone; the game rule is set back on at start), the Foraging
  Isle caught deadly falls (gone), Morningbell shrugged one off (now the same rescue as any death there), and Items'
  Defense softened falls on every server (`DamageListener.isUnmitigatedCause` has FALL now). Rides, pads, hooks and
  earned perks (Wind Step, boots, pets) still protect.
- **Lines across the screen**: accented letters (ä ö ü ...) are 12 px tall, their top sits at GUI y 0. The HUD shader
  only looked at vertices below 1.5, so the upper half of such a letter stayed at the top middle while the lower half
  moved to its card: a streak across the picture, and the letter missing in its word. The window starts at -1.5 now
  (`gen_carrier.py`).
- **Isle hostiles** (`MobZoneService`, `WildlifeLooks.applyEldervaleMiner`): 12 instead of 40, three at most round a
  player, 10 blocks clear, 30 / 50 / 80 HP and weaker blows by depth. Endermen and creepers came in through a fallback
  when the mix was full; only zombie, skeleton and husk now.
- **Otto**: says in one line what he does, his board comes first, his first three orders are small raw ones (coal 32,
  copper 32, iron 24). Until the first is paid the orders are the mission card; a finished one shows the way to him.
  He sends to the Terraces first, the lift follows with the first pay. The lift's first stop is open to everybody (it
  had none for a newcomer).
- **Cards under the compass** reach down to row 210 (was 140: under a two-line mission nothing else was ever drawn).
- **Hints on the isle** to a mainland target lead to the landing's pad, not over the rim (`QuestHint.viaPad`).

## Theo's and Ben's playtest: fix round (2026-12-08, cloud session, PR #341, live since 19:52 CET, round `theoben`)

Read from both runs' logs and notes. Items, Mining, Tutorial on the six MMO backends; no Core, no pack change.

**LIVE 2026-12-08 19:43-19:52 CET** (built from 295d2fcd, as reported by the PC run, nothing seen in game): all six OK, no
rollback, no `!!`, 0 stack lines at de.aetherion (only the known Essentials version ERROR on mmo-r/d/c). Items 0f5d3ad9
(was 5e854ff6), Mining 103b576b (was 819a9ec6, mmo-t/r/c/m), Tutorial 101cdbc6 (was 4e27a6b4, mmo-t/r). Backups
`backups/theoben`, rollback `staging/theoben/rollback.sh --all | --server <alias>`. Bundle on the never-merged branch
`claude/theoben-deploy`; its `prep.sh` does upload check, wipe-flag look and dry run in ONE ssh call.

- **Otto's card stuck on "talk to Otto"**: `MiningAccessImpl.metIsleNpc` got the cast id (`otto`) from the quest side,
  the isle profile stores the `MineRole`. It now maps a cast id to its role.
- **Roll / dash / parry did nothing**: `combat-system.yml require-weapon: true` and both held the pickaxe; nothing said
  so. `CombatSystem.unarmed` says it on the lane (fight, lesson or foe near, once per 8 s). The Morningbell drill's
  objective reads "Take your sword in your hand" while no weapon is held. The dummy's slam says why a roll failed: no
  weapon, too early (rolled in the red windup), or no roll at all (with the keys).
- **Morningbell hints to mainland NPCs**: `ProgressionService.hint` names the isle's own NPC while the tutorial runs
  (Burr workbench + Recipe Book, Ansel anvil, Wren pets, Hilde skills).
- **Click-to-fill**: booster socket menu takes a plain click from the bag; seals tile claims on a plain click; empty
  presets save on a plain click. Recipe Book craft button says Shift crafts the most; missing ingredients on the lane.
- **Dropping an item**: still blocked, now says so; a second Q within 3 s destroys it.
- **German players saw English**: the isle's English-only lines (contracts, finds, hazards, tremor, compass, satchel,
  forge, menus, mastery, Lullveins closed, harvest "too soft") go through `MineLesson.t`; several chat lines moved to
  the lane / bar.
- **"hv" in the strip**: no code or font draws it. The rhythm strip now names its next tier (Steady Pick) from the
  first strike of the lesson.

## The last mining polish (2026-12-09 night, cloud session, round `lastpolish`, Robb's run list R1..R36)

Robb's last mining run before Combat; his list and the coordinator's four points (right side clean, Lullveins FPS +
packet kicks, spawn menu clicks, English leftovers + Guide for veterans). Jars: Core, Items, Quests, Mining, Hub, Pit,
Tutorial, AetherMobs; pack swap (text shader only); proxy: ViaVersion's packet limit off. Bundle on the never-merged
branch `claude/lastpolish-deploy` (`deploy/lastpolish`: prep.sh = upload check, wipe-flag look and dry run in ONE ssh
call, `--go` passes through), rehearsed on a fake network (dry run, full run, proxy restart, rollback).

**LIVE 2026-12-09 05:14-05:24 CET on all seven servers** (main `f94d299a` = PR #343; Robb's go typed in the thread
04:04 CET; as reported by the PC run, nothing seen in game): every server OK, no rollback, no `!!` line, 0 stack lines
at de.aetherion; only the known Essentials ERROR on mmo-r/d/c. Pack `44a90d99` -> `12118759`. Core `9f9287f2`, Items
`5762b758`, Quests `46ca87e9`, Mining `a244e47a`, Hub `0396e5fa`, Pit `c4cb7fbb`, Tutorial `ae1dc01f`, AetherMobs
`050790f9`. mmo-r: Lullveins regenerated (shape 5 -> 6), `WorldDecor: 422 props in 'world'`; mmo-t 159 props.
Backups `backups/lastpolish`, rollback `staging/lastpolish/rollback.sh --all | --server <alias> | --pack`.
The round's proxy part was skipped: the proxy runs ViaVersion 5.12.1, whose limit sits in a `packet-limiter:` block
(no top-level `max-pps` any more). Separate step `deploy/lastpolishvia` (same branch, `prepvia.sh --go`) LIVE 05:26 CET:
`packet-limiter.enabled: false`, proxy restarted with the network empty; rollback `staging/lastpolishvia/via.sh
--rollback` (takes effect at the next proxy restart).

- **HUD (C1)**: HudNotes draw in a left column under the status tile (text shader card state 3, `PanelPalette.LEFT`);
  top right keeps the mission card first and biggest, the side cards compact. Otto's card has one row per order;
  `/otto` opens the Contract Office anywhere once Otto was met.
- **Lullveins (C2, R26, R29, R32, R27)**: lamp item displays only near players (view 0.45), paternoster cages move only
  near the shaft. Shape 6 (`LullShape.VERSION`): timber posts run down to the ground (`groundPosts`, beams and accents
  count as ground; 266 floating posts -> 8 over the 8..11 deep halls), shafts lose their ladders and `LullGlide` carries
  players (step in at the top: glide down; Jump at the foot: glide up to the next floor; seat ride on a marker stand).
  No wild pets in Lullveins (`PetAccess.quietWorld`). The packet kicks are ViaVersion's packet limiter on the proxy: off
  there (`packet-limiter.enabled: false`; old layouts: `max-pps -1`, `tracking-period -1`); Paper's own limiter stays.
- **Spawn menu (C3)**: click travels, Shift-click sets the spawn; the teleport line is a note, not chat.
- **German (C4)**: isle hints, explore chests, storage, habitat discovery, Guide, isle places (`MineDistricts.BLURB_DE`,
  kept in code so the live config needs no patch), crystal-find card, isle events. Guide treats account level >= 10
  as a veteran (no newbie stop).
- **Talk (R16, R28)**: the records board next to Ilse is FIXED (no billboard). `TalkUx` stages the bubble, chips and
  card in front of the NPC when the head room is blocked (counter, low room: `clearPush` steps out up to PUSH_MAX).
  `DialogPace` is speaker-aware: a new NPC takes over at once instead of waiting for the last one's clock.
- **Isle (R10..R15, R17, R18, R22, R25)**: anvil take-out, kit armour skipped on `/morningbell done`, respawn clear of
  the lift gate, rock variants mineable below the town, fewer mine mobs, Kalle at his crank left of the lift. Guidance:
  back in town with a find in the Satchel, the compass turns to Ilse (`way_ilse`); after meeting her, to Brann's forge
  (`way_forge`). Forge and Assay Office lines say what you do there. Events open with a card that explains them.
- **Hub (R1, R5, R7)**: hub compass arrow to the moon gate; Pit's transfer lines go over the hotbar. The harbour's
  boatmen sit in their skiffs and the boat's own oars row (Core `ClientSeat`: client-only rider + paddle flags via
  ProtocolLib; the stern oar is only the fallback). The first-join "click to go to Lullvane" line is in none of our
  plugins (no click event names Lullvane, /play or /lullvane), and the live run's finder (`files.py find`, third-party
  text files of hub + proxy) found nothing either: open until Robb sends a screenshot or the exact words.
- **Not built (plan doc)**: UI system / minimap, Journal, client mod overhaul, Lullveins as a mineable 24 h hunt,
  storytelling crews in the shafts, fewer houses in the isle town, real benches/chairs, beacon beam look. Picture 1
  (teal and purple hollow frames in the night sky near the Shabby Mine exit) not pinned down from code.

## The big design items after the last polish (2026-12-09, cloud session, branch `claude/big-design-items`)

Robb's order for the morning after the last polish: one run for the themes the plan doc
(https://claude.ai/artifact/LP3HzpBAEVCbDdd68t5cHy) left open. Where the doc named open decisions its recommended
option was taken. Built and checked offline (generators, previews, unit tests, compile); **nothing of it was seen in
a game client** at the time of writing. **LIVE since 2026-12-09 12:22 CET on all seven servers** (round `bigdesign`,
see the end of this section).

- **UI system** (`docs/UI_SYSTEM.md`, the binding rule for where a display goes): two columns with one width each
  (left = the status tile's, right = the goal bar's), one goal bar, what happened goes left, what to do goes right.
  Notes are one plate each, as wide as the status tile (four-line plate `card4_*`); cards under the mission have the
  mission's width. `tools/hud_preview.py` + `HudSceneSamplesTest` draw whole HUD screens without a client.
- **Minimap in the compass, no mod** (Items `MiniMap`, `RadarHud`; `tools/gen_minimap.py`; font `aetherion:map`,
  registry `minimaps.json`; `hud.minimap: true`): painted sheets of the Mining Isle (town from above, one floor plan
  per station) as 8 px tiles; the text shader (colour 80..82) turns them about the compass's middle, the ring is its
  own glyph over them; markers at the map's scale, far ones on the band. Proof blocks keep the map off servers whose
  `world` holds no isle. Only the Mining Isle has sheets; other places keep the plain compass. The pack's
  `rendertype_text.vsh` changed, so this needs the pack swap.
- **Journal** (Core `JournalPage`, `JournalText`; Items `JournalMenu`, `JournalDe`): seven ribbons instead of nine.
  Market sits on the workshop's spread, the Codex on the journey's (with Milestones, talk log, guide); Settings hangs
  alone at the right end; Character carries the Aetherlex. A label too long for its line is written in two (fonts
  `jrn_hi_N` / `jrn_lo_N`), a long single word divided with a hyphen: no cut labels up to two lines.
- **Furniture you can sit on** (world props `mine_bench` 8470, `mine_chair` 8471, `mine_table` 8472; Core
  `WorldSeats`): `decor.json` may carry `"seats": [{x, y, z, yaw, out}]`; a right click on a seat's box sits the
  player on an unseen marker, sneaking stands up at `out`. `tools/isle/decor.py` writes a seat for every bench and
  chair it places (`SEATS`), in every world that has a `decor.json`.
- **Isle town, thinned out** (`AetherionMining/tools/isle/town.py`): three cottages (Miners' Row beside the Hearth)
  instead of the scattered ones, and five working yards in their place: timber yard, two cribs (table, benches,
  stools, lamp), spoil tip with derrick and a tipped tub, drill shed; a small square before Ilse's counter. Props
  `rock_drill` 8473, `timber_stack` 8474, `cart_tipped` 8475. Which houses went was decided in the session (the plan
  doc wanted Robb to strike numbers on a top view): one tuple in `town.py` brings a cottage back. 114 marks, every
  one on a path (`check.py`). The isle on mmo-r changes only with a new swap (`swap.py`).
- **Tunnelling crew** (Mining `isle/TunnelCrew`, `MineScenes`; generator `works.py crew_heading`): Varek, Lisbet and
  Odo drive a heading from Station 1 (mouth `53 55 597`, south) 30 blocks towards a closed pocket of ore, one block
  every `tunnel-crew.minutes-per-block` (120) of real time, also while the server is off. Giving Varek 8 logs or
  coal (3 times a day) pays coins and Mining XP and saves a quarter block. The heading is dug 3x3 with a timber set
  every fourth block and lamp props; when it is through, the pocket is a new place to mine. Progress in
  `plugins/AetherionMining/tunnel-crew.yml`; `/mineisle dev scene:crew[:set:<n>|:reset]`. A proof (the mouth's
  timber set) keeps it off servers without the isle. Drill sounds only near players, no particles.
- **Lullveins as a daily vein** (Mining `lullveins/LullDaily`, `LullShape.paintVeins/rockAt`): ore mined in the
  district is gone until the next refill instead of regrowing; every day at `daily.hour` (6, Europe/Berlin) the ore
  layer is painted new, in other places than the day before (about 15 % overlap), with a one-minute warning; glowing
  rock keeps its place. Structure ore (the vault's prize) still regrows by the clock. The painted day sits in the
  world folder (`lullveins-day.yml`), so a rebuilt world is painted at once. `/lullveins admin refill [offset]`,
  `/lullveins admin daily`. Terrain is unchanged (no shape version bump).
- **Daily hunt** (`LullHunt`): each day one crystal nest in one of 14 gallery spots per district. Hints come in
  pieces: Kalle names the district ("Die Tagesjagd"), a note in the day's old camp names the level and the side, a
  chime grows faster when near. Every player can find it once a day (splinters, coins, XP; the first gets a bonus);
  the board at the lift lists the day's finders. The plan doc left "solo or race" open: this is both in one.
- **Traces in the Stollen** (`LullHunt` traces): eleven props per district (a crib at a drift, a tipped tub, a drill
  with timber, a barrow and bench at the Nordort) drawn only near players; now and then the rock groans. No mobs
  were added to the Lullveins, and none to the deep shafts: that part of the plan is not built.
- **Light of our own** (Core `api/LightPillar`, prop `light_pillar` 8476; Hub `OriginPads`): the skyway pads on
  Origin stand in a display pillar (two tubes of see-through moon light and a ring, turning once in 18 s) instead of
  END_ROD and HAPPY_VILLAGER particles. A real beacon's beam is drawn by the client and cannot be replaced by a
  server; the pack paints it (`tools/gen_beacon_beam.py` -> `minecraft/textures/entity/beacon_beam.png`).
- **Not built**: rare monsters in deep shafts, rats, the missing miner; a compass marker for the hunt (the chime
  stands in); minimap sheets for hub and Morningbell; sitting on the Lullveins trace furniture; journal labels
  longer than two lines are still cut.

**Live round `bigdesign` (2026-12-09 12:12-12:22 CET, PR #346, merge `ea6b1d27`; as reported by the run on Robb's
PC, nothing seen in a game client):** all seven servers OK, no rollback, no `!!`, 0 stack lines at de.aetherion;
only the known Essentials ERROR on mmo-r/d/c. Served pack `12118759` -> `2a60c43c` (5613 -> 5656 files: 43 new, 18
changed). Core `9ee978d0` (all seven), Items `bdc71917` (six MMO), Mining `291ae822` (mmo-t/r/c/m), Hub `fc060ebb`
(mmo-r, hub). The Mining Isle on mmo-r was swapped again in place (400 chunks; `decor.json`: 421 props of the old
isle out, 465 in, 1 foreign prop kept, 52 seats in; proof at start: WorldDecor 466 props, WorldSeats 52 seats);
Lullveins painted its first day at that start. mmo-t: 159 props. Bundle: never-merged branch `claude/bigdesign-deploy`
(`deploy/bigdesign`; like `lastpolish` plus the isle swap inside mmo-r's stop/start, with the isle in the automatic
rollback). Backups `backups/bigdesign` (60 MB, the isle's regions under `isle/`), rollback
`staging/bigdesign/rollback.sh --all | --server <alias> | --pack` (`--server mmor` and `--all` put the old isle
back). The first dry run on the PC lost its output (a mistyped hash); the dry run inside the `--go` call was the
check.

**After the round, not live:** PR #347 (branch `claude/client-keys`): Core `api/ClientKeys` takes the Lullvane
client's key report on the plugin channel `lullvane:keys`, and the tutorial's key tokens, the HUD's key bindings and
the island guide name the player's real key (default key without the client). Needs a jar round for Core, Items,
Tutorial and Guilds. The client side (`LvKeys`) and the mod's new flat look are on `claude/lullvane-client` (PR #224,
nothing uploaded).

## The last mining run before PGuy's test (2026-12-09 afternoon, cloud session, branch `claude/mining-final`)

Robb after round `bigdesign`: build what that run had left out, as the last run before his test with PGuy. Built
and checked offline (generators, previews, unit tests, compile); **nothing of it was seen in a game client** at the
time of writing. The branch also carries what PR #347 held (the key report, see the section above). **LIVE since
2026-12-09 13:48 CET on all seven servers** (round `miningfinal`, see the end of this section).

- **No synthesized mob voices any more** (Robb: the Ore Troll's voice sounded bad; real sounds only). The session
  could not reach any public sound library (only GitHub is reachable), so every mob voice is a **recorded game
  sound**: `sounds_mob.json` is hand-written and holds only entries of `"type": "event"` that point at
  `minecraft:` sound events with their own pitch and volume. No ogg of ours under `sounds/mob` (the served pack
  drops that folder; `build_served_pack.py` DROP), no generator. Pointing an event at a recorded file later needs
  no code change. `MobVoicesTest` holds the rule.
- **The Kobold** (Items `mining/KoboldListener`, body `BipedBody.KOBOLD`, models 8711 to 8718, voice
  `mob.kobold.*` = vex, lower): the mine spirit cobalt is named after, the one rare creature of the deep shafts.
  Breaking ore on the Mining Isle at y -20 or lower (Deep Works and below) can call one (`kobold.chance` 0.012, the
  first one of a player `kobold.first-chance` 0.05, then `kobold.pause-seconds` 420 of rest). It has taken ore of
  the vein's kind into its sack (4 to 16 by tier), does not fight, runs from the player (path finder, speed burst
  when hit), throws a stone now and then, and sinks into the rock after `kobold.seconds` (30). Hits shake part of
  the sack out; catching it gives the sack, `kobold.coins` 250 and `kobold.xp` 200 Mining XP. A pickaxe does real
  damage to it (5 + the pick's). Same rig as the troll: an unseen silent baby zombie with its goals removed, six
  item displays and a lamp. Notes on the HUD, nothing in chat. `kobold.enabled`. Dev menu: World ›
  Mining Isle › Events, "Spawn Kobold" (next to "Spawn Ore Troll"). `OreTrollListener.isOreTroll` is true for both (guards and zones treat them alike),
  `isTroll` only for the troll.
- **The hunt on the compass** (Core `api/CompassGoal`, Items `RadarHud`, Mining `LullHunt`): a plugin may give a
  player one goal the compass draws with the quest mark while no quest points somewhere in that world. The daily
  hunt uses it the way the plan asked ("the compass only at the very end"): the day's note until it is read, then
  nothing but the chime, and the nest itself only on its own level (5 blocks up or down). `hunt.compass`.
- **Rats** (Mining `isle/MineRats`, models `rat_sit` 8721, `rat_run` 8722, voice `mob.rat.*` = bat and
  silverfish, higher): display-only, at 15 places from Station 1 down to the floor, shown only with a player within
  24 blocks. They sit, turn, wander a little, squeak; a player who walks up (not sneaking) makes them bolt and
  vanish for 15 to 40 s. No entity AI, no loot. `mine-scenes.rats.enabled`, `.spots`.
- **Jost's trail, the missing miner** (Mining `isle/LostMiner`; props `lost_note` 8477, `lost_tin` 8478,
  `lost_pick` 8479, `lost_helmet` 8480): five things a miner left behind on his way down, from Station 2 to the
  floor, readable in any order and again; each shows two lines on the HUD ("Josts Spur n/5"), unread ones glint. At
  the last one something knocks in the rock; with all five read the knocking answers (coins and Mining XP once).
  Marks `jost_1..5` on the mine profile. `mine-scenes.miner.enabled`, `.spots`; `/mineisle dev scene:jost:<n>`,
  `scene:status` lists rats and trail.
- Rats and trail use fixed coordinates of the pillar isle, so they only run where `MineWorld.pillarIsle` holds
  (the world's floor is at -200 or lower: the deep-world datapack, mmo-r only).
- **`/morningbell done` equals a walked island** (Tutorial `Director.packKit`, `TutorialCommand.done`): Mining
  Pickaxe, stone armour (worn), Mining Chestplate, Oak Booster, Wren's spheres, the rabbit, Old Clanger's coins and
  the Aetherion Level a walked island ends near, each once. Before, a wiped account got simple tools only.
- **Key report** (was PR #347): Core `api/ClientKeys` takes the Lullvane client's key report on the plugin channel
  `lullvane:keys`; the tutorial's key tokens, the HUD's key bindings and the island guide name the player's real
  key (the default key without the client).
- **Client mod 1.1.0** (branch `claude/lullvane-client`, PR #224, nothing uploaded): Minecraft's own buttons on the
  connecting screens and the whole disconnect screen are drawn in the mod's style. For players who already have
  the pack: one zip with the new jar and an `Update.bat` that swaps the jar in the Modrinth profile, so no
  profile has to be set up again.
- **Not built**: monsters in the Lullveins (stays peaceful, as the plan says); minimap sheets for hub and
  Morningbell; sitting on the Lullveins trace furniture; journal labels longer than two lines.

**Live round `miningfinal` (2026-12-09 13:38-13:48 CET, PR #349, merge `8456118a`; as reported by the run on Robb's
PC, nothing seen in a game client):** all seven servers OK, no rollback, no `!!`, 0 stack lines at de.aetherion;
only the known Essentials ERROR on mmo-r/d/c (and FancyNpcs' note about the unloaded farm island world on mmo-r).
Served pack `2a60c43c` -> `48d3c4fc` (5656 -> 5671 files: 21 new, 5 changed, the 6 synthesized troll sounds
removed). Core `5cc4069d` (all seven), Items `88b9e5bc` (six MMO), Mining `655ff9b6` (mmo-t/r/c/m), Tutorial
`7096ea8e` (mmo-t/r), Guilds `16a00de6` (mmo-i). Proof lines of the start: "Kobold: on, from y -20 down, chance
0.012 per ore" on the six MMO servers; mmo-r "mine scenes: Jost's trail 5 pieces, rats at 15 places", WorldDecor
466 props, WorldSeats 52 seats. Bundle: never-merged branch `claude/miningfinal-deploy` (`deploy/miningfinal`; like
`bigdesign` without the isle swap; the jars' hashes come in a file the PC writes from the jars, the remote calls
take no hash arguments; `pack_check.py` lets exactly `sounds/mob/` leave the pack). Backups `backups/miningfinal`
(38 MB), rollback `staging/miningfinal/rollback.sh --all | --server <alias> | --pack`. PR #347 was closed as
superseded. Client mod 1.1.0 and its update kit (`LullvaneClient/update/`) are on PR #224, nothing uploaded.

## The mining road goes straight down (2026-12-09 evening, cloud session, branch `claude/mining-straight`)

Robb after PGuy's test with a friend who rarely plays: the strand sent players to Sergeant Vex right after Pickaxe 3
("wieso zum fick wird man einfach zu fucking vex geschickt"). His rule: the Mining road goes straight down the Mining
Isle and through the Lullveins and never points to combat on the way; whoever wants another skill explores the world
or asks Miss Ledger. Asked about the Assayer up on Ore Ridge: "alles auf der insel quasi zeigen und nach ganz unten
führen. man soll ca. 1-2 stunden hier sein, bis man in die lullveins kann" (like the first mining island before the
deep mines elsewhere). Built and compiled offline; **nothing of it was seen in a game client** at the time of writing.

- **Strand 1 (Quests `listener/Strands`) after Pickaxe 3 (M3):** the steel chapter is gone from the road (M1D 38
  iron, B1 Vex, B2 Cinder's hook, B3 the first rite boss; Vex, Cinder and the Warden still work for whoever walks up
  to them, the boss card and altar warning still show in the Borderlands). The Assayer's coal and signature quest
  are side jobs, named in the done line. New stages, each on the isle:
  - **D2** Galleries: walk down the Haul Road and ring the Galleries Station bell (s2, y 10), then Mining 16 there.
  - **D3** Deep Works: ring the s3 bell (y -35), then Mining 23.
  - **D4** Undercroft: ring the s4 bell (y -80; it opens the lift to the floor). Never skipped.
  - **M7** Pocket Press first (unchanged), then Mining 30 in the Undercroft.
  - **M8** lift to the Last Lamp, Kalle's Chain Shaft into the Lullveins (unchanged).
  - **M9** new: the first Lull Drill (Lull Splinters n/24 on the label; Ysolde's runs, 32 diamonds, Master Gorm).
  A bell not rung yet: the arrow points at it (`spot:mine_bell_<stop>`, QuestHint asks the isle via
  `MineIsle.castSpot("bell_<stop>")` = `MineLift.bellOf`). Rung but the level not reached: no arrow while the player
  is down there, an arrow back to the bell when more than 25 blocks above the station, the pad off the isle.
  Inside the Lullveins the strand draws no arrow (Kalle, Ysolde's arrows and the run's cards lead there).
  Levels 16/23/30 are about a thousand ores from the isle's first steps (XP curve, not measured).
- **Core `MiningAccess`:** `rangStationBell`, `inLullveins`, `lullveinsDrillMade`, `lullSplinters` (defaults keep
  servers without Mining working). Mining: `MineLift.rang` (lift off or a stop without bell counts as rung),
  `Lullveins.drillMade` (PDC mark `lull_drill_made`, set at the first forging, or a drill in the bag).
- **Lullveins open for everyone:** `lullveins.yml` `open: true` (was `false` = admins only, which PGuy's log showed).
  The live files must be patched by the deploy (the plugin never overwrites them).
- **Guidance to Gorm:** after the first run without a drill, a HINT bar names what is missing (splinters n/24, then
  diamonds n/32, then "Master Gorm forges it"). The run's "Resonanzlauf geschafft" chat line is gone; Lullveins
  lines (`LullText.say`, forge) go to the action bar.
- **Isle chat lines to the action bar:** Ore Mastery tier, Hearth ration, Cartographer, Forge rank up and the Tier IV
  note to visitors, the Assay Ledger (collection, crown, column), the Heartstone shout, the Surveyor craft backup.
- **mmo-m start log:** Quests no longer logs about 60 "Could not restore quest NPC" lines. Without FancyNpcs it logs
  one line and leaves the saved NPCs unplaced; NPCs whose world is not loaded are skipped in one summary line.
- **Checked, not changed:** the tutorial's BOSS -> GO_FLAT in the logs is the "walked off the Flat" rule (more than
  the arena radius + 10 from the bell); the tutorial stays frozen.

**Live round `miningstraight` (2026-12-09 16:17-16:32 CET, PR #351, merge `7c5a72c6`; as reported by the run on
Robb's PC, nothing seen in a game client):** all seven servers OK, no rollback, no `!!`, 0 stack lines at
de.aetherion; only the known Essentials ERROR on mmo-r/d/c. Core `5cc4069d` -> `04182452` (all seven), Quests
`46ca87e9` -> `0c0cd521` (six MMO), Mining `655ff9b6` -> `55b61cb4` (mmo-t/r/c/m). `lullveins.yml` set from
`open: false` to `open: true` on mmo-t/r/c/m (mmo-r: "Lullveins ready in world 'lullveins' (open)"). mmo-m: 0 lines
"Could not restore quest NPC" (was about 60); mmo-m and mmo-i log one info line about NPCs saved in a world they do
not load. Pack and worlds unchanged. mmo-i had a player on and restarted last with ae-stop's countdown. Bundle:
never-merged branch `claude/miningstraight-deploy` (`deploy/miningstraight`: the `miningfinal` bundle without the
pack, plus the `lullveins.yml` patch with its copy in the backup). Backups `backups/miningstraight` (20 MB), rollback
`staging/miningstraight/rollback.sh --all | --server <alias>` (puts `lullveins.yml` back too).

## The combat strand on mmo-r (2026-12-09 evening, cloud session, branch `claude/combat-strand`)

Robb's direction after PGuy's test: Miss Ledger sends you to Vex at the Borderlands gate, "außerhalb der mauer
sollen keine monster sein oder kommen. da is der spawn", Vex has a small quest, then the hook, then vial farming for
a T1 boss; the T1 bosses and the Pathwarden "wirklich brutal overhaulen. visuel und alles", the boss weapons step by
step with custom models, environmental storytelling, something to grind. Exile is not part of this round. Built,
compiled and tested offline; **nothing of it was seen in a game client** at the time of writing.

- **Monsters only inside the wall (Items `world/BorderlandsGround`, `MobZoneService`).** The mob zone is a disk, the
  land is not. `borderlands-ground.bin` (made by `AetherionHub/tools/mainisle/places.py` from the built island; before 2026-12-16 from the survey of the main world:
  a flood of the low ground from Cinder's camp, stopped by wall blocks, hill masses and five seals) says for every
  column whether it is inside (0 outside, 1 wall, 2+ inside with the distance to the edge). Monsters spawn only
  inside, 6 blocks off the wall, never in Vex's yard (28 blocks round him); one that leaves the land or enters the
  yard is sent back or removed; none takes aim at a player in the yard or outside, and a player there cannot hit one.
- **The combat road (Quests `listener/FightRoad`, a fifth pick `COMBAT` in `Strands`).** At Miss Ledger's desk, and
  whoever takes Vex's lesson starts it. K1 Vex (ten monsters), K2 the kit (Vex hands out rubble, Combat Sword and
  armour), K3 the hook (Cinder: silk, a barb, old iron, all from the waste), K4 the first rite (the Rite Warden's
  spirit catcher: every kill leaves essence, fifteen fill a vial, shown top right, tuned to a rite boss not beaten
  yet; re-tuning costs 40 coins, `RiteTuning`), K5 the other three rites and Combat II (32 iron and 16 bones a
  piece), K6 past the altar line (25 Sturdy and Brute monsters, Combat III blade and chestplate), K7 the Crypt (ten
  Crypt essence), the Proctor, the Colosseum, the Pathwarden. Nothing on it points to another skill. Old iron: husks
  and zombies now and then, raiders always (`BorderlandsSalvage`).
- **Boss rules.** A rite is paid when the boss is woken, pays out on the win and only to those who fought
  (`BossKillCredit` from the damage list); an abandoned vial boss leaves after three minutes and hands the vial back
  (`BossManager.sendAbandonedHome`, `BorderlandsRiteService.bossLeft`); the Colosseum never sets a second Pathwarden
  and takes no vial while a fight runs; the Lurker's 32 diamond blocks went to the Pathwarden (the Lurker pays 4 to 8
  diamonds, its blade 10/4/2 %). **The boss YAMLs are saved only when missing, so the live files need the loot patch
  of the deploy bundle.**
- **Boss bodies (BossEngine `body/`, `tools/bossforge`).** Bridge Troll, Hollow Lurker, McNugget, Skuldugery and the
  Pathwarden are modelled: a bone tree of painted parts (76 in all, an atlas a boss), built with the pet pipeline
  (PetForge) at boss size. `bossforge.py write` makes the models, the atlases, `boss-bodies.json` (bones, parts,
  named points) and the CustomModelData rows on `music_disc_relic` (9101 and up, append-only in `codes.json`).
  The vanilla mob stays underneath for path finding, hit box and health: `BossBody` makes it invisible, takes its
  armour off (what the armour protected is added to the attribute base, so the fight does not change) and shows what
  it holds as the empty model (CustomModelData 9100 on golden_axe, iron_sword, bow, diamond_sword, netherite_sword).
  The parts ride one anchor display that is teleported to the mob's feet each tick; poses go out every other tick
  with interpolation. `BodyMoves` has the walking (in step with the ground covered), breathing, the head following
  the target, cloth and sacks swaying, and the moves: windup, strike, slam, leap, roar, stagger, draw, loose, reach,
  snap, spread, death, for two families (HUMANOID, BIRD). The rite kits play them from their own beats
  (`RiteKit.move`, `windupMove`/`strikeMove`/`deathMove` per kit); the engine's skills call `bodyMove`; a hit makes
  the body flinch and blink; glowing goes on the parts, never on the hidden mob (`BossBody.glow`). The Pathwarden's
  director turns the body by hand (a giant has no path finding), plays spread for the cyclone, windup and strike for
  the smash, reach for the judgment line, slam for the rebuke, stagger while dazed; at his death the blades leave
  his hands, the head goes with the cut, he kneels by himself (the old dressed giant was sunk into the floor) and
  bursts into his parts. `bodies.enabled: false` in BossEngine's config gives the old dressed mobs back; a
  `boss-bodies.json` in the plugin folder wins over the jar's. Start-up proof line: `[Proof] Boss bodies: ...`.
  `BodyMovesTest` holds the catalog and the moves together and writes the key poses; `bossforge.py poses <dir>`
  draws them as a contact sheet (a look at every move without a server).
- **Boss effects and texts.** On the rite path and the Pathwarden every vanilla particle call goes through
  `Vfx.puff` (Core's shapes); boss lines, the kill recap and loot are HUD notes or the caption plate (`BossSay`),
  never chat. Not converted: the Exile bosses and the dungeon bosses (not part of this round).
- **Boss weapons (Items `BossWeaponLook`, `bossforge/weapons.py`).** Six weapons show their own model in the hand:
  Bridged Axe 9001 (golden_axe), Warped Blade 9002 and Gravwell Cleaver 9004 (netherite_sword), Skuldugery Shortbow
  9003 (bow), Parity Gauntlets 9005 (netherite_axe), Judgment Staff 9006 (blaze_rod). The display block is the
  game's handheld pose, computed for an upright model, not guessed. The codes are set when an item is made and
  again when one is polished, so old drops get the model. The weapons' effects are unchanged (still vanilla
  particles in their listeners: the next step, one weapon at a time, with Robb's eyes on it).
- **The wrecks of the lost patrol (Items `world/PatrolWrecks`).** Eight display scenes inside the wall (a cart with
  a broken axle, a split shield, a camp, tally marks, a skull on a spear, a field forge, the banner, a broken blade),
  each with a click box: 6 to 10 old iron every 15 minutes per player and wreck, a line on the caption plate at the
  first search, a count n/8 as a HUD note, 24 more for the eighth. Only on the server that has the Borderlands.
- **Pack.** `build_served_pack.py` copies `models/item/boss`, `textures/item/boss`, `models/item/weapon`,
  `textures/item/weapon`; `gui_icons.json` has the rows. The served pack must be rebuilt and swapped with the jars.

### Boss hits by gear (2026-12-09 evening, Robb's rule, PR after #353)

Robb: armour, boosters and stats must decide a boss fight; without armour a boss all but kills with one blow, in
good armour with boosters you take him apart; only a few attacks may take a set share. `BossHits` had taken a share
of the player's OWN health bar (defense at 45 %, floor 8 %, cap 45 to 72 %), so every set died in about four blows.

- `combat/BossDamage`: a reference health per boss id (code defaults, because live boss files are never
  overwritten; `config.yml` `damage.reference-health.<id>` overrides, 0 = old rule). Rite bosses 60, Pathwarden 40.
  Every other boss (Exile, dungeons, The Hush) and every hit that comes from no BossEngine boss (the tutorial's
  foe, Gnomon) keeps the old rule until its own numbers are set: one line in that table.
- `BossHits.byGear`: blow = reference x (22 % + 0.42 % a point of strength, 5 to 320) x 100 / (100 + defense), the
  whole defense (equipment stats with socketed boosters, times the shop booster's bonus), no cap by the own health,
  floor 2 % of the own bar. The boss behind a hit is the source entity, else the nearest boss in a fight within 96
  blocks (boulders, minions, waves).
- `BossHits.fixed(player, source, fraction)`: the set-share attack (red "!!", dodge it): the Pathwarden's verdict
  cage and rebuke wave take 72 % whatever you wear, as before. `crush` (leaves 1 HP) is unchanged.
- Blows to kill at strength 40, computed (`BossHitsTest`), nothing played: rite boss: no armour 1, Simple 1,
  Combat I 4, II 6, III 10, IV 17, V 29. Pathwarden (strength 520): Simple 1, Combat I 2, III 4, V 11.
- Start-up line `[Proof] Boss damage: by gear (reference health) for ...`.

**Live round `combatroad` (2026-12-09 18:29-18:39 CET, PR #353 + #354, built from merge `f864908f`; as reported by
the run on Robb's PC, nothing seen in game):** all seven OK, no rollback, no `!!`, every server empty. Items
`88b9e5bc` -> `f609fcf9` and Quests `0c0cd521` -> `632a103c` on the six MMO backends, BossEngine `d294a3ee` ->
`bc761183` on hub, mmo-t, mmo-r, mmo-d, mmo-c. Served pack `48d3c4fc` -> `0e895353` (5671 -> 5768 files: 97 new, 13
changed, none removed; the live pack had no override in the way of the round's codes). `hollow_lurker.yml` and
`pathwarden.yml` patched on mmo-t, mmo-r, mmo-d, mmo-c and the hub ("boss loot as wanted" after the round). Proof
lines of the start: `Borderlands ground: 48922 columns inside the wall (381 x 291 from 90 50), Vex's yard 28
blocks, spawn margin 6`, `Boss bodies: 5 modelled` (11 to 20 parts each), `Boss damage: by gear (reference health)
for bridge_troll 60, hollow_lurker 60, mcnugget 60, skuldugery 60, pathwarden 40`, `Patrol wrecks: 8 of 8 sites lie
on Borderlands ground in world` on mmo-r AND mmo-d (mmo-d's `world` carries the Borderlands zone too; the other
servers say "no Borderlands on this server"). Errors of the start: only the known Essentials line on mmo-r, mmo-d,
mmo-c; no stack line at de.aetherion anywhere.
Bundle: never-merged branch `claude/combatroad-deploy` (`deploy/combatroad`: the `miningfinal` bundle plus
`files.py` (the two loot patches, with `--check`), `loot_state` per server in the dry run, and a `pack_check.py`
that reads the BossEngine jar's `boss-bodies.json` and proves every part, the empty hand and the six weapons answer
on their item models). Two dry runs (the second after PR #354), one go. Backups `backups/combatroad` (46 MB),
rollback `staging/combatroad/rollback.sh --all | --server <alias> | --pack` (a server's two boss files go back with
its jars; jars and pack belong together).
Next: Robb's test in game. Then the weapon effects, one weapon at a time (they still use vanilla particles),
models for the secondary drops, and reference health for the Exile's and the dungeons' bosses when that content is
worked on.

### The boss weapons' effects (2026-12-09 evening, Robb: "bitte die Effekte machen", branch `claude/boss-weapon-effects`)

Until now only the six weapons' models were new; what they did in the air was still dust, sweeps and crits from the
game's particle set (about 110 calls, thinned to a third by the particle diet), and the Gravwell and the Judgment
Staff still wrote chat lines. All of that is gone: every effect of the six is drawn in our own display language.
Computed and unit tested, nothing seen in a client.

- **The kit:** Items `hud/WeaponVfx` (rides on `DisplayVfx`: same font, same cap, same clean-up; no Core change).
  `sweep` (the wake of a swing, turning through its arc in the plane of the swing, both sides), `gash` (a cut that
  opens across a body), `shock` / `seal` (a ring or any round mark run over any surface), `crack` (cracks that
  stay), `stamp` and `mark` (a mark that faces the viewer; `mark` follows a foe and runs down like a clock),
  `trail` (one length of a ribbon), `comet` (a wake that rides a projectile as its passenger), `fling`, `home`,
  `converge`, `drift` (coins, splinters, spores, embers thrown, flying home, falling in, drifting) and `disc` (a
  held mark driven tick by tick). Art: `AetherionItems/tools/gen_weapon_fx_art.py` (13 glyphs E520..E52C in the
  font `aetherion:vfx`, written by `gen_vfx_art.py`; `... gen_weapon_fx_art.py <dir>` draws a preview sheet).
- **Fading rule (in the class comment):** the game glides a text display's opacity as signed bytes, so a glide
  from the bright half into the dim half runs the wrong way and flickers. Glides stay at 128..255, the dim end of a
  fade is set in steps.
- **Bridged Axe:** the heave is a gold wake over the shoulder, a ring where the axe leaves; in the air a broad dim
  ribbon behind the axe and a thin gold one the head carves; a hit is a gold cut (a crit cuts twice), splinters, and
  the toll's coins fly out of the foe and home to the thrower; in a block it leaves cracks. The thrown axe is the
  modelled one now: right size (1.75 blocks), tumbling edge first, lodged with the edge in the wood
  (`BridgedAxePoseTest`; before, the raw model flew 2.8 blocks long and lodged edge up).
- **Warped Blade:** Warp Step's dust is spores (hollow teal rings), chips of nylium and wart, a ring that snaps shut
  where the caster is pulled under, cracks and a ring of light where the fungus breaks out, pods that pop.
- **Skuldugery Shortbow:** the cinder wake rides each arrow (a comet as the arrow's passenger) and leaves a thin
  line of ash that cools; embers off the string, a ring of cinder at the release; hits throw cinders back, a crit
  rings the target in gilt; the calling card burns with a flame; the Enderman pin is three closing rings and the
  stolen blink flowing back.
- **Gravwell Cleaver:** the inflow is a swirl of three arms in two layers that winds into the well, the rim closing
  in, the halo round the core, a held line of pull to every foe; the blast throws the swirl out, with a wave in the
  disc's plane, two jets along its axis and cracks on the floor under it. Timing, pull and damage untouched.
- **Parity Gauntlets:** the first tag hangs the twin mark over the foe and it runs down with the 0.9 s; Twin Sync
  flares both halves, links them with a bolt and throws a ring off each.
- **Judgment Staff:** the beam is a held line with two strands winding round it, the judge's crown a ring over the
  caster's head, each toll a ring over the seal, the verdict stamps the seal into the floor, breaks it, and stamps
  it over every foe it fell on.
- **Hits in melee:** `combat/system/BossWeaponStrike`: the five that are swung have a strike of their own in two
  sizes (plain charged hit; heavy, dash, aerial, finisher, riposte) instead of the rarity crescent.
- **Also fixed on the way:** `DisplayVfx` gave a display's place under its cap of 480 back only while the display
  was still there; one that went with its chunk held its place until the restart. Now every place comes back once.
- **Five older glyphs were too large for the client:** one glyph must fit a page of the client's glyph atlas,
  256 x 256 texels (1.21.1, `FontTexture`); a larger one is not drawn, the client shows its small "missing glyph"
  box in its place. The streak, the bolt, the ribbon and the beam were 512 long and the pillar 512 tall, so every
  `Vfx.streak`, `beam`, `line`, `bolt`, `ribbon` and `pillar` (hub and every backend, the same font) most likely
  never showed what was drawn for it. `gen_vfx_art.py` now halves what is drawn larger (`fit`, the strongest alpha
  of each block, so thin lines and the flat bands stay); height 32 and the proportions are the same, so no code
  changed. `WeaponVfxTest.noGlyphIsLargerThanAPageOfTheGlyphAtlas` holds the rule. Read from the client's code from
  memory, not seen in a client: after the round these older effects may show for the first time.
- Start-up line `[Proof] Weapon effects: kit ready, <n> glyphs ...` on every backend that loads Items.
- Left as they are: the dev prototypes in `TestPrototypeAbilities` (storm, dash, prism, cascade) and other test
  gear still use particles; they are no boss weapons.

### The whole boss fight, the road without Egon, a bar per boss (2026-12-09 night, Robb: "ALLES an den bossen", branch `claude/combat-complete`)

Robb's verdict on the round before: the bodies are right, but the fights around them were the old ones (intros
untouched), the road still talked about Egon, and a boss that left kept its body standing. This round closes that.
Computed, unit tested and looked at on the forge's pose sheet; nothing seen in a client.

- **Egon's quest is gone, with everything that hung on it (Quests).** `welcome_aboard` and `gather_wood` no longer
  exist; no orientation, no harbour gate, no opening orbit, no hint trail, no "Miss Ledger stamps orientation first"
  at Vex. `QuestStoryGate.tutorialDone` is true everywhere but on the tutorial isle (there Morningbell's three
  lessons still gate). `GraduateLanding` files the lessons and the four journal pages for a character that reaches
  the mainland without them. Egon stays at the pier as a man with two lines about fish. Deleted: `OpeningOrbit`,
  `HarbourArrival`, `EgonHintParticles`, `TutorialQuestTrail`, `HarbourOnboardingGate`; `EgonBriefingGUI` is
  `LedgerBriefingGUI`. The road from Miss Ledger to Vex, the hook, the vials and the first rite has no gate left;
  clicking Vex starts it too.
  Nothing points to him any more either: the Hub's first-join card "FIND EGON" is deleted (`starter-hint`, the
  `/hubadmin hint` command and `HubAccess.sendStarterHint`; a leftover `starter-hint` block in a live config is
  ignored), the harbour's line in the spawn menu names the market and the docks, the Discord guide and the guide's
  fallback tip name Miss Ledger, and the Forager's chop demo (no caller left) ends on "Your turn."
- **A boss that leaves takes its body along (BossEngine).** `BossManager.despawn` ends the boss's show
  (`abortCinematic`), drops its body and removes the mob; `BossBody.sweep` (once a second) takes any body whose mob
  is gone. Before, an abandoned boss left its modelled body standing as a statue.
- **A top bar of its own per boss (Core + BossEngine + pack).** `BarChrome.plate` paints the whole bar in the
  title on the clear (BLUE, solid, progress 0) bar: a sunk track, the health as strips tinted in the boss's colour,
  what the last hit took in pale for a beat, the frame with the boss's emblem over it, a marker where a phase
  starts. `BarChrome.Plate`: TROLL (gold rails, toll coin, chains), LURKER (ink, slit eye, fang), NUGGET (straw,
  cracked egg with a crown), ARCHER (a charred arrow, skull), WARDEN (steel, azure and crimson, scales). Art:
  `AetherionItems/tools/gen_boss_plates.py` (called by `gen_bars.py`; glyphs E958..E96A; `preview(path)` draws a
  sheet). `BossBarHud` hangs the plate empty while the boss makes its entrance, sweeps the health in when it
  stands, turns the fill to the late colour once the fight has turned and flickers it white while it turns.
  Other bosses keep the gold frame. `HudTop.look` tells a card what such a bar shows. `BarChromePlateTest` holds the
  geometry (the run in front of the words adds up to nothing; strips edge to edge; titles have a known width).
  Into the served pack: `build_served_pack.py` copies the three plate images and `add_plate_glyphs` puts their
  providers into every `minecraft:default` (replaces its own, adds a missing shift glyph, refuses on a taken
  character); the older bar art (frames, icons) stays the live pack's.
- **Body moves for what is not fighting (BossEngine `BodyMoves`).** `fall`, `land`, `hoist`, `emerge`, `unfurl`,
  `rage`, `cross`, `kneel`, `rise`, `volley` (humanoid), `hatch`, `shake`, `scratch`, `rage` (bird). A body can
  `sink` under its mob, change `presence` (size), `flash`, hide a part and `shed` one (it falls and lies there).
  `bossforge.py poses <dir> [body ...]` draws them (set `BOSSFORGE_MOVES=a,b` for a few).
- **Entrances (each continues its altar rite; the boss cannot be hurt until it stands):**
  Bridge Troll: a bell, the rite's chains come back down taut, money rains along them, he drops, lands on one knee
  in a crater (cracks, a shock, whoever stands close is lifted a hand's breadth), stands up, hoists the axe,
  bellows. Hollow Lurker: only two hands come out of the pool and grope, they slam on the rim, it hauls itself out,
  the eyes open last, the blade comes up. McNugget: the egg, a wing-beat out of the shell, he beats himself dry,
  rakes the ground like a bull and crows. Skuldugery: the pyre lights and gives his bones back one by one, the
  ember in his chest catches, eyes, cloak, bow, one burning arrow into the sky that comes down as embers.
  Pathwarden (had none): kneels dark like a statue, the right blade catches azure, the left crimson, the eyes open,
  he stands, crosses the blades and tears them apart; his music starts when he stands, his name falls after.
- **Turning points:** `RiteKit.turn` plays the kit's own move (troll beats his chest, lurker curls and opens,
  McNugget flaps beside himself, the archer holds the bow at the sky while his ring of arrows comes down); the
  engine's own holds cannot cut it short. The plate changes colour, the sky deepens.
- **Ends:** the troll's axe, the lurker's blade and the archer's bow fall out of their hands; the lurker reaches up
  once more while it is pulled under; the archer's ember goes out before the bones fall; of McNugget a roast
  chicken comes down. The Pathwarden's end is as it was.
- **A sky per fight (`fx/FightSky`, Core `SkyClock`):** the hour of the day glides for everyone within 40
  blocks (let go beyond 56, on world change, at the end): troll golden hour then burning dusk, lurker nightfall
  then midnight, McNugget dawn, archer after sunset. `SkyClock` sends the hour at once through ProtocolLib (the
  server's own packet comes once a second and a sky moved by it jumps). A player whose sky something else holds
  is left alone. Pathwarden: deep dusk from the moment he is there, midnight from his last judgment (25 %) on, and
  the day comes back while he falls.
- **No vanilla particle in the Borderlands (Core `ParticleDiet`, Items).** Robb 2026-12-09: "in der borderlands
  wieder diese drecks vanilla partikel ... so ein rotz soll weg". Two layers. The sources on the road are rebuilt:
  the altar's magenta dust column is Core's `LightPillar` (shown within 48 blocks, gone while a rite runs), the
  altar rite's accents and its floor ring go through `Vfx.puff` and `Vfx.ring`, the grappling hook's crit sparks
  are gone (its rope is the display line), and no debuff of a boss or a Borderlands mob shows the vanilla potion
  swirl any more (icon only: boss projectiles, `PotionSkill`, T2 mechanics, Pathwarden, crypt poison). Under it the
  net: `ParticleDiet.quiet` names a place (a rectangle, or with `quiet(name, world, minX, minZ, width, columns)`
  only the columns a table marks) in which every `WORLD_PARTICLES` packet is dropped by the particle's own
  position. `BorderlandsGround.nameQuietPlace` names the land's own columns from the ground table (inside the
  wall, the wall, the hills that close it) and 4 blocks around them, NOT the table's rectangle: that also holds
  ground that is not Borderlands (the Forager's grove east of the wall, the meadows, the strip in the west), and
  particles there stay as they are. Only on a server whose main world has the Borderlands zone. Start-up line
  `[Proof] Vanilla particles OFF in the Borderlands (world, x a..b, z c..d, n columns) ...`, or `[Proof] Vanilla
  particles: no quiet place on this server (...)`.
  The closed PR #357 dropped every particle on all of mmo-r instead; that is still possible
  (`particles.none-servers: [mmo-r]` in Core's config) but not the default, because outside the Borderlands the
  forge fire, the chimney smoke and the lamp flames of the Mining Isle, Strike Rhythm's sparks, NPC flourishes and
  every weapon that is not a boss weapon are still drawn with particles and would simply be missing. Inside the
  quiet place that is true for such weapons too (they show nothing until they get effects of their own).
  `ParticleDietQuietTest` holds the rectangle and the column rule, `BorderlandsGroundTest` the land's places
  (altar, camps, Ribcage quiet; grove, meadow, west strip, Miss Ledger's desk not).
- **Sounds:** recorded sound events only, as before; each entrance has its own motif (toll bell and chains; warden
  clicks and steps; a parrot that imitates a ravager; bone blocks and a blaze; beacon and trident).
- Left as they were in this round: the altar rites' ten seconds (then `RiteSummonShow` in Items), the signature
  moves and their tells. Robb's verdict: that was wrong, "ALLES" means every attack too. The next section ("Every
  rite, attack and end in the boss's own models") rebuilt all of it; `RiteSummonShow` no longer exists. Unchanged:
  the damage rule, loot. Exile and dungeon bosses are untouched.

**Live round `bosscomplete` (2026-12-09 21:54-22:04 CET, PR #358 + #359 with the weapon effects of PR #356, built
from merge `51829c64`; as reported by the run on Robb's PC, nothing seen in game):** all seven OK, no rollback, no
`!!`, every server empty. Core `04182452` -> `3d66bebf` on all seven, Items `f609fcf9` -> `33950b03` and Quests
`632a103c` -> `83ac9821` on the six MMO backends, BossEngine `bc761183` -> `87c20f60` on hub, mmo-t, mmo-r, mmo-d,
mmo-c, Hub `fc060ebb` -> `c5976c5f` on the hub and mmo-r, Foraging `6bbda348` -> `6f0ce634` on mmo-t, mmo-r, mmo-i,
mmo-c. Served pack `0e895353` -> `a513eddb` (5768 -> 5784 files: 16 new, 7 changed, none removed; font
`aetherion:vfx` 39 glyphs, the five glyphs that were larger than an atlas page now fit, the boss plates are in the
default font). Proof lines of the start: `Weapon effects: kit ready, 20 glyphs ...` on the six MMO backends,
`Boss bodies: 5 modelled` on the five with BossEngine, `Vanilla particles OFF in the Borderlands (world, x 86..474,
z 46..344, 83022 columns)` on mmo-r and mmo-d. Errors of the start: only the known Essentials line on mmo-r, mmo-d,
mmo-c; no stack line at de.aetherion anywhere. The round `weaponfx` (PR #356 alone) was staged but never run; this
round replaced it, its folder `staging/weaponfx` on the host is dead.
Bundle: never-merged branch `claude/bosscomplete-deploy` (`deploy/bosscomplete`: six plugins, each server gets the
ones it already loads; `pack_check.py` also proves the plate glyphs and the 256 texel limit per glyph cell; the
proof check wants the quiet place on mmo-r). Two dry runs (the second after PR #359), one go. Backups
`backups/bosscomplete` (55 MB), rollback `staging/bosscomplete/rollback.sh --all | --server <alias> | --pack`.

**A flaw of the round, fixed in `main`, NOT live yet (rides with the next round):** the quiet place was also named
on mmo-i and mmo-m. Their `world` carries a zone of the Borderlands profile somewhere else (the wrecks say "no
Borderlands on this server" there), and the round only asked whether such a zone exists. There the filter drops
server-sent particles in the land's columns of a world that has no Borderlands. The fix asks one question for the
wrecks and the quiet place, `BorderlandsGround.landHere`: a Borderlands zone covers the first patrol wreck
(`MobZoneService.borderlandsCovers`); the altar's light column asks the same for the altar. After the next round
the start-up line on mmo-i and mmo-m must be `[Proof] Vanilla particles: no quiet place on this server`.
(It did not come true: see "Still open on mmo-i and mmo-m" under the live round `bosspolish` at the end.)
Next: Robb's test in game.

**Small combat fixes from Robb's test of round `bosscomplete` (2026-12-09 night, PR #361; live since 2026-12-10
02:34 CET with round `bosspolish`).** Cinder (`ash_scout`) has her own painted cast skin (`skins/cast/ash_scout.png`, slim, `paint_skins.py`,
signed on first start like the rest). Her camp is a yard like Vex's: `BorderlandsGround.inCinderCamp` (16 blocks round
141.5 118.5) means nothing spawns there (`spawnable`, `BorderlandsRiteService.isMobSafeZone`), no monster hunts a
player in it, one in it is sent away. The patrol wrecks give one thing more besides the iron, drawn at random
(`PatrolWrecks.Find`: silk, barb, cooked beef, arrows, gold nuggets, bones, now and then emeralds). The burning overlay is
`block/fire_1` in the pack (`tools/gen_fire_overlay.py`, in `build_served_pack.COPY`): low soft flames along the
bottom of the screen; the same texture is used for burning mobs and one side variant of fire blocks, which now burn a
little lower. The hub's `wastes` soundscape (the Borderlands district of the origin map) lost its wolf howl.
Not seen in game.

### Every rite, attack and end in the boss's own models; the grappling hook (2026-12-10 night, PR #362, live)

Robb's test of round `bosscomplete` (2026-12-09 22:30-22:56 CET): bodies, movement, bars, weapon effects and the
fights of McNugget, the troll and Skuldugery are right and stay. But: "das is schonwieder nich vollständig das, was
ich meinte ... du solltest ALLES polishen." The round before had kept the altar rites, the signature moves, the
vanilla projectiles and the old props next to the new bodies. The rule since then: for a boss, everything means the
rite, the entrance, EVERY single attack with its projectiles and tells, the turning point, its minions and its end.
Computed, unit tested and looked at on the forge's sheets; nothing of it seen in a client.

- **Modelled props (BossEngine `body/BossProps`, tool `BossEngine/tools/bossforge/props.py`).** 37 models in six
  sets on `MUSIC_DISC_RELIC` CMD 9301..9338 (catalog `boss-props.json`, codes pinned in `prop_codes.json`; 9318 was
  the one-piece toll gate, retired for post and bar, its code is not used again):
  `lurker` (fang, hand, pool, tendril), `nugget` (egg, cracked egg, both shell halves, shard, nest, yolk, feather,
  crown, roast, golden egg), `troll` (coin, pile, chain, chest, toll, splinter, post, bar), `skull` (arrow,
  pyre, bone, ash, badge, log), `warden` (both swords, bar, lintel, slab), `hook` (head, line, item). `python3
  props.py preview <dir> [set ...]` draws sheets, `python3 props.py write` writes models, textures, the catalog and
  the registry rows in `AetherionItems/tools/gui_icons.json`. `build_served_pack.py` copies the two `prop` folders.
  Start-up line `[Proof] Boss props: <n> modelled props in 6 sets ...` where BossEngine runs.
- **One stage for all of it (`instance/rite`).** `Stage` owns a fight's displays and runs its little shows
  (`Anim`), `Shot` is something a boss shoots or throws as the model it is (no vanilla projectile under it; it
  flies its own arc and hits what its path crosses), `Fx` draws marks on the floor (`Zone`, `Ring`) and the small
  pieces. No display of a boss fight carries the game's glow outline any more (it shows through the ground: Robb's
  "umrandung ... sieht man immer, auch unter der erde"); "white means move" is full light instead.
- **The rite at the altar is the boss's own (`RitePrelude`, Core `BossSpawnAccess.prelude`).** The ten seconds
  between the vial and the body used to be a show of scaled vanilla blocks in Items that knew nothing of the
  arrival. Now Items' `BorderlandsRiteService` asks BossEngine for the prelude, each kit builds its set there and
  the arrival takes that set over where the rite leaves it (`RitePrelude.take`): one entrance from the first second.
- **Hollow Lurker (`LurkerKit`).** Rite: the floor goes black round the vial, tendrils grow on the rim, two hands
  feel about. Arrival out of that pool. The Maw: a pool with a cyan rim and eight fangs that close over the middle.
  RING_BURST: teeth run out through the floor ring by ring. Frenzy: the dark rises. End: four hands pull it under
  in three pulls, the light is torn out of its chest, the fangs close, the pool winds shut. No outline anywhere.
- **McNugget (`NuggetKit`).** Rite: straw, a nest round the vial, an egg drops in and grows to the size of a shed.
  Arrival: it cracks, the cap flies off, he stands in the cup at a tenth of his size and grows. EGG_SHOT is the
  modelled egg leaving the beak; the lobbed egg lands in a nest inside a yolk mark; a burst egg throws shell, the
  white runs out with the yolk standing in it. Panic: a tornado of feathers, six eggs jumping out of the floor. His
  brood (MINION_SPAWN, four chicks from the sky) wears his own body at a chick's size from the tick it is raised
  (`RiteKit.raised`, clip `flutter`). End: he swells, lays in panic, goes off; a roast on a platter with his crown.
- **Bridge Troll (`TrollKit`).** Calmer: `pace()` 1.3 (a third more time between his leaps), a breath after each
  slam. Rite: his toll gate comes up, chains run down onto its posts, the chest of takings drops, it rains money.
  Arrival: he comes down through his own gate. Toll Sweep and Gold Rush are told in rows of his coins, the rolling
  toll is his coin as tall as a man on a road of coins, the storm is a vortex of his own gold (no lightning: a
  column of gold comes down). End: his hoard buries him, one arm is left, a last coin drops into the open hand.
- **Skuldugery (`SkullKit`).** One weapon, drawn the way a player sees their own bow: the bow has three looks
  (strung, half, full) and the string hand is on the string of the one that shows. Every arrow is his modelled ash
  arrow: ARROW_SHOT, Ash Rain, the ring of the turning point, his guard's, the last one. Rite: charred logs stack
  themselves, four arrows stand burning, his bones go into the fire. Arrival out of that pyre. His guard
  (MINION_SPAWN) are lesser archers in the same bones that claw out of ash and draw the same bow. End: one last
  arrow at the sky, the fire takes him back piece by piece, his arrow comes down through what is left.
- **Pathwarden (`PathwardenDirector`, `rite/WardenFx`).** Everything is done with his two modelled swords; the
  light sword, the particle blades and the beam are gone. Entrance (156 ticks): a shrine of four slabs, his swords
  fall out of the sky into the ground in front of it, he knocks, the slabs open, he rises and claims them. Cyclone:
  clip `whirl`, the points draw the circle. Smash: `poise` then `ram`, the azure blade goes into the floor where the
  blow is. Rebuke: both points into the floor left and right, the wave runs from them. Verdict: a cage of gate
  bars. Judgment: he casts the crimson blade at the sky (`cast`), it hovers over the marked ground and falls
  (`condemn`), then flies back into his hand. End: his own two swords turn on him and take his head, then plant
  themselves left and right of the path. The clips are solved against the rig (`BodyMovesTest
  .thePathwardensBladesAreInTheFloorWhereTheBlowIs`).
- **Minions.** `MinionSpawnSkill` hands every minion to the boss's kit in the tick it is raised (`RiteKit.raised`),
  so no vanilla mob is seen for a moment; a beaten minion is removed at once (no vanilla puff of smoke).
- **Grappling hook (Items `GrapplingHookListener`).** The item has its own model (`fishing_rod` CMD 9007,
  `BossWeaponLook`). A shot throws a modelled hook head on a modelled line (no fishing bobber, no glass beads, no
  outline): it flies out at 6 blocks a tick, bites into the block with chips of that block, hauls the player in
  and lifts them over the edge when the hook sits in a wall up to two blocks under its top. It also takes hold of a
  monster within reach and pulls the player to it. A miss flies out 24 blocks and comes back. Sneak lets go. Of
  its texts only two short notes on the action bar lane are left (no hold in this world, nothing in reach; German
  and English); the rest is sound. `GrapplingHookModelTest` holds the codes against the forge's catalog and the
  pack registry. The lore of the item is unchanged.
- Not done, said plainly: nothing seen in a client (sizes, timing and poses are computed and checked on sheets).
  The hook's monster hold and the lift over an edge are new behaviour. Boss narration notes (the YAML `DIALOG`
  lines) are still English. Exile and dungeon bosses are untouched.

**Live round `bosspolish` (2026-12-10 02:25-02:34 CET, PR #360 + #361 + #362, built from merge `3aca638c`; Robb's go
was given in advance before he went to sleep; as reported by the run on Robb's PC, nothing seen in game):** all seven
OK, no rollback, every server empty. Core `3d66bebf` -> `7ca5b6ab` on all seven, Items `33950b03` -> `47b92be0` and
Quests `83ac9821` -> `d48f8cbd` on the six MMO backends, BossEngine `87c20f60` -> `3359f0a5` on hub, mmo-t, mmo-r,
mmo-d, mmo-c, Hub `c5976c5f` -> `61f12cf3` on the hub and mmo-r. Foraging is not in the round. Served pack
`a513eddb` -> `480320d0` (5784 -> 5831 files). The pack check of the run: 37 of 37 boss props, 78 of 78 parts of the
five boss bodies, `fishing_rod` 9007 shows `prop/hook/item` with all seven rod codes of the live pack kept,
`block/fire_1` 16 x 256 new. Proof lines of the start: `Boss props: 37 modelled props in 6 sets [hook, lurker,
nugget, skull, troll, warden]` and `Boss bodies: 5 modelled` on the five with BossEngine, `Weapon effects: kit
ready, 20 glyphs ...` on the six MMO backends. Errors of the start: only the known Essentials line on mmo-r, mmo-d,
mmo-c; no stack line at de.aetherion anywhere.
Bundle: never-merged branch `claude/bosspolish-deploy` (`deploy/bosspolish`: five plugins, each server gets the ones
it already loads; `go.sh` looks into the jars for the pieces of the three PRs; `pack_check.py <live> <new>
<BossEngine jar>` proves every prop and body part of the jar's catalogs in the pack). The first dry run on the PC
stopped at that pack check before anything was touched: the check demanded a look for a cast rod in the
`fishing_rod` model, and the live pack has none (seven custom rod codes, no cast predicate; older than this round).
The check now compares the rod model with the live pack; the second dry run was clean, then the go. Backups
`backups/bosspolish` (53 MB), rollback `staging/bosspolish/rollback.sh --all | --server <alias> | --pack`.

**Still open on mmo-i and mmo-m (not a fault of this round, no error in the log):** PR #360 did not take the quiet
place away there. At plugin enable both still print `[Proof] Vanilla particles OFF in the Borderlands (world, x
86..474, z 46..344, 83022 columns)`, and two to three seconds later the wrecks print `Patrol wrecks: no Borderlands
on this server, none placed.` So at enable `BorderlandsGround.landHere` is true there (a Borderlands zone of their
`mob-zones.yml` covers x194 z107; "the zone lies somewhere else" in the paragraph on round `bosscomplete` was a
guess and is wrong), and 40 ticks later `PatrolWrecks.borderWorld` says no. Two causes fit and were not told apart
(that needs those servers' start log and files): `MobZoneService.run` moves the zone onto the area marker
(`syncBorderlandsToArea`, first at tick 40, just before the wrecks ask; the log would say `Synced Borderlands mob
zone to area marker`), or the zone stays and no loaded world carries the ground's world name (`borderWorld` also
wants `BorderlandsGround.active` for a loaded world; `landHere` does not). The fix that holds for both: name the
quiet place by the wrecks' own answer at the wrecks' own time (`borderWorld() != null`, after the zones have
settled), not at enable. Effect until then: at most server-sent particles do not show in those columns of a world
called `world` on the two servers, as since round `bosscomplete`. No wrecks stand there.
Next: Robb's test in game.

## Boss summoning for every boss, and the Exile's rifts (2026-12-10 night, branch `claude/boss-summoning`)

Robb (2026-12-10 02:13 CET): "noch irgendein geiles Beschwörungskonzept ... Man muss irgendwie diese Fiolen bekommen
können, man muss irgendwie die Bosse machen können. Das muss alles geil sein." Groundwork for the Fable thread that
overhauls the Exile bosses next: one summoning concept and its rules for all bosses, where every boss lives, how
the Exile's vials are earned. The full picture and the hooks are in **`docs/BOSS_SUMMONING_HANDOFF.md`**. Bosses'
looks are untouched. Compiled and unit tested (existing suites), nothing seen in a client.

- **The Exile's rifts (Items `world/ExileRifts`).** In each of the four boss districts of `aetherion_exile` (crater,
  Little Theatre, observatory, Root-Ground) a rift opens now and then near a player who is there, marked by a
  `LightPillar`; walking up breaks it open: a wave of shades, then their core. Fighters take the boss's resonance
  (+1 a kill, +3 the core, +6 each at the close); 24 forms that boss's vial in the bag. Each closed rift tells a line
  of what happened there (caption plate). One rift per district, none while its boss is awake; shades stay at their
  rift, never burn, drop nothing, vanish before the vanilla death puff, are kept by `NaturalSpawnGuard`. Numbers in
  `exile-rifts.*` (Items config, code defaults). Start-up line `[Proof] Exile rifts: 4 districts on aetherion_exile`.
  The Keeper's brewing (isle finds + coins) stays as the other way; his desk now names the rifts.
- **Paid on wake, keys back when a boss leaves (Core `exile/ExileSummons`).** The Exile sites record who paid when
  their boss is up; BossEngine reports `fell` (death) and `left` (any despawn of the last of its kind), and a boss
  that left gives the payer the vial or the Aetherion Summons back (offline: at the next join). `abandon.templates`
  defaults now include `hollow_sun`, `hanging_saint`, `dungeon_aetherion` (reach 96 blocks for these).
- **Latecomers join for free.** Seraphine: the music box hauls a latecomer onto her stage (`BossSpawnAccess.join`).
  Aetherion: the Great Doors let you through while he is up and take nothing. Last Seed: the Maw is a free door;
  the vial is taken on the plaza when the Unbroken wakes (hold it in hand; `WorldEaterSite.payForWake`), so nobody
  pays to join a running fight and a reset no longer lets the statue wake for nothing.
- **Site texts and particles.** `ExileDoors`' ambience, music box threads, portal rings and the vial puff are `Vfx`
  now (no vanilla particles); its last chat line and the Last Seed's reset line went to the action bar lane.

## Every Exile boss in its own matter; the rifts' shades, the site rites (2026-12-10 night, branch `claude/exile-boss-overhaul`)

Robb (2026-12-10 01:13 CET): "die ganzen anderen Bosse, die jetzt schon im Exil quasi verlinkt sind ... ebenfalls
overhaulen, wie jetzt die T1-Bosse ... die Attacken der Bosse, die Modelle, die Sounds, oben die Bossbar. Das muss
alles quasi bei denen overhauled werden." Step two of the night's chain, on top of the summoning round (section
above, `docs/BOSS_SUMMONING_HANDOFF.md`). Compiled, unit tested (`ExileRigsTest`, `ExilePiecesTest`,
`BodyMovesTest`), every piece and every shade looked at as a rendered preview; **nothing seen in a game client.**

**What an Exile boss was before:** a rig of dozens of displays, each a scaled *vanilla block* (`BlockDisplay`), with
its projectiles, props and spoils built the same way, vanilla particles under the effects, the shared gold bar, a
glow outline on several parts, English chat lines at the spoils. **What it is now:** every one of those displays
shows a sculpted, painted piece of the boss's own set from the pack. The fights' scripts (timing, patterns, damage)
are the hand-built ones and stay; what a player sees and reads is new.

- **Own matter (BossEngine `body/BossBlocks`, catalog `boss-blocks.json`, tool `tools/bossforge/exile.py` +
  `exile_kits.py`).** 647 pieces in 7 sets on `MUSIC_DISC_RELIC` from custom-model-data 9401
  (`exile_codes.json` keeps a code for good): `sun` 153, `saint` 129, `aetherion` 101, `nihil` 89, `unbroken` 88,
  `helios` 78, `sites` 9. A piece fills exactly the unit cube a block display fills under the same matrix, so every
  rig keeps its animation: `BossBlocks.spawn/show(set, piece, material)` resolves the look (`<piece>@<material>`),
  then the piece, then the set's plain matter (`m_<material>`), and only then falls back to a real block (logged
  once as `Boss matter: nothing modelled for ...`). World blocks that are *meant* to be blocks (the terrain the Last
  Seed eats and spits, the vault's little world) are named in the catalog's `ground` list and stay silent. Start-up
  line `[Proof] Boss matter: 647 modelled pieces in 7 sets [...]; no Exile boss shows a vanilla block.`
  `python3 exile.py write` regenerates models, textures and both catalogs; `exile.py preview <dir> [set]` renders.
- **A bar per boss (Core `BarChrome.Plate` SUN, SAINT, HERALD, HELIOS, UNBROKEN, NIHIL, AETHERION; art
  `plates_exile.png`, glyphs E96B..E978, `gen_boss_plates.py`; `BossBarHud`, `HeliosBars`).** No Exile boss shows
  the shared gold frame any more. `build_served_pack.py` copies `item/exile` and `plates_exile.png`.
- **The rifts' shades wear bodies (tool `bossforge/shades.py`, BossEngine `body/Wardrobe`, Items `ExileRifts`).**
  Twelve modelled bodies, ten parts each (`boss-bodies.json` now 17 bodies, 198 parts, codes 9101..9298; props keep
  9301..9338): crater `shade_sunguard`, `shade_guardsman`, core `shade_caedmon`; theatre `shade_extra`,
  `shade_prompter` (floats), core `shade_lead`; observatory `shade_watcher`, `shade_novice`, core
  `shade_astronomer`; Root-Ground `shade_gardener`, `shade_brood`, core `shade_seedling`. `Wardrobe` drives a body
  on any mob (wind-up when its target is within 3.2, strike on the hit, flinch, shatter on death);
  `BossSpawnAccess.dress(mob, bodyId)` is the Core door. The shades' base mobs are silent and unarmed now (no
  skeleton, so no vanilla arrow), each district has a recorded voice for hit and death.
- **A rite at every Exile site (BossEngine `instance/rite/ExileRites`, behind the same
  `BossSpawnAccess.prelude` the Borderlands altar uses; Core `ExileDoors` calls it and keeps its `Vfx` wind-up only
  as the fallback):** the crater's crown of rays and crust round the rising sword (`hollow_sun`), the key turning
  in the music box with three gold threads and four notes (`hanging_saint`), the sixteen mask shards closing into a
  ring round the heart (`helios`), fangs and the eye in the Maw (`world_eater`), five seals lighting on the bell
  strokes with an ember seam (`dungeon_aetherion`). Caedmon's sword (`HollowSword`) is six modelled pieces
  (`sites/sword_*`, `BossSpawnAccess.piece(key)`), no outline, its sparks through `Vfx`.
- **Spoils in the boss's matter:** `HollowReliquary` (set `sun`, its star a `sun/star`), `SeraphineMusicBox`
  (`saint`), `WorldEaterBonusChest` (`nihil`, the eye a `nihil/eye`), Helios' `StarVault` and `StarseedReliquary`
  (`helios`). No glow outline, their lines on HUD notes and the action bar lane in German (`BossSay.note/hint`),
  not in chat.
- **Text:** the YAML dialog lines of the Hollow Sun and Aetherion and the banner titles are German for a German
  player (`BossTitlesDe`); `BossSay.near` routes through it.

**Checked one by one (body, arrival, every attack with what it throws, turning points, end, bar, spoils):**

| Boss (template) | Body | Attacks, each drawn only from the boss's set | Also |
|---|---|---|---|
| The Hollow Sun (`hollow_sun`) | 17 armour plates, two cores, mace (`sun`) | SWIPE, LANCE, SLAM, STARCALL, CORONA, FLARE, PROMINENCE, WELL, FOLD, NOVA, BROKEN | site rite, IGNITION, STARFALL, death, plate SUN, own fight sky, reliquary; the old armour-stand husks are not spawned |
| Seraphine (`hanging_saint`) | puppet of 77 pieces, two hands of 20 (`saint`) | PLUMMET, PENDULUM, NEEDLEWORK, PIROUETTE, PALM, GRASP, LUNGE, TRAPDOOR, WALTZ, FIST, RESTRING, ENCORE, STITCHES | music box rite, raising, transitions, death, plate SAINT, audience of doll heads (was a vanilla skull item), music box spoils |
| The Herald (`helios`, first fight) | 18 pieces `helios/h_*` | BladeSwarm, BlinkStrike, LaserCage, MirrorVolley, PlatformFall, SunLance | star ring rite, plate HERALD |
| Helios (`helios`, requiem) | mask of 16 shards, three hearts, blade (`helios/r_*`) | ArenaBreak, DebrisField, GeometryCage, MeteorRain, PlasmaRings, PortalBeams, SeismicBomb, Singularity, SolarFlares, SolarWind, Supernova | dying star, arena, plate HELIOS, star vault + reliquary |
| The Unbroken (`world_eater`, statue) | 56 pieces (`unbroken`) | HAMMER, FAULT, KEYSTONE, STRATA, WEIGHT | Maw rite, waking, breaking, plate UNBROKEN |
| Nihil, the Last Seed (`world_eater`) | serpent of 51 pieces, fangs, eye (`nihil`) | LUNGE, SWEEP, DEVOUR, INHALE, BREATH, SPIT, UNMAKE, SNAP, GNASH, BROKEN | sky rift, gate props, plate NIHIL, bonus chest |
| Aetherion (`dungeon_aetherion`) | dragon of 79 pieces (`aetherion`) | WAKE, CINDERFALL, TALON, VOLLEY, METEOR, LANDED, TAKEOFF, SWEEP, BREATH, ERUPTION, LUNGE, LASH, CLAW, BROKEN | Great Doors rite, THRONE, LAST_SKY, plate AETHERION |

The sweep behind the table: no `BlockDisplay` spawn, no glow outline, no vanilla title, no vanilla item sprite and
no chat line to a player left in the Exile fights' code (chat only answers staff commands: `StageSweep`,
`HeliosCommand`, the Last Seed's builder); particles go to Core `Vfx` (`ShapeFx.puff`, `WeFx`; the one
`spawnParticle` left in `WeFx.stream` is the fallback for a server without Core's renderer), the two `FLASH`
glares are `Vfx.burst` for the one player; base mobs are invisible; the YAML skills of these bosses are only
DIALOG (HUD note), SOUND and PARTICLE_AURA (own motes).

**Left as it is, and why (say so when asked):**
- The fights' scripts (what an attack does, its timing, its damage) and their sound scores (120 to 190 recorded
  cues a fight) were hand-built with these bosses and are unchanged. New recorded sounds only for the shades and
  the site rites.
- Silhouettes follow the rigs' box layouts: a piece is sculpted and painted inside the box its block had.
- About a hundred tell strings on the action bar are still English (the Sonnet cleanup after this).
- Terrain the Last Seed eats and the vault's little world are real blocks on purpose.
- Core `VeilFog` still sends one vanilla DUST particle in the Exile (area thread). `AshenSheathDirector`, the
  Sandbox and Sparky (not Exile bosses) still use vanilla particles, so `particles.none-servers` is unchanged.
- The Hush has no home and was not touched. `BossDamage` reference lines: balance pass.
- The Great Doors' facing (+x) and the rites' spots come from the sites' coordinates in `ExileDoors`, not from a
  look in the game.

**Live round `exilebosses` (2026-12-10 05:03-05:12 CET, PR #365, built from merge `007d2d3d`; Robb's go was given
in advance before he went to sleep; as reported by the run on Robb's PC, nothing seen in game):** all seven OK, no
rollback, every server empty. Core `ba535e36` -> `800e28ad` on all seven, Items `dffe46df` -> `333a9d6f` on the six
MMO backends, BossEngine `6f70c278` -> `0c8e2835` on hub, mmo-t, mmo-r, mmo-d, mmo-c; Quests and every other jar
stay as they were. Served pack `480320d0` -> `5081a958` (5831 -> 6618 files: 787 new, 3 changed, none removed). The
pack check of the run: 647 of 647 pieces of boss matter, 198 of 198 parts of 17 bodies, 37 of 37 boss props still
answer, `fishing_rod` 9007 with all eight live overrides kept, the Exile plates E96B..E978 in the default font.
Proof lines of the start: `Boss matter: 647 modelled pieces in 7 sets ...; no Exile boss shows a vanilla block.`,
`Boss bodies: 17 modelled` and `Boss props: 37 modelled props in 6 sets` on the five with BossEngine, `Exile rifts:
4 districts on aetherion_exile, a vial takes 24 resonance` on mmo-c. Errors of the start: only the known Essentials
line on mmo-r, mmo-d, mmo-c; no stack line at de.aetherion anywhere. The known `!!` of the round before is still
there on mmo-i and mmo-m (a quiet place named although they have no Borderlands; section "Still open on mmo-i and
mmo-m"), untouched by this round.
Bundle: never-merged branch `claude/exilebosses-deploy` (`deploy/exilebosses`: three plugins, each server gets the
ones it already loads; `go.sh` looks into the jars for the pieces of PR 362, 364 and 365; `pack_check.py <live>
<new> <BossEngine jar>` proves every piece, body part and prop of the jar's catalogs in the pack). Rehearsed in the
cloud before the run (pack build on a stand-in pack, dry run, go, rollback on a stand-in rig); the PC's dry run was
clean at the first try. Backups `backups/exilebosses`, rollback `staging/exilebosses/rollback.sh --all | --server
<alias> | --pack` (jars and pack belong together: the new jars with the old pack show the missing model where a
piece should be).

## Every attack of the Exile bosses in the fights' effect language; what they throw, sculpted (2026-12-10 morning, branch `claude/exile-attacks`)

The second pass over the seven Exile bosses, the same night. The first pass (section above) changed what every
display shows and left the attacks' own drawing as it was; by Robb's measure for the Borderlands bosses ("ALLES:
every intro, every death, EVERY single attack and its projectiles", 2026-12-09 22:56 CET) that is the same miss
again: an old attack next to a new body. This pass goes through every attack of all seven. Compiled, unit tested
(`ExilePiecesTest.everythingThrownIsSculpted`), every new piece looked at as a rendered preview; **nothing seen in
a game client.**

**What changed**
- **`instance/rite/Beats` (BossEngine): the beats of an attack in the kit the Borderlands bosses and the boss
  weapons draw with (`instance/rite/Fx`, Items `WeaponVfx`).** One `Beats` per fight in that boss's `Look` (colours,
  what flies off it, its seal, four recorded sounds): the ground a blow will land on (`ground`: a rim with a slow
  swirl in the boss's colour, white for the last beat), the lane or cone it will take (`lane`, `cone`: ribbons,
  white for the last beat), the wake of a swing (`cut`, `chop`), a landing (`landing`: two rings, a crack in the
  floor, pieces thrown up), a burst in the air (`blast`), the ribbon behind something thrown (`ribbon`, `lance`),
  what gathers before a cast and is shed after it (`gather`, `shed`), a ring that runs out or in (`pulse`, `seal`),
  a sign in the air (`sign`), the gash on a player who was hit (`wound`: only when the hit landed, not when it was
  parried or rolled through), and the three big moments (`arrival`, `turning`, `ending`). Every beat is guarded: one
  that fails is logged once and left out, the fight goes on. The field is called `blows` in every fight
  (`beats` was taken); in the Helios package it is `ActScript.blows()` and `Attack.blows`.
- **"White means move" is back.** The fights' tell props flashed by switching the game's glow outline on; the first
  pass took every outline off (it shows through the floor), so the last beat of a tell no longer read. The Saint's
  `Telegraph` and the Last Seed's `Circle` are a kit zone now (`Fx.Zone`, white flash five ticks before the hit),
  their `Lane`s a ribbon that turns white, their `Shockwave`s a kit ring; Aetherion's lanes and cones and the
  Hollow Sun's are ribbons (`Beats.lane/cone`).
- **A recorded sound layer per boss** under the fights' own scores (never more than one of a kind in three ticks):
  a tell, a landing, a cut and a burst sound per `Look`, all recorded game sounds.
- **What they throw is sculpted (`tools/bossforge/exile_kits.py`, "what they throw"; 135 new pieces, the catalog
  has 782 now, codes up to 10182).** A boss in a sculpted body still threw its matter as stretched cubes. A fight
  asks for a thrown thing by name and material now (`<piece>@<material>`; no plain name is written, so a material
  nobody sculpted falls back to the boss's matter): Seraphine's `needle` (a point in the boards, gold thread under
  the eye), `needle_eye` and the darning `bolt`; the Unbroken's `slab` (torn underside, violet seam) and `column`
  (rock that steps in and leans), `debris` for it and for Nihil; Helios' `meteor`, `debris`, the seismic `bomb`
  (an iron ball in gold straps; it was the one vanilla block left, a heavy core) with its `stud`s, the `flare` and
  its `corona`, the mirror's `sliver`, the laser cage's `emitter`, the solar wind's `pylon`; Aetherion's `ember`
  and `corona`, the falling `sun` with its `sunray`s, the `ash` spears of the eclipse, the chain `pylon`,
  `debris`. Ground blocks stay ground blocks, also under a name (`BossBlocks.missed` no longer reports them). The
  Hollow Sun's lances, meteors, shards and shells were sculpted in the first pass.

**Checked one by one (wind-up, blow, aftermath; what is thrown):**

| Boss | Attack | What it shows now |
|---|---|---|
| Hollow Sun | arrival, IGNITION, STARFALL, death | pieces gather, arrival ring and seal; ignition burst; the starfall lands with a crack and the turning seal; three endings |
| | SWIPE | arc as ribbons, white for the last beat; the wake of the mace; gash on a hit |
| | LANCE | lanes as ribbons; burst at the launch, a ribbon behind every lance |
| | SLAM | cone as ribbons; the chop on the way down; landing with thrown pieces |
| | STARCALL | a zone under every meteor, a ribbon behind it, crater landing |
| | CORONA, FLARE, WELL, FOLD | zone (CORONA, WELL, FOLD) or seal (FLARE), burst and ring on the release, what gathers into the WELL |
| | PROMINENCE | a zone where every arc comes down, burst on the hit |
| | NOVA, BROKEN | burst and sign when the guard breaks, burst and ring at the detonation; a parry answers in white |
| Seraphine | raising, the Hand takes her, severance, death | each group of her gathers as it is hung, arrival and sign; turning seals; her fall shatters on the boards; endings |
| | PLUMMET, PALM, FIST | sign over the spot, the line of the fall, zone on the boards, landing (PALM with a ring over the whole stage) |
| | PENDULUM, PIROUETTE, WALTZ | the wake of her blades along the needle ring |
| | NEEDLEWORK, STITCHES | sculpted needles land with a ring; sculpted bolts, a spark per bolt, a ring as she throws |
| | GRASP, LUNGE, TRAPDOOR | sign and crimson landing; a lance along the lunge; landing and burst out of the trap |
| | RESTRING, ENCORE | sparks along the dragged threads; gather and sign before the encore |
| Herald | arrival, mirror, reveal, death | ribbons behind the blades as they land, armour gathers, arrival; turning at the mirror; endings |
| | BlinkStrike, BladeSwarm | shed and sign where he vanishes, a cut where he strikes; ribbons behind hot blades, zone and landing of the spiral, ring of the fan, burst of the pincer |
| | LaserCage, MirrorVolley | seal and ring as the cage arms, sparks at the sculpted emitters; cut of the slash, burst and ring of the nova, sculpted slivers |
| | PlatformFall, SunLance | zone, ribbon behind the rock, landing; what gathers at the tip, burst on the shot, sparks along the beam's end |
| Helios | arrival, decay, singularity, Requiem, Supernova | burst, arrival, sign; turning seals at both phase turns; a sign on every bar of the Requiem; the last breath gathers, the point turns, the detonation bursts in rings |
| | ArenaBreak, GeometryCage, PlasmaRings | pieces shed along the tear, landing, ring over the arena; sign and a zone under the cage's heart; burst at the launch, sparks at the edges of the gap (no closed ring: it would hide the gap) |
| | MeteorRain, SolarFlares, SeismicBomb | zone, ribbon and landing per sculpted meteor or flare; the sculpted bomb draws rings inward on every heartbeat, white before the boom |
| | SolarWind, PortalBeams, Singularity | rings at the sculpted pylons, burst per wall; burst and sign at a portal, a lance per beam segment, sparks on the scar; a ring as it hauls, burst as it spits out, landing where an island tears |
| Unbroken | waking, arm breaks, death | sign, gather, arrival; turning seal at the break; endings, landing, ring |
| | HAMMER, FAULT | gather and chop; sparks along the fault, a ring and shed pieces per sculpted column |
| | KEYSTONE, STRATA, WEIGHT | landing where the sculpted slab is torn out, chop of the throw, ribbon behind it; seal, landing, a lance per rising wedge; gather and sign, a ring that closes with the edge, burst when the press breaks |
| Nihil | arrival, starless, unmade, ouroboros, death | burst, gather, arrival; a turning seal at every transition, burst when it swallows and spits a world; endings |
| | LUNGE, SNAP, GNASH, SWEEP | gather in the jaw, a lance along the strike, the cut of the bite (the red bite in the deep colour), sparks along the sweep |
| | DEVOUR, INHALE, BREATH | sign and a ring inward, burst when it chews; gathers and a ring inward, burst on the bite; gathers, burst and lance of the beam, sparks where it ends |
| | SPIT, UNMAKE, BROKEN | gather, burst, ribbon behind the lob, landing; sign, burst and ring; a parry and the broken guard answer in white |
| Aetherion | arrival, THRONE, LAST SKY, death | arrival, burst, sign; lances and bursts along the chains, the turning seal; the sculpted sun falls, burst, landing, ring; endings |
| | WAKE, CINDERFALL, VOLLEY, METEOR | fire ribbons; ash gathers at his head, zone, ribbon and landing per sculpted ember |
| | TALON, TAKEOFF, LUNGE, CLAW | crimson zone, ribbon of the dive, landing; ring and shed pieces; ribbon and cut of the bite; chop and cut of the claws |
| | SWEEP, BREATH, ERUPTION, LASH | cones as ribbons, the cut of the sweep; burst, beam ribbon, sparks; gather, landing, ring; sign, lance, landing |
| | BROKEN, hazards | white burst and sign, the crash lands; ember zones, wave rings, lane lances, ring bursts |

**Left as it is, and why (say so when asked):**
- What an attack *does* (hit areas, timing, damage, parry and roll windows) is unchanged on purpose: the fights
  were balanced by hand and nothing here was seen in a client. The bodies' animation during an attack is the rig's.
- The fights' own sound scores stay; the new layer plays under them.
- Helios' light geometry (lines, beams, rings, discs, the cage) stays light: it is what that fight is made of. The
  same for the Saint's threads and afterimages and Nihil's beam.
- The tell strings on the action bar are still English (the Sonnet cleanup).
- Many landings at once (STARCALL, CINDERFALL, the Requiem) mean many short-lived displays; not measured in a
  client.

**Live round `exileattacks` (2026-12-10 06:08-06:14 CET, PR #367, built from merge `864b70a4`; Robb's go was given
in advance before he went to sleep; as reported by the run on Robb's PC, nothing seen in game):** pack and all five
servers with BossEngine OK, no rollback, every server empty. BossEngine `0c8e2835` -> `f4473861` on hub, mmo-t,
mmo-r, mmo-d, mmo-c; mmo-i and mmo-m load no BossEngine and were not restarted; Core, Items and every other jar stay
as they were. Served pack `5081a958` -> `e279df09` (6618 -> 6753 files: 135 new, 461 changed, none removed). The
pack check of the run: 782 of 782 pieces of boss matter, 137 thrown pieces sculpted (the 135 of this round and the
Hollow Sun's two meteors), 198 of 198 parts of 17 bodies, 37 of 37 boss props still answer, `fishing_rod` 9007 with
all eight live overrides kept, the plates in the default font. Proof line of the start on all five: `Boss matter:
782 modelled pieces in 7 sets ...; no Exile boss shows a vanilla block.`, with `Boss bodies: 17 modelled` and `Boss
props: 37 modelled props in 6 sets`. Errors of the start: only the known Essentials line on mmo-r, mmo-d, mmo-c; no
stack line at de.aetherion anywhere; no `!!` and no `note` line. The dry run was clean at the first try.
Bundle: never-merged branch `claude/exileattacks-deploy` (`deploy/exileattacks`: one plugin, a server gets it only
if it already loads it; `go.sh` looks into the jar for `Beats`, for the fights that draw with it and for the named
pieces; `pack_check.py <live> <new> <BossEngine jar>` proves every piece of the jar's catalogs in the pack).
Rehearsed in the cloud before the run (pack build on a stand-in pack, dry run, go, rollback on a stand-in rig).
Backups `backups/exileattacks`, rollback `staging/exileattacks/rollback.sh --all | --server <alias> | --pack` (jar
and pack belong together: the new jar with the old pack shows the missing model where a boss throws something).

## The Exile at the isles' level; what the Exile and the Borderlands tell (2026-12-10 morning, branch `claude/exile-polish-story`)

Robb (2026-12-10 night, step 3 of the overnight chain): a polish run of the Exile "ähnlich von der Qualität her wie
jetzt die neue Mining Island, und auch das Tutorial und das Hub", and environmental storytelling "nicht nur in den
Borderlands, sondern auch gerne noch ein bisschen im Exil". Core (one fix) and Items; pack art; no BossEngine change.

**How it was made: a survey first.** The Exile world and the Borderlands' region were copied off the servers once
(read only; never-merged branches `claude/exile-survey` = the script, `claude/exile-survey-data` = the region
files) and read in the cloud: every block, sign, lectern book, lantern and invisible light, and what a walker can
reach. Everything below stands on spots chosen from that survey, not on guessed coordinates. The build package
"EXIL" does not exist on Robb's PC; the map's own signs and books were the source for names and stories.

**Models (tool `AetherionItems/tools/storyforge`, built on the boss forge; 52 props in 6 sets on `NAUTILUS_SHELL`
CMD 8901..8952, catalog `story-props.json`, Java `items/story/StoryProps`):** `lamps` (the court's aether lamp:
hanging, standing, wall sconce, each also as soul lamp, a lamp post lit and dark), `faded` (the Faded: standing,
carrying, the lamplighter with his pole, the ringer at the rope, sitting, waiting, kneeling, a child, a child on the
floor, a pair, one with a child; pale and dissolving toward feet and hands), `court` (two trunks, a set table, a
desk, letters, a bell mould, a clock, a slate, a washing line, a tavern table, a trough, tack, a garden bed),
`keepsakes` (toy hen on wheels, doll, chalk game, night light), `patrol` (the eight wrecks), `road` (milestone,
statue head, chain link, shrine, grave, sealed crate, toll bar, fallen lamp).

**The Exile (`items/story/StorySites`, data `story-sites.json`):**
- **Lamps.** Each of the island's 106 vanilla lanterns is a lamp prop now: the block becomes an invisible light of
  the same strength (15, soul 10) the first time its chunk is shown, the prop hangs or stands in its place. 434 of
  the island's 1188 invisible lights get a lamp too: 345 wall sconces (a light with exactly one wall behind it) and
  89 hanging lamps (a ceiling up to three blocks above). The lights in the open middle of the castle's halls stay
  without a body. Back to vanilla lanterns: `story.lanterns-back: true` in the Items config puts the lanterns back
  chunk by chunk and shows no lamp props (the fixtures stay).
- **The Faded** (die Verblassten), 20 memories at the places the signs and books name: Dunstan the lamplighter at
  Lamp Square, the ringer in the Chapel of the Bells, Wenna at the set table, Master Hollin, the postman, the
  school's slate, Alda's washing, Beck's trough, The Last Bell's first round, mould VIII, the clockmaker, the
  toymaker's hen, the chalk game, Mother Ama, the families with one trunk each on the quay, the customs man, two
  of the Sun Guard, Tobin the scribe, the gardener, the night light in Elin's room. Right click: the line on the
  caption plate (EN/DE), a count top right (`n/20`), and +4 resonance for one Exile boss in turn
  (`ExileRifts.remember`); the twentieth gives +4 for all four, so all twenty fill exactly one vial of each boss
  (24). Found ones are a bit mask on the player (`story_found_faded`). Motes rise from one not yet remembered,
  for that player only.
- **Books.** The 17 lecterns are read on the caption plate, one page a click, with title, author and page count top
  right, in the reader's language (the map's books are English, their German is in the data); the vanilla book
  screen does not open.
- **Names.** The place plate names the island: 29 spots from the island's own signs (Lantern Lane, Gate Lane, Sun
  Steps, Lamp Square, The Last Bell, Chapel of the Bells, Royal Post, Bell Foundry, Customs House ...), else the
  quarter (The Court, The Knight's Fall, The Observatory of the Sun, The Little Theatre, The Root-Ground, The
  Forecourt, The Sixteen Moorings, Eldervale Castle). It said "Wilderness" everywhere before. English only, like
  every name on the plate.
- **Rifts on surveyed ground** (`exile-rift-ground.json`): the rifts of the four boss districts open on floor cells
  the survey proved reachable with free floor round them (crater 421 cells at y 99, theatre 480 at y 143 and 146,
  observatory 498 at y 157, garden 441 at y 135), checked against the world when used. The old search put about
  one rift in ten on roofs and ledges in the theatre and the observatory.
- **The Veil's breath** (Core `VeilFog.breathe`) is mist in the effect language; it was the last vanilla particle
  (DUST) of the Exile.

**The Borderlands:**
- **The wrecks of the lost patrol** (`PatrolWrecks`) are one sculpted model each (`patrol/*`) instead of handfuls of
  scaled vanilla blocks and item sprites. Places, loot and lines unchanged.
- **The King's Road** (die Königsstraße), 8 sites inside the wall on surveyed flat ground, well away from the
  wrecks, Vex's yard, Cinder's camp and the altar, along the line from the gate toward the Veil Quay: a milestone
  with the name chiselled out, an open toll bar, a fallen aether lamp (the same make as the Exile's), a crate under
  the Council's seal, the head of a statue with the face taken off, a wayside shrine, a grave with a sun, a link of
  anchor chain. Right click: line on the caption plate, count (`n/8`), 5 to 8 old iron once; the eighth adds 16
  iron and 3 emeralds. `story_found_road` on the player.

**Honest limits:** nothing was seen in a client. The spots are chosen by rule from the survey (free floor,
reachable), not looked at one by one in game: a figure may stand oddly close to furniture, a sconce may sit on a
wall where it looks out of place. The lamps' swap changes blocks of the Exile world (lantern to light), by design
and reversible by the switch above. The lights in the open halls have no body. Place names are English. No new
sound was recorded: the sites use recorded game sounds (amethyst chime, bell resonance, page turn, stone, chain).

Tests: `StoryCatalogTest` (everything placed is sculpted, every book has its German page for page, the island is
named everywhere). Start-up proof lines: `Story props: 52 modelled props in 6 sets`, `Story sites: Exile 106 lamps
in place of lanterns, 434 wall and hanging lamps at its lights, 20 Faded, 17 books, 29 named places; King's Road 8
sites. Here: Exile yes/no, Borderlands yes/no.`, and the rifts' line ends with `surveyed floors: crater 421, ...`.

**Live round `exilepolish` (2026-12-10 07:04-07:13 CET, PR #369, built from merge `5468a997`; Robb's go was given
in advance before he went to sleep; as reported by the run on Robb's PC, nothing seen in game):** pack and all
seven servers OK, no rollback, every server empty, dry run clean at the first try. Core `800e28ad` -> `61fb41b6`
on all seven; Items `333a9d6f` -> `27c9743f` on the six MMO backends (the hub loads no Items); BossEngine and every
other jar stay as they were. Served pack `e279df09` -> `f68054ba` (6753 -> 6811 files: 58 new under `item/story`,
2 changed, none removed). The pack check of the run: 52 of 52 story props answer on `nautilus_shell`, 519 item
models of the live pack read, 0 overrides lost. Proof lines of the start: `Story props: 52 modelled props in 6
sets` on the six MMO backends; `Story sites: Exile 106 lamps in place of lanterns, 434 wall and hanging lamps at
its lights, 20 Faded, 17 books, 29 named places; King's Road 8 sites.` with `Exile yes` on mmo-c and `Borderlands
yes` on mmo-r and mmo-d (mmo-d has the Borderlands' zone too: the wrecks report 8 of 8 sites there as well); the
rifts on mmo-c: `surveyed floors: crater 421, theatre 480, observatory 498, garden 441`. Errors of the start: only
the known Essentials line on mmo-r, mmo-d, mmo-c; no stack line at de.aetherion anywhere. Two `!!` lines, both the
known quiet-place flaw on mmo-i and mmo-m (a quiet place named there although they have no Borderlands; open for
the cleanup, not from this round).
Bundle: never-merged branch `claude/exilepolish-deploy` (`deploy/exilepolish`: Core and Items, a server gets only
what it already loads; `pack_check.py <live> <new> <Items jar>` proves the jar's story props in the pack and that
nothing live is lost). Rehearsed in the cloud before the run (pack build on a stand-in pack, dry run, go, rollback
on a stand-in rig). Backups `backups/exilepolish`, rollback `staging/exilepolish/rollback.sh --all | --server
<alias> | --pack` (jars and pack belong together; the Exile's lanterns that became light blocks stay light under
the old jar: to get lanterns back, first start mmo-c with the new jar and `story.lanterns-back: true`).


## Cleanup after the overnight boss runs (2026-12-10 morning, cloud session, branch `claude/exile-cleanup`)

Step four of Robb's overnight chain (Opus summoning, Fable Exile bosses, Fable Exile polish, then this Sonnet
cleanup). BossEngine and Items only; no Core, no pack, no boss visual touched. Compiled and unit tested
(`BossBarsDeTest`, `BossHitsTest`); **nothing seen in a game client.**

- **The Exile bosses' tells in German (BossEngine `util/BossBarsDe`, 103 entries, 4 patterns).** The action-bar
  tells of the Hollow Sun, Aetherion, Seraphine, the Unbroken, Nihil, the Herald and Helios, the spoils' answers
  (music box, vault, reliquary, starseed) and the big titles of the Helios fights were English; they now go through
  `BossBarsDe.component(player, text)`, which gives a German client the German line (whole line first, then piece by
  piece at ` &8| ` so a meter or a seconds counter in the middle stays as it is, then a few patterns for a number or a
  name). Lines without an entry stay as written, in the player's own language where the old `BossTitlesDe` table
  has them (it is still the fallback). Four titles of the Unbroken went into `BossTitlesDe`. Where a tell is
  built from a ternary ("NOW" or "SOLAR LANCE" plus a meter) each branch is its own entry.
  Left English on purpose: the Sandbox, Frostbound, the T2 mechanics jokes, Ashen Sheath's tells, the Hush (its
  own bilingual table) and the Helios camera titles that carry only a name.
- **Damage by gear for every Exile boss (`combat/BossDamage`).** Reference health: `helios_herald` 150,
  `helios_requiem` 180, `hollow_sun` 180, `hanging_saint` 180, `world_eater_unbroken` 180, `world_eater` 190,
  `dungeon_aetherion` 200 (my numbers, from the combat plan's "Exile about 180"; Robb has not set them). At a
  plain blow of strength 70 that is: no armour or the Simple set 1 blow, Combat III 3, IV 5, V 8 (`BossHitsTest`
  holds it). The few set-percent attacks the fights already have (`crush`: Hollow Sun 100/90, Aetherion 115) stay as
  they were; no new `fixed` attack was marked. The start line `[Proof] Boss damage: by gear ...` lists all twelve.
  Config `damage.reference-health.<id>` changes a number without a jar, 0 = the old rule for that boss.
- **The quiet place on mmo-i and mmo-m (Items `world/BorderlandsGround`).** Cause: the quiet place was named at
  plugin enable, when the Borderlands mob zone is still the stub of `mob-zones.yml` (it covers the probe on every
  server that carries it); the zone is moved onto the area marker a few ticks later, and the wrecks, asked after
  that, said "no Borderlands". Now the question is asked at tick 100 and again at tick 600, the same predicate the
  wrecks use (`landHere`), and one proof line says what came out: `[Proof] Borderlands quiet place: named, the zone
  covers the land.` (mmo-r, mmo-d) or `none, no Borderlands on this server.` (mmo-i, mmo-m, the rest). Cloud tests of
  `BorderlandsGroundTest` run except one that needs ProtocolLib (CI has it).

**Honest limits:** the German lines are mine and unread by a native; a tell whose English text is built from
pieces the table does not know stays English (the log does not say so). The reference numbers are untested in game:
if the first Exile fights feel like one-hit kills, lower the reference in the config, not the code.

**Live round `exilecleanup` (2026-12-10 07:3x CET, PR #371, built from merge `e4ce5f43`; Robb's go was given in
advance before he went to sleep; as reported by the run on Robb's PC, nothing seen in game):** all seven OK, no
rollback, every server empty, no `!!`, no `PREP:`. Items `27c9743f` -> `5c2fae35` on the six MMO backends,
BossEngine `f4473861` -> `b29b9aa9` on hub, mmo-t, mmo-r, mmo-d, mmo-c; no Core, Quests or pack change. Proof lines:
`Boss damage: by gear ... helios_herald 150, helios_requiem 180, hollo...` on all five BossEngine servers (the run's
log cut it, the go.sh check for `dungeon_aetherion 200` passed). Errors of the start: only the known Essentials line
on mmo-r, mmo-d, mmo-c. Bundle: never-merged branch `claude/exilecleanup-deploy` (`deploy/exilecleanup`, Items +
BossEngine; preflight greps checked against the built jars, not rehearsed on a cloud rig). Backup `backups/exilecleanup`
(30 MB), rollback `staging/exilecleanup/rollback.sh --all | --server <alias>`.
**Quiet place: NOT confirmed fixed.** `Vanilla particles OFF in the Borderlands` is gone from the start logs of mmo-i
and mmo-m (it was named at enable before), but the new proof line says `Borderlands quiet place: named, the zone
covers the land` on mmo-i and mmo-m as well as mmo-r and mmo-d, and `none` on mmo-t and mmo-c. So at tick 100 the
mob zone of mmo-i/mmo-m covers the probe, while the wrecks said "no Borderlands" there at tick 40 (their one-time
proof runs before the zone sync at tick 60). Either those two servers really carry a Borderlands zone at that spot
(then the old `!!` was the wrecks' early proof, not the quiet place) or the zone sync puts it there. Needs their
start log and `mob-zones.yml` read on the PC (read only) to decide; the effect meanwhile is a rectangle around the
gate road of those two servers where server-sent vanilla particles are hidden.

## English by default: German only for a player who chose it (2026-12-10 morning, branch `claude/english-network`)

Robb (2026-12-10 09:20 CET): the network is English; German may stay as an option for those who play German, but the
default and main text is English everywhere. My cleanup round (`exilecleanup`, PR #371) and the Exile polish (PR #369)
had German layers; the polish texts already followed the player's CHOSEN language (`AetherServices.german`, English
unless the player picked German with `/language` or the hub's picker), but BossEngine's boss tells
(`BossTitlesDe.german`, `BossGuard`) followed the CLIENT's locale, so a German client saw German without ever choosing
it. **Fixed:** both now ask `AetherServices.german(player)`, the player's own choice. Nothing is removed: the German
layer (`BossBarsDe`, the old `BossTitlesDe` table, the German books and Faded lines) stays for players who chose German.
Still German by choice only: everything listed above; a player who picked German earlier (Robb too, if he did) still
sees German until he switches with `/language`.

**Live round `englishnet` (2026-12-10 10:2x-10:31 CET, PR #373, built from merge `7cd76bb7`; Robb's go given in the
thread; as reported by the run on Robb's PC, nothing seen in game):** BossEngine `b29b9aa9` -> `5e017968` on hub,
mmo-t, mmo-r, mmo-d, mmo-c, all OK, no rollback, servers empty, no `!!`; mmo-i and mmo-m load no BossEngine and were
left alone. `Boss damage: by gear` proof on all five. Errors of the start: only the known Essentials line on mmo-r,
mmo-d, mmo-c. Bundle: never-merged branch `claude/englishnet-deploy` (`deploy/englishnet`, BossEngine only). Backup
`backups/englishnet` (11 MB), rollback `staging/englishnet/rollback.sh --all | --server <alias>`. Whether the tells now
show in English in a client was not looked at.

## The Exile rebuilt on its own world (2026-12-10 afternoon, cloud session, branch `claude/exile-rebuild`)

Robb's ask: the treatment the hub, Morningbell and the Mining Isle got, for the Exile; **only its structures and
layout**. No boss, rift, text or sound was touched. Tool and method: `AetherionCore/tools/exileforge/README.md`.
Built from a survey of the live world (branch `claude/exile-survey-data`), checked by the forge's own check
(`0 faults`), the swap proven against the survey in the cloud; **nothing seen in a game client.**

- **In place, not a new island.** Every coordinate the plugins hold stays: spawn, barge line, lift, gates, the four
  boss sites, the 1840 rift floors, the story's 106 lamps, 434 fixtures, 20 Faded, 17 books, 29 place names. Houses,
  palace, walls, crater, observatory, theatre and the garden's own trees are hand-built and stay block for block.
  2,699,888 cells in 528 chunks change.
- **The body.** The island was a plate with a thin dripstone crust. It has a root now (a collar under the rim,
  keels and spires down to y -58) and rock that grows out of its straight-cut sides in beds and ledges. No rock on
  masonry.
- **Round it.** 12 broken-off rocks (some planted, some with a length of the great chain), 46 pieces of debris, six
  waterfalls out of the cliffs (at 34 103 171, -19 103 170, -69 133 157, 16 125 -170, -139 133 -32, -61 145 -156;
  each a 3-wide spring under the lip, falling to the world's floor), the cog "Frieda" (DieKalteHand, credit in the
  README) moored off the quay at 205 70 70 with two hawsers.
- **The Sun Court** on the octagon at -22 142 -108 (was an empty floor with seven loose blocks): an armillary sphere
  on a stepped dais, sixteen standing stones, seven planted beds with seats, eight lamps. It has no place name and no
  text (texts were not part of this round).
- **Street lamps.** 123 block lamp posts (they gave no light) are `lamps/post` props with a light block in the head
  and two barrier cells; with the Sun Court's eight that is 131 new fixtures in `story-sites.json`
  (`[x, y, z, key, yaw, size]`, the size is new and optional). `StorySites` draws `lamps/post` at view range 2.0.
  21 special posts (on pillars and slabs) are still blocks.
- **Green.** 9 ball trees regrown, 108 trees planted (oak, dark oak, birch, azalea blossom; no cherry), lawns mended,
  a hedge round the garden, shrubs, about 3300 flowers, ivy on the great walls, boulders and brush along the rim.
- **Not touched and still in the map:** about 300 lit candles, 4 lit campfires and 1 end rod of the original build
  (vanilla particle sources).
- **Never run on the Exile again:** `/exile paste` (pastes the island of before this round over it) and
  `/exile tidy apply` (removes all water in x -161..-41, y -64..62, z -191..196 and would cut the western
  waterfalls). Both are gone since the 2026-12 cleanup (#435).
- **Going live** is a world patch on mmo-c plus the Items jar on the six MMO backends: `swap.py` writes only the
  changed cells into the server's own chunks (what the server changed since the survey stays), with a backup and
  `--rollback`. Bundle: branch `claude/exilerebuild-deploy`.

**Live round `exilerebuild` (2026-12-10 16:00-16:08 CET, PR #376, built from merge `3d0b8cea`; Robb's go given in
advance: "das darf gerne direkt live gehen"; as reported by the run on Robb's PC, nothing seen in game):** all six
MMO backends OK, no rollback, no `!!`, servers empty, one scp and one ssh. The Exile's world on mmo-c took the patch
while the server was down for its jar: `PROOF exile swap: 2699888 of 2699888 cells in place (528 chunks, 0 not in the
world)`, no chunk made new, no block entity dropped or brought, the patched chunks' poi entries dropped (154 of 160).
Items `5c2fae35` -> `7d969297` on mmo-c, mmo-t, mmo-r, mmo-i, mmo-d, mmo-m. Proof on every one of them: `Story
sites: Exile 106 lamps in place of lanterns, 565 wall and hanging lamps at its lights` (`Here: Exile yes` on mmo-c
only), on mmo-c also the rifts' floors as before (crater 421, theatre 480, observatory 498, garden 441). Errors of
the start: only the known Essentials line on mmo-c, mmo-r, mmo-d. The region file `r.0.0.mca` changed between the
dry run and the run itself (the server saved a chunk in between); the patch is laid in cell by cell, so that is what
it is made for. Bundle: never-merged branch `claude/exilerebuild-deploy` (`deploy/exilerebuild`; mmo-c first, world
patch inside its stop and start). Backup `backups/exilerebuild` (39 MB: the four region files and their poi files
from before, the old jars), rollback `staging/exilerebuild/rollback.sh --server mmoc` (old world and old jar, always
both) or `--all`. Not looked at in a client: the street-lamp props' size, the waterfalls, the light after the
server lit the patched chunks.

## The Exile polished on the island itself (2026-12-10 evening, cloud session, branch `claude/exile-polish2`)

Robb walked the rebuilt Exile (16:56 and 16:58 CET, six pictures): body and surroundings "ziemlich gut und echt
stark", the island itself not: the crossing far too long ("fast 30 sekunden, nichts"), the quay where one lands
"0 sauber oder polished", the lift not custom, the entrance to the Hollow Sun's arena "hingerotzt", the palace gate
not clean and stairs that run into a wall, houses, big buildings, chapel "wirkt nich wirklich neuer". One pass,
one live round. Tool and method: `AetherionCore/tools/exileforge/README.md` ("The second round"). Forge check
`0 faults`, the patch proved against a copy of the live-like world, Core and Items build, tests green;
**nothing seen in a game client.**

- **The crossing** (Core `ExileArrival`, `ExileQuay`): 14 seconds instead of 47.5 on the Exile's side (the same
  line from the edge of the Veil on at three times the pace; the Veil tears after two seconds instead of sixteen),
  casting off 5.5 seconds instead of 8.5. Three of the Ferryman's six lines stay. The arrival's last line is on the
  caption plate, not in the chat, and its two bursts of vanilla particles are our mist (`VeilFog.breathe`).
- **The King's Lift** (Core `ExileLift`, written new after `MineLift`): step up to a gate, the grille rises, a seat
  carries one into a cage of displays (copper deck, gilded rim, dark posts, stepped copper roof, a lamp, a yoke on
  two guide chains), the grille falls, the cage runs up 32 blocks on a rope that pays out, the grille at the other
  stop rises and one is set down before it. No white, no camera; one looks round freely. An idle cage stands at a
  stop while somebody is near. The map holds an empty shaft and a barrier in both gates. The old lift was a white
  and a film of a block cage.
- **The palace's stair and doors**: one stair on the axis (two flights, a landing, a runner, stepped cheeks with
  standing lamps) instead of two flights that ran under the statues' plinths; the great doors are two leaves with
  recessed fields, gilded straps and studs, a step into the gate hall.
- **The Iron Ring** (the Hollow Sun's arena): a paved rim walk, a stair of six treads, a sunken scorched court, the
  bars between two pylons under a lintel with a ring of chain. `ExileDoors`' gate box and both spots as before.
- **The King's Quay**: paving in bays, 54 bollard props for the coloured cubes, loose cargo as props, a chandler's
  stall for the pen, benches and tubs along the great wall. The **Customs House**'s side to the quay: closed
  pediment with a window (one looked into the roof), columns, six windows, band, frieze, grey base, a lane of rope
  and bollards before the door. The **Ferryman's hut**: plaster between its posts, gables closed, a bench and a
  tub under the porch. The cog's two chain hawsers are the rope prop of Morningbell's ferry.
- **The town**: 249 window sills, 665 shutters, door hoods and 9 door lamps where there were none, 30 props before
  the houses. **The Chapel of the Bells**: an open bell chamber with a bell and a stepped copper helm for the lump
  of copper on its tower.
- **Numbers**: 7,602 cells in 116 chunks (a patch against what the first round brought live), 21 block entities go
  with their blocks, one comes (the bell). `story-sites.json`: 105 lamps, 591 fixtures (129 lamp posts, 33 new).
  The Exile world gets its own `decor.json` for Core `WorldDecor`: 120 props, 6 ropes.
- **Not done, said plainly**: the houses keep their shells, rooms and roofs (they are dressed, not rebuilt); the
  statues are as they were (their plinths already have a base, a cornice and a plaque); the rest of the crater's
  rim is still ruin; `ExileDoors`' gate pass still uses a vanilla title and a puff of end rod particles (not part
  of this round).


**Live round `exileisland` (2026-12-10 18:47-18:55 CET, PR #378, built from merge `e65c7051`; Robb typed his go in
the thread at 18:46 CET; as reported by the run on Robb's PC, nothing seen in game):** all seven servers OK, no
rollback, no `!!`, no note, servers empty, one scp and one ssh (the dry run inside it was clean). The Exile's world
on mmo-c took the patch while the server was down for its jars: `PROOF exile swap: 7602 of 7602 cells in place (116
chunks, 0 not in the world)`, no chunk made new, 21 block entities dropped with their blocks and 1 brought, poi
entries of the patched chunks dropped; `decor.json` (`8088deed`, 120 props, 6 ropes) lies in the world's folder,
there was none before. Core `61fb41b6` -> `c1e76233` on all seven, Items `7d969297` -> `22ec082e` on mmo-c, mmo-t,
mmo-r, mmo-i, mmo-d, mmo-m. Proof on mmo-c: `Story sites: Exile 105 lamps in place of lanterns, 591 wall and
hanging lamps at its lights ... Here: Exile yes` and `WorldDecor: 198 props in 'aetherion_exile' (decor.json)` (120
props and the six ropes laid in 78 lengths). Errors of the start: only the known Essentials line on mmo-c, mmo-r,
mmo-d. Bundle: never-merged branch `claude/exileisland-deploy` (`deploy/exileisland`; mmo-c first, the hub last,
world patch and `decor.json` inside mmo-c's stop and start; rehearsed on a cloud rig: the round, the rollback by
hand, a failed boot of mmo-c). Backup `backups/exileisland` (45 MB: the four region files and their poi files from
before, the note that no `decor.json` lay there, the old jars), rollback
`staging/exileisland/rollback.sh --server mmoc` (old world, no props file and old jars, always together) or `--all`.
The PC's safety check did not take the go quoted in the run's brief: a live round needs one line typed by Robb in
the thread. Not looked at in a client: the lift ride, the short crossing, the rope and quay props, the shutters.

## Armour in 16x16, and worn like its icon (2026-12-10 evening, cloud session, branch `claude/armour-pixel-art`)

Robb (2026-12-10 20:18 CET): the armour in the hand and the inventory looks cool but too clean and too smooth,
nothing of it is pixel style any more, and the armour on the body looks nothing like its inventory picture. He
chose the style himself from a sample: **new icons in 16x16 like vanilla's items**, so an icon pixel and a pixel of
the worn armour are the same size. Pictures only: no jar, no datapack, no stats, the weapons untouched.

- **What it covers**: all 38 sets, 152 pieces: combat 1-5, mining 1-5, farming 1-5, fishing 1-5, foraging 1-5,
  catcher 1-3, simple, ironhide, diving, the two dungeon relics, aetherion, helios, hollow_sun, seraphine,
  worldhide.
- **One source for both pictures**: `AetherionItems/tools/gen_armor_art.py <1.21.1 client jar>`. Every piece is a
  16x16 template of characters in colour ramps (shade, mid, light per ramp, the colours taken from the old 32x32
  icons). The icon is that template coloured. The worn layer (the set's armour trim texture, 64x32, painted over the
  whole base armour) is wrapped from the same template: the front of the head, the chest, the arms, the legs and
  the boots is cut from the icon, the sides, the back and the top carry its rows on, and whatever the vanilla base
  armour shows that the template leaves open is painted too (chainmail's holes are closed first). So the mark on a
  chestplate's icon is the mark on the chest.
- **Files**: 152 icons in `resourcepack/assets/minecraft/textures/item/` (16x16; the item models keep their names,
  they are `item/generated` and take any size), 152 trim textures in
  `resourcepack/assets/aetherion/textures/trims/` (both paths: `models/armor` for 1.21.1, `entity/humanoid*` for
  newer clients). `tools/armor_icons.txt` lists the icons and `build_served_pack.py` copies them (item textures of
  the repo are otherwise not copied). `gen_armor_trims.py` now takes its pictures from `gen_armor_art.py`; the
  datapack, the atlas and `armor-looks.yml` it writes are unchanged, which is why the round is the pack alone.
- **The old CIT armour rules leave the pack**: `assets/minecraft/citresewn/cit/aetherion_armor` and
  `assets/minecraft/optifine/cit/aetherion_armor` (520 files each, armour layers of an older look matched by custom
  model data). A client with a CIT mod (the Lullvane modpack has one) drew those under the trim, and 196 of their
  256 textures reach past what vanilla's armour covers, so old art would have shown beside the new. `DROP` in
  `build_served_pack.py` removes both folders; every client now sees the trim alone. A decision of this session,
  not Robb's word.
- **Rehearsed in the cloud**: the served pack built from a copy of a live zip with and without this change differs
  in exactly the 152 icons, the 152 trim textures and the 1,040 CIT files that go.
- **Not done, said plainly**: nothing was seen in a client (the before and after pictures are this session's own
  renders of the textures on a player model). Worn armour has no models of its own: on 1.21.1 armour is drawn on
  the vanilla armour boxes, so a brim, a crest or a wing is painted on the head's box and does not stand out. The
  backs of the helmets are plain. The icons are simpler than the 32x32 ones were; that is the style he chose.
- **Live since 2026-12-10 21:24 CET** (round `armourpixel`, PR #380, built from `485c9977`; Robb typed his go in
  the thread): the served pack alone was swapped, no server restarted. Served pack sha1 `d7b8e336` (was
  `f68054ba`). The pack check on the host found 152 of 152 icons and 152 of 152 trim textures byte for byte, the
  CIT armour files 1,040 to 0, everything else (5,467 files) unchanged. Backup `backups/armourpixel`, rollback
  `staging/armourpixel/rollback.sh --pack`. As the PC run reported it; nothing was seen in a client.

## Tools and items in 16x16: built, NOT live, taken out of main again (2026-12-10 night)

After the armour Robb asked for the same look on all normal tools and older items, and for icons of their own on
the compressed and compacted resources. That was built (PR #381: 139 item icons from a generator
`tools/gen_item_art.py`, 73 pressed-resource icons with custom model data 8530 / 8620 / 8660 plus the place in the
`CompressedResource` enum) and staged, but **Robb saw the pictures and said no (2026-12-10 22:08 CET): it does not
go live, he is not happy with it.** Because `main` equals live, PR #381 was reverted on main the same night; the
item textures, `gui_icons.json`, `build_served_pack.py` and the Items code are as they were after PR #380. The work
is kept on the branch `claude/item-pixel-art` (commit `c94ca063`) for a second try once he has said what he wants
changed; the bundle branch `claude/itempixel-deploy` must not be run.

## Booster refusal on the page itself (2026-12-10 night, branch `claude/booster-refusal-notice`)

Ben's report "boosters go in, stats do not rise, nothing shows": his saved items (read from the live server) were
fine; the item he tried was Mining armour with a Lapis booster. Lapis adds Health, and Mining/Farming/Foraging/
Fishing/Diving/Catcher armour has no Health capability, so `BoosterApplier` answers `NOT_ALLOWED` (by design; the
tooltip's "Fits" line never lists Lapis there). The refusal was one grey action-bar line, which the open chest
covers, so it looked like the booster had been taken. Now every refusal in `BoosterSocketMenu` (via `bar`) is also
written onto the page: the info book turns red ("Does not fit" / "Passt nicht") with one short line ("Lapis does
not fit this piece."), gone at the next click. Nothing about which boosters fit changed (Robb: no explaining, a
booster that does not fit is not highlighted and does not go in).

## The Exile's red thread, Robb's Exile and combat tests (2026-12-11 night, cloud session, branch `claude/exile-red-thread`)

Robb played the Exile on mmo-c (2026-12-10 ~23:14 CET) and the combat strand on mmo-r (16:47 CET). Everything of
both lists is in this round; nothing of it is seen in a client yet.

**The red thread (Quests `story/ExileRoad`).** One table, four legs, the same steps for every boss: Captain
(Hollow Sun, the Sentry), Heart (Helios, Orrin), Doll (Hanging Saint, the Usher), Seed (World Eater, the Gardener).
The quest bar (`QuestProgressDisplay`) and compass (`QuestCompass`) ask `ExileRoad.step/target` first: talk to the
leg's NPC -> go to its door -> no vial: the vial circle of that boss (`spot:exile_circle_<boss>`, with the tally
`n/pity`) -> vial: the site. After a kill (`BossKillCredit` -> `onBossKill`, 7 s later) a caption plate "It's over
here. Tell <who>." and the hint to the turn-in NPC; after the turn-in (`StoryState.onQuestCompleted` ->
`afterTurnIn`) the next leg's door. Sentry, Usher, Gardener and Orrin have a green "What do I do?" topic.
`ExileStory.SPOTS`: the Sentry stands in the crater court (76.5 117 -64.5), no longer in a block before the bars;
Usher and Gardener moved off their doors (`FORMER_SPOTS` moves anyone standing on an old spot).

**Gate clicks (Core `ExileDoors`).** A click on an NPC near a gate no longer also opens the gate (Paper's
`PlayerUseUnknownEntityEvent` + `PlayerInteractEntityEvent`, 700 ms, and nobody passes while talking to a gate
NPC). The gate pass is a place card (`HudStage.place`) and a `Vfx.burst`; the vanilla title and END_ROD puff are
gone.

**Vial circles (Items `world/ExileRifts`, rewritten).** No more rifts near a player: each boss has its circle
(crater r30 round the Hollow Sun's hole, theatre r18, observatory r18, Nihil's small garden circle r20 opposite
the Maw). While someone is in or near it, shades keep rising inside it (cap 3 + players - 1, at most 6, one every
3.5-6 s, a core every 12 kills), slower than before (`stride`-like speed factor), and leave the circle never.
Each shade kill: 4 % vial, a core 25 %; otherwise +1/+3 toward a sure vial at 30 (`exile-rifts.pity`). Shades are
invisible and silent in the spawn consumer and get their body before the first tick (no vanilla flash). A boss
that wakes clears its circle. Keys under `exile-rifts.*`, all with defaults in code.

**Hollow Sun's way (exileforge pass `ringway`, round 3 of the Exile world).** From the street behind the corner
house a stair of seven treads (x 88-90, z -55..-61) between cheeks up to a level rim walk (y 122, x 85-107) with a
curb and three dark lamp posts, from which the round-2 stair goes down into the court. `forge.py` now picks up
after the last round that went live (`LIVE = ["greens", "dress"]`); `--from ringway --export`: 647 cells in 6
chunks of `r.0.-1.mca`, `check: 0 faults`, `swaptest --live` on the survey ALL GOOD. `sites.py`: 3 new fixtures
(594 now).

**The altar arena on mmo-r (Items `tools/borderforge/arena.py`).** The plinth round the powder altar (ores,
bedrock and terracotta in it, a colonnade with a roof 5 blocks south, a slab bench 4 north, a floating arch stub
at the north mouth) is a round paved floor at y 60, r 11.5: a pale ring round the altar, a dark inlaid ring,
stone bricks with eight spokes, a deepslate-tile border, two rings of steps down, seven broken pillars (none to
the north). The altar and everything under it unchanged. 1,245 cells in 6 chunks of `world/region/r.0.0.mca`,
laid by exileforge's `swap.py` (world-agnostic), `swaptest --live` on the mmo-r survey ALL GOOD. The survey is from
2026-12-10 06:22; swap writes only those cells, so whatever changed elsewhere since stays.

**Combat feel (Items).** `MeleeCadence`: a stamped hit does `charge^2 * (floor + (1-floor)*charge)` of its damage
(spam near nothing, full charge full); the victim's i-frames are cleared the tick after a committed hit (mobs), so a
charged blow after a spam swing lands. The swing ring HUD is off (`swing-ring-hud`, default false); the vanilla
attack indicator is retextured in the pack (5 sprites under `minecraft/textures/gui/sprites/hud/`,
`resourcepack/tools/gen_attack_indicator.py`: violet pill with gold fill, a gilded star when full). Parry/dodge
glyphs half size (`font/combat.json` ascent 7 height 14). Grappling hook: a landing at a ledge up to 3 blocks
higher vaults you onto it, otherwise a small hop (Robb: lands about a block low). Burning overlay lower and paler
(`gen_fire_overlay.py`, max alpha 0.6).

**Bosses (BossEngine).** T1 rite bosses: `RiteKit.pace` 1.3 (TrollKit 1.5) and their walk 15 % slower (calmer).
Unbroken: hitstop no longer freezes the rig. Nihil (World Eater): no stutter skips or rubber band, no "server
overloaded" title, no elytra wind, the elder guardian drone quieter and rarer; a charged hit anywhere on the spine
hurts (60 %), the skull more. Pathwarden: his entrance drops the shut, lidded gate box from 34 blocks with him in
it, both swords come down after it, the lid is shoved off to a corner, the slabs fall, he steps out; the cyclone
is a funnel of two strands (the flat pale discs are gone); from his last judgment on (under 25 %) the judgment
repeats every 22 s, 1.4x wider and heavier, and between them he leaps at someone (zone, white last beat) and lands
blades first: crushed inside 5 blocks, then the rebuke's wave (jump it), blades stuck a moment (opening). His
death swords keep their flat (no roll) and sweep out of him to the sides instead of jumping there.

**Deploy:** Core (all seven), Items + Quests (six MMO), BossEngine (hub, mmo-t/r/d/c), served pack, the Exile
world patch on mmo-c, the arena patch on mmo-r (both with the server stopped, backups first, rollback with
`swap.py --rollback`).

**LIVE 2026-12-11 01:18-01:28 CET on all seven** (round `exileroad`, from merge 35e987b8, bundle branch
`claude/exileroad-deploy`, PC run, one scp + one ssh; nothing seen in game): all OK, no rollback, no `!!`, servers
empty. SERVED PACK d7b8e336 -> 3b2b9227 (7 of 7 round files, nothing else changed). Core c1e76233 -> 893b853e (seven),
Items 404b55d0 -> ff9b7780 and Quests 368b162c -> 0abaf1ef (six MMO; Items also carries PR 383's booster refusal),
BossEngine 5e017968 -> 78bfaed1 (hub, mmo-t/r/d/c). `PROOF exile swap: 647 of 647` on mmo-c, `1245 of 1245` on mmo-r.
Proof mmo-c: `Exile vial circles: 4 on aetherion_exile, shade chance 0.04, core chance 0.25, sure after 30`, Story
sites 105 lamps / 594, Boss matter 782 in 7 sets. Errors only the known Essentials line. Backups
`backups/exileroad` (65 MB), rollback `staging/exileroad/rollback.sh --all | --server <alias> | --pack`.

## Monsters in bodies of their own, Helios fair, the Exile's gates and weapons (2026-12-11 night, cloud session, branch `claude/monsterforge`)

Robb's ask of 2026-12-11 ~01:45 CET (normal monsters in the bosses' style, nothing plain "zombie"; the Exile's
weapons overhauled in model and effect) and his test list of 02:01 CET (vanilla flash, Orrin, Helios, Usher, the
theatre gate, vanilla gates) in one round. Built and tested in code only; nothing of it is seen in a client yet.

**Monster bodies (bossforge `monsters.py`, codes `mob_*` from 12001; BossEngine `Wardrobe`; Items
`world/MonsterLooks`).** Fifteen bodies of 6-9 parts: Borderlands T1 Hollow Patrolman (zombie), Toll Slinger
(skeleton), Wall Crawler (spider), Lampwretch (creeper); the deep waste Ash Warden (vindicator, T3 a bigger captain
with seams) and Veil Choir (witch); the Crypt Crypt Sexton and Bone Reliquary; the Mining Isle Lost Collier and Slag
Tosser; fishing Dock Dredger (drowned, a deep one for the deeper bands) and Current Wretch (guardian); Morningbell's
graveyard Restless Sleeper (look only). `MonsterLooks.Place` decides who wears which (zone, tier, fishing band,
the graveyard). Only the look changes: health, damage, armour, speed, AI and drops stay the mob's; armour and the
held weapon are hidden and kept as attribute modifiers. What ranged monsters throw is their own model (six
`mob_shot_*`), never an arrow: the arrow becomes a carrier with the same damage and slowness, a witch's potion an
orb that keeps its brew, a guardian spits a lure instead of its laser; a Lampwretch bursts in its own light without
the game's explosion or broken blocks. Exile shades stay as they were, animals stay vanilla, dungeons later.
**No vanilla flash:** `MonsterLooks.prepare` makes the mob invisible inside the spawn call (before it is sent to
anybody), `WildlifeLooks` no longer makes a bodied mob visible a tick later (that was the flash); bosses and dressed
minions are hidden the same way (Core `BossSpawnAccess`). **Cost:** the Wardrobe draws a body in full only near a
player (24 blocks, a reduced set to 40, nothing beyond); caps unchanged. `/monsters [status|show <kind|all>|off|on]`
(aetherion.dev) shows counts and cost, calls one of each up, switches off; `monsters.bodies: false` in the Items
config brings the old look back. `MonsterLooksTest` holds codes, kinds and places together.

**Helios (BossEngine `helios/*`).** The hitbox is collidable again (Paper dropped arrow hits on non-collidable
mobs: arrows and the Bridged Axe work). Portal beams aim at the hunted player and re-aim when the lanes appear (solo
no longer rakes the mirrored far end). The singularity tugs every few ticks instead of setting velocity each tick:
you can walk out, no slowness. Camera shake damped centrally (`Camera`: 35 % length, one tilt per 12 ticks), intro
and death far less. Death: no sky fractures or strobe, fewer shells, rays and veils, the afterglow gone before the
vault settles, the floor glow draws back while the bridge rebuilds, slower stairs, no END_ROD puffs or flashes at
the vault. A fixed move order per phase, each move named on the action bar (German lines in `BossBarsDe`). The
Herald's title is THE HERALD (German only for German players).

**Usher, Orrin, gate clicks (Quests `ExileStory`/`ExileRoad`, Core `ExileDoors`).** The Little Usher explains in
three steps and his "Let me in" topic opens the theatre grille (`ExileDoors.openFor`); an open talk no longer
swallows gate clicks. Orrin stands outside the observatory gate, not inside where the shades rise.

**Our own gates (Items `tools/storyforge/gateforge.py`, story sets `gates` and `gatework`; Items
`story/ExileGates`).** The Iron Ring's black portcullis with the hollow sun (crater), the observatory's brass star
grille and copper orrery doors, the Little Theatre's gilt leaves under a fan with Seraphine's mask, the
Root-Ground's overgrown garden gate with the Last Seed. ExileGates swaps the map's bars, gold studs and copper doors
for barriers (what stood there is written to `exile-gates.yml` first), draws the gates and moves them when
ExileDoors lets someone through (lifted, swung in, shut again by themselves). The barriers stand only while the
plugin runs: at the server's stop the map's bars and doors go back in (the world is saved after the plugins are
disabled), so the world on disk keeps the map's gates and older jars after a rollback find them as they were.
`exile.gates.modelled: false` puts the map's gates back for good.

**The Exile's weapons, modelled (bossforge `exile_weapons.py`, `weapons.py` WEAPONS 9008-9017; Items
`BossWeaponLook`).** Meteor Mace 9008 and Stormcaller Maul 9009 (mace), Seraphine Needle 9010 (iron sword), Vesper
Bell 9011 (bell), Helios Solstice 9012, Echo Blade 9015 and Worldbite 9016 (netherite sword), Cataclysm Rod 9013
(end rod), Cyclone Rod 9014 (breeze rod), World Splitter 9017 (netherite axe); built like the Borderlands six
(16 px per block, at most 47 px, `python3 weapons.py write` writes models, pictures and the `gui_icons.json` rows;
the six older models stay byte for byte). The Echo Blade's ghost tine is translucent (sword); bell and end rod
render cutout. The old CustomModelData 3302/3340/4105/4205 are gone (nothing used them). `BossWeaponModelTest`
holds the forge table, the plugin and the pack rows together for all sixteen.

**Their effects without particles.** Every ability of the ten (`HeliosGearListener`, `WorldEaterGearListener`,
`SeraphineGearListener`, `EchoBladeAfterimage`, `WorldSplitterRift`, `StormcallerTempest`, `CycloneRodTempest`,
`VesperBellBasilica`, `CataclysmRodNova`, `MeteorMaceCrash`) is drawn in the fights' display language (Items
`WeaponVfx` seals, shocks, cracks, trails, pieces, discs; Core `Vfx` bursts, streaks, beams, pillars, mist, chips,
held lines and marks); no `spawnParticle` and no `Vfx.puff` left in them, no flash in anyone's face. The Echo Blade's
afterimage is the Echo Blade model itself. The Meteor Mace's zone (blast ring, launch ring, the meteor's swelling
shadow) is a held floor mark. Their chat lines are action-bar lines (`ActionBarLane`), and so are the Writ of
Exception's and the broker contract's. `BossWeaponStrike` gives each of the ten its own melee hit in two sizes
(molten impact, a bolt from above, a gold stitch, a toll, a sun cut, a small star, a gust, a cut and its echo, a
jaw, a cut straight down).

**Deploy:** served pack first (bodies, thrown models, gates, the ten weapons, gui_icons rows), then Core (all
seven), Items + Quests (six MMO), BossEngine (hub, mmo-t/r/d/c), Fishing (mmo-r, mmo-c), Tutorial (mmo-r, mmo-t).
The first start writes `exile-gates.yml` on mmo-c before the map's gates turn to barriers. PR #389 rode along:
`newer_clients.py` keeps the potion tint in the 1.21.4+ item definitions of the three bottles (the monsters'
hidden flasks at 9100 gave them definitions of their own).

**Live (round `monsterforge`, 2026-12-11 11:22-11:31 CET, from 9e40e4d6 = PR #389's merge; PC run, one scp + one
ssh, bundle branch `claude/monsterforge-deploy`):** all seven OK, no rollback, no `!!`, all servers empty.
SERVED PACK 3b2b9227 -> 94848328 (183 round files byte for byte, 154 of 154 rows, 5763 other files unchanged).
Core 15a94c23 -> efefde8d (seven), Items 04e52957 -> 2decdd53 and Quests 0abaf1ef -> 46f26510 (six MMO),
BossEngine 401438ec -> 852cce09 (mmo-c/r/t/d, hub), Fishing 2f9b668b -> 9626d2df (mmo-c/r), Tutorial
7096ea8e -> 86afb68c (mmo-r/t). Proofs: `Monster bodies: on, 15 of 15 kinds` on mmo-c/r/t/d (mmo-i and mmo-m run
no BossEngine: their monsters keep the old look), `Boss bodies: 38 modelled`, `Boss matter: 782 modelled pieces in
7 sets`, `Exile gates: 4 of 4 modelled` (mmo-c), vial circles 4, story sites 105/594. Errors only the known
Essentials version line (mmo-c/r/d). Backup `backups/monsterforge` (55 MB), rollback
`staging/monsterforge/rollback.sh --all|--server <alias>|--pack` (the pack only with or after the backends). Not
seen in a client yet.

## The monsters, told apart (2026-12-11 afternoon, cloud session, branch `claude/monster-distinct`)

Robb after his first look at the monster bodies (2026-12-11 13:56 CET): "die sehen schon cool aus, aber irgendwie sehr
gleich". Nine of the fifteen were one box man in nine coats. Second pass on the look only (bossforge `monsters.py`;
no Java, no drops, no behaviour): every kind has a build, a palette and one thing nobody else carries, so its outline
alone names it. Built and looked at in the forge's previews only; not seen in a client yet.

- **Borderlands front:** Hollow Patrolman = Council plate with air between the pieces, Veil light in the gaps (waist,
  neck, the breach), kettle helm, tower shield with the lozenge, spear (steel, violet). Toll Slinger = small and
  bent, pointed hood with a coin on its tail, long-nosed leather mask, toll box on the chest, loot sack on the back
  (bone `sack`), arms to the ankles (ochre). Wall Crawler = carries its battlement (merlons, a pennant), one big
  pincer, laid-stone courses. Lampwretch = its own post up its back and bent over it like a crook, bird legs, the
  kerb stone it broke off trailing.
- **Deep waste:** Ash Warden = a hulk with no neck, ash lying on every top face, the toll gate's red and white bar
  swung by its counterweight; the captain (T3) is bigger, horned, gold-rimmed, fire behind the chest grate and a
  burning plume. Veil Choir = a bell of a robe, lantern in a pointed hood, a halo of light behind the head, hanging
  sleeves, stole ends trailing (bone `cape`).
- **Crypt:** Crypt Sexton = bent double under a coffin roped to his back, wide hat with a grave candle, shovel, a
  grave lamp on a chain. Bone Reliquary = a gilt shrine lined red, the skull inside is the head (it turns to look),
  rib arms spread, four blue candles on the roof, spine and censer under it.
- **Mining Isle deep:** Lost Collier = stocky, bearded, slate-blue overalls, a hump of ore with glowing teal crystals
  (own bright part), the right arm one boulder (it is the arm the blow comes from). Slag Tosser = a walking stove:
  pot belly with a lit grate, stove pipe, small masked head, a ladle of slag.
- **Fishing:** Dock Dredger = yellow oilskin, bucket helmet, peg leg, a net with holes and floats (bone `cape`), an
  anchor for a club. Deep Dredger = black coat, copper diving helmet with a lit port, torn hose, a lure. Current
  Wretch = banded, a jaw of its own (bone `jaw`), three tail bones, sail fin.
- **Unchanged, byte for byte:** Restless Sleeper, the six `mob_shot_*`.

Still at most nine parts a monster (`MonsterLooksTest`), 47 to 80 cuboids, atlases 128 or 256. No part of the first
pass lost its name (so no model file and no CustomModelData row is gone); ten parts are new (codes 12126-12135).
New paint helpers in `monsters.py`: `worn`, `settled` (ash, moss, barnacles on top faces), `rivets`, `bands`,
`_lattice` (a net: texels cut out). Less speckle everywhere: the grain was what made them one family. Goes live with
the served pack and the BossEngine jar (`boss-bodies.json`), nothing else.

## The Lullbreaker, a crafted revolver (2026-12-11 night, cloud session, branch `claude/lullbreaker-revolver`)

Robb: "eine neue waffe. die man craften kann. aber ne art revolver ? der auch quasi zielen kann. aber im fantasy
style ... gern so heftig animiert, wie die neuen boss waffen. wenn man nich zielt, is es ne art pump gun. wenn man
zielt, ne art jagd gewehr ? mit heftigen sounds ... mit nem logischen, durchaus mid game teuren rezept."

**Built and unit-tested in the cloud, NOT live and NOT seen in a client.** Items jar + pack. It rides in the next
live round. What only a client can show is listed at the end.

- **The item**: `lullbreaker`, "Lullbreaker", EPIC, a six-chambered spirit revolver-carbine on `echo_shard` (a plain
  item on purpose: a bow, crossbow, shield or spyglass blocks the left click while the right button is held, and
  `newer_clients.py` skips those). Stats from `gun.yml` (66 damage, 10 spread, 10 % crit, 75 % crit damage).
  `CustomItem.createLullbreaker`, `ItemProfile.LULLBREAKER`, give: `/aetherionitems lullbreaker` (also `revolver`,
  `gun`). No dev-menu entry yet (the dev menu is being rebuilt in PR #398).
- **Controls** (`gun/GunService`): **left click fires**, **hold right click aims**, **Sneak + left click** (not
  aiming) reloads early; an empty gun reloads by itself. F (parry), dash and roll are untouched. A left click on a
  mob in reach fires too (the blow is cancelled), the gun digs nothing.
  - *Scatter* (not aiming): 9 pellets in a 10 degree cone, each 0.14 of the wielder's damage, 16 blocks with falloff
    from 6, knockback by the share of pellets that hit, a 15 tick pump.
  - *Long Shot* (aiming): the gun comes to the eye, the world 3x nearer, walking 45 % slower. One ray, 72 blocks,
    2.0 of the wielder's damage, a 24 tick bolt. Standing still for 16 ticks locks the sights: a sure crit that
    goes through up to three foes (0.7 of the damage each further one), and a kill with it gives the round back.
    The top 28 % of a body is the head: 1.3x.
  - Shots are rays (what the crosshair is on is hit). Damage is one `ScriptedHits` call per foe (a share of the
    player's DAMAGE stat, crit from the player's stats), so armour, boosters and the boss rules decide as for the
    boss weapons' abilities. Targets as there: mobs and bosses, never players, pets or NPCs.
  - The chambers live in memory per player (a login or restart starts full): any change to the held item's data
    would play the game's lower-and-raise.
- **Every number is in `gun.yml`** (`gun/GunConfig`; server copy over jar defaults): stats, chambers, both barrels,
  aim (zoom, slow, steady time), reload time, feel switches (`hide-swing`, `kick`, the two volumes). Rough first
  values for the later balance pass. `GunConfigTest` holds file and code defaults together.
- **Models** (`BossEngine/tools/bossforge/gun.py`, on the boss weapons' forge; `python3 gun.py preview <dir>` draws
  side sheets AND the first-person view at the game's own hand position and 70 degree field of view): four models
  on `echo_shard`, CustomModelData 9018 `lullbreaker` (hip, slot icon, third person), 9019 `lullbreaker_aim` (the
  sight tube open; its pose puts the tube's axis exactly on the crosshair, so the player looks through the tube),
  9020 `lullbreaker_open` (cylinder swung out, held up), 9021 `lullbreaker_shell` (a spent casing). The plugin swaps
  the number on the held item (`gun/GunLook`); the game answers with its lower-and-raise, which is the raise to the
  eye and the drop for the reload. The item carries its own attack speed: at the hip the swing recharges in the
  pump's time (the game dips the gun and draws the recharge under the crosshair), at the eye it is instant so the
  tube stays on the eye. `GunModelTest` holds forge table, plugin and pack rows together. The gun is not in
  `BossWeaponLook` on purpose (its polish would reset the number).
- **No sword swing**: while the gun is held the player has a hidden Haste V (no icon, no particles), which shortens
  the arm swing to one tick; taken off (and a real Haste under it put back) when the gun leaves the hand.
  `feel.hide-swing: false` turns it off.
- **Zoom**: the client's field of view follows movement speed / abilities walking speed; HealthListener already
  keeps the two in step, the aim sets the walking speed apart (`gun/GunZoom`, negative for more than 2x) and hands
  it back through `HealthListener.refreshCombatStats`. It follows the player's own "FOV Effects" setting (at 0 %
  there is no zoom).
- **Effects, no particles** (`gun/GunFx`, on `hud/WeaponVfx` and Core `Vfx`): muzzle flash, two shock rings and
  sparks, a tracer per pellet, chips and sparks on blocks, a gash on a body; the rifle's beam with up to eight
  rings of torn air behind it, a crack decal on stone, a ring on a locked hit, the spirit of a locked kill flying
  home into the gun; at the reload the spent casings tip out (item displays with the casing model), motes are drawn
  into each chamber, a swirl as it shuts. Recoil is the client's own short tilt (`playHurtAnimation`, shooter only).
- **Sights on the HUD** (`hud/GunHud`, carrier glyphs `CP_GUN` 0xEA50.. from `tools/gen_carrier.py`): the scatter
  ring at the hip (dim while pumping); four ticks that close on the crosshair while aiming and lock in gold; the
  cylinder right of the crosshair with its lit chambers, a ring round it during the reload, red when empty; a hit
  mark (white, gold for crit or head, red for a kill). No chat, no title, no action bar.
- **Sounds** (`gun/GunSounds`, pack `sounds_gun.json`, merged by `build_served_pack.py`): 26 events `aetherion:gun.*`,
  each naming a recorded sound of the game with its own pitch and volume (as `sounds_mob.json`; no file of ours, so
  no synthesized sound). A shot is four events at once (boom, crack, the gun's metal, thunder rolling off), then the
  pump or bolt in two beats; open, casings, a chime per round, charge, shut; aim, lock, hit, crit, kill. A recorded
  file can later replace any event without code (`gun.blast` = `sounds/gun/blast.ogg`, add the folder to COPY).
- **Recipe** (`RecipeRegistry` "lullbreaker", Combat, unlocked with the Borderlands like the hook), the grid is the
  gun with the muzzle to the left: `IIB / PRG / __W`: 2 x 4 Compressed Iron, 4 Raider's Barbs, 2 Compressed
  Gunpowder, 2 Compressed Redstone, 2 Compressed Gold, 1 Compressed Dark Oak (1,024 iron, 256 gunpowder, 256
  redstone, 256 gold, 128 logs).
- **Combat system**: `CombatSystem.isRangedOrWand` knows the gun, so the melee cadence and the weapon tempo leave
  it alone.
- **For the round that brings it live**: Items jar on every server that loads it, pack rebuild (new: four weapon
  models + pictures, 15 carrier glyphs, `carrier.json`, `sounds_gun.json`, the `echo_shard` override file, which the
  build makes from the vanilla jar). `gen_carrier.py` rewrites every carrier PNG with other bytes (same pixels):
  only the new files and `carrier.json` were committed.
- **Only a client can show** (none of it was seen): the first-person poses and whether the tube sits on the
  crosshair; the feel of the dip on aim, pump and reload; that the hidden Haste really hides the swing; the zoom
  factor; the size and place of the sights; how the layered shot sounds. With a shield (or anything that is "used")
  in the off hand the right button uses that instead: no aiming then.

## Exile talk shortened, red thread as a help (2026-12-11, branch `claude/exile-short-talk`)

Robb (Exile test, 2026-12-11): the Ferryman on arrival and the Sentry at the Iron Ring talked far too much, the dialog
could be clicked away, and the red thread must be a help, not a hard gate. Quests only (no Core, no pack).

- **Shorter talk (`StoryLines`, `de.yml`).** Arrival: Ferryman now says two lines in all (the lift; the burning crater
  and the Sentry), was five. Sentry default 3 -> 1, reminder 2 -> 1, done 3 -> 2; Orrin offer 3 -> 2, reminder 2 -> 1;
  Usher offer 2 -> 1, done 3 -> 2; Gardener offer 2 -> 1, done 3 -> 2; the "What do I do?" answers of Sentry and Usher
  2 lines each.
- **Keepers open their desk (`StoryFlow.keeperDesk`).** With his boss's quest running, a click on Sentry / Orrin / Usher /
  Gardener's Boy used to recite the reminder lines and never reached the desk, so "told" was never set and the arrow
  stayed on him for good. Now the click opens the desk (one line + "What do I do?") and counts as told; the reminder
  lines stay only as the fallback when the bubble can't run.
- **The thread follows the player (`ExileRoad.follow`, every second per player on the island).** Leaving the quay
  (up the lift) without talking to the Ferryman completes "Across the Veil" quietly and starts "The Captain's Fall", so
  the arrow goes on to the Iron Ring. Walking into the circle of the next boss with nothing else running starts that
  boss's quest. The Captain's keeper step (talk to the Sentry) is skipped for anyone who has the vial or stands past
  the door. Nothing is locked: the gates were already open to everyone.
- **Clicking talk away (`TalkUx.advance`).** On the Exile a page cannot be turned by a click until it has been up
  30 ticks + length/4 (cap 70), elsewhere unchanged (12 + length/5, cap 34).
- **Any order (branch `claude/exile-any-order`).** The four bosses can be taken in any order once the crossing is
  done: each giver (Ferryman, Orrin, Usher, Gardener's Boy) offers his own boss's quest when it is AVAILABLE
  (`StoryFlow.ownExileOffer`), walking into a boss's circle with nothing running starts it
  (`ExileRoad.follow`). A boss felled while its quest was not running sets player flag `exile_killed_<boss>`; when
  nothing else runs, `follow` starts the quest and gives it the kill (then it is READY, arrow to the turn-in).
  Quests are still one at a time, so the credit waits until the running one is done.

### Exile bosses hit harder and aim at the player (2026-12-11, Robb's Hollow Sun test)

Robb (2026-12-11): the Hollow Sun is a great fight but often "zero aggressive": meteors miss, his teleports are weak and
not aimed, too little damage; every phase must get clearly more aggressive; T3 must hit hard, beatable only in good
gear, strong attacks aimed at the player, not chaotic. BossEngine only, no pack or Items change. Not seen in a client.
- **`combat/Aim`** (new): every player's walk sampled each tick and smoothed; `Aim.lead(player, ticks, share)` is where
  he will be. Thrown things lead a share of the walk, so a player who turns or stops still gets out.
- **`combat/Fury`** (new): later phases hit harder, first 1.0, last 1.4, the ones between in even steps (3 phases 1.0 /
  1.2 / 1.4, 2 phases 1.0 / 1.4), via `BossHits.fiercer` (scales the share, not the bare strength). Used in the strike
  funnel of Seraphine, the Unbroken, Nihil and Helios (Herald + Requiem); the Hollow Sun has the same steps per form.
- **Hollow Sun** (`HollowSunDirector`): reference health 180 -> 260 (his blows are light, strength 30-52). A plain blow
  (40): Main Combat III 3, IV 4, V 7; Collapse 2, 3, 5 (`BossHitsTest`). Meteors and the Red Giant's lava follow
  their player (with lead) until 18 / 15 / 13 ticks before impact (lava 14), then hold; scatter stars cut him off;
  one more star in Red Giant and Collapse, faster falls. Fold: the sigil follows and leads for 17 ticks (13 to get
  out), the landing sends a ring that must be jumped, Collapse folds 2x (3x under 20 %), the Red Giant folds onto a
  player more than 9 blocks away, and after a fold he swings at once. Lance and slam lead the target and steer harder
  later. Breath between moves 34/28/20 -> 24/16/9 ticks, walk 0.145/0.095 -> 0.17/0.2, shorter cooldowns, the Red
  Giant chains swings too, and a fallback picks the closest ready blow when the dice said nothing.
- **Seraphine**: palm and fist land where you are going; act II 25 % less dead air, act III 50 %; she drags faster.
- **Nihil**: the spat world's circle leads its target. **Unbroken**: Fury only (his keystone already tracked).

## The DEV menu cleaned up and brought up to date (2026-12-11, cloud session, branch `claude/devmenu-cleanup`)

Robb (2026-12-11): bring the dev menu up to date with everything added lately, nothing twice (Combat entries twice,
the T2 list twice, the Ashen Katana with a page of its own), logical, clean, a bit nicer, like the rest. Items only
(`AetherionItems/.../menu/dev/`), no pack, no other plugin. Built and unit-tested, NOT seen in a client.
- **Map** (`DevTheme`): dashboard, five categories (Items, Player, Bosses, World, Server) and Danger under Server;
  every page has one parent (Back follows it) and one home. Dashboard: categories on the left page, the five pages
  used most on the right (Skills, All bosses, Teleports, Test arena, Kits), six pins (F over anything) in row 5.
- **Items**: Weapons (Starter, Bows, Swords, Mainland, Exile, Dungeon, Movement, Prototypes), Armour (Combat sets,
  Boss sets, Crafted), Skill gear (5 set grids, a set button gives armour plus its weapon or tool), Tools, Boosters
  (+ Booster Lab), Charms, Resources, Boss keys (spirits, crypt spirits, Exile vials, Summons, echoes, boss items),
  Blueprints, Lore; Kits from the dashboard. God Kits (never worked), the Special Weapons page, the legacy farm portal
  page and the Deep Forge tiles are gone.
- **Player › Skills**: every skill (`AetherSkill.Category.LEVELED`) by +-1 / +-10 or straight to a milestone
  (1, 10, 25, 50, 100, 150), all six to 150 or 1. The skill trees plug in through `DevSkillTreeTools.register(...)`
  (summary, learn all, reset, max): a tree row per skill appears once registered. The old talent tiles
  (Eldervale loadouts, `skill:level`) on the isle pages are gone.
- **Bosses**: all 18 bosses as cards (`DevBossPages.BOSSES`): click = test arena, shift = here, right = key,
  shift-right = drops and set, Q = travel to its home. Test arena, Dungeons (floor or boss only), monster bodies.
- **World**: Morningbell, Mining Isle (+ Lullveins, Ore Troll, Kobold), Farm Isle, Fishing Isle, Forage and Origin
  (their own dev pages), Teleports (server hops, camps, Exile sites), Weather, Builder (NPCs, Spawns, Areas, Pet
  habitats, Props, Boss lairs, Places).
- **Server**: Status, Ranks, Testbots, HUD samples, Content kit, Danger (player wipe, own skills / tutorial / quests /
  island). Every reset opens the Confirm page first (`DevMenu.requiresConfirm`).
- Every reply is a HUD note (`DevSay`), never chat; buttons that run a staff command keep that command's reply.
- **Look** (`DevLook`, the visual layer for the look pass): every page is a Journal sub-page (`JournalPage.leaf`,
  category theme, plate "DEV · WEAPONS"); index pages are journal lines (icon + name written beside it), shelves use
  columns 1-3 and 5-7 (the spine stays free), row 5 is navigation. Visual pass 2026-12-12 (branch
  `claude/skilltree-visual`, seen in the real client): the title goes out as a component (as a legacy string the
  written lines lost their fonts), the isle pages (`Farm/Fish/MineIsleDevPages`) are ledgers like the Journal's
  Codex pages (head seal, one block of pockets), the Booster Lab has its well on a seal and no glass. What sits
  under a slot is decided in `DevLook.marks` (`DevLookTest`).
- **Test** `DevMenuStructureTest` (in the default suite): every page leads back to the dashboard, every hub lists all
  its pages, nothing is listed twice, every name fits its journal line, every reset asks first.

## Skill trees instead of talent slots (2026-12-11, cloud session, branch `claude/skilltree-ui`, NOT live)

Robb (2026-12-10/11): keep the Skyrim core (a skill levels by doing), one tree per skill, a point every few levels,
the talent slots gone, a clearer Skills overview; "extrem clean", plain useful nodes (more stats, longer dodge, faster
recharge, regeneration, mine faster, a double jump), no invented mechanics. Plan v3 (Claude Doc
https://claude.ai/artifact/Y5q5RigFSZqWox3BjTnRax) approved 2026-12-11 20:23 CET with the six recommended decisions.
Function built and unit-tested, not seen in a client. The look gets its own pass first (`docs/skilltree/HANDOFF.md`),
then one live round together with the DEV menu (PR #398, which this branch sits on).
- **Rules** (`skill/tree/SkillTrees`, `SkillTreesTest`): points 1 at level 1 + 1 per 3 levels (Lv 10: 4, 25: 9,
  50: 17, 100: 34, 150: 51). Per tree the emblem (Lv 1) and four lanes with tiers II/III/IV/V at Lv 10/25/50/100,
  every node 3 ranks: 17 x 3 = 51, a tree is full at Lv 150. A node needs a rank in the node to its left. Reset per
  tree: the first free, then 25 coins per spent point (full tree 1,275). Every level also gives a small level bonus
  (Fortune with the skill's tool for Mining/Foraging/Farming, Fish Catch, Combat damage 0.25 and Dungeon defence 0.2
  per level).
- **Nodes** (`TreeNode`, 102): ids are stored in `skills.yml` and looked up by id from the other plugins (never rename
  one). Lanes: Mining Speed/Yield/Finds/Work, Combat Attack/Defense/Agility/Hunt, Foraging Chop/Yield/Air/Work,
  Farming Harvest/Yield/Prize/Work, Fishing Catch/Reel/Luck/Work, Dungeon Bosses/Survive/Loot/Delve (the Dungeon tree
  opens with the first dungeon). Values reach the code through `SkillService.treeValue/treeRank` and `getStat` (with
  the place a stat counts); caps: Recharge 40 % (Combat + Dungeon), Lifesteal 10 %.
- **Where nodes work**: Mining and its isle (`MineSkills`, gold spot, finds, Foreman contracts, Ore Sight glow),
  Foraging (Heartwood, Lumber Board, wood cap, Crown Finds), Farming (Prize Crops by weight, shine, Golden Hour,
  Harvest Orders with Order Pay, double/triple crops), Fishing (faster bites, Easy Catch = the whole bar green, Easier
  Reeling, streak saver, double catch; Shoal Sight, rare/legendary bites and heavier fish on the Fishing Isle; Trophy
  Pay), Combat and Dungeon stats and bursts, Dungeons (`SkillTreeBridge`, Chest Sight), Core (`BlockGlow`,
  `FlightLease`, `InventoryVeil`; `ProgressAccess`, `CharacterStore` and the transfer snapshot carry the trees).
- **Air lane** (`AirLane`): Double Jump at Foraging 10, Higher Jump, Speed, Triple Jump at 100. The jump key reaches the
  server as a flight toggle, so flight is allowed as a key only (`FlightLease`: never stored, never carried to another
  server); off on Morningbell, in dungeons, the Exile, boss fights and arenas, on jump pads and rides. Fall damage stays
  vanilla (flight is taken away before the ground).
- **Pages** (`SkillPages`, `SkillArt`; art from `tools/gen_skill_tree_art.py`: font `aetherion:skilltree`, fonts
  `skt_<y>`, `skilltree-art.json`): Journal › Skills = the six skills down the left of a full-window page (chest +
  inventory area, `InventoryVeil`), a click opens that tree in the same window, a click learns a node, two clicks
  reset. The text shader lifts the pages' colours over vanilla's "Inventory" label (`gen_carrier.py`, block
  `aetherion-pages`).
- **Look (visual pass 2026-12-12, branch `claude/skilltree-visual`, NOT live, seen in the real 1.21.1 client through
  the ui-probe)**: Journal parchment, ink seals whose ring turns gold a third per rank, the list as Journal lines with
  the XP bar as each row's rule. Pages move (`tools/tree_anim.py`, `WITH_ANIM = True`, `SkillArt.Motion`): a glyph's
  colour carries a role and the game tick its page was sent, the text shader fades, wipes, glides or pops it (list
  in, list -> tree, tree -> list, node learned); newer clients see the last frame at once. Tooltips everywhere are
  ink + brass (`tools/gen_tooltip.py`: block `aetherion-tooltip` in `rendertype_gui.vsh` for 1.21.1, sprites
  `gui/sprites/tooltip/` for newer clients, copied by `build_served_pack.py`). A lesson's target row or node wears
  the Journal's call ring. The Journal and its sub-menus wear the same seals (`gen_gui_chrome.draw_seal`), and
  `de.aetherion.core.api.PageMotion` (ProtocolLib, configured by Items with `SkillArt.pageMotion()`) lets new
  lines of any kit page fade in and the call ring breathe, and hides vanilla's "Inventory" label behind every kit
  page (page colours, as on the skill pages). Details, open points and what the client taught:
  `docs/skilltree/HANDOFF.md`, "The visual pass, state".
- **Gone**: talent slots and presets, `SkillMenu`, `SkillOverviewGUI`, `SkillPresetsGUI`, `SkillFlavor`,
  `TalentUnlocks`, the old talent effects (Steady Line, Tall Tales, Tide Reader, ...). Old talent data drops out of
  `skills.yml` on the next save (pre-beta: no migration).
- **Texts**: every talent line speaks of trees (Miss Ledger's lesson "Your First Skill Tree", Hilde's Combat node,
  the Shaft Foreman's first Mining point, Journal, Handbook, Codex, Quests `de.yml`, the cockpit's command list).
  Internal ids keep their old names (`Step.TALENT`, flag `strand_foreman_talent`, LangPack keys `foreman.talent_*`).
- **Commands**: `/skills`, `/skills <skill>`; staff `setlevel`, `xp`, `learn`, `maxtree`, `cleartree`, `wipe`.
  DEV › Player › Skills gets a tree row per skill through `TreeDevTools`.
- **Checks**: `SkillTreesTest` and `SkillArtTest` (default suite), previews with `tools/render_title.py`, the real
  1.21.1 client on GitHub: workflow `ui-probe.yml` (commit message with `[probe]`), see the HANDOFF.

## The Journal sorted and moving (2026-12-12, PC session, branch `claude/journal-motion`, NOT live)

Robb: "einmal das ganze Journal so smooth animieren", "aufräumen, wirklich perfekt aufbauen, dass man sich gar nicht
nicht zurechtfinden kann". The skill pages and trees are untouched. Map old -> new and the five rules:
`docs/journal/STRUCTURE.md`.
- **Structure**: one home per thing (Today only points and sets the bookmark on the thing's chapter), Back is the
  bottom-left corner on every page and goes one level up, its tooltip names where to (`ManagerNav.button(Chapter)`,
  `ManagerNav.to(page)`, `AetherionManager.back(player, home)`), no Close buttons inside the book, no dead ends
  (Anvil has Back). The Codex's front page is its contents page (four books as tiles, no tab strip, no Skills
  tile), the books' tabs are the four books, Back leads book -> contents -> Journey. Handbook lives on Journey,
  Milestones and Aetherlex only inside Codex and Pets. `ManagerChrome.Page.SKILLS*` are gone.
- **Where am I**: a sub-page's plate is its own name; the leather strip under the paper carries the whole way
  ("Workshop › Shop › Boosts", last word lit, fonts `jrn_crumb_<rows>`, at most 147 px: leading crumbs fall to
  ".." before the parent does). Labels in code are ways from the chapter's spread ("Shop · Boosts"); the chapter's
  name is put in front. German readers get plate and way in German on the wire (`PageMotion.reader`,
  `JournalDe.crumb`).
- **How a page knows what it is**: `core/api/PageMeta` interns every drawn page (`JournalPage.Spread`,
  `JournalPage.Sub`) and appends a four-character zero-width token to the title (font provider in
  `gen_journal_art.py`); `PageMotion` finds the page by the token on the wire, compares it with the page the player
  saw last (`PageMotion.Seen`) and redraws it with the right move (`PageMotion.Change`): the book opens (unfold),
  another ribbon = a page turn forward or backward (a sheet glyph hinged at the spine, the old words ride its
  front, the new ones its back, the page that stays keeps ghost lines), deeper = unfold from the spine, Back = fold,
  siblings (Codex books, shop shelves, storage pages, Aetherlex regions) glide left or right by their order, the
  same page again = only new lines fade in. Pieces both pages share stand still. A title that goes out as a legacy
  string (`view.setTitle`) carries art only and gets its words on the wire.
- **Shader**: `tools/journal_anim.py` (32 reds, 7 tints, 12 motions, roles in `journal-art.json`), block
  `aetherion_journal` in `rendertype_text.vsh` via `gen_carrier.py`; `tree_anim.py` only got the hook. Items
  configures it with `JournalArt.pageMotion()`. On a turn the line icons wait behind the sheet
  (`JournalMenu.stage`, `stage_ticks`). Newer clients (no core shader) see the last frame at once, as on the skill
  pages.
- **Kick guard**: `PageMotion` still rewrites OPEN_WINDOW on a `shallowClone()`; `PacketCloneGuardTest` and
  `PageMotionTest` unchanged and green, `JournalMotionTest` (Core) covers the changes, the token, the way and the
  lift. Seen in the 1.21.1 client on the real wire (ui-probe run of `f95b1090`, ProtocolLib 5.4.0): the book
  opens, turns both ways, unfolds, glides, folds, no kick. A page whose token is not known (drawn by another JVM)
  only gets the old soft fade; the first Journal after a cold start may stand there at once.
- **Long names**: a line too long for its page breaks at a space, at its own hyphen, at a named break
  (`JournalPage.breaks`, set by `JournalDe`: Weg-weiser, Boden-pfeile, Haupt-insel) or where a syllable starts
  (`JournalLineBreakTest`). The talk log is "Dialoge" in German. A sub-page's tail wears the silk of its
  chapter's ribbon.
- **Checks**: `mvn -pl AetherionCore test`, `mvn -pl AetherionItems test`; previews as in the HANDOFF with
  `-Djournal.samples`, `-Djournal.spreads`, `-Djournal.motion` and `render_title.py <file> <dir> <jar> [seconds,...]`
  (a list of seconds renders the frames of a move); the ui-probe gallery opens every spread (EN/DE), every sub-page
  (EN/DE) and the pairs `pre_*` / `move_*` of every kind of change, and walks the book once on the real wire
  (`move_wire_*`: unmarked titles, Core's `PageMotion` with ProtocolLib in the probe server, `ci/ui-probe` `Wire`).
- **Needs a pack swap** when it goes live (new glyphs, fonts and the text shader), together with Core + Items +
  AetherMobs + Hub on every backend that loads them.

## The UI pass: everything a player sees in the Journal's look (2026-12-12, PC session, branch `claude/ui-pass`, NOT merged, NOT live)

- The third visual pass after the skill pages and the Journal: HUD, popup scroll, NPC talk panels, every kit menu
  (`ChromePage` draws the Journal's leaf once for all of them), Back on the folded corner (`ChromeBack`), the
  vanilla screens, written books, client buttons, hotbar, toasts, tab list and world label plates.
- What was built, what the real 1.21.1 client showed (ui-probe runs with their shas), what is only built, the small
  function changes, the deploy list and the open points: `docs/uipass/HANDOFF.md`, section "The UI pass, state".
- Going live needs: merge the branch, jars of Core, Items, Quests, Mining, Foraging, Hub, Guilds and Pit on every
  server that loads them, and a pack swap with `build_served_pack.py` (new COPY entries are listed there).

## Farming Isle "Brightwater Steps": the new isle as a generator (2026-12-12, PC session, branch `claude/farming-isle`, NOT merged, NOT live)

- Our own Farming Isle to replace the bought Eldervale schematic in place: a terraced valley, five terraces up a
  road with four gates (Farming 5 / 12 / 20 / 30), a stream with sluices, 74 fields, eleven houses, the mill on top.
  Design, decisions (D1..D9, all option a) and assumptions: `docs/farming/DESIGN.md`; work order: `docs/farming/HANDOFF.md`.
- Built offline only: the generator and its checks (`AetherionFarming/tools/isle/`, README there), preview pictures
  (`docs/farming/shots/`), 23 farm props on `turtle_scute` 8481..8503 (`AetherionItems/tools/farm_props.py`, in the
  pack sources and in `build_served_pack.py` COPY), and the config sections for the plugin
  (`places.py` -> `out/config/`, not in the jar's config), and the way in: `export.py` (stage) and `graft.py`
  (replaces only what is above y 66 inside the isle's chunks, keeps the mainland below; backup, rollback),
  rehearsed on a made-up world with `graft_selftest.py`, never run against a server.
- Not done: no Java (gates, sluices, lesson's new field, wart/pumpkin/melon on the isle, turning sails), no pack
  swap, no world swap. Nothing of it was seen in the game. Today's live isle and config are untouched.

## The Farming Isle Brightwater Steps (2026-12-12)

Fable designed and generated the isle (docs/farming/DESIGN.md, `AetherionFarming/tools/isle`); the systems round
built it into the game (README there, "The systems round"): four terraces gated by Farming 5 / 12 / 20 / 30, the
Farming strand FA3..FA7 on the isle (no Larder, never off the isle), every farm system on the new fields, the cast
of ten, the Atlas book `/brightwater` and the compass minimap.

**LIVE 2026-12-12 19:30-19:35 CET on all seven servers** (round `farmisle`, PR #413 merge 56a40139, bundle branch
`claude/farmisle-deploy` 646b8d79; served pack 87a5b3f6, was 357e82f9; Core 80b8aa8d all seven, Items 315d08f5 +
Quests 055fbbab six MMO, Farming 180c05ab on mmo-r + mmo-c). mmo-r: the whole box x -496..-113, z 416..783 replaced
from the world's bottom (the old Eldervale isle reached from below y 30 up to y 199 and no mainland lies in the box:
`deploy/farmisle/farm/survey.py`), 5.4 million old blocks gone, config sections patched, places of 8 players wiped
(layout brightwater-1). Start log: terraces 5, 25 plots, 10 NPCs, 656 props; both farm pads measured their arcs
(23 over the line, no clash). mmo-c (world `aetherion_exile`) has the jar only. Not seen in-game yet; rollback
`staging/farmisle/rollback.sh --all` (backup `backups/farmisle`).

**Turning sails and water wheel (2026-12-12, built, NOT live, not seen in-game):** Core only. `WorldDecor` turns every
prop whose cmd is in `PropSpin.DEFAULTS` / config `decor.spin` (8484 mill sails 18 deg/s, 8485 water wheel 36 deg/s,
both clockwise seen from the north) about the model's front axis: 45 degree steps as long glides (50 / 25 ticks), a
pose is sent once per step and only while a player is within 128 blocks, phase from the server tick, view range 2.5.
No pack, world or `decor.json` change. Deploy = Core jar on all seven + restart.


## Fishing overhaul (2026-12-12, PC session + cloud systems round, PR #416 merged 0136c409, LIVE round `fishisle`)

Steps 1 to 5 of `docs/fishing/HANDOFF.md` section 5 are on the branch; nothing was deployed and no server touched.
- The cast (Java, built and tested, seen in the client through ui-probe run `3574d0657e17`): nibbles before the
  bite, the fish icon riding the Focus track, a tug played by turning the view for rare and legendary fish, lure
  fish models (codes 8504..8510), all numbers under `minigame.*`. `docs/fishing/DESIGN.md` part 1.
- The new isle "Skywater" exists as a generator only (`AetherionFishing/tools/isle/`, README there): `isle.py`,
  `check.py` (green), `views.py`, `places.py`. Pictures in `docs/fishing/shots/`. The world still holds the old isle.
- Harbour props (codes 8511..8524) are in the pack sources and in COPY's folders; not in the served zip yet.
- Config sections for the new isle wait in `AetherionFishing/tools/isle/out/config/` (patch, never overwrite).
- Open (Opus): export/graft of the isle, the rule "nothing bites in a water you have not opened" with the pier
  gates (`fish-waters-gates`), strands FI3..FI7, species for the new water `sky_eye`, the boards (step 6: German
  for LakeMenus / LakeText / FishShopService, Angler's Log pages), the Eldermaw's body, minimap tiles.

### The systems round (2026-12-12 night, cloud session, round `fishisle`, same branch)

Everything "Open" above is built in. What a player meets:
- **Gates.** `fish-waters-gates` (written by `places.py`) holds every water's level: nothing bites below it or before
  its gate was walked to with the level (`FishGates`, per-player gate bodies 8514/8515, the lock note under the
  compass). A new `layout` (now `skywater-1`) wipes found waters and strand steps and puts the cast on its presets.
- **Strand FI3..FI7 on the isle** (`FishStrand` counts, `Strands.fishIsle` cards): reed gate at Fishing 5, Ripple
  Rod, 1 Compressed Cod to Hesk at the Smoke House; Mirror Reach at 12; every rim water; South Deep at 20 + a Trophy
  Fish to Hesk + Keelhaul Rod; the Sky Eye at 30 and its legendary, then Maren. The Dock Scaler is not on the road.
- **The lesson** (`LakeLesson`) points at Lantern Cove, ends with the `fishing_eldervale` teleport unlocked and the
  reed gate as next step; no encounters in the lesson or under `encounter-min-level` (5).
- **Cast of six**: + Brannoc Vell (Pier Warden, gates board) and Hesk Tarrow (Smoke House, deliveries), painted skins.
- **Boards in German and English**: the isle book `/skywater` (alias `fishjournal`, also an Atlas line "Fishing
  Isle"), the Angler's Log as a species book (18 fish icons, turtle_scute 8530.. known / 8550.. unknown,
  `AetherionItems/tools/gen_fish_icons.py`), gates, smoke house, bait, trophies, lake watch, fish shop; water
  blurbs `blurb-de`. Catches, events and ranks are notes under the compass and bursts, never chat or titles.
- **The Eldermaw** swims as its own body: the pack's `lure_maw` fish (8525) scaled 9 in an item display, no glow.
- **Minimap** sheet `fish_top` (`gen_minimap.py --fish`), proven by the pad home's slime.
- **Deploy**: bundle branch `claude/fishisle-deploy` (`deploy/fishisle`, the farmisle pattern: survey, graft, config
  patch, Hub pads + teleport, pack, jars).

**LIVE 2026-12-12 22:34-22:39 CET on all seven servers** (round `fishisle`, PR #416 merge 0136c409, bundle branch
`claude/fishisle-deploy` 10ec06ed; served pack d943cb42, was 87a5b3f6; Core 885e629d all seven, Items 4d71f18c +
Quests e3804225 six MMO, Fishing 91457f15 on mmo-r + mmo-c). mmo-r: the survey found all four box edges empty and
one piece (the old isle, 4.9 million blocks), so the whole box x -576..-209, z -1056..-705 was replaced from the
world's bottom (cut y -256; regions r.-1.-2, r.-1.-3, r.-2.-2, r.-2.-3, 506 chunks; old entities and POI in the box
removed; 64 new props, 720 in all). Config: 10 Fishing sections patched on mmo-r + mmo-c. Hub: `fishing_to_origin`
now sits on the isle's slime pad (-381..-379, 89, -805..-803), `spawns.fishing_eldervale` is the Skywater landing.
Start log mmo-r: layout skywater-1, 13 waters with a level, 11 gates, 24 shoal spots, 6 NPCs; Hub loads 8 isle pads
(origin_to_fishing lands at -380 90 -815.5, the way back reaches the origin pad). Farming's return pad had lost its
slime with the farmisle graft; it was refilled (10 blocks) in the same round. mmo-c (world `aetherion_exile`) has
jar and config only. No Aetherion errors. Not seen in-game yet; rollback `staging/fishisle/rollback.sh --all`
(backup `backups/fishisle`, 66 MB).

## Code cleanup 2026-12 (2026-12-13, cloud session; LIVE: #425-#435 since 04:52 CET (round `codeclean`), #436 since 12:50 CET (round `jawout`))

Robb's ask: take out old junk, no gameplay or mechanics change. Seven PRs, each with green CI and a behaviour-neutral
proof; full write-up, decisions still open and the performance list: `docs/CODE_AUDIT_2026-12-12.md`.
- #425: 72 junk files (6.7 MB) out, entry docs fixed (the repo is public), `.gitattributes` keeps Core's font table
  binary, CI runs every reactor test (270) and compiles the UI probe. Jars unchanged.
- #428: 1,307 unreachable declarations (9,867 lines) out, list in `docs/cleanup-2026-12/deleted-declarations.tsv`.
  Core API methods are gone with them.
- #429: the old copy-model `LoadoutGUI` and dead migration branches in Hub and Guilds (700 lines).
- #430: helpers copied inside one plugin now exist once (BossHits, ItemManager stats, AetherMobs item key, Foraging
  HOLD map, Items `DisplayFx`, Farming `PropPieces`, Items `MillstonePieces`).
- #433: small leftovers with no reader: Items `CodexGui`, the `story-flags.yml` load in Quests `StoryState`, 12 unused
  Quests German keys, the Deep Forge builder and tick in Mining `MineProps` (the `DEEP_FORGE` piece stays for the dev
  command), and Core `config.yml` quotes its `"on":` key (same value as the built-in default).
- #435 (Robb's choice on the old content): the ten Exile one-shot tools in Core `exile/` and their `/exile` staff
  subcommands (paste, quayundo, clearsaint, restoremap, cleararena, repairquay, turnquay, tidy, gatecut, causeway,
  placequay). mmo-c no longer cuts the Iron Ring gate at start. `/exile` keeps go, return, replay, stop, where,
  landing, setquay, vial.
- #436 (Robb's choice: "Jawcamp/Titan and the Amethyst Mine go, incl. the Booster texts that point to them"): Mining
  `titan/`, `veins/` and `isle/AmethystMine` (8,199 lines) are gone with `/amethyst` (`/veins`), `/deepmines`,
  `/jawcamp` (`/camp`) and `/titan`, the Titan runes and items, the Heartforge, the Veins Foreman, the Jawcamp cast,
  Resonance, Shardlings and Geode Hearts. Core `MiningAccess` loses `veinsForemanAnchor`, `veinsWorldName`,
  `isVeinsWorld`, `enterAmethystMine`; `ItemFactoryAccess` loses `boneGrafts`/`addBoneGraft`. The isle, the Lullveins,
  Crystal Finds, Heartstones (Undercroft), contracts (an old saved Veins shift restocks as before) and mastery play as
  before. The Anvil shows the four Bonegraft sockets and their note only on a piece that already has grafts, without
  Heartforge words; the graft mechanic stays. **mmo-m hosts no place any more:** Mining (`MinesPassThrough`) sends
  every joiner on to the main world, 2 s after the join and again every 10 s while the player is still there; the
  start log says "Mine server: no place is hosted here; joiners go on to the main world." The Veins Foreman's saved
  name label is removed when its world loads (`mining/RetiredNpcs`, log line "Retired NPC removed: veins_foreman
  ..."). Dead after the deploy (patch out of the live YAMLs, never overwrite; harmless if left): Mining config
  `veins.*`, `titan.*`, `amethyst-mine.*`, `crystal-finds.veins-multiplier`; Mining data `veins.yml`, `npcs.yml` (the
  Veins entrance), `veins-dig-snapshot.bin.gz`, `titan.yml`, `titan-relics.yml`; the worlds `aether_veins` and
  `swallowed_isles`. Titan runes on gear and Titan items in bags do nothing any more (the beta wipe takes them).
- **LIVE 2026-12-13 04:43-04:52 CET, round `codeclean`** (bundle branch `claude/codeclean-deploy`, never merged):
  all 17 plugin jars from `main` `3f21e74` on every server that loads them, all seven restarted right away. Core
  `45343e9b` on all seven; Items `946271a9`, Quests `ec7730e8`, AetherMobs `389e1c1f`; BossEngine `d4c79969`, Mining
  `8f6bee9e`, Foraging `380d8518`, Farming `9b3641a7`, Fishing `d46cf7bb`, Dungeons `2e892fdd`, Beta `98671b1d`, Hub
  `0a91929e`, Tutorial `8fb471b6`, SamuraiBoss `04fb1bb1`, Gnomon `e9c2c637`, Guilds `5163ad54`, Pit `bfa0d1fe`.
  The surface check against every live jar found only MISSING lines that were expected (the 41 of the audit doc,
  section 3), removed from main earlier (the live jars were older) or numbered inner classes; the Core font table had
  65,536 bytes; no linkage error at start, only the known Essentials line. Same round: served pack
  `383ee658` -> `300825c0` (the tab panel of #432), TAB re-patched to the warm style, The Hush switched off
  (`hush.yml` `enabled: false` on hub, mmo-t, mmo-r, mmo-d, mmo-c; Robb's choice: off only, the code stays), proxy
  settings renewed. Rollback only on Robb's word: `staging/codeclean/rollback.sh` (backup `backups/codeclean`, 77 MB).
  Not seen in-game.
- **The proxy restarts itself:** on the live host a stopped proxy comes back on its own (a start loop). A step that
  restarts it must write its files first, mark the log before the stop and accept the loop's restart; a start
  command after the stop only says "already running". The round's go step missed this and put the server-list icon
  and the new MOTD line back (the proxy runs with everything else). `deploy/codeclean/brand.sh` in the bundle does that
  step alone, rehearsed on a fake network with the same loop. **Server-list icon and the brass MOTD line LIVE since
  2026-12-13 12:41 CET** (brand.sh after Robb's typed Go at 12:39: the proxy was gone 55 s and came back on its own;
  the status ping shows the new icon and the brass first line; the old files are in `backups/codeclean/proxy/files`,
  `brand.sh --back` puts them back).
- **LIVE 2026-12-13 12:44-12:50 CET, round `jawout`** (#436; bundle branch `claude/jawout-deploy`, never merged; Robb's
  typed Go 12:39): all 17 plugin jars from `main` `afe3d3c2` on every server that loads them, one after the other,
  mmo-r first, the hub last; the proxy, the pack and every config stayed. Core `0e89ff51` on all seven; Items
  `4093e0ca`, Quests `145fd149`, AetherMobs `95174c46`; BossEngine `b490e9c0`, Mining `221acd89`, Foraging `0c331fe0`,
  Farming `6cfbfc26`, Fishing `2f47b2e1`, Dungeons `92279a3b`, Beta `960223c2`, Hub `7c1d9ffc`, Pit `51c5933f`, Guilds
  `63e59507`, Tutorial `2287fb66`, SamuraiBoss `f556df7d`, Gnomon `2382fc7f`. Before anything was touched every live
  jar was still round codeclean's, and the Mining jar missed exactly the 58 lines of #436, no other jar anything. At
  start only the known Essentials line; mmo-m says "Mine server: no place is hosted here; joiners go on to the main
  world." mmo-m's default world is still `jawcamp`; the folders `aether_veins` and `swallowed_isles` (mmo-m) and
  `aether_veins` (mmo-c) stay on disk, no Multiverse or bukkit.yml entry loads them. Deleting them or switching mmo-m
  off is Robb's call. Rollback only on Robb's word: `staging/jawout/rollback.sh --server <alias> | --all` (backup
  `backups/jawout`, 65 MB). Not seen in-game.
- **#448 + #449, the dead content (Robb 2026-12-13: "wir brauchen und wollen keinen alten Müll"; only Samurai and
  Gnomon stay as test bosses).** #448: The Hush (module, `/hush`), the Bloodstone arena (`/bloodstonearena`, hub spawn
  id `bloodstone`), the effects and Codex rows of the eight bosses without a template since 10-28 and the seven quest
  NPCs that only pointed at them, `ShabbyMinePrep` (`/hubadmin shabbymine`), Pit aliases `lobby`/`spawn`, Deep Forge
  in the Mining Isle spawn text. #449: AetherionStressBots (module, Core `TestBots*` API, dev menu pages). Audit doc
  parts 8 and 9.
- **LIVE 2026-12-13, round `deadcontent` 15:51-15:57 CET (#448, main `669fba36`) and round `stressbotsout`
  16:01-16:08 CET (#449, main `108b942c`), all seven OK** (only the known Essentials line). Round 1's jars still
  carried stale resources (`hush.yml`, Jawcamp skins) from an unclean `target/`; round 2's are a clean build: build
  deploy jars with `mvn clean install`. While each backend was down, the round's `clean.py` patched the live YAMLs
  (Mining `titan`, `amethyst-mine`, `veins`, `mine` (world aether_veins), `crystal-finds.veins-multiplier`, district
  `deep_forge`; Hub `aether-paste.amethyst`, `spawns.bloodstone`; the FancyNpcs NPC in the missing world
  `aether_farm_island` on mmo-r) and deleted `hush.yml`, `bosses/the_hush.yml`, `bloodstone-arena.yml`; copies in
  `backups/deadcontent/<alias>/files`. Rollback only on Robb's word: `staging/<round>/rollback.sh`.
- **Host sweep 2026-12-13 (no restart):** ~30 GB of junk deleted: heap dumps on mmo-r (12 GB), deploy staging and
  backups older than 12-10, Crafty remains (archive, backups, crafty-4 copies of live servers, marker files, token,
  installer; the three Theo servers in crafty-4 stay), 154 jar backups and data folders of plugins that do not run
  there, 28 old world copies (`aether_veins`, `swallowed_isles`, `jawcamp` included), ~1,580 WorldGuard/FAWE folders
  of worlds that no longer exist, Mining `veins.yml`/`npcs.yml`/`titan.yml`/dig snapshot, the warps `ashenvoid` and
  `bloodstone` on mmo-r, the Multiverse entry `world_fathers_trees` on mmo-d, bukkit.yml world entries without a
  world, the StressBots runner and services, the test-server copies (tut-stage, isle-stage, hud-stage, hub5,
  hubtest4, playtest proxy; also out of the Bridge's server list), the website work folders on the host, the old
  Lullveins world on mmo-r, parked DiscordSRV on hub and mmo-d. Kept: `aetherion-control` (lullvane.com `/api/web`
  still runs on it) and the folder name `crafty/servers` (Core reads that layout).

## Morningbell v2 (2026-12-13, cloud session, PR #451 merged 6c2f1fe1, LIVE round `mbv2`)

Robb's review feedback (2026-12-13): far too many bubbles and popups, only meaningful dialogue, combat after ~20 min
is weird, farm and pets in an odd order. Plan and decisions: the review doc's section "Neuer Ablauf (Version 2)".
- **New order** (`isle/Step.java`, 39 steps): Bell/Oda, Journal, Burr, Grett (quarry, iron refused at the iron
  itself), Ansel (copper gear, sword, booster), then straight to **Hilde** (finisher, parry, roll, then the skill node
  Longer Dodge, graveyard), **Wren** (gives one Catch Sphere, catch, the first pet comes out by itself), **Hob**
  (harvest, biscuit from the Recipe Book because the rabbit is hungry, feed), **Wim** (the bell is gone), Old Clanger
  on the Flat as the finale, Wim, depart. Gone: CRAFT_SPHERE, EQUIP_PET, OPEN_LEX, DRILL_DASH (dash is not taught).
  A run that started before v2 (no `order-v2` flag) starts again at ARRIVE.
- **Fewer words**: every teacher at most 3 bubbles (4 for new UI), no repeats of bar/arrow hints, no forward refs;
  learned cards 9 -> 5; no captions in the arrival or depart film (`Scenes`).
- **Arrows on a net**: `isle/Way.java` joins the trail with `isle/links.json` (harbour road square -> village_harbour,
  from `tools/isle/layout.py` LINKS) and routes with Dijkstra per goal; `Guide.lead` caches the route per goal so the
  ground arrows keep their grid. `WayTest` (5 tests, fixture `trail-2026-12-13.json`).
- **Quiet levels on the island**: Items `SkillService.quiet` (set by Tutorial on the isle role) keeps levels to banner +
  sound while a lesson runs (no +EXP lines, no skill-level notes, no world pace or level cards). The mainland welcome
  card (`MainArrival.islandLevels`) names the level and what it opened (world pace, auto pickup, stat bonus).
- AetherMobs `PetCatchListener.sendOutFirst`: the first caught pet walks out by itself.
- Not in this round: fishing on Morningbell (E6, after Robb tested fishing himself).
- **LIVE 2026-12-13 19:40-19:46 CET, round `mbv2`, all seven OK** (jars only, all 17 from `6c2f1fe1`; Tutorial
  `6eafe455`, Items `513df72b`, AetherMobs `102fd0a8`, Core `dd7e0b50`), MISSING 0 on every jar, nobody online, only
  the known Essentials line. Bundle `deploy/mbv2` on branch `claude/mbv2-deploy`; the dry run now accepts a live jar
  of any recent round (`PREVS`). Rollback only on Robb's word: `staging/mbv2/rollback.sh --server <alias> | --all`.
  Not seen in-game.

## Main island overhaul: prepared for Fable (2026-12-15, cloud session, docs only, nothing built)

Robb's plan: one Fable thread right after his weekly reset rebuilds mmo-r's main island (OriginBuilds' bought
~1000 x 1000 map) as our own island of about 750 x 750, with no budget limit; Opus rewires NPCs, quests and pads
afterwards. The work order and everything known about today's island: `docs/mainisland/` (`HANDOFF.md`, `TODAY.md`,
`RESEARCH.md`, `FABLE_PROMPT.md`). A read-only survey kit (`docs/mainisland/survey/`) copies the live world once from
Robb's PC to an encrypted ref `refs/mainisland/survey-*` for the cloud run (private key in the project's files, never
in the repository). Second pass the same day: Fable runs at effort xhigh, builds in order of importance with a
`PROGRESS.md` for an Opus takeover, and `HANDOFF.md` section 2b sets the detail standard (NPC talk stages, pet habitat
map with strict areas, a block audit for anything out of place, the felling rule for trees, props reused or redone);
tale chests are dropped.

## The combat curve (2026-12-15, cloud session, branch `claude/combat-curve`, NOT merged, NOT live)

Robb after the Dixtroy run: the Hollow Sun's set without boosters made the Hollow Sun easy, yet the cheapest armour
with a few boosters beat its numbers. The whole curve, its numbers and the calculator: [COMBAT_CURVE.md](COMBAT_CURVE.md).
- **Boosters** on combat stats add a share of the piece's own base (Diamond 3.6 %, full piece +50 %), no flats any more;
  upgrades rebuild from the new piece's base. Every combat item is put on it once on its next refresh (PDC
  `combat_curve_rev`, Items `CombatCurve.restamp`). Mining Power, Fortune and the gathering specials keep their flats.
- **Boss gear one tier over its boss** (`BossGearBalance`): rite drops at Combat II, the Pathwarden's at Combat IV, the
  Exile's at Combat V and a little over (Hollow Sun set x1.15 toughness, every number at least Combat V's). Hollow
  Longbow and the Staff (Fence, rite-tied) 88/72 -> 33/31. Boss pieces hold their born rarity's share, so their
  tooltips show what they give (`DungeonCore.statMultiplier`); five Exile test uniques are in the table now.
- **Bosses** (`BossCurve` health, `BossDamage` references): 3 plain blows in the gear of their tier (rites 4); Exile
  health x0.58 (Hollow Sun 120,000 -> 70,000), Pathwarden 52,000 -> 24,000, the Exile hits harder (Hollow Sun
  reference 260 -> 350). Six seconds after a boss blow regeneration and lifesteal heal 35 %.
- Tests: `CombatCurveTest` (Items), `CombatCurveReportTest` + `BossHitsTest` (BossEngine); Core 101, Items 133,
  BossEngine 32, Tutorial 5 green.
- A booster only fits where it raises something (Lapis on Simple armour, no Health: refused, not in the tooltip's
  "Fits" line, not on Ansel's shelf on Morningbell). The tutorial's first Oak booster on the Simple Sword: Crit Damage
  38 -> 39.4 (was 42.5).
- **Deploy (on Robb's typed go):** Items on the six MMO backends, BossEngine on hub, mmo-t, mmo-r, mmo-d, mmo-c,
  Tutorial where it is loaded, then restart them; no pack change. Before it, check the live `plugins/BossEngine/config.yml` for `damage.reference-health`
  or `curve.health` lines (they would override the code values).

## The new main island (2026-12-16; built in the cloud, wired in on the PC, round `mainisle`)

Our own main island for mmo-r's `world`, to replace OriginBuilds' bought map in place. It exists as a generator, as a
stage of region files and as config drafts; no server has loaded it and nobody has seen it in a client.

- **What it is.** Land of 510,463 columns (the area of a 714 square; the old island: 866,103) in x -447..489,
  z -524..331, 51.2 million blocks, y -103..222. The capital **Lullvane** stands on a terrace above **Anker
  Harbour** in the north (spawn 19.5 78 -163.5, 136 blocks from the quay instead of 496); from its gates one road
  goes to each skill's country and on to that skill's Leap on the rim that faces its isle; Mount Skyreach closes
  the west; the Borderlands lie behind the Long Watch in the south-east, with the Crypt under the Sinkhole and the
  King's Causeway to the Veil Quay. The design as built: `docs/mainisland/DESIGN.md`; the old island measured:
  `ANALYSIS.md`; sources and builds: `REFERENCES.md`, `AetherionHub/tools/mainisle/BUILDS.md`.
- **The generator**: `AetherionHub/tools/mainisle/` (`README.md` there; `isle.py` builds the island in about six
  minutes, `check.py` holds the rules: 42 checks, all green). Rules it keeps: no minable block as scenery (stone
  only in the Shabby Mine's ore hall), building timber never touches leaves, every lamp and every piece of
  furniture is a prop, every NPC id has a stage with the talk UI's room and twelve blocks to the next, no vanilla
  container, light or work block (one anvil at Temper's elbow, which Quests `MountChain` looks for).
- **Props**: 181 new models, cmd 8600..8780 (`AetherionItems/tools/main_props.py`); 1,363 props stand on the
  island (422 lamps, each a prop with a light block), the fullest chunk holds 20.
- **The stage** (never in this repository: it holds bought tree and ship builds): project files
  `mainisland/stage/mainisle-stage-3196b14a.tar.gz`, sha256 `3196b14a65906b33cede8fd538840bc2678475efd0fe63dd9c6b551cf7b8e025`. `graft.py` swaps the island in place (dry run by
  default, backup, rollback). Rehearsed on a made-up world (18 proofs) and on the copy of the world surveyed
  2026-12-15 (19 proofs, 0 bad): 21,456 chunks that are not ours stay the same bytes, the cut box is right block for
  block, all eight pad arcs are clear at the server's arc of 30, the rollback restores every file's hash.
- **Config**: drafts for Hub, Quests, Items, Dungeons and Tutorial in `AetherionHub/tools/mainisle/out/config/`
  (`places.py`, every spot tested on the built blocks; `places.md` is the table of all coordinates);
  `deep_patch.py` puts a patch into a live YAML leaf by leaf. The wall map and six minimap sheets are painted.
- **LIVE since 2026-12-16 16:22 CET** (round `mainisle`, main `b40c3bab`, all seven backends OK by 16:27, no rollback):
  Core `84f15eaa`, Items `a9f3a2cd`, Quests `73ff5c7c`, Hub `2efcb5d2`, Dungeons `98a01bb8`, AetherMobs `1a277898`,
  Guilds `6f33d5d3`, Mining `214fd5b5`, Foraging `5e50b5ea`; served pack `70bb5eb1` (was `8425ccbc`; 236 files new, none
  gone). 2,127 props, eight pads at arc 30, every chunk of the island loaded once for its light. Backup
  `backups/mainisle`, rollback `staging/mainisle/rollback.sh --all` (world, configs, jars, pack).
- **Wired in** (2026-12-16 evening): the Borderlands hold only where `BorderlandsGround`'s table has land
  (`MobZoneService.containsBorderlands`, `AreaService.typeAt`, the light pass), `ColosseumArena`, the altar, the wrecks,
  the King's Road memories, `BossGrounds`, the dungeon portal (the Deepgate), seats, rounds, nine errands with new texts
  (EN and `lang/de.yml`), the road arrows, the Proctor's walk round his wall (`scriptWalk` along several points), the
  minimap (the sheet he stands deepest inside; the bells as first proof blocks, or Lullvane had no map), the camps
  (`ore_ridge` gone, `timber_yard` new), the merchant's sample chest sets itself from `merchant-chest.yml`.
- **The Origin layer is off** (`origin.yml` `enabled: false`, `/origin` says so, its line left the Journal's Atlas): its
  30 classes are bound to the old map. `out/config/hub-origin.draft.yml` is the material for its rebuild.
- **The live configs** were patched by the round's `cfg.py` (51 steps on 11 plugins' files; also the pens, the birds over
  the fields, the Patch Courier, WorldGuard's lumberjack region, the world spawn, the waypoints).
- **Proved on a local copy** with a player without a client: 59 of 59 NPC stands, every errand spot, names and map at 27
  places, 52 monsters all on the land, the set-back ring, a pad ride, the arrival film to its end. **Not seen in a
  client**: the list in `docs/mainisland/OPUS.md`, section 9.
- **The polish after Robb's first walk** (2026-12-17, branch `claude/mainisle-polish`; NOT live yet): a calm spawn,
  Lullvane with 37 houses instead of 88 and one shop a trade, the harbour with 15 buildings that each have a use,
  furnished rooms (props), the people's days (`LifeDirector`, `quests-life.json`), the Shabby Mine two levels deeper
  with a crew, the summit, smooth paths, prop boats, land animals only ours, no pets in houses, the Wall Crawler's
  grip, editor NPCs talking in the talk field. 1,661 props, 223 seats. Everything in `docs/mainisland/polish/`
  (`README.md` first). Round `islepolish` (branch `claude/islepolish-deploy`, rehearsed on a fake network) puts the
  island, four config files, all 17 jars and the served pack in and deletes every editor NPC on every server.
## The Deep: the dungeons rebuilt (branch `claude/dungeons`, 2026-12-16; NOT live, never run on a server)

The dungeons were written new on this branch: the Undercroft (hub), Floor 1 (the Warden's Prison: 24 hand-built
rooms, six monster bodies, the Sentinel as a scripted boss with its arena acts), a new run engine in
AetherionDungeons (`run/*`, `hub/*`), the dungeons' own gear ladder and callings in AetherionItems
(`items/dungeon`), and the art (props `dgn_*`, bodies `mob_f1_*`, weapons `deep_*`, item pictures `item/deep/*`,
the Sentinel's bar plate), Floor 2 (the Frozen Garrison: 18 rooms and the Anchor Chamber, six monster bodies, the
Frostbound as a scripted boss with his own moves and bar plate, rung 2 weapons and the Glaive) and Floor 3 (the
Throne of Ashes: 22 rooms with the throne arena, six monster bodies, the Ashen Sovereign `dungeon_sovereign` as a
scripted boss with nine moves of his own, arenas that break into the void, his bar plate, rung 3 weapons; the
Ashen Katana stays the floor's signature). All three floors have their pools in the jar.
Everything about it is in `docs/dungeons/`: `DESIGN.md` (what and why), `CONTRACTS.md` (the seams),
`PROGRESS.md` (the log), `OPUS.md` (**the work order for merge, wipe, config, pack and the first test**),
`BODIES.md`, `BODIES_F2.md`, `BODIES_F3.md`, `SOUNDS.md`. The Deep's item model codes are 10500 to 10599. The sections on dungeons above this one
describe the old system, which this branch removes.

## The new Foraging Isle (branch `claude/forage-isle`, 2026-12-17; built in the cloud by Opus in Fable's way; wired, live round `forageisle` next)

Our own Foraging Isle for mmo-r's `world`, to replace the old bought isle in its box (x 496..1071, z -528..31). It
exists as a generator, as a stage of region files, as config drafts and as the Java that runs it (gates, lift, cast,
strand); Robb saw the pictures and said "Gern live bringen" (2026-12-17 10:33 CET). Nobody has seen it in a client. Everything is in `docs/foraging/`: `DESIGN.md` (the isle as built), `PROGRESS.md` (the log), `OPUS.md`
(**the work order for the wiring and the live round**), `HANDOFF.md` (the brief, every recommendation taken).

- **What it is.** The layout "The Old Heart": forests in rings climbing to a summit where the Old Heart stands, a
  giant tree (foot y 172, crown to y ~238) that nobody fells. The strand from the landing (Forager's Leap's target is
  unchanged): Vale → **Ranger's Gate** (Foraging 5) → Frostpine → **Let-Down Bridge** (12) → Canopy Crown → Sunscar →
  **Ember Lift** (20) → Gloamwood → Brinefall → **Root Arch** (30) → Blossom Shelf → the summit, about 1,150 blocks of
  road. 922 trees, none over 96 logs, Titans (40..96 logs) one in 6 to one in 27 by forest, every forest with at
  least 60 fellable trees within 60 blocks of its road. The cast: Miss Canopy at the landing, Pell at the Sawyers'
  Clearing, Tamsin at the woodwright's yard, Hollis Frost (the Canopy Clerk renamed) at the Frost Lodge, Juniper at
  the Ledger House, Old Hazel (new, `heart_keeper`; first called Old Wren, but the Farming Isle has one) at the summit.
- **The generator**: `AetherionForaging/tools/isle/` (`README.md` there; `isle.py` builds the isle in about 90
  seconds and imports the main island's kit; `check.py`: 57 checks, all green, among them the walk past the gates,
  the fell rules, the stages and the props).
- **Props**: 68 new models, cmd 9400..9467 (`AetherionItems/tools/forage_props.py`); 210 props on the isle (every
  lamp a prop with a light block).
- **The stage** (never in this repository: it holds the bought trees and boulders): project files
  `foraging/stage/forage-stage-e994a4ad.tar.gz`, sha256 `e994a4ad6f7149cfe4c079607e8a470fe2ae0928ed3e839a28d1a98f56cb77e9`.
  The main island's `graft.py` swaps it in (it takes `"isle": "forage"` stages). Rehearsed on a made-up world (18
  proofs) and on the copy of the world surveyed 2026-12-15 with the new main island's stage grafted first (14
  proofs, 0 bad): 24,340 chunks that are not ours stay the same bytes, the cut box is right block for block, both
  pad arcs clear at 30, the rollback restores every file's hash.
- **Config drafts** in `AetherionForaging/tools/isle/out/config/` (`places.py`, every anchor tested on the built
  blocks, "0 bad"; `places.md` is the table of all coordinates).
- **The Java (OPUS.md section 3, done 2026-12-17):** `ForageGates` (`isle-layout.gates` in config.yml: each gate's
  level, the districts it opens, the box and the turn-back spot; floors per district; a player in a district their
  level does not open is turned back after five samples, so swimming up a fall gets nobody past a gate; only a
  server whose live config.yml has `isle-layout` (mmo-r, by the round's patch) has gates, the lift and the Old Heart
  rule (mmo-t and mmo-c run the isle's code in worlds without the isle); staff in
  Creative/Spectator pass; dev menu "Open every gate"/"Shut every gate"), `EmberLift` (a display cage rides a fixed
  path, the built cage is hidden while it runs), updraft levels, no edge rescue (falls kill, vanilla), the Old Heart
  never felled (`isle-layout.no-fell`, trees up to 96 logs elsewhere), the rite on the prop table (`rituals.grove`),
  notes instead of chat. `ForageCast`: Pell, Tamsin, Juniper and **Old Hazel** with painted skins
  (`skins/cast/forage_*.png`), Miss Canopy painted too (`forage_canopy`, unless `isle-guide.skin` names one), Hollis
  Frost (Quests `canopy_clerk`, repainted). The strand on the isle: `Strands.forageIsle`, FO3 to FO7 (Windfall Axe,
  Hollis's three samples, the Felling Axe, one Elderbark Heartwood for Juniper (1,200 coins, 500 XP), Old Hazel),
  each gate a step "up the road to the gate". The lesson's end unlocks `/forage` (Hub spawn `forage_isle`). Items
  `MiniMap`: sheet `forage_top` (slot 14), a sheet with a painted tile under the player wins. Retired:
  `ForageIslePaste`, `ForageIsleLight`, the edge rescue.
- **The live round `forageisle`:** bundle on branch `claude/forageisle-deploy` (`deploy/forageisle/`, made from the
  main island's rounds): pack first, then every backend restarts with the jars of one main; on mmo-r, server stopped,
  players on the isle's columns go to the landing, the stage is grafted, the configs patched (Foraging `config.yml`
  and `forage-isle.yml`, Hub pads and `forage_isle` spawn, Quests `npcs.yml` Hollis Frost, Items `pet-habitats.yml`).
  `rollback.sh` only on Robb's word.

## Our own doors that swing (2026-12-19, cloud session, branch `claude/custom-doors`, NOT live)

Robb: "eigene Türen ... die wie normale Türen funktionieren, aber smooth sich öffnen". Four designs, each the look of
one vanilla wooden door type, so every such door on every server wears it without a block changing:
oak = cottage (boards, Z-brace, iron straps), spruce = townhouse (panels, window; the main island's doors),
dark oak = keep (iron bands, peep hatch), warped = harbour (teal Dutch door, porthole). Iron doors stay vanilla
(boss and lift mechanics use them).

- Pack: `AetherionItems/tools/door_props.py` writes the four blockstates, `models/block/door` (the lower half wears
  the whole two-block leaf, the upper half is empty) and the leaves as item models `models/item/door` (codes
  9760-9767 on turtle_scute in gui_icons.json). `build_served_pack.py` copies them. `door_preview.py` draws the
  doors from the pack without a client.
- Core: `de.aetherion.core.world.DoorSwing` (config `doors.swing`, default on). On a click or redstone toggle of
  such a door, nearby players get the lower half as `half=upper` (drawn empty, same hitbox), an item display glides
  the leaf about the hinge in 7 ticks, then the real block comes back. Nothing saved; villager/mob toggles snap.
- Main island generator: the shore tower's door is warped (harbour), the mine shed's and the border post's dark oak
  (keep), the farm's oak (cottage); the town's houses (kit.py) stay spruce (townhouse). Live as a block patch: the
  door cells from livepatch.py (two bare builds, before and after), no graft.
- Live: pack swap (build_served_pack.py) + Core jar on every server.
