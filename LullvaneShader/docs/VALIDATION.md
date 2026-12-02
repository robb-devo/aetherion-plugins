# What was verified

## 1.0 (offline, before shipping)

No live server or game client was touched. The pack was checked against the exact stack in your launcher manifest (MC 1.21.1, Fabric, Sodium 0.6.13, Iris 1.8.8):

| Check | How | Result |
|---|---|---|
| Iris feature use | read Iris `1.21.1` branch source (dimension.properties, custom images, compute, `voxelizeLightBlocks`, `separateEntityDraws`, `particles.ordering`, program switches, option parser) | all directives match what 1.8.x parses |
| GLSL compile + link | every program of all 9 world folders, preprocessed like Iris (options, includes, env defines), compiled and linked on a real OpenGL 4.5 compatibility driver (Mesa llvmpipe) | **2394 unique programs, 0 errors** across Perf / Balanced / Cinematic / Boss + 4 extra option sets (coloured light off, labPBR + SSR high + forced looks, Ankerhold + ACES, everything off) |
| Uniform names | every active uniform cross-checked against what Iris registers | 0 unknown |
| Atmosphere controller | all custom uniforms resolved **and evaluated with Iris' own expression engine** (stareval + IrisFunctions compiled from the Iris source) at test positions: Harbour dawn/noon, Capital dusk, Glowcap night, Borderlands, Gloamwood, Blossom, Frostpine, Emberseam, Fishing, outside the map, exile, look code | 180/180 resolve; values blend as designed (e.g. Harbour fog ×3.6 at dawn, Glowcap night glow 2.3, Emberseam heat 0.8, look code 900008 → Helios) |
| shaders.properties | preprocessed per preset; program switches point at real programs, every option is on a menu screen, sliders are numeric | 0 problems |
| Whole pipeline | an emulation of the Iris frame (shadow + voxelisation, light flood compute, gbuffers, deferred, translucents, composites with scale / mipmaps / buffer flips, final) rendered your real schematics: Ankerhold v2, Mining Eldervale, Fishing Eldervale | see `previews/` |

Not verifiable offline: entity / BlockDisplay / particle rendering (the preview renders terrain only), exact frame times on your GPUs, and the real dimension keys sent by your Paper backends (`minecraft:<worldname>` is Paper's default; if a world shows the wrong look, its key just needs adding to `dimension.properties`).

## 2.0

| Check | How | Result |
|---|---|---|
| GLSL compile + link | `tools/check_glsl.py` for every preset (Perf, Balanced, Cinematic, Boss) and extra option sets (debug views, effects off, SSR / AA variants) on Mesa llvmpipe 4.5 compatibility, after every change | 315 programs per preset, 0 errors |
| The real game | GitHub runs Minecraft 1.21.1 with the whole Lullvane modpack (Sodium, Iris) under a virtual display on Mesa llvmpipe; the client mod's test helper (`-Dlullvane.scenes=true`, commit tag `[scenes]`) builds a test site in a fresh world (pool, glass, a dark room with coloured lights, a row of materials, a tree) and takes the same shots with this pack and with Complementary Reimagined (noon, morning, sunset, night sky, night room, rain, rainbow), plus debug views (sun and shadow, the light volume) and the Perf profile | shots compared side by side; Iris log checked for shader errors |
| Found that way | Iris compiles line programs (block outline) through its core-profile path without changing the `#version` line, so `#version 330 compatibility` failed on Mesa and macOS and Iris turned the whole pack off | fixed: `gbuffers_line` is a core-profile program with manual line widening |
| Frame time | logged per scene in milliseconds (software rendering: only the relation between packs and presets means anything) | see the run's `latest.log` |

Not verifiable on CI: frame times on real GPUs, and how the effects look on a real display over minutes of play (TAA motion, shooting stars, the rainbow fading).
