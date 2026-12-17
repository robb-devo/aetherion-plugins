package de.aetherion.items.skill.tree;

import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.skill.AetherSkill.Category;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The 102 nodes of the six skill trees (plan v3, Robb's OK 2026-12-11): per skill the emblem (the skill's own symbol,
 * open from level 1) and four lanes of four tiers (II at level 10, III at 25, IV at 50, V at 100). Every node has three
 * ranks, so a tree holds 51 ranks, and a skill gives 51 points by level 150 ({@link SkillTrees#pointsAt}).
 *
 * <p>Robb's rules for the content: plain values and plain useful things, no invented mechanics that need explaining,
 * every node one sentence whose name says what it does. A node's {@link #value(int)} is its whole effect at a rank;
 * the code that applies it asks {@link de.aetherion.items.skill.SkillService#treeValue} and never counts ranks itself.
 *
 * <p>Ids ({@link #id()}) are stored in {@code skills.yml} and used by the other plugins (they look nodes up by id, so
 * a module jar never links to a constant the Items jar might not have): never rename one.
 */
public enum TreeNode {

    // ------------------------------------------------------------------------------------------------ Mining
    MINING_FASTER(Category.MINING, -1, 1, Shape.EMBLEM, "Faster Mining", Material.IRON_PICKAXE, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "Mine {v} faster.", "Du baust {v} schneller ab."),
    MINING_POWER(Category.MINING, 0, 2, Shape.CIRCLE, "Mining Power", Material.DIAMOND_PICKAXE, Unit.PLUS,
            new double[] {8, 16, 24}, ItemCapability.MINING_POWER, Where.TOOL,
            "{v} Mining Power.", "{v} Mining Power."),
    MINING_STONE_BREAKER(Category.MINING, 0, 3, Shape.DIAMOND, "Stone Breaker", Material.FLINT, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.TOOL,
            "Stone and other plain rock break {v} faster.", "Stein und anderes einfaches Gestein bricht {v} schneller."),
    MINING_BURST(Category.MINING, 0, 4, Shape.DIAMOND, "Mining Burst", Material.BLAZE_POWDER, Unit.SECONDS,
            new double[] {6, 9, 12}, null, Where.TOOL,
            "Every 50 ores, you mine 50% faster for {v}.", "Alle 50 Erze baust du {v} lang 50 % schneller ab."),
    MINING_VEIN(Category.MINING, 0, 5, Shape.DIAMOND, "Vein Mining", Material.DIAMOND, Unit.NUMBER,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "An ore also breaks {v} touching ore of its kind.", "Ein Erz nimmt {v} angrenzendes Erz seiner Sorte mit."),
    MINING_FORTUNE(Category.MINING, 1, 2, Shape.CIRCLE, "Fortune", Material.RAW_GOLD, Unit.PLUS,
            new double[] {5, 10, 15}, ItemCapability.FORTUNE, Where.TOOL,
            "{v} Fortune.", "{v} Fortune."),
    MINING_SPREAD(Category.MINING, 1, 3, Shape.CIRCLE, "Spread", Material.GUNPOWDER, Unit.PLUS,
            new double[] {2, 4, 6}, ItemCapability.SPREAD, Where.TOOL,
            "{v} Spread.", "{v} Spread."),
    MINING_FORTUNE_HIGH(Category.MINING, 1, 4, Shape.CIRCLE, "Fortune", Material.GOLD_INGOT, Unit.PLUS,
            new double[] {12, 24, 36}, ItemCapability.FORTUNE, Where.TOOL,
            "{v} Fortune.", "{v} Fortune."),
    MINING_DOUBLE_ORE(Category.MINING, 1, 5, Shape.DIAMOND, "Double Ore", Material.RAW_IRON, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.TOOL,
            "{v} chance that an ore drops twice.", "{v} Chance, dass ein Erz doppelt droppt."),
    MINING_ORE_SIGHT(Category.MINING, 2, 2, Shape.DIAMOND, "Ore Sight", Material.ENDER_EYE, Unit.SECONDS,
            new double[] {30, 20, 10}, null, Where.TOOL,
            "Every {v}, ores within 12 blocks glow for 4 s.", "Alle {v} leuchten Erze im Umkreis von 12 Blöcken 4 s lang."),
    MINING_CRYSTAL_FINDS(Category.MINING, 2, 3, Shape.CIRCLE, "Crystal Finds", Material.AMETHYST_SHARD, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.TOOL,
            "Crystal Finds turn up {v} more often.", "Crystal Finds tauchen {v} öfter auf."),
    MINING_COMPACT(Category.MINING, 2, 4, Shape.CIRCLE, "Compact Drops", Material.BUNDLE, Unit.PERCENT,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "{v} chance that a drop comes compacted.", "{v} Chance, dass ein Drop verdichtet kommt."),
    // Heavier Crystals replaced Crystal Sight (plan v3) on 2026-12-11: every geode already glows for everyone.
    MINING_HEAVY_CRYSTALS(Category.MINING, 2, 5, Shape.CIRCLE, "Heavier Crystals", Material.QUARTZ, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "Crystal Finds weigh {v} more.", "Crystal Finds wiegen {v} mehr."),
    MINING_XP(Category.MINING, 3, 2, Shape.CIRCLE, "Mining XP", Material.EXPERIENCE_BOTTLE, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} more Mining XP.", "{v} mehr Mining-XP."),
    MINING_CONTRACT_PAY(Category.MINING, 3, 3, Shape.CIRCLE, "Contract Pay", Material.GOLD_NUGGET, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.ANYWHERE,
            "Foreman contracts pay {v} more coins.", "Foreman-Aufträge zahlen {v} mehr Münzen."),
    MINING_CAVE_POWER(Category.MINING, 3, 4, Shape.CIRCLE, "Cave Power", Material.LANTERN, Unit.PLUS,
            new double[] {6, 12, 18}, ItemCapability.MINING_POWER, Where.DARK,
            "{v} Mining Power in caves and at night.", "{v} Mining Power in Höhlen und nachts."),
    MINING_DEEP_FORTUNE(Category.MINING, 3, 5, Shape.CIRCLE, "Deep Fortune", Material.LAPIS_LAZULI, Unit.PLUS,
            new double[] {10, 20, 30}, ItemCapability.FORTUNE, Where.LULLVEINS,
            "{v} Fortune in the Lullveins.", "{v} Fortune in den Lullveins."),

    // ------------------------------------------------------------------------------------------------ Combat
    COMBAT_LONGER_DODGE(Category.COMBAT, -1, 1, Shape.EMBLEM, "Longer Dodge", Material.IRON_SWORD, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.ANYWHERE,
            "Your dodge goes {v} further.", "Dein Ausweichen trägt {v} weiter."),
    COMBAT_DAMAGE(Category.COMBAT, 0, 2, Shape.CIRCLE, "Damage", Material.DIAMOND_SWORD, Unit.PLUS,
            new double[] {3, 6, 9}, ItemCapability.DAMAGE, Where.ANYWHERE,
            "{v} Damage.", "{v} Damage."),
    COMBAT_CRIT_CHANCE(Category.COMBAT, 0, 3, Shape.CIRCLE, "Crit Chance", Material.SPECTRAL_ARROW, Unit.PLUS_PERCENT,
            new double[] {2, 4, 6}, ItemCapability.CRIT_CHANCE, Where.ANYWHERE,
            "{v} Crit Chance.", "{v} Crit Chance."),
    COMBAT_CRIT_DAMAGE(Category.COMBAT, 0, 4, Shape.CIRCLE, "Crit Damage", Material.FIRE_CHARGE, Unit.PLUS_PERCENT,
            new double[] {10, 20, 30}, ItemCapability.CRIT_DAMAGE, Where.ANYWHERE,
            "{v} Crit Damage.", "{v} Crit Damage."),
    COMBAT_DOUBLE_STRIKE(Category.COMBAT, 0, 5, Shape.DIAMOND, "Double Strike", Material.GOLDEN_SWORD, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} chance that a melee hit strikes twice.", "{v} Chance, dass ein Nahkampftreffer doppelt trifft."),
    COMBAT_HEALTH(Category.COMBAT, 1, 2, Shape.CIRCLE, "Health", Material.GOLDEN_APPLE, Unit.PLUS,
            new double[] {10, 20, 30}, ItemCapability.HEALTH, Where.ANYWHERE,
            "{v} Health.", "{v} Health."),
    COMBAT_DEFENSE(Category.COMBAT, 1, 3, Shape.CIRCLE, "Defense", Material.IRON_CHESTPLATE, Unit.PLUS,
            new double[] {5, 10, 15}, ItemCapability.DEFENSE, Where.ANYWHERE,
            "{v} Defense.", "{v} Defense."),
    COMBAT_REGEN(Category.COMBAT, 1, 4, Shape.CIRCLE, "Health Regen", Material.GLISTERING_MELON_SLICE, Unit.PERCENT,
            new double[] {25, 50, 75}, null, Where.ANYWHERE,
            "You regain health {v} faster.", "Du regenerierst Leben {v} schneller."),
    COMBAT_SECOND_CHANCE(Category.COMBAT, 1, 5, Shape.DIAMOND, "Second Chance", Material.TOTEM_OF_UNDYING, Unit.MINUTES,
            new double[] {5, 4, 3}, null, Where.ANYWHERE,
            "Once every {v}, a lethal hit leaves you at 1 health.",
            "Einmal alle {v} lässt dich ein tödlicher Treffer mit 1 Leben stehen."),
    COMBAT_RECHARGE(Category.COMBAT, 2, 2, Shape.CIRCLE, "Faster Recharge", Material.ECHO_SHARD, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.ANYWHERE,
            "Weapon abilities recharge {v} faster.", "Waffen-Fähigkeiten laden {v} schneller auf."),
    COMBAT_DODGE_RECHARGE(Category.COMBAT, 2, 3, Shape.CIRCLE, "Dodge Recharge", Material.FEATHER, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.ANYWHERE,
            "Your dodge recharges {v} faster.", "Dein Ausweichen lädt {v} schneller auf."),
    COMBAT_ATTACK_SPREAD(Category.COMBAT, 2, 4, Shape.CIRCLE, "Attack Spread", Material.TRIDENT, Unit.PLUS,
            new double[] {4, 8, 12}, ItemCapability.ATTACK_SPREAD, Where.ANYWHERE,
            "{v} Attack Spread.", "{v} Attack Spread."),
    COMBAT_NO_COOLDOWN(Category.COMBAT, 2, 5, Shape.DIAMOND, "No Cooldown", Material.NETHER_STAR, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.ANYWHERE,
            "{v} chance that a weapon ability is ready again at once.",
            "{v} Chance, dass eine Waffen-Fähigkeit sofort wieder bereit ist."),
    COMBAT_BOSS_DAMAGE(Category.COMBAT, 3, 2, Shape.CIRCLE, "Boss Damage", Material.NETHERITE_SWORD, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "You deal {v} more damage to bosses.", "Du machst {v} mehr Schaden an Bossen."),
    COMBAT_LIFESTEAL(Category.COMBAT, 3, 3, Shape.CIRCLE, "Lifesteal", Material.GHAST_TEAR, Unit.PERCENT,
            new double[] {2, 4, 6}, null, Where.ANYWHERE,
            "You heal {v} of the damage you deal.", "Du heilst dich um {v} des Schadens, den du machst."),
    // Spirit Essence replaced Coin Drops (plan v3) on 2026-12-11: monsters here pay no coins, so it had nothing to raise;
    // vial farming (SpiritCatcher) is the real kill loop.
    COMBAT_SPIRIT_ESSENCE(Category.COMBAT, 3, 4, Shape.CIRCLE, "Spirit Essence", Material.DRAGON_BREATH, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.ANYWHERE,
            "Kills give {v} more spirit essence for vials.", "Kills geben {v} mehr Geisteressenz für Phiolen."),
    COMBAT_DOUBLE_LOOT(Category.COMBAT, 3, 5, Shape.DIAMOND, "Double Loot", Material.BONE, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} chance that a monster drops its loot twice.", "{v} Chance, dass ein Monster seine Beute doppelt fallen lässt."),

    // ------------------------------------------------------------------------------------------------ Foraging
    FORAGING_DOUBLE_CHOP(Category.FORAGING, -1, 1, Shape.EMBLEM, "Double Chop", Material.IRON_AXE, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "{v} chance that a chop counts twice.", "{v} Chance, dass ein Hieb doppelt zählt."),
    FORAGING_GOLD_SPOT(Category.FORAGING, 0, 2, Shape.CIRCLE, "Gold Spot", Material.GLOWSTONE_DUST, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.TOOL,
            "The gold spot stays lit {v} longer.", "Der Goldpunkt leuchtet {v} länger."),
    FORAGING_MORE_GOLD(Category.FORAGING, 0, 3, Shape.CIRCLE, "More Gold Spots", Material.HONEYCOMB, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.TOOL,
            "Gold spots show up {v} more often.", "Goldpunkte erscheinen {v} öfter."),
    FORAGING_CHOP_BURST(Category.FORAGING, 0, 4, Shape.DIAMOND, "Chop Burst", Material.BLAZE_POWDER, Unit.SECONDS,
            new double[] {6, 9, 12}, null, Where.TOOL,
            "Every 15 trees, each chop counts double for {v}.", "Alle 15 Bäume zählt jeder Hieb {v} lang doppelt."),
    FORAGING_ONE_HIT(Category.FORAGING, 0, 5, Shape.DIAMOND, "One-Hit Trees", Material.DIAMOND_AXE, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "{v} chance that a tree falls at the first chop.", "{v} Chance, dass ein Baum beim ersten Hieb fällt."),
    FORAGING_FORTUNE(Category.FORAGING, 1, 2, Shape.CIRCLE, "Fortune", Material.STICK, Unit.PLUS,
            new double[] {6, 12, 18}, ItemCapability.FORTUNE, Where.TOOL,
            "{v} Fortune.", "{v} Fortune."),
    FORAGING_CROWN_FINDS(Category.FORAGING, 1, 3, Shape.CIRCLE, "Crown Finds", Material.APPLE, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.TOOL,
            "Crown Finds turn up {v} more often.", "Crown Finds tauchen {v} öfter auf."),
    FORAGING_FORTUNE_HIGH(Category.FORAGING, 1, 4, Shape.CIRCLE, "Fortune", Material.GOLDEN_APPLE, Unit.PLUS,
            new double[] {12, 24, 36}, ItemCapability.FORTUNE, Where.TOOL,
            "{v} Fortune.", "{v} Fortune."),
    FORAGING_HEARTWOOD(Category.FORAGING, 1, 5, Shape.CIRCLE, "Heartwood", Material.BOWL, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.TOOL,
            "Heartwood turns up {v} more often.", "Heartwood taucht {v} öfter auf."),
    FORAGING_DOUBLE_JUMP(Category.FORAGING, 2, 2, Shape.DIAMOND, "Double Jump", Material.RABBIT_FOOT, Unit.SECONDS,
            new double[] {6, 4, 2}, null, Where.AIR,
            "Jump once more in mid-air. Ready again after {v}.", "Spring in der Luft noch einmal. Wieder bereit nach {v}."),
    FORAGING_HIGHER_JUMP(Category.FORAGING, 2, 3, Shape.CIRCLE, "Higher Jump", Material.PHANTOM_MEMBRANE, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.AIR,
            "Your mid-air jumps go {v} higher.", "Deine Sprünge in der Luft gehen {v} höher."),
    FORAGING_SPEED(Category.FORAGING, 2, 4, Shape.CIRCLE, "Speed", Material.SUGAR, Unit.PLUS,
            new double[] {3, 6, 9}, ItemCapability.SPEED, Where.AIR,
            "{v} Speed.", "{v} Speed."),
    FORAGING_TRIPLE_JUMP(Category.FORAGING, 2, 5, Shape.DIAMOND, "Triple Jump", Material.WIND_CHARGE, Unit.SECONDS,
            new double[] {9, 6, 3}, null, Where.AIR,
            "A third jump in mid-air. Ready again after {v}.", "Ein dritter Sprung in der Luft. Wieder bereit nach {v}."),
    FORAGING_XP(Category.FORAGING, 3, 2, Shape.CIRCLE, "Foraging XP", Material.EXPERIENCE_BOTTLE, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} more Foraging XP.", "{v} mehr Foraging-XP."),
    FORAGING_BOARD_PAY(Category.FORAGING, 3, 3, Shape.CIRCLE, "Board Pay", Material.PAPER, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.ANYWHERE,
            "Lumber Board orders pay {v} more coins.", "Aufträge vom Lumber Board zahlen {v} mehr Münzen."),
    FORAGING_MORE_WOOD(Category.FORAGING, 3, 4, Shape.CIRCLE, "More Wood", Material.CHARCOAL, Unit.PLUS,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "{v} log from every tree.", "{v} Stamm aus jedem Baum."),
    FORAGING_COMPACT(Category.FORAGING, 3, 5, Shape.CIRCLE, "Compact Wood", Material.BUNDLE, Unit.PERCENT,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "{v} chance that wood comes compacted.", "{v} Chance, dass Holz verdichtet kommt."),

    // ------------------------------------------------------------------------------------------------ Farming
    FARMING_DOUBLE_CROPS(Category.FARMING, -1, 1, Shape.EMBLEM, "Double Crops", Material.IRON_HOE, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "{v} chance that a crop drops twice.", "{v} Chance, dass eine Ernte doppelt droppt."),
    FARMING_HARVEST(Category.FARMING, 0, 2, Shape.CIRCLE, "Harvest", Material.WHEAT, Unit.PLUS,
            new double[] {20, 40, 60}, ItemCapability.HARVEST_SPREAD, Where.TOOL,
            "{v} Harvest.", "{v} Harvest."),
    FARMING_REGROWTH(Category.FARMING, 0, 3, Shape.CIRCLE, "Faster Regrowth", Material.BONE_MEAL, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.TOOL,
            "Your crops grow back {v} faster.", "Deine Pflanzen wachsen {v} schneller nach."),
    FARMING_HARVEST_BURST(Category.FARMING, 0, 4, Shape.DIAMOND, "Harvest Burst", Material.BLAZE_POWDER, Unit.SECONDS,
            new double[] {10, 15, 20}, null, Where.TOOL,
            "Every 150 crops, every crop drops double for {v}.", "Alle 150 Ernten droppt {v} lang jede Ernte doppelt."),
    FARMING_INSTANT_REGROWTH(Category.FARMING, 0, 5, Shape.DIAMOND, "Instant Regrowth", Material.GLOW_BERRIES,
            Unit.PERCENT, new double[] {10, 20, 30}, null, Where.TOOL,
            "{v} chance that a crop grows back at once.", "{v} Chance, dass eine Pflanze sofort nachwächst."),
    FARMING_FORTUNE(Category.FARMING, 1, 2, Shape.CIRCLE, "Fortune", Material.CARROT, Unit.PLUS,
            new double[] {6, 12, 18}, ItemCapability.FORTUNE, Where.TOOL,
            "{v} Fortune.", "{v} Fortune."),
    FARMING_HARVEST_HIGH(Category.FARMING, 1, 3, Shape.CIRCLE, "Harvest", Material.POTATO, Unit.PLUS,
            new double[] {25, 50, 75}, ItemCapability.HARVEST_SPREAD, Where.TOOL,
            "{v} Harvest.", "{v} Harvest."),
    FARMING_FORTUNE_HIGH(Category.FARMING, 1, 4, Shape.CIRCLE, "Fortune", Material.GOLDEN_CARROT, Unit.PLUS,
            new double[] {12, 24, 36}, ItemCapability.FORTUNE, Where.TOOL,
            "{v} Fortune.", "{v} Fortune."),
    FARMING_TRIPLE_CROPS(Category.FARMING, 1, 5, Shape.DIAMOND, "Triple Crops", Material.BEETROOT, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.TOOL,
            "{v} chance that a crop drops three times.", "{v} Chance, dass eine Ernte dreifach droppt."),
    FARMING_LONGER_SHINE(Category.FARMING, 2, 2, Shape.CIRCLE, "Longer Shine", Material.GLOWSTONE_DUST, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.TOOL,
            "Shining crops shine {v} longer.", "Goldene Pflanzen leuchten {v} länger."),
    FARMING_MORE_PRIZE(Category.FARMING, 2, 3, Shape.CIRCLE, "More Prize Crops", Material.PUMPKIN_PIE, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.TOOL,
            "Prize Crops turn up {v} more often.", "Prize Crops tauchen {v} öfter auf."),
    FARMING_HEAVIER_PRIZE(Category.FARMING, 2, 4, Shape.CIRCLE, "Heavier Prize Crops", Material.MELON_SLICE,
            Unit.PERCENT, new double[] {10, 20, 30}, null, Where.TOOL,
            "Prize Crops weigh {v} more.", "Prize Crops wiegen {v} mehr."),
    FARMING_COMPACT(Category.FARMING, 2, 5, Shape.CIRCLE, "Compact Crops", Material.BUNDLE, Unit.PERCENT,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "{v} chance that crops come compacted.", "{v} Chance, dass Ernte verdichtet kommt."),
    FARMING_XP(Category.FARMING, 3, 2, Shape.CIRCLE, "Farming XP", Material.EXPERIENCE_BOTTLE, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} more Farming XP.", "{v} mehr Farming-XP."),
    FARMING_ORDER_PAY(Category.FARMING, 3, 3, Shape.CIRCLE, "Order Pay", Material.PAPER, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.ANYWHERE,
            "Harvest Orders pay {v} more coins.", "Harvest Orders zahlen {v} mehr Münzen."),
    FARMING_GOLDEN_HOUR(Category.FARMING, 3, 4, Shape.CIRCLE, "Longer Golden Hour", Material.HONEY_BOTTLE,
            Unit.PERCENT, new double[] {20, 40, 60}, null, Where.ANYWHERE,
            "Golden Hour lasts {v} longer for you.", "Die Golden Hour dauert für dich {v} länger."),
    FARMING_ISLE_HARVEST(Category.FARMING, 3, 5, Shape.CIRCLE, "Isle Harvest", Material.WHEAT_SEEDS, Unit.PLUS,
            new double[] {10, 20, 30}, ItemCapability.FORTUNE, Where.FARM_ISLE,
            "{v} Fortune and Harvest on the Farming Isle.", "{v} Fortune und Harvest auf der Farming-Insel."),

    // ------------------------------------------------------------------------------------------------ Fishing
    FISHING_FASTER_BITES(Category.FISHING, -1, 1, Shape.EMBLEM, "Faster Bites", Material.FISHING_ROD, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "Fish bite {v} sooner.", "Fische beißen {v} früher."),
    FISHING_CATCH(Category.FISHING, 0, 2, Shape.CIRCLE, "Fish Catch", Material.COD, Unit.PLUS,
            new double[] {10, 20, 30}, ItemCapability.FISHING_CATCH, Where.TOOL,
            "{v} Fish Catch.", "{v} Fish Catch."),
    FISHING_SPEED(Category.FISHING, 0, 3, Shape.CIRCLE, "Fish Speed", Material.FEATHER, Unit.PLUS,
            new double[] {4, 8, 12}, ItemCapability.FISHING_SPEED, Where.TOOL,
            "{v} Fish Speed.", "{v} Fish Speed."),
    FISHING_CATCH_HIGH(Category.FISHING, 0, 4, Shape.CIRCLE, "Fish Catch", Material.SALMON, Unit.PLUS,
            new double[] {20, 40, 60}, ItemCapability.FISHING_CATCH, Where.TOOL,
            "{v} Fish Catch.", "{v} Fish Catch."),
    FISHING_DOUBLE_CATCH(Category.FISHING, 0, 5, Shape.DIAMOND, "Double Catch", Material.TROPICAL_FISH, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.TOOL,
            "{v} chance to land two fish at once.", "{v} Chance, zwei Fische auf einmal zu fangen."),
    FISHING_EASIER_REELING(Category.FISHING, 1, 2, Shape.CIRCLE, "Easier Reeling", Material.STRING, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.TOOL,
            "The reeling zone is {v} bigger.", "Die Zone beim Einholen ist {v} größer."),
    FISHING_STREAK_SAVER(Category.FISHING, 1, 3, Shape.CIRCLE, "Streak Saver", Material.LEAD, Unit.NUMBER,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "Your catch streak survives {v} miss.", "Deine Fangserie übersteht {v} Fehlschlag."),
    FISHING_BURST(Category.FISHING, 1, 4, Shape.DIAMOND, "Fishing Burst", Material.BLAZE_POWDER, Unit.SECONDS,
            new double[] {10, 15, 20}, null, Where.TOOL,
            "Every 20 catches, fish bite at once for {v}.", "Alle 20 Fänge beißen Fische {v} lang sofort."),
    FISHING_EASY_CATCH(Category.FISHING, 1, 5, Shape.DIAMOND, "Easy Catch", Material.DRIED_KELP, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.TOOL,
            "{v} chance that a bite needs no timing: any reel lands it.",
            "{v} Chance, dass ein Biss kein Timing braucht: jedes Einholen fängt ihn."),
    FISHING_SHOAL_SIGHT(Category.FISHING, 2, 2, Shape.DIAMOND, "Shoal Sight", Material.PRISMARINE_CRYSTALS,
            Unit.PERCENT, new double[] {0, 10, 20}, null, Where.FISH_ISLE,
            "An arrow points to the nearest shoal. Shoals bite {v} faster.",
            "Ein Pfeil zeigt zum nächsten Schwarm. Schwärme beißen {v} schneller."),
    FISHING_HEAVIER(Category.FISHING, 2, 3, Shape.CIRCLE, "Heavier Fish", Material.PUFFERFISH, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.FISH_ISLE,
            "Your fish weigh {v} more.", "Deine Fische wiegen {v} mehr."),
    FISHING_RARE_BITES(Category.FISHING, 2, 4, Shape.CIRCLE, "Rare Bites", Material.NAUTILUS_SHELL, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.FISH_ISLE,
            "Rare fish bite {v} more often.", "Seltene Fische beißen {v} öfter."),
    FISHING_LEGENDARY_BITES(Category.FISHING, 2, 5, Shape.CIRCLE, "Legendary Bites", Material.HEART_OF_THE_SEA,
            Unit.PERCENT, new double[] {20, 40, 60}, null, Where.FISH_ISLE,
            "Legendary fish bite {v} more often.", "Legendäre Fische beißen {v} öfter."),
    FISHING_XP(Category.FISHING, 3, 2, Shape.CIRCLE, "Fishing XP", Material.EXPERIENCE_BOTTLE, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} more Fishing XP.", "{v} mehr Fishing-XP."),
    FISHING_COMPACT(Category.FISHING, 3, 3, Shape.CIRCLE, "Compact Fish", Material.BUNDLE, Unit.PERCENT,
            new double[] {1, 2, 3}, null, Where.TOOL,
            "{v} chance that a catch comes compacted.", "{v} Chance, dass ein Fang verdichtet kommt."),
    FISHING_TROPHY_PAY(Category.FISHING, 3, 4, Shape.CIRCLE, "Trophy Pay", Material.GOLD_NUGGET, Unit.PERCENT,
            new double[] {15, 30, 45}, null, Where.ANYWHERE,
            "Odile pays {v} more for trophies.", "Odile zahlt {v} mehr für Trophäen."),
    FISHING_ISLE_CATCH(Category.FISHING, 3, 5, Shape.CIRCLE, "Isle Catch", Material.KELP, Unit.PLUS,
            new double[] {15, 30, 45}, ItemCapability.FISHING_CATCH, Where.FISH_ISLE,
            "{v} Fish Catch on the Fishing Isle.", "{v} Fish Catch auf der Fishing-Insel."),

    // ------------------------------------------------------------------------------------------------ Dungeon
    DUNGEON_CHEST_SIGHT(Category.DUNGEON, -1, 1, Shape.EMBLEM, "Chest Sight", Material.TRIAL_KEY, Unit.BLOCKS,
            new double[] {12, 24, 48}, null, Where.DUNGEON,
            "Reliquaries within {v} glow. Rank 3: the compass shows which rooms still hide a secret.",
            "Reliquiare im Umkreis von {v} leuchten. Rang 3: der Kompass zeigt, welche Räume noch ein Geheimnis bergen."),
    DUNGEON_DAMAGE(Category.DUNGEON, 0, 2, Shape.CIRCLE, "Damage", Material.DIAMOND_SWORD, Unit.PLUS,
            new double[] {2, 4, 6}, ItemCapability.DAMAGE, Where.DUNGEON,
            "{v} Damage in dungeons.", "{v} Damage in Dungeons."),
    DUNGEON_CRIT_CHANCE(Category.DUNGEON, 0, 3, Shape.CIRCLE, "Crit Chance", Material.SPECTRAL_ARROW,
            Unit.PLUS_PERCENT, new double[] {2, 4, 6}, ItemCapability.CRIT_CHANCE, Where.DUNGEON,
            "{v} Crit Chance in dungeons.", "{v} Crit Chance in Dungeons."),
    DUNGEON_BOSS_SLAYER(Category.DUNGEON, 0, 4, Shape.CIRCLE, "Boss Slayer", Material.MACE, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.DUNGEON,
            "You deal {v} more damage to floor bosses.", "Du machst {v} mehr Schaden an Floor-Bossen."),
    DUNGEON_FINISHER(Category.DUNGEON, 0, 5, Shape.DIAMOND, "Finisher", Material.NETHERITE_AXE, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.DUNGEON,
            "You deal {v} more damage to foes under 20% health.",
            "Du machst {v} mehr Schaden an Gegnern unter 20 % Leben."),
    DUNGEON_HEALTH(Category.DUNGEON, 1, 2, Shape.CIRCLE, "Health", Material.GOLDEN_APPLE, Unit.PLUS,
            new double[] {10, 20, 30}, ItemCapability.HEALTH, Where.DUNGEON,
            "{v} Health in dungeons.", "{v} Health in Dungeons."),
    DUNGEON_DEFENSE(Category.DUNGEON, 1, 3, Shape.CIRCLE, "Defense", Material.IRON_CHESTPLATE, Unit.PLUS,
            new double[] {3, 6, 9}, ItemCapability.DEFENSE, Where.DUNGEON,
            "{v} Defense in dungeons.", "{v} Defense in Dungeons."),
    DUNGEON_REGEN(Category.DUNGEON, 1, 4, Shape.CIRCLE, "Dungeon Regen", Material.GLISTERING_MELON_SLICE, Unit.PERCENT,
            new double[] {25, 50, 75}, null, Where.DUNGEON,
            "You regain health {v} faster in dungeons.", "Du regenerierst Leben in Dungeons {v} schneller."),
    DUNGEON_THORNS(Category.DUNGEON, 1, 5, Shape.DIAMOND, "Thorns", Material.PRISMARINE_SHARD, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.DUNGEON,
            "{v} of the melee damage you take hits the attacker.",
            "{v} des Nahkampfschadens, den du nimmst, trifft den Angreifer."),
    // Dungeon monsters drop nothing (the chests are the loot), so Extra Loot and Rare Finds work on the chests.
    DUNGEON_EXTRA_LOOT(Category.DUNGEON, 2, 2, Shape.CIRCLE, "Extra Loot", Material.EMERALD, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.DUNGEON,
            "{v} chance for one more item from a dungeon chest.",
            "{v} Chance auf ein weiteres Item aus einer Dungeon-Truhe."),
    DUNGEON_RARE_FINDS(Category.DUNGEON, 2, 3, Shape.CIRCLE, "Rare Finds", Material.OMINOUS_TRIAL_KEY, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.DUNGEON,
            "Relics and boss items turn up {v} more often in dungeon chests.",
            "Relikte und Boss-Items tauchen in Dungeon-Truhen {v} öfter auf."),
    // Gear levels are gone; the node (its id stays) now raises the Tallies a run pays (SkillService.dungeonTallyFactor).
    DUNGEON_GEAR_XP(Category.DUNGEON, 2, 4, Shape.CIRCLE, "More Tallies", Material.NETHERITE_SCRAP, Unit.PERCENT,
            new double[] {20, 40, 60}, null, Where.DUNGEON,
            "Runs pay {v} more Tallies.", "Läufe zahlen {v} mehr Tallies."),
    DUNGEON_DOUBLE_CHEST(Category.DUNGEON, 2, 5, Shape.DIAMOND, "Double Chest", Material.CHEST_MINECART, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.DUNGEON,
            "{v} chance that a dungeon chest gives its loot twice.",
            "{v} Chance, dass eine Dungeon-Truhe ihre Beute doppelt gibt."),
    DUNGEON_XP(Category.DUNGEON, 3, 2, Shape.CIRCLE, "Dungeon XP", Material.EXPERIENCE_BOTTLE, Unit.PERCENT,
            new double[] {5, 10, 15}, null, Where.ANYWHERE,
            "{v} more Dungeon XP.", "{v} mehr Dungeon-XP."),
    DUNGEON_RECHARGE(Category.DUNGEON, 3, 3, Shape.CIRCLE, "Faster Recharge", Material.ECHO_SHARD, Unit.PERCENT,
            new double[] {10, 20, 30}, null, Where.DUNGEON,
            "Weapon abilities and your calling's ability recharge {v} faster in a run.",
            "Waffen-Fähigkeiten und die Fähigkeit deiner Berufung laden im Lauf {v} schneller auf."),
    DUNGEON_LIFESTEAL(Category.DUNGEON, 3, 4, Shape.CIRCLE, "Lifesteal", Material.GHAST_TEAR, Unit.PERCENT,
            new double[] {2, 4, 6}, null, Where.DUNGEON,
            "You heal {v} of the damage you deal in dungeons.", "Du heilst dich in Dungeons um {v} des Schadens, den du machst."),
    DUNGEON_BOSS_LOOT(Category.DUNGEON, 3, 5, Shape.DIAMOND, "Boss Loot", Material.OMINOUS_BOTTLE, Unit.NUMBER,
            new double[] {1, 2, 3}, null, Where.DUNGEON,
            "Floor bosses drop {v} extra item for you.", "Floor-Bosse droppen {v} Extra-Item für dich.");

    /** How a node is drawn: the skill's own medallion, a value (circle) or an ability (diamond). */
    public enum Shape { EMBLEM, CIRCLE, DIAMOND }

    /** How a node's value reads in its sentence. */
    public enum Unit { PERCENT, PLUS_PERCENT, PLUS, SECONDS, MINUTES, BLOCKS, NUMBER }

    /**
     * Where a node counts. Stats of the gathering skills count with the skill's tool in the hand ({@link #TOOL}, Robb's
     * rule in the plan: "mit dem passenden Werkzeug in der Hand"); the rest count in their own loop.
     */
    public enum Where {
        /** Everywhere (Combat, the XP and pay nodes). */
        ANYWHERE,
        /** With the skill's tool in the main hand. */
        TOOL,
        /** With the tool, in a cave or at night ({@link de.aetherion.items.util.WorldLight#isDark}). */
        DARK,
        /** With the tool, in the Lullveins. */
        LULLVEINS,
        /** With the tool, on the Farming Isle. */
        FARM_ISLE,
        /** With the tool, on the Fishing Isle. */
        FISH_ISLE,
        /** Inside a dungeon. */
        DUNGEON,
        /** Foraging's Air lane: everywhere except the places that block it ({@link AirLane#blocked}). */
        AIR
    }

    public static final int RANKS = 3;

    private static final Map<Category, List<TreeNode>> BY_SKILL = new EnumMap<>(Category.class);
    private static final Map<String, TreeNode> BY_ID = new java.util.HashMap<>();

    static {
        for (TreeNode node : values()) {
            BY_SKILL.computeIfAbsent(node.skill, key -> new ArrayList<>()).add(node);
            BY_ID.put(node.id, node);
        }
        BY_SKILL.replaceAll((skill, nodes) -> Collections.unmodifiableList(nodes));
    }

    private final Category skill;
    private final int lane;
    private final int tier;
    private final Shape shape;
    private final String title;
    private final Material icon;
    private final Unit unit;
    private final double[] values;
    private final ItemCapability stat;
    private final Where where;
    private final String en;
    private final String de;
    private final String id;

    TreeNode(Category skill, int lane, int tier, Shape shape, String title, Material icon, Unit unit, double[] values,
             ItemCapability stat, Where where, String en, String de) {
        this.skill = skill;
        this.lane = lane;
        this.tier = tier;
        this.shape = shape;
        this.title = title;
        this.icon = icon;
        this.unit = unit;
        this.values = values;
        this.stat = stat;
        this.where = where;
        this.en = en;
        this.de = de;
        this.id = name().toLowerCase(Locale.ROOT);
    }

    /** Stored id ({@code mining_faster}); never rename. */
    public String id() {
        return id;
    }

    public Category skill() {
        return skill;
    }

    /** -1 for the emblem, else 0..3 (top to bottom). */
    public int lane() {
        return lane;
    }

    /** 1 for the emblem, 2..5 for the tiers II..V. */
    public int tier() {
        return tier;
    }

    public boolean emblem() {
        return shape == Shape.EMBLEM;
    }

    public Shape shape() {
        return shape;
    }

    /** English name, the same in every language (like a stat name). */
    public String title() {
        return title;
    }

    public Material icon() {
        return icon;
    }

    /** The stat this node adds, or {@code null} when it is not a plain stat. */
    public ItemCapability stat() {
        return stat;
    }

    public Where where() {
        return where;
    }

    /** True for the ends of the four lanes (tier V). */
    public boolean laneEnd() {
        return tier == 5;
    }

    /** True for an ability (diamond) rather than a value. */
    public boolean ability() {
        return shape == Shape.DIAMOND;
    }

    /** The node's whole effect at {@code rank} (0 = not learned). */
    public double value(int rank) {
        if (rank <= 0) {
            return 0.0d;
        }
        return values[Math.min(RANKS, rank) - 1];
    }

    /** The node to the left in its lane (the emblem for tier II); {@code null} for the emblem. */
    public TreeNode parent() {
        if (emblem()) {
            return null;
        }
        if (tier == 2) {
            return emblemOf(skill);
        }
        for (TreeNode node : of(skill)) {
            if (node.lane == lane && node.tier == tier - 1) {
                return node;
            }
        }
        return null;
    }

    /** The node's sentence at {@code rank} (1..3), English or German. */
    public String sentence(int rank, boolean german) {
        String text = german ? de : en;
        int shown = Math.max(1, Math.min(RANKS, rank));
        if (this == FISHING_SHOAL_SIGHT && shown == 1) {
            return german ? "Ein Pfeil zeigt zum nächsten Schwarm." : "An arrow points to the nearest shoal.";
        }
        String formatted = format(value(shown), german);
        text = text.replace("{v}", formatted);
        // the few sentences whose noun follows a count
        if (value(shown) > 1.0d) {
            text = plural(text, german);
        }
        return text;
    }

    /** The value at {@code rank} as the sentence shows it ("20%", "+8", "6 s", "12 blocks"). */
    public String format(double value, boolean german) {
        String number = number(value);
        return switch (unit) {
            case PERCENT -> number + "%";
            case PLUS_PERCENT -> "+" + number + "%";
            case PLUS -> "+" + number;
            case SECONDS -> number + " s";
            case MINUTES -> number + " min";
            case BLOCKS -> number + (german ? " Blöcken" : " blocks");
            case NUMBER -> number;
        };
    }

    private String plural(String text, boolean german) {
        return switch (this) {
            case MINING_VEIN -> german ? text.replace("angrenzendes Erz", "angrenzende Erze")
                    : text.replace("touching ore", "touching ores");
            case FISHING_STREAK_SAVER -> german ? text.replace("Fehlschlag", "Fehlschläge")
                    : text.replace("miss.", "misses.");
            case FORAGING_MORE_WOOD -> german ? text.replace("Stamm", "Stämme") : text.replace("log", "logs");
            case DUNGEON_BOSS_LOOT -> german ? text.replace("Extra-Item", "Extra-Items")
                    : text.replace("extra item", "extra items");
            default -> text;
        };
    }

    static String number(double value) {
        if (Math.abs(value - Math.rint(value)) < 1.0e-9) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** The 17 nodes of a skill's tree, emblem first, then lane by lane, tier by tier. */
    public static List<TreeNode> of(Category skill) {
        return BY_SKILL.getOrDefault(skill, List.of());
    }

    /** The emblem of a skill's tree. */
    public static TreeNode emblemOf(Category skill) {
        for (TreeNode node : of(skill)) {
            if (node.emblem()) {
                return node;
            }
        }
        return null;
    }

    /** A node by its stored id ({@code null} when unknown). */
    public static TreeNode byId(String id) {
        return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    /** A lane's node at {@code tier} (2..5). */
    public static TreeNode at(Category skill, int lane, int tier) {
        for (TreeNode node : of(skill)) {
            if (node.lane == lane && node.tier == tier) {
                return node;
            }
        }
        return null;
    }
}
