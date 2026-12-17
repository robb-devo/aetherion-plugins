# The Deep: contracts between the generator, the plugins and the pack

What one side writes and the other reads. Change a contract here first, then on both sides.

## 1. A floor's pool: `AetherionDungeons/src/main/resources/structures/floor<N>/`

Written by `AetherionDungeons/tools/dungeon/export.py` (never by hand): one `<id>.nbt` per room, `<id>.props.json`
beside it, and `pool.yml`:

```yaml
version: 3
floor: 1
name: "The Warden's Prison"
gap: 9                                   # cells between two rooms: the corridor piece is gap x gap
seal: minecraft:deepslate_bricks         # fills a door mouth nobody uses (plane 0, 5 x 4)
door: {cmd: 9026, scale: 1.667, lift: 2.5}                        # the shut door shown in a sealed mouth's niche
gate: {cmd: 9027, scale: 1.667, lift: 2.5, rise: 3.7, ticks: 24}   # the gate of a used mouth; rises to open
par-seconds: 720
spine: [["SMALL", "MEDIUM"], ["MEDIUM", "LARGE"], ["MEDIUM", "LARGE"]]   # classes to draw from, in order
branches: 2
branch: ["SMALL"]
rooms:
  f1_cell_block:
    file: f1_cell_block.nbt
    title: "Cell Block D"                # a proper name, English in both languages
    class: MEDIUM                        # LOBBY SMALL MEDIUM LARGE HUGE WARDEN BOSS EXIT CORRIDOR
    size: 31                             # square, odd
    height: 18                           # the template's y size
    base: 2                              # rows under the floor: the floor block row is y = base
    weight: 3
    doors: ["MINZ", "MAXX", "MAXZ", "MINX"]
    loot: [15, 20]                       # the room Reliquary's cell [x, z] or [x, z, dy]
    pads: [[12, 8], [8, 9, 5]]           # monster spots [x, z] or [x, z, dy] (dy: above the floor, galleries)
    props: f1_cell_block.props.json
    marks: {secret: [[3, 1, 27]], shrine: [[15, 1, 15]]}
```

**Coordinates.** Template-local, x east, z south. "Floor level" is the top of the floor block row: a player
standing on the floor has feet at local y = 1 (world y = paste y + base + 1). `pads`, `loot` and two-number marks
are cells on that level (+ dy). Three-number marks are `[x, y, z]` with y on the same scale (1 = on the floor);
marks that need a facing are `[x, y, z, yaw]`.

**Door mouths.** 5 wide x 4 high at the middle of a side, floor level. Plane 0 (the template's outer cell row) is
the mouth, plane 1 the niche behind it. A mouth in use: both planes stay open, the `gate` prop stands in plane 1
(model centre in the middle of the mouth, feet on the floor) and barrier blocks fill plane 1 while it is shut;
opening = the display rises `rise` blocks over `ticks` ticks, the barriers go. A mouth not in use: plane 0 is
filled with `seal`, the `door` prop stands in plane 1 (no barriers needed).

**Turning.** The planner turns a room r quarter turns, north -> east (MINZ -> MAXX -> MAXZ -> MINX). A point
(x, z) of a template of size S goes to (S - z, x) per turn (cells: (S - 1 - z, x)), a yaw gains 90 per turn, block
states turn as `StructureRotation.CLOCKWISE_90` does.

**Props file.** `{"props": [{"item": "minecraft:turtle_scute", "cmd": 9000, "x": 15.5, "y": 8.2, "z": 6.5,
"yaw": 0.0, "scale": 1.6, "lift": 0.8, "view": 0.8}]}`: x, z continuous in the template, y on the floor scale
above. The plugin spawns one `ItemDisplay` per row exactly as Core's `WorldDecor` does (`ItemDisplayTransform.NONE`,
at the point, translation (0, lift, 0), left rotation = turn about y by -yaw, scale, right rotation = half turn about
y; no shadow), after turning the row with its room. `view` is the display's view range (times 64 blocks):
export.py gives every row its own since 2026-12-17 (the farthest corner of its room plus 6 blocks for a big prop or
a lamp, three quarters of that for furniture, half for small things, never under 32 blocks or over 96); a row
without one gets the plugin's 1.0 (it was 1.5 for every prop, and the game draws entities through walls). Light and collision are blocks in the
template (a `minecraft:light` block in each lamp, barriers where a prop must stop a player).

**Marks in the file.** `marks` maps each name to a LIST of entries (one mark is a list of one); an entry is a
list of numbers or `{at: [...], <more>: ...}`.

**Marks used by the run.** `spawn` (lobby: where the party arrives, `[x, y, z, yaw]`), `warden` (lobby: the Gate
Warden's stage; Warden hall: where the Warden stands), `boss` (arena: where the boss arrives), `exit` (exit room:
the foot of the stair out, a box `[x1, y1, z1, x2, y2, z2]`), `reliquary` (exit room: one spot per player, up to 5),
`secret` (a cell whose cracked wall prop hides a cache: `{at: [x, y, z], cache: [x, y, z]}`), `shrine` (the shrine's
cell), and for boss arenas the director's marks (free names: `cage`, `pillar`, `grate`, `lane`, ...), handed to
BossEngine through `DungeonAccess.arenaMarks(world)`.

**The planner** is specified by `AetherionDungeons/tools/dungeon/run.py` (`plan`): lobby -> the `spine` classes in
order -> WARDEN -> BOSS -> EXIT, then `branches` rooms of the `branch` classes on spare doors of spine rooms; fixed
`gap`; 2 cells of rock between any two templates; the exit straight across the arena. The Java planner follows the
same rules and is deterministic per seed (it need not reproduce Python's draws); a test plans 1,000 seeds per floor.
Three more rules, the same on both sides: a room with a `shrine` mark goes into a run at most once and only as a
branch; a room that names `enter: "<SIDE>"` (one of its doors, template-local) is come into by that door alone
(the arena: the party enters opposite the boss's gate, the exit hangs on the door behind the boss); a room with
fewer than two doors can only end a chain (branch, exit).

**Pasting.** Rooms are pasted fresh for every run (a boss may break its arena), a slice per tick so a pre-build
never holds the server; corridors are the pool's CORRIDOR rooms (north-south, turned once for east-west).

**An abyss.** A room's template is closed on every face except its door mouths, with one exception: where the
generator sets `room.abyss` (Floor 3's Broken Processional: the void under its causeway), the template's lowest
row is open and what is under it is the run world's own void. Nothing new in the plugin handles it: a player who
falls below `run.void-depth` (28 under the floor) is set back just inside the door they came in by (so every door
of such a room must have floor four cells in), with no fall damage; a monster that falls more than 6 under the
floor is brought back to a pad of its room fight. `check.py` lets air stand in the lowest row only inside the
abyss mask; the walk check never counts a fall of more than 3, so the void is no trap.

## 1b. The hub: `structures/hub/`

The Undercroft is made by the same generator and read by the same code: `pool.yml` (version 3) with one room of
class HUB, its template (larger than a room: pasted in slices), its props file and its marks:

| Mark | Form | What |
|---|---|---|
| `arrival` | `[x, y, z, yaw]` | where a player who came through the Deepgate stands |
| `return_box` | `[x1, y1, z1, x2, y2, z2]` | walking in here is the way back to the main island |
| `keeper`, `scribe`, `station` | `[x, y, z, yaw]` | the three NPC stages |
| `door_f1`, `door_f2`, `door_f3` | `[x, y, z, yaw]` | the middle of each floor door's mouth (floor level); its gate prop stands here, yaw = the way in |
| `records_wall` | `[x, y, z, yaw]` | the middle of the wall the records are written on, yaw = facing the reader |
| `gather` | `[x, y, z]` | the middle of the waiting place (a party is put here after a run) |

The hub's pool also names the three floor doors' gate props: `gates: {1: {cmd, scale, lift, rise, ticks}, 2: ...,
3: ...}` (the plugin stands each at its `door_f<N>` mark; they are not in the props file).

The plugin keeps the hub in its own persistent void world, pastes it once (and again when the template's hash
changes) and spawns its props on every start (displays are not saved).

**Roles.** A props row may carry `"role": "<name>"`: a prop the run moves or removes by name instead of leaving
it as scenery (`arena_gate`: the boss arena's inner portcullis; `cage_chain`; more in section 5).

## 2. Services (AetherionCore `de.aetherion.core.api`)

| Interface | Implemented by | Asked by | For |
|---|---|---|---|
| `DeepAccess` (`AetherServices.deep()`) | AetherionItems | Dungeons, BossEngine | calling and rank of a player, the Reliquary's gear rolls, Cores, Tallies and shards, the gear station, hush |
| `DungeonAccess` (extended) | AetherionDungeons | Items, BossEngine | `inRun`, `floor`, `shade`, `runParty`, `cleared`, `arenaMarks`, `safeFloor` |
| `BossSpawnAccess` (as is) | BossEngine | Dungeons | spawn a floor boss, dress a monster in its body |

"Inside a run" for the gear rule stays the world-name test (`aedun_` prefix) so Items needs no call for it.

## 3. Ids

| Thing | Id |
|---|---|
| Armour | `deep_<calling>_<slot>_<rung>`: calling `bulwark shade vanguard sanctuary spiritbind`, slot `helmet chestplate leggings boots`, rung `1 2 3` |
| Weapons | `deep_<kind>_<rung>`: kind `maul bow sword staff wand` (calling in the same order as above) |
| Signature drops | `deep_sentinel_key`, `deep_frostbound_glaive`, the existing Ashen Katana |
| Cores | `dungeon_core`, `dungeon_core_2`, `dungeon_core_3` (kept: recipes point at them) |
| Sigils | `deep_sigil_<calling>` (hotbar slot 9 during a run, never leaves it) |
| Item model codes | 10500 to 10599, the Deep's alone on every material: armour `10500 + calling x 12 + (rung - 1) x 4 + slot`, weapons `10560 + kind x 3 + (rung - 1)`, Sentinel's Key 10575, Glaive 10576, sigils 10580 to 10584, Tally 10585, shards 10586 to 10588 |
| Tallies, Core shards | counters on the player (a `PlayerDataPart` "deep" in Items), not items |
| Bosses | `dungeon_sentinel`, `dungeon_frostbound`, `dungeon_sovereign` |
| Monsters | `f<floor>_<kind>`: `f1_shackled f1_rat f1_chainlasher f1_turnkey f1_wailer f1_head_turnkey`, bodies `mob_<id>` |
| Boss bodies | `mob_f1_sentinel` (boss `dungeon_sentinel`); thrown and stretched parts `mob_shot_hook`, `mob_f1_chain`. Parts, anchors and clips: `BODIES.md` |
| Per-player run record | a `PlayerDataPart` "deep_runs" in Dungeons: floors cleared, best time and grade per floor |

## 4. Numbers

Every number a player can feel lives in one place: gear and callings in `DungeonLadder` / `Callings` (Items),
monsters, rooms, grade and loot in the Dungeons plugin's `floors.yml` and `loot.yml`, bosses in their boss file
and `BossCurve` / `BossDamage`.

## 5. Boss arenas: who does what

The run (AetherionDungeons) owns the arena's blocks, props, light blocks and barriers; it pastes the arena fresh
for every run. The boss's director (BossEngine) owns the fight and its timing and asks the run to change the arena
through `DungeonAccess.arenaAct(world, act, index)`; it reads places through `arenaMarks(world)`.

| Floor | Marks (each a list, in order) | Acts |
|---|---|---|
| 1 Counting Hall | `boss` [x,y,z,yaw], `boss_from`, `gate`, `gate_box` (six numbers: where the shut gate's barriers stand), `cage` and `cage_end` (hook under the vault / lowest chain cell, same order), `pillar` (min corner of a 2 x 2 foot), `grate` (middle of a 3 x 3 grate), `lane` (pairs: both ends of a lane), `lamp_row` (six numbers: the line of cells its light blocks lie on) | `gate_open`, `gate_shut`, `lamp_row_off`, `lamp_row_on`, `cage_drop`, `pillar_break`, `grate_open`, `grate_shut`, `bars_up`, `bars_down` (index: the line, two `lane` marks each), `roll_call` (index: the grate) |
| 2 Anchor Chamber | `boss` [x,y,z,yaw], `boss_from` (the tomb, where he stands frozen), `gate`, `gate_box`, `tomb_box` (six numbers: the tomb's ice), `seam` (six numbers each: a line of the lake's ice row, one cell wide, in the order they break), `icicle` (spots under the vault the director drops icicles from), `anchor` (the chain's foot) | `gate_open`, `gate_shut`, `tomb_break`, `floe_break` and `floe_mend` (index: the seam) |
| 3 Throne of Ashes | `boss` [x,y,z,yaw] (where he stands once he rose), `boss_from` (the seat) and `throne`, `platform` and `causeway` (six numbers: what stands to the end), `ring1` (the outer ring) and `ring2` (the inner), six boxes each (from the template's lowest layer to y 5, the causeways cut out), `lance` (eight lanes from the platform's edge, [x,y,z,yaw]), `decree` (four places on the platform), `gate`, `gate_box` (the vault's gate behind the throne) | `gate_open`, `gate_shut`, `throne_fall`, `ring` (index 1: the outer ring, 2: the inner) |

The run hangs a cage prop (`dgn_cage`) at every `cage` mark when it builds the arena; `cage_drop` lets it fall to the
floor under it (a short fall, a recorded crash, a shake), where it stays with barriers as cover. `pillar_break`
replaces the pillar's blocks above the first two with falling debris displays and leaves a stump. `lamp_row_off`
removes the row's light blocks and hides its lamp props' flame (swap to the unlit state when the pack has one, else
keep the prop); `lamp_row_on` restores them. Lamps of the arena that lie on no `lamp_row` (the end walls) stay lit
through every act, so the hall is never black. `bars_up` sets a row of `dgn_lock_bars` along a line and lifts
it out of the floor, with barrier blocks in the line's cells (never in a cell somebody stands in); `bars_down`
sends it back. `roll_call` opens a grate, puts one monster of the floor's `arena.roll-call.kind` into the drain
under it (at most `max-alive` in the arena), shuts the grate and sets whoever is still in the drain on top of it;
the called die with the boss. The director never opens a grate by itself: an open grate is a hole nobody climbs
out of. The inner gate is the prop row with `role: "arena_gate"`; the
exporter writes that role, the run moves that prop and no other for `gate_open` / `gate_shut`.

Floor 2: the Frostbound stands in the tomb as the room's own figure (the prop rows with `role: "tomb_figure"`); his
mob waits concealed at `boss_from`. `tomb_break` clears every ice and snow block in `tomb_box`, flies
`arena.tomb-debris` pieces out of it and removes the `tomb_figure` props: from then on the body is his. `floe_break`
widens its seam to `arena.floe.width` cells across, turns the lake's ice in it to water and takes whatever ice or snow
stood on it (a few slabs tip and sink); `floe_mend` turns that water to packed ice again when he is down (the scar
stays until the next paste). Props never stand on a seam (the generator's check says so). What the director makes
itself and takes away itself, never the run: his walls of packed ice after the breath (player blows break them),
the ice bridges he freezes over the channels in the last stage, and the mound of ice he leaves where he falls.

Floor 3: the Sovereign sits on the throne as his own body (his mob at `boss_from`, the clip "enthroned"); the throne
is the prop row with `role: "throne"`. `throne_fall` takes that prop away (it sinks into its own ash) and stands the
heap `arena.throne-ash-cmd` (foot `throne-ash-foot`) at its place, turn and scale. `ring` takes every block of the
ring's boxes away in waves from the walls in (a cell's width every `arena.ring.wave-ticks`); the props with the role
`ring1` / `ring2` (the kneeling court, the vigil fires, the seams, the fallen chandeliers) tip and drop with the wave
under them and are gone, and `arena.ring.debris` blocks of the floor fall as block displays. The rings' floor lies
over the void and the room is an abyss room: whoever falls, the director sets back on the nearest whole floor for a
share of the health bar (BossHits.fixed); the run's own set-back at the entry door catches what he misses. What the
director makes itself and takes away itself: the cinders of the Rain, the falling crown and the kneeling remains (in
a run they go with the run's world).
