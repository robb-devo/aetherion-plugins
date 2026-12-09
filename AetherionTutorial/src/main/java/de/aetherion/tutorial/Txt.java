package de.aetherion.tutorial;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.ClientKeys;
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
     * client for a binding, so every token becomes the action in words with its key in brackets ("Sneak [Shift]").
     * The key is the player's own when the Lullvane client reported it ({@link ClientKeys}), else the default: right
     * for everybody who kept it, and the action word still tells a player who rebound it what to press (Robb
     * 2026-12-06: Suome and Vlad got stuck at Hilde on keys that never showed).
     */
    private static final String[][] KEYS = {
            // token, binding, English action, German action, English default key, German default key
            {"{swap}", "key.swapOffhand", "Swap hands", "Hand tauschen", "F", "F"},
            {"{sneak}", "key.sneak", "Sneak", "Schleichen", "Shift", "Shift"},
            {"{jump}", "key.jump", "Jump", "Springen", "Space", "Leertaste"},
            {"{sprint}", "key.sprint", "Sprint", "Sprinten", "Ctrl", "Strg"},
            {"{use}", "key.use", "Use", "Benutzen", "Right click", "Rechtsklick"},
            {"{attack}", "key.attack", "Attack", "Angreifen", "Left click", "Linksklick"},
    };

    /** One token in words for this player: "Sneak §8[§fShift§8]§f"; a mouse click that was not moved stays "Right click". */
    private static String keyWords(Player player, String[] key, boolean de) {
        String fallback = de ? key[5] : key[4];
        String label = ClientKeys.label(player, key[1], fallback);
        boolean click = key[0].equals("{use}") || key[0].equals("{attack}");
        if (click && label.equals(fallback)) {
            return fallback;
        }
        return (de ? key[3] : key[2]) + " §8[§f" + label + "§8]§f";
    }

    /** The key tokens of {@code text} in words with the player's key (see {@link #KEYS}). */
    public static Component keys(Player player, Component text) {
        boolean de = german(player);
        Component out = text;
        for (String[] key : KEYS) {
            out = out.replaceText(TextReplacementConfig.builder().matchLiteral(key[0])
                    .replacement(LEGACY.deserialize(keyWords(player, key, de))).build());
        }
        return out;
    }

    /** The key tokens of {@code text} in words, with the player's key. */
    public static String plainKeys(Player player, String text) {
        if (text == null || text.indexOf('{') < 0) {
            return text;
        }
        boolean de = german(player);
        String out = text;
        for (String[] key : KEYS) {
            if (out.contains(key[0])) {
                out = out.replace(key[0], keyWords(player, key, de));
            }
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
