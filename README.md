# Aetherion

> **Lullvane** (formerly Aetherion): Minecraft MMORPG network on Paper 1.21.1 behind Velocity. **Status 2026-12-09:** ~608k lines of Java (1,826 files, 17 modules + proxy); Mining strand nearly done (last polish live), next Combat, then Farming / Foraging / Fishing, Dungeons, Exile, friends playtest, beta.

Paper plugin suite for the Aetherion MMO — **full Java source** for every live game plugin.

**Repo (public):** https://github.com/robb-devo/aetherion-plugins  
Paste that link into another chat when you need plugin context; `main` is the current tree.

**Start here:** [CLAUDE.md](CLAUDE.md) → [docs/PROJECT_STATE.md](docs/PROJECT_STATE.md) (live builds, content, where code lives) and [docs/BETA_AUDIT_2026-10-19.md](docs/BETA_AUDIT_2026-10-19.md) (open work by priority). Old agent prompts and briefs: [docs/prompts/](docs/prompts/).

## Plugins (source roots)

| Module | Owns |
|--------|------|
| [AetherionCore](AetherionCore/) | Shared keys / identity only (no game loop) |
| [AetherionItems](AetherionItems/) | Items, economy, boosters, Codex/Skills, DevMenu, combat abilities, arenas |
| [BossEngine](BossEngine/) | Bosses (Helios, Seraphine/Saint, Hollow Sun, World Eater, …) |
| [AetherionGnomon](AetherionGnomon/) | GNOMON: adaptive boss encounter (display rig, dial arena, learning AI) on BossEngine — mmo-r |
| [Aethermobs](Aethermobs/) | Pets / wild mobs / catch |
| [AetherionQuests](AetherionQuests/) | Quests, NPC talk/cast, dialog |
| [AetherionHub](AetherionHub/) | Hub spawns, goto, spawn menu |
| [AetherionMining](AetherionMining/) | Mining isle / veins |
| [AetherionForaging](AetherionForaging/) | Foraging isle / groves |
| [AetherionFarming](AetherionFarming/) | Farming isle |
| [AetherionFishing](AetherionFishing/) | Fishing isle |
| [AetherionDungeons](AetherionDungeons/) | Dungeon instances |
| [AetherionGuilds](AetherionGuilds/) | Guilds |
| [AetherionPit](AetherionPit/) | Hub Pit PvP |
| [AetherionStressBots](AetherionStressBots/) | QA Mineflayer bots |
| [AetherionBeta](AetherionBeta/) | Beta helpers |

## Servers

Velocity proxy in front of Paper backends (hub, mmo-t Morningbell tutorial, mmo-r, mmo-d, mmo-c, mmo-i):

| Backend | Role |
|---------|------|
| **Hub** | Lobby + Pit (safe spawn, PvP outside the red line). Runs **AetherionPit**. |
| **mmo-r** | Main world: capital, skill isles, bosses, the one Bazaar / Auction House (Items, AetherionHub, Quests, gather, …). |
| **mmo-d** | Dungeons ONLY (dungeon hub + instances). |
| **mmo-c** | Exile (`aetherion_exile`) — story / ferry. Gameplay stack minus Dungeons. |
| **mmo-i** | Private + guild islands ONLY (AetherionGuilds runs here, nowhere else). |

Players move between them with their whole character (transfer v6: AetherionDungeons on mmo-r / mmo-d, Core's
`CharacterHost` on mmo-c / mmo-i) and the command they typed finishes on arrival (`/island` on mmo-r lands on your
island, `/capital` on the isles lands in the capital). Runbook + smoke test: `aetherion-ops/docs/NETWORK_WIRING.md`.

**Hub needs AetherionCore.** Pit `depend`s on Core (`FancyNpcFacade`). Drop `AetherionCore.jar` on Hub, not only mmo-r / mmo-d.


## Docs

- [SETUP.md](SETUP.md) — load order, soft-deps, smoke test, testbots
- [ARCHITECTURE.md](ARCHITECTURE.md) — who owns what
- [docs/OWNERSHIP.md](docs/OWNERSHIP.md) — gather vs Items
- [docs/DUPING_CHECKLIST.md](docs/DUPING_CHECKLIST.md) — economy / transfer checks
- [docs/FORAGING_ELDERVALE.md](docs/FORAGING_ELDERVALE.md) · [docs/MINING_ELDERVALE.md](docs/MINING_ELDERVALE.md) · [docs/CODEX_SKILLS_OVERHAUL.md](docs/CODEX_SKILLS_OVERHAUL.md)
- [docs/npc/NPC_DIALOGUE_OVERHAUL.md](docs/npc/NPC_DIALOGUE_OVERHAUL.md)
- [AetherionStressBots/README.md](AetherionStressBots/README.md) — QA/stress bots

## Build

```bash
mvn -B -DskipTests package
```

Jars land in each module `target/*.jar`. Install order: see [SETUP.md](SETUP.md) (Core first).

## Locked systems (do not casually change)

Boosters (stackable lore), Borderlands vials, Custom Anvil / 14 booster sockets, Rank/Admin UUID rules, Blossom Blade + Gravwell Cleaver combat, Shutdown countdown `10→8→6→4→2`. Details live in repo Cursor rules / code.
