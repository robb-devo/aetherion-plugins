package de.aetherion.items.skill;

import org.bukkit.Material;

/**
 * The skills a player levels by playing. Until 2026-12-11 this enum also held the 60 talents that went into talent
 * slots; the skill trees replaced them (Robb: "die auswählbaren skills, zu einem skill tree"), see
 * {@link de.aetherion.items.skill.tree.TreeNode}. The name stays because some 200 places say
 * {@code AetherSkill.Category}.
 */
public final class AetherSkill {

    private AetherSkill() {
    }

    public enum Category {
        COMBAT("§cCombat", Material.IRON_SWORD),
        MINING("§9Mining", Material.IRON_PICKAXE),
        FORAGING("§aForaging", Material.IRON_AXE),
        FARMING("§6Farming", Material.GOLDEN_HOE),
        FISHING("§bFishing", Material.FISHING_ROD),
        /** Not a skill: only the accessories' "utility" charm line still uses it. */
        UTILITY("§eUtility", Material.CLOCK),
        DUNGEON("§5Dungeon", Material.IRON_BARS);

        private final String title;
        private final Material icon;

        Category(String title, Material icon) {
            this.title = title;
            this.icon = icon;
        }

        public String title() {
            return title;
        }

        public Material icon() {
            return icon;
        }

        /** Plain name without colour ("Mining"). */
        public String plain() {
            return title.length() > 2 && title.charAt(0) == '§' ? title.substring(2) : title;
        }

        /** Lower-case key for storage and commands ("mining"). */
        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** The six skills a player levels by playing (everything but {@link #UTILITY}). */
        public boolean leveled() {
            return this != UTILITY;
        }

        public static final Category[] LEVELED = {COMBAT, MINING, FORAGING, FARMING, FISHING, DUNGEON};

        public static Category byKey(String key) {
            if (key == null) {
                return null;
            }
            for (Category category : values()) {
                if (category.key().equalsIgnoreCase(key.trim())) {
                    return category;
                }
            }
            return null;
        }
    }
}
