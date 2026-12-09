package de.aetherion.items.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Bar titles and focus labels as the HUD draws them: runs of plain text in one palette colour each, measured in
 * the vanilla font, wrapped on spaces. Chat colours map onto the palette's chat row (lifted where the vanilla one
 * would vanish on a dark plate); any other colour takes the nearest chat colour.
 */
final class HudText {

    /** One stretch of text in one colour. */
    record Run(String text, int tint, boolean bold) {
    }

    private static final int[] CHAT = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };
    private static final String ELLIPSIS = "…";

    /** Whose HUD is being drawn: a key binding in a text is named as this player bound it. */
    private static org.bukkit.entity.Player viewer;

    private HudText() {
    }

    /** The panel says whose frame it paints before it lays out any text (the HUD paints on the server thread). */
    static void viewer(org.bukkit.entity.Player player) {
        viewer = player;
    }

    /** Palette index for chat colour {@code 0..15}. */
    static int chat(int code) {
        return code >= 15 || code < 0 ? PanelPalette.WHITE : PanelPalette.CHAT + code;
    }

    /** Palette index of the chat colour nearest {@code color}. */
    static int nearest(TextColor color) {
        if (color == null) {
            return PanelPalette.WHITE;
        }
        int rgb = color.value();
        int best = 15;
        long bestD = Long.MAX_VALUE;
        for (int i = 0; i < CHAT.length; i++) {
            long dr = ((rgb >> 16) & 255) - ((CHAT[i] >> 16) & 255);
            long dg = ((rgb >> 8) & 255) - ((CHAT[i] >> 8) & 255);
            long db = (rgb & 255) - (CHAT[i] & 255);
            long d = dr * dr * 3 + dg * dg * 4 + db * db * 2;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return chat(best);
    }

    /** A component tree (vanilla-font text only; anything in another font is left out). */
    static List<Run> runs(Component component) {
        List<Run> out = new ArrayList<>();
        walk(component, PanelPalette.WHITE, false, out);
        return merge(out);
    }

    /** A {@code §}-coded string. */
    static List<Run> legacy(String text, int tint) {
        List<Run> out = new ArrayList<>();
        legacy(text == null ? "" : text, tint, false, out);
        return merge(out);
    }

    private static void walk(Component component, int tint, boolean bold, List<Run> out) {
        if (component == null) {
            return;
        }
        Key font = component.font();
        if (font != null && !"minecraft".equals(font.namespace())) {
            return;
        }
        int here = component.color() == null ? tint : nearest(component.color());
        TextDecoration.State state = component.decoration(TextDecoration.BOLD);
        boolean b = state == TextDecoration.State.NOT_SET ? bold : state == TextDecoration.State.TRUE;
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            legacy(text.content(), here, b, out);
        } else if (component instanceof net.kyori.adventure.text.KeybindComponent keybind) {
            // the HUD draws text itself and cannot ask the client for a binding: the key the Lullvane client
            // reported stands there, else the default (before 2026-12-06 a key vanished here without a trace, and
            // players looked for a key nobody showed)
            legacy(de.aetherion.core.api.ClientKeys.label(viewer, keybind.keybind(), defaultKey(keybind.keybind())),
                    here, b, out);
        }
        for (Component child : component.children()) {
            walk(child, here, b, out);
        }
    }

    /** The vanilla default key of a binding, in words a player finds on the keyboard. */
    static String defaultKey(String binding) {
        return switch (binding == null ? "" : binding) {
            case "key.swapOffhand" -> "F";
            case "key.sneak" -> "Shift";
            case "key.jump" -> "Space";
            case "key.sprint" -> "Ctrl";
            case "key.use" -> "Right click";
            case "key.attack" -> "Left click";
            case "key.drop" -> "Q";
            case "key.inventory" -> "E";
            case "key.forward" -> "W";
            case "key.back" -> "S";
            case "key.left" -> "A";
            case "key.right" -> "D";
            case "key.chat" -> "T";
            case "key.pickItem" -> "Middle click";
            default -> binding == null ? "" : binding.replace("key.", "");
        };
    }

    /** Legacy codes inside one stretch: a colour switches tint and ends bold, §l bolds, §r returns to the base. */
    private static void legacy(String text, int base, boolean baseBold, List<Run> out) {
        int tint = base;
        boolean bold = baseBold;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                int digit = Character.digit(code, 16);
                if (digit >= 0 || code == 'r' || code == 'l' || code == 'x') {
                    flush(run, tint, bold, out);
                }
                if (digit >= 0) {
                    tint = chat(digit);
                    bold = false;
                } else if (code == 'l') {
                    bold = true;
                } else if (code == 'r') {
                    tint = base;
                    bold = baseBold;
                } else if (code == 'x' && i + 12 < text.length()) {
                    // §x§R§R§G§G§B§B hex colour
                    StringBuilder hex = new StringBuilder(6);
                    for (int k = 0; k < 6; k++) {
                        hex.append(text.charAt(i + 2 + 2 * k));
                    }
                    try {
                        tint = nearest(TextColor.color(Integer.parseInt(hex.toString(), 16)));
                    } catch (NumberFormatException ignored) {
                        // leave the colour
                    }
                    bold = false;
                    i += 12;
                }
                continue;
            }
            run.append(c);
        }
        flush(run, tint, bold, out);
    }

    private static void flush(StringBuilder run, int tint, boolean bold, List<Run> out) {
        if (run.length() > 0) {
            out.add(new Run(run.toString(), tint, bold));
            run.setLength(0);
        }
    }

    private static List<Run> merge(List<Run> runs) {
        List<Run> out = new ArrayList<>(runs.size());
        for (Run run : runs) {
            if (!out.isEmpty()) {
                Run last = out.get(out.size() - 1);
                if (last.tint() == run.tint() && last.bold() == run.bold()) {
                    out.set(out.size() - 1, new Run(last.text() + run.text(), run.tint(), run.bold()));
                    continue;
                }
            }
            out.add(run);
        }
        // trim the ends (bar titles often start or end on spacing)
        while (!out.isEmpty() && out.get(0).text().isBlank()) {
            out.remove(0);
        }
        while (!out.isEmpty() && out.get(out.size() - 1).text().isBlank()) {
            out.remove(out.size() - 1);
        }
        if (!out.isEmpty()) {
            Run first = out.get(0);
            out.set(0, new Run(first.text().stripLeading(), first.tint(), first.bold()));
            Run last = out.get(out.size() - 1);
            out.set(out.size() - 1, new Run(last.text().stripTrailing(), last.tint(), last.bold()));
        }
        return out;
    }

    /**
     * A title's rows: the parts between {@code ¦} marks (2026-12-09, Otto's orders one per line), each trimmed. A
     * title without a mark is one row.
     */
    static List<List<Run>> rows(List<Run> runs) {
        List<List<Run>> rows = new ArrayList<>();
        List<Run> row = new ArrayList<>();
        for (Run run : runs) {
            String text = run.text();
            int from = 0;
            int mark;
            while ((mark = text.indexOf('\u00a6', from)) >= 0) {
                if (mark > from) {
                    row.add(new Run(text.substring(from, mark), run.tint(), run.bold()));
                }
                rows.add(trimmed(row));
                row = new ArrayList<>();
                from = mark + 1;
            }
            if (from < text.length()) {
                row.add(from == 0 ? run : new Run(text.substring(from), run.tint(), run.bold()));
            }
        }
        rows.add(trimmed(row));
        rows.removeIf(HudText::blank);
        return rows;
    }

    private static List<Run> trimmed(List<Run> row) {
        List<Run> out = new ArrayList<>(row);
        while (!out.isEmpty() && out.get(0).text().isBlank()) {
            out.remove(0);
        }
        while (!out.isEmpty() && out.get(out.size() - 1).text().isBlank()) {
            out.remove(out.size() - 1);
        }
        if (!out.isEmpty()) {
            Run first = out.get(0);
            out.set(0, new Run(first.text().stripLeading(), first.tint(), first.bold()));
            Run last = out.get(out.size() - 1);
            out.set(out.size() - 1, new Run(last.text().stripTrailing(), last.tint(), last.bold()));
        }
        return out;
    }

    static int width(List<Run> line) {
        int px = 0;
        for (Run run : line) {
            px += HudPen.textWidth(run.text(), run.bold());
        }
        return px;
    }

    static boolean blank(List<Run> runs) {
        for (Run run : runs) {
            if (!run.text().isBlank()) {
                return false;
            }
        }
        return true;
    }

    /**
     * {@link #wrap}, but with lines of even length: the narrowest width that still needs no more lines than
     * {@code maxWidth} does, so a wrapped title never leaves one word alone on its last line.
     */
    static List<List<Run>> balanced(List<Run> runs, int maxWidth, int maxLines) {
        List<List<Run>> full = wrap(runs, maxWidth, maxLines);
        if (full.size() <= 1) {
            return full;
        }
        int lines = wrap(runs, maxWidth, Integer.MAX_VALUE).size();
        if (lines > maxLines) {
            // cut anyway: keep the full width for as much text as fits
            return full;
        }
        int lo = maxWidth / 2;
        int hi = maxWidth;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (wrap(runs, mid, Integer.MAX_VALUE).size() <= lines) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return wrap(runs, hi, maxLines);
    }

    /**
     * Greedy word wrap into at most {@code maxLines} lines of {@code maxWidth} px. Text never gets shorter
     * unless it would need more lines than that: then the last line ends on an ellipsis.
     */
    static List<List<Run>> wrap(List<Run> runs, int maxWidth, int maxLines) {
        List<List<Run>> lines = new ArrayList<>();
        List<Run> line = new ArrayList<>();
        int lineW = 0;
        boolean cut = false;
        outer:
        for (Run run : runs) {
            String text = run.text();
            int i = 0;
            while (i < text.length()) {
                int space = text.indexOf(' ', i);
                String word = space < 0 ? text.substring(i) : text.substring(i, space + 1);
                i = space < 0 ? text.length() : space + 1;
                int w = HudPen.textWidth(word.stripTrailing(), run.bold());
                int full = HudPen.textWidth(word, run.bold());
                if (lineW > 0 && lineW + w > maxWidth) {
                    lines.add(trimEnd(line));
                    if (lines.size() >= maxLines) {
                        cut = true;
                        break outer;
                    }
                    line = new ArrayList<>();
                    lineW = 0;
                    word = word.stripLeading();
                    w = HudPen.textWidth(word.stripTrailing(), run.bold());
                    full = HudPen.textWidth(word, run.bold());
                }
                if (w > maxWidth) {
                    // one word longer than a line: hard break it
                    StringBuilder piece = new StringBuilder();
                    for (int k = 0; k < word.length(); ) {
                        int cp = word.codePointAt(k);
                        k += Character.charCount(cp);
                        String next = piece.toString() + new String(Character.toChars(cp));
                        if (lineW + HudPen.textWidth(next, run.bold()) > maxWidth && piece.length() > 0) {
                            line.add(new Run(piece.toString(), run.tint(), run.bold()));
                            lines.add(trimEnd(line));
                            if (lines.size() >= maxLines) {
                                cut = true;
                                break outer;
                            }
                            line = new ArrayList<>();
                            lineW = 0;
                            piece.setLength(0);
                        }
                        piece.appendCodePoint(cp);
                    }
                    line.add(new Run(piece.toString(), run.tint(), run.bold()));
                    lineW += HudPen.textWidth(piece.toString(), run.bold());
                    continue;
                }
                line.add(new Run(word, run.tint(), run.bold()));
                lineW += full;
            }
        }
        if (!cut && !line.isEmpty()) {
            lines.add(trimEnd(line));
        }
        if (cut && !lines.isEmpty()) {
            List<Run> last = new ArrayList<>(lines.get(lines.size() - 1));
            int tint = last.isEmpty() ? PanelPalette.WHITE : last.get(last.size() - 1).tint();
            int room = maxWidth - HudPen.textWidth(ELLIPSIS, false);
            while (!last.isEmpty() && width(last) > room) {
                Run tail = last.remove(last.size() - 1);
                String t = tail.text();
                if (t.length() > 1) {
                    last.add(new Run(t.substring(0, t.offsetByCodePoints(t.length(), -1)), tail.tint(), tail.bold()));
                }
            }
            last = trimEnd(last);
            last.add(new Run(ELLIPSIS, tint, false));
            lines.set(lines.size() - 1, last);
        }
        return merge2(lines);
    }

    private static List<List<Run>> merge2(List<List<Run>> lines) {
        List<List<Run>> out = new ArrayList<>(lines.size());
        for (List<Run> l : lines) {
            List<Run> m = new ArrayList<>();
            for (Run run : l) {
                if (!m.isEmpty() && m.get(m.size() - 1).tint() == run.tint() && m.get(m.size() - 1).bold() == run.bold()) {
                    Run last = m.remove(m.size() - 1);
                    m.add(new Run(last.text() + run.text(), run.tint(), run.bold()));
                } else {
                    m.add(run);
                }
            }
            if (!m.isEmpty()) {
                out.add(m);
            }
        }
        return out;
    }

    private static List<Run> trimEnd(List<Run> line) {
        List<Run> out = new ArrayList<>(line);
        while (!out.isEmpty()) {
            Run last = out.get(out.size() - 1);
            String t = last.text().stripTrailing();
            if (t.isEmpty()) {
                out.remove(out.size() - 1);
            } else {
                out.set(out.size() - 1, new Run(t, last.tint(), last.bold()));
                break;
            }
        }
        return out;
    }

    /** Palette index for a boss bar colour (the card's progress strip). */
    static int bar(net.kyori.adventure.bossbar.BossBar.Color color) {
        if (color == null) {
            return PanelPalette.BAR_WHITE;
        }
        return switch (color) {
            case PINK -> PanelPalette.BAR_PINK;
            case BLUE -> PanelPalette.BAR_BLUE;
            case RED -> PanelPalette.BAR_RED;
            case GREEN -> PanelPalette.BAR_GREEN;
            case YELLOW -> PanelPalette.BAR_YELLOW;
            case PURPLE -> PanelPalette.BAR_PURPLE;
            case WHITE -> PanelPalette.BAR_WHITE;
        };
    }
}
