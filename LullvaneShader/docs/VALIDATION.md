# What was verified (offline, before shipping)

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
