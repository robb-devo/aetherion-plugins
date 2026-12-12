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
 * <p>Pages move: a page that follows another is drawn with the other's glyphs fading out and its own coming in
 * ({@link Motion}). A moving glyph's colour carries its role and the game tick the page was sent; the pack's text
 * shader does the rest ({@code tools/tree_anim.py}, whose numbers reach this class through the art file).
 *
 * <p>Slots: a node sits on a slot so its tooltip answers the mouse ({@link #nodeSlot}). The page uses the whole
 * window: rows 6..8 are the inventory area and row 9 the hotbar (raw slots 54..89), filled by
 * {@link de.aetherion.core.api.InventoryVeil} while the page is open.
 */
public final class SkillArt {

    /** A node's (or the emblem's) seal: how much of its ring is gold, and whether it can be learned now. */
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

    /**
     * How a page comes onto the screen. {@code tick}: the game tick (of the player's world) the page is sent at.
     *
     * @param kind    what happens
     * @param row     list row of the skill whose tree opens or closes (LIST_TO_TREE, TREE_TO_LIST)
     * @param node    the node that was just learned (LEARNED)
     * @param list    the list that is left (LIST_TO_TREE), or null
     * @param tree    the tree that is left (TREE_TO_LIST), or null
     */
    public record Motion(Kind kind, int row, TreeNode node, ListView list, TreeView tree, long tick) {

        public enum Kind {
            /** Nothing moves (a redraw of the page that is open). */
            STILL,
            /** The list opens out of the Journal: its lines come down the page. */
            LIST_OPENS,
            /** A click on a list row: the row's item glides to the emblem's place, the tree grows out of it. */
            LIST_TO_TREE,
            /** Back: the tree folds into its emblem, the item glides home, the list's lines come down. */
            TREE_TO_LIST,
            /** A tree opens with no list before it (a lesson's shortcut), or is drawn again after a reset. */
            TREE_GROWS,
            /** A rank was learned: the node's seal pops, its ring flies off. */
            LEARNED
        }

        public static final Motion STILL = new Motion(Kind.STILL, -1, null, null, null, 0L);

        /** A redraw at {@code tick} (what breathes on the page keeps breathing from there). */
        public static Motion still(long tick) {
            return new Motion(Kind.STILL, -1, null, null, null, tick);
        }

        public static Motion listOpens(long tick) {
            return new Motion(Kind.LIST_OPENS, -1, null, null, null, tick);
        }

        public static Motion listToTree(int row, ListView left, long tick) {
            return new Motion(Kind.LIST_TO_TREE, row, null, left, null, tick);
        }

        public static Motion treeToList(int row, TreeView left, long tick) {
            return new Motion(Kind.TREE_TO_LIST, row, null, null, left, tick);
        }

        public static Motion treeGrows(long tick) {
            return new Motion(Kind.TREE_GROWS, -1, null, null, null, tick);
        }

        public static Motion learned(TreeNode node, long tick) {
            return new Motion(Kind.LEARNED, -1, node, null, null, tick);
        }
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
        final JsonObject anim;
        final int[] reds;
        final int ticks;
        final int tintSlots;
        final Map<String, Integer> tints = new HashMap<>();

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
            anim = root.getAsJsonObject("anim");
            JsonArray redList = anim.getAsJsonArray("reds");
            reds = new int[redList.size()];
            for (int i = 0; i < reds.length; i++) {
                reds[i] = redList.get(i).getAsInt();
            }
            ticks = anim.get("ticks").getAsInt();
            tintSlots = anim.get("tint_slots").getAsInt();
            JsonArray tintList = anim.getAsJsonArray("tints");
            for (int i = 0; i < tintList.size(); i++) {
                tints.put(tintList.get(i).getAsString(), i);
            }
        }

        /** A motion's number (tools/tree_anim.py MOTIONS). */
        int motion(String name) {
            return anim.getAsJsonObject("motions").get(name).getAsInt();
        }

        /** A fixed role's number (from_row, from_emblem, bloom, pop_s, pop_l, ring_s, ring_l). */
        int role(String name) {
            return anim.get(name).getAsInt();
        }

        /** The colour of a glyph with {@code role} on a page sent at {@code tick} (tree_anim.encode). */
        TextColor mark(int role, long tick) {
            int n = role * ticks + (int) Math.floorMod(tick, (long) ticks);
            return TextColor.color(reds[n >> 16], (n >> 8) & 255, n & 255);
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

    /** The slot of a list entry's seal (the row's first slot). */
    public static int listSlot(int index) {
        return rawSlot(ART.numbers("list_rows")[index], ART.number("list_col"));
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

    /** Every colour a still page may draw in (the text shader lifts exactly these; checked by SkillArtTest). */
    static java.util.Collection<TextColor> colours() {
        return java.util.Collections.unmodifiableCollection(ART.colours.values());
    }

    /** True for the colour of a moving glyph: one of the art file's reds, a role the shader knows. */
    static boolean moving(TextColor colour) {
        for (int i = 0; i < ART.reds.length; i++) {
            if (ART.reds[i] == colour.red()) {
                int role = (i * 65536 + colour.green() * 256 + colour.blue()) / ART.ticks;
                return role <= ART.role("ring_l");
            }
        }
        return false;
    }

    /**
     * The text shader's numbers for the Journal's own pages ({@link de.aetherion.core.api.PageMotion}): which role
     * lets a line in each of the Journal's inks fade in, which lets the call ring breathe, and the page colour of
     * each colour a kit page is drawn in (the label lift).
     */
    public static de.aetherion.core.api.PageMotion.Table pageMotion() {
        Map<Integer, Integer> fadeIn = new HashMap<>();
        Map<Integer, Integer> lift = new HashMap<>();
        JsonObject inks = ART.anim.getAsJsonObject("tint_colours");
        for (Map.Entry<String, Integer> tint : ART.tints.entrySet()) {
            TextColor ink = TextColor.fromHexString(inks.get(tint.getKey()).getAsString());
            if (ink == null) {
                continue;
            }
            TextColor page = ART.colours.get(tint.getKey());
            if (page != null) {
                lift.put(ink.value(), page.value());
            }
            if (!"art".equals(tint.getKey())) {
                fadeIn.put(ink.value(), ART.motion("in") * ART.tintSlots + tint.getValue());
            }
        }
        return new de.aetherion.core.api.PageMotion.Table(ART.reds.clone(), ART.ticks, Map.copyOf(fadeIn),
                ART.motion("pulse") * ART.tintSlots + ART.tints.get("art"), Map.copyOf(lift));
    }

    // ------------------------------------------------------------------------------------------------ pages

    /** The list page, still: the six skills down the left, each with its level, XP bar and points to spend. */
    public static Component list(ListView view) {
        return list(view, Motion.STILL, -1);
    }

    /**
     * The list page.
     *
     * @param motion how it comes onto the screen
     * @param called the list entry a lesson wants clicked (the Journal's call round its seal), or -1
     */
    public static Component list(ListView view, Motion motion, int called) {
        Pen pen = new Pen(motion.tick());
        String lang = view.german() ? "de" : "en";
        pen.glyph("sheet", 0);
        boolean fromTree = motion.kind() == Motion.Kind.TREE_TO_LIST && motion.tree() != null;
        if (fromTree) {
            TreeView left = motion.tree();
            pen.motion("out");
            pen.glyph("plate." + left.skill().key() + "." + (left.german() ? "de" : "en"), 0);
            pen.motion("in");
            pen.glyph("plate.list." + lang, 0);
            pen.still();
            pen.glyph("button.back", centreX(ART.number("back_slot") % 9));
            drawTree(pen, left, Phase.LEAVES, null, null);
        } else {
            pen.glyph("plate.list." + lang, 0);
            pen.glyph("button.back", centreX(ART.number("back_slot") % 9));
        }
        Phase phase = fromTree || motion.kind() == Motion.Kind.LIST_OPENS ? Phase.ENTERS : Phase.STILL;
        drawList(pen, view, phase, fromTree ? motion.row() : -1, called);
        return pen.build();
    }

    /** A tree page, still: the emblem on the left, four lanes of four nodes growing to the right. */
    public static Component tree(TreeView view) {
        return tree(view, Motion.STILL, null);
    }

    /**
     * A tree page.
     *
     * @param motion how it comes onto the screen
     * @param called the node a lesson wants learned (the Journal's call round its seal), or null
     */
    public static Component tree(TreeView view, Motion motion, TreeNode called) {
        Pen pen = new Pen(motion.tick());
        String lang = view.german() ? "de" : "en";
        String skill = view.skill().key();
        pen.glyph("sheet", 0);
        boolean fromList = motion.kind() == Motion.Kind.LIST_TO_TREE && motion.list() != null;
        if (fromList) {
            pen.motion("out");
            pen.glyph("plate.list." + (motion.list().german() ? "de" : "en"), 0);
            pen.motion("in");
            pen.glyph("plate." + skill + "." + lang, 0);
            pen.still();
            pen.glyph("button.back", centreX(ART.number("back_slot") % 9));
            drawList(pen, motion.list(), Phase.LEAVES, motion.row(), -1);
        } else {
            pen.glyph("plate." + skill + "." + lang, 0);
            pen.glyph("button.back", centreX(ART.number("back_slot") % 9));
        }
        Phase phase = fromList || motion.kind() == Motion.Kind.TREE_GROWS ? Phase.ENTERS : Phase.STILL;
        drawTree(pen, view, phase, fromList ? motion : null,
                motion.kind() == Motion.Kind.LEARNED ? motion.node() : null, called);
        return pen.build();
    }

    /** Whether a page's things are simply there, come in, or go. */
    private enum Phase { STILL, ENTERS, LEAVES }

    /**
     * The list's lines. {@code glideRow}: the row whose item glides (in from the emblem when the list enters; when it
     * leaves, the row's item is not drawn at all: the tree's emblem item starts there).
     */
    private static void drawList(Pen pen, ListView view, Phase phase, int glideRow, int called) {
        int[] rows = ART.numbers("list_rows");
        int iconX = centreX(ART.number("list_col"));
        int nameX = ART.number("name_x");
        int rightX = ART.number("right_x");
        int barX0 = ART.number("bar_x0");
        int barX1 = ART.number("bar_x1");
        int[] fills = ART.numbers("fills");
        String move = phase == Phase.ENTERS ? "wipe_down" : phase == Phase.LEAVES ? "out" : null;
        List<Row> entries = view.rows();
        for (int i = 0; i < entries.size() && i < rows.length; i++) {
            Row row = entries.get(i);
            pen.motion(move);
            pen.glyph("list_seal." + i + (row.open() ? ".open" : ".closed"), iconX);
            if (i == glideRow && phase == Phase.ENTERS) {
                pen.role(ART.role("from_emblem") + i);
                pen.glyph("list_icon." + i, iconX);
                pen.motion(move);
            } else if (i != glideRow) {
                pen.glyph("list_icon." + i, iconX);
            }
            if (!row.open()) {
                pen.glyph("list_haze." + i, iconX);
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
            pen.text(font, row.name(), nameX, row.open() ? "ink" : "pencil");
            if (row.open()) {
                int levelLeft = pen.textRight(font, row.level(), rightX, "ink_soft");
                if (row.points() != null && !row.points().isEmpty()) {
                    pen.textRight(font, row.points(), levelLeft - 8, "amber");
                }
            } else if (row.closedNote() != null) {
                pen.textRight(font, row.closedNote(), rightX, "pencil");
            }
            if (i == called && phase != Phase.LEAVES) {
                pen.breathe(phase == Phase.STILL);
                pen.glyph("list_call." + i, iconX);
            }
        }
        pen.motion(move);
        List<String> sections = view.sections();
        for (int i = 0; sections != null && i < sections.size(); i++) {
            pen.text("section." + i, sections.get(i), ART.number("section_x"), "faded");
        }
        pen.textCentred("footer", view.footer(), ART.number("footer_x"), "faded");
        pen.still();
    }

    private static void drawTree(Pen pen, TreeView view, Phase phase, Motion fromList, TreeNode learned) {
        drawTree(pen, view, phase, fromList, learned, null);
    }

    /**
     * A tree's things. {@code fromList}: the motion when the tree grows out of a list row (its emblem item starts on
     * that row). {@code learned}: the node whose seal pops. When the tree leaves, the emblem's item is not drawn: the
     * list row's item starts there.
     */
    private static void drawTree(Pen pen, TreeView view, Phase phase, Motion fromList, TreeNode learned,
                                 TreeNode called) {
        String art = phase == Phase.ENTERS ? "wipe_right" : phase == Phase.LEAVES ? "wipe_left" : null;
        String words = phase == Phase.ENTERS ? "in_late" : phase == Phase.LEAVES ? "out" : null;
        String soon = phase == Phase.ENTERS ? "in" : phase == Phase.LEAVES ? "out" : null;
        pen.motion(soon);
        pen.glyph(switch (view.reset()) {
            case ON -> "button.reset";
            case OFF -> "button.reset_off";
            case ARMED -> "button.reset_armed";
        }, centreX(ART.number("reset_slot") % 9));
        pen.motion(art);
        pen.glyph(view.trunkLit() ? "trunk.lit" : "trunk.open", 0);
        int[] tierCols = ART.numbers("tier_cols");
        int emblemX = centreX(ART.number("emblem_slot") % 9);
        // lines under the seals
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
            boolean pops = n == learned && phase == Phase.STILL;
            boolean ready = look == Look.READY_0 || look == Look.READY_1 || look == Look.READY_2;
            if (n.emblem()) {
                if (phase == Phase.ENTERS && fromList != null) {
                    pen.role(ART.role("bloom"));
                } else if (pops) {
                    pen.role(ART.role("pop_l"));
                } else {
                    pen.motion(phase == Phase.LEAVES ? "out" : art);
                }
                pen.glyph("emblem." + sealOf(look), emblemX);
                if (phase == Phase.ENTERS && fromList != null) {
                    pen.role(ART.role("from_row") + fromList.row());
                    pen.glyph("icon." + n.id(), emblemX, look == Look.DORMANT ? "icon_dormant" : "art");
                } else if (phase != Phase.LEAVES) {
                    pen.motion(art);
                    pen.glyph("icon." + n.id(), emblemX, look == Look.DORMANT ? "icon_dormant" : "art");
                }
                pen.motion(phase == Phase.LEAVES ? "out" : art);
                if (look == Look.LOCKED) {
                    pen.glyph("haze.emblem", emblemX);
                }
                extras(pen, phase, "emblem", emblemX, ready, n == called, pops, ART.role("ring_l"));
                pen.motion(art);
                continue;
            }
            int x = centreX(tierCols[n.tier() - 2]);
            String shape = n.shape() == TreeNode.Shape.DIAMOND ? "hex" : "circle";
            String shaped = n.lane() + "." + shape + (n.laneEnd() ? "_end" : "");
            if (pops) {
                pen.role(ART.role("pop_s"));
            }
            pen.glyph("seal." + shaped + "." + sealOf(look), x);
            pen.motion(art);
            pen.glyph("icon." + n.id(), x, look == Look.DORMANT ? "icon_dormant" : "art");
            if (look == Look.LOCKED) {
                pen.glyph("haze." + n.lane() + "." + shape, x);
            }
            extras(pen, phase, shaped, x, ready, n == called, pops, ART.role("ring_s"));
            pen.motion(art);
        }
        pen.motion(words);
        int laneX = ART.number("lane_label_x");
        List<String> lanes = view.lanes();
        for (int lane = 0; lanes != null && lane < lanes.size(); lane++) {
            pen.text("lane." + lane, lanes.get(lane), laneX, "ink_soft");
        }
        for (int t = 0; view.tiers() != null && t < view.tiers().size() && t < tierCols.length; t++) {
            boolean open = view.tiersOpen() != null && t < view.tiersOpen().size() && view.tiersOpen().get(t);
            pen.textCentred("ruler", view.tiers().get(t), centreX(tierCols[t]), open ? "ink_soft" : "pencil");
        }
        pen.motion(soon);
        pen.text("header", view.level(), ART.number("header_left_x"), "ink");
        pen.textRight("header", view.points(), ART.number("header_right_x"), view.hasPoints() ? "amber" : "faded");
        pen.still();
    }

    /** Round a seal: the amber ring of what can be learned now (it breathes), a lesson's call, a learned rank's ring. */
    private static void extras(Pen pen, Phase phase, String shaped, int x, boolean ready, boolean called, boolean pops,
                               int ringRole) {
        if (phase == Phase.LEAVES) {
            return;
        }
        if (called) {
            pen.breathe(phase == Phase.STILL);
            pen.glyph("call." + shaped, x);
        } else if (ready) {
            pen.breathe(phase == Phase.STILL);
            pen.glyph("halo." + shaped, x);
        }
        if (pops) {
            pen.role(ringRole);
            pen.glyph("halo." + shaped, x);
        }
    }

    /** The seal picture of a look: how many thirds of its ring are gold. */
    private static String sealOf(Look look) {
        return switch (look) {
            case LOCKED -> "locked";
            case DORMANT -> "dormant";
            case READY_0 -> "rank_0";
            case READY_1, OWNED_1 -> "rank_1";
            case READY_2, OWNED_2 -> "rank_2";
            case MAXED -> "rank_3";
        };
    }

    // ------------------------------------------------------------------------------------------------ the pen

    /**
     * Writes glyphs and text left to right, tracking where the client's pen stands (the title starts at GUI x 8).
     * Runs of one font and colour become one component; every font of the pages carries the pack's move spaces, so
     * moves join whatever run is open.
     *
     * <p>What is written is still ({@link #still}: page colours) or moves: {@link #motion} for a motion that keeps
     * the glyph's tint, {@link #role} for a fixed role (art in its own colours), {@link #breathe} for the pulse.
     */
    private static final class Pen {
        private final TextComponent.Builder out = Component.text();
        private final long tick;
        private StringBuilder run = new StringBuilder();
        private Key runFont;
        private TextColor runColour;
        private int cursor = 8;
        /** -1 still; else a motion's first role (tint 0), or a fixed role when {@link #fixed}. */
        private int role = -1;
        private boolean fixed;
        private long start;

        Pen(long tick) {
            this.tick = tick;
            this.start = tick;
        }

        void still() {
            role = -1;
        }

        /** A motion by name (tools/tree_anim.py MOTIONS), or still for null. */
        void motion(String name) {
            if (name == null) {
                role = -1;
                return;
            }
            role = ART.motion(name) * ART.tintSlots;
            fixed = false;
            start = tick;
        }

        void role(int number) {
            role = number;
            fixed = true;
            start = tick;
        }

        /** The pulse; {@code settled}: the page only redraws, so the glyph is there at once (a start a second ago). */
        void breathe(boolean settled) {
            motion("pulse");
            start = settled ? tick - 20L : tick;
        }

        private TextColor colour(String tint) {
            if (role < 0) {
                return ART.colour(tint);
            }
            if (fixed) {
                return ART.mark(role, start);
            }
            Integer index = ART.tints.get(tint);
            if (index == null) {
                throw new IllegalStateException("skilltree-art.json has no tint " + tint);
            }
            return ART.mark(role + index, start);
        }

        void glyph(String key, int anchor) {
            glyph(key, anchor, "art");
        }

        void glyph(String key, int anchor, String tint) {
            Glyph glyph = ART.glyphs.get(key);
            if (glyph == null) {
                return;
            }
            moveTo(anchor + glyph.dx());
            append(ART.font, colour(tint), glyph.ch());
            cursor += glyph.adv();
        }

        /** Text whose left edge is {@code x}; returns its right end (the pen after it). */
        int text(String row, String text, int x, String tint) {
            Key font = ART.textFonts.get(row);
            int width = text == null ? 0 : TextWidth.legacy(text);
            if (font == null || text == null || text.isEmpty() || width == TextWidth.UNKNOWN) {
                return x;
            }
            moveTo(x);
            append(font, colour(tint), text);
            cursor += width;
            return cursor;
        }

        /** Text whose last pixel is at {@code right}; returns its left edge. */
        int textRight(String row, String text, int right, String tint) {
            int width = text == null ? 0 : TextWidth.legacy(text);
            if (text == null || text.isEmpty() || width == TextWidth.UNKNOWN) {
                return right;
            }
            int left = right - (width - 1) + 1;
            text(row, text, left, tint);
            return left;
        }

        void textCentred(String row, String text, int centre, String tint) {
            int width = text == null ? 0 : TextWidth.legacy(text);
            if (text == null || text.isEmpty() || width == TextWidth.UNKNOWN) {
                return;
            }
            text(row, text, centre - (width - 1) / 2, tint);
        }

        /** Moves ride in the open run: a move space draws nothing, so its colour does not matter. */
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
