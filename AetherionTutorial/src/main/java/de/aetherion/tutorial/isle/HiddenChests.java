package de.aetherion.tutorial.isle;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.TutorialStore;
import de.aetherion.tutorial.Txt;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Morningbell's hidden chests (Robb, 2026-12-01: "evt auch paar secrets einbauen, diese chests, die wir haben").
 * The island's generator builds the places and names each chest's cell {@code secret_<name>} in {@code isle.json};
 * here one of the network's exploration chests is put on every such cell (AetherionQuests owns them: the look, the
 * loot, once in twelve hours per player), and the island keeps count: "hidden chest 2 of 6", and a small bonus for
 * whoever finds them all.
 *
 * <p>They teach the one thing no lesson says out loud: on this network it pays to leave the path.
 */
final class HiddenChests implements Listener {

    private static final String PREFIX = "secret_";
    private static final int ALL_BONUS = 150;

    private final TutorialPlugin plugin;
    private final Isle isle;
    /** Chest cell (world key "x,y,z") to its name. */
    private final Map<String, String> cells = new LinkedHashMap<>();
    /** What each player has found while the server has been up (visitors: this is all the island remembers). */
    private final Map<UUID, Set<String>> found = new HashMap<>();

    HiddenChests(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    /** Puts a chest on every named cell. Call once Quests is up (a tick after the island opens). */
    void seed() {
        cells.clear();
        int placed = 0;
        for (String mark : isle.marks().keys()) {
            if (!mark.startsWith(PREFIX)) {
                continue;
            }
            Location at = isle.marks().block(isle.world(), mark);
            if (at == null) {
                continue;
            }
            Block block = at.getBlock();
            cells.put(key(block.getX(), block.getY(), block.getZ()), mark.substring(PREFIX.length()));
            float yaw = isle.marks().at(isle.world(), mark).getYaw();
            try {
                de.aetherion.quests.AetherionQuests quests = de.aetherion.quests.AetherionQuests.getInstance();
                if (quests == null || quests.getExploreChests() == null) {
                    continue;
                }
                quests.getExploreChests().seed("morningbell:" + mark, block,
                        de.aetherion.quests.chest.ExploreChestKind.COMMON, face(yaw));
                placed++;
            } catch (LinkageError | RuntimeException ex) {
                plugin.getLogger().warning("Hidden chest '" + mark + "' could not be put up: " + ex);
            }
        }
        if (!cells.isEmpty()) {
            plugin.getLogger().info("Morningbell's hidden chests: " + placed + " of " + cells.size() + " put up.");
        }
    }

    /** The way a mark looks, as the side a chest's front faces. */
    private static BlockFace face(float yaw) {
        if (Float.isNaN(yaw)) {
            return BlockFace.SOUTH;
        }
        int quarter = Math.floorMod(Math.round(yaw / 90f), 4);
        return switch (quarter) {
            case 1 -> BlockFace.WEST;
            case 2 -> BlockFace.NORTH;
            case 3 -> BlockFace.EAST;
            default -> BlockFace.SOUTH;
        };
    }

    int total() {
        return cells.size();
    }

    /** A chest of ours was clicked: Quests opens it; the island counts the find. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null || cells.isEmpty()) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block.getWorld() != isle.world()) {
            return;
        }
        String name = cells.get(key(block.getX(), block.getY(), block.getZ()));
        if (name == null) {
            return;
        }
        Player player = event.getPlayer();
        Set<String> mine = found.computeIfAbsent(player.getUniqueId(), id -> new HashSet<>());
        // a lesson's finds are in the tutorial file too, so a relog does not start the count again
        TutorialStore.Entry entry = isle.director().free(player) ? null : plugin.store().get(player.getUniqueId());
        if (entry != null) {
            for (String flag : entry.flags) {
                if (flag.startsWith("secret:")) {
                    mine.add(flag.substring(7));
                }
            }
        }
        if (!mine.add(name)) {
            return;
        }
        if (entry != null) {
            entry.flags.add("secret:" + name);
            plugin.store().save(player.getUniqueId(), entry);
        }
        int have = 0;
        for (String cell : cells.values()) {
            if (mine.contains(cell)) {
                have++;
            }
        }
        int count = have;
        int all = cells.size();
        // at once (Robb 2026-12-05: "quasi sofort geben, dass man es wirklich zuordnen kann"): the count belongs to
        // the click on the chest, not to whatever the player does three seconds later
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || player.getWorld() != isle.world()) {
                return;
            }
            if (count >= all) {
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.3f);
                String bonus = "";
                CoinAccess coins = AetherServices.coins();
                if (coins != null) {
                    try {
                        coins.add(player, ALL_BONUS);
                        bonus = Txt.t(player, "§6+" + ALL_BONUS + " coins §7for finding them all.",
                                "§6+" + ALL_BONUS + " Coins §7fürs Finden aller Verstecke.");
                    } catch (RuntimeException ignored) {
                        // no purse on this server
                    }
                }
                Guide.note(player, Txt.t(player, "Every hidden chest found", "Alle Verstecke gefunden"),
                        bonus.isEmpty()
                                ? List.of(Txt.t(player, "§7All " + all + " of Morningbell's hidden chests.",
                                        "§7Alle " + all + " versteckten Kisten von Morningbell."))
                                : List.of(Txt.t(player, "§7All " + all + " of Morningbell's hidden chests.",
                                        "§7Alle " + all + " versteckten Kisten von Morningbell."), bonus),
                        Txt.t(player, "The mainland hides many more", "Das Festland versteckt noch viel mehr"));
            } else {
                Guide.note(player, Txt.t(player, "Hidden chest", "Versteckte Kiste"),
                        List.of(Txt.t(player, "§f" + count + " §7of §f" + all + " §7on Morningbell found.",
                                        "§f" + count + " §7von §f" + all + " §7auf Morningbell gefunden."),
                                Txt.t(player, "§7It pays to leave the path. A chest fills again after twelve hours.",
                                        "§7Es lohnt sich, den Weg zu verlassen. Eine Kiste füllt sich nach zwölf Stunden wieder.")),
                        null);
            }
        }, 3L);
    }

    void forget(UUID id) {
        found.remove(id);
    }
}
