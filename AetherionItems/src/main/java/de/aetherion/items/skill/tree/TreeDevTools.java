package de.aetherion.items.skill.tree;

import de.aetherion.items.menu.dev.DevSkillTreeTools;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillService;

import org.bukkit.entity.Player;

/** The skill trees behind DEV › Player › Skills: one tile row per skill (summary, learn all, reset, max). */
public final class TreeDevTools implements DevSkillTreeTools {

    private final SkillService skills;

    public TreeDevTools(SkillService skills) {
        this.skills = skills;
    }

    @Override
    public String summary(Player player, String skillKey) {
        AetherSkill.Category skill = AetherSkill.Category.byKey(skillKey);
        if (player == null || skill == null || !skill.leveled()) {
            return "no tree";
        }
        if (!skills.treeOpen(player, skill)) {
            return "not open yet (first dungeon)";
        }
        int nodes = 0;
        for (TreeNode node : TreeNode.of(skill)) {
            if (skills.treeRank(player, node) > 0) {
                nodes++;
            }
        }
        return skills.treeFree(player, skill) + " free · " + skills.treeSpent(player, skill) + " spent · " + nodes
                + (nodes == 1 ? " node" : " nodes");
    }

    @Override
    public int learnAll(Player player, String skillKey) {
        AetherSkill.Category skill = AetherSkill.Category.byKey(skillKey);
        return player == null || skill == null || !skill.leveled() ? 0 : skills.learnGreedy(player, skill);
    }

    @Override
    public void resetTree(Player player, String skillKey) {
        AetherSkill.Category skill = AetherSkill.Category.byKey(skillKey);
        if (player != null && skill != null && skill.leveled()) {
            skills.clearTree(player, skill);
        }
    }

    @Override
    public void maxTree(Player player, String skillKey) {
        AetherSkill.Category skill = AetherSkill.Category.byKey(skillKey);
        if (player != null && skill != null && skill.leveled()) {
            skills.maxTree(player, skill);
        }
    }
}
