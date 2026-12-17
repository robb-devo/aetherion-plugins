# Main island polish: the Shabby Mine and the summit (2026-12-17)

Robb's walk of the new mmo-r main island (live since 2026-12-16) on the mine and the mountain:

- "die shabby mine... is hardcore underwhealming xD da is ordentlich platz darunter. die kann gern, durchaus nh gutes
  stück tiefer gehen. auch hier, etwas mehr leben rein. nich NUR props. wir hatten ja bsp diese miner. sowas, gern in
  die art. u know."
- "top of the mountain, kann gern auch etwas nicer aussehen."

This file has what changed, how the mine's new crew is wired, and the live steps. Branch
`claude/mainisle-polish-mine`. A full build of the branch passes `check.py` with 55 checks green and 0 red. The tests
of AetherionMining (`MineCrewTest`, 5) and AetherionQuests are green. **Nobody has seen any of this in game yet.**
The pictures are in the project files, `mainisland/polish/mine/`.

## What to deploy

| What | Changes | Where |
|---|---|---|
| The island (`mine.py`, `wilds.py`, `props.py`) | the mine's two new levels, the summit | mmo-r `world`, with the next live round of the island |
| The served pack | 10 models on `turtle_scute`, cmd 8900..8909 (`AetherionItems/tools/mine_props.py`), 5 textures | the proxy's served zip |
| AetherionMining | the Shabby Mine's crew (`MineCrew`), a new dev command | where it loads: mmo-t, mmo-r, mmo-c, mmo-m |
| AetherionQuests | the Surveyor's tip and the strand name Miner's Leap; the tip and a backup unlock are notes now | all six MMO backends |
| AetherionItems | the Ore Troll's blueprint note names Miner's Leap | all six MMO backends |
| Config | `mine-scenes.crew.*` and `mine-scenes.crew-run.*`; the `shabby_mine` area zone | mmo-r only, patched |

The live steps are in section 5.

---

## 1. The Shabby Mine goes down three levels

The yard is at y 80, as before. The ore hall is now **level I** (floor y 76, unchanged). Under it:

| Level | Floor (feet one up) | What is there |
|---|---|---|
| I, the ore hall | 76 | the hall, Treve at its east wall; the shaft now goes on down through its floor (a fenced ring, a plank plat, the ladderway's top); the mouth of the incline to level II on the south wall, where the old working stage stood |
| II | 58 | the shaft station with the cage; a haulage drift west with its track to the west face; a crosscut north to the north face; the crib (the rest chamber); the east gallery with a balcony over the stope; the incline to level III |
| III | 40 | the station; a drift east to the great stope; the flooded sump south of the station; a drift west that caved in |
| the shaft's sump | 33 | black water from y 34 up to level III's floor, under the cage's road |

From the yard to level III's floor it is 40 blocks. The shaft runs 66 blocks from the headframe to its sump.

**The ways down.** Players walk:

- **Incline A** leaves the hall's south wall. A flight runs south, then from a landing (y 66) a second flight turns
  back north down to level II.
- **Incline B** leaves level II's station at its north end. A flight runs north, then from a landing (y 48) a second
  flight turns back south down to level III.
- **The ladderway** beside the shaft (x 95, z 122) climbs from level III to the hall, with a landing at each level.
  The fence round the shaft leaves the way onto the ladder open.

Both inclines are timbered every third step, with a lamp under every other set.

The cage hangs in the shaft at level II on the chain from the headframe's sheave. **It carries ore, not people**: it
is a prop, a tub of ore in an iron cage. The crew says so too.

**Reading the levels.** Each station has a board naming its level, hung under a beam. Each incline has a way board
over its mouth, lettered differently on its two faces:

- the face you meet going down names the level the incline leads to;
- the face you meet coming up names the level you arrive on.

So the hall's way board reads LEVEL II from the hall and LEVEL I from the incline. Level II's reads LEVEL III from
the station and LEVEL II from below. (In our renderer the back face's lettering shows mirrored. In the game both faces
read right, as on the island's other name boards.)

**The pieces:**

- **The crib.** A table set for the change of the shift, two benches, a cask of water, the crew's coats on their
  pegs, a lamp over the table.
- **The great stope.** The richest rock in the mine, worked upward in benches:
  - stulls across it at three heights, with lamps under them;
  - a staging on cribbed posts, with its ladder;
  - muck on the floor, ore heaps, the rock drill at the south face, a cart at the end of the track.
- **The flooded sump.** A basin of its own, six deep over mud, with a timber kerb, the pump that keeps it down, a
  bucket and lamps.
- **The cave-in.** The roof came down out of a hollow over the drift:
  - the rubble climbs westward to the hollow, with broken sets lying across it;
  - in front, a barricade with a DANGER / KEEP OUT board;
  - a helmet nobody came back for.
- **The track.** On level II the track runs from the west face to the cage, with rail buffers at both ends. No cart
  stands on it: Senara's cart runs it (section 2).

**Ore.** 2,150 ore blocks in the mine, all of them inside the mine's zone. The live mine has 1,100.

- **The hall:** 1,071. The live hall has 1,100, but some of those line the shaft high over the dome, out of reach.
  The veins now stay in the hall.
- **Below it:** 1,079 new:
  - the west face: coal 25, iron 18;
  - the north face: iron 23, copper 23;
  - the stope: 990, where the rock turns deep: 436 of them are the deepslate kinds.
- **In all:** coal 889, iron 704, copper 557.

It is still a starter mine: coal, iron and copper only, no gold, diamond or netherite. As in the hall, the mined
blocks grow back (AetherionMining).

**Rock.** The minable rock (stone, and deepslate at the stope) is only:

- the hall's skin;
- the three faces.

Everything else is andesite, tuff, cobblestone and cobbled deepslate, with the timber: drift linings, stations,
shaft, inclines, the cave-in's rubble. Below the hall, every minable block that faces the mine's air (2,384) lies at
one of the three faces. check.py found no minable block outside the mine.

**Lamps and props.**

- **Lamps.** 46 lamps in the mine, each a prop with its light block. The mine before had 10.
- **Props.** Under the yard (x 40..135, y 20..79, z 95..150): 92 props, the live island has 17. Besides the lamps:
  - ore heaps 7, benches 4, level and way boards 4, barrows 3, timber stacks 3, rail buffers 3;
  - pick racks 3, station bells 2, buckets 2, carts with their loads 2;
  - the cage, the ore bin, the crib table, the cask, the coats, the barricade with its board, the helmet, the coal
    heap, the rock drill, the pump.
- **New models.** Ten new ones in `mine_props.py`, codes 8900..8909:
  - `mine_cage`, `mine_way_2`, `mine_level_2`, `mine_level_3`, `mine_board_danger`;
  - `mine_pump`, `mine_coats`, `mine_crib`, `summit_pennant`, `mine_way_3`.
- **The busiest chunk** of the island still holds 36 props (the limit is 48).

**The zone.** The `shabby_mine` area zone wakes `ShabbyMineGuard`, the Ore Trolls and the Surveyor's tip.

- **New:** a ball at 86.5 60 121.5, radius 37, which holds every level and all 2,150 ore blocks.
- **Was:** 82.5 80 116.5, radius 26.

`places.py` checks that no Borderlands ground lies inside it and that all the ore does.

**The Surveyor's tip.** It sent players "deeper in the Shabby Mine". He stands at Miner's Leap, and in a mine with
three levels players would look for him on the third. All five places now name Miner's Leap:

- `SurveyorMineHintListener`;
- `Strands` (the m1t page line, the goal);
- `de.yml` (m1a_page, m1t_page, the talk goal);
- `OreTrollListener` (the blueprint note).

The tip and the listener's backup Workbench unlock were action-bar lines, over the hotbar. They are notes under the
compass now (`QuestNote`), by the standing rule from the server side of this polish.

No other quest spot moved: the Foreman, the Broker, the Assayer and the M1 marks stay in the yard and the hall.

**check.py:**

- The minable-rock rule (`in_mine`) covers the deep levels: the mine's box, plus the zone's ball below the hall.
- The new `check_crew` tests each crew spot:
  - a floor under it, with feet and head free;
  - something to work at in front (not for the hauler);
  - 12 blocks from every talking NPC;
  - the hauler's run is open floor all the way.

## 2. The crew: "nich NUR props"

The Mining Isle's tunnelling crew is `AetherionMining`'s `MineCrew`: Bors, Edda and Jory at the faces, Pip, Marta,
Hanne and Hale up top. The Shabby Mine's crew is five more members of the same class, in the same world. There is no
second system.

| Id | Name | Spot (feet, yaw) | Work |
|---|---|---|---|
| `treve` | Treve | level I, the hall's east wall: 99.5 77 113.5, -90 | HEAVY: slow, heavy strikes, now and then a lump breaks out |
| `senara` | Senara | level II, the west face: 59.5 59 122.5, -90 | CART: loads three lumps at the face, pushes the cart along the track to the cage (87.5 59 122.5), tips it there, pulls it back |
| `kitto` | Kitto | level II, the north face: 71.5 59 104.5, 180 | CLUMSY: the apprentice, quick strikes, misses now and then ("The pick's fault.") |
| `jago` | Jago | level III, the stope's south face: 110.5 41 134.5, 0 | DRILL: two runs of the rock drill, chips flying, a rumble in the rock |
| `bryn` | Bryn | level III, the stope's floor: 106.5 41 116.5, 180 | SHOVEL: heap to cart (the cart at 104.5 41 117.5), a lean on the shovel after eight |

**How they work.**

- **Bodies.** FancyNpcs bodies, like the isle's crew. Their painted skins are in the jar
  (`skins/cast/mine_<id>.png`, painted by `docs/npc/skins/paint_skins.py`) and are signed at first use by Core's
  `CastSkins`.
- **Only when watched.** They work only while a player is within 40 blocks; otherwise they stand.
- **Senara's cart.** Two item displays, the cart and its load: the same models as Kip's ore line (cmd 8412 and 8413).
  Tagged `ae_mine_crew`, not persistent, swept at start.
- **Sounds.** Our own, through `Vfx.own`: `mine.strike_good`, `mine.strike_miss`, `mine.ore_break`,
  `mine.drill_loop`, `mine.cave_rumble`. Chips and dust come from Core's `Vfx.puff`, which draws our own shapes, never
  a vanilla particle.
- **Talk.** Walk up to 5 blocks: a greeting (one of three, at most one every 4 minutes). Right-click: a word (one of
  four, each a tip that is true in this mine). The lines go in the talk field through the crew's `SceneBody`, as on the
  isle. English, German by `AetherServices.german`.
- **Cost.** 5 bodies and 2 displays. They are idle with nobody near.

**Wiring.**

1. `mine.py` sets a `crew` note per member: spot, facing, style, and the run or the cart.
2. `places.py` writes them into `out/config/mining-config.patch.yml`:

   ```yaml
   mine-scenes:
     crew:
       bryn: 106.5 41 116.5 180      # "x y z yaw", feet on the floor
       jago: 110.5 41 134.5 0
       kitto: 71.5 59 104.5 180
       senara: 59.5 59 122.5 -90
       treve: 99.5 77 113.5 -90
     crew-run:
       bryn: 104.5 41 117.5          # the cart he fills
       senara: 87.5 59 122.5         # the far end of her run
   ```

3. **The jar has no default spot for the five.** A world without the deep levels gets nobody: no one stands in rock.
   A spot whose floor is not solid, or whose feet or head are not free, stays empty, with one warning in the log
   (`Mine crew: <name>'s spot ...`).
4. In game:
   - `/mineisle dev scene:<id>:here` sets a member's spot where you stand, facing your way;
   - `/mineisle dev scene:<id>:run` sets Senara's far end or Bryn's cart (new);
   - `scene:status` and `scene:reload` work as before.

Changed files:

- `MineCrew.java`: the five, the CART, DRILL and SHOVEL work.
- `MineScenes.java`: the sweep knows the cart's tag; the dev command.
- `KipLine.java`: the cart models' visibility, shared.
- `AetherionMining/pom.xml`: JUnit 5, test scope.
- `MineCrewTest`, 5 tests:
  - every id unique;
  - every line in English and German;
  - every skin in the jar;
  - the five use only our sounds and have no jar default;
  - every sound they play is in the pack.

## 3. The summit of Mount Skyreach

The High Bell's plinth stays at y 204. On it, over the real bell block (kept at its place), an **open belfry**:

- four columns at its corners: a polished foot, a masonry shaft, a carved capital, a dark-oak block under the beam;
- a dark-oak ring beam with knee braces, a headstock, the bell on its chain;
- a steep pyramid roof with caps and a finial, to y 222.

**The plinth's wall** is open three wide at the north, where the causeway arrives at the gate, and at the south. Posts
stand at its corners and either side of both openings.

**The viewing terrace.** Two steps down through the south opening lies the terrace at y 202, with a rounded front. It
stands on a **spur of natural rock** that grows out of the mountain under it: andesite and tuff in strata, capped with
snow, not masonry. On it:

- one kerb course and a flagstone floor;
- a low stone-brick wall on the rim, with posts at the turns;
- a **stone bench** facing south over the island;
- a **cairn** on the west side;
- **two torn pennants** on the posts at its front.

Two more stand on the posts beside the north gate, where the causeway arrives. Each pennant is a tall ash pole with a
limed streamer and a faded madder band, flogged to rags, streaming with the island's wind (`summit_pennant`).

**Snow.** Snow layers lie on the rock round the summit, on 161 cells within 18 blocks. The mountain's snow surface is
kept.

**Kept and new.**

- **Kept:** the bell block and the marks `summit`, `vista_summit`, `bell_summit`, `summit_glide` and `spawn_summit`.
  `places.py` makes the High Bell's landmark, vista and bell (`high_bell`), the camp `summit` and the Summit Glide
  from them. The causeway's arrival, the gate in the plinth's north wall, is kept too.
- **New marks:** `summit_ledge` (the terrace's middle, facing south) and `summit_cairn`. No plugin uses them yet.
- **The habitat.** The summit's snow habitat (`items-pet-habitats.yml`, `skyreach_summit`) moved with the new
  ground: y 201 to 202.

**The paths.** The spur stays off every path cell and the cells beside them, so the summit path keeps its walls and
steps. pathscan found 0 faults.

Summit props: 8, the live island has 3: the 4 pennants and the bench are new.

## 4. Decisions made here (Robb may overrule)

**The mine:**

- **Depth.** Levels at y 58 and y 40, 18 apart, and a sump at 33. That is deep enough to feel the descent, and leaves
  the hill's rock and the island's underside alone.
- **The cage carries ore, not people.** Players walk the inclines and the ladders. A ride would be the Mining Isle's
  lift, a second system.
- **The zone is a ball, not a disk** (86.5 60 121.5, r 37): every level, and no Borderlands ground.
- **Ore.** Coal, iron and copper only, with the deepslate kinds at the stope ("the rock turns dark"). No gold.
- **The way boards** read differently on their two faces, so the way down and the way out both read.
- **The Surveyor's tip** names Miner's Leap, where he stands, and is a note now.

**The crew:**

- **Five crew** (Treve, Senara, Kitto, Jago, Bryn), as crew spots, not quest NPCs. They are not in `quests-npcs`.
- **No jar defaults.** Their spots come only from the config patch, so a server without the deep levels shows nobody.
- **No rolling sound for the cart.** We have no sound of our own for it, and a vanilla minecart's would break the
  rule.

**The summit:**

- **An open belfry**, not a closed tower, so the bell is seen from the causeway.
- **The terrace** lies two steps under the plinth, on rock, not on a masonry batter.
- **The pennants** stand on posts, without the chains of the town's pennants.

**The models:**

- The cage's gate takes the anvil's dark iron.
- The LEVEL I board became the hall's way board, so every model of the family is placed.

## 5. Live steps

Merge first, then build from the clean clone of `main`, as CLAUDE.md says.

1. **Config drafts.** This branch's `AetherionHub/tools/mainisle/out/config/` carries only this work's lines:
   - `mining-config.patch.yml`, new;
   - the `shabby_mine` zone in `items-areas.yml`;
   - the summit habitat's y;
   - the mine rows and the crew table in `places.md`.

   Other rows there are stale against the merged base: regenerate it with `python3 places.py <full out dir>` from a
   build of the merged branch.
2. **Jars.** AetherionMining, AetherionQuests and AetherionItems. Replace them where each loads, one jar per plugin
   per server, and restart each server once.
3. **Pack.** Build the served pack with `AetherionItems/tools/build_served_pack.py` from the live zip and replace the
   served zip. That brings in the 10 models and 5 textures (`mine_level_1..3`, `mine_danger`, `summit_cloth`).
4. **Island.** The mine's and the summit's blocks and props go live with the next round of the island:
   - `export.py` stage, rehearse, graft into mmo-r's `world`;
   - `decor.json` swapped, as in README "From the built island to the live world".
5. **Crew** (mmo-r only, after step 4).
   - Patch the AetherionMining config:
     `python3 deep_patch.py plugins/AetherionMining/config.yml out/config/mining-config.patch.yml`
     (`--dry` first). Only the `crew.<five>` and `crew-run.<two>` keys are added; the isle's crew stays.
   - Then `/mineisle dev scene:reload`, or the restart.
   - `scene:status` should list the five. The boot log should have no `Mine crew: ... spot` warning.
   - Put these keys on no other server: no other world has this mine.
6. **Zone** (mmo-r). **Patch** `plugins/AetherionItems/areas.yml`. Add the one zone, or change its numbers if it is
   there:

   ```yaml
   zones:
     620db057-2aaa-5a72-bdfc-2a25f43bc7e8:
       type: shabby_mine
       world: world
       x: 86.5
       y: 60.0
       z: 121.5
       radius: 37
   ```

   The draft's header says the live file has no `shabby_mine` zone yet. If so, this wakes the mine's guard, the
   trolls and the Surveyor's tip on the new island for the first time. Optional: the summit habitat's y (201 to 202)
   in `pet-habitats.yml`.
7. **PROJECT_STATE.md.** Update it once this is live.

## 6. Look at after deploy

**The mine:**

- Walk down incline A and incline B: the lamps, the boards (both faces), the ladderway's landings.
- The cage at level II.
- The crib, the stope seen from level II's balcony, the sump's water held, the cave-in.
- The guard and the trolls on levels II and III: the ball reaches from y 23 to y 97.

**The crew:**

- Each stands where the table says, in skin.
- Treve, Kitto and Jago strike, with chips and our sounds.
- Senara's cart rolls to the cage, tips, and comes back on the rail.
- Bryn's shovel fills his cart.
- A greeting at 5 blocks, a word on a right-click, in the talk field.
- Away from the mine, nothing runs.

**The summit:**

- The belfry against the sky from the causeway.
- The terrace's wall and posts, the bench, the cairn.
- Which way the pennants stream, against the clouds.
- The snow layers.
- The glide still starts from the plinth.

## 7. Files

**The island** (`AetherionHub/tools/mainisle/`):

- `mine.py`: the deep levels, the crew notes, the zone mark.
- `wilds.py`: the summit.
- `props.py`: the cage, level boards, way boards, pump and pennants; the `crew` marker.
- `check.py`: `in_mine`, `check_crew`.
- `places.py`: the zone from the mark, `mining-config.patch.yml`.
- `out/config/`: `mining-config.patch.yml`, `items-areas.yml`, `items-pet-habitats.yml`, `places.md`.

**The models:**

- `AetherionItems/tools/mine_props.py` (new) and its wiring in `gen_world_props.py`.
- `world_props.json` and `gui_icons.json`.
- The 10 models and 5 textures under `AetherionItems/resourcepack/assets/aetherion/`.

**Java:**

- `AetherionMining/.../isle/MineCrew.java`, `MineScenes.java`, `KipLine.java`; `pom.xml`;
  `src/test/.../MineCrewTest.java`; `src/main/resources/skins/cast/mine_*.png` (5).
- `AetherionQuests/.../listener/SurveyorMineHintListener.java`, `Strands.java`; `src/main/resources/lang/de.yml`.
- `AetherionItems/.../mining/OreTrollListener.java`.

**Docs:**

- `docs/npc/skins/paint_skins.py` (the five skins).
- `docs/mainisland/DESIGN.md`: the Southridge and Mount Skyreach rows.
- This file.
