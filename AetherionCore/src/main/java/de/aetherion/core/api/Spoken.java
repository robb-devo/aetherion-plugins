package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What somebody in the world says to one player, when no speech bubble can carry it: the caption plate low on the
 * screen ({@link HudStage#caption}), one line after the other, never the chat.
 *
 * <p>Robb 2026-12-05 (third time): "der chat soll mainly für spieler sein". Until then every plugin had its own
 * fallback "name: line" into the chat for an NPC that stood too far away, had no bubble, or spoke during a film.
 * All of those come here now. A line may be handed over as the old chat string ("§3Captain Wim§8: §fFog on the
 * crossing."): the speaker in front of the separator is taken out and set in gold before the line.
 *
 * <p>Lines for one player queue: each stays long enough to be read, then the next one comes.
 */
public final class Spoken {

    private record Line(String speaker, String text, int ticks) {
    }

    private static final Map<UUID, ArrayDeque<Line>> QUEUE = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> BUSY_UNTIL = new ConcurrentHashMap<>();
    /** The separators the plugins used between a speaker's name and their line, longest first. */
    private static final String[] SEPARATORS = {" §8⟫ §f", "§8⟫ §f", " §8» §f", " §8» §7", "§8: §f", "§7: §f", "§8: §7", "§f: §7", "§7: "};
    /**
     * Robb 2026-12-06 (fourth run): the plate "dreht durch", one message after the other. Fewer lines wait, each
     * gets a breath before the next, and a line that was just said is not said again.
     */
    private static final int MAX_WAITING = 4;
    private static final int GAP = 14;
    private static final int REPEAT_TICKS = 400;
    private static final Map<UUID, Map<String, Integer>> SAID = new ConcurrentHashMap<>();
    /** Characters one plate holds comfortably (two rows). */
    private static final int PIECE = 84;
    private static final java.util.Set<UUID> PUMPING = ConcurrentHashMap.newKeySet();

    private Spoken() {
    }

    /** {@code speaker} says {@code text} to {@code player}. */
    public static void line(Player player, String speaker, String text) {
        if (player == null || text == null || text.isBlank()) {
            return;
        }
        enqueue(player, new Line(speaker == null ? "" : strip(speaker), text, 0));
    }

    /** The old chat form, "name + separator + line" with colour codes; without a separator the whole is the line. */
    public static void line(Player player, String legacy) {
        if (player == null || legacy == null || legacy.isBlank()) {
            return;
        }
        for (String separator : SEPARATORS) {
            int at = legacy.indexOf(separator);
            if (at > 0 && at <= 48) {
                line(player, legacy.substring(0, at), legacy.substring(at + separator.length()));
                return;
            }
        }
        String bare = legacy;
        String plain = strip(legacy);
        if (plain.startsWith("» ") || plain.startsWith("➤ ")) {
            bare = plain.substring(2);
        }
        line(player, null, bare);
    }

    /** The same for a component (a line some plugin had already built for the chat). */
    public static void line(Player player, Component legacy) {
        if (legacy != null) {
            line(player, LegacyComponentSerializer.legacySection().serialize(legacy));
        }
    }

    private static void enqueue(Player player, Line line) {
        UUID id = player.getUniqueId();
        int tick = Bukkit.getCurrentTick();
        Map<String, Integer> said = SAID.computeIfAbsent(id, k -> new ConcurrentHashMap<>());
        said.values().removeIf(at -> tick - at > REPEAT_TICKS);
        if (said.put(line.speaker() + '|' + strip(line.text()), tick) != null) {
            return;
        }
        ArrayDeque<Line> waiting = QUEUE.computeIfAbsent(id, k -> new ArrayDeque<>());
        // a long line is told in pieces the plate can hold (two rows), the speaker in front of the first
        String rest = strip(line.text());
        boolean first = true;
        while (!rest.isEmpty()) {
            String piece = rest;
            if (rest.length() > PIECE) {
                int cut = rest.lastIndexOf(' ', PIECE);
                if (cut < PIECE / 2) {
                    cut = PIECE;
                }
                piece = rest.substring(0, cut).trim();
                rest = rest.substring(cut).trim();
            } else {
                rest = "";
            }
            if (waiting.size() >= MAX_WAITING) {
                waiting.removeFirst();
            }
            int ticks = Math.max(50, Math.min(170, 36 + (int) (piece.length() * 1.5)));
            waiting.addLast(new Line(first ? line.speaker() : "", piece, ticks));
            first = false;
        }
        if (PUMPING.add(id)) {
            step(id, 0);
        }
    }

    /** One player's lines, one after the other; a film is waited out (its own lines are the film's business). */
    private static void step(UUID id, int delay) {
        Runnable run = () -> {
            Player player = Bukkit.getPlayer(id);
            ArrayDeque<Line> waiting = QUEUE.get(id);
            if (player == null || !player.isOnline() || waiting == null) {
                QUEUE.remove(id);
                BUSY_UNTIL.remove(id);
                PUMPING.remove(id);
                return;
            }
            if (HudStage.filmAge(player) >= 0) {
                step(id, 20);
                return;
            }
            int now = Bukkit.getCurrentTick();
            Integer busy = BUSY_UNTIL.get(id);
            if (busy != null && now < busy) {
                step(id, busy - now);
                return;
            }
            Line next = waiting.pollFirst();
            if (next == null) {
                PUMPING.remove(id);
                return;
            }
            HudStage.caption(player, next.speaker(), next.text(), next.ticks());
            // the plate needs a moment to leave before the next line writes itself
            BUSY_UNTIL.put(id, now + next.ticks() + GAP);
            step(id, next.ticks() + GAP);
        };
        if (delay <= 0 && Bukkit.isPrimaryThread()) {
            run.run();
            return;
        }
        Plugin plugin;
        try {
            plugin = JavaPlugin.getProvidingPlugin(Spoken.class);
        } catch (RuntimeException ex) {
            PUMPING.remove(id);
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, run, Math.max(1, delay));
    }

    private static String strip(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c == '§' || c == '&') && i + 1 < raw.length()
                    && "0123456789abcdefklmnorxABCDEFKLMNORX".indexOf(raw.charAt(i + 1)) >= 0) {
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString().trim();
    }

    /** The player left: nothing of theirs stays. */
    public static void forget(UUID playerId) {
        if (playerId != null) {
            QUEUE.remove(playerId);
            SAID.remove(playerId);
            BUSY_UNTIL.remove(playerId);
            PUMPING.remove(playerId);
        }
    }
}
