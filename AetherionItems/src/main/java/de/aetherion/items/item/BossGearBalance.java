package de.aetherion.items.item;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.model.ItemStats;
import de.aetherion.items.model.Rarity;

import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

/**
 * Every boss piece's numbers (base, before boosters), as the piece drops: the share of the rarity it drops with is IN
 * them ({@link #bornRarity}), so the tooltip shows what the piece gives; an infusion adds only what it raises the
 * rarity over that ({@link DungeonCore#statMultiplier}). Combat curve 2026-12-15 ({@link CombatCurve},
 * docs/COMBAT_CURVE.md): a boss drops gear ONE tier above the tier it is built for. Rite bosses (built for Combat I)
 * drop T3 = Combat II level, the Pathwarden (Combat III) T5 = Combat IV level, the Exile (Combat IV) T6 = Combat V
 * level and a little over (sets: toughness x1.06 to x1.15, every number at least Combat V's; Seraphine is the light
 * set). Ironhide (crafted from iron) is a T4 tank: Combat III toughness x1.28, no damage. The Aetherion set,
 * the Aetherblade and the void stick belong to the Exile finale (they left the dungeon tables with the Deep's own
 * ladder, {@code DungeonLadder}); the Ashen Katana is Floor 3's signature piece and keeps its numbers. Was "raid uniques sit at
 * T5 x ~1.15", for every boss alike, plus a hidden x1.05 to x1.16 for the rarity.
 *
 * <p>Changed combat numbers reach existing items through {@link CombatCurve#restamp} (raise {@link CombatCurve#REV});
 * {@link #REV} only for the other stats (speed, fortune, mining power, spread), because {@link #migrate} resets them.
 */
public final class BossGearBalance {

    public static final int REV = 2;

    /** Bridged Axe base life steal (core skillEffect multiplies on top). */
    public static final double BRIDGED_LIFESTEAL = 0.05d;

    private BossGearBalance() {
    }

    public static void stamp(ItemMeta meta) {
        if (meta != null) {
            meta.getPersistentDataContainer().set(ItemKeys.bossGearRev(), PersistentDataType.INTEGER, REV);
        }
    }

    public static boolean migrate(String itemId, ItemStats stats, ItemMeta meta) {
        if (itemId == null || stats == null || meta == null) {
            return false;
        }
        Integer revision = meta.getPersistentDataContainer().get(ItemKeys.bossGearRev(), PersistentDataType.INTEGER);
        if (revision != null && revision >= REV) {
            return false;
        }
        ItemStats fresh = base(itemId);
        if (fresh == null) {
            return false;
        }
        copyCombat(stats, fresh);
        // the boosters the piece carries stay on it (their share of the new base)
        CombatCurve.applyTo(stats, fresh);
        if ("bridged_axe".equalsIgnoreCase(itemId)) {
            meta.getPersistentDataContainer().set(
                    ItemKeys.lifesteal(),
                    PersistentDataType.DOUBLE,
                    BRIDGED_LIFESTEAL
            );
        }
        stamp(meta);
        return true;
    }

    public static ItemStats base(String itemId) {
        if (itemId == null) {
            return null;
        }
        return switch (itemId.toLowerCase()) {
            // Rite drops (Hollow Lurker, Bridge Troll, McNugget, Skuldugery): T3, Combat II level.
            case "warped_blade" -> weapon(15, 6, 4, 32);
            case "bridged_axe" -> weapon(25, 9, 7, 47);
            case "skuldugery_shortbow" -> weapon(23, 11, 7, 46);
            case "dash_dagger" -> weapon(23, 1, 11, 65);
            case "deepsong_conch" -> weapon(35, 0, 7, 72);
            case "parity_gauntlets" -> weapon(26, 4, 5, 46);
            case "cascade_shortbow" -> weapon(28, 4, 7, 55);
            case "squids_boot" -> {
                ItemStats stats = new ItemStats();
                stats.setDefense(9);
                stats.setHealth(17);
                stats.setSpeed(9);
                yield stats;
            }
            // Rite-tied through the Fence (no drop left; the Hollow Lurker's and McNugget's receipts): T3 too.
            case "hollow_longbow" -> weapon(33, 7, 9, 55);
            case "staff_of_technical_difficulties" -> weapon(31, 6, 8, 51);
            // Pathwarden drops: T5, Combat IV level.
            case "gravwell_cleaver" -> weapon(65, 8, 13, 86);
            case "judgment_staff" -> weapon(65, 0, 13, 98);
            // Exile uniques (T6, Combat V level and a little over; numbers as their factories had them).
            case "meteor_mace" -> weapon(125, 6, 10, 140);
            case "stormcaller_maul" -> weapon(112, 5, 8, 130);
            case "cataclysm_rod" -> weapon(95, 0, 12, 130);
            case "cyclone_rod" -> weapon(84, 6, 10, 100);
            case "vesper_bell" -> weapon(92, 0, 10, 125);
            // Floor 3's signature (Ashen Katana) and the Exile finale's pieces (docs/COMBAT_CURVE.md).
            case "ashen_katana" -> weapon(86, 14, 15, 105);
            case "aetherblade" -> weapon(100, 16, 16, 115);
            case "aetherion_void_stick" -> {
                ItemStats stats = new ItemStats();
                stats.setDamage(72);
                yield stats;
            }
            // The Aetherion set (boss id dungeon_aetherion, the Exile finale): T7, x1.46 Combat V.
            case "aetherion_helmet" -> aetherion(42, 58, 14, 14, 8, 50, 3);
            case "aetherion_chestplate" -> aetherion(70, 96, 26, 22, 16, 110, 4);
            case "aetherion_leggings" -> aetherion(56, 72, 18, 18, 10, 68, 3);
            case "aetherion_boots" -> aetherion(42, 50, 12, 12, 8, 50, 6);
            // Worldhide / Worldbite (Nihil, the World Eater): T6, toughness x1.06 Combat V.
            case "worldbite" -> weapon(125, 19, 20, 139);
            case "worldhide_helmet" -> aetherion(35, 48, 11, 10, 7, 39, 4);
            case "worldhide_chestplate" -> aetherion(60, 81, 23, 16, 13, 86, 5);
            case "worldhide_leggings" -> aetherion(48, 60, 15, 13, 8, 52, 4);
            case "worldhide_boots" -> aetherion(35, 42, 11, 9, 7, 39, 8);
            // Dawnbearer / Solstice (Helios Requiem): T6, toughness x1.10 Combat V.
            case "helios_solstice" -> weapon(132, 19, 21, 146);
            case "helios_crown" -> aetherion(36, 49, 12, 10, 7, 43, 3);
            case "helios_heartplate" -> aetherion(62, 83, 23, 16, 13, 90, 5);
            case "helios_orbit_greaves" -> aetherion(49, 62, 15, 14, 9, 56, 4);
            case "helios_dawn_treads" -> aetherion(36, 43, 11, 9, 7, 43, 9);
            // Remnant of the Hollow Sun: the strongest Exile set, 186 Def / 245 HP (Combat V is 172 / 222, toughness
            // x1.15). Was 254 / 335 x1.16 hidden (REV2), 440 / 605 before that.
            case "hollow_sun_helmet" -> aetherion(37, 51, 13, 9, 6, 35, 2);
            case "hollow_sun_chestplate" -> aetherion(63, 86, 23, 15, 7, 55, 2);
            case "hollow_sun_leggings" -> aetherion(49, 64, 15, 12, 6, 44, 4);
            case "hollow_sun_boots" -> aetherion(37, 44, 11, 9, 5, 33, 6);
            case "pickaxe_core_of_the_burrower" -> {
                ItemStats stats = new ItemStats();
                stats.setFortune(128);
                stats.setMiningPower(96);
                stats.setSpread(8);
                stats.setDefense(14);
                yield stats;
            }
            case "insolvent_ledger" -> {
                ItemStats stats = new ItemStats();
                stats.setDamage(5.5);
                yield stats;
            }
            // The Mended Saint (Seraphine, the Hanging Saint): T6 light plate (toughness x0.59 Combat V), crit + speed.
            case "seraphine_needle" -> weapon(92, 11, 15, 110);
            case "seraphine_veil" -> aetherion(23, 32, 7, 6, 7, 39, 3);
            case "seraphine_bodice" -> aetherion(41, 55, 14, 10, 10, 63, 3);
            case "seraphine_bell_skirt" -> aetherion(32, 43, 10, 9, 7, 44, 6);
            case "seraphine_pointe_slippers" -> aetherion(22, 29, 6, 6, 6, 31, 11);
            // Ironhide (crafted from iron, tank): T4, 80 Def / 125 HP + the set's 20 Def, no damage.
            case "ironhide_helmet" -> tank(15, 26);
            case "ironhide_chestplate" -> tank(28, 41);
            case "ironhide_leggings" -> tank(22, 33);
            case "ironhide_boots" -> tank(15, 25);
            default -> null;
        };
    }

    /**
     * The rarity a piece drops with, for the pieces whose numbers already hold that rarity's share
     * ({@link DungeonCore#rarityStatMultiplier}). Null for the rest (dungeon pieces, the pickaxe core, pieces that
     * take no Dungeon Core): their rarity share still comes on top.
     */
    public static Rarity bornRarity(String itemId) {
        if (itemId == null) {
            return null;
        }
        return switch (itemId.toLowerCase(Locale.ROOT)) {
            case "hollow_sun_helmet", "hollow_sun_chestplate", "hollow_sun_leggings", "hollow_sun_boots",
                 "helios_crown", "helios_heartplate", "helios_orbit_greaves", "helios_dawn_treads", "helios_solstice",
                 "worldhide_helmet", "worldhide_chestplate", "worldhide_leggings", "worldhide_boots", "worldbite"
                    -> Rarity.MYTHIC;
            case "warped_blade" -> Rarity.EPIC;
            case "bridged_axe", "skuldugery_shortbow", "squids_boot", "hollow_longbow", "staff_of_technical_difficulties",
                 "insolvent_ledger", "gravwell_cleaver", "seraphine_needle", "seraphine_veil", "seraphine_bodice",
                 "seraphine_bell_skirt", "seraphine_pointe_slippers" -> Rarity.LEGENDARY;
            default -> null;
        };
    }

    private static ItemStats weapon(double damage, double attackSpread, double critChance, double critDamage) {
        ItemStats stats = new ItemStats();
        stats.setDamage(damage);
        stats.setAttackSpread(attackSpread);
        stats.setCritChance(critChance);
        stats.setCritDamage(critDamage);
        return stats;
    }

    private static ItemStats tank(double defense, double health) {
        ItemStats stats = new ItemStats();
        stats.setDefense(defense);
        stats.setHealth(health);
        return stats;
    }

    private static ItemStats aetherion(
            double defense,
            double health,
            double damage,
            double attackSpread,
            double critChance,
            double critDamage,
            double speed
    ) {
        ItemStats stats = new ItemStats();
        stats.setDefense(defense);
        stats.setHealth(health);
        stats.setDamage(damage);
        stats.setAttackSpread(attackSpread);
        stats.setCritChance(critChance);
        stats.setCritDamage(critDamage);
        stats.setSpeed(speed);
        return stats;
    }

    private static void copyCombat(ItemStats target, ItemStats base) {
        target.setDamage(base.getDamage());
        target.setDefense(base.getDefense());
        target.setHealth(base.getHealth());
        target.setAttackSpread(base.getAttackSpread());
        target.setCritChance(base.getCritChance());
        target.setCritDamage(base.getCritDamage());
        target.setSpeed(base.getSpeed());
        target.setFortune(base.getFortune());
        target.setMiningPower(base.getMiningPower());
        target.setSpread(base.getSpread());
    }
}
