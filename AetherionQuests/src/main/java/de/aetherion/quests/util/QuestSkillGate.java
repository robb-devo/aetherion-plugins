package de.aetherion.quests.util;


import de.aetherion.core.api.BarChrome;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillService;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.ui.QuestNote;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;


/**
 * Skill / account level gates for quest accept.
 */
public final class QuestSkillGate {


    private QuestSkillGate() {
    }



    /**
     * @return null if ok, otherwise a short player-facing deny line
     */
    public static String failReason(Player player, Quest quest) {
        if (player == null || quest == null || !quest.hasSkillRequirement()) {
            return null;
        }

        SkillService skills = skills();
        if (skills == null) {
            return "§cSkill system offline. Try again later.";
        }

        if (quest.getRequiredAccountLevel() > 0) {
            int have = skills.accountLevel(player);
            int need = quest.getRequiredAccountLevel();
            if (have < need) {
                return "§cNeed Level §f" + need
                        + "§c. Yours: §f" + have + "§c.";
            }
        }

        if (quest.getRequiredCategory() != null && quest.getRequiredCategoryLevel() > 0) {
            AetherSkill.Category cat = quest.getRequiredCategory();
            int have = skills.highestLevel(player, cat);
            int need = quest.getRequiredCategoryLevel();
            if (have < need) {
                return "§cNeed " + plainCategory(cat) + " skill level §f" + need
                        + "§c. Yours: §f" + have + "§c.";
            }
        }

        if (quest.getRequiredSkillId() != null && !quest.getRequiredSkillId().isBlank()
                && quest.getRequiredSkillLevel() > 0) {
            // since the skill trees (2026-12-11) a skill id is a skill's key ("mining"); the old talent ids are gone
            AetherSkill.Category skill = AetherSkill.Category.byKey(quest.getRequiredSkillId());
            if (skill == null || !skill.leveled()) {
                return "§cUnknown skill gate. Tell staff.";
            }
            int have = skills.skillLevel(player, skill);
            int need = quest.getRequiredSkillLevel();
            if (have < need) {
                return "§cNeed §f" + skill.plain() + " §clevel §f" + need
                        + "§c. Yours: §f" + have + "§c.";
            }
        }

        return null;
    }


    public static String requirementHint(Quest quest) {
        if (quest == null || !quest.hasSkillRequirement()) {
            return null;
        }
        StringBuilder sb = new StringBuilder("§8Requires: ");
        boolean first = true;
        if (quest.getRequiredAccountLevel() > 0) {
            sb.append("§7Lv §f").append(quest.getRequiredAccountLevel());
            first = false;
        }
        if (quest.getRequiredCategory() != null && quest.getRequiredCategoryLevel() > 0) {
            if (!first) {
                sb.append("§8 · ");
            }
            sb.append("§7")
                    .append(plainCategory(quest.getRequiredCategory()))
                    .append(" Lv §f")
                    .append(quest.getRequiredCategoryLevel());
            first = false;
        }
        if (quest.getRequiredSkillId() != null && !quest.getRequiredSkillId().isBlank()
                && quest.getRequiredSkillLevel() > 0) {
            if (!first) {
                sb.append("§8 · ");
            }
            AetherSkill.Category skill = AetherSkill.Category.byKey(quest.getRequiredSkillId());
            String name = skill != null ? skill.plain() : quest.getRequiredSkillId();
            sb.append("§7").append(name).append(" Lv §f").append(quest.getRequiredSkillLevel());
        }
        return sb.toString();
    }


    /**
     * Tells the player why a quest cannot start yet (an accept that slipped past the offer, a tracked quest): a note
     * under the compass, top right (2026-12-17, standing rule: quest status never in the chat, never over the
     * hotbar). The caption line only when the HUD cannot draw the note (classic HUD, pack off).
     */
    public static void tell(Player player, Quest quest, String gateFail) {
        if (player == null || gateFail == null) {
            return;
        }
        String title = quest == null ? LangPack.msg(player, "quest_gate", "Not yet")
                : LangPack.questTitle(player, quest.getId(), quest.getTitle());
        List<String> rows = new ArrayList<>();
        rows.add(gateFail);
        rows.add(requirementHint(quest));
        QuestNote.showOr(player, BarChrome.Icon.WARN, title, NamedTextColor.RED, rows, 140, List.of(gateFail));
    }


    private static String plainCategory(AetherSkill.Category category) {
        if (category == null) {
            return "Skill";
        }
        String raw = category.name();
        if (raw.isEmpty()) {
            return "Skill";
        }
        return raw.charAt(0) + raw.substring(1).toLowerCase(java.util.Locale.ROOT);
    }


    /** Aetherion (account) level, or -1 when Items is offline. */
    public static int accountLevel(Player player) {
        SkillService skills = skills();
        if (skills == null || player == null) {
            return -1;
        }
        return skills.accountLevel(player);
    }

    private static SkillService skills() {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null) {
            return null;
        }
        return items.getSkills();
    }

}
