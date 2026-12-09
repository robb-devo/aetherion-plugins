# Sky-isle hub (2026-11-26)

The hub world since 2026-11-26: a floating cherry-blossom island in a void world, star gates (end gateway
surfaces) instead of NPCs, a Pit arena island to the east, islets, clouds and a giant rubber duck.

- `gen_skyisle.py <outdir>` builds everything into `skyisle.nbt` (vanilla structure template), `skyisle.npz`
  (for the preview) and `skyisle.json` (corner + the coordinates AetherionPit needs).
- `render.py` renders a textured preview from the npz (vanilla textures from a 1.21.1 client jar).
- `patch_hub.py <hub dir> <skyisle.json>` patches only the named keys: AetherionPit (spawn, safe zone, boards,
  `npcs-enabled`, `portals`, `void-catch`, `duck`), AetherionHub (join/respawn at selected spawn off, island pads
  off), WorldGuard `hub`/`hub_safe` boxes, FancyNpcs `npcs: {}`.

Building the world: a Paper 1.21.1 server with the hub's void generator settings, structure copied to
`world/generated/minecraft/structures/`, `forceload add -103 -90 180 91`, `place template minecraft:skyisle -103 -7 -90`,
gamerules (no daylight cycle, time 11500, randomTickSpeed 0, no mob spawning, no fire tick), a few minutes for the
waterfalls and lava falls, then stop and pack the world folder.

## Round 2 (same night, after Robb's feedback)

Smaller island around three free-to-use builds by SkyblockSquad from Planet Minecraft ("free to use anywhere"):
Elven Shrine, Elven Tower, Elven House (downloaded from the authors' Google Drive mirrors linked on the PMC pages).
Only two portals (Aetherion at the end of the shrine bridge, The Pit at the east edge, both normal size).
Discord = the bell, Modpack = the spell book at the tower, Pit-Shop = barrels etc. in the elven house.
Floating displays (crystals, sword, book, lanterns) are animated by AetherionPit (`floaters`).

- `gen_hub2.py <outdir> <dir with shrine.bin tower.bin house.bin>` builds `hub_base`, one template per build
  (kept at the schematic's DataVersion so vanilla upgrades states and block entities), `hub_overlay`, and
  `hub2.json` with the `place template` commands (tower `counterclockwise_90`, house `180`).
- `patch_hub2.py <hub dir> <hub2.json>` patches AetherionPit (spawn, safe zone, boards, portals, props, duck,
  floaters) and the WorldGuard `hub_safe` box.

## Round 3: the polish pass (2026-11-26 afternoon)

Same island and builds, everything around them redone after a real in-game walkthrough (local hub clone + client).
Builds: "Elven Shrine", "Elven Tower" and "Elven House" by SkyblockSquad (Planet Minecraft, "free to use anywhere").

- `gen_hub3.py <outdir> <dir with the three .bin schematics>` (writes `hub3.json`): plaza with benches, bell arch
  (Discord), moon gate for Aetherion on the shrine bridge, pointed Pit gate with soul-fire braziers, shop counter,
  the Sky Path jump and run around the tower, seven duckling spots, the Pit arena with its entrance tunnel, light
  blocks for every lamp. Trees are vanilla features: the builder runs the `features` commands after the templates.
- `patch_hub3.py <hub dir> <hub3.json>`: AetherionPit keys (spawn, safe zone, boards, portals, props, duck, floaters,
  decor, parkour, ducklings) and the WorldGuard `hub_safe` box.
- Props in the served pack: `AetherionItems/tools/gen_hub_props.py` (scroll parts, lamp post, signpost, duckling,
  crystal) on `minecraft:disc_fragment_5` CustomModelData 8101-8109, mirrored in `HubModels`.
- AetherionPit: `HubScrolls` (unrolling scrolls instead of text boxes), `HubDecor` (lamps, signpost, rowing boat),
  `HubParkour` (Sky Path: timer, checkpoints, best times in parkour.yml), `HubSecrets` (ducklings, ducklings.yml),
  books for the bell and the spell book, `/pit hubtest <player> <discord|modpack>` for console tests.

## Round 5: the last ten percent (2026-11-28)

The live world is edited, not rebuilt (its trees are vanilla features and would come out different).

- `gen_hub5.py <live world region dir> <outdir> <dir with tower.bin>` reads the live world (`anvil.py`), changes it
  in the generator volume and writes only the difference: `hub5_delta.nbt` (a sparse structure template) and
  `hub5.json` (the place command and every coordinate AetherionPit needs). Sky Brawl's island and storm gate go,
  the old Sky Path around the tower goes. New: the Sky Path in the east (blossom arch, stones, wind pulpit, rest
  rock, star stones, four clouds, landing deck, bell beam on the north-east islet) and places on the lawns (sunset
  balcony, rune circle, round garden, lantern grove, dry garden with bamboo, the big cherry with blankets, meadow
  patches), paths between them, bench spots.
- `skypath.py` is the course's physics: how far a sprint jump carries (every hop is checked) and the plugin's
  throw (wind, clouds) as a client flies it. `gen_hub5.py` refuses to write a world in which a hop is too hard, a
  throw misses its landing square (every start on the cloud, standing or in a jump, hands off or steering any way,
  slow connection, hanging server) or the cloud that takes players home would fly through a block.
- `patch_hub5.py <hub dir> <hub5.json>` (needs `patch_hub.py` and `patch_hub3.py` beside it, and PyYAML):
  AetherionPit config (Sky Brawl's keys go; scrolls, plaques, benches, stall, butterflies, fireflies, runes,
  guide-path, events and beta-notice are new; portals, props, duck, decor, floaters, parkour and ducklings are
  rewritten), DeluxeHub (no test announcements, no join firework, no level-up sound), spigot.yml (display tracking
  range 160, so the sky ship and the dragon are seen from the whole island).
- Applying it: copy the live world, put `hub5_delta.nbt` into `world/generated/minecraft/structures/`, start a
  server on the copy, run the `forceload` and `place` commands from `hub5.json`, then `forceload remove all`,
  `kill @e[type=item]`, `save-all flush`, stop.
- Pack: `AetherionItems/tools/gen_hub_props.py` (bench, scroll stand, plaque, lanterns, bell, telescope, sky ship,
  dragon, cloud: CMD 8119-8135), `gen_vfx_art.py` (glyphs E512-E519), `gen_hub_sounds.py` (quack, bell, chime, horn:
  synthesized, served from `assets/aetherion/sounds/hub`). The game refuses a model with a coordinate outside
  -16..32 and draws the black and pink cube instead; `gen_hub_props.py` checks that now.

## Round 6: the hub polish (2026-12-01)

No block changes. The dragon and the sky ship move on beats with the client gliding between them (fewer packets,
no stutter), the dragon greets a newcomer by flying through the big arch, along the shrine bridge and into the moon
gate, newcomers follow arrows on the ground and a bar at the top to the moon gate (`HubWay`), and the welcome waits
for the resource pack and the language (`HubArrival`, with the proxy's `aetherion:pack` words). The hub has its own
music: Robb's track "Hall of Realms", played by the game itself as the music of the hub's biomes.

- `scan_axis.py <region dir | world dir | server dir>` prints, as plain text, the highest block of every column and
  the room between y 64 and 96 over the plaza, the bridge and the moon gate. The live hub's scan of 2026-12-01 is
  `scan_hub_2026-12-01.txt`.
- `flightplan.py <scan.txt> [--picture out.png]` flies the greeting way at a desk: through the arch, along the bridge,
  into the gate, and away from the sky ship's lap. Its way, sway and sizes mirror `HubEvents.Dragon`; change them
  together.
- `patch_hub_config.py <hub plugins folder> --check | --apply`: the hub's TAB sorted like the game servers
  (`PLACEHOLDER_A_TO_Z:%aetherion_tab_sort%` instead of `GROUPS:admin,default`) and the badges in the tab list and
  over the heads (`%aetherion_tab_prefix%` for `_DEFAULT_`, `default` and `admin`, as on mmo-r); Core's
  `network.language-picker: false`, so that Core no longer opens the language menu by itself 50 ticks after the join
  and `HubArrival` asks once the pack is in. Single-line edits, keeps owner and mode, a second run changes nothing.
- `hub_music_datapack.py <vanilla 1.21.1 jar> <out.zip>` builds `aetherion_hub_music.zip` for
  `<hub>/<level-name>/datapacks/`: every overworld biome exactly as vanilla, only `effects.music` set to
  `aetherion:hub.music` (5 to 15 s between two plays, replaces any other music). The game then plays the track like
  its own music: on the Music slider, no vanilla track on top, nothing for the plugin to time. `--check <zip>` checks
  a built one. The sound itself is in the served pack (`AetherionItems/tools/gen_hub_sounds.py music`); a client
  without the pack stays silent. Newer clients get the biomes through ViaVersion, which moves the music into their
  format. Undo: remove the zip, restart the hub.
