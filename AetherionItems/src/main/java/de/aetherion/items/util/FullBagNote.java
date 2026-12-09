package de.aetherion.items.util;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The bag is full and a drop fell to the ground: one small note under the compass that the Storage holds more, and
 * the Aether Journal marks its Storage tile for a while (playtest 2026-12-03: nobody told a player with a full bag
 * that there is a storage). Quiet: at most one note a minute, and the mark goes as soon as there is room again.
 */
public final class FullBagNote {

    private static final long NOTE_GAP_MS = 60_000L;
    private static final long MARK_MS = 5 * 60_000L;
    private static final Map<UUID, Long> NOTED = new ConcurrentHashMap<>();

    private FullBagNote() {
    }

    /** A drop did not fit into the bag. */
    public static void full(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = NOTED.get(player.getUniqueId());
        if (last != null && now - last < NOTE_GAP_MS) {
            return;
        }
        NOTED.put(player.getUniqueId(), now);
        boolean german = german(player);
        String title = german ? "Inventar voll" : "Inventory full";
        String row = german ? "Dein Lager fasst mehr: Journal, Lager." : "Your Storage holds more: Journal, Storage.";
        boolean shown = false;
        try {
            var legacy = LegacyComponentSerializer.legacySection();
            shown = HudNotes.show(player, BarChrome.Icon.WARN, legacy.deserialize(title), NamedTextColor.GOLD,
                    List.of(legacy.deserialize("§7" + row)), 140);
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: the chat line below says it
        }
        if (!shown) {
            player.sendMessage("§6✦ " + title + " §8· §7" + row);
        }
    }

    /** The Journal marks the Storage tile: a note went out in the last minutes and the bag is still full. */
    public static boolean marked(Player player) {
        if (player == null) {
            return false;
        }
        Long last = NOTED.get(player.getUniqueId());
        if (last == null || System.currentTimeMillis() - last > MARK_MS) {
            return false;
        }
        return player.getInventory().firstEmpty() < 0;
    }

    /** The Journal's tip beside the marked tile, in the player's language. */
    public static String tip(Player player) {
        return german(player) ? "Dein Inventar ist voll. Leg hier ab, was du gerade nicht brauchst."
                : "Your inventory is full. Put away here what you do not need right now.";
    }

    public static void forget(UUID id) {
        if (id != null) {
            NOTED.remove(id);
        }
    }

    private static boolean german(Player player) {
        try {
            return AetherServices.german(player);
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }
}
