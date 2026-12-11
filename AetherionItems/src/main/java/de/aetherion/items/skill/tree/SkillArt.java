package de.aetherion.items.skill.tree;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.aetherion.core.api.BookPage;
import de.aetherion.core.api.TextWidth;
import de.aetherion.items.skill.AetherSkill.Category;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Draws the skill pages (Journal › Skills and the six trees) as inventory titles.
 *
 * <p>The look is data: {@code skilltree-art.json} in the jar, written by
 * {@code AetherionItems/tools/gen_skill_tree_art.py} together with the pack font {@code aetherion:skilltree} and the
 * text fonts {@code aetherion:skt_<y>}. This class only knows anchors (slot middles, the list's bar start) and what
 * each thing's state is; which glyph that means, where it sits against its anchor, how far it advances, the text
 * rows and colours all come from the art file. A new look is a run of the generator, not a Java change.
 *
 * <p>Slots: a node sits on a slot so its tooltip answers the mouse ({@link #nodeSlot}). The page uses the whole
 * window: rows 6..8 are the inventory area and row 9 the hotbar (raw slots 54..89), filled by
 * {@link de.aetherion.core.api.InventoryVeil} while the page is open.
 */
public final class SkillArt {

    /** A node's (or the emblem's) frame and rank pips. */
    public enum Look {
        /** Its tier is not reached yet (or the tree is closed). */
        LOCKED,
        /** Open, rank 0, cannot be learned now (no rank in the node before it, or no free point). */
        DORMANT,
        /** Can be learned: rank 0, 1 or 2. */
        READY_0, READY_1, READY_2,
        /** Has ranks, no point to add one now. */
        OWNED_1, OWNED_2,
        MAXED;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The look of a node with {@code rank} whose rules say {@code check}. */
        public static Look of(int rank, SkillTrees.Check check) {
            if (rank >= TreeNode.RANKS) {
                return MAXED;
            }
            if (check == SkillTrees.Check.OK) {
                return rank <= 0 ? READY_0 : rank == 1 ? READY_1 : READY_2;
            }
            if (rank > 0) {
                return rank == 1 ? OWNED_1 : OWNED_2;
            }
            return check == SkillTrees.Check.TIER || check == SkillTrees.Check.TREE_CLOSED ? LOCKED : DORMANT;
        }
    }

    /** The line into a node from the left: lit once it has a rank, dotted while open, faint while locked. */
    public enum Line {
        LIT, OPEN, LOCKED;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The reset seal: there is something to reset, nothing is spent, or one more click resets. */
    public enum Reset { ON, OFF, ARMED }

    /** One skill on the list page. */
    public record Row(String name, String level, String points, double share, boolean open, String closedNote) {
    }

    /** The list page. {@code sections}: the two section names (gathering, fighting). */
    public record ListView(boolean german, List<String> sections, String footer, List<Row> rows) {
    }

    /** One node of a tree page. */
    public record NodeView(TreeNode node, Look look, Line line) {
    }

    /** A tree page. {@code tiers}: the four tier levels' labels and whether each is reached. */
    public record TreeView(Category skill, boolean german, String level, String points, boolean hasPoints,
                           List<NodeView> nodes, boolean trunkLit, List<String> lanes, List<String> tiers,
                           List<Boolean> tiersOpen, Reset reset) {
    }

    // ------------------------------------------------------------------------------------------------ the art file

    private record Glyph(String ch, int dx, int adv) {
    }

    private static final class Art {
        final Key font;
        final Map<String, Glyph> glyphs = new HashMap<>();
        final Map<String, Key> textFonts = new HashMap<>();
        final Map<String, TextColor> colours = new HashMap<>();
        final JsonObject layout;

        Art(JsonObject root) {
            font = Key.key(root.get("font").getAsString());
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("glyphs").entrySet()) {
                JsonObject g = e.getValue().getAsJsonObject();
                glyphs.put(e.getKey(), new Glyph(new String(Character.toChars(g.get("cp").getAsInt())),
                        g.get("dx").getAsInt(), g.get("adv").getAsInt()));
            }
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("text").entrySet()) {
                textFonts.put(e.getKey(), Key.key(e.getValue().getAsJsonObject().get("font").getAsString()));
            }
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("colours").entrySet()) {
                TextColor colour = TextColor.fromHexString(e.getValue().getAsString());
                if (colour == null) {
                    throw new IllegalStateException("skilltree-art.json: bad colour " + e.getKey());
                }
                colours.put(e.getKey(), colour);
            }
            layout = root.getAsJsonObject("layout");
        }

        int number(String key) {
            return layout.get(key).getAsInt();
        }

        int[] numbers(String key) {
            JsonArray array = layout.getAsJsonArray(key);
            int[] out = new int[array.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = array.get(i).getAsInt();
            }
            return out;
        }

        /**
         * A page colour. Only these may be drawn: the text shader lifts exactly these colours in front of vanilla's
         * "Inventory" label, and a glyph in any other colour would sit behind the page's own sheet.
         */
        TextColor colour(String key) {
            TextColor colour = colours.get(key);
            if (colour == null) {
                throw new IllegalStateException("skilltree-art.json has no colour " + key);
            }
            return colour;
        }
    }

    private static final Art ART = load();

    private static Art load() {
        try (InputStream in = SkillArt.class.getResourceAsStream("/skilltree-art.json")) {
            if (in == null) {
                throw new IllegalStateException("skilltree-art.json is missing from the jar");
            }
            return new Art(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException ex) {
            throw new IllegalStateException("skilltree-art.json cannot be read", ex);
        }
    }

    private SkillArt() {
    }

    // ------------------------------------------------------------------------------------------------ slots

    /** Raw slot of a cell in a six-row chest view: rows 0..5 the chest, 6..8 the inventory area, 9 the hotbar. */
    public static int rawSlot(int row, int column) {
        if (row < 6) {
            return row * 9 + column;
        }
        if (row < 9) {
            return 54 + (row - 6) * 9 + column;
        }
        return 81 + column;
    }

    /** The middle of a slot column, GUI x relative to the window. */
    static int centreX(int column) {
        return 16 + 18 * column;
    }

    /** Where a node's tooltip item sits. */
    public static int nodeSlot(TreeNode node) {
        if (node.emblem()) {
            return ART.number("emblem_slot");
        }
        return rawSlot(ART.numbers("lane_rows")[node.lane()], ART.numbers("tier_cols")[node.tier() - 2]);
    }

    /** The node of {@code skill} on raw slot {@code slot}, or null. */
    public static TreeNode nodeAt(Category skill, int slot) {
        for (TreeNode node : TreeNode.of(skill)) {
            if (nodeSlot(node) == slot) {
                return node;
            }
        }
        return null;
    }

    public static int backSlot() {
        return ART.number("back_slot");
    }

    public static int resetSlot() {
        return ART.number("reset_slot");
    }

    /** The slot row of list entry {@code index} (its whole row answers the mouse). */
    public static int listRow(int index) {
        return ART.numbers("list_rows")[index];
    }

    /** The list entry whose row holds raw slot {@code slot}, or -1. */
    public static int listIndexAt(int slot) {
        int[] rows = ART.numbers("list_rows");
        for (int i = 0; i < rows.length; i++) {
            for (int column = 0; column < 9; column++) {
                if (rawSlot(rows[i], column) == slot) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** True when the art has every glyph a page can ask for (checked by SkillArtTest). */
    static boolean has(String key) {
        return ART.glyphs.containsKey(key);
    }

    static boolean hasText(String key) {
        return ART.textFonts.containsKey(key);
    }

    /** Every colour a page may draw in (the text shader lifts exactly these; checked by SkillArtTest). */
    static java.util.Collection<TextColor> colours() {
        return java.util.Collections.unmodifiableCollection(ART.colours.values());
    }

    // ------------------------------------------------------------------------------------------------ pages

    /** The list page: the six skills down the left, each with its level, XP bar and points to spend. */
    public static Component list(ListView view) {
        Pen pen = new Pen();
        String lang = view.german() ? "de" : "en";
        pen.glyph("sheet.list." + lang, 0);
        pen.glyph("seal.back", centreX(ART.number("back_slot") % 9));
        int[] rows = ART.numbers("list_rows");
        int[] cols = ART.numbers("list_cols");
        int breakAfter = ART.number("list_break");
        List<Row> entries = view.rows();
        // the chain first: the medallions sit on it
        for (int k = 0; k + 1 < entries.size() && k + 1 < rows.length; k++) {
            if (k == breakAfter) {
                continue;
            }
            boolean lit = entries.get(k).open() && entries.get(k + 1).open();
            pen.glyph("chain." + k + (lit ? ".lit" : ".dim"), 0);
        }
        int nameX = ART.number("name_x");
        int rightX = ART.number("right_x");
        int barX0 = ART.number("bar_x0");
        int barX1 = ART.number("bar_x1");
        int[] fills = ART.numbers("fills");
        for (int i = 0; i < entries.size() && i < rows.length; i++) {
            Row row = entries.get(i);
            int mx = centreX(cols[i]);
            pen.glyph("medallion." + i + (row.open() ? ".lit" : ".dim"), mx);
            pen.glyph("list_icon." + i, mx);
            if (!row.open()) {
                pen.glyph("list_haze." + i, mx);
            }
            pen.glyph("track." + i + (row.open() ? ".open" : ".closed"), barX0);
            if (row.open() && row.share() > 0) {
                int length = (int) Math.round(Math.max(0.0d, Math.min(1.0d, row.share())) * (barX1 - barX0 + 1));
                int x = barX0;
                for (int piece : fills) {
                    while (length >= piece) {
                        pen.glyph("fill." + i + "." + piece, x);
                        x += piece;
                        length -= piece;
                    }
                }
            }
            String font = "list_row." + i;
            pen.text(font, row.name(), nameX, ART.colour(row.open() ? "ink" : "pencil"));
            if (row.open()) {
                int levelLeft = pen.textRight(font, row.level(), rightX, ART.colour("ink_soft"));
                if (row.points() != null && !row.points().isEmpty()) {
                    pen.textRight(font, row.points(), levelLeft - 8, ART.colour("amber"));
                }
            } else if (row.closedNote() != null) {
                pen.textRight(font, row.closedNote(), rightX, ART.colour("pencil"));
            }
        }
        List<String> sections = view.sections();
        for (int i = 0; sections != null && i < sections.size(); i++) {
            pen.text("section." + i, sections.get(i), ART.number("section_x"), ART.colour("ink_soft"));
        }
        pen.textCentred("footer", view.footer(), ART.number("footer_x"), ART.colour("faded"));
        return pen.build();
    }

    /** A tree page: the emblem on the left, four lanes of four nodes growing to the right. */
    public static Component tree(TreeView view) {
        Pen pen = new Pen();
        String lang = view.german() ? "de" : "en";
        String skill = view.skill().key();
        pen.glyph("sheet." + skill + "." + lang, 0);
        pen.glyph("seal.back", centreX(ART.number("back_slot") % 9));
        pen.glyph(switch (view.reset()) {
            case ON -> "seal.reset";
            case OFF -> "seal.reset_off";
            case ARMED -> "seal.reset_armed";
        }, centreX(ART.number("reset_slot") % 9));
        pen.glyph(view.trunkLit() ? "trunk.lit" : "trunk.open", 0);
        int[] tierCols = ART.numbers("tier_cols");
        // lines under the nodes
        for (NodeView node : view.nodes()) {
            if (node.node().emblem()) {
                continue;
            }
            int lane = node.node().lane();
            int x = centreX(tierCols[node.node().tier() - 2]);
            String kind = node.node().tier() == 2 ? "stub." : "link.";
            pen.glyph(kind + lane + "." + node.line().key(), x);
        }
        for (NodeView node : view.nodes()) {
            TreeNode n = node.node();
            Look look = node.look();
            if (n.emblem()) {
                int x = centreX(ART.number("emblem_slot") % 9);
                pen.glyph("emblem." + look.key(), x);
                icon(pen, n, look, x, "haze.emblem");
                continue;
            }
            int x = centreX(tierCols[n.tier() - 2]);
            String shape = (n.shape() == TreeNode.Shape.DIAMOND ? "diamond" : "circle") + (n.laneEnd() ? "_end" : "");
            pen.glyph("frame." + n.lane() + "." + shape + "." + look.key(), x);
            icon(pen, n, look, x, "haze." + n.lane() + "." + (n.shape() == TreeNode.Shape.DIAMOND ? "diamond" : "circle"));
        }
        int laneX = ART.number("lane_label_x");
        List<String> lanes = view.lanes();
        for (int lane = 0; lanes != null && lane < lanes.size(); lane++) {
            pen.text("lane." + lane, lanes.get(lane), laneX, ART.colour("faded"));
        }
        for (int t = 0; view.tiers() != null && t < view.tiers().size() && t < tierCols.length; t++) {
            boolean open = view.tiersOpen() != null && t < view.tiersOpen().size() && view.tiersOpen().get(t);
            pen.textCentred("ruler", view.tiers().get(t), centreX(tierCols[t]), ART.colour(open ? "ink_soft" : "pencil"));
        }
        pen.text("header", view.level(), ART.number("header_left_x"), ART.colour("ink"));
        pen.textRight("header", view.points(), ART.number("header_right_x"),
                ART.colour(view.hasPoints() ? "amber" : "faded"));
        return pen.build();
    }

    private static void icon(Pen pen, TreeNode node, Look look, int x, String haze) {
        String key = "icon." + node.id();
        if (look == Look.DORMANT) {
            pen.glyph(key, x, ART.colour("icon_dormant"));
        } else {
            pen.glyph(key, x);
        }
        if (look == Look.LOCKED) {
            pen.glyph(haze, x);
        }
    }

    // ------------------------------------------------------------------------------------------------ the pen

    /**
     * Writes glyphs and text left to right, tracking where the client's pen stands (the title starts at GUI x 8).
     * Runs of one font and colour become one component; every font of the pages carries the pack's move spaces, so
     * moves join whatever run is open.
     */
    private static final class Pen {
        private final TextComponent.Builder out = Component.text();
        private StringBuilder run = new StringBuilder();
        private Key runFont;
        private TextColor runColour;
        private int cursor = 8;

        void glyph(String key, int anchor) {
            glyph(key, anchor, ART.colour("art"));
        }

        void glyph(String key, int anchor, TextColor colour) {
            Glyph glyph = ART.glyphs.get(key);
            if (glyph == null) {
                return;
            }
            moveTo(anchor + glyph.dx());
            append(ART.font, colour, glyph.ch());
            cursor += glyph.adv();
        }

        /** Text whose left edge is {@code x}; returns its right end (the pen after it). */
        int text(String row, String text, int x, TextColor colour) {
            Key font = ART.textFonts.get(row);
            int width = text == null ? 0 : TextWidth.legacy(text);
            if (font == null || text == null || text.isEmpty() || width == TextWidth.UNKNOWN) {
                return x;
            }
            moveTo(x);
            append(font, colour, text);
            cursor += width;
            return cursor;
        }

        /** Text whose last pixel is at {@code right}; returns its left edge. */
        int textRight(String row, String text, int right, TextColor colour) {
            int width = text == null ? 0 : TextWidth.legacy(text);
            if (text == null || text.isEmpty() || width == TextWidth.UNKNOWN) {
                return right;
            }
            int left = right - (width - 1) + 1;
            text(row, text, left, colour);
            return left;
        }

        void textCentred(String row, String text, int centre, TextColor colour) {
            int width = text == null ? 0 : TextWidth.legacy(text);
            if (text == null || text.isEmpty() || width == TextWidth.UNKNOWN) {
                return;
            }
            text(row, text, centre - (width - 1) / 2, colour);
        }

        private void moveTo(int x) {
            if (x == cursor) {
                return;
            }
            if (runFont == null) {
                runFont = ART.font;
                runColour = ART.colour("art");
            }
            run.append(BookPage.space(x - cursor));
            cursor = x;
        }

        private void append(Key font, TextColor colour, String text) {
            if (!font.equals(runFont) || !colour.equals(runColour)) {
                flush();
                runFont = font;
                runColour = colour;
            }
            run.append(text);
        }

        private void flush() {
            if (run.length() > 0) {
                out.append(Component.text(run.toString(), runColour).font(runFont));
            }
            run = new StringBuilder();
        }

        Component build() {
            flush();
            return out.build();
        }
    }
}
