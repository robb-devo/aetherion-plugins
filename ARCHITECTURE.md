# Aetherion — Architecture (1 page)

## Who owns what

| Plugin | Owns | Does **not** own |
|--------|------|------------------|
| **AetherionCore** | PDC keys, entity identity helpers, hit flags, cross-plugin service interfaces (`de.aetherion.core.api`), `VoidChunkGenerator`, FancyNpcs reflection facade, beta wipe paths | Game ticks, combat math, loot, quests |
| **AetherionItems** | Custom items/recipes, economy (coins/shards/market), skills/loadouts, party, codex, combat stats | World regen, dungeon instances, boss AI |
| **BossEngine** | Boss templates (YAML), phases/skills, spawners | Player economy, quests |
| **AetherionGnomon** | GNOMON encounter: display rig, dial arena, adaptive AI, its own cleanup. Runs as a `BossScript` (dedicated plugin, Robb's call 2026-10-07) | HP pool, phase gates, loot (BossEngine YAML `gnomon.yml`), keys (Core) |
| **AetherionQuests** | Quest state, NPCs, compass/markers, rewards hooks | Item definitions |
| **AetherionHub** | Unlockable spawns, `/spawn` `/hub` | Islands, guilds |
| **AetherionDungeons** | Temp instances, warm pool, dungeon flow | Boss AI (uses BossEngine), item defs (uses Items) |
| **AetherMobs** | Pets, catch, collection, Aetherlex | Boss templates |
| **AetherionGuilds** | Guilds, friends, personal islands, quarry minions | Hub spawns |
| **Mining / Farming / Foraging / Fishing** | World rules, zones, regen, minigames | Item stats / recipes (live in Items) |
| **AetherionStressBots** | Mineflayer QA/stress bots, kits/TP, `/botreport` | Economy, quests |
| **AetherionPit** | Hub safe zone, Pit PvP, the hub's NPCs and `/aetherion` / `/tutorial` transfers (hub only) | MMO items and economy (Items does not run on the hub) |
| **AetherionTutorial** | Morningbell tutorial isle: lessons, its world generator (role isle on mmo-t, role main on mmo-r) | The systems it teaches (soft-depends on Items, Quests, AetherMobs, BossEngine, Mining, Foraging) |
| **AetherionBeta** | Beta checklist, feedback GUI, spawn guide NPC, `/beta` admin tools | Game systems |
| **SamuraiBoss** | Standalone display-entity boss fight and its dojo arena (own pom, outside the reactor) | Shared boss framework (does not use BossEngine) |
| **AetherionProxy** | Velocity plugin: the resource-pack offer (re-reads the served hash every minute) | Anything on the backends |
| **AetherionHelm** | Lullvane Bridge staff panel: gateway, Paper and Velocity agents, web / Android / Windows apps (own builds) | Game logic |

## Cross-plugin rules

1. Shared “is this a pet/boss?” → Core keys / `AetherEntities`.  
2. Soft features → register on `AetherServices` (Core) or use typed APIs (`BossEngineAPI`, `AetherionHubAPI`). Prefer that over new first-party reflection bridges. FancyNpcs stays on `FancyNpcFacade`.  
3. New listener under Items only if it is items/economy/combat/social — otherwise put it in the owning plugin.  
4. Content-as-data: BossEngine YAML first; avoid hardcoding new bosses in Java.

## Feature freeze guardrails

- **OK anytime:** balance numbers, boss/loot YAML, typos, small UX.  
- **Wait for structure gates:** new plugins, new economy systems, new reflection bridges, bloating `CustomItem`.
