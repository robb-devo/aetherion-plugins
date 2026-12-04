package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.service.QuestNPCSpawnService;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;

/**
 * One front desk at the Mining Isle landing (Robb 2026-12-04: Maren and Old Wick stood a few steps apart and said
 * the same; Maren's bubble drew everyone to her first). Mining moves Old Wick onto Maren's saved spot and writes
 * {@code wick-landing: true} into its {@code mine-cast.yml}; only then Maren ({@code eldervale_welcome}) goes here.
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

    /** Safe to call again: a second call finds nothing to do. */
    public static void retireMaren(AetherionQuests plugin) {
        if (plugin == null || plugin.getNpcDataStorage() == null || !wickTookOver()) {
            return;
        }
        if (new QuestNPCSpawnService().forget(MAREN)) {
            plugin.getLogger().info("One front desk: Maren is gone, Old Wick greets at the landing now.");
        }
    }
}
