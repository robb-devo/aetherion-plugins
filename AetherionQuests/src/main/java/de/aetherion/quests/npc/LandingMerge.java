package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.service.QuestNPCSpawnService;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;

/**
 * Maren ({@code eldervale_welcome}) and Old Wick on the Mining Isle.
 *
 * <p>First (Robb 2026-12-04, afternoon) they stood a few steps apart at the landing and said the same, so Mining
 * moved Old Wick onto Maren's saved spot, wrote {@code wick-landing: true} into its {@code mine-cast.yml}, and Maren
 * went. On the new isle that left a newcomer alone after Wick's first words (Robb, the same night: "nach old wick,
 * wird man einfach planlos dastehen gelassen ... marin ... kann hier evt doch wieder her, und iwo am anfang nice
 * platziert werden"). So Maren is back as the isle's guide, on her own spot: Mining names it
 * ({@code MiningAccess.isleSpot("maren")}, a few steps behind the gate), and she is put there at every start. Where
 * Mining names no spot (no isle on this server, an older Mining) the old rule holds: she goes once Wick took over.
 */
public final class LandingMerge {

    public static final String MAREN = "eldervale_welcome";

    private LandingMerge() {
    }

    static boolean wickTookOver() {
        Plugin mining = Bukkit.getPluginManager().getPlugin("AetherionMining");
        if (mining == null || !mining.isEnabled()) {
            return false;
        }
        try {
            File cast = new File(mining.getDataFolder(), "mine-cast.yml");
            return cast.isFile() && YamlConfiguration.loadConfiguration(cast).getBoolean("wick-landing", false);
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    /** Maren's spot on the isle as Mining names it, or null. */
    private static org.bukkit.Location guideSpot() {
        try {
            de.aetherion.core.api.MiningAccess mining = de.aetherion.core.api.AetherServices.mining();
            org.bukkit.Location at = mining == null ? null : mining.isleSpot("maren");
            return at == null || at.getWorld() == null ? null : at;
        } catch (LinkageError | RuntimeException older) {
            return null;
        }
    }

    /**
     * Safe to call again. Puts Maren on her guide spot (moving her when it changed); without one, lets her go once
     * Old Wick stands on her old place.
     */
    public static void retireMaren(AetherionQuests plugin) {
        if (plugin == null || plugin.getNpcDataStorage() == null) {
            return;
        }
        org.bukkit.Location spot = guideSpot();
        if (spot != null) {
            org.bukkit.Location saved = plugin.getNpcDataStorage().getSavedLocation(MAREN);
            boolean there = saved != null && saved.getWorld() != null && saved.getWorld().equals(spot.getWorld())
                    && saved.distanceSquared(spot) < 0.25;
            LivingNpcService living = plugin.getLivingNpcService();
            if (there && living != null && living.isSpawned(MAREN)) {
                return;
            }
            if (new QuestNPCSpawnService().spawnNPC(MAREN, spot) != null) {
                plugin.getLogger().info("Maren guides on the Mining Isle again, at " + spot.getBlockX() + " "
                        + spot.getBlockY() + " " + spot.getBlockZ() + ".");
            }
            return;
        }
        if (!wickTookOver() || !plugin.getNpcDataStorage().hasSavedNPC(MAREN)) {
            return;
        }
        // no isle here (or an older Mining) and Wick stands on her old place: she goes, as before
        Plugin mining = Bukkit.getPluginManager().getPlugin("AetherionMining");
        if (mining != null && mining.getConfig().getString("mine-guide.maren") != null && onIsleServer(mining)) {
            // Mining is only not up yet (the first pass runs before it): the later pass decides
            return;
        }
        if (new QuestNPCSpawnService().forget(MAREN)) {
            plugin.getLogger().info("One front desk: Maren is gone, Old Wick greets at the landing now.");
        }
    }

    /** The Mining plugin on this server has its cast placed (the isle is here). */
    private static boolean onIsleServer(Plugin mining) {
        try {
            File cast = new File(mining.getDataFolder(), "mine-cast.yml");
            return cast.isFile() && YamlConfiguration.loadConfiguration(cast).contains("roles");
        } catch (RuntimeException unreadable) {
            return false;
        }
    }
}
