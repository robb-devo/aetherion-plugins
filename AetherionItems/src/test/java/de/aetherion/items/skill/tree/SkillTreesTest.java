package de.aetherion.items.skill.tree;

import de.aetherion.items.skill.AetherSkill.Category;
import de.aetherion.items.skill.SkillProgression;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The skill trees' shape and rules (plan v3, 2026-12-11). */
class SkillTreesTest {

    @Test
    void everyTreeIsAnEmblemAndFourLanesOfFour() {
        assertEquals(6, SkillTrees.ORDER.size());
        Set<String> ids = new HashSet<>();
        for (Category skill : SkillTrees.ORDER) {
            List<TreeNode> nodes = TreeNode.of(skill);
            assertEquals(17, nodes.size(), skill.name());
            TreeNode emblem = TreeNode.emblemOf(skill);
            assertNotNull(emblem);
            assertTrue(emblem.emblem());
            assertEquals(1, emblem.tier());
            assertNull(emblem.parent());
            for (int lane = 0; lane < 4; lane++) {
                TreeNode before = emblem;
                for (int tier = 2; tier <= 5; tier++) {
                    TreeNode node = TreeNode.at(skill, lane, tier);
                    assertNotNull(node, skill + " lane " + lane + " tier " + tier);
                    assertSame(before, node.parent(), node.id());
                    assertEquals(tier == 5, node.laneEnd(), node.id());
                    before = node;
                }
            }
            for (TreeNode node : nodes) {
                assertTrue(ids.add(node.id()), "duplicate id " + node.id());
                assertSame(node, TreeNode.byId(node.id()));
            }
            assertEquals(SkillTrees.TREE_RANKS, nodes.size() * TreeNode.RANKS);
            assertEquals(4, SkillTrees.lanes(skill).size());
            assertEquals(4, SkillTrees.lanes(skill, true).size());
        }
        assertEquals(102, TreeNode.values().length);
    }

    @Test
    void sentencesReadForEveryRankInBothLanguages() {
        for (TreeNode node : TreeNode.values()) {
            for (int rank = 1; rank <= TreeNode.RANKS; rank++) {
                for (boolean german : new boolean[] {false, true}) {
                    String sentence = node.sentence(rank, german);
                    assertFalse(sentence.isBlank(), node.id());
                    assertFalse(sentence.contains("{v}"), node.id() + " " + sentence);
                }
            }
            assertTrue(node.value(1) != node.value(3) || node == TreeNode.FISHING_SHOAL_SIGHT, node.id());
        }
    }

    @Test
    void pointsComeOneAtLevelOneThenOneEveryThreeLevels() {
        assertEquals(1, SkillTrees.pointsAt(1));
        assertEquals(1, SkillTrees.pointsAt(2));
        assertEquals(2, SkillTrees.pointsAt(3));
        assertEquals(4, SkillTrees.pointsAt(10));
        assertEquals(9, SkillTrees.pointsAt(25));
        assertEquals(17, SkillTrees.pointsAt(50));
        assertEquals(34, SkillTrees.pointsAt(100));
        assertEquals(SkillTrees.TREE_RANKS, SkillTrees.pointsAt(SkillProgression.MAX_LEVEL),
                "the whole tree exactly at the top level");
        assertEquals(3, SkillTrees.nextPointLevel(1));
        assertEquals(6, SkillTrees.nextPointLevel(3));
        assertEquals(150, SkillTrees.nextPointLevel(149));
        assertEquals(-1, SkillTrees.nextPointLevel(150));
    }

    @Test
    void rulesTierPathPointsAndMaxed() {
        Map<TreeNode, Integer> ranks = new EnumMap<>(TreeNode.class);
        TreeNode emblem = TreeNode.emblemOf(Category.MINING);
        TreeNode second = TreeNode.at(Category.MINING, 0, 2);
        TreeNode third = TreeNode.at(Category.MINING, 0, 3);
        assertEquals(SkillTrees.Check.OK, SkillTrees.check(emblem, 1, ranks, true));
        assertEquals(SkillTrees.Check.TREE_CLOSED, SkillTrees.check(emblem, 1, ranks, false));
        assertEquals(SkillTrees.Check.TIER, SkillTrees.check(second, 9, ranks, true));
        assertEquals(SkillTrees.Check.PATH, SkillTrees.check(second, 10, ranks, true));
        ranks.put(emblem, 1);
        assertEquals(SkillTrees.Check.OK, SkillTrees.check(second, 10, ranks, true));
        assertEquals(SkillTrees.Check.TIER, SkillTrees.check(second, 1, ranks, true));
        ranks.put(emblem, 3);
        ranks.put(second, 1);
        // level 10 = 4 points, all spent
        assertEquals(SkillTrees.Check.POINTS, SkillTrees.check(second, 10, ranks, true));
        assertEquals(SkillTrees.Check.TIER, SkillTrees.check(third, 10, ranks, true));
        assertEquals(SkillTrees.Check.MAXED, SkillTrees.check(emblem, 10, ranks, true));
        assertEquals(0, SkillTrees.free(Category.MINING, 10, ranks));
        assertEquals(4, SkillTrees.spent(Category.MINING, ranks));
    }

    @Test
    void firstResetIsFreeThenTwentyFiveCoinsAPoint() {
        assertEquals(0L, SkillTrees.resetCost(51, 0));
        assertEquals(25L, SkillTrees.resetCost(1, 1));
        assertEquals(1275L, SkillTrees.resetCost(51, 3));
        assertEquals(0L, SkillTrees.resetCost(0, 5));
    }

    @Test
    void airLaneIsOffWhereRobbSaidSo() {
        for (String world : List.of("morningbell", "tutorial", "dungeon_test", "old_dungeon",
                "aetherion_exile", "helios_requiem", "world_eater", "ashen_void")) {
            assertTrue(AirLane.blockedWorld(world), world);
        }
        for (String world : List.of("world", "lullveins", "mining_isle", "farming_isle", "aedun_f1_0123abcd",
                "deep_undercroft")) {
            assertFalse(AirLane.blockedWorld(world), world);
        }
    }
}
