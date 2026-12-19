package de.aetherion.items.hud;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.HudTop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * The two places the HUD manager (Core {@link HudTop} / {@link HudFocus}) fills besides the one bar at the top.
 *
 * <ul>
 *   <li>Cards under the radar: every bar that is not on top right now (a quest while a boss fight owns the top,
 *       a boss's phase, an island's status, a soft hint), as a quiet plate with the bar family's accent, its icon,
 *       its title at full length (wrapped, never cut short below two lines) and a thin strip for its progress.</li>
 *   <li>The focus element under the crosshair: one timing moment (cast and strike, a fell, the catch window, a
 *       strike rhythm, a crafting rite) as a framed bar or a timing track with its window, sweet spot and marker,
 *       the time left as a thin strip and what to do now under it.</li>
 * </ul>
 *
 * Both are drawn at the HUD's own size (gen_carrier.py's shader: it does not grow with a large GUI scale).
 */
final class HudSlots {

    /**
     * At most this many cards: the mission and one more (Robb 2026-12-19: "man hat nur 1 quest. punkt. und max 1
     * hint. fertig." Before, an isle lesson, an errand and a hint stood under the mission as three cards).
     */
    static final int MAX_CARDS = 2;
    /**
     * Cards end above this row (px below the radar block's top). It was 140 for the scoreboard sidebar; that one is
     * hidden by default now (TAB), and with a two-line mission nothing under it ever fitted: Otto's orders were
     * never drawn (2026-12-06). The screen is at least 320 art px tall, so 210 stays clear of its lower edge even
     * under two rows of effect icons.
     */
    static final int CARD_FLOOR = 210;
    /** Text width of a card before it wraps (vanilla font px); wrapped lines are evened out, up to three. */
    static final int CARD_TEXT = 168;
    private static final int CARD_LINES = 3;
    private static final int CARD_GAP = 2;
    /** Focus frame top, px under the middle of the screen (clear of the crosshair). */
    static final int FOCUS_Y = 20;
    /** The focus element's well: x 12..118 of the frame. */
    private static final int WELL_X = 12;
    private static final int WELL_W = 107;
    private static final int LABEL_W = 230;
    /** Width of a slim focus strip (HudFocus.slim): half the full element's well. */
    private static final int SLIM_W = 54;

    private HudSlots() {
    }

    // ------------------------------------------------------------------ notes

    /**
     * A note is exactly as wide as the status tile it sits under (2026-12-09, the UI grid: the left column has one
     * width, the tile's; Robb: "die infos ... nach oben links. clean, unter die aktuelle anzeige dort").
     */
    static final int NOTE_W = HudPen.PLATE_W;
    /** Text width of a note (vanilla font px): the plate less its caps. */
    static final int NOTE_TEXT = de.aetherion.core.api.HudNotes.TEXT_PX;
    /** A note is one plate: its title (one or two lines) and its body under it, four lines in all at most. */
    private static final int NOTE_LINES = 4;
    /** Status plate heights by cooldown rows (gen_carrier.py PLATE_H): the notes start under the plate. */
    static final int[] PLATE_H = {46, 59, 71, 83};
    /** Notes end above this row (px under the status tile's top): clear of the chat's newest lines. */
    static final int NOTE_FLOOR = 196;
    /** The last ticks of a note: it dims, then goes. */
    private static final int NOTE_FADE = 10;
    /**
     * 2026-12-02 (Robb: "können die in ner kleinen nicen smoothen animation, so von der seite kommen ... smooth und
     * clean"): a note glides in from the right edge over this many ticks, eased out with a soft two-pixel settle, and
     * glides back out to the right while it dims in its last {@link #NOTE_FADE} ticks. The HUD repaints every tick
     * while one moves ({@link #moving}).
     */
    private static final int NOTE_SLIDE = 10;
    /** How far past its own width a note starts (and ends) outside the screen edge. */
    private static final int NOTE_OFF = 8;
    /** True after a paint in which a note was still gliding in or out: the caller asks for the next tick's paint. */
    static boolean moving;
    /** The colours a note's mark and strip can take: done, new, warning, cold, rare, hot. */
    private static final int[] NOTE_ACCENTS = {PanelPalette.CD_READY, PanelPalette.ABSORB, PanelPalette.HP_FILL,
            PanelPalette.HP_FROZEN, PanelPalette.XP_FILL, PanelPalette.ST_LOW};

    /**
     * Notes in the left column under the status tile (Core {@link HudNotes}): a step done, something new. Each is ONE
     * plate as wide as the tile: its mark and the bold title in the note's colour, its body under that in the same
     * plate (each row on its own line while they fit, {@link #NOTE_LINES} lines in all). It comes in with one pulse
     * (bright, softer, its own colour), a strip along its foot runs down while it stays, and it dims before it goes.
     * Newest first, never past {@link #NOTE_FLOOR}: the newest is always drawn (its body cut to the lines left, at
     * least its title), an older one only whole; one that does not fit waits in Core's line with its whole time
     * ({@link HudNotes#room}). Returns the first free row under them.
     */
    static int notes(HudPen pen, Player player, int top, long tick) {
        final int state = PanelPalette.LEFT;
        List<HudNotes.Note> notes;
        try {
            notes = HudNotes.live(player);
        } catch (LinkageError ex) {
            return top;
        }
        int y = top;
        int drawn = 0;
        moving = false;
        for (HudNotes.Note note : notes) {
            int room = NOTE_FLOOR - y;
            long age = tick - note.born();
            boolean fading = note.until() - tick < NOTE_FADE;
            int accent = noteAccent(note.accent());
            int glow = fading ? PanelPalette.DIM
                    // the pulse of light comes as it lands, after its glide in
                    : age >= 5 && age < 9 ? PanelPalette.FOCUS_HOT : age >= 9 && age < 13 ? PanelPalette.ST_PERFECT
                    : accent;
            BarChrome.Icon icon = note.icon();
            int iconW = icon == null ? 0 : icon.size() + 3;
            List<HudText.Run> title = tinted(HudText.runs(note.title()), glow, true);
            List<List<HudText.Run>> head = HudText.balanced(title, NOTE_TEXT - iconW, 2);
            int hn = Math.max(1, Math.min(2, head.size()));
            double read = 1.0 - note.left(tick);
            List<List<HudText.Run>> body = noteBody(note.rows(), fading, NOTE_LINES - hn, read);
            int bn = Math.min(NOTE_LINES - hn, body.size());
            if (HudPen.CARD_H[hn + bn - 1] > room) {
                if (drawn > 0) {
                    break; // an older note only whole: it waits for room
                }
                // the newest one is always told: with the lines there is room for, its title first
                int fit = 0;
                for (int k = NOTE_LINES; k >= 1; k--) {
                    if (HudPen.CARD_H[k - 1] <= room) {
                        fit = k;
                        break;
                    }
                }
                if (fit == 0) {
                    break;
                }
                if (hn > fit) {
                    head = HudText.balanced(title, NOTE_TEXT - iconW, 1);
                    hn = 1;
                }
                body = noteBody(note.rows(), fading, fit - hn, read);
                bn = Math.min(fit - hn, body.size());
            }
            int n = hn + bn;
            int h = HudPen.CARD_H[n - 1];
            int width = NOTE_W;
            // under the status tile, edge to edge with it; it glides in from the left edge and back out to it
            int x0 = -slide(age, note.until() - tick, width);
            pen.at(x0).card(n, width, PanelPalette.card(state, y, PanelPalette.WHITE));
            pen.at(x0 + 2).accent(n, PanelPalette.card(state, y + 2, glow));
            if (icon != null) {
                int iy = y + 3 + (7 - icon.size()) / 2;
                pen.at(x0 + 6).tiny(icon, PanelPalette.card(state, iy, glow));
            }
            lines(pen, head.subList(0, hn), x0 + 6 + iconW, y, state);
            if (bn > 0) {
                lines(pen, body.subList(0, bn), x0 + 6, y + HudPen.LINE * hn, state);
            }
            // the time it stays, running down along the foot (bright while it pulses)
            int stripW = width - 4;
            int px = Math.round(note.left(tick) * stripW);
            if (px > 0) {
                pen.at(x0 + 2).fill(HudPen.Fill.XP, px, PanelPalette.card(state, y + h - 4, glow));
            }
            y += h + CARD_GAP;
            drawn++;
        }
        try {
            // room for one more whole note (a title and two lines) under these?
            HudNotes.room(player, drawn, NOTE_FLOOR - y >= HudPen.CARD_H[2]);
        } catch (LinkageError ignored) {
            // an older Core: it shows every note it has
        }
        return y;
    }

    /**
     * How far right of its place a note is drawn: coming in, an ease-out with a small overshoot (it glides past its
     * place by a pixel or two and settles back); going, it speeds up out to the right while it dims.
     */
    private static int slide(long age, long left, int width) {
        int span = width + NOTE_OFF;
        if (age >= 0 && age < NOTE_SLIDE) {
            moving = true;
            double t = age / (double) NOTE_SLIDE;
            double u = t - 1.0;
            double back = 1.0 + 1.8 * u * u * u + 0.8 * u * u;       // ease-out-back, about 2% past the place
            return (int) Math.round((1.0 - back) * span);
        }
        if (left >= 0 && left < NOTE_FADE) {
            moving = true;
            double t = 1.0 - left / (double) NOTE_FADE;
            return (int) Math.round(t * t * t * span);
        }
        return 0;
    }

    /**
     * A note's rows in at most {@code max} lines: each row on its own line (evened out when it wraps); if that takes
     * too many, all of them flowed together; then without the last row ("Next: ...", the bar at the top says that
     * too), stacked or flowed. Still too long: nothing is cut (Robb 2026-12-13: the popups "zeigen nicht alles an"),
     * the text turns over in pages of {@code max} lines while the note stays ({@code read}: 0 when it came, 1 when
     * it goes; Core's HudNotes gives such a note more time).
     */
    private static List<List<HudText.Run>> noteBody(List<Component> rows, boolean fading, int max, double read) {
        List<List<HudText.Run>> parts = new ArrayList<>();
        for (Component row : rows) {
            List<HudText.Run> runs = HudText.runs(row);
            if (!HudText.blank(runs)) {
                parts.add(fading ? tinted(runs, PanelPalette.DIM, null) : runs);
            }
        }
        if (parts.isEmpty() || max <= 0) {
            return List.of();
        }
        List<List<HudText.Run>> out = stacked(parts, parts.size());
        if (out.size() <= max) {
            return out;
        }
        out = flowed(parts, Integer.MAX_VALUE);
        if (out.size() <= max) {
            return out;
        }
        List<List<HudText.Run>> kept = parts;
        if (parts.size() >= 2) {
            List<List<HudText.Run>> fewer = parts.subList(0, parts.size() - 1);
            out = stacked(fewer, fewer.size());
            if (out.size() <= max) {
                return out;
            }
            out = flowed(fewer, Integer.MAX_VALUE);
            if (out.size() <= max) {
                return out;
            }
            kept = fewer;
        }
        return page(flowed(kept, Integer.MAX_VALUE), max, read);
    }

    /** The page of {@code lines} ({@code max} lines each) that is up at {@code read} (0..1 of the note's time). */
    static <T> List<T> page(List<T> lines, int max, double read) {
        if (lines.size() <= max || max <= 0) {
            return lines;
        }
        int pages = (lines.size() + max - 1) / max;
        int at = Math.max(0, Math.min(pages - 1, (int) Math.floor(Math.max(0.0, read) * pages)));
        return lines.subList(at * max, Math.min(lines.size(), (at + 1) * max));
    }

    /** The first {@code keep} parts, each from its own line, whole (the caller pages what does not fit). */
    private static List<List<HudText.Run>> stacked(List<List<HudText.Run>> parts, int keep) {
        List<List<HudText.Run>> out = new ArrayList<>();
        for (int i = 0; i < keep; i++) {
            out.addAll(HudText.balanced(parts.get(i), NOTE_TEXT, Integer.MAX_VALUE));
        }
        return out;
    }

    /** All parts as one text in at most {@code max} lines (cut on an ellipsis beyond that). */
    private static List<List<HudText.Run>> flowed(List<List<HudText.Run>> parts, int max) {
        List<HudText.Run> all = new ArrayList<>();
        for (List<HudText.Run> part : parts) {
            if (!all.isEmpty()) {
                all.add(new HudText.Run(" ", part.get(0).tint(), false));
            }
            all.addAll(part);
        }
        return all.isEmpty() ? List.of() : HudText.balanced(all, NOTE_TEXT, max);
    }

    private static List<HudText.Run> tinted(List<HudText.Run> runs, int tint, Boolean bold) {
        List<HudText.Run> out = new ArrayList<>(runs.size());
        for (HudText.Run run : runs) {
            out.add(new HudText.Run(run.text(), tint, bold == null ? run.bold() : bold));
        }
        return out;
    }

    private static void lines(HudPen pen, List<List<HudText.Run>> lines, int tx, int y, int state) {
        for (int i = 0; i < lines.size() && i < CARD_LINES; i++) {
            pen.at(tx);
            int row = y + 3 + HudPen.LINE * i + HudPen.TEXT_RISE;
            for (HudText.Run run : lines.get(i)) {
                pen.text(run.text(), PanelPalette.card(state, row, run.tint()), run.bold());
            }
        }
    }

    /** The palette colour nearest a note's own (green for done, gold for new, ...). */
    private static int noteAccent(TextColor color) {
        if (color == null) {
            return PanelPalette.ABSORB;
        }
        int rgb = color.value();
        int best = PanelPalette.ABSORB;
        long bestD = Long.MAX_VALUE;
        for (int index : NOTE_ACCENTS) {
            int c = PanelPalette.PALETTE[index];
            long dr = ((rgb >> 16) & 255) - ((c >> 16) & 255);
            long dg = ((rgb >> 8) & 255) - ((c >> 8) & 255);
            long db = (rgb & 255) - (c & 255);
            long d = dr * dr * 3 + dg * dg * 4 + db * db * 2;
            if (d < bestD) {
                bestD = d;
                best = index;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ cards

    /** The mission card is at least this wide, so it is the most present thing under the compass. */
    private static final int MISSION_MIN = 150;
    /*
     * Every other card is exactly as wide as the mission and lower than it: 2026-12-09 (Robb: "ich dachte eher, wir
     * haben da eine art großen balken ... alles was darunter is, is eher kleiner. also aktuell, gibts sachen, die
     * dann darunter stehen, aber wesentlich länger sind"). One width makes the right column one clean block.
     */
    /** A card under the mission: two lines of text at most (a card made of rows: one line per row, three rows). */
    private static final int SIDE_LINES = 2;

    /**
     * Draws the cards from {@code top} (px below the radar block's top) down and returns where the notes start.
     * 2026-12-06 (Robb: "die aktuelle mission sollte dort immer an oberster stelle und am präsentesten sein. alles,
     * was danach kommt, is geordnet darunter"): the task at hand (the best {@link HudTop.Tier#PROGRESS} claim: a
     * tutorial step, the tracked quest; without one, the best hint) is the mission card, always first, with its own
     * gilded header; every other card comes under it in Core's order.
     */
    static int cards(HudPen pen, Player player, int state, int top) {
        List<HudTop.Card> cards = HudTop.cards(player, MAX_CARDS + 1);
        HudTop.Card mission = null;
        for (HudTop.Tier want : new HudTop.Tier[] {HudTop.Tier.PROGRESS, HudTop.Tier.HINT}) {
            for (HudTop.Card card : cards) {
                if (card.tier() == want && !HudText.blank(HudText.runs(card.text()))) {
                    mission = card;
                    break;
                }
            }
            if (mission != null) {
                break;
            }
        }
        int y = top;
        int drawn = 0;
        int widest = MISSION_MIN;
        if (mission != null) {
            int[] drawnAt = mission(pen, state, y, mission);
            y = drawnAt[0];
            widest = Math.max(MISSION_MIN, drawnAt[1]);
            drawn++;
        }
        for (HudTop.Card card : cards) {
            if (card == mission) {
                continue;
            }
            if (mission != null && card.tier() == HudTop.Tier.PROGRESS) {
                continue;                                   // one quest: a second task never gets a card of its own
            }
            if (drawn >= MAX_CARDS) {
                break;
            }
            int next = card(pen, state, y, card, widest);
            if (next < 0) {
                break;
            }
            if (next > y) {
                drawn++;
            }
            y = next;
        }
        return y;
    }

    /**
     * A card's lines: one line per row when its title is made of rows ({@link HudText#rows}), cut short on an
     * ellipsis, up to {@code rowLines} rows; else the title wrapped and evened out in up to {@code maxLines} lines.
     */
    private static List<List<HudText.Run>> layout(List<HudText.Run> runs, int width, int maxLines, int rowLines) {
        List<List<HudText.Run>> rows = HudText.rows(runs);
        if (rows.size() <= 1) {
            return HudText.balanced(rows.isEmpty() ? runs : rows.get(0), width, maxLines);
        }
        List<List<HudText.Run>> out = new ArrayList<>();
        for (List<HudText.Run> row : rows) {
            if (out.size() >= rowLines) {
                break;
            }
            out.addAll(HudText.wrap(row, width, 1));
        }
        return out;
    }

    /**
     * The mission: a gilded header plate with the word, the task itself on a plate under it, as wide as each other.
     * Returns where the next card starts and how wide this one was drawn.
     */
    private static int[] mission(HudPen pen, int state, int y, HudTop.Card card) {
        // the way (an arrow and the metres the lessons write into their bar) moves up into the header: a drawn
        // arrow, which the vanilla font cannot give (2026-12-06, Robb: "oben rechts ... ein kleiner Pfeil")
        Way way = way(HudText.runs(card.text()));
        List<List<HudText.Run>> lines = layout(way.rest(), CARD_TEXT, CARD_LINES, CARD_LINES);
        int n = Math.max(1, Math.min(CARD_LINES, lines.size()));
        int textW = 0;
        for (List<HudText.Run> line : lines) {
            textW = Math.max(textW, HudText.width(line));
        }
        BarChrome.Icon icon = card.icon() == null ? BarChrome.Icon.QUEST : card.icon();
        int iconW = icon.size() + 3;
        String word = "MISSION";
        int wayW = way.direction() < 0 ? 0 : 6 + 8 + (way.metres().isEmpty() ? 0 : 1 + HudPen.textWidth(way.metres(), false));
        int width = Math.max(MISSION_MIN, 6 + Math.max(textW, iconW + HudPen.textWidth(word, true) + wayW) + 5);
        int hh = HudPen.CARD_H[0];
        int bh = HudPen.CARD_H[n - 1];
        if (y + hh + 1 + bh > CARD_FLOOR) {
            return new int[] {y, 0};
        }
        int x0 = HudPen.RADAR_W - width;
        pen.at(x0).card(1, width, PanelPalette.card(state, y, PanelPalette.WHITE));
        pen.at(x0 + 2).accent(1, PanelPalette.card(state, y + 2, PanelPalette.LEVEL));
        pen.at(x0 + 6).tiny(icon, PanelPalette.card(state, y + 3 + (7 - icon.size()) / 2, PanelPalette.LEVEL));
        pen.at(x0 + 6 + iconW);
        pen.text(word, PanelPalette.card(state, y + 3 + HudPen.TEXT_RISE, PanelPalette.LEVEL), true);
        if (way.direction() >= 0) {
            int metresW = way.metres().isEmpty() ? 0 : 1 + HudPen.textWidth(way.metres(), false);
            int ax = x0 + width - 5 - metresW - 8;
            pen.at(ax).way(way.direction(), PanelPalette.card(state, y + 3, PanelPalette.WHITE));
            if (!way.metres().isEmpty()) {
                pen.at(ax + 8 + 1);
                pen.text(way.metres(), PanelPalette.card(state, y + 3 + HudPen.TEXT_RISE, PanelPalette.WHITE), false);
            }
        }
        int by = y + hh + 1;
        pen.at(x0).card(n, width, PanelPalette.card(state, by, PanelPalette.WHITE));
        pen.at(x0 + 2).accent(n, PanelPalette.card(state, by + 2, accent(card)));
        lines(pen, lines, x0 + 6, by, state);
        if (strip(card)) {
            int px = (int) Math.round(Math.max(0f, Math.min(1f, card.progress())) * (width - 4));
            if (px > 0) {
                pen.at(x0 + 2).fill(HudPen.Fill.XP, px, PanelPalette.card(state, by + bh - 4, HudText.bar(card.color())));
            }
        }
        return new int[] {by + bh + CARD_GAP, width};
    }

    /** A card's way: the arrow's direction (0..7 eighths clockwise from ahead, -1 for none), the metres, the rest. */
    record Way(int direction, String metres, List<HudText.Run> rest) {
    }

    private static final String WAY_ARROWS = "\u2191\u2197\u2192\u2198\u2193\u2199\u2190\u2196";
    private static final java.util.regex.Pattern WAY = java.util.regex.Pattern.compile(
            "\\s*(?:[\u00b7\u2022|-]\\s*)?([" + WAY_ARROWS + "])\\s*(\\d{1,5}\\s?m\\b)");

    /**
     * Finds the first way arrow with its metres in {@code runs} (as the lessons write it: {@code "· ↗ 42m"}; an
     * arrow without metres is ordinary text) and cuts it, the separator before it and the metres out of the text.
     */
    static Way way(List<HudText.Run> runs) {
        StringBuilder all = new StringBuilder();
        for (HudText.Run run : runs) {
            all.append(run.text());
        }
        java.util.regex.Matcher m = WAY.matcher(all);
        if (!m.find()) {
            return new Way(-1, "", runs);
        }
        int direction = WAY_ARROWS.indexOf(m.group(1).charAt(0));
        String metres = m.group(2).replace(" ", "");
        int cutFrom = m.start();
        int cutTo = m.end();
        List<HudText.Run> rest = new java.util.ArrayList<>();
        int at = 0;
        for (HudText.Run run : runs) {
            String text = run.text();
            int from = at;
            int to = at + text.length();
            at = to;
            if (to <= cutFrom || from >= cutTo) {
                rest.add(run);
                continue;
            }
            String kept = text.substring(0, Math.max(0, cutFrom - from)) + text.substring(Math.min(text.length(), cutTo - from));
            if (!kept.isEmpty()) {
                rest.add(new HudText.Run(kept, run.tint(), run.bold()));
            }
        }
        // a separator left hanging at the end (the arrow was the last part)
        while (!rest.isEmpty()) {
            HudText.Run last = rest.get(rest.size() - 1);
            String t = last.text().replaceAll("[\\s\u00b7\u2022]+$", "");
            if (t.equals(last.text())) {
                break;
            }
            rest.remove(rest.size() - 1);
            if (!t.isEmpty()) {
                rest.add(new HudText.Run(t, last.tint(), last.bold()));
                break;
            }
        }
        return new Way(direction, metres, rest);
    }

    /**
     * One card under the mission at {@code y}, as wide as {@code widest} (the mission's width, the column's): where
     * the next one starts, {@code y} itself for an empty one, -1 without room.
     */
    private static int card(HudPen pen, int state, int y, HudTop.Card card, int widest) {
        List<HudText.Run> runs = HudText.runs(card.text());
        BarChrome.Icon icon = card.icon();
        if (HudText.blank(runs) && icon == null) {
            return y;
        }
        int iconW = icon == null ? 0 : icon.size() + 3;
        // the right column has one width, the mission's: every card under it is exactly as wide, and lower
        int width = Math.max(MISSION_MIN, widest);
        int textMax = width - 6 - iconW - 5;
        List<List<HudText.Run>> lines = layout(runs, textMax, SIDE_LINES, CARD_LINES);
        int n = Math.max(1, Math.min(CARD_LINES, lines.size()));
        int h = HudPen.CARD_H[n - 1];
        if (y + h > CARD_FLOOR) {
            return -1;
        }
        int x0 = HudPen.RADAR_W - width;

        pen.at(x0).card(n, width, PanelPalette.card(state, y, PanelPalette.WHITE));
        pen.at(x0 + 2).accent(n, PanelPalette.card(state, y + 2, accent(card)));
        if (icon != null) {
            int iy = y + 3 + (7 - icon.size()) / 2;
            pen.at(x0 + 6).tiny(icon, PanelPalette.card(state, iy, PanelPalette.WHITE));
        }
        int tx = x0 + 6 + iconW;
        for (int i = 0; i < lines.size() && i < CARD_LINES; i++) {
            pen.at(tx);
            int row = y + 3 + HudPen.LINE * i + HudPen.TEXT_RISE;
            for (HudText.Run run : lines.get(i)) {
                pen.text(run.text(), PanelPalette.card(state, row, run.tint()), run.bold());
            }
        }
        if (strip(card)) {
            int stripW = width - 4;
            int px = (int) Math.round(Math.max(0f, Math.min(1f, card.progress())) * stripW);
            if (px > 0) {
                // the 2 px strips sit one pixel under their row: the well is rows h-3, h-2
                pen.at(x0 + 2).fill(HudPen.Fill.XP, px,
                        PanelPalette.card(state, y + h - 4, HudText.bar(card.color())));
            }
        }
        return y + h + CARD_GAP;
    }

    /** A card's accent: the colour of the frame its bar wears at the top. */
    private static int accent(HudTop.Card card) {
        BarChrome.Family family = card.family();
        if (family != null) {
            return switch (family) {
                case BOSS, PHASE -> PanelPalette.FAM_BOSS;
                case QUEST -> PanelPalette.FAM_QUEST;
                case HINT -> PanelPalette.BAR_PINK;
                case EVENT -> PanelPalette.FAM_EVENT;
                case GATHER -> PanelPalette.FAM_GATHER;
                case ISLAND -> PanelPalette.FAM_ISLAND;
                case DUNGEON -> PanelPalette.FOCUS_IDLE;
                case RITUAL -> PanelPalette.FAM_RITUAL;
            };
        }
        return switch (card.tier()) {
            case BOSS, DETAIL -> PanelPalette.FAM_BOSS;
            case EVENT -> PanelPalette.FAM_EVENT;
            case PROGRESS -> PanelPalette.FAM_QUEST;
            case STATUS -> PanelPalette.FAM_ISLAND;
            case HINT -> PanelPalette.BAR_PINK;
        };
    }

    /** Hints are a line, not a bar: no strip. */
    private static boolean strip(HudTop.Card card) {
        return card.tier() != HudTop.Tier.HINT && card.color() != net.kyori.adventure.bossbar.BossBar.Color.PINK
                && card.family() != BarChrome.Family.HINT;
    }

    // ------------------------------------------------------------------ swing ring

    /**
     * The swing ring round the crosshair (2026-12-04, after the playtest: the charge was only readable from the
     * vanilla attack indicator, which says how full a swing is but not from when it counts). A dark track, the arc
     * that fills with the charge, and the whole ring lit once a swing counts in full; red for a moment after a
     * swing that came too early, with the words the first few times.
     */
    static void swing(HudPen pen, Player player) {
        de.aetherion.items.combat.system.CombatSystem.Swing swing =
                de.aetherion.items.combat.system.CombatSystem.swing(player);
        if (swing == null) {
            return;
        }
        int x = -HudPen.SWING_SIZE / 2;
        int y = -HudPen.SWING_SIZE / 2;
        switch (swing.look()) {
            case EARLY -> pen.at(x).swing(HudPen.SWING_FLASH, PanelPalette.focus(y, PanelPalette.DENY));
            case CLEAN -> pen.at(x).swing(HudPen.SWING_FLASH, PanelPalette.focus(y, PanelPalette.FOCUS_HOT));
            case LIT -> pen.at(x).swing(HudPen.SWING_FLASH, PanelPalette.focus(y, PanelPalette.WHITE));
            case READY -> pen.at(x).swing(8, PanelPalette.focus(y, PanelPalette.WHITE));
            default -> {
                pen.at(x).swing(8, PanelPalette.focus(y, PanelPalette.STRIP_TRACK));
                if (swing.eighths() > 0) {
                    pen.at(x).swing(swing.eighths(), PanelPalette.focus(y, PanelPalette.FOCUS_IDLE));
                }
            }
        }
        if (swing.words() != null && HudFocus.current(player) == null) {
            label(pen, swing.words(), HudPen.SWING_SIZE / 2 + 5);
        }
    }

    // ------------------------------------------------------------------ focus

    /** Draws this player's focus element, if one is up. */
    static void focus(HudPen pen, Player player) {
        HudFocus.Focus focus = HudFocus.current(player);
        if (focus == null) {
            return;
        }
        if (slimFocus(focus)) {
            slim(pen, focus);
            return;
        }
        int x0 = -HudPen.FOCUS_W / 2;
        int y = FOCUS_Y;
        int tint = tint(focus.tint());
        pen.at(x0).focusFrame(PanelPalette.focus(y, PanelPalette.WHITE));
        if (focus.icon() != null) {
            int s = focus.icon().size();
            pen.at(x0 + 1 + (10 - s) / 2).tiny(focus.icon(), PanelPalette.focus(y + 1 + (9 - s) / 2, PanelPalette.WHITE));
        }
        int wx = x0 + WELL_X;
        // the 7 px fill strips sit one pixel under their row: the well is rows 2..8
        int fillRow = y + 1;
        if (focus.track()) {
            track(pen, focus, wx, fillRow, y);
        } else if (focus.fill() >= 0f) {
            int px = (int) Math.round(focus.fill() * WELL_W);
            if (focus.fill() > 0f && px == 0) {
                px = 1;
            }
            if (px > 0) {
                pen.at(wx).fill(HudPen.Fill.CD, px, PanelPalette.focus(fillRow, tint));
            }
            int n = focus.notches();
            for (int k = 1; k < n; k++) {
                pen.at(wx + (int) Math.round(k * WELL_W / (double) n)).fill(HudPen.Fill.CD, 1,
                        PanelPalette.focus(fillRow, PanelPalette.NOTCH));
            }
        }
        int below = y + HudPen.FOCUS_H + 1;
        if (focus.time() >= 0f) {
            int timeTint = tint(focus.timeTint() == null ? focus.tint() : focus.timeTint());
            pen.at(wx).fill(HudPen.Fill.XP, WELL_W, PanelPalette.focus(below - 1, PanelPalette.STRIP_TRACK));
            int px = (int) Math.round(focus.time() * WELL_W);
            if (px > 0) {
                pen.at(wx).fill(HudPen.Fill.XP, px, PanelPalette.focus(below - 1, timeTint));
            }
            below += 3;
        }
        label(pen, focus.label(), below + 2);
    }

    private static boolean slimFocus(HudFocus.Focus focus) {
        try {
            return HudFocus.slim(focus);
        } catch (LinkageError older) {
            return false;
        }
    }

    /** A slim element: a thin strip {@link #SLIM_W} wide under the crosshair and one short line, nothing else. */
    private static void slim(HudPen pen, HudFocus.Focus focus) {
        int x0 = -SLIM_W / 2;
        int y = FOCUS_Y + 4;
        pen.at(x0).fill(HudPen.Fill.XP, SLIM_W, PanelPalette.focus(y, PanelPalette.STRIP_TRACK));
        if (focus.fill() > 0f) {
            int px = Math.max(1, (int) Math.round(focus.fill() * SLIM_W));
            pen.at(x0).fill(HudPen.Fill.XP, px, PanelPalette.focus(y, tint(focus.tint())));
        }
        // marks across the strip (the woodcutter's: one for every hit the trunk needs)
        int n = Math.min(12, focus.notches());
        for (int k = 1; k < n; k++) {
            pen.at(x0 + (int) Math.round(k * SLIM_W / (double) n)).fill(HudPen.Fill.XP, 1,
                    PanelPalette.focus(y, PanelPalette.NOTCH));
        }
        String text = focus.label();
        if (text == null || text.isBlank()) {
            return;
        }
        List<List<HudText.Run>> lines = HudText.balanced(HudText.legacy(text, PanelPalette.WHITE), LABEL_W, 1);
        if (lines.isEmpty()) {
            return;
        }
        List<HudText.Run> line = lines.get(0);
        int x = -HudText.width(line) / 2;
        int row = y + 4 + HudPen.TEXT_RISE;
        pen.at(x + 1);
        for (HudText.Run run : line) {
            pen.text(run.text(), PanelPalette.focus(row + 1, PanelPalette.NOTCH), run.bold());
        }
        pen.at(x);
        for (HudText.Run run : line) {
            pen.text(run.text(), PanelPalette.focus(row, run.tint()), run.bold());
        }
    }

    private static void track(HudPen pen, HudFocus.Focus focus, int wx, int fillRow, int y) {
        int cells = focus.cells();
        boolean lit = focus.tint() == HudFocus.Tint.HOT || focus.tint() == HudFocus.Tint.GOOD;
        int zoneFrom = cellX(wx, cells, focus.zoneFrom());
        int zoneTo = cellX(wx, cells, focus.zoneFrom() + focus.zoneSize());
        if (focus.zoneSize() > 0 && zoneTo > zoneFrom) {
            pen.at(zoneFrom).fill(HudPen.Fill.CD, zoneTo - zoneFrom,
                    PanelPalette.focus(fillRow, lit ? PanelPalette.CD_READY : PanelPalette.FOCUS_ZONE));
        }
        if (focus.bestSize() > 0) {
            int bestFrom = cellX(wx, cells, focus.bestFrom());
            int bestTo = cellX(wx, cells, focus.bestFrom() + focus.bestSize());
            if (bestTo > bestFrom) {
                pen.at(bestFrom).fill(HudPen.Fill.CD, bestTo - bestFrom,
                        PanelPalette.focus(fillRow, lit ? PanelPalette.FOCUS_HOT : PanelPalette.FAM_BOSS));
            }
        }
        if (focus.marker() >= 0 && focus.marker() < cells) {
            int left = cellX(wx, cells, focus.marker());
            int right = cellX(wx, cells, focus.marker() + 1);
            int mx = (left + right) / 2 - 1;
            int markerTint = focus.markerTint() != null ? tint(focus.markerTint())
                    : focus.tint() == HudFocus.Tint.HOT ? PanelPalette.FOCUS_HOT
                    : focus.tint() == HudFocus.Tint.GOOD ? PanelPalette.CD_READY : PanelPalette.WHITE;
            BarChrome.Icon rider = markerIcon(focus);
            if (rider != null) {
                // the fish on the line: the lit tick says where exactly, the small icon rides on it
                int s = rider.size();
                int tint = focus.markerTint() != null ? markerTint : PanelPalette.WHITE;
                pen.at(mx).marker(PanelPalette.focus(y - 1, markerTint));
                pen.at((left + right) / 2 - s / 2).tiny(rider, PanelPalette.focus(y + 1 + (9 - s) / 2, tint));
            } else {
                pen.at(mx).marker(PanelPalette.focus(y - 1, markerTint));
            }
        }
    }

    private static BarChrome.Icon markerIcon(HudFocus.Focus focus) {
        try {
            return focus.markerIcon();
        } catch (LinkageError older) {
            return null;
        }
    }

    /** Left edge of track cell {@code i} (cell {@code cells} = the well's right edge). */
    private static int cellX(int wx, int cells, int i) {
        int c = Math.max(0, Math.min(cells, i));
        return wx + (int) Math.round(c * WELL_W / (double) Math.max(1, cells));
    }

    /** What to do now, centred under the element, with a hard ink shadow so it reads over sky and snow. */
    private static void label(HudPen pen, String text, int top) {
        if (text == null || text.isBlank()) {
            return;
        }
        List<List<HudText.Run>> lines = HudText.balanced(HudText.legacy(text, PanelPalette.WHITE), LABEL_W, 2);
        for (int i = 0; i < lines.size(); i++) {
            List<HudText.Run> line = lines.get(i);
            int w = HudText.width(line);
            int x = -w / 2;
            int row = top + HudPen.LINE * i + HudPen.TEXT_RISE;
            pen.at(x + 1);
            for (HudText.Run run : line) {
                pen.text(run.text(), PanelPalette.focus(row + 1, PanelPalette.NOTCH), run.bold());
            }
            pen.at(x);
            for (HudText.Run run : line) {
                pen.text(run.text(), PanelPalette.focus(row, run.tint()), run.bold());
            }
        }
    }

    private static int tint(HudFocus.Tint tint) {
        if (tint == null) {
            return PanelPalette.WHITE;
        }
        return switch (tint) {
            case IDLE -> PanelPalette.FOCUS_IDLE;
            case CALM -> PanelPalette.FAM_GATHER;
            case READY -> PanelPalette.FAM_BOSS;
            case HOT -> PanelPalette.FOCUS_HOT;
            case GOOD -> PanelPalette.CD_READY;
            case WARN -> PanelPalette.FAM_EVENT;
            case BAD -> PanelPalette.DENY;
            case MAGIC -> PanelPalette.FAM_RITUAL;
        };
    }
}
