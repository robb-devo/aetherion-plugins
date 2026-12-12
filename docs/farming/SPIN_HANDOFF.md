# Brightwater Steps: turning sails and water wheel (handoff)

Written 2026-12-12 for a small Fable thread (effort medium). Everything below was read from `main` (9f83f91); nothing
is built yet. Robb: the mill's sails and the Oven House's water wheel stand still and must turn. Pre-beta, so no
migrations. After this: a Sonnet thread deploys it.

## Goal

The two props turn all the time, smoothly, for players nearby, on every server that loads Core. No chat, no vanilla
particles, no vanilla title text, no synthesized sound. A recorded vanilla sound for a creaking wheel is allowed but
optional (skip it unless it is ten minutes of work).

## What exists (facts)

Only **two** props need to turn. Both sit in the main world of mmo-r in its `decor.json` (live since the farmisle
round, graft of PR #413). They are plain item displays of the served pack, spawned by Core, never saved.

| Prop | cmd (turtle_scute) | display x / y / z | yaw | scale | turns about | size |
| --- | --- | --- | --- | --- | --- | --- |
| `mill_sails` (four sails as one wheel) | 8484 | -283.5 / 157 / 710.5 | -180 (faces north) | 6.5 | its front axis (world z) | about 9.4 blocks radius |
| `water_wheel` (undershot, 8 paddles) | 8485 | -279.5 / 128 / 631.5 | -180 (faces north) | 3.0 | its front axis (world z) | about 4.35 blocks radius |

Marks of the isle: `mill_sails` (-284, 157, 710), `water_wheel` (-280, 128, 631). Both props are centred on the
model's middle (8, 8, 8): the centre of the display is `(x, y + lift, z)` with `lift` 0.5, which is the cell centre
of the hub and of the axle. The positions come from the generator, so I ran it in the cloud to read them:
`cd AetherionFarming/tools/isle && python3 isle.py /tmp/o && python3 export.py /tmp/o` (2 s, needs numpy and Pillow),
then `/tmp/o/stage/decor.json`. The generator is deterministic; if either position changes, read it again. Do not
hard-code the positions: key the spin on the cmd (8484, 8485) so any copy of the prop turns.

### The models need no split

`AetherionItems/tools/farm_props.py`: `mill_sails()` is the four sails plus the hub and the windshaft running back into
the cap, nothing else; the mill house, tower and cap are real blocks. `water_wheel()` is the wheel with its nave and
axle, the house wall is blocks. Every element is symmetric about the model's middle on z, the module doc says so:
"The sails and the wheel turn about the model's middle (8, 8, 8) on z: the plugin turns the display, the model stands
still." The models are written into `AetherionItems/resourcepack/assets/aetherion/models/item/world/` by
`gen_world_props.py` (codes 8484 / 8485 in `CODES`, `farm_props.py` line 27). **Do not touch the models, the pack or
the world.** This is a Core-only change.

### Where props are spawned

`AetherionCore/src/main/java/de/aetherion/core/world/WorldDecor.java` (started in `AetherionCore.java` ~line 222,
gated by config `decor.enabled`, default true). It reads `<world>/decor.json`, keeps `props` (world -> chunk key ->
list of `Prop` records) and, on chunk load (one tick later), `show()` spawns one `ItemDisplay` per prop, tagged
`ae_world_decor`, not persistent. The pose is built in `show()`:

```
Transformation(translation (0, lift, 0), leftRotation  = rotateY(-yaw),
               scale (s, s, s),          rightRotation = rotateY(PI))      // the "flip": item displays draw models half round
```

The `Prop` record carries the `ItemStack` but not the cmd as a number; add it (or read it from the item meta). The
displays are kept in `shown` (world -> chunk key -> list); `hide()` removes them on chunk unload, `stop()` and world
unload remove them all. The spinners must follow the same life: register when `show()` spawns one, drop when
`hide()` / world unload / `stop()` removes it, and skip invalid ones (`display.isValid()`).

Rotation maths: the vertex is `v' = left * scale * right * v`, so the spin goes into the **right** rotation, applied
to the model before the scale and the yaw: `right = rotationZ(theta) * rotateY(PI)` (spin about the model's own z,
then the flip). The model's middle is the display's origin, so it spins about its own hub with no translation
change. Check the direction with a small JOML unit test, not by eye: seen from the front (the prop's +z side before
the flip, i.e. the north side of both props, because yaw -180) a windmill turns clockwise; the wheel turns so its
bottom moves with the stream. The stream at the Oven House runs west to east along the race (read `town.py`
`oven_house`, the wheel hangs behind the north wall at local z -2); if the direction is ambiguous take the sails
clockwise seen from the north and the wheel the same, and say so in the PR.

## Existing animation code worth reading (do not reuse the DEV one)

- `AetherionCore/.../api/LightPillar.java` (`tick`, `shape`): the pattern to copy. A turn is resent only when due
  (`now - turnedAt >= TURN_TICKS`), with `setInterpolationDelay(0)` + `setInterpolationDuration(TURN_TICKS)`, and the
  angle is `steps * TURN` with `steps` counted **mod 12 sixths = two full turns**. Why: a quaternion for theta and
  theta + 360 degrees are `q` and `-q`, the client slerps the short way, so the steps must be small and the number
  must come round only after 720 degrees, else the part swings back. Do the same: steps of 45 degrees, angle mod 720.
- `AetherionCore/.../exile/BlockRig.java` (lines ~205-240) and `AetherionTutorial/.../isle/ClangerRig.java`
  (~440): the same delay + duration idiom for rigs, the hub dragon / ship and Kip's ore line use the same calls.
- `AetherionItems/.../farm/MillstoneWindmill.java` (DEV prop "Millstone 2.0") spins `BlockDisplay` sails by
  resending a transformation **every 2 ticks** to **every** BlockDisplay in **every** world. Do not copy it: that is
  exactly the pulse bug below, and it scans all entities. It is a DEV toy; leave it alone.

## The client rule that decides the design

From `aetherion-client-gotchas`: `setInterpolationDelay` is sent even when nothing else changed, and the 1.21.1
client then replays its last glide from the start. So never resend a pose equal to the current one, and never resend
every tick. For a smooth spin use **long glides**: one new pose per step, `interpolationDuration` = the time that
step takes, resent only when the step is over. Poses must differ from one step to the next (they do: +45 degrees).

## Approach

1. New small class `AetherionCore/.../world/PropSpin.java` (pure helpers + a table, so it can be unit-tested without
   a server): `cmd -> (degrees per second, step degrees)`:
   - 8484 mill sails: 18 deg/s (a turn in 20 s), step 45 deg, glide 50 ticks. Slow and calm, the valley is quiet.
   - 8485 water wheel: 36 deg/s (a turn in 10 s), step 45 deg, glide 25 ticks.
   Put the two numbers in Core's `config.yml` under `decor.spin` (cmd -> degrees per second) so Robb can retune them
   without a build; keep the table as the default. The step may be any value under 180 degrees, 45 is a suggestion.
   Both models are 4-fold or 8-fold symmetric but keep the true angle anyway.
2. `WorldDecor.show()`: when the cmd is in the table, add the display to a `spinners` list with its base pose
   (yaw quaternion, scale, lift) and spawn it already at the right phase. The phase is a function of the server tick
   (`angle = (now * degPerTick) mod 720`, quantised to the step), so every server and every restart shows the same
   phase and nothing needs saving.
3. One repeating task (every 5 ticks is enough, started in `start()`, cancelled in `stop()`): for each spinner whose
   `nextAt <= now`, if at least one player of that world is within about 128 blocks (take the players' positions
   once per run, compare squared distances), compute the next angle, set
   `setInterpolationDelay(0)`, `setInterpolationDuration(glideTicks)` and a new `Transformation` with
   `right = rotationZ(angle) * rotateY(PI)`, then `nextAt += glideTicks`. If nobody is near, send nothing (no packets,
   no entity work); when someone comes back, jump `nextAt` to now and use the current phase. Nothing is resent
   while a glide runs. A prop with a `turn` (rope) never spins: it is not in the table.
4. A player who starts tracking the display mid-glide just sees the pose the server holds until the next step
   (at most one step of 45 degrees), accepted.
5. No chat, no particles, no text. The viewRange of both is the default 1.5 (about 96 blocks) because the decor
   file has no `"view"` for them; the sails are 19 blocks across, so raise the spinners' view range to 2.5 in
   `show()` for table props (about 160 blocks) so the mill reads from the landing and from far down the Steps Road.
   Check that the display's culling box does not hide the big sails: do not set a display width / height.

## Files to touch

- `AetherionCore/src/main/java/de/aetherion/core/world/WorldDecor.java` (cmd on `Prop`, spinners, the task)
- `AetherionCore/src/main/java/de/aetherion/core/world/PropSpin.java` (new)
- `AetherionCore/src/main/resources/config.yml` (`decor.spin`, defaults)
- `AetherionCore/src/test/java/de/aetherion/core/world/PropSpinTest.java` (new)
- `docs/PROJECT_STATE.md` (one line: sails and wheel turn, Core-only) and the "Not done" line in
  `AetherionFarming/tools/isle/README.md` ("turning sails and wheel"), `docs/farming/DESIGN.md` line ~150.
- Nothing in AetherionItems, the pack, the world, `decor.json`, or the Farming plugin.

## Test (cloud, no server)

No Paper server runs in the cloud. Unit-test what can be: in `PropSpinTest` check that (a) the angle for tick `t`
is `(t * deg/s / 20) mod 720`, (b) consecutive steps differ and never jump back (the dot product of consecutive
quaternions is positive and the step angle is the configured one), (c) the rotation of a point on the model's top
arm moves the expected way (clockwise seen from +z of the prop), (d) the transformation's rotation of the hub point
(0, 0, 0) leaves the translation unchanged. Build: untar `/mnt/project-files/cloud-build/m2-noncentral-20261204.tgz`
into `~/.m2` (see memory note aetherion-cloud-maven-build), then
`mvn -B -nsu -q -pl AetherionCore -am -Dmaven.test.skip=false test` and a full `mvn -B -nsu -q -Dmaven.test.skip=true
package` once. CI also runs a "german" check on LangPack keys: this change adds none. Open a PR, let CI go green,
merge; the merge makes `main` the live state, then the Sonnet deploy thread builds from the clean clone.

## Deploy note for the Sonnet thread

Core jar only, on every server that loads it (all seven), the usual restart per the project rules (Robb says
restart immediately, even with players online, one short in-game notice first). No pack swap, no graft, no config
patch needed (the defaults live in the jar's config; patch, do not overwrite, if a live `decor.spin` is wanted
later). Check after the start: the log line `WorldDecor: 656 props in 'world'` (count may differ) and no
Aetherion errors; then on mmo-r go to the mill (-284 157 710) and the Oven House (-280 128 631): both turn, no
pulsing. Rollback = the previous Core jar. Robb tests it himself in-game, say "built and live, not seen".

## Rules (Robb's, repeated because they keep breaking)

No vanilla title or subtitle text, no chat lines, no vanilla particles, no synthesized sounds (a real recorded vanilla
sound is fine), no extra constraints invented, no migrations, no repeated review or test rounds on a small change:
one build, one run of the unit test, report. Say what is only built.
