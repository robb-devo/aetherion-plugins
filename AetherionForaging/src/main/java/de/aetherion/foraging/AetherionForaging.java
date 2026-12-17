package de.aetherion.foraging;

import de.aetherion.foraging.command.ForageCommand;
import de.aetherion.foraging.habitat.ForageHabitatService;
import de.aetherion.foraging.island.ForageDisplayGuard;
import de.aetherion.foraging.npc.IsleGuideFancyListener;
import de.aetherion.foraging.npc.IsleGuideNpc;
import de.aetherion.foraging.ritual.GroveRitualService;
import de.aetherion.foraging.weather.IsleWeatherService;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class AetherionForaging extends JavaPlugin {

    private static AetherionForaging instance;
    private ForagingListener listener;
    private ForageHabitatService habitats;
    private IsleWeatherService weather;
    private GroveRitualService grove;
    private IsleGuideNpc guide;
    private ForageDisplayGuard displays;
    private de.aetherion.core.api.ForageAccess forageAccess;
    private de.aetherion.foraging.isle.ForageIsle isle;

    public static AetherionForaging getInstance() {
        return instance;
    }

    ForagingListener listener() {
        return listener;
    }

    public ForageHabitatService habitats() {
        return habitats;
    }

    public IsleWeatherService weather() {
        return weather;
    }

    public GroveRitualService grove() {
        return grove;
    }

    public IsleGuideNpc guide() {
        return guide;
    }

    /** Foraging Eldervale loops (districts, mastery, finds, cast…). Null while disabled. */
    public de.aetherion.foraging.isle.ForageIsle isle() {
        return isle;
    }

    ForagingHud hud() {
        return listener == null ? null : listener.hud();
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        if (!getConfig().isSet("foraging.force-drop")) {
            getConfig().set("foraging.force-drop", "OAK_LOG");
        }
        if (!getConfig().isSet("fell.zone-size")) {
            getConfig().set("fell.zone-size", 4);
        }
        if (!getConfig().isSet("fell.aim-ticks")) {
            getConfig().set("fell.aim-ticks", 160);
        }
        Bukkit.getPluginManager().registerEvents(new GrownTrees(this), this);
        if (Bukkit.getPluginManager().getPlugin("WorldGuard") != null) {
            Bukkit.getPluginManager().registerEvents(new WorldGuardLogAllow(), this);
        }
        if (getConfig().getBoolean("mode.islands-only", false)) {
            // Island server (2026-11-27): only the fell loop for trees grown on the islands. No Foraging Isle,
            // no rituals, guide, weather, habitat scans or paste commands (no WorldGuard / WorldEdit there).
            ForagingListener foragingListener = new ForagingListener(this);
            this.listener = foragingListener;
            Bukkit.getPluginManager().registerEvents(foragingListener, this);
            Bukkit.getScheduler().runTaskTimer(this, foragingListener::tick, 1L, 1L);
            getLogger().info("AetherionForaging enabled (islands only: trees grown on islands fell with hits).");
            return;
        }
        mergeExtraWoodTypes();
        ensureWeatherAndRitualDefaults();
        saveConfig();
        habitats = new ForageHabitatService(this);
        weather = new IsleWeatherService(this);
        grove = new GroveRitualService(this);
        guide = new IsleGuideNpc(this);
        displays = new ForageDisplayGuard(this);
        IsleGuideFancyListener.register(this, guide);
        ForagingListener foragingListener = new ForagingListener(this);
        this.listener = foragingListener;
        Bukkit.getPluginManager().registerEvents(foragingListener, this);
        Bukkit.getScheduler().runTaskTimer(this, foragingListener::tick, 1L, 1L);

        try {
            isle = new de.aetherion.foraging.isle.ForageIsle(this);
        } catch (RuntimeException | LinkageError ex) {
            getLogger().log(java.util.logging.Level.SEVERE, "Foraging Isle failed to start — the chop loop still runs.", ex);
            isle = null;
        }

        ForageCommand forageCommand = new ForageCommand(this);
        var forageAdmin = getCommand("forageadmin");
        if (forageAdmin != null) {
            forageAdmin.setExecutor(forageCommand);
            forageAdmin.setTabCompleter(forageCommand);
        }

        if (getConfig().getBoolean("forage-isle.auto-scan-if-empty", true)
                && (getConfig().getConfigurationSection("habitats") == null
                || getConfig().getConfigurationSection("habitats").getKeys(false).isEmpty())) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                getLogger().info("Habitats empty — running forage isle surface scan…");
                de.aetherion.foraging.island.ForageIsleScan.run(this, Bukkit.getConsoleSender());
            }, 100L);
        }
        getLogger().info("AetherionForaging enabled!");
        forageAccess = new de.aetherion.foraging.api.ForageAccessImpl(this);
        de.aetherion.core.api.AetherServices.registerForaging(forageAccess);
    }

    private void mergeExtraWoodTypes() {
        var blocks = getConfig().getStringList("foraging.blocks");
        boolean changed = false;
        for (String wood : List.of("BAMBOO_BLOCK")) {
            if (!blocks.contains(wood)) {
                blocks.add(wood);
                changed = true;
            }
        }
        if (changed) {
            getConfig().set("foraging.blocks", blocks);
        }
        if (!getConfig().contains("forage-isle.area-radius")) {
            getConfig().set("forage-isle.area-radius", 120);
        }
        if (!getConfig().contains("hotspots.enabled")) {
            getConfig().set("hotspots.enabled", false);
        }
        if (!getConfig().contains("bait.enabled")) {
            getConfig().set("bait.enabled", false);
        }
    }

    private void ensureWeatherAndRitualDefaults() {
        // Always clamp sense/weather perf knobs — dense isle + TAB was tanking FPS/TPS.
        getConfig().set("habitat-sense.radius", 8);
        getConfig().set("habitat-sense.step", 4);
        getConfig().set("habitat-sense.y-range", 4);
        getConfig().set("habitat-sense.cache-ms", 4000);
        getConfig().set("isle-weather.tick-ticks", 100);
        getConfig().set("isle-weather.reroll-seconds", 120);
        getConfig().set("isle-weather.visuals", false);
        if (!getConfig().contains("isle-weather.enabled")) {
            getConfig().set("isle-weather.enabled", true);
        }
        if (!getConfig().contains("rituals.grove.x") || getConfig().isSet("rituals.rain_grove")) {
            getConfig().set("rituals.enabled", true);
            getConfig().set("rituals.grove.world", getConfig().getString("forage-isle.world", "world"));
            // the rite table prop before the Wayshrine (the isle of 2026-12-17)
            getConfig().set("rituals.grove.x", 619.5);
            getConfig().set("rituals.grove.y", 90.0);
            getConfig().set("rituals.grove.z", -146.5);
            getConfig().set("rituals.grove.reach", 3.5);
            getConfig().set("rituals.buff-seconds", 240);
            getConfig().set("rituals.weather-seconds", 300);
            getConfig().set("rituals.rain_grove", null);
        } else if (!getConfig().contains("rituals.enabled")) {
            getConfig().set("rituals.enabled", true);
        }
        if (!getConfig().contains("isle-guide.placed")) {
            getConfig().set("isle-guide.enabled", true);
            getConfig().set("isle-guide.placed", false);
        }
        if (!getConfig().contains("isle-guide.visibility-distance")) {
            getConfig().set("isle-guide.visibility-distance", 48);
        }
        if (!getConfig().contains("rituals.placed")) {
            getConfig().set("rituals.placed", false);
        }
        saveConfig();
    }

    boolean fellEnabled() {
        return getConfig().getBoolean("fell.enabled", true);
    }

    /** Time to choose where a tree falls (A-51), before Keen Edge and Titan cuts. */
    int fellAimTicks() {
        return Math.max(60, getConfig().getInt("fell.aim-ticks", 160));
    }

    int fellZoneSize() {
        return Math.max(3, Math.min(6, getConfig().getInt("fell.zone-size", 4)));
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            listener.shutdown();
        }
        if (isle != null) {
            isle.shutdown();
            isle = null;
        }
        if (guide != null) {
            guide.shutdown();
        }
        if (displays != null) {
            displays.shutdown();
            displays = null;
        }
        if (forageAccess != null) {
            de.aetherion.core.api.AetherServices.clearForaging(forageAccess);
            forageAccess = null;
        }
        instance = null;
    }
}
