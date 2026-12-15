package de.aetherion.items.model;

import de.aetherion.items.core.BoosterLimits;
import de.aetherion.items.item.ItemLore;

import java.util.ArrayList;
import java.util.List;

public class BoosterStats {

    /*
     * =========================================================
     * CORE BOOSTER FLAT
     * =========================================================
     *
     * Added to Mining Power, Fortune, Damage and Defense.
     * Percent stacking exploded once items already had big stats.
     */

    /**
     * Wave 2: sized so a typical load (10◆ tool + 6◆ chest + 4 Gold ×3)
     * is ~20% of the comfortable full-stack band. 14 Mythic Diamond on a
     * T5 tool is ~+35% of that piece — rewarding, not a second set.
     */
    public static double getCoreFlat(BoosterType boosterType, Rarity rarity) {
        return switch (boosterType) {
            case COAL -> switch (rarity) {
                case COMMON -> 0.8;
                case UNCOMMON -> 1.2;
                case RARE -> 1.6;
                case EPIC -> 2.0;
                case LEGENDARY -> 2.4;
                case MYTHIC, AETHERED -> 3.0;
            };
            case IRON -> switch (rarity) {
                case COMMON -> 1.2;
                case UNCOMMON -> 1.8;
                case RARE -> 2.4;
                case EPIC -> 3.2;
                case LEGENDARY -> 4.0;
                case MYTHIC, AETHERED -> 4.8;
            };
            case GOLD -> switch (rarity) {
                case COMMON -> 2.0;
                case UNCOMMON -> 2.8;
                case RARE -> 3.6;
                case EPIC -> 4.6;
                case LEGENDARY -> 5.6;
                case MYTHIC, AETHERED -> 7.0;
            };
            case DIAMOND -> switch (rarity) {
                case COMMON -> 2.8;
                case UNCOMMON -> 3.8;
                case RARE -> 5.0;
                case EPIC -> 6.2;
                case LEGENDARY -> 7.4;
                case MYTHIC, AETHERED -> 9.0;
            };
            case EMERALD, REDSTONE, LAPIS, GLOWSTONE, WHEAT, CARROT, OAK, BIRCH -> 0.0;
        };
    }

    public static double getPercentage(BoosterType boosterType, Rarity rarity) {
        return getCoreFlat(boosterType, rarity);
    }


    /*
     * =========================================================
     * SPECIAL BOOSTER WERTE
     * =========================================================
     *
     * Diese Werte sind KEINE Prozentwerte.
     *
     * Added directly onto the special stat. Not compounded.
     */

    public static double getSpecialStat(
            BoosterType boosterType,
            Rarity rarity
    ) {

        return switch (boosterType) {

            /*
             * =====================================================
             * EMERALD
             * =====================================================
             *
             * Mining / Foraging Spread
             */

            case EMERALD -> switch (rarity) {

                case COMMON -> 3.0;
                case UNCOMMON -> 4.5;
                case RARE -> 6.5;
                case EPIC -> 9.0;
                case LEGENDARY -> 12.0;
                case MYTHIC, AETHERED -> 15.0;
            };


            /*
             * =====================================================
             * REDSTONE
             * =====================================================
             *
             * Attack Spread
             */

            case REDSTONE -> switch (rarity) {

                case COMMON -> 3.0;
                case UNCOMMON -> 4.5;
                case RARE -> 6.5;
                case EPIC -> 9.0;
                case LEGENDARY -> 12.0;
                case MYTHIC, AETHERED -> 15.0;
            };


            /*
             * =====================================================
             * LAPIS
             * =====================================================
             *
             * Health
             */

            case LAPIS -> switch (rarity) {

                case COMMON -> 3.0;
                case UNCOMMON -> 4.5;
                case RARE -> 6.5;
                case EPIC -> 9.0;
                case LEGENDARY -> 12.0;
                case MYTHIC, AETHERED -> 15.0;
            };


            case GLOWSTONE -> switch (rarity) {

                case COMMON -> 0.8;
                case UNCOMMON -> 1.2;
                case RARE -> 1.5;
                case EPIC -> 1.8;
                case LEGENDARY -> 2.2;
                case MYTHIC, AETHERED -> 2.8;
            };


            case WHEAT -> switch (rarity) {

                case COMMON -> 0.8;
                case UNCOMMON -> 1.2;
                case RARE -> 1.6;
                case EPIC -> 2.2;
                case LEGENDARY -> 2.8;
                case MYTHIC, AETHERED -> 3.5;
            };


            case CARROT -> switch (rarity) {

                case COMMON -> 3.0;
                case UNCOMMON -> 4.5;
                case RARE -> 6.5;
                case EPIC -> 9.0;
                case LEGENDARY -> 12.0;
                case MYTHIC, AETHERED -> 15.0;
            };


            case OAK -> switch (rarity) {

                case COMMON -> 3.0;
                case UNCOMMON -> 4.5;
                case RARE -> 6.5;
                case EPIC -> 9.0;
                case LEGENDARY -> 12.0;
                case MYTHIC, AETHERED -> 15.0;
            };


            case BIRCH -> switch (rarity) {

                case COMMON -> 0.4;
                case UNCOMMON -> 0.6;
                case RARE -> 0.8;
                case EPIC -> 1.1;
                case LEGENDARY -> 1.5;
                case MYTHIC, AETHERED -> 1.8;
            };


            case COAL,
                 IRON,
                 GOLD,
                 DIAMOND -> 0.0;
        };
    }


    /*
     * =========================================================
     * BOOSTER ITEM LORE
     * =========================================================
     */

    public static List<String> createItemLore(BoosterType boosterType) {
        List<String> lore = new ArrayList<>();
        boolean core = boosterType.isCore();
        boolean percent = !core && loreAsPercent(boosterType);

        lore.add("§7Adds to §f" + statLabel(boosterType) + "§7.");
        lore.add("§8Works on: " + appliesTo(boosterType));
        lore.add("");
        double share = de.aetherion.items.item.CombatCurve.share(boosterType) * 100.0;
        if (de.aetherion.items.item.CombatCurve.combatOnly(boosterType)) {
            // Combat stats grow by a share of the piece's own value (the combat curve), not by a flat per rarity.
            lore.add("§a+" + ItemLore.formatStat(share) + "% §7of the piece's own value per booster.");
            lore.add("§8Better gear gains more. " + BoosterLimits.MAX_TOTAL + " boosters: +"
                    + ItemLore.formatStat(share * BoosterLimits.MAX_TOTAL) + "%.");
            lore.add("");
            lore.add("§eSocket §7at the Custom Anvil. §8Max " + BoosterLimits.MAX_TOTAL + " per item, "
                    + BoosterLimits.MAX_SLOTS + " with Bonegrafts.");
            return lore;
        }
        if (core) {
            lore.add("§7Weapons and armor: §a+" + ItemLore.formatStat(share) + "% §7of the piece's");
            lore.add("§7own Damage and Defense per booster.");
            lore.add("");
            lore.add("§7Mining Power and Fortune, per item rarity:");
        } else {
            lore.add("§7Per item rarity:");
        }
        for (Rarity rarity : Rarity.values()) {
            double value = core
                    ? getCoreFlat(boosterType, rarity)
                    : getSpecialStat(boosterType, rarity);
            lore.add(rarity.getChatColor()
                    + titleCase(rarity.name())
                    + " §a+"
                    + ItemLore.formatStat(value)
                    + (percent ? "%" : ""));
        }
        lore.add("");
        lore.add("§eSocket §7at the Custom Anvil. §8Max " + BoosterLimits.MAX_TOTAL + " per item, "
                + BoosterLimits.MAX_SLOTS + " with Bonegrafts.");
        return lore;
    }

    private static String titleCase(String name) {
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    public static String statLabel(BoosterType boosterType) {
        return switch (boosterType) {
            case COAL, IRON, GOLD, DIAMOND -> "Mining Power, Fortune, Damage, Defense";
            case EMERALD -> "Spread";
            case REDSTONE -> "Attack Spread";
            case LAPIS -> "Health";
            case GLOWSTONE -> "Speed";
            case WHEAT -> "Pet Catch Rate";
            case CARROT -> "Harvest";
            case OAK -> "Crit Damage";
            case BIRCH -> "Crit Chance";
        };
    }

    private static boolean loreAsPercent(BoosterType boosterType) {
        return boosterType == BoosterType.GLOWSTONE
                || boosterType == BoosterType.WHEAT
                || boosterType == BoosterType.OAK
                || boosterType == BoosterType.BIRCH;
    }

    public static String appliesTo(BoosterType boosterType) {
        return switch (boosterType) {
            case COAL, IRON, GOLD, DIAMOND -> "Tools, weapons and armor with those stats";
            case EMERALD -> "Items with Spread";
            case REDSTONE -> "Weapons and combat armor";
            case LAPIS -> "Armor with Health";
            case GLOWSTONE -> "All boots";
            case WHEAT -> "Catcher armor";
            case CARROT -> "Farming tools and armor";
            case OAK, BIRCH -> "Weapons and combat chestplates";
        };
    }

    /*
     * =========================================================
     * PRIVATE CONSTRUCTOR
     * =========================================================
     */

    private BoosterStats() {
    }
}
