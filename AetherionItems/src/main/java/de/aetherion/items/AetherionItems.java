package de.aetherion.items;

import de.aetherion.items.codex.BestiaryGUI;
import de.aetherion.items.codex.CodexListener;
import de.aetherion.items.codex.CodexService;
import de.aetherion.items.codex.CollectionGUI;
import de.aetherion.items.command.AetherionCommand;
import de.aetherion.items.command.GuideCommand;
import de.aetherion.items.command.RecipeCommand;

import de.aetherion.items.item.CustomItem;

import de.aetherion.items.listener.AetherbladeListener;
import de.aetherion.items.listener.AetherionSetListener;
import de.aetherion.items.listener.AnvilBoosterListener;
import de.aetherion.items.listener.BridgedAxeListener;
import de.aetherion.items.listener.CrossbowListener;
import de.aetherion.items.listener.CraftingListener;
import de.aetherion.items.listener.DamageListener;
import de.aetherion.items.listener.EmeraldSpreadListener;
import de.aetherion.items.listener.PvpGuardListener;
import de.aetherion.items.listener.HealthListener;
import de.aetherion.items.listener.ItemProtectionListener;
import de.aetherion.items.listener.LoadoutListener;
import de.aetherion.items.listener.LongbowListener;
import de.aetherion.items.listener.HarvestListener;
import de.aetherion.items.listener.PickupDropsListener;
import de.aetherion.items.listener.PersistenceFlushListener;
import de.aetherion.items.listener.RecipeBookListener;
import de.aetherion.items.listener.ShortbowListener;
import de.aetherion.items.listener.T2UniqueListener;
import de.aetherion.items.listener.SquidsBootListener;
import de.aetherion.items.listener.StorageListener;
import de.aetherion.items.listener.VoidStickListener;
import de.aetherion.items.listener.WandListener;
import de.aetherion.items.listener.WarpedBladeListener;

import de.aetherion.items.manager.ItemManager;

import de.aetherion.items.menu.AetherionManager;
import de.aetherion.items.menu.AetherionManagerListener;

import de.aetherion.items.recipe.BukkitRecipeService;
import de.aetherion.items.recipe.GUI.RecipeBookGUI;
import de.aetherion.items.recipe.RecipeDefinition;
import de.aetherion.items.recipe.RecipeManager;
import de.aetherion.items.recipe.RecipeRegistry;
import de.aetherion.items.storage.AetherionStorage;
import de.aetherion.items.storage.StorageInventory;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.function.Consumer;

public class AetherionItems extends JavaPlugin {

    public static final String NAMESPACE = "aetherion";

    private static AetherionItems instance;

    private ItemManager itemManager;
    private de.aetherion.items.item.LoreLocaleListener loreLocaleListener;
    private RecipeManager recipeManager;
    private de.aetherion.items.recipe.RecipeUnlockService recipeUnlocks;
    private de.aetherion.items.blueprint.BlueprintUnlockService blueprintUnlocks;
    private RecipeBookGUI recipeBookGUI;
    private BukkitRecipeService recipeService;
    private HealthListener healthListener;
    private de.aetherion.items.dungeon.DeepService deepService;
    private de.aetherion.items.hud.DisplayVfx displayVfx;
    private de.aetherion.items.hud.HudCarrier hudCarrier;
    private HarvestListener harvestListener;
    private de.aetherion.core.api.HarvestAccess harvestAccess;
    private de.aetherion.items.mining.OreTrollListener oreTrollListener;
    private de.aetherion.items.mining.KoboldListener koboldListener;
    private de.aetherion.items.blueprint.SurveyorGui surveyorGui;
    private StorageInventory storageInventory;
    private StorageListener storageListener;
    private LoadoutListener loadoutListener;
    private AetherionManager manager;
    private de.aetherion.items.menu.dev.DevMenu devMenu;
    private de.aetherion.items.world.TestArenaService testArena;
    private CodexService codex;
    /** Registered in two parts: its Echo Blade trigger goes in after the combat kit (A-13). */
    private de.aetherion.items.listener.TestGearListener testGear;
    private de.aetherion.items.economy.ItemValueService itemValues;
    private de.aetherion.items.economy.CoinService coins;
    private de.aetherion.items.economy.ShardService shards;
    private de.aetherion.items.shop.ShardShopMenu shardShop;
    private de.aetherion.items.shop.XpBoosterService xpBoost;
    private de.aetherion.items.skill.AetherionXpBarSync xpBarSync;
    private de.aetherion.items.rank.RankBadgeService ranks;
    private de.aetherion.items.guide.DiscordGuideHook discordGuide;

    private de.aetherion.items.skill.SkillService skills;
    private de.aetherion.items.skill.tree.SkillPages skillPages;
    private de.aetherion.items.skill.tree.AirLane airLane;
    private de.aetherion.items.skill.tree.OreSight oreSight;
    private de.aetherion.items.economy.TraderService trader;
    private de.aetherion.items.economy.GearTraderService gearTrader;
    private de.aetherion.items.economy.FishShopService fishShop;
    private de.aetherion.items.economy.FenceService fence;
    private de.aetherion.items.economy.LiquidatorService liquidator;
    private de.aetherion.items.economy.MarketService market;
    private de.aetherion.items.casino.CasinoService casino;
    private de.aetherion.items.world.AreaService areas;
    private de.aetherion.items.world.MobZoneService mobZones;
    private de.aetherion.items.world.PatrolWrecks patrolWrecks;
    private de.aetherion.items.world.ExileRifts exileRifts;
    private de.aetherion.items.story.StorySites storySites;
    private de.aetherion.items.world.WorldMapService worldMaps;
    private de.aetherion.items.world.CryptHologramService cryptHolograms;
    private de.aetherion.items.world.BuildingBannerService buildingBanners;
    private de.aetherion.core.social.PartyService party;
    private CustomItem customItem;
    private de.aetherion.items.progress.ProgressionService progress;
    private de.aetherion.core.api.ItemFactoryAccess itemFactoryAccess;
    private de.aetherion.core.api.ProgressAccess progressAccess;
    private de.aetherion.items.blueprint.BlueprintForgeStation blueprintForgeStation;
    private de.aetherion.items.blueprint.BlueprintForgeRitual blueprintForgeRitual;
    private de.aetherion.items.farm.MillstoneRitual millstoneRitual;
    private de.aetherion.items.dev.prop.AmbientProps ambientProps;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        // Before Quests, Hub and the rest enable: their tutorial texts read the switch through JournalText.
        de.aetherion.core.api.JournalText.setEnabled(getConfig().getBoolean("journal.enabled", false));

        itemManager = new ItemManager(this);
        // before any item is made: a crafted Lullbreaker is stamped with gun.yml's numbers
        de.aetherion.items.gun.GunConfig.load(this);
        de.aetherion.items.manager.EquippedGear.register(this);
        de.aetherion.items.combat.GearSetBonuses.register(itemManager);
        itemValues = new de.aetherion.items.economy.ItemValueService(this, itemManager);
        coins = new de.aetherion.items.economy.CoinService(this);
        de.aetherion.core.api.AetherServices.registerCoins(coins);
        shards = new de.aetherion.items.economy.ShardService(this);
        xpBoost = new de.aetherion.items.shop.XpBoosterService(this);
        party = new de.aetherion.core.social.PartyService();
        de.aetherion.core.api.AetherServices.registerParty(party);
        // the network-wide party: whoever is out of the network for five minutes leaves (2026-12-17)
        getServer().getScheduler().runTaskTimer(this, () -> party.sweep(), 20L * 30, 20L * 30);
        skills = new de.aetherion.items.skill.SkillService(this, coins);
        xpBarSync = new de.aetherion.items.skill.AetherionXpBarSync(this, skills);
        skillPages = new de.aetherion.items.skill.tree.SkillPages(this, skills);
        // the Journal's pages move with the same shader as the skill pages: its numbers come from the art file
        de.aetherion.core.api.PageMotion.configure(de.aetherion.items.menu.JournalArt.pageMotion());
        de.aetherion.core.api.PageMotion.reader(de.aetherion.items.menu.JournalArt::german);
        skillPages.setBackTargets(de.aetherion.items.util.ManagerNav::openManager,
                de.aetherion.items.codex.CodexMenus::openHub);
        airLane = new de.aetherion.items.skill.tree.AirLane(this, skills);
        oreSight = new de.aetherion.items.skill.tree.OreSight(this, skills);
        de.aetherion.items.menu.dev.DevSkillTreeTools.register(new de.aetherion.items.skill.tree.TreeDevTools(skills));
        progress = new de.aetherion.items.progress.ProgressionService(this);
        progressAccess = new de.aetherion.items.api.ProgressAccessImpl(this);
        de.aetherion.core.api.AetherServices.registerProgress(progressAccess);
        recipeUnlocks = new de.aetherion.items.recipe.RecipeUnlockService(this);
        blueprintUnlocks = new de.aetherion.items.blueprint.BlueprintUnlockService(this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.ProgressUnlockListener(progress), this);
        de.aetherion.items.command.SkillCommand skillCommand = new de.aetherion.items.command.SkillCommand(skills, skillPages);
        if (getCommand("skills") != null) {
            getCommand("skills").setExecutor(skillCommand);
            getCommand("skills").setTabCompleter(skillCommand);
        }
        if (getCommand("av") != null) {
            getCommand("av").setExecutor(new de.aetherion.items.command.StationCommand(
                    de.aetherion.items.command.StationCommand.Station.ANVIL));
        }
        if (getCommand("ct") != null) {
            getCommand("ct").setExecutor(new de.aetherion.items.command.StationCommand(
                    de.aetherion.items.command.StationCommand.Station.WORKBENCH));
        }
        shardShop = new de.aetherion.items.shop.ShardShopMenu(shards);
        getServer().getPluginManager().registerEvents(shardShop, this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.shop.AetherBloodVial(), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.LessonGhostListener(this), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.VanillaBookListener(this), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.world.NetherRealm(), this);
        new de.aetherion.items.world.WorldRulesListener(this);
        new de.aetherion.items.world.VanillaBlockListener(this);
        de.aetherion.items.command.ShardCommand shardCommand = new de.aetherion.items.command.ShardCommand(shards, shardShop);
        if (getCommand("shards") != null) {
            getCommand("shards").setExecutor(shardCommand);
            getCommand("shards").setTabCompleter(shardCommand);
        }
        if (getCommand("shardshop") != null) {
            getCommand("shardshop").setExecutor(shardCommand);
        }
        trader = new de.aetherion.items.economy.TraderService(this, itemValues, coins);
        market = new de.aetherion.items.economy.MarketService(this, itemValues, coins);
        casino = new de.aetherion.items.casino.CasinoService(this, coins);
        recipeManager = new RecipeManager();
        storageInventory = new StorageInventory(this);

        customItem = new CustomItem(itemManager);
        itemFactoryAccess = new de.aetherion.items.api.ItemFactoryAccessImpl(customItem);
        de.aetherion.core.api.AetherServices.registerItems(itemFactoryAccess);
        getServer().getPluginManager().registerEvents(new PersistenceFlushListener(this), this);
        gearTrader = new de.aetherion.items.economy.GearTraderService(this, itemValues, coins, customItem);
        fishShop = new de.aetherion.items.economy.FishShopService(coins, customItem);
        fence = new de.aetherion.items.economy.FenceService(this, itemValues, coins, customItem);
        liquidator = new de.aetherion.items.economy.LiquidatorService(this, itemValues, coins, shards);
        AetherionStorage aetherionStorage = new AetherionStorage(this);
        de.aetherion.items.world.AnimalZoneService animalZones =
                new de.aetherion.items.world.AnimalZoneService(this);
        mobZones = new de.aetherion.items.world.MobZoneService(this);
        de.aetherion.items.world.PetHabitatZoneService petHabitats =
                new de.aetherion.items.world.PetHabitatZoneService(this);
        areas = new de.aetherion.items.world.AreaService(this);
        // where a player is, for friends and party mates on other servers (Core Presence, 2026-12-17)
        try {
            de.aetherion.core.social.Presence.areaNamer(p -> areas.nameAt(p.getLocation()));
        } catch (LinkageError ignored) {
            // an older Core: the friend notes name the server only
        }
        getServer().getScheduler().runTaskTimer(this, this::ambienceBeds, 60L, 20L);
        de.aetherion.items.world.ColosseumArena.ensureArea(this, areas);
        if (getCommand("place") != null) {
            de.aetherion.items.command.PlaceCommand placeCommand = new de.aetherion.items.command.PlaceCommand(areas);
            getCommand("place").setExecutor(placeCommand);
            getCommand("place").setTabCompleter(placeCommand);
        }
        worldMaps = new de.aetherion.items.world.WorldMapService(this);
        cryptHolograms = new de.aetherion.items.world.CryptHologramService(this);
        buildingBanners = new de.aetherion.items.world.BuildingBannerService(this);
        devMenu = new de.aetherion.items.menu.dev.DevMenu(
                customItem, aetherionStorage, animalZones, mobZones, petHabitats,
                areas, worldMaps, cryptHolograms, buildingBanners);
        testArena = new de.aetherion.items.world.TestArenaService(this);
        new de.aetherion.items.world.TestArenaGuard(this, testArena);
        new de.aetherion.items.world.ShabbyMineGuard(this);
        new de.aetherion.items.world.NaturalSpawnGuard(this);
        // land animals on the main island's world come only from us (pens, pets, bosses, the Farming events)
        de.aetherion.items.world.LandAnimals.start(this);
        de.aetherion.items.world.AnimalPens animalPens = new de.aetherion.items.world.AnimalPens(this);
        // a few herds where the island's island.json puts them, kept only near players (round islewalk)
        startSafely("Island fauna", () -> de.aetherion.items.world.IslandFauna.start(this));
        if (getCommand("handbook") != null) {
            de.aetherion.items.menu.HandbookBook handbook = new de.aetherion.items.menu.HandbookBook();
            getCommand("handbook").setExecutor(handbook);
            getCommand("handbook").setTabCompleter(handbook);
        }
        if (getCommand("aepen") != null) {
            getCommand("aepen").setExecutor(animalPens);
        }
        // No boot preload: the test arena world is made on first use, so backends stay free of it.
        new de.aetherion.items.listener.HungerListener(this);

        RecipeRegistry recipes = new RecipeRegistry(recipeManager, customItem);
        recipes.registerAll();

        recipeService = new BukkitRecipeService(this, recipeManager);
        recipeService.registerAll();

        // Catch spheres need AetherMobs for the real item — retry once plugins are up.
        getServer().getScheduler().runTaskLater(this, () -> {
            recipes.registerCatchSpheres();
            if (recipeService != null) {
                recipeService.registerAll();
                for (org.bukkit.entity.Player online : getServer().getOnlinePlayers()) {
                    recipeService.discoverFor(online);
                }
            }
        }, 40L);

        getServer().getPluginManager().registerEvents(
                new CraftingListener(itemManager, recipeManager, recipeService, storageInventory, recipeUnlocks),
                this
        );

        getCommand("aetheriontest").setExecutor(new AetherionCommand(customItem));
        getCommand("aetherionitems").setExecutor(new AetherionCommand(customItem));
        if (getCommand("devmenu") != null) {
            getCommand("devmenu").setExecutor((sender, command, label, args) -> {
                // Console / rcon only: "devmenu wipe <name|uuid>" = the DEV menu's Full Player Wipe, without the menu.
                if (!(sender instanceof Player) && args.length == 2 && args[0].equalsIgnoreCase("wipe")) {
                    org.bukkit.OfflinePlayer who = getServer().getPlayerExact(args[1]);
                    if (who == null) {
                        who = getServer().getOfflinePlayerIfCached(args[1]);
                    }
                    java.util.UUID id = who != null ? who.getUniqueId() : null;
                    if (id == null) {
                        try {
                            id = java.util.UUID.fromString(args[1]);
                        } catch (IllegalArgumentException notUuid) {
                            sender.sendMessage("Wipe: " + args[1] + " never joined this server. Give the UUID instead.");
                            return true;
                        }
                    }
                    de.aetherion.items.menu.dev.PlayerWipeService.Result done =
                            de.aetherion.items.menu.dev.PlayerWipeService.wipe(this, id, null);
                    sender.sendMessage("Wiped " + done.name() + " (" + id + ")" + (done.kicked() ? ", kicked" : "")
                            + ": " + String.join(", ", done.cleared()));
                    return true;
                }
                if (sender instanceof Player player) {
                    if (devMenu == null || !de.aetherion.items.menu.dev.DevMenu.canUse(player)) {
                        sender.sendMessage("§cDEV only.");
                        return true;
                    }
                    if (args.length > 0) {
                        devMenu.openSearch(player, String.join(" ", args));
                        return true;
                    }
                    devMenu.open(player);
                }
                return true;
            });
        }

        registerCombatListeners();
        registerWorldFeatureListeners(animalZones, petHabitats);
        registerEconomyListeners();
        registerFarmStations();
        registerHarvestListeners();
        registerProgressionAndSocial();
        registerStorageAndLoadout(aetherionStorage);
        registerMenusAndPlayerCommands();
        registerIntegrations();

        try { de.aetherion.items.combat.system.CombatSystem.enable(this); } catch (Throwable t) { getLogger().log(java.util.logging.Level.WARNING, "Combat kit failed to start; AetherionItems keeps running without it", t); }
        // A-13: after the combat kit, so the Echo Blade reads the hit with the light-swing cut already applied.
        if (testGear != null) {
            getServer().getPluginManager().registerEvents(testGear.echoAfterCombatKit(), this);
        }

        getLogger().info("AetherionItems enabled!");
        getLogger().info("Registered Aetherion recipes: " + recipeManager.getRecipeCount());
    }

    /**
     * Starts a side feature. If it throws, the error is logged and the rest of the plugin keeps starting:
     * a broken prop or minigame must not take items, combat and the economy down with it.
     */
    private void startSafely(String feature, Runnable start) {
        try {
            start.run();
        } catch (RuntimeException | LinkageError failure) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "[Startup] " + feature + " failed to start; AetherionItems keeps running without it.", failure);
        }
    }

    /** Combat / unique gear listeners. Order matches the former inline onEnable block. */
    private void registerCombatListeners() {
        getServer().getPluginManager().registerEvents(new AnvilBoosterListener(itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.menu.BoosterSocketMenu(itemManager), this);
        PvpGuardListener pvpGuard = new PvpGuardListener(this);
        getServer().getPluginManager().registerEvents(pvpGuard, this);
        pvpGuard.applyToLoadedWorlds();
        getServer().getPluginManager().registerEvents(new DamageListener(itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.WildlifeCombatListener(), this);
        getServer().getPluginManager().registerEvents(de.aetherion.items.combat.DamageNumbers.create(), this);

        ShortbowListener shortbowListener = new ShortbowListener(itemManager);
        getServer().getPluginManager().registerEvents(shortbowListener, this);
        getServer().getScheduler().runTaskTimer(this, shortbowListener, 1L, 1L);

        // the Lullbreaker (gun.yml): scatter from the hip, a rifle at the eye
        de.aetherion.items.gun.GunService gunService = new de.aetherion.items.gun.GunService(this, itemManager);
        gunService.start();
        getLogger().info(gunService.proof());

        LongbowListener longbowListener = new LongbowListener(itemManager);
        getServer().getPluginManager().registerEvents(longbowListener, this);
        getServer().getScheduler().runTaskTimer(this, longbowListener::tick, 1L, 1L);

        getServer().getPluginManager().registerEvents(new AetherbladeListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new BridgedAxeListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new WarpedBladeListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.GravwellCleaverListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.AshenKatanaListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.SeraphineGearListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.PortalGunPortals(this), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.GrapplingHookListener(this), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.SkyreaverSpoolsListener(this), this);
        T2UniqueListener t2Uniques = new T2UniqueListener(itemManager);
        getServer().getPluginManager().registerEvents(t2Uniques, this);
        getServer().getScheduler().runTaskTimer(this, t2Uniques, 10L, 10L);
        testGear = new de.aetherion.items.listener.TestGearListener(this, itemManager);
        getServer().getPluginManager().registerEvents(testGear, this);
        new SquidsBootListener(this, itemManager);
        getServer().getPluginManager().registerEvents(new AetherionSetListener(this, itemManager), this);
        new VoidStickListener(this, itemManager);
        new de.aetherion.items.listener.WorldEaterGearListener(this, itemManager);
        new de.aetherion.items.listener.HeliosGearListener(this, itemManager);
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.listener.HollowSunSetListener(this, itemManager), this);
        new WandListener(this, itemManager);
        new de.aetherion.items.listener.HealerSetListener(this, itemManager);
        deepService = new de.aetherion.items.dungeon.DeepService(this, itemManager, customItem);
        getServer().getPluginManager().registerEvents(new CrossbowListener(itemManager), this);
    }

    private void registerWorldFeatureListeners(
            de.aetherion.items.world.AnimalZoneService animalZones,
            de.aetherion.items.world.PetHabitatZoneService petHabitats
    ) {
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.AnimalAnchorListener(animalZones),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.MobAnchorListener(mobZones, areas),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.PetHabitatAnchorListener(petHabitats),
                this
        );
        new de.aetherion.items.world.BorderlandsRiteService(this, mobZones);
        startSafely("Borderlands ground", () -> de.aetherion.items.world.BorderlandsGround.start(this, mobZones));
        new de.aetherion.items.world.BorderlandsSalvage(this, mobZones);
        startSafely("Story props", () -> de.aetherion.items.story.StoryProps.load(this));
        startSafely("Patrol wrecks", () -> patrolWrecks = new de.aetherion.items.world.PatrolWrecks(this, mobZones));
        new de.aetherion.items.world.SpiritCatcher(this, mobZones);
        startSafely("Hollow life", () -> new de.aetherion.items.world.HollowLife(this));
        startSafely("Scifi command", () -> de.aetherion.items.world.ScifiCommand.register(this));
        startSafely("Exile rifts", () -> exileRifts = new de.aetherion.items.world.ExileRifts(this));
        startSafely("Story sites", () -> storySites = new de.aetherion.items.story.StorySites(this, mobZones));
        startSafely("Exile gates", () -> de.aetherion.items.story.ExileGates.start(this));
        startSafely("Colosseum gate", () -> new de.aetherion.items.world.ColosseumGateService(this));
        startSafely("Colosseum escort", () -> new de.aetherion.items.world.ColosseumEscortService(this));
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.NpcRemoverListener(),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.AreaListener(areas),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.WorldMapListener(worldMaps),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.CryptHologramListener(cryptHolograms),
                this
        );
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.BuildingBannerListener(buildingBanners),
                this
        );
        startSafely("Crypt discovery", () -> new de.aetherion.items.world.CryptDiscoverListener(this, mobZones));
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.world.MarkerVisibilityListener(areas, animalZones, mobZones, petHabitats),
                this
        );
        de.aetherion.items.item.LoreLocale.load(this);
        new de.aetherion.items.item.GearTooltip(this, itemManager);
        new de.aetherion.items.item.ArmorLooks(this);
        loreLocaleListener = new de.aetherion.items.item.LoreLocaleListener(this, itemManager);
        startSafely("Wildlife looks", () -> de.aetherion.items.world.WildlifeLooks.register(this));
        startSafely("Monster bodies", () -> de.aetherion.items.world.MonsterLooks.register(this));
        de.aetherion.items.world.BorderlandsLightPass.schedule(this);
    }

    private void registerEconomyListeners() {
        getServer().getPluginManager().registerEvents(new PickupDropsListener(itemValues), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.AutoPickupListener(this), this);
        getServer().getPluginManager().registerEvents(trader, this);
        getServer().getPluginManager().registerEvents(gearTrader, this);
        getServer().getPluginManager().registerEvents(fishShop, this);
        getServer().getPluginManager().registerEvents(fence, this);
        getServer().getPluginManager().registerEvents(liquidator, this);
        // Service desks are living quest NPCs; villager bodies from older builds become people where they stood.
        startSafely("Service NPCs", () -> new de.aetherion.items.economy.ServiceNpcs(this));
        getServer().getPluginManager().registerEvents(market, this);
        getServer().getPluginManager().registerEvents(casino, this);
        startSafely("Casino slot cabinets", () ->
                getServer().getPluginManager().registerEvents(new de.aetherion.items.casino.CasinoCabinet(), this));
        startSafely("Casino roulette tables", () ->
                getServer().getPluginManager().registerEvents(new de.aetherion.items.casino.RouletteCabinet(), this));
        // Lucky Vince's machines where the island's island.json puts them (round islewalk); no file, no machines
        startSafely("Island casino", () -> de.aetherion.items.casino.IslandCasino.start(this));
    }

    private void registerFarmStations() {
        startSafely("Millstone", () -> {
            millstoneRitual = new de.aetherion.items.farm.MillstoneRitual(this);
            getServer().getPluginManager().registerEvents(
                    new de.aetherion.items.farm.MillstoneCabinet(this, millstoneRitual), this);
        });
        startSafely("Ambient props", () -> ambientProps = new de.aetherion.items.dev.prop.AmbientProps(this));
        startSafely("Millstone windmill", () ->
                getServer().getPluginManager().registerEvents(new de.aetherion.items.farm.MillstoneWindmill(this), this));
        startSafely("Millstone tools", () ->
                getServer().getPluginManager().registerEvents(new de.aetherion.items.farm.MillstoneListener(), this));
        startSafely("Root cellar", () ->
                getServer().getPluginManager().registerEvents(new de.aetherion.items.farm.RootCellarListener(), this));
        startSafely("Market stall", () ->
                getServer().getPluginManager().registerEvents(new de.aetherion.items.farm.MarketStallListener(), this));
        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.menu.dev.DevMenuListener(devMenu),
                this
        );
    }

    private void registerHarvestListeners() {
        harvestListener = new HarvestListener(itemManager);
        harvestAccess = new de.aetherion.items.api.HarvestAccessImpl(harvestListener);
        de.aetherion.core.api.AetherServices.registerHarvest(harvestAccess);
        getServer().getPluginManager().registerEvents(harvestListener, this);
        oreTrollListener = new de.aetherion.items.mining.OreTrollListener(this, itemManager);
        getServer().getPluginManager().registerEvents(oreTrollListener, this);
        koboldListener = new de.aetherion.items.mining.KoboldListener(this);
        getServer().getPluginManager().registerEvents(koboldListener, this);
        getLogger().info("[Proof] Kobold: " + (getConfig().getBoolean("kobold.enabled", true) ? "on" : "off")
                + ", from y " + getConfig().getInt("kobold.top-y", -20) + " down, chance "
                + getConfig().getDouble("kobold.chance", 0.012) + " per ore");
        surveyorGui = new de.aetherion.items.blueprint.SurveyorGui(this);
        getServer().getPluginManager().registerEvents(surveyorGui, this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.VeinSiphonListener(this, itemManager), this);
        blueprintForgeStation = new de.aetherion.items.blueprint.BlueprintForgeStation(this);
        blueprintForgeRitual = new de.aetherion.items.blueprint.BlueprintForgeRitual(this, blueprintForgeStation);
        getServer().getPluginManager().registerEvents(blueprintForgeRitual, this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.blueprint.BlueprintForgeListener(), this);

        getServer().getPluginManager().registerEvents(new EmeraldSpreadListener(itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.CropHarvestListener(itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.FishingListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.PocketForgeListener(this, itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.EstateLiquidatorListener(this, itemManager, coins), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.JoinWelcomeListener(this), this);
        new de.aetherion.items.listener.DivingGearListener(this, itemManager);
    }

    private void registerProgressionAndSocial() {
        healthListener = new HealthListener(this, itemManager);
        getServer().getPluginManager().registerEvents(healthListener, this);
        try {
            displayVfx = new de.aetherion.items.hud.DisplayVfx(this);
            displayVfx.sweep();
            de.aetherion.core.api.Vfx.register(displayVfx);
            de.aetherion.items.hud.WeaponVfx.install(displayVfx);
            getLogger().info("[Proof] " + de.aetherion.items.hud.WeaponVfx.proof());
            hudCarrier = new de.aetherion.items.hud.HudCarrier(() -> getConfig().getBoolean("hud.pack-glyphs", true)
                    && !"classic".equalsIgnoreCase(getConfig().getString("hud.layout", "panel")));
            getServer().getPluginManager().registerEvents(hudCarrier, this);
            healthListener.hud().panelPainter(
                    new de.aetherion.items.hud.StatusPanel(this, new de.aetherion.items.hud.RadarHud(
                            de.aetherion.items.hud.MiniMap.load(getResource("minimaps.json"), getLogger())), hudCarrier));
        } catch (Throwable t) {
            getLogger().log(java.util.logging.Level.WARNING, "Status panel / VFX failed to start, classic HUD stays", t);
        }
        if (skills != null) {
            skills.setHealthListener(healthListener);
        }

        getServer().getPluginManager().registerEvents(
                new de.aetherion.items.listener.ProgressionEffects(this, itemManager, healthListener),
                this
        );

        getServer().getPluginManager().registerEvents(new ItemProtectionListener(itemManager), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.CharmQuickSwap(itemManager), this);
        // the Stash (2026-12-15, in place of the sacks): a shelf for every resource, and what a full bag could not
        // take waits there too (Journal › Character › Stash, /stash)
        stash = new de.aetherion.items.stash.StashService(this);
        stash.start();
        stashMenu = new de.aetherion.items.stash.StashMenu(this, stash);
        getServer().getPluginManager().registerEvents(stashMenu, this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.stash.StashListener(this, stash), this);
        // another backend wiped a player: this server forgets them before their next login here
        de.aetherion.items.menu.dev.PlayerWipeService.arm(this);
        if (getCommand("stash") != null) {
            getCommand("stash").setExecutor(stashMenu);
        }
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.ChatFormatListener(this), this);
        getServer().getPluginManager().registerEvents(new de.aetherion.items.social.PlayerSocialListener(this), this);
        de.aetherion.core.social.PartyCommand partyCommand = new de.aetherion.core.social.PartyCommand(party);
        if (getCommand("party") != null) {
            getCommand("party").setExecutor(partyCommand);
            getCommand("party").setTabCompleter(partyCommand);
        }
    }

    private void registerStorageAndLoadout(AetherionStorage aetherionStorage) {
        storageListener = new StorageListener(aetherionStorage, storageInventory);
        getServer().getPluginManager().registerEvents(storageListener, this);

        loadoutListener = new LoadoutListener();
        getServer().getPluginManager().registerEvents(loadoutListener, this);
    }

    private void registerMenusAndPlayerCommands() {
        recipeBookGUI = new RecipeBookGUI(recipeManager);
        codex = new CodexService(this);
        manager = new AetherionManager(
                itemManager,
                recipeBookGUI,
                storageInventory,
                new BestiaryGUI(codex),
                new CollectionGUI(codex),
                new de.aetherion.items.codex.DungeonJournalGUI(codex)
        );
        getServer().getPluginManager().registerEvents(new CodexListener(codex), this);
        // P1 Signatures: stamp pre-stamp isle finds (crystal / prize / trophy) with their Items id.
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.SignatureListener(this), this);
        de.aetherion.items.codex.BossJournalListener.register(this, codex);
        // Codex overhaul: one router for every Codex page, milestone perks, /codex /collection /bestiary.
        getServer().getPluginManager().registerEvents(new de.aetherion.items.codex.CodexMenus(), this);
        de.aetherion.items.manager.ActiveEquipmentStats.registerProvider(
                new de.aetherion.items.codex.CodexPerks(codex, getConfig().getBoolean("codex-perks", true)));
        de.aetherion.items.codex.CodexCommand codexCommand = new de.aetherion.items.codex.CodexCommand();
        for (String name : new String[] {"codex", "collection", "bestiary"}) {
            if (getCommand(name) != null) {
                getCommand(name).setExecutor(codexCommand);
                getCommand(name).setTabCompleter(codexCommand);
            }
        }
        de.aetherion.items.listener.CoreShardDropListener.register(this);
        // A-58: Sakuragi Jinsai pays (coins, journal, Blossom Blade chance) where SamuraiBoss runs.
        de.aetherion.items.listener.SamuraiVictoryRewards.register(this);
        getServer().getPluginManager().registerEvents(new AetherionManagerListener(manager), this);
        getServer().getScheduler().runTask(this, this::hookPetMenu);
        getServer().getScheduler().runTaskLater(this, this::hookPetMenu, 20L);

        getCommand("atrecipes").setExecutor(new RecipeCommand(recipeBookGUI));
        if (getCommand("guide") != null) {
            GuideCommand guide = new GuideCommand(this);
            getCommand("guide").setExecutor(guide);
            getCommand("guide").setTabCompleter(guide);
        }
        de.aetherion.items.world.AshenVoidArena ashenVoidArena =
                new de.aetherion.items.world.AshenVoidArena(this);
        if (getCommand("ashenvoid") != null) {
            de.aetherion.items.command.AshenVoidCommand ashenCmd =
                    new de.aetherion.items.command.AshenVoidCommand(ashenVoidArena);
            getCommand("ashenvoid").setExecutor(ashenCmd);
            getCommand("ashenvoid").setTabCompleter(ashenCmd);
        }
        getCommand("aetherion").setExecutor((sender, command, label, args) -> {
            if (sender instanceof Player player) {
                manager.open(player);
            }
            return true;
        });
        if (getCommand("bazaar") != null) {
            getCommand("bazaar").setExecutor((sender, command, label, args) -> {
                if (sender instanceof Player player && market != null) {
                    if (progress != null && !progress.bazaar(player)) {
                        player.sendMessage(progress.hint(player, de.aetherion.items.progress.ProgressionService.Flag.TRADER));
                        return true;
                    }
                    market.openBazaar(player);
                }
                return true;
            });
        }
        if (getCommand("ah") != null) {
            getCommand("ah").setExecutor((sender, command, label, args) -> {
                if (sender instanceof Player player && market != null) {
                    if (progress != null && !progress.auction(player)) {
                        player.sendMessage(progress.hint(player, de.aetherion.items.progress.ProgressionService.Flag.TRADER));
                        return true;
                    }
                    market.openAuction(player);
                }
                return true;
            });
        }
        if (getCommand("trades") != null) {
            getCommand("trades").setExecutor((sender, command, label, args) -> {
                if (sender instanceof Player player && trader != null) {
                    if (de.aetherion.items.farming.Crops.isDungeonWorld(player.getWorld())) {
                        player.sendMessage("§cTrading is disabled inside dungeons.");
                        return true;
                    }
                    trader.open(player);
                }
                return true;
            });
        }
        if (getCommand("gamble") != null) {
            de.aetherion.items.command.GambleCommand gambleCommand =
                    new de.aetherion.items.command.GambleCommand(casino);
            getCommand("gamble").setExecutor(gambleCommand);
            getCommand("gamble").setTabCompleter(gambleCommand);
        }
        getServer().getPluginManager().registerEvents(
                new RecipeBookListener(recipeBookGUI, itemManager),
                this
        );
        getServer().getPluginManager().registerEvents(new de.aetherion.items.listener.MenuCollectGuard(), this);
    }

    private void registerIntegrations() {
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new de.aetherion.items.placeholder.CoinPlaceholderExpansion(this, coins).register();
            getLogger().info("PlaceholderAPI coin placeholders registered.");
        }
        ranks = de.aetherion.items.rank.RankBadgeService.apply(this);
        // the hub has no Items: it reads each player's badges from the shared folder for its chat
        de.aetherion.items.rank.BadgeShare.start(this, ranks);

        discordGuide = new de.aetherion.items.guide.DiscordGuideHook(this);
        // DiscordSRV JDA may not be ready at enable — retry a few times
        getServer().getScheduler().runTaskLater(this, discordGuide::tryHook, 40L);
        getServer().getScheduler().runTaskLater(this, discordGuide::tryHook, 100L);
    }

    @Override
    public void onDisable() {
        if (deepService != null) {
            try { deepService.shutdown(); } catch (Throwable ignored) { }
            deepService = null;
        }
        try { de.aetherion.items.story.ExileGates.stop(); } catch (Throwable ignored) { }
        try { de.aetherion.items.world.IslandFauna.stop(); } catch (Throwable ignored) { }
        if (storySites != null) {
            try { storySites.shutdown(); } catch (Throwable ignored) { }
            storySites = null;
        }
        if (exileRifts != null) {
            try { exileRifts.shutdown(); } catch (Throwable ignored) { }
            exileRifts = null;
        }
        if (patrolWrecks != null) {
            try { patrolWrecks.clear(); } catch (Throwable ignored) { }
        }
        if (koboldListener != null) {
            try { koboldListener.shutdown(); } catch (Throwable ignored) { }
        }
        if (oreTrollListener != null) {
            try { oreTrollListener.shutdown(); } catch (Throwable ignored) { }
        }
        if (stash != null) {
            stash.stop();
            stash = null;
        }
        if (hudCarrier != null) {
            try { hudCarrier.shutdown(); } catch (Throwable ignored) { }
            hudCarrier = null;
        }
        if (displayVfx != null) {
            de.aetherion.items.hud.WeaponVfx.install(null);
            de.aetherion.core.api.Vfx.unregister(displayVfx);
            try { displayVfx.sweep(); } catch (Throwable ignored) { }
            displayVfx = null;
        }
        try { de.aetherion.items.combat.system.CombatSystem.disable(); } catch (Throwable t) { getLogger().log(java.util.logging.Level.WARNING, "Combat kit shutdown failed", t); }
        if (loreLocaleListener != null) {
            loreLocaleListener.shutdown();
            loreLocaleListener = null;
        }
        de.aetherion.items.item.LoreLocale.shutdown();
        if (healthListener != null) {
            // Hub / Fishing fall back to plain ActionBars until the HUD painter is back.
            de.aetherion.core.api.ActionBarLane.unregister(healthListener.hud());
            // Cards and the focus element fall back to boss bars (Core's HudTop / HudFocus).
            de.aetherion.core.api.HudCanvas.unregister(healthListener.hud());
        }
        de.aetherion.items.listener.AshenKatanaListener.shutdown();
        de.aetherion.items.listener.GrapplingHookListener.shutdown();
        de.aetherion.items.listener.SeraphineGearListener.clearAll();
        de.aetherion.items.listener.HollowSunSetListener.shutdown();
        de.aetherion.items.listener.StormcallerTempest.shutdown();
        de.aetherion.items.listener.ResonanceScytheWave.shutdown();
        de.aetherion.items.listener.CycloneRodTempest.shutdown();
        de.aetherion.items.listener.JudgmentVerdict.shutdown();
        de.aetherion.items.listener.EchoBladeAfterimage.shutdown();
        de.aetherion.items.listener.ShortbowListener.shutdown();
        de.aetherion.items.gun.GunService.shutdown();
        de.aetherion.items.listener.VesperBellBasilica.shutdown();
        de.aetherion.items.listener.DeepsongLeviathan.shutdown();
        de.aetherion.items.listener.TerminusEdge.shutdown();
        de.aetherion.items.listener.PortalGunPortals.shutdown();
        de.aetherion.items.listener.GrapplingHookListener.shutdown();
        de.aetherion.items.listener.SkyreaverSpoolsListener.shutdown();
        // Close open GUIs so AH/Bazaar/trade holders return or persist items
        // before YAML flush. Server is stopping; this is not a gameplay change.
        for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
            if (market != null) {
                market.closeOpenGuis(player);
            }
            player.closeInventory();
        }
        if (discordGuide != null) {
            discordGuide.unhook();
        }
        // Prevent StatProvider stacking across soft reloads (SPEED / pets / skills).
        de.aetherion.items.manager.ActiveEquipmentStats.clearProviders();
        de.aetherion.items.manager.EquippedGear.clear();
        if (progress != null) {
            progress.save();
        }
        if (recipeUnlocks != null) {
            recipeUnlocks.save();
        }
        if (blueprintUnlocks != null) {
            blueprintUnlocks.save();
        }
        if (blueprintForgeRitual != null) {
            blueprintForgeRitual.shutdown();
        }
        if (millstoneRitual != null) {
            millstoneRitual.shutdown();
        }
        if (codex != null) {
            codex.save();
        }
        de.aetherion.items.menu.dev.DevSkillTreeTools.register(null);
        if (oreSight != null) {
            try { oreSight.stop(); } catch (Throwable ignored) { }
            oreSight = null;
        }
        if (airLane != null) {
            try { airLane.shutdown(); } catch (Throwable ignored) { }
            airLane = null;
        }
        if (skills != null) {
            skills.save();
        }
        if (storageInventory != null) {
            storageInventory.saveAll();
        }
        if (shards != null) {
            shards.save();
        }
        if (xpBoost != null) {
            xpBoost.save();
        }
        if (coins != null) {
            coins.save();
        }
        if (areas != null) {
            areas.save();
        }
        if (market != null) {
            market.save();
        }
        if (ranks != null) {
            ranks.flush();
        }
        if (recipeService != null) {
            recipeService.unregisterAll();
        }
        if (party != null) {
            de.aetherion.core.api.AetherServices.clearParty(party);
        }
        if (progressAccess != null) {
            de.aetherion.core.api.AetherServices.clearProgress(progressAccess);
            progressAccess = null;
        }
        if (coins != null) {
            de.aetherion.core.api.AetherServices.clearCoins(coins);
        }
        if (itemFactoryAccess != null) {
            de.aetherion.core.api.AetherServices.clearItems(itemFactoryAccess);
            itemFactoryAccess = null;
        }
        if (harvestAccess != null) {
            de.aetherion.core.api.AetherServices.clearHarvest(harvestAccess);
            harvestAccess = null;
        }

        getLogger().info("AetherionItems disabled!");
    }

    public static AetherionItems getInstance() {
        return instance;
    }

    public de.aetherion.items.blueprint.BlueprintForgeRitual getBlueprintForgeRitual() {
        return blueprintForgeRitual;
    }

    public de.aetherion.items.farm.MillstoneRitual getMillstoneRitual() {
        return millstoneRitual;
    }

    public de.aetherion.items.blueprint.BlueprintForgeStation getBlueprintForgeStation() {
        return blueprintForgeStation;
    }

    private de.aetherion.items.stash.StashService stash;
    private de.aetherion.items.stash.StashMenu stashMenu;

    /** The Stash: shelves, switches and what waits for a full bag (null while the plugin is off). */
    public de.aetherion.items.stash.StashService stash() {
        return stash;
    }

    public de.aetherion.items.stash.StashMenu stashMenu() {
        return stashMenu;
    }

    public ItemManager getItemManager() {
        return itemManager;
    }

    public RecipeManager getRecipeManager() {
        return recipeManager;
    }

    public BukkitRecipeService getRecipeService() {
        return recipeService;
    }

    public void registerRecipe(RecipeDefinition definition) {
        if (definition == null || recipeManager == null || recipeService == null) {
            return;
        }

        if (!recipeManager.hasRecipe(definition.getId())) {
            recipeManager.register(definition);
        }

        recipeService.register(definition);
    }

    public RecipeBookGUI getRecipeBookGUI() {
        return recipeBookGUI;
    }

    public StorageInventory getStorageInventory() {
        return storageInventory;
    }

    public StorageListener getStorageListener() {
        return storageListener;
    }

    public LoadoutListener getLoadoutListener() {
        return loadoutListener;
    }

    public AetherionManager getManager() {
        return manager;
    }

    public void setPetMenuOpener(Consumer<Player> opener) {
        if (manager != null) {
            manager.setPetMenuOpener(opener);
        }
    }

    private void hookPetMenu() {
        var mobs = getServer().getPluginManager().getPlugin("AetherMobs");
        if (mobs == null || !mobs.isEnabled()) {
            return;
        }
        try {
            Object menu = mobs.getClass().getMethod("getPetMenu").invoke(mobs);
            if (menu == null) {
                return;
            }
            java.lang.reflect.Method open = menu.getClass().getMethod("open", Player.class);
            setPetMenuOpener(player -> {
                try {
                    open.invoke(menu, player);
                } catch (Exception ignored) {
                    player.performCommand("pets");
                }
            });
        } catch (Exception ignored) {
        }
    }

    public HealthListener getHealthListener() {
        return healthListener;
    }

    public de.aetherion.items.menu.dev.DevMenu getDevMenu() {
        return devMenu;
    }

    public de.aetherion.items.world.TestArenaService testArena() {
        return testArena;
    }

    public HarvestListener getHarvestListener() {
        return harvestListener;
    }

    /** @deprecated use {@link #getHarvestListener()} or {@link de.aetherion.core.api.AetherServices#harvest()}. */
    @Deprecated
    public HarvestListener getMiningListener() {
        return harvestListener;
    }

    public de.aetherion.items.mining.OreTrollListener getOreTrollListener() {
        return oreTrollListener;
    }

    public de.aetherion.items.mining.KoboldListener getKoboldListener() {
        return koboldListener;
    }

    public de.aetherion.items.blueprint.SurveyorGui getSurveyorGui() {
        return surveyorGui;
    }

    public CodexService getCodex() {
        return codex;
    }

    public de.aetherion.items.dev.prop.AmbientProps ambientProps() {
        return ambientProps;
    }

    public CustomItem getCustomItem() {
        return customItem;
    }

    public de.aetherion.items.progress.ProgressionService progress() {
        return progress;
    }

    public de.aetherion.items.recipe.RecipeUnlockService recipeUnlocks() {
        return recipeUnlocks;
    }

    public de.aetherion.items.blueprint.BlueprintUnlockService blueprintUnlocks() {
        return blueprintUnlocks;
    }

    public de.aetherion.items.economy.ItemValueService getItemValues() {
        return itemValues;
    }

    public de.aetherion.items.economy.CoinService getCoins() {
        return coins;
    }

    public de.aetherion.items.economy.ShardService getShards() {
        return shards;
    }

    public de.aetherion.items.shop.ShardShopMenu getShardShop() {
        return shardShop;
    }

    public de.aetherion.items.economy.FishShopService getFishShop() {
        return fishShop;
    }

    public de.aetherion.items.shop.XpBoosterService xpBoost() {
        return xpBoost;
    }

    public de.aetherion.items.skill.AetherionXpBarSync xpBarSync() {
        return xpBarSync;
    }

    public de.aetherion.core.social.PartyService party() {
        return party;
    }

    public de.aetherion.items.skill.SkillService getSkills() {
        return skills;
    }

    /** Journal › Skills and the skill trees. */
    public de.aetherion.items.skill.tree.SkillPages getSkillPages() {
        return skillPages;
    }

    public de.aetherion.items.rank.RankBadgeService ranks() {
        return ranks;
    }

    public de.aetherion.items.economy.TraderService getTrader() {
        return trader;
    }

    public de.aetherion.items.economy.GearTraderService getGearTrader() {
        return gearTrader;
    }

    public de.aetherion.items.economy.FenceService getFence() {
        return fence;
    }

    public de.aetherion.items.economy.LiquidatorService getLiquidator() {
        return liquidator;
    }

    public de.aetherion.items.casino.CasinoService getCasino() {
        return casino;
    }

    public de.aetherion.items.economy.MarketService getMarket() {
        return market;
    }

    /** The Exile's and the Borderlands' own ambience (amb.* recordings). */
    private void ambienceBeds() {
        for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
            String bed = null;
            if (player.getWorld().getName().equals("aetherion_exile")) {
                bed = "amb.exile";
            } else if (areas != null
                    && areas.typeAt(player.getLocation()) == de.aetherion.items.world.AreaType.BORDERLANDS
                    && player.getLocation().getY() > de.aetherion.items.world.MobZoneService.CRYPT_CEILING_Y) {
                bed = "amb.borderlands";
            }
            de.aetherion.core.api.AmbienceBed.tick("items", player, bed);
        }
    }

    public de.aetherion.items.world.AreaService getAreas() {
        return areas;
    }

    public de.aetherion.items.world.MobZoneService getMobZones() {
        return mobZones;
    }

    public de.aetherion.items.world.WorldMapService getWorldMaps() {
        return worldMaps;
    }

    public de.aetherion.items.world.CryptHologramService getCryptHolograms() {
        return cryptHolograms;
    }

    public de.aetherion.items.world.BuildingBannerService getBuildingBanners() {
        return buildingBanners;
    }
}
