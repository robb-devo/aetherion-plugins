package de.aetherion.quests.model;

public class Objective {

    private final ObjectiveType type;

    private final String target;

    private final int amount;


    public Objective(
            ObjectiveType type,
            String target,
            int amount
    ) {

        this.type = type;
        this.target = target;
        this.amount = amount;

    }


    public ObjectiveType getType() {

        return type;

    }


    public String getTarget() {

        return target;

    }


    public int getAmount() {

        return amount;

    }


    public String getDisplayName() {

        if (target == null || target.isBlank()) {
            return "Objective";
        }

        if (target.equalsIgnoreCase("ANY")) {
            return type == ObjectiveType.CATCH ? "§dCatch a Pet" : "Any";
        }

        if (target.equalsIgnoreCase("AETHERION_MANAGER")) {
            return de.aetherion.core.api.JournalText.t("§eAetherion Manager");
        }

        if (target.equalsIgnoreCase("AETHER_SKILL")) {
            return "§eLearn a Tree Node";
        }

        if (target.equalsIgnoreCase("AETHER_CODEX")) {
            return "§eOpen the Codex";
        }

        if (target.equalsIgnoreCase("COMBAT_READY")) {
            return "§cArmour on · blade up";
        }

        // Sergeant Vex's drill (tutorial.CombatTeach), reported by the Items combat kit.
        if (target.equalsIgnoreCase("COMBAT_PARRY")) {
            return "§eParry (F)";
        }

        if (target.equalsIgnoreCase("COMBAT_DODGE")) {
            return "§bRoll through";
        }

        if (target.equalsIgnoreCase("COMBAT_FINISHER")) {
            return "§6Finisher";
        }

        if (target.equalsIgnoreCase("ANY_ORE")) {
            return "Ore gathered";
        }

        if (target.equalsIgnoreCase("APPLY_BOOSTER") || target.equalsIgnoreCase("AETHER_ANVIL")) {
            return "§6Apply a Booster";
        }

        if (target.equalsIgnoreCase("BORDERLANDS_RITE")) {
            return "§cIgnite a Borderlands Spirit";
        }

        if (target.equalsIgnoreCase("AETHERION_PET_MENU")) {
            return "§dOpen Pet Menu";
        }

        if (target.equalsIgnoreCase("AETHER_PET")) {
            return "§dEquip a Pet";
        }

        if (target.equalsIgnoreCase("simple_pickaxe")) {
            return "§fSimple Pickaxe";
        }

        if (target.equalsIgnoreCase("mining_pickaxe")) {
            return "§fMining Pickaxe";
        }

        if (target.equalsIgnoreCase("MERCHANT_CHEST")) {
            return "Merchant Chest";
        }

        // Main story: lore finds by their item name, story TALK targets by their name.
        if (target.toLowerCase().startsWith("lore_")) {
            de.aetherion.items.lore.StoryLore lore = de.aetherion.items.lore.StoryLore.byId(target);
            if (lore != null) {
                return "§6" + lore.displayName();
            }
        }
        if (type == ObjectiveType.TALK) {
            String story = switch (target.toLowerCase()) {
                case "berit" -> "Talk to Mother Berit";
                case "ysolde" -> "Talk to Ysolde Thorne";
                case "hesper" -> "Talk to Hesper Kael";
                case "bellkeeper" -> "Talk to Sister Aurel";
                default -> null;
            };
            if (story != null) {
                return story;
            }
        }

        String[] parts = target.toLowerCase().split("_");
        StringBuilder result = new StringBuilder();

        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }

            if (result.length() > 0) {
                result.append(' ');
            }

            result.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                result.append(part.substring(1));
            }
        }

        return result.toString();
    }

}