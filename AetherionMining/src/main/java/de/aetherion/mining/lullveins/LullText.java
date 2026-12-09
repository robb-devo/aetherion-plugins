package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.entity.Player;

/** Lullveins speaks German to German readers and English to everyone else. */
final class LullText {

    private LullText() {
    }

    static boolean de(Player player) {
        try {
            return player != null && AetherServices.german(player);
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    static String t(Player player, String en, String de) {
        return de(player) ? de : en;
    }

    static Component c(String legacy) {
        return LegacyComponentSerializer.legacySection().deserialize(legacy == null ? "" : legacy);
    }

    /** A short line over the hotbar, never in the chat (Robb 2026-12-05: one display language, chat is for players). */
    static void say(Player player, String en, String de) {
        if (player != null) {
            ActionBarLane.show(player, c(t(player, en, de)), 80);
        }
    }
}
