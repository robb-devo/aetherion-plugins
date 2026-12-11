package de.aetherion.items.skill.tree;

import de.aetherion.items.skill.AetherSkill.Category;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The art file (tools/gen_skill_tree_art.py) has every glyph the pages ask for, the slots don't collide, and the
 * pages draw. With -Dskilltree.samples=<file> it also writes sample titles for tools/render_title.py.
 */
class SkillArtTest {

    @Test
    void everyGlyphThePagesAskForIsInTheArt() {
        List<String> missing = new ArrayList<>();
        for (String lang : List.of("en", "de")) {
            need(missing, "sheet.list." + lang);
            for (Category skill : SkillTrees.ORDER) {
                need(missing, "sheet." + skill.key() + "." + lang);
            }
        }
        for (String seal : List.of("back", "reset", "reset_off", "reset_armed")) {
            need(missing, "seal." + seal);
        }
        need(missing, "trunk.lit");
        need(missing, "trunk.open");
        need(missing, "haze.emblem");
        for (SkillArt.Look look : SkillArt.Look.values()) {
            need(missing, "emblem." + look.key());
            for (int lane = 0; lane < 4; lane++) {
                for (String shape : List.of("circle", "diamond", "circle_end", "diamond_end")) {
                    need(missing, "frame." + lane + "." + shape + "." + look.key());
                }
            }
        }
        for (int lane = 0; lane < 4; lane++) {
            need(missing, "haze." + lane + ".circle");
            need(missing, "haze." + lane + ".diamond");
            for (SkillArt.Line line : SkillArt.Line.values()) {
                need(missing, "link." + lane + "." + line.key());
                need(missing, "stub." + lane + "." + line.key());
            }
        }
        for (TreeNode node : TreeNode.values()) {
            need(missing, "icon." + node.id());
        }
        for (int i = 0; i < SkillTrees.ORDER.size(); i++) {
            for (String key : List.of("medallion." + i + ".lit", "medallion." + i + ".dim", "list_icon." + i,
                    "list_haze." + i, "track." + i + ".open", "track." + i + ".closed")) {
                need(missing, key);
            }
            for (int piece : new int[] {64, 32, 16, 8, 4, 2, 1}) {
                need(missing, "fill." + i + "." + piece);
            }
            if (i + 1 < SkillTrees.ORDER.size() && i != 3) {
                need(missing, "chain." + i + ".lit");
                need(missing, "chain." + i + ".dim");
            }
        }
        for (String text : List.of("header", "footer", "ruler", "section.0", "section.1", "lane.0", "lane.1", "lane.2",
                "lane.3", "list_row.0", "list_row.5")) {
            if (!SkillArt.hasText(text)) {
                missing.add("text " + text);
            }
        }
        assertTrue(missing.isEmpty(), "missing in skilltree-art.json: " + missing);
    }

    private static void need(List<String> missing, String key) {
        if (!SkillArt.has(key)) {
            missing.add(key);
        }
    }

    @Test
    void slotsAreDistinctAndRoundTrip() {
        for (Category skill : SkillTrees.ORDER) {
            Set<Integer> used = new HashSet<>();
            used.add(SkillArt.backSlot());
            used.add(SkillArt.resetSlot());
            for (TreeNode node : TreeNode.of(skill)) {
                int slot = SkillArt.nodeSlot(node);
                assertTrue(slot >= 0 && slot < 90, node.id() + " on " + slot);
                assertTrue(used.add(slot), node.id() + " shares slot " + slot);
                assertSame(node, SkillArt.nodeAt(skill, slot));
            }
        }
        for (int i = 0; i < SkillTrees.ORDER.size(); i++) {
            int row = SkillArt.listRow(i);
            assertEquals(i, SkillArt.listIndexAt(SkillArt.rawSlot(row, 4)));
            assertFalse(SkillArt.listIndexAt(SkillArt.backSlot()) == i);
        }
        assertEquals(54, SkillArt.rawSlot(6, 0));
        assertEquals(80, SkillArt.rawSlot(8, 8));
        assertEquals(81, SkillArt.rawSlot(9, 0));
    }

    @Test
    void lookFollowsRankAndRules() {
        assertEquals(SkillArt.Look.MAXED, SkillArt.Look.of(3, SkillTrees.Check.MAXED));
        assertEquals(SkillArt.Look.READY_0, SkillArt.Look.of(0, SkillTrees.Check.OK));
        assertEquals(SkillArt.Look.READY_2, SkillArt.Look.of(2, SkillTrees.Check.OK));
        assertEquals(SkillArt.Look.OWNED_1, SkillArt.Look.of(1, SkillTrees.Check.POINTS));
        assertEquals(SkillArt.Look.LOCKED, SkillArt.Look.of(0, SkillTrees.Check.TIER));
        assertEquals(SkillArt.Look.LOCKED, SkillArt.Look.of(0, SkillTrees.Check.TREE_CLOSED));
        assertEquals(SkillArt.Look.DORMANT, SkillArt.Look.of(0, SkillTrees.Check.PATH));
        assertEquals(SkillArt.Look.DORMANT, SkillArt.Look.of(0, SkillTrees.Check.POINTS));
    }

    @Test
    void pagesDraw() throws IOException {
        List<String> samples = new ArrayList<>();
        for (boolean german : new boolean[] {false, true}) {
            Component list = SkillArt.list(listView(german));
            assertNotNull(list);
            samples.add("skills_list_" + (german ? "de" : "en") + " 6 \t" + GsonComponentSerializer.gson().serialize(list));
            for (Category skill : SkillTrees.ORDER) {
                Component tree = SkillArt.tree(treeView(skill, german, skill == Category.MINING ? 55 : 24));
                assertNotNull(tree);
                if (!german || skill == Category.MINING) {
                    samples.add("tree_" + skill.key() + "_" + (german ? "de" : "en") + " 6 \t"
                            + GsonComponentSerializer.gson().serialize(tree));
                }
            }
        }
        String out = System.getProperty("skilltree.samples");
        // only page colours (the text shader lifts exactly those over vanilla's "Inventory" label; a glyph in any
        // other colour, the title's default grey included, would sit behind the page's own sheet)
        Set<TextColor> allowed = new HashSet<>(SkillArt.colours());
        for (String sample : samples) {
            Component page = GsonComponentSerializer.gson().deserialize(sample.substring(sample.indexOf('\t') + 1));
            checkColours(page, allowed, sample.substring(0, sample.indexOf(' ')));
        }
        if (out != null && !out.isBlank()) {
            Files.write(Path.of(out), samples, StandardCharsets.UTF_8);
        }
    }

    private static void checkColours(Component component, Set<TextColor> allowed, String page) {
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            assertNotNull(text.color(), page + ": text without a colour: " + text.content());
            assertTrue(allowed.contains(text.color()), page + ": colour " + text.color().asHexString() + " is no page colour");
        }
        for (Component child : component.children()) {
            checkColours(child, allowed, page);
        }
    }

    @Test
    void theTextShaderLiftsEveryPageColour() throws IOException {
        String shader = Files.readString(Path.of("resourcepack", "assets", "minecraft", "shaders", "core", "rendertype_text.vsh"));
        int begin = shader.indexOf("// aetherion-pages:begin");
        int end = shader.indexOf("// aetherion-pages:end");
        assertTrue(begin >= 0 && end > begin, "no aetherion-pages block in rendertype_text.vsh: run tools/gen_carrier.py");
        String block = shader.substring(begin, end);
        for (TextColor colour : SkillArt.colours()) {
            String test = "c == ivec3(" + colour.red() + ", " + colour.green() + ", " + colour.blue() + ")";
            assertTrue(block.contains(test), "the text shader does not lift " + colour.asHexString()
                    + ": run tools/gen_carrier.py after tools/gen_skill_tree_art.py");
        }
    }

    private static SkillArt.ListView listView(boolean german) {
        List<SkillArt.Row> rows = new ArrayList<>();
        int[] levels = {55, 31, 12, 8, 24, 1};
        double[] shares = {0.62, 0.20, 0.75, 0.40, 0.88, 0.0};
        int[] points = {3, 0, 0, 0, 1, 0};
        for (int i = 0; i < SkillTrees.ORDER.size(); i++) {
            Category skill = SkillTrees.ORDER.get(i);
            boolean open = skill != Category.DUNGEON;
            rows.add(new SkillArt.Row(SkillPages.name(skill, german), "Lv " + levels[i],
                    points[i] == 0 ? "" : points[i] + (german ? (points[i] == 1 ? " Punkt" : " Punkte")
                            : (points[i] == 1 ? " point" : " points")), shares[i], open, german ? "im Dungeon" : "in a dungeon"));
        }
        return new SkillArt.ListView(german, List.of(german ? "Sammeln" : "Gathering", german ? "Kämpfen" : "Fighting"),
                german ? "Alle 3 Level ein Punkt" : "A point every 3 levels", rows);
    }

    /** A tree as a player at {@code level} might have it: the emblem maxed, the top lane learned along. */
    private static SkillArt.TreeView treeView(Category skill, boolean german, int level) {
        Map<TreeNode, Integer> ranks = new EnumMap<>(TreeNode.class);
        ranks.put(TreeNode.emblemOf(skill), 3);
        ranks.put(TreeNode.at(skill, 0, 2), 3);
        ranks.put(TreeNode.at(skill, 0, 3), 2);
        ranks.put(TreeNode.at(skill, 0, 4), 1);
        ranks.put(TreeNode.at(skill, 1, 2), 3);
        ranks.put(TreeNode.at(skill, 1, 3), 1);
        ranks.put(TreeNode.at(skill, 2, 2), 2);
        ranks.put(TreeNode.at(skill, 3, 2), 1);
        List<SkillArt.NodeView> nodes = new ArrayList<>();
        for (TreeNode node : TreeNode.of(skill)) {
            int rank = SkillTrees.rank(ranks, node);
            SkillTrees.Check check = SkillTrees.check(node, level, ranks, true);
            SkillArt.Line line = rank > 0 ? SkillArt.Line.LIT
                    : level >= SkillTrees.tierLevel(node.tier()) ? SkillArt.Line.OPEN : SkillArt.Line.LOCKED;
            nodes.add(new SkillArt.NodeView(node, SkillArt.Look.of(rank, check), line));
        }
        List<String> tiers = new ArrayList<>();
        List<Boolean> open = new ArrayList<>();
        for (int tier = 2; tier <= 5; tier++) {
            tiers.add("Lv " + SkillTrees.tierLevel(tier));
            open.add(level >= SkillTrees.tierLevel(tier));
        }
        int free = SkillTrees.free(skill, level, ranks);
        String points = free <= 0 ? (german ? "Keine Punkte" : "No points")
                : free + (german ? (free == 1 ? " Punkt" : " Punkte") : (free == 1 ? " point" : " points"));
        return new SkillArt.TreeView(skill, german, "Level " + level, points, free > 0, nodes, true,
                SkillTrees.lanes(skill, german), tiers, open, SkillArt.Reset.ON);
    }
}
