# AETHERION LOOK — art bible for the shader pack

**One sentence:** daylight stays natural and readable; at night, underground and in boss worlds, light becomes the identity — glass, froglights, lanterns and display props *are* light, and fog carries it.

## Light rules

1. **Everything that glows lights the world in its own colour.** A camera-centred voxel grid (128×64×128 in Balanced) stores every block's id and average colour. Each frame light floods through it: air passes it, stained glass filters it to the glass colour, leaves dim it, opaque blocks bounce a little of their own colour back. Vanilla's light level still decides *how much* light reaches a surface (exact occlusion, no leaks); the grid decides *what colour* it is, and adds light vanilla doesn't know about (Brightness-15 display props, held items, glowing glass).
2. **Glass is light.** Stained glass glows faintly on its own (more at night and in glowcap / void / boss contexts) and strongly when a light sits behind it. Sunlight through stained glass casts coloured shadows and coloured god rays. Tinted glass is void glass: dark, with a faint violet edge.
3. **Display props are practical lights.** BlockDisplays / ItemDisplays with Brightness 15/15 glow by saturation × brightness: froglight rigs, Helios meteors and Gnomon parts read as lamps; white chalk tells stay crisp instead of blooming (telegraph protection).
4. **LIGHT blocks stay soft.** They are voxelised (dungeon corridor floods keep their warmth) but use a soft curve — never nuclear.
5. **Bloom is cinematic, not neon** — exposure-aware soft knee, 7-level mip bloom. It only gets loud where the district says so (Glowcap nights, World Eater, Helios supernova, Emberseam).
6. **Telegraphs win.** The Aetherion filmic tonemap keeps saturated highlights on their hue (red stays red, gold stays gold, cyan stays cyan), bloom energy per pixel is capped harder in boss looks, saturated particles keep a self-lit floor at night, and TalkUx text is never fogged or bloomed.

## Districts (world0)

| Place | Fog | Grade | Air | Notes |
|---|---|---|---|---|
| Anker Harbour | sea fog hugging the water, ×3.6 at dawn | cool, clear | — | wet piers, teal harbour water |
| Seawatch Point | lighter sea fog | cool | windy | |
| Capital | almost clear | warm stone, +sat | cherry petals by day | lantern glow rises at dusk; volumetrics shortened (dense) |
| Mount Skyreach | crisp, very light | cool, contrast | strong wind | |
| Ore Ridge | dusty, warm | warm, contrast | dust, a few embers | forges glow ×1.25 |
| Whisperwood / Southwood / Eastwood | cool green pockets | soft green | fireflies dusk→night, pollen | |
| Bloomfield | light | pink-warm | petals ×0.85 | |
| Clucksworth / Farm isle | light | pastoral warm | pollen, fireflies | gentle bloom |
| Glowcap Crags | spore haze, thicker at night | cyan lift | **spores** ×0.9 | night glow ×2.3, bloom ×1.65 — the festival |
| Borderlands | dry yellow haze, high layer | sickly: desaturated, yellow-green | ash | rite beams bloom through it |
| Colosseum | dusty warm | warm, contrast | dust | |
| Forage · Frostpine | cold | blue | snow | snow cover on top faces |
| Forage · Blossom Shelf | light | pink | petals ×1.0, windy | |
| Forage · Sunscar Mesa | hot, clear | gold | dust | heat haze |
| Forage · Elderwood Vale | light mist | neutral green | fireflies | drizzle-prone |
| Forage · Gloamwood Hollow | **thick fog** | green-grey | fireflies, wisps | Emberlit lanterns glow ×1.35 |
| Forage · Brinefall | wet mist | teal | wisps | brine water: murky green |
| Forage · Canopy Crown | jungle haze | lush | pollen | rain-prone |
| Mining Eldervale | dusty | warm | dust | caves read: violet-blue ambient floor |
| Emberseam | orange heat fog | **ember gold** | embers ×0.9 | heat haze 0.8, glow ×1.6 |
| Fishing Eldervale | lake mist, more at night | cool | fireflies, wisps (Pale Ghost nights) | deep lake water, SSR |

Grove weather (FOG / RAIN / DRIZZLE / SNOW / WINDY) rolls every 120 s with the same odds as `IsleWeatherService` (per grove, per day phase) and is drawn without vanilla weather: fog density, wet glossy surfaces, thin rain streaks, snow motes, wind on leaves.

## Worlds and bosses

| Look | Trigger | What it does |
|---|---|---|
| Helios Requiem | world `helios_requiem` | ochre dying-star disc + corona; dusk = gold crush; night = starless tear (violet rift, stars die under DOWNFALL); noon = supernova (blown-out gold-white, heat ×1, bloom ×1.95); short-range rays only |
| World Eater | world `world_eater` | black sky, real stars, violet nebula, the purple/black tear; WE weather eats the stars; crushed blacks + purple lift; almost no scatter |
| Seraphine Theatre | frozen night (auto Boss Night) or Event Look 4 / look code | warm gold vs cold stage, stage haze for follow-spots, dust in beams |
| Gnomon Seal | frozen night or Event Look 5 | no moon, faint stars, cool surveyor haze, low bloom — chalk and iris tells crisp |
| Ashen Last Sky | Event Look 6 | crimson-black sky, ember horizon, ash + embers, hard contrast |
| Frostbound | Event Look 7 | white-out fog, heavy snow, cold grade, hearth emitters ×1.35 |
| Deepsong | Event Look 8 | sea mist, teal grade, showcase water |
| Exile ferry | world `aetherion_exile` | Veil fog, muted sun, desaturated — clears into shore light near the exile spawn |
| Amethyst Mine | world `aether_veins` | violet haze, crystal glow ×1.5, crystal dust |
| Dungeons | `aedun_*` | warm controlled light, mild dust |

## Emission materials

Stained glass (16) + panes, tinted glass, glass, ochre / verdant / pearlescent froglight, sea lantern, shroomlight, glowstone, glow lichen, glow berries, amethyst block / buds / clusters, beacon, end rod, lantern, soul lantern, torches, campfires, fire, magma, lava, redstone (lit), jack o'lantern, candles, respawn anchor, crying obsidian, sculk, conduit, copper bulbs, furnaces (lit), nether / end portals, LIGHT blocks. Glossy: iron / gold / netherite / copper, obsidian + black concrete (World Eater body), polished stone, quartz, ice.

## What each preset sacrifices

See README → Presets. In short: Perf keeps every district look (analytic fog, grades, motes, bloom) and drops the light grid, volumetrics, SSAO and SSR.
