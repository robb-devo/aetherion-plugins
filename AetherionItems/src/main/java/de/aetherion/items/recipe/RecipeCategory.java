package de.aetherion.items.recipe;

/*
 * =========================================================
 * RECIPE CATEGORY
 * =========================================================
 *
 * Kategorien für das Aetherion Recipe Book.
 *
 * Neue Kategorien können später einfach ergänzt werden.
 * =========================================================
 */

public enum RecipeCategory {

    /*
     * =========================================================
     * MINING
     * =========================================================
     */

    MINING(
            "Mining",
            "⛏"
    ),


    /*
     * =========================================================
     * RESOURCES
     * =========================================================
     */

    RESOURCES(
            "Resources",
            "▣"
    ),


    /*
     * =========================================================
     * COMBAT
     * =========================================================
     */

    COMBAT(
            "Combat",
            "⚔"
    ),


    /*
     * =========================================================
     * ARMOR
     * =========================================================
     */

    ARMOR(
            "Armor",
            "🛡"
    ),


    FARMING(
            "Farming",
            "🌾"
    ),


    FORAGING(
            "Foraging",
            "🪓"
    ),


    FISHING(
            "Fishing",
            "🎣"
    ),


    BOOSTERS(
            "Boosters",
            "✦"
    ),


    CHARMS(
            "Charms",
            "★"
    ),


    /*
     * =========================================================
     * AETHER MOBS
     * =========================================================
     *
     * Platzhalter für das zukünftige Pet / Follower-System.
     *
     * Die Kategorie existiert bereits im Recipe Book,
     * kann aber über eine UnlockRequirement gesperrt werden.
     *
     * =========================================================
     */

    AETHER_MOBS(
            "Aethermobs",
            "🐾"
    );


    /*
     * =========================================================
     * DATA
     * =========================================================
     */

    private final String displayName;

    private final String icon;


    /*
     * =========================================================
     * CONSTRUCTOR
     * =========================================================
     */

    RecipeCategory(
            String displayName,
            String icon
    ) {

        this.displayName = displayName;
        this.icon = icon;
    }


    /*
     * =========================================================
     * SHELF
     * =========================================================
     *
     * Where the book files a recipe. Every armour piece of the
     * five skill sets and the diving set stands under ARMOR,
     * one shelf per skill (a playtester's idea, 2026-12-03:
     * armour as one category, sorted by skill); the skill
     * categories keep the tools. The catcher set stays with the
     * Aethermobs, whose category has its own lock.
     * =========================================================
     */

    private static final java.util.regex.Pattern SKILL_ARMOR = java.util.regex.Pattern.compile(
            "^(?:(?:combat|mining|farming|foraging|fishing)_(?:helmet|chestplate|leggings|boots)(?:_\\d)?"
                    + "|diving_(?:helmet|chestplate|leggings|boots))$");

    public static RecipeCategory shelf(String id, RecipeCategory registered) {
        if (id != null && SKILL_ARMOR.matcher(id.toLowerCase(java.util.Locale.ROOT)).matches()) {
            return ARMOR;
        }
        return registered;
    }


    /*
     * =========================================================
     * DISPLAY NAME
     * =========================================================
     */

    public String getDisplayName() {

        return displayName;
    }


    /*
     * =========================================================
     * ICON
     * =========================================================
     */

    public String getIcon() {

        return icon;
    }
}