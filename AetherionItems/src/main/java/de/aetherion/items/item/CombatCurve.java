package de.aetherion.items.item;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.model.BoosterStats;
import de.aetherion.items.model.BoosterType;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.model.ItemProfile;
import de.aetherion.items.model.ItemStats;
import de.aetherion.items.model.Rarity;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The combat stat curve (2026-12-15, Robb: "die Stats sollen wirklich Meaning haben"). Every number that decides how
 * strong combat gear is against the next step sits here or in the two tables it names; {@code docs/COMBAT_CURVE.md}
 * explains it, {@code CombatCurveTest} (Items) and {@code CombatCurveReportTest} (BossEngine) print and hold it.
 *
 * <p><b>Tiers.</b> One ladder, about x1.7 toughness (health x defense) and x1.65 damage a step:
 * T1 Simple, T2 Combat I, T3 Combat II, T4 Combat III, T5 Combat IV, T6 Combat V and the four Exile sets, T7 left
 * free for the dungeon rebuild. The crafted numbers are {@link BalanceTargets} (combat tables), every boss piece is
 * {@link BossGearBalance}. A boss drops gear one tier above the tier it is built for (rites T2 -> T3, Pathwarden
 * T4 -> T5, Exile T5 -> T6).
 *
 * <p><b>Boosters on combat stats</b> (Damage, Defense, Health, Crit Chance, Crit Damage, Attack Spread) add a share of
 * the piece's OWN base per booster, never a flat: Diamond 3.6 %, so a full piece (14) is +50 %, with four Bonegrafts
 * (18) +65 %; the smallest step of the ladder is x1.55 (damage, Combat IV to V), so a full piece never passes the
 * next tier. Better gear has the bigger base, so it gains more from the same booster (Robb: higher rarities get
 * more out of boosters), and a cheap piece can never be boosted far. Mining Power, Fortune and the
 * gathering specials keep their flats per rarity ({@link BoosterStats}).
 *
 * <p>Invariant: a combat stat on an item = base x (1 + sum of its booster shares). {@link #restamp} puts every older
 * item on it once (exact base from the tables where there is one), {@link #applyTo} keeps it on socketing, removing
 * and upgrading, so an upgrade never multiplies boosters again.
 *
 * <p><b>Boss pressure.</b> For a few seconds after a boss blow, natural regeneration and lifesteal heal only a share:
 * gear that is strong must not also make you unkillable by healing faster than a boss can hit.
 */
public final class CombatCurve {

    /**
     * Raise when the curve or a table's combat numbers change: every combat item is rebuilt once more from its base
     * (the table's, else its own stats divided by its booster shares) and its booster counts. When a share below
     * changes, the items without a table base must be divided by the OLD shares in {@link #restamp}.
     */
    public static final int REV = 1;

    /** Share of the piece's own base per booster, in percent. Full piece (14) = 14 x this (Diamond +50 %). */
    public static final double COAL_PERCENT = 1.25;
    public static final double IRON_PERCENT = 1.9;
    public static final double GOLD_PERCENT = 2.75;
    public static final double DIAMOND_PERCENT = 3.6;
    /** Lapis (Health), Oak (Crit Damage), Birch (Crit Chance), Redstone (Attack Spread). */
    public static final double SPECIAL_PERCENT = 3.6;

    /** Natural regeneration and lifesteal heal this share while a boss has hit you in the last {@link #PRESSURE_TICKS}. */
    public static final double BOSS_PRESSURE_SUSTAIN = 0.35;
    /** How long a boss blow keeps the pressure on (6 s). */
    public static final int PRESSURE_TICKS = 120;

    private static final Map<UUID, Long> LAST_BOSS_BLOW = new ConcurrentHashMap<>();

    private CombatCurve() {
    }

    /* ------------------------------------------------------------------ boosters */

    /** Share (0.043 = 4.3 %) of the piece's own base one booster of this type adds to the combat stats it shapes. */
    public static double share(BoosterType type) {
        if (type == null) {
            return 0.0;
        }
        return switch (type) {
            case COAL -> COAL_PERCENT / 100.0;
            case IRON -> IRON_PERCENT / 100.0;
            case GOLD -> GOLD_PERCENT / 100.0;
            case DIAMOND -> DIAMOND_PERCENT / 100.0;
            case LAPIS, OAK, BIRCH, REDSTONE -> SPECIAL_PERCENT / 100.0;
            default -> 0.0;
        };
    }

    /** Boosters that work only on a combat stat (no flat part left): Lapis, Oak, Birch, Redstone. */
    public static boolean combatOnly(BoosterType type) {
        return type == BoosterType.LAPIS || type == BoosterType.OAK
                || type == BoosterType.BIRCH || type == BoosterType.REDSTONE;
    }

    /** The combat stat a special booster raises, null for core boosters and gathering specials. */
    public static ItemCapability statOf(BoosterType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case LAPIS -> ItemCapability.HEALTH;
            case OAK -> ItemCapability.CRIT_DAMAGE;
            case BIRCH -> ItemCapability.CRIT_CHANCE;
            case REDSTONE -> ItemCapability.ATTACK_SPREAD;
            default -> null;
        };
    }

    /** 1 + the shares of the core boosters on the item: the multiplier on its Damage and Defense. */
    public static double coreFactor(ItemStats counts) {
        return 1.0
                + counts.getCoalBoosters() * share(BoosterType.COAL)
                + counts.getIronBoosters() * share(BoosterType.IRON)
                + counts.getGoldBoosters() * share(BoosterType.GOLD)
                + counts.getDiamondBoosters() * share(BoosterType.DIAMOND);
    }

    /** The multiplier the boosters on the item put on one combat stat. */
    public static double factor(ItemStats counts, ItemCapability stat) {
        if (counts == null || stat == null) {
            return 1.0;
        }
        return switch (stat) {
            case DAMAGE, DEFENSE -> coreFactor(counts);
            case HEALTH -> 1.0 + counts.getLapisBoosters() * share(BoosterType.LAPIS);
            case CRIT_DAMAGE -> 1.0 + counts.getOakBoosters() * share(BoosterType.OAK);
            case CRIT_CHANCE -> 1.0 + counts.getBirchBoosters() * share(BoosterType.BIRCH);
            case ATTACK_SPREAD -> 1.0 + counts.getRedstoneBoosters() * share(BoosterType.REDSTONE);
            default -> 1.0;
        };
    }

    /** Sets the six combat stats of {@code target} to {@code base} x the shares of the boosters {@code target} holds. */
    public static void applyTo(ItemStats target, ItemStats base) {
        if (target == null || base == null) {
            return;
        }
        target.setDamage(round(base.getDamage() * factor(target, ItemCapability.DAMAGE)));
        target.setDefense(round(base.getDefense() * factor(target, ItemCapability.DEFENSE)));
        target.setHealth(round(base.getHealth() * factor(target, ItemCapability.HEALTH)));
        target.setCritChance(round(base.getCritChance() * factor(target, ItemCapability.CRIT_CHANCE)));
        target.setCritDamage(round(base.getCritDamage() * factor(target, ItemCapability.CRIT_DAMAGE)));
        target.setAttackSpread(round(base.getAttackSpread() * factor(target, ItemCapability.ATTACK_SPREAD)));
    }

    /** The unboosted combat stats of an item that is on the curve: each stat divided by its booster multiplier. */
    public static ItemStats baseFrom(ItemStats actual) {
        ItemStats base = new ItemStats();
        if (actual == null) {
            return base;
        }
        base.setDamage(actual.getDamage() / factor(actual, ItemCapability.DAMAGE));
        base.setDefense(actual.getDefense() / factor(actual, ItemCapability.DEFENSE));
        base.setHealth(actual.getHealth() / factor(actual, ItemCapability.HEALTH));
        base.setCritChance(actual.getCritChance() / factor(actual, ItemCapability.CRIT_CHANCE));
        base.setCritDamage(actual.getCritDamage() / factor(actual, ItemCapability.CRIT_DAMAGE));
        base.setAttackSpread(actual.getAttackSpread() / factor(actual, ItemCapability.ATTACK_SPREAD));
        return base;
    }

    /**
     * The base of an item from the tables: a boss piece ({@link BossGearBalance}) or a ladder piece
     * ({@link StarterSetBalance}, every strand's crafted ladder). Null for everything else.
     */
    public static ItemStats exactBase(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return null;
        }
        ItemStats boss = BossGearBalance.base(itemId);
        if (boss != null) {
            return boss;
        }
        return StarterSetBalance.currentBase(itemId);
    }

    /**
     * The base of an item socketed under the old flat tables (before {@link #REV} 1): its stats minus the flats its
     * boosters gave at its rarity. Used only for items that have no exact base.
     */
    public static ItemStats legacyBase(ItemStats actual, Rarity rarity, ItemProfile profile) {
        ItemStats base = new ItemStats();
        if (actual == null) {
            return base;
        }
        double core = 0.0;
        if (rarity != null) {
            core = actual.getCoalBoosters() * BoosterStats.getCoreFlat(BoosterType.COAL, rarity)
                    + actual.getIronBoosters() * BoosterStats.getCoreFlat(BoosterType.IRON, rarity)
                    + actual.getGoldBoosters() * BoosterStats.getCoreFlat(BoosterType.GOLD, rarity)
                    + actual.getDiamondBoosters() * BoosterStats.getCoreFlat(BoosterType.DIAMOND, rarity);
        }
        boolean damage = profile == null || profile.hasCapability(ItemCapability.DAMAGE);
        boolean defense = profile == null || profile.hasCapability(ItemCapability.DEFENSE);
        base.setDamage(Math.max(0.0, actual.getDamage() - (damage ? core : 0.0)));
        base.setDefense(Math.max(0.0, actual.getDefense() - (defense ? core : 0.0)));
        base.setHealth(Math.max(0.0, actual.getHealth() - special(actual, BoosterType.LAPIS, rarity)));
        base.setCritDamage(Math.max(0.0, actual.getCritDamage() - special(actual, BoosterType.OAK, rarity)));
        base.setCritChance(Math.max(0.0, actual.getCritChance() - special(actual, BoosterType.BIRCH, rarity)));
        base.setAttackSpread(Math.max(0.0, actual.getAttackSpread() - special(actual, BoosterType.REDSTONE, rarity)));
        return base;
    }

    private static double special(ItemStats actual, BoosterType type, Rarity rarity) {
        return rarity == null ? 0.0 : actual.boosterCount(type) * BoosterStats.getSpecialStat(type, rarity);
    }

    /**
     * The base to build the combat stats on when a booster goes in or out: the table's where there is one, else the
     * item's own stats without its boosters (old items first lose their old flats).
     */
    public static ItemStats baseFor(String itemId, ItemStats actual, ItemMeta meta, Rarity rarity, ItemProfile profile) {
        ItemStats exact = exactBase(itemId);
        if (exact != null) {
            return exact;
        }
        return revision(meta) != null ? baseFrom(actual) : legacyBase(actual, rarity, profile);
    }

    /** Pieces the curve shapes: any combat stat in their profile (tools of the gathering strands are not). */
    public static boolean shapes(ItemProfile profile) {
        return profile != null && (profile.hasCapability(ItemCapability.DAMAGE)
                || profile.hasCapability(ItemCapability.DEFENSE)
                || profile.hasCapability(ItemCapability.HEALTH)
                || profile.hasCapability(ItemCapability.CRIT_CHANCE)
                || profile.hasCapability(ItemCapability.CRIT_DAMAGE)
                || profile.hasCapability(ItemCapability.ATTACK_SPREAD));
    }

    public static boolean hasCombatStats(ItemStats stats) {
        return stats != null && (stats.getDamage() > 0.0 || stats.getDefense() > 0.0 || stats.getHealth() > 0.0
                || stats.getCritChance() > 0.0 || stats.getCritDamage() > 0.0 || stats.getAttackSpread() > 0.0);
    }

    public static boolean stamped(ItemMeta meta) {
        Integer revision = revision(meta);
        return revision != null && revision >= REV;
    }

    /** The curve revision an item was last built on, null when it never was (old flats still on it). */
    static Integer revision(ItemMeta meta) {
        return meta == null ? null
                : meta.getPersistentDataContainer().get(ItemKeys.combatCurveRev(), PersistentDataType.INTEGER);
    }

    public static void stamp(ItemMeta meta) {
        if (meta != null) {
            meta.getPersistentDataContainer().set(ItemKeys.combatCurveRev(), PersistentDataType.INTEGER, REV);
        }
    }

    /**
     * Once per item and {@link #REV}: combat stats = base x booster shares (exact base from the tables, else the item's
     * own base: older revision divided by its shares, never stamped with the old flats taken off). Items without
     * combat stats and boosters stay unstamped (they may stack). True when changed.
     */
    public static boolean restamp(String itemId, ItemStats stats, ItemMeta meta, Rarity rarity, ItemProfile profile) {
        if (stats == null || meta == null || stamped(meta) || !shapes(profile)) {
            return false;
        }
        if (!hasCombatStats(stats) && stats.getTotalBoosters() <= 0) {
            return false;
        }
        ItemStats base = exactBase(itemId);
        if (base == null) {
            // built on an older revision: already shares, so divide them out; never stamped: take the old flats off
            base = revision(meta) != null ? baseFrom(stats) : legacyBase(stats, rarity, profile);
        }
        applyTo(stats, base);
        stamp(meta);
        return true;
    }

    /**
     * A new item from its factory: a boss piece takes its numbers from {@link BossGearBalance} (the factories' own
     * numbers are older), and every piece with combat stats is stamped as being on the curve.
     */
    public static void ensureBase(String itemId, ItemStats stats, ItemMeta meta) {
        if (stats == null) {
            return;
        }
        ItemStats boss = itemId == null ? null : BossGearBalance.base(itemId);
        if (boss != null) {
            stats.setDamage(boss.getDamage());
            stats.setDefense(boss.getDefense());
            stats.setHealth(boss.getHealth());
            stats.setCritChance(boss.getCritChance());
            stats.setCritDamage(boss.getCritDamage());
            stats.setAttackSpread(boss.getAttackSpread());
        }
        if (hasCombatStats(stats)) {
            stamp(meta);
        }
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /* ------------------------------------------------------------------ boss pressure */

    /** A boss blow landed on this player (BossEngine marks its hits as true damage). */
    public static void markBossBlow(UUID player, long tick) {
        if (player != null) {
            LAST_BOSS_BLOW.put(player, tick);
        }
    }

    public static void forget(UUID player) {
        if (player != null) {
            LAST_BOSS_BLOW.remove(player);
        }
    }

    /** Share natural regeneration and lifesteal heal right now: {@link #BOSS_PRESSURE_SUSTAIN} under boss pressure. */
    public static double sustainFactor(UUID player, long tick) {
        Long last = player == null ? null : LAST_BOSS_BLOW.get(player);
        if (last == null) {
            return 1.0;
        }
        if (tick - last > PRESSURE_TICKS) {
            LAST_BOSS_BLOW.remove(player);
            return 1.0;
        }
        return BOSS_PRESSURE_SUSTAIN;
    }
}
