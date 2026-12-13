# Aetherion — Server setup

## Load order

Paper orders plugins by their `depend` / `softdepend` lists, not by file name.

- **AetherionCore** loads at `STARTUP`. Every other plugin of the root reactor hard-depends on it, so Core goes on
  every backend, the hub included (Pit `depend`s on it for `FancyNpcFacade`).
- Other hard depends: AetherionQuests, AetherMobs and AetherionStressBots need **AetherionItems**; AetherionGnomon
  needs **BossEngine**; AetherionMining and AetherionFarming need **WorldGuard**.
- SamuraiBoss (`load: POSTWORLD`) only soft-depends on Core, Items and Quests.

## Soft depends (install when you use the feature)

| Plugin | Soft-deps |
|--------|-----------|
| AetherionCore | ProtocolLib |
| AetherionItems | PlaceholderAPI, LuckPerms, WorldGuard, Hub, BossEngine, Quests, Dungeons, Guilds, AetherMobs, DiscordSRV |
| AetherionQuests | PlaceholderAPI, FancyNpcs, BossEngine, Hub, AetherMobs (hard: Items) |
| AetherMobs | PlaceholderAPI, Quests (hard: Items) |
| AetherionHub | Items, FancyNpcs, WorldEdit / FAWE |
| AetherionDungeons | Items, BossEngine, Quests, AetherMobs, WorldEdit |
| AetherionGuilds | Items, PlaceholderAPI, Quests, FancyNpcs |
| AetherionMining | Hub, Items, WorldEdit (hard: WorldGuard) |
| AetherionFarming | Items, WorldEdit, AetherMobs (hard: WorldGuard) |
| AetherionForaging | WorldGuard, Items, WorldEdit, FancyNpcs |
| AetherionFishing | Items |
| BossEngine | Items, Dungeons, AetherMobs, Quests, WorldGuard, Multiverse-Core (+ DeluxeHub / MythicMobs / WorldGuardExtraFlagsPlus for spawn-protect load order) |
| AetherionPit | WorldEdit / FAWE, FancyNpcs, PlaceholderAPI, DiscordSRV |
| AetherionGnomon | Items, Quests (hard: BossEngine; mmo-r only) |
| AetherionTutorial | Items, Quests, AetherMobs, BossEngine, Foraging, Mining, FancyNpcs |
| AetherionStressBots | AetherMobs, Quests, Hub, Beta (hard: Items) |

The `plugin.yml` of each module is the source of truth; update this table when one changes.

## Wipe

AetherionCore `config.yml` → `wipe.*` (`shared-root`, `servers`, `dry-run`). The defaults match production
(`dry-run: false` deletes for real; `true` only logs). See `AetherionCore/README.md` and the comments in Core's `config.yml`.

## Smoke test (every deploy)

1. Start server — no red errors for Aetherion\* / BossEngine  
2. Join → check coins / quests / pets load  
3. Quit → stop server  
4. Start again → same progress still there  

## Build

See [README.md](README.md), section "Build". Jars land in each module's `target/`.

## Test bots

QA Mineflayer bots (mine / forage / catch / roam / combat / fish / trade / quest / pad) live in **AetherionStressBots**. They only **start from Dev menu / commands** when `plugins/AetherionStressBots/config.yml` has `testbots.enabled: true`.

1. On the host: `cd AetherionStressBots/runner && cp config.example.json config.json` — set `velocitySecret` locally, never commit it. After island-safety updates, merge `testbots.safety` + new role anchors into the live plugin YAML (jar defaults do not overwrite) and matching `anchors` into `runner/config.json`.
2. `npm start -- --listen` (HTTP control on `127.0.0.1:18765`).
3. In-game: `/dev` → page 2 → **Testbots**, or `/stressbots start mine 3` / `/botreport`.

Details, role limits, and later-wave gaps: [AetherionStressBots/README.md](AetherionStressBots/README.md).
