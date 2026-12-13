package de.aetherion.mining;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;

public class AetherionMining extends JavaPlugin {

    private static AetherionMining instance;
    private WorldGuardPlugin worldGuard;
    private de.aetherion.core.api.MiningAccess miningAccess;
    private de.aetherion.mining.isle.MineIsle isle;
    private de.aetherion.mining.lullveins.Lullveins lullveins;

    @Override
    public void onEnable() {
        instance = this;
        worldGuard = WorldGuardPlugin.inst();
        saveDefaultConfig();
        // Additive: merge new default keys (Mining Eldervale) into an existing
        // config.yml without touching values that are already set.
        getConfig().options().copyDefaults(true);
        saveConfig();

        // The mine server (mmo-m) carries mmo-r's config: the Eldervale isle stays on mmo-r. Since 2026-12-13 mmo-m hosts
        // the Lullveins (lullveins.yml host: auto); with the sphere elsewhere, whoever lands on mmo-m goes on to main.
        boolean mineServer = MinesPassThrough.mineServer();
        if (mineServer) {
            de.aetherion.mining.isle.MineWorld.isleAway(this, true);
            getServer().getPluginManager().registerEvents(new MinesPassThrough(this), this);
        }

        // Mining Eldervale first: its break router must see the strike before MiningListener seals it.
        if (getConfig().getBoolean("mine-isle.enabled", true)) {
            try {
                isle = new de.aetherion.mining.isle.MineIsle(this);
                isle.start();
                // Mastery, ledger, forge rep and mine tallies travel with the character. Left registered on disable
                // so Core can still pack a player who is online while the server stops.
                de.aetherion.core.api.AetherServices.registerPlayerData(isle.profiles().part());
                // a wipe on any backend: this server's copy of the profile goes before the player is let in again
                de.aetherion.core.wipe.PlayerWipes.register("mining", id -> {
                    if (isle != null) {
                        isle.wipe(id);
                    }
                });
                PluginCommand mineisle = getCommand("mineisle");
                if (mineisle != null) {
                    de.aetherion.mining.isle.MineCommand isleCommand = new de.aetherion.mining.isle.MineCommand(isle);
                    mineisle.setExecutor(isleCommand);
                    mineisle.setTabCompleter(isleCommand);
                }
                PluginCommand satchel = getCommand("satchel");
                if (satchel != null) {
                    de.aetherion.mining.isle.MineIsle bag = isle;
                    satchel.setExecutor((sender, cmd, label, args) -> {
                        if (sender instanceof org.bukkit.entity.Player player) {
                            bag.satchel().open(player, 0);
                        } else {
                            sender.sendMessage("Players only.");
                        }
                        return true;
                    });
                }
                PluginCommand otto = getCommand("otto");
                if (otto != null) {
                    de.aetherion.mining.isle.MineIsle office = isle;
                    otto.setExecutor((sender, cmd, label, args) -> {
                        if (sender instanceof org.bukkit.entity.Player player) {
                            office.ottoAnywhere(player);
                        } else {
                            sender.sendMessage("Players only.");
                        }
                        return true;
                    });
                }
                PluginCommand go = getCommand("goto");
                if (go != null) {
                    de.aetherion.mining.isle.GotoCommand gotoCommand = new de.aetherion.mining.isle.GotoCommand(isle);
                    go.setExecutor(gotoCommand);
                    go.setTabCompleter(gotoCommand);
                }
            } catch (LinkageError error) {
                isle = null;
                getLogger().warning("Mining Isle off: AetherionItems missing or too old (" + error.getClass().getSimpleName() + ").");
            }
        }

        getServer().getPluginManager().registerEvents(new MiningListener(), this);
        getServer().getPluginManager().registerEvents(new SharedWorldGuard(), this);
        RetiredNpcs retired = new RetiredNpcs(this);
        getServer().getPluginManager().registerEvents(retired, this);

        getServer().getScheduler().runTask(this, () -> {
            // Ore a stop or crash left sealed as bedrock turns back into rock (isle server only for the old list).
            SealLedger.start(this);
            if (isle != null && !mineServer) {
                SealLedger.sweepStuck(this, getConfig().getString("mine-isle-footprint.world", "world"));
            }
            retired.sweep();
        });
        miningAccess = new de.aetherion.mining.api.MiningAccessImpl();
        de.aetherion.core.api.AetherServices.registerMining(miningAccess);

        // Lullveins (mining endgame sphere): its own lullveins.yml, its own world on the mine server (host: auto).
        lullveins = new de.aetherion.mining.lullveins.Lullveins(this);
        PluginCommand lull = getCommand("lullveins");
        if (lull != null) {
            lull.setExecutor(lullveins);
            lull.setTabCompleter(lullveins);
        }
        lullveins.start();
        getServer().getScheduler().runTaskTimer(this, this::ambienceBeds, 60L, 20L);
        if (mineServer) {
            getLogger().info(lullveins.hostedHere()
                    ? "Mine server: the Lullveins are hosted here; joiners come into the sphere."
                    : "Mine server: no place is hosted here; joiners go on to the main world.");
        }
        try {
            // the Mining tree's Deep Fortune counts in this world
            de.aetherion.items.skill.tree.TreeHooks.lullveinsWorld(lullveins.worldName());
        } catch (LinkageError olderItems) {
            // an Items jar without the trees: nothing to tell
        }
    }

    @Override
    public org.bukkit.generator.ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        if (worldName != null && worldName.equalsIgnoreCase("lullveins")) {
            return new de.aetherion.mining.lullveins.LullGenerator();
        }
        return null;
    }

    @Override
    public void onDisable() {
        SealLedger.stop(this);
        if (isle != null) {
            isle.shutdown();
            isle = null;
        }
        if (lullveins != null) {
            lullveins.shutdown();
            lullveins = null;
        }
        if (miningAccess != null) {
            de.aetherion.core.api.AetherServices.clearMining(miningAccess);
            miningAccess = null;
        }
        getLogger().info("AetherionMining beendet!");
        instance = null;
    }

    public static AetherionMining getInstance() {
        return instance;
    }

    public WorldGuardPlugin getWorldGuard() {
        return worldGuard;
    }

    /** Mining Eldervale router, or {@code null} when disabled. */
    public de.aetherion.mining.lullveins.Lullveins getLullveins() {
        return lullveins;
    }

    public de.aetherion.mining.isle.MineIsle getIsle() {
        return isle;
    }

    /** The Mining Isle (surface and deep) and the Lullveins have their own ambience (amb.* recordings). */
    private void ambienceBeds() {
        for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
            String bed = null;
            if (lullveins != null && lullveins.isLull(player.getWorld())) {
                bed = "amb.lullveins";
            } else if (isle != null && de.aetherion.mining.isle.MineWorld.onIsle(this, player)) {
                bed = isle.districts().band(player.getLocation()).deep() ? "amb.mining_deep" : "amb.mining_isle";
            }
            de.aetherion.core.api.AmbienceBed.tick("mining", player, bed);
        }
    }
}
