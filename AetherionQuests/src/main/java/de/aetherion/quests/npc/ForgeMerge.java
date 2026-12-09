package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.data.NPCDataStorage;
import de.aetherion.quests.service.QuestNPCSpawnService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;

/**
 * One forge on the Mining Isle (Robb 2026-12-03 after the playtest: two forges are one too many, "zusammenführen").
 * The Forgehand ({@code eldervale_upgrade}) goes; Brann of the Mining cast takes his spot and his anvil and does
 * blueprint upgrades, marks and wares in one menu.
 * <p>
 * Here: once Brann stands at the anvil, the Forgehand's saved spot is kept in {@code forge-site.yml} (Items finds
 * the anvil by it) and his row and his body are removed. Never before, so no server is left without a forge.
 */
public final class ForgeMerge {

    public static final String FORGEHAND = "eldervale_upgrade";
    private static final String SITE_FILE = "forge-site.yml";

    private ForgeMerge() {
    }

    /**
     * Brann already stands at the Forgehand's anvil on this server: Mining wrote {@code forge-up: true} into its
     * {@code mine-cast.yml} when it moved him (MineCast#moveBrannUp). An older Mining jar, a server without the isle
     * or without Mining never writes it.
     */
    public static boolean brannTookOver() {
        Plugin mining = Bukkit.getPluginManager().getPlugin("AetherionMining");
        if (mining == null || !mining.isEnabled()) {
            return false;
        }
        try {
            File cast = new File(mining.getDataFolder(), "mine-cast.yml");
            return cast.isFile() && YamlConfiguration.loadConfiguration(cast).getBoolean("forge-up", false);
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    /** Hand the spot over and let the Forgehand go. Safe to call again: a second call finds nothing to do. */
    public static void retireForgehand(AetherionQuests plugin) {
        NPCDataStorage storage = plugin == null ? null : plugin.getNpcDataStorage();
        if (storage == null || !brannTookOver()) {
            return;
        }
        boolean saved = storage.hasSavedNPC(FORGEHAND);
        if (saved) {
            Location at = storage.getSavedLocation(FORGEHAND);
            File site = new File(plugin.getDataFolder(), SITE_FILE);
            if (!site.exists() && (at == null || at.getWorld() == null)) {
                // his world is not loaded: without the spot Brann would not know where to stand, so the Forgehand stays
                return;
            }
            if (!site.exists()) {
                YamlConfiguration out = new YamlConfiguration();
                out.set("site.world", at.getWorld().getName());
                out.set("site.x", at.getX());
                out.set("site.y", at.getY());
                out.set("site.z", at.getZ());
                out.set("site.yaw", at.getYaw());
                try {
                    de.aetherion.core.persist.AtomicYaml.save(out, site);
                } catch (IOException | RuntimeException failure) {
                    // without the hand-over Brann would not know where to stand: keep the Forgehand for now
                    plugin.getLogger().warning("One forge: could not write " + SITE_FILE + ", the Forgehand stays: " + failure);
                    return;
                }
            }
        }
        if (new QuestNPCSpawnService().forget(FORGEHAND) && saved) {
            plugin.getLogger().info("One forge: the Forgehand is gone, Brann works at his anvil now.");
        }
    }
}
