package de.aetherion.items.item;

import de.aetherion.items.model.BoosterStats;
import de.aetherion.items.model.BoosterType;
import de.aetherion.items.model.ItemProfile;
import de.aetherion.items.model.ItemStats;
import de.aetherion.items.model.Rarity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The item side of the combat curve (docs/COMBAT_CURVE.md): the ladder climbs, a full set of boosters never passes
 * the next tier, an upgrade never multiplies boosters, and every boss piece sits one tier above its boss.
 * Prints the tier table it checks.
 */
class CombatCurveTest {

    private static final String[] PIECES = {"combat_helmet", "combat_chestplate", "combat_leggings", "combat_boots"};

    /** Combat I..V as the ladder gives them: id of tier t (1..5). */
    private static String id(String base, int tier) {
        return tier <= 1 ? base : base + "_" + tier;
    }

    private static ItemStats set(int tier) {
        ItemStats sum = new ItemStats();
        for (String piece : PIECES) {
            add(sum, CombatCurve.exactBase(id(piece, tier)));
        }
        return sum;
    }

    private static ItemStats boosted(ItemStats base, BoosterType type, int count) {
        ItemStats s = copy(base);
        switch (type) {
            case DIAMOND -> s.setDiamondBoosters(count);
            case LAPIS -> s.setLapisBoosters(count);
            case COAL -> s.setCoalBoosters(count);
            default -> throw new IllegalArgumentException(type.name());
        }
        CombatCurve.applyTo(s, base);
        return s;
    }

    /** A set with a full load per piece, toughest mix (13 Lapis + 1 Diamond). */
    private static ItemStats toughestSet(int tier) {
        ItemStats sum = new ItemStats();
        for (String piece : PIECES) {
            ItemStats base = CombatCurve.exactBase(id(piece, tier));
            ItemStats s = copy(base);
            s.setLapisBoosters(13);
            s.setDiamondBoosters(1);
            CombatCurve.applyTo(s, base);
            add(sum, s);
        }
        return sum;
    }

    static double toughness(ItemStats set) {
        return (20.0 + set.getHealth()) * (100.0 + set.getDefense()) / 100.0;
    }

    private static double damage(int tier, double factor) {
        return (set(tier).getDamage() + CombatCurve.exactBase(id("combat_sword", tier)).getDamage()) * factor;
    }

    @Test
    void aFullPieceIsHalfAgainNeverMore() {
        double full = CombatCurve.coreFactor(counts(BoosterType.DIAMOND, 14));
        assertEquals(1.504, full, 1e-9);
        assertEquals(1.648, CombatCurve.coreFactor(counts(BoosterType.DIAMOND, 18)), 1e-9, "with four Bonegrafts");
        assertTrue(CombatCurve.coreFactor(counts(BoosterType.COAL, 14)) < CombatCurve.coreFactor(counts(BoosterType.DIAMOND, 7)),
                "a full piece of Coal is less than half a piece of Diamond");
    }

    @Test
    void theLadderClimbsAndBoostersNeverPassTheNextTier() {
        System.out.println("tier | set def | set hp | toughness | toughest full | dmg (set+sword) | full diamond");
        for (int t = 1; t <= 5; t++) {
            ItemStats set = set(t);
            System.out.printf(java.util.Locale.ROOT, "C-%d | %.0f | %.0f | %.0f | %.0f | %.0f | %.0f%n", t,
                    set.getDefense(), set.getHealth(), toughness(set), toughness(toughestSet(t)), damage(t, 1.0),
                    damage(t, 1.504));
        }
        for (int t = 1; t < 5; t++) {
            assertTrue(toughness(set(t + 1)) > toughness(set(t)) * 1.5, "toughness step " + t);
            assertTrue(toughness(toughestSet(t)) < toughness(set(t + 1)),
                    "Combat " + t + " with every socket full stays below Combat " + (t + 1) + " bare");
            assertTrue(damage(t, 1.504) < damage(t + 1, 1.0),
                    "Combat " + t + " full of Diamond hits less than Combat " + (t + 1) + " bare");
        }
    }

    @Test
    void anUpgradeCarriesTheBoostersNotTheirOldGrowth() {
        // Combat I helmet, 14 Diamond, upgraded to Combat V: the boosters count on the Combat V base, once
        ItemStats helm1 = CombatCurve.exactBase("combat_helmet");
        ItemStats boostedOne = boosted(helm1, BoosterType.DIAMOND, 14);
        ItemStats helm5 = CombatCurve.exactBase("combat_helmet_5");
        ItemStats merged = ItemStats.upgradeFrom(boostedOne, helm1, helm5);
        CombatCurve.applyTo(merged, helm5);
        assertEquals(helm5.getDefense() * 1.504, merged.getDefense(), 0.01);
        assertEquals(helm5.getDamage() * 1.504, merged.getDamage(), 0.01);
        assertEquals(14, merged.getDiamondBoosters());
        // what the old rule did: the Combat I flats times the base step (Common Diamond 2.8 each)
        double old = helm5.getDamage() * (helm1.getDamage() + 14 * 2.8) / helm1.getDamage();
        System.out.printf(java.util.Locale.ROOT, "upgrade I->V with 14 Diamond: damage %.1f (old rule %.1f)%n",
                merged.getDamage(), old);
        assertTrue(old > merged.getDamage() * 20);
    }

    @Test
    void socketingAndTakingOutAreExact() {
        ItemStats base = CombatCurve.exactBase("combat_chestplate_3");
        ItemStats s = copy(base);
        s.setDiamondBoosters(5);
        s.setLapisBoosters(4);
        s.setOakBoosters(3);
        s.setBirchBoosters(2);
        CombatCurve.applyTo(s, base);
        ItemStats back = CombatCurve.baseFrom(s);
        assertEquals(base.getDamage(), back.getDamage(), 0.01);
        assertEquals(base.getDefense(), back.getDefense(), 0.01);
        assertEquals(base.getHealth(), back.getHealth(), 0.01);
        assertEquals(base.getCritDamage(), back.getCritDamage(), 0.02);
        assertEquals(base.getCritChance(), back.getCritChance(), 0.02);
    }

    @Test
    void oldItemsLoseTheirOldFlats() {
        // a Rare piece with 10 Diamond under the old table: +50 Damage and +50 Defense on 20 / 30
        ItemStats old = new ItemStats();
        old.setDiamondBoosters(10);
        old.setDamage(20 + 10 * BoosterStats.getCoreFlat(BoosterType.DIAMOND, Rarity.RARE));
        old.setDefense(30 + 10 * BoosterStats.getCoreFlat(BoosterType.DIAMOND, Rarity.RARE));
        old.setLapisBoosters(2);
        old.setHealth(40 + 2 * BoosterStats.getSpecialStat(BoosterType.LAPIS, Rarity.RARE));
        ItemStats base = CombatCurve.legacyBase(old, Rarity.RARE, ItemProfile.COMBAT_CHESTPLATE);
        assertEquals(20, base.getDamage(), 1e-9);
        assertEquals(30, base.getDefense(), 1e-9);
        assertEquals(40, base.getHealth(), 1e-9);
    }

    @Test
    void bossDropsSitOneTierAboveTheirBoss() {
        // rites are built for Combat I: their drops at Combat II, the Pathwarden's (Combat III) at Combat IV
        check("rite drops", 2, "bridged_axe", "dash_dagger", "deepsong_conch", "parity_gauntlets",
                "skuldugery_shortbow", "cascade_shortbow", "warped_blade", "hollow_longbow",
                "staff_of_technical_difficulties");
        check("Pathwarden drops", 4, "gravwell_cleaver", "judgment_staff");
        check("Exile weapons", 5, "helios_solstice", "worldbite", "seraphine_needle", "meteor_mace",
                "stormcaller_maul", "cataclysm_rod", "cyclone_rod", "vesper_bell");
    }

    private static void check(String what, int ladderTier, String... ids) {
        double sword = CombatCurve.exactBase(id("combat_sword", ladderTier)).getDamage();
        double sum = 0;
        for (String id : ids) {
            ItemStats base = BossGearBalance.base(id);
            assertNotNull(base, id);
            sum += base.getDamage() * infused(id);
        }
        double mean = sum / ids.length;
        System.out.printf(java.util.Locale.ROOT, "%s: mean damage %.1f, Combat %d sword %.0f (x%.2f)%n",
                what, mean, ladderTier, sword, mean / sword);
        assertTrue(mean >= sword * 0.9 && mean <= sword * 1.35, what + " mean " + mean + " vs sword " + sword);
    }

    @Test
    void theExileSetsSitOnCombatFive() {
        double five = toughness(set(5));
        double sun = 0;
        for (String set : new String[] {"hollow_sun", "helios", "worldhide", "seraphine"}) {
            ItemStats sum = new ItemStats();
            String[] pieces = exilePieces(set);
            for (int i = 0; i < pieces.length; i++) {
                ItemStats base = BossGearBalance.base(pieces[i]);
                assertNotNull(base, pieces[i]);
                ItemStats eff = copy(base);
                eff.setDefense(base.getDefense() * infused(pieces[i]));
                eff.setHealth(base.getHealth() * infused(pieces[i]));
                add(sum, eff);
                if (!set.equals("seraphine")) {
                    // what the tooltip shows is what it gives, and an endgame piece never shows less than Combat V
                    ItemStats crafted = CombatCurve.exactBase(id(PIECES[i], 5));
                    assertTrue(base.getDefense() >= crafted.getDefense() && base.getHealth() >= crafted.getHealth()
                            && base.getDamage() >= crafted.getDamage(), pieces[i] + " shows less than Combat V");
                }
            }
            double ratio = toughness(sum) / five;
            System.out.printf(java.util.Locale.ROOT, "%s set: def %.0f hp %.0f toughness %.0f = x%.2f Combat V%n",
                    set, sum.getDefense(), sum.getHealth(), toughness(sum), ratio);
            if (set.equals("seraphine")) {
                assertTrue(ratio >= 0.55 && ratio <= 0.8, set + " x" + ratio); // the light set (speed, crit)
            } else {
                assertTrue(ratio >= 1.03 && ratio <= 1.2, set + " x" + ratio);
            }
            if (set.equals("hollow_sun")) {
                sun = ratio;
            }
        }
        assertTrue(sun >= 1.12, "the Hollow Sun's set is the toughest, a little over Combat V");
    }

    @Test
    void bossPiecesShowWhatTheyGive() {
        // their numbers hold the rarity they drop with; only an infusion over that adds on top
        for (String id : new String[] {"hollow_sun_chestplate", "helios_solstice", "worldbite", "seraphine_bodice",
                "warped_blade", "bridged_axe", "gravwell_cleaver", "squids_boot", "hollow_longbow"}) {
            Rarity born = BossGearBalance.bornRarity(id);
            assertNotNull(born, id);
            assertTrue(DungeonCore.canInfuse(id), id);
            assertEquals(1.0, DungeonCore.statMultiplier(id, born), 1e-9, id);
        }
        assertEquals(1.16 / 1.10, DungeonCore.statMultiplier("bridged_axe", Rarity.MYTHIC), 1e-9);
        assertEquals(1.0, DungeonCore.statMultiplier("hollow_sun_helmet", Rarity.AETHERED), 1e-9);
        // pieces without a born rarity in the table keep the whole share (dungeon gear, the pickaxe core)
        assertEquals(1.10, DungeonCore.statMultiplier("aetherblade", Rarity.LEGENDARY), 1e-9);
        assertEquals(1.10, DungeonCore.statMultiplier("pickaxe_core_of_the_burrower", Rarity.LEGENDARY), 1e-9);
    }

    @Test
    void ironhideIsATankOfTierFour() {
        ItemStats sum = new ItemStats();
        for (String piece : new String[] {"ironhide_helmet", "ironhide_chestplate", "ironhide_leggings", "ironhide_boots"}) {
            add(sum, BossGearBalance.base(piece));
        }
        sum.setDefense(sum.getDefense() + 20); // the set's own bonus (GearSetBonuses)
        double ratio = toughness(sum) / toughness(set(3));
        System.out.printf(java.util.Locale.ROOT, "Ironhide: toughness %.0f = x%.2f Combat III%n", toughness(sum), ratio);
        assertTrue(ratio > 1.1 && toughness(sum) < toughness(set(4)), "x" + ratio);
    }

    private static String[] exilePieces(String set) {
        return switch (set) {
            case "hollow_sun" -> new String[] {"hollow_sun_helmet", "hollow_sun_chestplate", "hollow_sun_leggings", "hollow_sun_boots"};
            case "helios" -> new String[] {"helios_crown", "helios_heartplate", "helios_orbit_greaves", "helios_dawn_treads"};
            case "worldhide" -> new String[] {"worldhide_helmet", "worldhide_chestplate", "worldhide_leggings", "worldhide_boots"};
            default -> new String[] {"seraphine_veil", "seraphine_bodice", "seraphine_bell_skirt", "seraphine_pointe_slippers"};
        };
    }

    /** What an infusable boss piece gives over its numbers as it drops: nothing (they hold their rarity's share). */
    private static double infused(String id) {
        return DungeonCore.canInfuse(id) ? DungeonCore.statMultiplier(id, BossGearBalance.bornRarity(id)) : 1.0;
    }

    private static ItemStats counts(BoosterType type, int n) {
        ItemStats s = new ItemStats();
        switch (type) {
            case DIAMOND -> s.setDiamondBoosters(n);
            case COAL -> s.setCoalBoosters(n);
            default -> throw new IllegalArgumentException(type.name());
        }
        return s;
    }

    private static ItemStats copy(ItemStats from) {
        ItemStats s = new ItemStats();
        add(s, from);
        return s;
    }

    private static void add(ItemStats sum, ItemStats s) {
        if (s == null) {
            return;
        }
        sum.setDamage(sum.getDamage() + s.getDamage());
        sum.setDefense(sum.getDefense() + s.getDefense());
        sum.setHealth(sum.getHealth() + s.getHealth());
        sum.setCritChance(sum.getCritChance() + s.getCritChance());
        sum.setCritDamage(sum.getCritDamage() + s.getCritDamage());
        sum.setAttackSpread(sum.getAttackSpread() + s.getAttackSpread());
        sum.setSpeed(sum.getSpeed() + s.getSpeed());
    }
}
