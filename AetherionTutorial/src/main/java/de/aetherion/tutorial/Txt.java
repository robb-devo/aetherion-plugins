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
     * Key tokens in a text: {@code {swap}} (swap hands, the parry), {@code {sneak}}, {@code {jump}}, {@code {sprint}}.
     * Where a text is a component (the bar at the top, the chat) the client fills in the player's own binding
     * ({@link #keys}); where it is plain text (a card, the Journal) the key's name with the default key stands
     * there ({@link #plainKeys}).
     */
    private static final String[][] KEYS = {
            // token, the client's binding, English, German
            {"{swap}", "key.swapOffhand", "F", "F"},
            {"{sneak}", "key.sneak", "Sneak (Shift)", "Schleichen (Umschalt)"},
            {"{jump}", "key.jump", "Jump (Space)", "Springen (Leertaste)"},
            {"{sprint}", "key.sprint", "Sprint (Ctrl)", "Sprinten (Strg)"},
    };

    /** The key tokens of {@code text} as the player's own bindings (the client shows the key they really use). */
    public static Component keys(Component text) {
        Component out = text;
        for (String[] key : KEYS) {
            out = out.replaceText(TextReplacementConfig.builder().matchLiteral(key[0])
                    .replacement(Component.keybind(key[1])).build());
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
            out = out.replace(key[0], de ? key[3] : key[2]);
        }
        return out;
    }

    public static void actionBar(Player player, String text) {
        if (player != null) {
            ActionBarLane.show(player, keys(legacy(text)));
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
