# Aetherion

> **Lullvane** (formerly Aetherion): Minecraft MMORPG network on Paper 1.21.1 behind Velocity. **Status 2026-12-09:** ~608k lines of Java (1,826 files, 17 modules + proxy); Mining strand nearly done (last polish live), next Combat, then Farming / Foraging / Fishing, Dungeons, Exile, friends playtest, beta.

Paper plugin suite for the Aetherion MMO — **full Java source** for every live game plugin.

**Repo (public):** https://github.com/robb-devo/aetherion-plugins  
Paste that link into another chat when you need plugin context; `main` is the current tree.

**Start here:** [CLAUDE.md](CLAUDE.md) → [docs/PROJECT_STATE.md](docs/PROJECT_STATE.md) (live builds, content, where code lives, open work) and [docs/CODE_AUDIT_2026-12-12.md](docs/CODE_AUDIT_2026-12-12.md) (code health, cleanup state, open decisions).

## Modules (source roots)

Root reactor (`pom.xml`, 17 modules, one Paper plugin each):

| Module | Owns |
|--------|------|
| [AetherionCore](AetherionCore/) | Shared API and keys, network transfer, persistence, shutdown, Exile content (no game loop) |
| [AetherionItems](AetherionItems/) | Items, economy, boosters, Codex/Skills, DevMenu, combat, HUD, resource pack source |
| [BossEngine](BossEngine/) | Boss framework + boss YAMLs (Helios, Seraphine/Saint, Hollow Sun, World Eater, …) |
| [AetherionHub](AetherionHub/) | Hub pads, spawns, goto, spawn menu |
| [AetherionQuests](AetherionQuests/) | Quests, NPC talk/cast, dialog, onboarding acts |
| [Aethermobs](Aethermobs/) | Pets / wild mobs / catch |
| [AetherionDungeons](AetherionDungeons/) | Dungeon gate (mmo-r) + instances (mmo-d) |
| [AetherionPit](AetherionPit/) | Hub safe zone + Pit PvP |
| [AetherionGuilds](AetherionGuilds/) | Guilds, private / guild islands, quarry minions |
| [AetherionMining](AetherionMining/) | Mining isle / Lullveins |
| [AetherionFarming](AetherionFarming/) | Farming isle |
| [AetherionForaging](AetherionForaging/) | Foraging isle / groves |
| [AetherionFishing](AetherionFishing/) | Fishing isle |
| [AetherionBeta](AetherionBeta/) | Beta checklist, feedback, admin tools |
| [AetherionStressBots](AetherionStressBots/) | QA Mineflayer bots |
| [AetherionGnomon](AetherionGnomon/) | GNOMON: adaptive test boss on BossEngine (mmo-r); no work goes into it |
| [AetherionTutorial](AetherionTutorial/) | Morningbell, the tutorial isle (mmo-t) + its world generator |

Own builds, outside the reactor:

| Folder | What |
|--------|------|
| [SamuraiBoss](SamuraiBoss/) | Standalone samurai boss fight (Paper plugin, own pom, compiles against AetherionCore) |
| [AetherionProxy](AetherionProxy/) | Velocity plugin: sends the resource pack once per session (own pom, JDK 25) |
| [AetherionHelm](AetherionHelm/) | Lullvane Bridge: staff panel (gateway, Paper and Velocity agents, web, Android and Windows apps), workflow `aetherion-helm.yml` |
| [website](website/) | lullvane.com and its wiki (Vite, React) |
| [ci/ui-probe](ci/ui-probe/) | UI probe: the menu pages in a real 1.21.1 client, workflow `ui-probe.yml` |

## Servers

Velocity proxy (runs AetherionProxy) in front of Paper backends (hub, mmo-t, mmo-r, mmo-d, mmo-c, mmo-i, and the test
backend mmo-m):

| Backend | Role |
|---------|------|
| **hub** | Lobby + Pit (safe spawn, PvP outside the red line). Runs **AetherionPit**. |
| **mmo-t** | Tutorial isle Morningbell (`morningbell`); every new player starts here. Runs **AetherionTutorial**. |
| **mmo-r** | Main world: capital, skill isles, bosses, the one Bazaar / Auction House (Items, AetherionHub, Quests, gather, …). |
| **mmo-d** | Dungeons ONLY (dungeon hub + instances). |
| **mmo-c** | Exile (`aetherion_exile`) — story / ferry. Gameplay stack minus Dungeons. |
| **mmo-i** | Private + guild islands ONLY (AetherionGuilds runs here, nowhere else). |
| **mmo-m** | Mine server; hosts no place since the 2026-12 cleanup (Mining sends whoever lands there on to the main world). |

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

JDK 21 for the reactor and SamuraiBoss, JDK 25 for AetherionProxy:

```bash
mvn -B install                              # 17 reactor modules, unit tests included
mvn -B -f SamuraiBoss/pom.xml package       # needs AetherionCore in ~/.m2 (the line above puts it there)
mvn -B -f AetherionProxy/pom.xml package    # JDK 25
```

Add `-DskipTests` for a quick build. Jars land in each module's `target/`. CI (`.github/workflows/compile.yml`) checks
all three on every push. Load order on a server: see [SETUP.md](SETUP.md).

## Locked systems (do not casually change)

Boosters (stackable lore), Borderlands vials, Custom Anvil / 14 booster sockets, Rank/Admin UUID rules, Blossom Blade + Gravwell Cleaver combat, TalkUx shell (NPC talk), Shutdown countdown `10→8→6→4→2`. Details live in the code.
