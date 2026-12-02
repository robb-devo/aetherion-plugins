# Optional server hooks (nothing here is required)

The pack works with **zero server changes**: it reads the world name, the camera position, the player's clock and weather. Two optional, tiny hooks make it exact.

## 1. Exact boss looks ("look codes")

Bosses already call `player.setPlayerTime(t, false)`. If a boss adds a day offset, the shader knows exactly which look to use (otherwise frozen nights fall back to the generic *Boss Night* grade):

```java
// look k: 0 Natural, 1 Helios, 2 Void, 3 Theatre (Seraphine), 4 Sealed (Gnomon),
//         5 Last Sky (Ashen), 6 Blizzard (Frostbound), 7 Deepsong
static long lookTime(int k, long t) { return (900_000L + 8L * k) * 24_000L + (t % 24_000L); }
// e.g. StageDressing.applyTime(): p.setPlayerTime(lookTime(3, (long) time), false);
```

Days 900000+8k keep the moon phase fixed and are far beyond any natural world age. Players without shaders see no difference (same time of day). `resetPlayerTime()` clears it as before.

## 2. Forage weather visuals in sync with TAB

`isle-weather.visuals` can stay `false`. The shader rolls grove weather with the same odds itself. If you ever want the *server's* roll on screen, send `setPlayerWeather(DOWNFALL)` for RAIN/DRIZZLE only to players — the pack draws vanilla rain softly and adds wet surfaces; foliage cost stays low because vanilla rain splashes are the only extra.

## 3. Launcher manifest (aetherion-control) — when Robb wants to ship it

```json
"shaderpacks": [
  { "slug": "aetherion-light", "filename": "AetherionLight_v1.0.0.zip",
    "url": "<your CDN / GitHub release URL>", "enable": true },
  { "slug": "complementary-reimagined", "filename": "ComplementaryReimagined_r5.9.3.zip",
    "url": "https://cdn.modrinth.com/data/HVnmMxH1/versions/Bqen1mJX/ComplementaryReimagined_r5.9.3.zip", "enable": false }
]
```

The launcher already keeps everything under `shaderpacks/` (`isKeptInstalledFile`), so players' own packs survive updates. To make it the active pack on first start, `config/iris.properties` needs `shaderPack=AetherionLight_v1.0.0.zip` and `enableShaders=true` — only if Robb wants that default.
