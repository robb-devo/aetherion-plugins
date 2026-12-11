package de.aetherion.items.menu.dev;

import org.bukkit.entity.Player;

/**
 * The hook the skill trees fill in (2026-12-11, thread "Turn skills into skill trees"): DEV › Player › Skills shows a
 * tree row for every skill once an implementation is registered, and nothing of it before. Skill keys are
 * {@code AetherSkill.Category.key()} ("mining", "combat", ...).
 *
 * <p>The dev menu only calls these four; the trees own their data, their rules and their wording.
 */
public interface DevSkillTreeTools {

    /** One short line for the tile: points free / spent, ranks learned ("12 free · 9 spent · 4 nodes"). */
    String summary(Player player, String skillKey);

    /** Spends the player's free points in this skill's tree as a player would; returns the ranks learned. */
    int learnAll(Player player, String skillKey);

    /** Empties this skill's tree for free; the points come back. */
    void resetTree(Player player, String skillKey);

    /** Every node of this skill's tree at its top rank, whatever the points say (testing only). */
    void maxTree(Player player, String skillKey);

    /** The registered tools, or null while no skill trees are loaded. */
    static DevSkillTreeTools get() {
        return Holder.tools;
    }

    /** Registers the tools (null unregisters, on disable). */
    static void register(DevSkillTreeTools tools) {
        Holder.tools = tools;
    }

    /** Keeps the registration out of the interface's public surface. */
    final class Holder {
        private static volatile DevSkillTreeTools tools;

        private Holder() {
        }
    }
}
