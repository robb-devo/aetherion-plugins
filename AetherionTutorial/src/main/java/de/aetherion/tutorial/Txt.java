package de.aetherion.tutorial;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Texts: English is the canon, German follows the player's own choice; legacy colour codes like everywhere else. */
public final class Txt {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private Txt() {
    }

    public static boolean german(Player player) {
        try {
            return player != null && AetherServices.german(player);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** The line in the player's language, with {@code {player}} filled in. */
    public static String t(Player player, String en, String de) {
        String text = german(player) && de != null ? de : en;
        return player == null ? text : text.replace("{player}", player.getName());
    }

    public static Component legacy(String text) {
        return LEGACY.deserialize(text == null ? "" : text);
    }

    /**
     * Key tokens in a text: {@code {swap}} (swap hands, the parry), {@code {sneak}}, {@code {jump}}, {@code {sprint}},
     * {@code {use}} (right click), {@code {attack}} (left click). The HUD draws its text itself and cannot ask the
     * client for a binding, so every token becomes the action in words with its default key in brackets
     * ("Sneak [Shift]"): right for everybody who kept the default, and the action word still tells a player who
     * rebound it what to press (Robb 2026-12-06: Suome and Vlad got stuck at Hilde on keys that never showed).
     * Only a world text (the mark over the dummy) uses the client's own binding.
     */
    private static final String[][] KEYS = {
            // token, English, German
            {"{swap}", "Swap hands §8[§fF§8]§f", "Hand tauschen §8[§fF§8]§f"},
            {"{sneak}", "Sneak §8[§fShift§8]§f", "Schleichen §8[§fShift§8]§f"},
            {"{jump}", "Jump §8[§fSpace§8]§f", "Springen §8[§fLeertaste§8]§f"},
            {"{sprint}", "Sprint §8[§fCtrl§8]§f", "Sprinten §8[§fStrg§8]§f"},
            {"{use}", "Right click", "Rechtsklick"},
            {"{attack}", "Left click", "Linksklick"},
    };

    /** The key tokens of {@code text} in words with the default key (see {@link #KEYS}). */
    public static Component keys(Player player, Component text) {
        boolean de = german(player);
        Component out = text;
        for (String[] key : KEYS) {
            out = out.replaceText(TextReplacementConfig.builder().matchLiteral(key[0])
                    .replacement(LEGACY.deserialize(de ? key[2] : key[1])).build());
        }
        return out;
    }

    /** The key tokens of {@code text} in words, with the default key. */
    public static String plainKeys(Player player, String text) {
        if (text == null || text.indexOf('{') < 0) {
            return text;
        }
        boolean de = german(player);
        String out = text;
        for (String[] key : KEYS) {
            out = out.replace(key[0], de ? key[2] : key[1]);
        }
        return out;
    }

    public static void actionBar(Player player, String text) {
        if (player != null) {
            ActionBarLane.show(player, legacy(plainKeys(player, text)));
        }
    }

    /** Screen-relative arrow from where the player looks towards {@code target}. */
    public static String arrow(Player player, Location target) {
        Location from = player.getLocation();
        double dx = target.getX() - from.getX();
        double dz = target.getZ() - from.getZ();
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double delta = ((targetYaw - from.getYaw()) % 360.0d + 540.0d) % 360.0d - 180.0d;
        int index = (int) Math.round(delta / 45.0d);
        return ARROWS[((index % 8) + 8) % 8];
    }
}
