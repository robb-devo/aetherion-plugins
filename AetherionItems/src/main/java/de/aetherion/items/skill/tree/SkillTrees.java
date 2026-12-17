package de.aetherion.items.skill.tree;

import de.aetherion.items.skill.AetherSkill.Category;
import de.aetherion.items.skill.SkillProgression;

import java.util.List;
import java.util.Map;

/**
 * The rules of the skill trees (plan v3): points, tiers, the path, resets. Pure numbers, no Bukkit; the tests hold
 * every rule ({@code SkillTreesTest}).
 *
 * <ul>
 * <li>Points: 1 at level 1, then one more every 3 levels: {@code 1 + level / 3} (level 10: 4, 25: 9, 50: 17,
 * 100: 34, 150: 51). A tree holds 17 x 3 = 51 ranks, so everything is learned at level 150 and never before.</li>
 * <li>Tiers: the emblem from level 1, tier II at 10, III at 25, IV at 50, V at 100.</li>
 * <li>Path: a node needs a rank in the node to its left; tier II hangs on the emblem.</li>
 * <li>Reset: per tree; the first one is free, then {@link #RESET_COINS_PER_POINT} coins per spent point.</li>
 * </ul>
 */
public final class SkillTrees {

    /** The six trees in the order of the skills page: four gathering skills, then the two fighting skills. */
    public static final List<Category> ORDER = List.of(
            Category.MINING, Category.FORAGING, Category.FARMING, Category.FISHING, Category.COMBAT, Category.DUNGEON);

    /** Level a tier opens at, by tier (index 1 = the emblem, 2..5 = tiers II..V). */
    private static final int[] TIER_LEVELS = {1, 1, 10, 25, 50, 100};

    /** Coins per spent point for every reset of a tree after its first (Robb's OK on the plan: full tree 1,275). */
    public static final int RESET_COINS_PER_POINT = 25;

    /** Ranks in a whole tree (17 nodes x 3). */
    public static final int TREE_RANKS = 17 * TreeNode.RANKS;

    /** Recharge from Combat and Dungeon together, at most (plan: "Obergrenze"). */
    public static final double RECHARGE_CAP = 0.40d;

    /** Lifesteal from Combat and Dungeon together, at most. */
    public static final double LIFESTEAL_CAP = 0.10d;

    private SkillTrees() {
    }

    /** Points a skill gives at {@code level}: 1, plus one every 3 levels. */
    public static int pointsAt(int level) {
        int clamped = SkillProgression.clampLevel(level);
        return 1 + clamped / 3;
    }

    /** The next level that brings a point, or -1 at the top. */
    public static int nextPointLevel(int level) {
        int clamped = SkillProgression.clampLevel(level);
        if (clamped >= SkillProgression.MAX_LEVEL) {
            return -1;
        }
        int next = (clamped / 3 + 1) * 3;
        return next > SkillProgression.MAX_LEVEL ? -1 : next;
    }

    /** Points earned between two levels ({@code from} exclusive, {@code to} inclusive). */
    public static int pointsBetween(int from, int to) {
        return Math.max(0, pointsAt(to) - pointsAt(from));
    }

    /** Level a tier opens at (1 = the emblem, 2..5 = II..V). */
    public static int tierLevel(int tier) {
        return TIER_LEVELS[Math.max(1, Math.min(5, tier))];
    }

    /** Ranks spent in one tree. */
    public static int spent(Category skill, Map<TreeNode, Integer> ranks) {
        int total = 0;
        for (TreeNode node : TreeNode.of(skill)) {
            total += rank(ranks, node);
        }
        return total;
    }

    /** Points still free in one tree at {@code level}. Never below zero (a level never goes down, but be safe). */
    public static int free(Category skill, int level, Map<TreeNode, Integer> ranks) {
        return Math.max(0, pointsAt(level) - spent(skill, ranks));
    }

    public static int rank(Map<TreeNode, Integer> ranks, TreeNode node) {
        if (ranks == null || node == null) {
            return 0;
        }
        Integer rank = ranks.get(node);
        return rank == null ? 0 : Math.max(0, Math.min(TreeNode.RANKS, rank));
    }

    /** Why a node can or cannot take one more rank now. */
    public enum Check {
        /** One more rank can be learned now. */
        OK,
        /** All three ranks are learned. */
        MAXED,
        /** The tree is not open yet (Dungeon before the first floor). */
        TREE_CLOSED,
        /** The skill level is below the node's tier. */
        TIER,
        /** The node to the left has no rank yet. */
        PATH,
        /** No free point in this tree. */
        POINTS
    }

    /** Can {@code node} take one more rank at this level with these ranks? {@code open}: the tree is open. */
    public static Check check(TreeNode node, int level, Map<TreeNode, Integer> ranks, boolean open) {
        if (node == null) {
            return Check.TREE_CLOSED;
        }
        if (rank(ranks, node) >= TreeNode.RANKS) {
            return Check.MAXED;
        }
        if (!open) {
            return Check.TREE_CLOSED;
        }
        if (SkillProgression.clampLevel(level) < tierLevel(node.tier())) {
            return Check.TIER;
        }
        TreeNode parent = node.parent();
        if (parent != null && rank(ranks, parent) <= 0) {
            return Check.PATH;
        }
        if (free(node.skill(), level, ranks) <= 0) {
            return Check.POINTS;
        }
        return Check.OK;
    }

    /** Coins the next reset of a tree costs: the first is free, then 25 per spent point. */
    public static long resetCost(int spentPoints, int resetsDone) {
        if (resetsDone <= 0 || spentPoints <= 0) {
            return 0L;
        }
        return (long) RESET_COINS_PER_POINT * spentPoints;
    }

    /** The four lane names of a tree, top to bottom. */
    public static List<String> lanes(Category skill) {
        return lanes(skill, false);
    }

    /** The four lane names of a tree, top to bottom, English or German. */
    public static List<String> lanes(Category skill, boolean german) {
        if (german) {
            return switch (skill) {
                case MINING -> List.of("Tempo", "Ertrag", "Funde", "Arbeit");
                case COMBAT -> List.of("Angriff", "Abwehr", "Gewandtheit", "Jagd");
                case FORAGING -> List.of("Fällen", "Ertrag", "Luft", "Arbeit");
                case FARMING -> List.of("Ernte", "Ertrag", "Preise", "Arbeit");
                case FISHING -> List.of("Fang", "Drill", "Glück", "Arbeit");
                case DUNGEON -> List.of("Bosse", "Überleben", "Beute", "Tiefe");
                default -> List.of("", "", "", "");
            };
        }
        return switch (skill) {
            case MINING -> List.of("Speed", "Yield", "Finds", "Work");
            case COMBAT -> List.of("Attack", "Defense", "Agility", "Hunt");
            case FORAGING -> List.of("Chop", "Yield", "Air", "Work");
            case FARMING -> List.of("Harvest", "Yield", "Prize", "Work");
            case FISHING -> List.of("Catch", "Reel", "Luck", "Work");
            case DUNGEON -> List.of("Bosses", "Survive", "Loot", "Delve");
            default -> List.of("", "", "", "");
        };
    }

    /** A lane's name, English or German ({@code ""} for the emblem). */
    public static String lane(TreeNode node, boolean german) {
        return node == null || node.lane() < 0 ? "" : lanes(node.skill(), german).get(node.lane());
    }

    /**
     * The level bonus every level brings, on top of the points (plan v3): Mining, Foraging, Farming +1 Fortune with
     * the tool, Fishing +1 Fish Catch with the rod, Combat +0.25 Damage, Dungeon +0.2 Defense and +0.2 Health inside a
     * run (the dungeon ladder's fifth rule; the numbers are {@link de.aetherion.items.dungeon.DungeonLadder}'s).
     */
    public static double levelBonus(Category skill, int level) {
        int clamped = SkillProgression.clampLevel(level);
        return switch (skill) {
            case MINING, FORAGING, FARMING, FISHING -> clamped;
            case COMBAT -> 0.25d * clamped;
            case DUNGEON -> de.aetherion.items.dungeon.DungeonLadder.SKILL_DEFENSE_PER_LEVEL * clamped;
            default -> 0.0d;
        };
    }

    /** The Health the Dungeon skill's level adds inside a run, beside its Defense. */
    public static double levelBonusHealth(Category skill, int level) {
        return skill == Category.DUNGEON
                ? de.aetherion.items.dungeon.DungeonLadder.SKILL_HEALTH_PER_LEVEL * SkillProgression.clampLevel(level)
                : 0.0d;
    }

    /** The stat the level bonus adds. */
    public static de.aetherion.items.model.ItemCapability levelBonusStat(Category skill) {
        return switch (skill) {
            case MINING, FORAGING, FARMING -> de.aetherion.items.model.ItemCapability.FORTUNE;
            case FISHING -> de.aetherion.items.model.ItemCapability.FISHING_CATCH;
            case COMBAT -> de.aetherion.items.model.ItemCapability.DAMAGE;
            case DUNGEON -> de.aetherion.items.model.ItemCapability.DEFENSE;
            default -> null;
        };
    }

    /** The level bonus as one line ("+55 Fortune"), English or German. */
    public static String levelBonusLine(Category skill, int level, boolean german) {
        double value = levelBonus(skill, level);
        String number = TreeNode.number(value);
        return switch (skill) {
            case MINING -> german ? "+" + number + " Fortune mit einer Spitzhacke" : "+" + number + " Fortune with a pickaxe";
            case FORAGING -> german ? "+" + number + " Fortune mit einer Axt" : "+" + number + " Fortune with an axe";
            case FARMING -> german ? "+" + number + " Fortune mit einer Hacke" : "+" + number + " Fortune with a hoe";
            case FISHING -> german ? "+" + number + " Fish Catch mit einer Angel" : "+" + number + " Fish Catch with a rod";
            case COMBAT -> "+" + number + " Damage";
            case DUNGEON -> {
                String health = TreeNode.number(levelBonusHealth(skill, level));
                yield german ? "+" + number + " Defense, +" + health + " Leben im Lauf"
                        : "+" + number + " Defense, +" + health + " Health in a run";
            }
            default -> "";
        };
    }
}
