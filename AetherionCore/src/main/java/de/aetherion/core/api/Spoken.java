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

    private record Line(String speaker, String text, int ticks, int gap) {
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
    /** The breath between two pieces of one line: short, so they read as one sentence going on. */
    private static final int GAP_PIECE = 4;
    /** Rows the plate holds. */
    private static final int ROWS = 2;
    private static final java.util.Set<UUID> PUMPING = ConcurrentHashMap.newKeySet();

    private Spoken() {
    }

    /** {@code speaker} says {@code text} to {@code player}. */
    public static void line(Player player, String speaker, String text) {
        if (player == null || text == null || text.isBlank()) {
            return;
        }
        enqueue(player, new Line(speaker == null ? "" : strip(speaker), text, 0, GAP));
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
        // a long line is told in pieces the plate can hold (two rows), each a whole sentence where one fits, the
        // speaker in front of every piece (Robb 2026-12-13: the plate stopped a word before the end of a sentence
        // and said the last word after a pause; "0 clean")
        java.util.List<String> pieces = pieces(strip(line.text()), lead(line.speaker()));
        for (int i = 0; i < pieces.size(); i++) {
            String piece = pieces.get(i);
            if (waiting.size() >= MAX_WAITING) {
                waiting.removeFirst();
            }
            int ticks = Math.max(50, Math.min(170, 36 + (int) (piece.length() * 1.5)));
            waiting.addLast(new Line(line.speaker(), piece, ticks, i < pieces.size() - 1 ? GAP_PIECE : GAP));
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
            BUSY_UNTIL.put(id, now + next.ticks() + next.gap());
            step(id, next.ticks() + next.gap());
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

    /**
     * {@code text} in pieces the caption plate holds ({@link #ROWS} rows of {@link HudStage#CAPTION_TEXT_PX}, the
     * first row {@code lead} px shorter for the speaker's name): the whole line when it fits; else whole sentences,
     * as many as fit together; a sentence too long for one plate is cut into even parts, on a comma where one is
     * close to the middle. Never a lone word left over for a piece of its own.
     */
    static java.util.List<String> pieces(String text, int lead) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String rest = text == null ? "" : text.trim().replaceAll("\\s+", " ");
        if (rest.isEmpty()) {
            return out;
        }
        if (fits(rest, lead)) {
            out.add(rest);
            return out;
        }
        StringBuilder piece = new StringBuilder();
        for (String sentence : sentences(rest)) {
            String tried = piece.length() == 0 ? sentence : piece + " " + sentence;
            if (fits(tried, lead)) {
                piece.setLength(0);
                piece.append(tried);
                continue;
            }
            if (piece.length() > 0) {
                out.add(piece.toString());
                piece.setLength(0);
            }
            if (fits(sentence, lead)) {
                piece.append(sentence);
            } else {
                out.addAll(even(sentence, lead));
            }
        }
        if (piece.length() > 0) {
            out.add(piece.toString());
        }
        return out;
    }

    /** {@code text} cut after every ". ", "! ", "? " or "…" (the mark stays with its sentence). */
    static java.util.List<String> sentences(String text) {
        java.util.List<String> out = new java.util.ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean end = c == '.' || c == '!' || c == '?' || c == '…';
            if (end && i + 1 < text.length() && text.charAt(i + 1) == ' ') {
                String sentence = text.substring(start, i + 1).trim();
                if (!sentence.isEmpty()) {
                    out.add(sentence);
                }
                start = i + 1;
            }
        }
        String last = text.substring(start).trim();
        if (!last.isEmpty()) {
            out.add(last);
        }
        return out;
    }

    /** One sentence too long for a plate, in as few even parts as fit, each cut after a comma when one is close. */
    private static java.util.List<String> even(String sentence, int lead) {
        String[] words = sentence.split(" ");
        int total = width(sentence);
        for (int parts = 2; parts <= words.length; parts++) {
            java.util.List<String> out = new java.util.ArrayList<>();
            int from = 0;
            for (int k = 1; k < parts && from < words.length; k++) {
                int target = total * k / parts;
                int best = -1;
                int bestScore = Integer.MAX_VALUE;
                int at = 0;
                for (int i = 0; i < words.length - 1; i++) {
                    at += width(words[i]) + (i > 0 ? width(" ") : 0);
                    if (i < from) {
                        continue;
                    }
                    int score = Math.abs(at - target);
                    char last = words[i].charAt(words[i].length() - 1);
                    if (last == ',' || last == ';' || last == ':' || words[i].equals("-") || words[i].equals("–")) {
                        score -= total / (parts * 4);
                    }
                    if (score < bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                if (best < from) {
                    break;
                }
                out.add(String.join(" ", java.util.Arrays.copyOfRange(words, from, best + 1)));
                from = best + 1;
            }
            out.add(String.join(" ", java.util.Arrays.copyOfRange(words, Math.min(from, words.length), words.length)));
            boolean ok = true;
            for (String part : out) {
                ok &= !part.isEmpty() && fits(part, lead);
            }
            if (ok) {
                return out;
            }
        }
        java.util.List<String> one = new java.util.ArrayList<>();
        one.add(sentence);
        return one;
    }

    /** True when {@code text} wraps into at most {@link #ROWS} rows of the plate (the HUD wraps the same way). */
    static boolean fits(String text, int lead) {
        int rows = 1;
        int row = 0;
        int space = width(" ");
        for (String word : text.split(" ")) {
            int w = width(word);
            int room = HudStage.CAPTION_TEXT_PX - (rows == 1 ? lead : 0);
            int tried = row == 0 ? w : row + space + w;
            if (row > 0 && tried > room) {
                rows++;
                row = w;
                if (rows > ROWS || w > HudStage.CAPTION_TEXT_PX) {
                    return false;
                }
            } else if (tried > room) {
                return false;
            } else {
                row = tried;
            }
        }
        return true;
    }

    /** The speaker's name with the gap after it, as the plate sets it in front of the first row. */
    static int lead(String speaker) {
        return speaker == null || speaker.isEmpty() ? 0 : width(speaker + "  ");
    }

    /** px in the game's lettering; a glyph the table does not know counts nothing (the HUD's pen does the same). */
    static int width(String text) {
        int px = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int advance = TextWidth.advance(cp);
            if (advance != TextWidth.UNKNOWN && advance > 0) {
                px += advance;
            }
        }
        return px;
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
