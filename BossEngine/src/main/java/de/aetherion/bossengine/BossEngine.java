package de.aetherion.bossengine;

import de.aetherion.bossengine.api.BossEngineAPI;
import de.aetherion.bossengine.api.BossEngineAPIImpl;
import de.aetherion.bossengine.api.BossSpawnAccessImpl;
import de.aetherion.bossengine.command.BossCommand;
import de.aetherion.bossengine.config.YamlTemplateLoader;
import de.aetherion.bossengine.integration.AetherMobsBridge;
import de.aetherion.bossengine.integration.AetherionItemBridge;
import de.aetherion.bossengine.item.BossSpawnItemService;
import de.aetherion.bossengine.listener.BossCombatListener;
import de.aetherion.bossengine.listener.BossItemUseListener;
import de.aetherion.bossengine.listener.BossProjectileListener;
import de.aetherion.bossengine.listener.BossSpawnProtectListener;
import de.aetherion.bossengine.loot.LootFactory;
import de.aetherion.bossengine.loot.LootService;
import de.aetherion.bossengine.manager.BossManager;
import de.aetherion.bossengine.manager.SkillManager;
import de.aetherion.bossengine.manager.SpawnerManager;
import de.aetherion.bossengine.manager.TemplateManager;
import de.aetherion.bossengine.skill.SkillRegistry;
import de.aetherion.bossengine.util.BossKeys;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class BossEngine extends JavaPlugin {

    private static BossEngine instance;

    private BossKeys keys;
    private SkillRegistry skillRegistry;
    private SkillManager skillManager;
    private TemplateManager templateManager;
    private BossManager bossManager;
    private SpawnerManager spawnerManager;
    private BossSpawnItemService spawnItemService;
    private AetherionItemBridge itemBridge;
    private AetherMobsBridge mobsBridge;
    private LootService lootService;
    private BossEngineAPI api;
    private BossSpawnAccessImpl spawnAccess;
    private de.aetherion.bossengine.helios.HeliosModule helios;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        if (getConfig().getInt("tick-interval-ticks", 1) >= 10) {
            getConfig().set("tick-interval-ticks", 1);
            saveConfig();
        }
        saveResourceIfMissing("spawners.yml");
        saveResourceIfMissing("items.yml");
        // Never force-overwrite live boss YAMLs — that wiped arena/leash tweaks every restart.
        // Retired 10-28 (no spawner, quest or exile door; live copies in plugins/BossEngine/_archived_bosses_20261028):
        // Sparky, Squidward, Baron von Wurm, Sir Balthazar, Lobby Cleaner, Insolvent Wither, Aether Colossus, the
        // open-world Aetherion, Eggquelizer, Ashen Sheath and the test_* sandbox rigs. Not shipped any more.
        saveResourceIfMissing("bosses/hollow_lurker.yml");
        saveResourceIfMissing("bosses/skuldugery.yml");
        saveResourceIfMissing("bosses/mcnugget.yml");
        saveResourceIfMissing("bosses/bridge_troll.yml");
        // rewritten for the Deep (2026-12): the prototype's file on a server is backed up and replaced
        de.aetherion.bossengine.helios.HeliosModule.syncResource(this, "bosses/dungeon_sentinel.yml");
        de.aetherion.bossengine.helios.HeliosModule.syncResource(this, "bosses/dungeon_frostbound.yml");
        de.aetherion.bossengine.helios.HeliosModule.syncResource(this, "bosses/dungeon_sovereign.yml");
        saveResourceIfMissing("bosses/dungeon_aetherion.yml");
        saveResourceIfMissing("bosses/pathwarden.yml");
        saveResourceIfMissing("melodies/balkan_bump.nbs");
        saveResourceIfMissing("bosses/hollow_sun.yml");
        saveResourceIfMissing("bosses/ashen_chainwarden.yml");
        saveResourceIfMissing("bosses/cinder_herald.yml");
        saveResourceIfMissing("bosses/hanging_saint.yml");
        saveResourceIfMissing("bosses/world_eater_unbroken.yml");
        saveResourceIfMissing("bosses/world_eater.yml");
        de.aetherion.bossengine.helios.HeliosModule.syncResource(this, "bosses/helios_herald.yml");
        de.aetherion.bossengine.helios.HeliosModule.syncResource(this, "bosses/helios_requiem.yml");

        de.aetherion.bossengine.body.BossBodies.load(this);
        de.aetherion.bossengine.body.BossProps.load(this);
        de.aetherion.bossengine.body.BossBlocks.load(this);
        de.aetherion.bossengine.body.Wardrobe.start(this);
        de.aetherion.bossengine.combat.BossDamage.load(this);
        de.aetherion.bossengine.combat.BossCurve.load(this);
        de.aetherion.bossengine.combat.Aim.start(this);

        keys = new BossKeys(this);
        skillRegistry = new SkillRegistry(getLogger());
        skillManager = new SkillManager(skillRegistry);
        templateManager = new TemplateManager(this, new YamlTemplateLoader(skillManager, getLogger()));
        itemBridge = new AetherionItemBridge(getLogger());
        mobsBridge = new AetherMobsBridge();
        lootService = new LootService(new LootFactory(itemBridge, mobsBridge));
        spawnItemService = new BossSpawnItemService(this, keys);

        templateManager.reload();
        spawnItemService.reload();

        bossManager = new BossManager(this, templateManager, skillManager, keys, lootService);
        spawnerManager = new SpawnerManager(this, bossManager);
        spawnerManager.reload();
        spawnerManager.stop();
        bossManager.start();
        getServer().getScheduler().runTask(this, () -> {
            bossManager.reclaimOrphans(spawnerManager);
            spawnerManager.start();
        });

        api = new BossEngineAPIImpl(bossManager, keys, spawnerManager);

        de.aetherion.bossengine.instance.BossScripts.register(de.aetherion.bossengine.instance.deep.SentinelScript.ID,
                de.aetherion.bossengine.instance.deep.SentinelScript::new);
        de.aetherion.bossengine.instance.BossScripts.register(de.aetherion.bossengine.instance.deep.FrostboundScript.ID,
                de.aetherion.bossengine.instance.deep.FrostboundScript::new);
        de.aetherion.bossengine.instance.BossScripts.register(de.aetherion.bossengine.instance.deep.SovereignScript.ID,
                de.aetherion.bossengine.instance.deep.SovereignScript::new);
        helios = new de.aetherion.bossengine.helios.HeliosModule(this);
        try {
            helios.enable();
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "[Helios] Failed to start; the rest of BossEngine keeps running.", exception);
        }

        getServer().getPluginManager().registerEvents(
                new BossCombatListener(this, bossManager),
                this
        );
        getServer().getPluginManager().registerEvents(
                new BossProjectileListener(keys),
                this
        );
        getServer().getPluginManager().registerEvents(new de.aetherion.bossengine.combat.Parries(), this);
        getServer().getPluginManager().registerEvents(
                new BossItemUseListener(bossManager, spawnerManager, spawnItemService),
                this
        );
        getServer().getPluginManager().registerEvents(
                new BossSpawnProtectListener(keys),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.listener.T2MechanicListener(bossManager, keys),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.listener.BossHudListener(bossManager.getHud()),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.listener.ReliquaryListener(),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.listener.SeraphineMusicBoxListener(),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.listener.WorldEaterChestListener(),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.listener.WorldEaterSiteListener(),
                this
        );
        // Progression telemetry (P0): one CSV row per paid boss death -> plugins/BossEngine/fight-log.csv
        getServer().getPluginManager().registerEvents(
                new de.aetherion.bossengine.telemetry.BossFightLog(this),
                this
        );
        // The Last Seed: the World Eater's void world. Idle unless that world is loaded and built.
        de.aetherion.bossengine.instance.worldeater.WorldEaterSite.start(this);
        getServer().getScheduler().runTask(this, () -> {
            for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
                de.aetherion.bossengine.skill.t2.T2Mechanics.clearInvert(player);
            }
        });
        getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void onChunkLoad(org.bukkit.event.world.ChunkLoadEvent event) {
                if (bossManager != null) {
                    bossManager.absorbChunk(event.getChunk().getEntities(), spawnerManager);
                }
            }

            @org.bukkit.event.EventHandler
            public void onWorldChange(org.bukkit.event.player.PlayerChangedWorldEvent event) {
                if (bossManager == null) {
                    return;
                }
                // Entering/leaving an arena world — snap uniqueness so Hollow Sun can't twin.
                bossManager.enforceAllCaps();
            }

            @org.bukkit.event.EventHandler
            public void onWorldLoad(org.bukkit.event.world.WorldLoadEvent event) {
                if (bossManager == null) {
                    return;
                }
                getServer().getScheduler().runTask(BossEngine.this, () -> {
                    bossManager.reclaimOrphans(spawnerManager);
                    bossManager.enforceAllCaps();
                });
            }
        }, this);
        getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void onPluginEnable(org.bukkit.event.server.PluginEnableEvent event) {
                if ("AetherionItems".equals(event.getPlugin().getName())) {
                    itemBridge.hook();
                }
            }
        }, this);

        hookWorldGuard();

        BossCommand command = new BossCommand(this);
        PluginCommand pluginCommand = getCommand("boss");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        getLogger().info("BossEngine enabled. Templates: " + templateManager.getAll().size());
        spawnAccess = new BossSpawnAccessImpl(this);
        de.aetherion.core.api.AetherServices.registerBosses(spawnAccess);
        getServer().getScheduler().runTask(this, itemBridge::hook);
        if (itemBridge.isAvailable()) {
            getLogger().info("AetherionItems loot bridge ready.");
        }
        if (mobsBridge.isAvailable()) {
            getLogger().info("AetherMobs detected – pet entities will not be treated as bosses.");
        }
    }

    @Override
    public void onDisable() {
        de.aetherion.bossengine.combat.Aim.stop();
        if (spawnAccess != null) {
            de.aetherion.core.api.AetherServices.clearBosses(spawnAccess);
            spawnAccess = null;
        }
        if (helios != null) {
            helios.disable();
        }
        if (spawnerManager != null) {
            spawnerManager.stop();
        }
        if (bossManager != null) {
            bossManager.stop();
        }
        de.aetherion.bossengine.instance.rite.RitePrelude.stopAll();
        de.aetherion.bossengine.instance.rite.ExileRites.clearAll();
        de.aetherion.bossengine.body.Wardrobe.clear();
        de.aetherion.bossengine.body.BossBody.removeAll();
        de.aetherion.bossengine.fx.FightSky.releaseAll();
        // Hands out any share still sitting in a reliquary / music box, then strips displays.
        de.aetherion.bossengine.loot.HollowReliquary.clearAll();
        de.aetherion.bossengine.loot.SeraphineMusicBox.clearAll();
        de.aetherion.bossengine.loot.WorldEaterBonusChest.clearAll();
        de.aetherion.bossengine.instance.saint.SaintStage.strikeAwaiting(this);
        // Every player's own sky, weather and world border go back to normal.
        de.aetherion.bossengine.instance.worldeater.WorldEaterSite.stop();
        de.aetherion.bossengine.instance.worldeater.Senses.releaseEverything();
        getLogger().info("BossEngine disabled.");
    }

    public void reloadEngine() {
        reloadConfig();
        if (bossManager != null) {
            bossManager.stop();
        }
        if (spawnerManager != null) {
            spawnerManager.stop();
        }
        itemBridge.hook();
        templateManager.reload();
        spawnItemService.reload();
        spawnerManager.reload();
        spawnerManager.stop();
        bossManager.start();
        getServer().getScheduler().runTask(this, () -> {
            bossManager.reclaimOrphans(spawnerManager);
            spawnerManager.start();
        });
    }

    /**
     * World generator for the World Eater's void world:
     * {@code /mv create world_eater normal -g BossEngine:worldeater}, or {@code /boss worldeater create}.
     */
    @Override
    public org.bukkit.generator.ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        if (id == null || id.isBlank()
                || de.aetherion.bossengine.instance.worldeater.WorldEaterVoid.GENERATOR_ID.equalsIgnoreCase(id)) {
            return new de.aetherion.bossengine.instance.worldeater.WorldEaterVoid();
        }
        return null;
    }

    public static BossEngine getInstance() {
        return instance;
    }

    public static BossEngineAPI getAPI() {
        return instance == null ? null : instance.api;
    }

    public BossKeys getKeys() {
        return keys;
    }

    public BossManager getBossManager() {
        return bossManager;
    }

    public SpawnerManager getSpawnerManager() {
        return spawnerManager;
    }

    public BossSpawnItemService getSpawnItemService() {
        return spawnItemService;
    }

    public SkillRegistry getSkillRegistry() {
        return skillRegistry;
    }

    public AetherionItemBridge getItemBridge() {
        return itemBridge;
    }

    public AetherMobsBridge getMobsBridge() {
        return mobsBridge;
    }

    public de.aetherion.bossengine.helios.HeliosModule helios() {
        return helios;
    }

    public BossEngineAPI api() {
        return api;
    }

    private void hookWorldGuard() {
        if (getServer().getPluginManager().getPlugin("WorldGuard") == null) {
            getLogger().info("WorldGuard not found – spawn bypass hook skipped.");
            return;
        }
        try {
            Class<?> hook = Class.forName("de.aetherion.bossengine.integration.worldguard.WorldGuardHook");
            hook.getMethod("register", BossEngine.class).invoke(null, this);
        } catch (Exception exception) {
            getLogger().warning("Could not hook WorldGuard: " + exception.getMessage());
        }
    }

    private void saveResourceIfMissing(String path) {
        if (!new java.io.File(getDataFolder(), path).exists()) {
            saveResource(path, false);
        }
    }
}
