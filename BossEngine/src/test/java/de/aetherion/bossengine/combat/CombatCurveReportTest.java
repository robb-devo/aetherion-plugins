package de.aetherion.bossengine.combat;

import de.aetherion.items.item.BossGearBalance;
import de.aetherion.items.item.CombatCurve;
import de.aetherion.items.item.DungeonCore;
import de.aetherion.items.model.ItemStats;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The combat curve calculator (docs/COMBAT_CURVE.md). From the real tables (Items: ladder, boss gear, booster shares;
 * BossEngine: reference health, BossCurve health and strengths) it prints for every boss on the curve how many plain
 * blows kill a player one tier under, in and over the boss's tier (no, half and full boosters), and how long the
 * fight takes; then it holds the curve's rules. The table also goes to {@code target/combat-curve-report.md}.
 *
 * <p>The player side has a few assumptions (the CALCULATOR block): how often a player lands a full swing, how much of
 * a fight he can hit, and the extras a player of each tier usually has besides gear (account level, combat level,
 * skill tree, a charm, a pet). The final balance run and the fight log ({@code plugins/BossEngine/fight-log.csv},
 * {@code docs/tools/fight_log_report.py}) set them from real fights.
 */
class CombatCurveReportTest {

    /* ----------------------------------------------------------------- CALCULATOR (assumptions) */

    /** Full swings a second with a sword (combat-system.yml attack-speed.sword). */
    static final double SWINGS = 1.6;
    /** Share of a boss fight a player spends hitting (moving, dodging, phases where he cannot be hit). */
    static final double UPTIME = 0.55;
    /** Finisher every third hit x1.35, half of it on bosses (melee.finisher-mult, boss-bonus-scale). */
    static final double COMBO = 1.06;
    /** BossInstance.applyRaidScale: +35 % health for each extra player. */
    static final double RAID_HEALTH = 0.35;

    /** What a player of a tier usually has besides gear (index = tier 1..6). */
    record Extras(double damage, double health, double defense, double critChance, double critDamage, double bossBonus) {
        Extras half() {
            return new Extras(damage / 2, health / 2, defense / 2, critChance / 2, critDamage / 2, bossBonus / 2);
        }
    }

    static final Extras[] EXTRAS = {
            null,
            new Extras(0, 0, 0, 0, 0, 0),                // T1 Morningbell
            new Extras(6, 8, 0, 0, 0, 0),                // T2 rites: Combat ~10, a few tree points
            new Extras(10, 15, 5, 0, 10, 0.05),          // T3 after the rites
            new Extras(35, 30, 10, 2, 22, 0.05),         // T4 Pathwarden: Combat ~30, charm I, a pet
            new Extras(61, 75, 10, 8, 42, 0.10),         // T5 Exile: level 75, Combat ~45, charm II, pet L50
            new Extras(90, 109, 15, 13, 66, 0.15),       // T6 endgame: charm III, pet L80, tree full
    };

    /** Target fight length for a player of the boss's tier, half the boosters, half the extras, alone (seconds). */
    static final Map<String, Double> TARGET_SECONDS = Map.of(
            "bridge_troll", 105.0, "pathwarden", 225.0, "hollow_sun", 320.0, "hanging_saint", 320.0,
            // the Deep's floor bosses (2026-12-18, Robb's ladder): about 6 / 7 / 8 minutes alone
            "dungeon_sentinel", 360.0, "dungeon_frostbound", 420.0, "dungeon_sovereign", 480.0);

    /* ----------------------------------------------------------------- gear */

    record Player(String name, double health, double defense, double damage, double critChance, double critDamage,
                  double bossBonus) {
        double maxHealth() {
            return 20.0 + health;
        }

        Player with(Extras e) {
            return new Player(name, health + e.health(), defense + e.defense(), damage + e.damage(),
                    critChance + e.critChance(), critDamage + e.critDamage(), bossBonus + e.bossBonus());
        }
    }

    private static final String[] ARMOUR = {"combat_helmet", "combat_chestplate", "combat_leggings", "combat_boots"};

    private static String id(String base, int ladder) {
        return ladder <= 1 ? base : base + "_" + ladder;
    }

    /**
     * The gear of tier {@code t} (1 Simple, 2..6 Combat I..V) with {@code n} boosters a piece: on armour the
     * toughest mix (all Lapis but one Diamond), on the sword Diamond.
     */
    static Player tier(int t, int n) {
        ItemStats sum = new ItemStats();
        if (t <= 1) {
            // the Simple set and sword as their factories make them (no ladder table): 7 Defense, no Health
            for (double def : new double[] {1, 3, 2, 1}) {
                ItemStats piece = new ItemStats();
                piece.setDefense(def);
                add(sum, boost(piece, n, 0));
            }
            ItemStats sword = new ItemStats();
            sword.setDamage(10);
            sword.setCritChance(4);
            sword.setCritDamage(38);
            add(sum, boost(sword, 0, n));
        } else {
            for (String piece : ARMOUR) {
                add(sum, boost(CombatCurve.exactBase(id(piece, t - 1)), n == 0 ? 0 : n - 1, n == 0 ? 0 : 1, true));
            }
            add(sum, boost(CombatCurve.exactBase(id("combat_sword", t - 1)), 0, n));
        }
        String name = (t <= 1 ? "Simple" : "Combat " + roman(t - 1)) + (n == 0 ? "" : " +" + n);
        return new Player(name, sum.getHealth(), sum.getDefense(), sum.getDamage(), sum.getCritChance(),
                sum.getCritDamage(), 0);
    }

    /** The Hollow Sun's set (its numbers hold its Mythic share, DungeonCore.statMultiplier) and a Combat V sword. */
    static Player sunSet(int n) {
        ItemStats sum = new ItemStats();
        for (String piece : new String[] {"hollow_sun_helmet", "hollow_sun_chestplate", "hollow_sun_leggings",
                "hollow_sun_boots"}) {
            double worn = DungeonCore.statMultiplier(piece, BossGearBalance.bornRarity(piece));
            ItemStats s = boost(BossGearBalance.base(piece), n == 0 ? 0 : n - 1, n == 0 ? 0 : 1, true);
            s.setHealth(s.getHealth() * worn);
            s.setDefense(s.getDefense() * worn);
            s.setDamage(s.getDamage() * worn);
            s.setCritChance(s.getCritChance() * worn);
            s.setCritDamage(s.getCritDamage() * worn);
            add(sum, s);
        }
        add(sum, boost(CombatCurve.exactBase("combat_sword_5"), 0, n));
        return new Player("Hollow Sun set" + (n == 0 ? "" : " +" + n), sum.getHealth(), sum.getDefense(),
                sum.getDamage(), sum.getCritChance(), sum.getCritDamage(), 0);
    }

    private static ItemStats boost(ItemStats base, int lapis, int diamond) {
        return boost(base, lapis, diamond, false);
    }

    private static ItemStats boost(ItemStats base, int lapisOrNone, int diamond, boolean armour) {
        ItemStats s = new ItemStats();
        add(s, base);
        if (armour) {
            s.setLapisBoosters(lapisOrNone);
        }
        s.setDiamondBoosters(armour ? diamond : diamond + lapisOrNone);
        CombatCurve.applyTo(s, base);
        return s;
    }

    /* ----------------------------------------------------------------- fight */

    static int blows(String boss, Player p, double fury) {
        BossCurve.Entry e = BossCurve.entries().get(boss);
        double power = fury == 1.0 ? e.strength() : BossHits.fiercer(e.strength(), fury);
        double blow = BossHits.byGear(BossDamage.of(boss), power, p.defense(), p.maxHealth());
        return (int) Math.ceil(p.maxHealth() / blow - 1e-9);
    }

    /** Health in boss blows, not rounded: how much longer a player lives, before whole blows hide it. */
    static double lifeInBlows(String boss, Player p) {
        BossCurve.Entry e = BossCurve.entries().get(boss);
        return p.maxHealth() / BossHits.byGear(BossDamage.of(boss), e.strength(), p.defense(), p.maxHealth());
    }

    static double dps(Player p) {
        double cc = p.critChance() <= 50 ? p.critChance() : 50 + (p.critChance() - 50) / 2;
        double crit = 1.0 + Math.min(100.0, cc) / 100.0 * p.critDamage() / 100.0;
        return p.damage() * crit * (1.0 + p.bossBonus()) * COMBO * SWINGS * UPTIME;
    }

    static double seconds(String boss, Player p, int players) {
        double health = BossCurve.entries().get(boss).health() * (1.0 + RAID_HEALTH * (players - 1));
        return health / (dps(p) * players);
    }

    static Player bandBuild(int t) {
        return tier(t, 7).with(EXTRAS[t].half());
    }

    @Test
    void printTheCurveAndHoldItsRules() throws Exception {
        StringBuilder md = new StringBuilder();
        md.append("# Combat curve report (generated by CombatCurveReportTest)\n\n");
        md.append("Plain blows that kill (no / half / full boosters: 0 / 7 / 14 a piece). Fight = solo, duo; band build = ")
                .append("tier gear, 7 boosters a piece, half the tier's usual extras.\n\n");
        md.append("| boss | tier | ref | strength | health | tier under | own tier | tier over | band build solo | duo | gear only | a tier further, solo |\n");
        md.append("|---|---|---|---|---|---|---|---|---|---|---|---|\n");
        for (BossCurve.Entry e : BossCurve.entries().values()) {
            int t = e.tier();
            String under = blowsRow(e.id(), t - 1);
            String own = blowsRow(e.id(), t);
            String over = blowsRow(e.id(), Math.min(6, t + 1));
            Player band = bandBuild(t);
            md.append(String.format(Locale.ROOT, "| %s | T%d | %.0f | %.0f | %.0f | %s | %s | %s | %s | %s | %s | %s |%n",
                    e.id(), t, BossDamage.of(e.id()), e.strength(), e.health(), under, own, over,
                    time(seconds(e.id(), band, 1)), time(seconds(e.id(), band, 2)),
                    time(seconds(e.id(), tier(t, 0), 1)), time(seconds(e.id(), bandBuild(Math.min(6, t + 1)), 1))));
        }
        md.append("\nThe Hollow Sun against his own set (with a Combat V sword): plain ")
                .append(blows("hollow_sun", sunSet(0), 1.0)).append(", in the Collapse (Fury x1.4) ")
                .append(blows("hollow_sun", sunSet(0), 1.4)).append("; full boosters ")
                .append(blows("hollow_sun", sunSet(14), 1.0)).append(" / ")
                .append(blows("hollow_sun", sunSet(14), 1.4)).append(".\n\n");
        md.append("| gear | max HP | defense | toughness | damage | crit | DPS on a boss |\n|---|---|---|---|---|---|---|\n");
        for (int t = 1; t <= 6; t++) {
            for (int n : new int[] {0, 7, 14}) {
                Player p = tier(t, n);
                md.append(String.format(Locale.ROOT, "| %s | %.0f | %.0f | %.0f | %.0f | %.0f%% / %.0f%% | %.0f |%n",
                        p.name(), p.maxHealth(), p.defense(), p.maxHealth() * (100 + p.defense()) / 100, p.damage(),
                        p.critChance(), p.critDamage(), dps(p)));
            }
        }
        for (int n : new int[] {0, 14}) {
            Player p = sunSet(n);
            md.append(String.format(Locale.ROOT, "| %s | %.0f | %.0f | %.0f | %.0f | %.0f%% / %.0f%% | %.0f |%n",
                    p.name(), p.maxHealth(), p.defense(), p.maxHealth() * (100 + p.defense()) / 100, p.damage(),
                    p.critChance(), p.critDamage(), dps(p)));
        }
        md.append("\nThe pieces (before boosters, as the tooltip shows them: Defense / Health / Damage; weapon Damage). ")
                .append("Boss pieces hold the share of the rarity they drop with; an infusion adds only what it raises.\n\n");
        md.append("| set | helmet | chestplate | leggings | boots | weapon |\n|---|---|---|---|---|---|\n");
        for (int ladder = 1; ladder <= 5; ladder++) {
            md.append(pieceRow("Combat " + roman(ladder), CombatCurve::exactBase, id("combat_helmet", ladder),
                    id("combat_chestplate", ladder), id("combat_leggings", ladder), id("combat_boots", ladder),
                    id("combat_sword", ladder)));
        }
        md.append(pieceRow("Ironhide (T4 tank)", BossGearBalance::base, "ironhide_helmet", "ironhide_chestplate",
                "ironhide_leggings", "ironhide_boots", null));
        md.append(pieceRow("Hollow Sun", BossGearBalance::base, "hollow_sun_helmet", "hollow_sun_chestplate",
                "hollow_sun_leggings", "hollow_sun_boots", "meteor_mace"));
        md.append(pieceRow("Helios", BossGearBalance::base, "helios_crown", "helios_heartplate",
                "helios_orbit_greaves", "helios_dawn_treads", "helios_solstice"));
        md.append(pieceRow("Worldhide", BossGearBalance::base, "worldhide_helmet", "worldhide_chestplate",
                "worldhide_leggings", "worldhide_boots", "worldbite"));
        md.append(pieceRow("Seraphine", BossGearBalance::base, "seraphine_veil", "seraphine_bodice",
                "seraphine_bell_skirt", "seraphine_pointe_slippers", "seraphine_needle"));
        md.append("\nBoss weapons (base Damage): rites (T3) ");
        for (String w : new String[] {"warped_blade", "bridged_axe", "skuldugery_shortbow", "dash_dagger",
                "deepsong_conch", "parity_gauntlets", "cascade_shortbow", "hollow_longbow",
                "staff_of_technical_difficulties"}) {
            md.append(w).append(' ').append(fmt(BossGearBalance.base(w).getDamage())).append(", ");
        }
        md.append("Pathwarden (T5) gravwell_cleaver ").append(fmt(BossGearBalance.base("gravwell_cleaver").getDamage()))
                .append(", judgment_staff ").append(fmt(BossGearBalance.base("judgment_staff").getDamage()))
                .append("; Exile (T6) ");
        for (String w : new String[] {"meteor_mace", "stormcaller_maul", "vesper_bell", "seraphine_needle",
                "helios_solstice", "cataclysm_rod", "cyclone_rod", "worldbite"}) {
            md.append(w).append(' ').append(fmt(BossGearBalance.base(w).getDamage())).append(", ");
        }
        md.setLength(md.length() - 2);
        md.append("; Combat II sword ").append(fmt(CombatCurve.exactBase("combat_sword_2").getDamage()))
                .append(", Combat IV ").append(fmt(CombatCurve.exactBase("combat_sword_4").getDamage()))
                .append(", Combat V ").append(fmt(CombatCurve.exactBase("combat_sword_5").getDamage())).append(".\n");
        System.out.println(md);
        Path out = Path.of("target", "combat-curve-report.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, md.toString());

        // the rules
        for (BossCurve.Entry e : BossCurve.entries().values()) {
            int t = e.tier();
            int own = blows(e.id(), tier(t, 0), 1.0);
            if (t == 2 && !e.id().startsWith("dungeon_")) {
                assertEquals(4, own, e.id() + ": the first bosses take 4 plain blows in Combat I");
            } else if (e.id().equals("helios_herald")) {
                assertTrue(own == 3 || own == 4, e.id() + " (the Exile's lighter first act) " + own);
            } else {
                assertEquals(3, own, e.id() + ": 3 plain blows in the gear of his tier");
            }
            assertEquals(1, blows(e.id(), new Player("none", 0, 0, 0, 0, 0, 0), 1.0), e.id() + ": no armour, one blow");
            assertTrue(blows(e.id(), tier(t - 1, 0), 1.0) <= (t == 2 ? 1 : 2), e.id() + ": a tier under is all but dead");
            // past Combat V the surface has no tier: what stands over the Sovereign is the Deep's own gear
            if (t < 6) {
                assertTrue(blows(e.id(), tier(t + 1, 0), 1.0) >= own + 2, e.id() + ": a tier over lives clearly longer");
            }
            // full boosters: a quarter to three quarters more life in the boss's own tier (whole blows can round it
            // away at the first tier, where the 20 hearts every player has weigh most), never more than 3 blows more
            double life = lifeInBlows(e.id(), tier(t, 14)) / lifeInBlows(e.id(), tier(t, 0));
            assertTrue(life >= 1.25 && life <= 1.75, e.id() + ": full boosters x" + life);
            int full = blows(e.id(), tier(t, 14), 1.0);
            assertTrue(full >= own && full <= own + 3, e.id() + ": full boosters " + full + " vs " + own);
        }
        int sun = blows("hollow_sun", sunSet(0), 1.0);
        assertTrue(sun >= 5 && sun <= 7, "his own set is good, not immortal: " + sun);
        assertTrue(blows("hollow_sun", sunSet(14), 1.0) <= 10, "fully boosted still under ten plain blows");
        for (Map.Entry<String, Double> target : TARGET_SECONDS.entrySet()) {
            double s = seconds(target.getKey(), bandBuild(BossCurve.entries().get(target.getKey()).tier()), 1);
            assertTrue(s >= target.getValue() * 0.7 && s <= target.getValue() * 1.3,
                    target.getKey() + ": " + Math.round(s) + " s, target " + target.getValue());
        }
    }

    private static String blowsRow(String boss, int t) {
        if (t < 1) {
            return "-";
        }
        return blows(boss, tier(t, 0), 1.0) + "/" + blows(boss, tier(t, 7), 1.0) + "/" + blows(boss, tier(t, 14), 1.0);
    }

    private static String pieceRow(String name, java.util.function.Function<String, ItemStats> table, String helmet,
                                   String chest, String legs, String boots, String weapon) {
        StringBuilder row = new StringBuilder("| ").append(name).append(" |");
        for (String piece : new String[] {helmet, chest, legs, boots}) {
            ItemStats s = table.apply(piece);
            row.append(' ').append(fmt(s.getDefense())).append(" / ").append(fmt(s.getHealth())).append(" / ")
                    .append(fmt(s.getDamage())).append(" |");
        }
        ItemStats w = weapon == null ? null : table.apply(weapon);
        if (w == null && weapon != null) {
            w = BossGearBalance.base(weapon);
        }
        row.append(' ').append(w == null ? "-" : fmt(w.getDamage())).append(" |\n");
        return row.toString();
    }

    private static String fmt(double value) {
        return Math.abs(value - Math.rint(value)) < 0.05 ? String.valueOf((long) Math.rint(value))
                : String.format(Locale.ROOT, "%.1f", value);
    }

    private static String time(double seconds) {
        return String.format(Locale.ROOT, "%d:%02d", (int) seconds / 60, (int) seconds % 60);
    }

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> "V";
        };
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
    }
}
