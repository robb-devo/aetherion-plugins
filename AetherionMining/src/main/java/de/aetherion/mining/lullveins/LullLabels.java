package de.aetherion.mining.lullveins;

import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Signs in the world, one copy per language: a player only ever sees the one in their own (2026-12-03, Robb after
 * David's playtest: "in den Lullveins nichts auf Deutsch, wenn man doch das Game auf Englisch hat"; the signs used
 * to carry a bold German line over a small English one for everybody).
 *
 * <p>A copy is spawned hidden ({@code setVisibleByDefault(false)} inside the spawn consumer) and handed in with
 * {@link #add}; the sweep shows it to the players of its language and hides it from the others, so a language
 * switch in the middle of a visit turns the signs within a second. Main thread only.
 */
final class LullLabels {

    private static final Map<TextDisplay, Boolean> COPIES = new HashMap<>();

    private LullLabels() {
    }

    /** Registers a hidden copy and shows it at once to whoever reads its language. */
    static void add(Plugin plugin, TextDisplay copy, boolean german) {
        if (copy == null) {
            return;
        }
        COPIES.put(copy, german);
        for (Player player : copy.getWorld().getPlayers()) {
            show(plugin, player, copy, german);
        }
    }

    /** Every second: drops the copies that are gone and sets each one right for each player in its world. */
    static void sweep(Plugin plugin) {
        Iterator<Map.Entry<TextDisplay, Boolean>> it = COPIES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<TextDisplay, Boolean> entry = it.next();
            TextDisplay copy = entry.getKey();
            if (!copy.isValid()) {
                it.remove();
                continue;
            }
            for (Player player : copy.getWorld().getPlayers()) {
                show(plugin, player, copy, entry.getValue());
            }
        }
    }

    static void clear() {
        COPIES.clear();
    }

    private static void show(Plugin plugin, Player player, TextDisplay copy, boolean german) {
        if (LullText.de(player) == german) {
            player.showEntity(plugin, copy);
        } else {
            player.hideEntity(plugin, copy);
        }
    }
}
