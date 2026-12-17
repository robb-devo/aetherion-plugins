package de.aetherion.quests.isle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * The island errands as tracked quests (round islelife, 2026-12-17; Robb: "hettie comb ... nimmt man die quest an,
 * passiert nichts. quests, sollen doch oben rechts angezeigt werden ... auch mit weg weisern?"): which errand leads
 * the arrows, and what its card top right says. Pure, no Bukkit: {@link IsleErrands} feeds it and draws the result.
 *
 * <p>The lead: what was taken up last leads. An errand takes the lead when it is accepted (and again when the player
 * asks its giver about it); a quest takes it when it becomes the held quest. Nothing announces the latter, so each
 * errand remembers the quest that was held when it took the lead: once another quest is held, that quest came later
 * and leads. When the leading errand is done or given up, the next newest errand leads if no quest came after it,
 * else the quest (and with neither, the soft hint).
 */
final class ErrandTrack {

    private ErrandTrack() {
    }

    /** One errand a player holds (accepted, not done yet): when it took the lead last, the quest held then. */
    record Open(String id, long lead, String quest) {
    }

    /**
     * The errand the arrows lead to, or null when the held quest (or, without one, the hint) leads. {@code questNow}:
     * the id of the quest held now (tracked, or the one active or ready), null for none.
     */
    static String leader(Collection<Open> open, String questNow) {
        Open newest = null;
        if (open != null) {
            for (Open o : open) {
                if (o == null || o.id() == null) {
                    continue;
                }
                if (newest == null || o.lead() > newest.lead()
                        || (o.lead() == newest.lead() && o.id().compareTo(newest.id()) < 0)) {
                    newest = o;
                }
            }
        }
        if (newest == null) {
            return null;
        }
        if (questNow == null || questNow.isBlank() || same(questNow, newest.quest())) {
            return newest.id();
        }
        return null; // a quest was taken up after the newest errand: it leads
    }

    private static boolean same(String a, String b) {
        return a != null && b != null && a.toLowerCase(Locale.ROOT).equals(b.toLowerCase(Locale.ROOT));
    }

    /**
     * A hint short enough for a line: the whole hint when it has at most {@code max} characters, else its first
     * sentence when that does, else cut at a word with an ellipsis.
     */
    static String shortHint(String hint, int max) {
        if (hint == null) {
            return "";
        }
        String h = hint.strip();
        if (h.length() <= max) {
            return h;
        }
        String first = firstSentence(h);
        if (first.length() < h.length() && first.length() <= max) {
            return first;
        }
        int cut = h.lastIndexOf(' ', Math.max(1, max - 1));
        if (cut < max / 2) {
            cut = max - 1;
        }
        return h.substring(0, cut).stripTrailing() + "\u2026";
    }

    /** The text up to the end of its first sentence (". ", "! ", "? ", "… "), or all of it. */
    static String firstSentence(String text) {
        String h = text == null ? "" : text.strip();
        for (int i = 0; i < h.length() - 1; i++) {
            char c = h.charAt(i);
            if ((c == '.' || c == '!' || c == '?' || c == '\u2026') && h.charAt(i + 1) == ' ') {
                return h.substring(0, i + 1);
            }
        }
        return h;
    }

    /** The eight arrows of the cards and the compass, clockwise from straight ahead. */
    static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

    /** The arrow toward (dx, dz) for someone facing {@code yaw}. */
    static String arrow(float yaw, double dx, double dz) {
        double target = Math.toDegrees(Math.atan2(-dx, dz));
        double diff = target - yaw;
        while (diff < -180.0) {
            diff += 360.0;
        }
        while (diff > 180.0) {
            diff -= 360.0;
        }
        int index = (int) Math.round(diff / 45.0);
        if (index < 0) {
            index += 8;
        }
        if (index >= 8) {
            index = 0;
        }
        return ARROWS[index];
    }

    /**
     * The card's text (legacy colours; {@code ¦} parts its rows, the pack HUD draws each on a line of its own): the
     * head (the errand's title with its count, a race's clock), then the next hint in its rows, or the way back to its
     * giver once every spot is found. The leading errand also carries the way (" · ↗ 42m"), which the mission card
     * draws as its header arrow.
     */
    static String card(String head, List<String> hint, boolean ready, String back, String way) {
        StringBuilder out = new StringBuilder(head == null ? "" : head);
        if (ready) {
            if (back != null && !back.isBlank()) {
                out.append(" §8¦ §a").append(back);
            }
        } else if (hint != null) {
            for (String row : hint) {
                if (row != null && !row.isBlank()) {
                    out.append(" §8¦ §7").append(row);
                }
            }
        }
        if (way != null && !way.isBlank()) {
            out.append(way);
        }
        return out.toString();
    }

    /**
     * The head row: "Errand · Title 1/3" (and a race's clock), without the word when the row would be wider than
     * {@code maxPx} as {@code width} measures it.
     */
    static String head(String word, String title, int found, int total, String clock, int maxPx,
                       ToIntFunction<String> width) {
        String count = " §7" + Math.max(0, Math.min(found, total)) + "/" + total;
        String tail = clock == null || clock.isBlank() ? "" : " §8· §c" + clock;
        String bare = "§f" + title + count + tail;
        if (word == null || word.isBlank()) {
            return bare;
        }
        String full = "§6" + word + " §8· " + bare;
        return width == null || width.applyAsInt(full) <= maxPx ? full : bare;
    }

    /**
     * A hint laid into at most {@code maxRows} rows of at most {@code maxPx} each (as {@code width} measures them),
     * broken between words; a hint that needs more is shortened to its first sentence first ({@link #shortHint}), and
     * what still does not fit ends the last row with an ellipsis.
     */
    static List<String> rows(String hint, int maxPx, int maxRows, ToIntFunction<String> width) {
        if (hint == null || hint.isBlank() || maxRows <= 0) {
            return new ArrayList<>();
        }
        List<String> laid = lay(hint.strip(), maxPx, width);
        if (laid.size() <= maxRows) {
            return laid;
        }
        List<String> first = lay(firstSentence(hint), maxPx, width);
        if (first.size() <= maxRows) {
            return first;
        }
        List<String> cut = new ArrayList<>(first.subList(0, maxRows));
        String last = cut.get(maxRows - 1);
        while (!last.isEmpty() && width.applyAsInt(last + "\u2026") > maxPx) {
            int space = last.lastIndexOf(' ');
            last = space > 0 ? last.substring(0, space) : last.substring(0, last.length() - 1);
        }
        cut.set(maxRows - 1, last.stripTrailing() + "\u2026");
        return cut;
    }

    private static List<String> lay(String text, int maxPx, ToIntFunction<String> width) {
        List<String> out = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : text.split(" +")) {
            if (word.isEmpty()) {
                continue;
            }
            String tried = row.length() == 0 ? word : row + " " + word;
            if (row.length() > 0 && width.applyAsInt(tried) > maxPx) {
                out.add(row.toString());
                row = new StringBuilder(word);
            } else {
                row = new StringBuilder(tried);
            }
        }
        if (row.length() > 0) {
            out.add(row.toString());
        }
        return out;
    }

    /** "1:05" / "45s" for a race's clock. */
    static String clock(long seconds) {
        long s = Math.max(0L, seconds);
        if (s >= 60L) {
            return (s / 60L) + ":" + String.format(Locale.ROOT, "%02d", s % 60L);
        }
        return s + "s";
    }

    /** How full the card's strip is: the share of spots found, full once it is ready to hand in. */
    static float progress(int found, int total, boolean ready) {
        if (ready) {
            return 1.0f;
        }
        return total <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, found / (float) total));
    }
}
