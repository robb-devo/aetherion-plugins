# LULLVANE SHADER — Iris shader pack for the Aetherion network

Version 1.0.0 · Minecraft **1.21.1** · Fabric · **Sodium 0.6.x + Iris 1.8.x** (your launcher ships Sodium 0.6.13 + Iris 1.8.8 — exactly what this was built and validated against).

A bespoke look for Aetherion, not a reskinned generic pack: every light source and every stained-glass block becomes real coloured light, Harbour / Veil / grove fog is first-class, and the boss worlds (Helios Requiem, World Eater) get their own skies. The server does **not** need it — players without shaders see vanilla exactly as before.

---

## Install (players)

1. Fabric 1.21.1 with **Sodium 0.6.x** and **Iris 1.8.x** (the Aetherion launcher installs both).
2. Put `LullvaneShader_v1.0.0.zip` into `.minecraft/shaderpacks/` (launcher instance: `<instance>/shaderpacks/`). Don't unzip it.
3. In game: `O` (Iris shader menu) → **LullvaneShader** → Apply.
4. Pick a preset at the top of *Shader Pack Settings*.

Hotkeys (Iris defaults): **O** shader menu · **K** shaders on/off · **R** reload.

## Presets

| Preset | For | What it trades |
|---|---|---|
| **Lullvane_Perf** | GTX 1660 / laptops, personal + guild islands, Forage | No coloured-light grid (warm vanilla light instead), no volumetrics (cheap analytic fog keeps the district looks), 1024 shadows / 64 blocks, no SSAO, sky-only reflections, half motes, signature grove moods |
| **Lullvane_Balanced** *(default)* | Mid-range GPUs, everyday play | Everything on at medium: 128³ light grid, 12-step volumetrics to 96 blocks, water + glass reflections, 2048 shadows |
| **Lullvane_Cinematic** | Trailers, screenshots | 192³ light grid, 24-step volumetrics to 160 blocks, contact-hardening shadows, reflections on wet stone / metal / ice, subtle vignette + grain + fringe |
| **Lullvane_Boss** | Fights | Short god rays (48 blocks, 6 steps), no SSAO, bloom ×0.75, telegraph protection forced on — keeps frame time stable when an arena is full of BlockDisplays |

**Hot-switching to Boss:** `O` → Shader Pack Settings → *Preset: Aetherion · Boss Fight* → Apply (≈1–2 s recompile). Switch back the same way. Iris has no per-profile hotkey; the menu is the only switch.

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

- **Complementary Reimagined** is in the launcher manifest today — only one shader pack can be active; both can sit in `shaderpacks/`.
- **macOS / GPUs without compute shaders**: the pack loads, the coloured-light grid switches itself off (warm vanilla light), everything else works.
- **Distant Horizons**: not supported (not in the Aetherion stack).
- **labPBR resource packs**: set *Water & Surfaces → Resource Pack Materials = labPBR*. Default auto-materials work with vanilla and the server pack.
- The Forage grove weather is drawn by the shader with the same odds as `IsleWeatherService`; it is not synced to your personal TAB weather (the server keeps `isle-weather.visuals: false`, no packets needed).
- TAB, scoreboard, chat and all HUD are untouched. TalkUx speech bubbles (TextDisplays) are rendered unfogged, unbloomed and tone-mapped back to their vanilla colours.

## No companion resource pack needed

Emission masks, glass tints and material response are derived in the shader from block ids + the texture's own colours, so they work with vanilla textures *and* the Aetherion server pack. A labPBR pack can be layered on later (see *Resource Pack Materials*); nothing has to ship beside the shader.

## Files

```
shaders/shaders.properties   presets, menu, program switches, the Atmosphere Controller (custom uniforms)
shaders/dimension.properties world → look folder
shaders/block|entity|item.properties   material ids (glass, emitters, foliage, displays ...)
shaders/lib/*.glsl           settings, sky, lighting, fog, motes, water, grading
shaders/program/*.glsl       the passes; world*/ files are 3-line stubs that include them
```

Edit districts in `tools/gen_atmosphere.py` (tables at the top) and rebuild with `python tools/build_pack.py`.
