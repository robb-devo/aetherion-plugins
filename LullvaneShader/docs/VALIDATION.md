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
| Undefined maths | the whole pack read for GLSL operations whose result the spec leaves to the driver (llvmpipe computes them sensibly, other drivers need not): `smoothstep` with reversed edges, `normalize` of a vector that can be zero, `pow` of a base that can dip below zero, NaN or infinity reaching the anti-aliasing history; plus Mesa's compiler warnings for all four presets (a variable read before it is written and the like) | 13 reversed `smoothstep` rewritten as `1 - smoothstep(lo, hi, x)` (the same result wherever drivers use the usual formula), GGX half vectors through `safeNormalize`, generated normals keep the flat normal without a tangent, the two `pow` bases that rounding could push below zero clamped (lightmap curve, End sky), NaN/Inf caught at the TAA input so neither the history nor the bloom can spread it; no compiler warnings in any preset |
| Frame time | logged per scene in milliseconds (software rendering: only the relation between packs and presets means anything) | four runs on different GitHub machines: Balanced takes 14–28 % longer per frame than Complementary Reimagined with a colourful preset (256 coloured-light volume, nebulae, more stars); Perf is between 11 % faster and 8 % slower than Complementary (single shots −15 % to +19 %) and needs about a quarter less time per frame than Balanced. What each Balanced effect costs, one switched off at a time (run of 8a56304b, noon overview / night room; differences under about 3 % are noise): volumetric light 13 % / 7 %, coloured light 9 % / 6 %, TAA instead of FXAA 8 % / 5 %, shadows 2048 → 1024 6 % / 3 %, clouds 5 % / 1 %, SSAO 3 % / 2 %, generated normals 3 % / 1 %, SSR 3 % / 1 % |

Not verifiable on CI: frame times on real GPUs, and how the effects look on a real display over minutes of play (TAA motion, shooting stars, the rainbow fading).
