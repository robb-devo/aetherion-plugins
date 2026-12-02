# LULLVANE SHADER — Iris shader pack for the Lullvane network

Version 2.0.0 · Minecraft **1.21.1** · Fabric · **Sodium 0.6.x + Iris 1.8.x** (the Lullvane modpack ships both).

A bespoke look for Lullvane, not a reskinned generic pack: every light source and every stained-glass block becomes real coloured light, Harbour / Veil / grove fog is first-class, planets hang in the night sky, and the boss worlds (Helios Requiem, World Eater) get their own skies. The server does **not** need it — players without shaders see vanilla exactly as before.

Until 1.x this pack was called *AetherionLight*. The Lullvane client mod finds both names; its Lullvane Settings switch the pack and its presets.

## New in 2.0

- **Clear, bright days**: warmer and brighter in the open by day, mornings stay bright, a clearer blue sky that pales toward the horizon. Sunsets keep their mood (darker and golden instead of lifted to noon brightness); after sunset the eye opens toward night in even steps.
- **Stronger coloured light**: lamps keep their colour instead of fading to a pale tint (*Light Colour Strength*), and their light falls off faster, so rooms get pools of light with darker corners between them. Sunlight bounces off the ground into the shade, and under the open sky by day the sun outshines lamps (as in vanilla); at dusk, at night and indoors they glow at full colour.
- **Materials from the textures**: stone, planks, logs, ores, gems, metal blocks, glazed terracotta, concrete, bricks, dirt and wool each get their own gloss and metal; bright specks in a texture shine more, ore gems glint (optional: *Glowing Ores*). Relief from the texture (*Surface Relief*) catches the light.
- **Reflections**: sun highlights with Fresnel on every glossy surface, the sky in polished stone, metal and gems, screen-space reflections on the smooth ones and on water.
- **Temporal anti-aliasing** (default; FXAA in Perf): smooth edges and foliage, quiet soft shadows, with sharpening.
- **Own sky effects**: lens flare (glare, streak and coloured ghosts toward the sun or a bright moon, hidden by blocks), shooting stars on clear nights, a rainbow after real rain while the sun is low (in front of the clouds; from the islands it reaches down over the cloud sea), a 22° halo around the moon on some clear nights and in cold biomes, a stronger night nebula, more and crisper stars. All switchable, with strength sliders.
- **Runs on Mesa and macOS drivers**: the block outline now uses Iris' core-profile path; 1.x failed to load there.
- **Sturdier on real graphics cards**: maths whose result the GLSL spec leaves to the driver is rewritten (13 reversed `smoothstep` edges, normalising a vector that can be zero, `pow` of a value that rounding can push below zero), and a NaN or infinite pixel from any pass is caught before the anti-aliasing history and the bloom could spread it.

---

## Install (players)

1. Fabric 1.21.1 with **Sodium 0.6.x** and **Iris 1.8.x** (the Lullvane modpack installs both).
2. The Lullvane modpack already ships and selects it. By hand: put `LullvaneShader_v2.0.0.zip` into `.minecraft/shaderpacks/` (launcher instance: `<instance>/shaderpacks/`). Don't unzip it.
3. In game: `O` (Iris shader menu) → **LullvaneShader** → Apply.
4. Pick a preset at the top of *Shader Pack Settings*.

Hotkeys (Iris defaults): **O** shader menu · **K** shaders on/off · **R** reload.

## Presets

| Preset | For | What it trades |
|---|---|---|
| **Lullvane_Perf** | GTX 1660 / laptops, personal + guild islands, Forage | No coloured-light grid (warm vanilla light instead), no volumetrics (cheap analytic fog keeps the district looks), 1024 shadows / 64 blocks, no SSAO, sky-only reflections, FXAA instead of TAA, no surface relief, half motes, signature grove moods |
| **Lullvane_Balanced** *(default)* | Mid-range GPUs, everyday play | Everything on at medium: 128³ light grid, 12-step volumetrics to 96 blocks, water + glass reflections and screen-space reflections on the shiniest blocks, TAA, surface relief, 2048 shadows |
| **Lullvane_Cinematic** | Trailers, screenshots | 192³ light grid, 24-step volumetrics to 160 blocks, contact-hardening shadows, screen-space reflections on polished stone, metal, ice and wet stone, subtle vignette + grain + fringe |
| **Lullvane_Boss** | Fights | Short god rays (48 blocks, 6 steps), no SSAO, bloom ×0.75, telegraph protection forced on — keeps frame time stable when an arena is full of BlockDisplays |

**Hot-switching to Boss:** Lullvane Settings → Shaders → *Boss Fight*, or `O` → Shader Pack Settings → *Preset: Lullvane - Boss Fight* → Apply (≈1–2 s recompile). Switch back the same way.

Even without switching, the pack already adapts by itself: dense districts (Capital, groves) shorten volumetrics automatically, `aether_islands` / `aether_guilds` cap fog and reflections, and boss worlds use the Boss-style short-range rays.

## How it knows where you are

| World (dimension key) | Folder | Look |
|---|---|---|
| `minecraft:overworld` (mmo-r main `world`, hub, other backends) | `world0` | **District controller**: Origin hub districts (from `origin.yml`) or Ankerhold (menu: *Hub Map*), Forage groves, Mining Eldervale + Emberseam, Fishing, Farm isle |
| `minecraft:aetherion_exile` | `world_exile` | The Veil: thick cool fog at sea that clears toward the exile shore (162, 73, 6) |
| `aether_islands`, `aether_guilds`, `aether_farm_island` | `world_isle` | Clean void, perf-first |
| `helios_requiem` | `world_helios` | Helios sky acts (dusk → starless tear → supernova noon → dawn), heat, ochre dust |
| `world_eater` | `world_void` | Black sky with real stars, violet nebula, the purple tear, star-eating when the WE weather runs |
| `aether_veins` | `world_veins` | Amethyst Mine: locked night, violet crystal haze |
| anything else (`aedun_*` dungeons, test arenas) | `world_aux` | Controlled corridor light, lantern warmth |

Frozen night clocks (the server's `setPlayerTime(t, false)` for Seraphine, Gnomon, Ashen) are detected and switch on a dramatic **Boss Night** grade automatically. Force any boss look from *Bosses & Events → Event Look*.

## Known conflicts / notes

- **Complementary Reimagined** can sit next to it in `shaderpacks/`; only one pack is active, the Lullvane Settings switch between them.
- **macOS / GPUs without compute shaders**: the pack loads, the coloured-light grid switches itself off (warm vanilla light), everything else works. (1.x did not load on macOS and Mesa at all, because of the block outline; fixed in 2.0.)
- **Distant Horizons**: not supported (not in the Aetherion stack).
- **labPBR resource packs**: set *Water & Surfaces → Resource Pack Materials = labPBR*. Default auto-materials work with vanilla and the server pack.
- The Forage grove weather is drawn by the shader with the same odds as `IsleWeatherService`; it is not synced to your personal TAB weather (the server keeps `isle-weather.visuals: false`, no packets needed).
- TAB, scoreboard, chat and all HUD are untouched. TalkUx speech bubbles (TextDisplays) are rendered unfogged, unbloomed and tone-mapped back to their vanilla colours.

## No companion resource pack needed

Emission masks, glass tints, gloss, metal and surface relief are derived in the shader from block ids + the texture's own colours, so they work with vanilla textures *and* the Lullvane server pack. A labPBR pack can be layered on later (see *Resource Pack Materials*); nothing has to ship beside the shader.

## Files

```
shaders/shaders.properties   presets, menu, program switches, the Atmosphere Controller (custom uniforms)
shaders/dimension.properties world → look folder
shaders/block|entity|item.properties   material ids (glass, emitters, foliage, displays ...)
shaders/lib/*.glsl           settings, sky, lighting, fog, motes, water, grading
shaders/program/*.glsl       the passes; world*/ files are 3-line stubs that include them
```

Edit districts in `tools/gen_atmosphere.py` (tables at the top) and rebuild with `python tools/build_pack.py` (writes `dist/LullvaneShader/` and `dist/LullvaneShader_v2.0.0.zip`). `python tools/check_glsl.py --profile Lullvane_Perf` compiles and links every program of a preset on the local OpenGL driver before an in-game test.
