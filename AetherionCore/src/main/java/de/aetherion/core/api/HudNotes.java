package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short notes under the compass, top right (2026-12-02, Robb: the small info popups, such as "ring the bell" on the
 * first morning, came in the middle of the screen and ran into the talk there; "wirklich nur so subtile kleine
 * pop-up infos rein. Große Sachen weiterhin über die Mitte", and they should pulse once or be clearly visible for a
 * moment, like the highlights inside the menus).
 *
 * <p>A note is a step done or something new: a mark, a bold title in the note's colour and a few rows. The pack-drawn
 * HUD (AetherionItems) draws the live ones above the cards under the compass, newest first: it comes in with one
 * pulse of light, a strip under it runs down while it stays, and it dims before it goes. The bar at the top stays the
 * one lasting display of what to do; big moments (dialogs, quest done, a fight) stay in the middle.
 *
 * <p>Up to {@link #MAX} are up at once, fewer when the room under the compass is short (a place plate, the forage
 * weather chip: the painter says how many it could draw, {@link #room}). The others wait their turn in order and get
 * their whole time from the moment they show, as the old toast queue did: nothing is lost unseen. A soft chime
 * plays when a note is first on screen, not when it is handed in.
 *
 * <p>Without the pack-drawn HUD ({@link HudCanvas#draws} false) {@link #show} returns false: then say it the old way.
 */
public final class HudNotes {

    /** At most this many at once. */
    public static final int MAX = 1;                        // Robb 2026-12-19: "max 1 hint. fertig."
    /** At most this many waiting; a new one beyond that drops the oldest waiting one. */
    public static final int WAITING = 4;
    /**
     * The text width of a note, px in the game's lettering (the status tile's width less its caps; the HUD that
     * draws it, Items HudSlots, reads it here).
     */
    public static final int TEXT_PX = 113;
    /** Lines of a note's body under a one-line title; more turn over as pages while it stays (Items HudSlots). */
    public static final int BODY_LINES = 3;

    /** One note as the HUD draws it. {@code icon} may be null; {@code rows} are body lines (colours inside). */
    public record Note(BarChrome.Icon icon, Component title, TextColor accent, List<Component> rows, long born,
                       long until) {

        /** 1 when it has just come, 0 when it goes. */
        public float left(long tick) {
            long span = Math.max(1L, until - born);
            return Math.max(0f, Math.min(1f, (until - tick) / (float) span));
        }
    }

    /** A note's content and length; its clock starts when it shows. */
    private record Waiting(BarChrome.Icon icon, Component title, TextColor accent, List<Component> rows, int ticks,
                           boolean quiet) {

        Waiting(BarChrome.Icon icon, Component title, TextColor accent, List<Component> rows, int ticks) {
            this(icon, title, accent, rows, ticks, false);
        }

        Note start(long now) {
            return new Note(icon, title, accent, rows, now, now + ticks);
        }

        static Waiting of(Note note) {
            return new Waiting(note.icon(), note.title(), note.accent(), note.rows(),
                    (int) Math.max(20L, note.until() - note.born()));
        }
    }

    /**
     * One player's notes: the ones up (newest first), the ones waiting (oldest first), the room last painted and the
     * notes already heard (their chime played once they were drawn).
     */
    private static final class Line {
        final Deque<Note> up = new ArrayDeque<>();
        final Deque<Waiting> waiting = new ArrayDeque<>();
        final Set<Note> heard = Collections.newSetFromMap(new IdentityHashMap<>());
        /** Running counts ({@link #tally}): the note a key has up, and the one it has waiting. */
        final Map<String, Note> tallies = new java.util.HashMap<>();
        final Map<String, Waiting> waitingTallies = new java.util.HashMap<>();
        int room = MAX;
    }

    private static final Map<UUID, Line> NOTES = new ConcurrentHashMap<>();

    private HudNotes() {
    }

    /**
     * Shows a note under the compass for {@code ticks} (from the moment it is on screen). False when the HUD cannot
     * draw it for this player (classic HUD, pack off): nothing was shown, say it the old way.
     */
    public static boolean show(Player player, BarChrome.Icon icon, Component title, TextColor accent,
                               List<Component> rows, int ticks) {
        return show(player, icon, title, accent, rows, ticks, false);
    }

    /**
     * The same without the chime: for what no plugin of ours chose to say (a line the chat gate took out of the
     * chat). It waits behind the notes that matter and never pushes one of them out of the waiting line.
     */
    public static boolean whisper(Player player, BarChrome.Icon icon, Component title, TextColor accent,
                                  List<Component> rows, int ticks) {
        return show(player, icon, title, accent, rows, ticks, true);
    }

    /**
     * A running count as one quiet note (2026-12-06, Robb: a pet's EXP belongs top right as a short pop-up, on every
     * server): the first call under a {@code key} puts the note up, every later call while it is up or waiting
     * rewrites it in place (no second note, no new glide in) and lets it stay {@code ticks} longer. False when the
     * HUD cannot draw it for this player.
     */
    public static boolean tally(Player player, String key, BarChrome.Icon icon, Component title, TextColor accent,
                                List<Component> rows, int ticks) {
        if (player == null || key == null || title == null || !HudCanvas.draws(player)) {
            return false;
        }
        List<Component> body = rows == null ? List.of() : List.copyOf(rows);
        int stay = Math.max(20, ticks);
        long now = Bukkit.getCurrentTick();
        Line line = NOTES.computeIfAbsent(player.getUniqueId(), id -> new Line());
        synchronized (line) {
            settle(line, now);
            Note up = line.tallies.get(key);
            if (up != null && line.up.contains(up)) {
                Note next = new Note(icon, title, accent, body, up.born(), now + stay);
                Deque<Note> order = new ArrayDeque<>();
                for (Note note : line.up) {
                    order.addLast(note == up ? next : note);
                }
                line.up.clear();
                line.up.addAll(order);
                line.heard.remove(up);
                line.heard.add(next);
                line.tallies.put(key, next);
                HudCanvas.repaint(player);
                return true;
            }
            line.tallies.remove(key);
            Waiting waiting = line.waitingTallies.get(key);
            Waiting fresh = new Waiting(icon, title, accent, body, stay, true);
            if (waiting != null && line.waiting.contains(waiting)) {
                Deque<Waiting> order = new ArrayDeque<>();
                for (Waiting w : line.waiting) {
                    order.addLast(w == waiting ? fresh : w);
                }
                line.waiting.clear();
                line.waiting.addAll(order);
                line.waitingTallies.put(key, fresh);
                return true;
            }
            if (line.waiting.size() >= WAITING) {
                return true;
            }
            line.waiting.addLast(fresh);
            line.waitingTallies.put(key, fresh);
            settle(line, now);
        }
        HudCanvas.repaint(player);
        return true;
    }

    private static boolean show(Player player, BarChrome.Icon icon, Component title, TextColor accent,
                                List<Component> rows, int ticks, boolean quiet) {
        if (player == null || title == null || !HudCanvas.draws(player)) {
            return false;
        }
        List<Component> body = rows == null ? List.of() : List.copyOf(rows);
        // a body longer than the plate turns its pages while it stays: each page gets the whole time (Robb
        // 2026-12-13: the popups "zeigen nicht alles an")
        int pages = Math.max(1, (bodyLines(body) + BODY_LINES - 1) / BODY_LINES);
        Waiting note = new Waiting(icon, title, accent, body, Math.max(20, ticks) * Math.min(3, pages), quiet);
        Line line = NOTES.computeIfAbsent(player.getUniqueId(), id -> new Line());
        synchronized (line) {
            if (quiet && line.waiting.size() >= WAITING) {
                // a whisper never costs a real note its place: it is the one that is dropped
                return true;
            }
            line.waiting.addLast(note);
            while (line.waiting.size() > WAITING) {
                line.waiting.removeFirst();
            }
            settle(line, Bukkit.getCurrentTick());
        }
        HudCanvas.repaint(player);
        return true;
    }

    /** About how many lines the rows take at {@link #TEXT_PX} (each row from its own line, wrapped on spaces). */
    static int bodyLines(List<Component> rows) {
        int lines = 0;
        int space = Math.max(1, TextWidth.advance(' '));
        for (Component row : rows) {
            String text = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(row).strip();
            if (text.isEmpty()) {
                continue;
            }
            int line = 0;
            lines++;
            for (String word : text.split("\\s+")) {
                int w = 0;
                for (int i = 0; i < word.length(); ) {
                    int cp = word.codePointAt(i);
                    i += Character.charCount(cp);
                    int advance = TextWidth.advance(cp);
                    w += advance == TextWidth.UNKNOWN ? 0 : advance;
                }
                int tried = line == 0 ? w : line + space + w;
                if (line > 0 && tried > TEXT_PX) {
                    lines++;
                    line = w;
                } else {
                    line = tried;
                }
            }
        }
        return lines;
    }

    /** The notes up for this player, newest first (the painter draws what fits, then tells {@link #room}). */
    public static List<Note> live(Player player) {
        Line line = player == null ? null : NOTES.get(player.getUniqueId());
        if (line == null) {
            return List.of();
        }
        synchronized (line) {
            settle(line, Bukkit.getCurrentTick());
            if (line.up.isEmpty() && line.waiting.isEmpty()) {
                NOTES.remove(player.getUniqueId(), line);
                return List.of();
            }
            return new ArrayList<>(line.up);
        }
    }

    /**
     * What the painter could draw of the notes {@link #live} gave it: the newest {@code drawn} (it always makes room
     * for the newest), and whether a whole note more would fit under them ({@code more}). The older ones it had to
     * leave out go back to the head of the waiting line with their whole time; a waiting one comes up only when
     * there is room for it.
     */
    public static void room(Player player, int drawn, boolean more) {
        Line line = player == null ? null : NOTES.get(player.getUniqueId());
        if (line == null) {
            return;
        }
        boolean changed = false;
        int chimes = 0;
        synchronized (line) {
            int keep = Math.max(1, drawn);
            while (line.up.size() > keep) {
                Note left = line.up.removeLast();
                line.heard.remove(left);
                line.waiting.addFirst(Waiting.of(left));
                changed = true;
            }
            line.room = Math.min(MAX, more ? keep + 1 : keep);
            changed |= !line.waiting.isEmpty() && line.up.size() < line.room;
            int i = 0;
            for (Note note : line.up) {
                if (i++ >= drawn) {
                    break;
                }
                if (line.heard.add(note)) {
                    chimes++;
                }
            }
        }
        if (chimes > 0) {
            de.aetherion.core.api.Vfx.own(player, "ui.hud_note", 0.7f, 1.0f);
        }
        if (changed) {
            HudCanvas.repaint(player);
        }
    }

    /** The player left: nothing of theirs stays. */
    public static void forget(UUID playerId) {
        if (playerId != null) {
            NOTES.remove(playerId);
        }
    }

    /** Drops the notes whose time is up and brings waiting ones up while there is room. Holds the line's lock. */
    private static void settle(Line line, long now) {
        line.up.removeIf(n -> n.until() <= now);
        line.heard.removeIf(n -> n.until() <= now);
        line.tallies.values().removeIf(n -> n.until() <= now);
        while (line.up.size() < line.room && !line.waiting.isEmpty()) {
            Waiting next = line.waiting.removeFirst();
            Note note = next.start(now);
            if (next.quiet()) {
                line.heard.add(note);
            }
            line.up.addFirst(note);
            for (Map.Entry<String, Waiting> tally : line.waitingTallies.entrySet()) {
                if (tally.getValue() == next) {
                    line.waitingTallies.remove(tally.getKey());
                    line.tallies.put(tally.getKey(), note);
                    break;
                }
            }
        }
    }
}
