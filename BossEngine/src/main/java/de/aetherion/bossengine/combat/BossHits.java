package de.aetherion.bossengine.combat;

import de.aetherion.core.AetherKeys;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Boss hits. A boss with a reference health ({@link BossDamage}) hits BY GEAR: the blow is a share of the health he
 * is tuned for, cut by the whole defense of the one it lands on, so armour, boosters and stats decide how many
 * blows you live through (Robb 2026-12-09: without armour a boss all but kills with one blow, in good gear with
 * boosters you take him apart). A few attacks stay a set share of your own health bar whatever you wear:
 * {@link #fixed} (dodge it or lose that share) and {@link #crush} (leaves you at 1 HP). Bosses without a reference
 * health, and hits that come from no boss (the tutorial's foe), keep the old rule: a share of your own health bar.
 */
public final class BossHits {

    private static final NamespacedKey APPLYING = new NamespacedKey("bossengine", "applying_hit");
    private static final NamespacedKey PERIL = new NamespacedKey("bossengine", "peril_hit");
    private static final NamespacedKey TRUE_DAMAGE = AetherKeys.TRUE_DAMAGE;

    private BossHits() {
    }

    /** True while a boss hit (strike or peril) is being dealt to this player. */
    public static boolean isApplying(Player player) {
        return flag(player, APPLYING) || flag(player, PERIL);
    }

    /** True while a parryable {@link #hurt} strike is being dealt (not a {@link #peril} hit). */
    public static boolean isStrike(Player player) {
        return flag(player, APPLYING);
    }

    private static boolean flag(Player player, NamespacedKey key) {
        if (player == null) {
            return false;
        }
        Byte flag = player.getPersistentDataContainer().get(key, PersistentDataType.BYTE);
        return flag != null && flag == (byte) 1;
    }

    /** The least a hit by gear takes: this share of your own health bar (and never less than 1 HP). */
    static final double GEAR_FLOOR = 0.02;

    /** How much health a hit of {@code power} takes from this player. */
    private static double share(Player player, Entity source, double power) {
        double reference = BossDamage.behind(source, player);
        if (reference > 0.0) {
            return byGear(reference, power, defenseOf(player), maxHealth(player));
        }
        return ofOwnHealth(power, defenseOf(player), maxHealth(player));
    }

    /**
     * A hit by gear: the share of the boss's reference health that a hit of {@code power} takes (22 % plus 0.42 %
     * a point, power between 5 and 320), cut by the whole defense (100 defense halves it). No cap by your own
     * health: with too little of it one blow kills.
     */
    static double byGear(double reference, double power, double defense, double max) {
        double cappedPower = Math.min(Math.max(power, 5.0), 320.0);
        double percent = 22.0 + cappedPower * 0.42;
        double taken = reference * (percent / 100.0) * (100.0 / (100.0 + Math.max(0.0, defense)));
        return Math.max(Math.max(1.0, max * GEAR_FLOOR), taken);
    }

    /**
     * The strength that hits {@code times} as hard as {@code power} (a boss's later phase hits harder with the same
     * move): the share a strength takes is 22 % + 0.42 % a point, so this scales that share, not the bare number.
     */
    public static double fiercer(double power, double times) {
        double percent = (22.0 + Math.max(power, 5.0) * 0.42) * Math.max(0.1, times);
        return Math.max(5.0, (percent - 22.0) / 0.42);
    }

    /** The old rule: a share of your own health bar, defense counts little, capped so that no blow kills. */
    static double ofOwnHealth(double power, double defense, double max) {
        // High-power bosses (Pathwarden-class) must not softcap into a tickle.
        double cappedPower = Math.min(Math.max(power, 5.0), 320.0);
        double percent = 22.0 + cappedPower * 0.42;
        double mitigation = 100.0 / (100.0 + Math.max(0.0, defense) * 0.45);
        double taken = max * (percent / 100.0) * mitigation;
        taken = Math.max(max * 0.08, taken);
        taken = Math.max(6.0, taken);
        double maxFrac = power >= 200 ? 0.72 : power >= 120 ? 0.58 : 0.45;
        return Math.min(max * maxFrac, taken);
    }

    /**
     * The red "!!" hit: the same share of the HP bar as {@link #hurt}, but the combat kit (AetherionItems Guard) reads
     * it as a ground hazard (TRUE_DAMAGE without a strike), so a roll's i-frames avoid it and the guard never catches
     * it. Use it for anything you cannot parry: bodies, beams, the ground being eaten.
     */
    public static void peril(Player player, Entity source, double power) {
        if (player == null || !player.isValid() || player.isDead() || isApplying(player)) {
            return;
        }
        perilOf(player, source, share(player, source, power));
    }

    /**
     * A red "!!" hit that takes a set share of your own health bar whatever you wear ({@code fraction} 0.72 = 72 %):
     * for the few attacks whose answer is to get out of the way, not to wear more.
     */
    public static void fixed(Player player, Entity source, double fraction) {
        if (player == null || !player.isValid() || player.isDead() || isApplying(player)) {
            return;
        }
        perilOf(player, source, Math.max(1.0, maxHealth(player) * Math.min(Math.max(fraction, 0.01), 1.0)));
    }

    private static void perilOf(Player player, Entity source, double taken) {
        player.getPersistentDataContainer().set(PERIL, PersistentDataType.BYTE, (byte) 1);
        player.getPersistentDataContainer().set(TRUE_DAMAGE, PersistentDataType.BYTE, (byte) 1);
        try {
            player.damage(taken, source);
        } finally {
            player.getPersistentDataContainer().remove(PERIL);
            player.getPersistentDataContainer().remove(TRUE_DAMAGE);
        }
    }

    public static void hurt(Player player, Entity source, double power) {
        if (player == null || !player.isValid() || player.isDead() || isApplying(player)) {
            return;
        }
        double taken = share(player, source, power);

        player.getPersistentDataContainer().set(APPLYING, PersistentDataType.BYTE, (byte) 1);
        player.getPersistentDataContainer().set(TRUE_DAMAGE, PersistentDataType.BYTE, (byte) 1);
        beginRawHit();
        try {
            player.damage(taken, source);
        } finally {
            endRawHit();
            player.getPersistentDataContainer().remove(APPLYING);
            player.getPersistentDataContainer().remove(TRUE_DAMAGE);
        }
        de.aetherion.core.api.Vfx.puff(player.getLocation().add(0, 1.05, 0), Particle.DAMAGE_INDICATOR, 5, 0.35, null);
    }

    /**
     * Huge hit that cannot kill. Leaves the player at 1 HP minimum.
     */
    public static void crush(Player player, Entity source, double power) {
        if (player == null || !player.isValid() || player.isDead() || isApplying(player)) {
            return;
        }
        double max = maxHealth(player);
        double defense = defenseOf(player);
        double percent = 35.0 + Math.min(Math.max(power, 10.0), 120.0) * 0.45;
        double mitigation = 100.0 / (100.0 + Math.max(0.0, defense) * 0.4);
        double taken = max * (percent / 100.0) * mitigation;
        taken = Math.max(max * 0.25, taken);
        taken = Math.min(max * 0.92, taken);
        double leave = Math.max(1.0, player.getHealth() - taken);
        taken = Math.max(0.0, player.getHealth() - leave);
        if (taken <= 0.05) {
            player.setHealth(1.0);
            return;
        }

        player.getPersistentDataContainer().set(APPLYING, PersistentDataType.BYTE, (byte) 1);
        player.getPersistentDataContainer().set(TRUE_DAMAGE, PersistentDataType.BYTE, (byte) 1);
        beginRawHit();
        try {
            player.damage(Math.max(0.5, taken), source);
            if (player.getHealth() < 1.0 && !player.isDead()) {
                player.setHealth(1.0);
            }
        } finally {
            endRawHit();
            player.getPersistentDataContainer().remove(APPLYING);
            player.getPersistentDataContainer().remove(TRUE_DAMAGE);
        }
        if (!player.isDead() && player.getHealth() < 1.0) {
            player.setHealth(1.0);
        }
        de.aetherion.core.api.Vfx.puff(player.getLocation().add(0, 1.05, 0), Particle.DAMAGE_INDICATOR, 12, 0.45);
    }

    private static double maxHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(maxHealthAttribute());
        return attribute == null ? Math.max(20.0, player.getHealth()) : Math.max(1.0, attribute.getValue());
    }

    private static Attribute maxHealthAttribute() {
        try {
            return Attribute.valueOf("GENERIC_MAX_HEALTH");
        } catch (IllegalArgumentException ignored) {
            return Attribute.valueOf("MAX_HEALTH");
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static double defenseOf(Player player) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("AetherionItems");
        if (plugin == null || !plugin.isEnabled()) {
            return 0.0;
        }
        try {
            Object items = Class.forName("de.aetherion.items.AetherionItems")
                    .getMethod("getInstance")
                    .invoke(null);
            Object manager = items.getClass().getMethod("getItemManager").invoke(items);
            Class<?> statsClass = Class.forName("de.aetherion.items.manager.ActiveEquipmentStats");
            Class<?> itemManagerClass = Class.forName("de.aetherion.items.manager.ItemManager");
            Object stats = statsClass.getConstructor(itemManagerClass).newInstance(manager);
            Class<?> capability = Class.forName("de.aetherion.items.model.ItemCapability");
            Object defense = Enum.valueOf((Class) capability, "DEFENSE");
            Object value = statsClass.getMethod("getStat", Player.class, capability).invoke(stats, player, defense);
            double total = value instanceof Number number ? number.doubleValue() : 0.0;
            return total * boosterDefense(items, player);
        } catch (Throwable ignored) {
            return 0.0;
        }
    }

    /** The shop booster's defense bonus, as every other hit counts it (DamageListener). */
    private static double boosterDefense(Object items, Player player) {
        try {
            Object boost = items.getClass().getMethod("xpBoost").invoke(items);
            if (boost == null) {
                return 1.0;
            }
            Object mul = boost.getClass().getMethod("defenseMultiplier", Player.class).invoke(boost, player);
            return mul instanceof Number number ? Math.max(1.0, number.doubleValue()) : 1.0;
        } catch (Throwable ignored) {
            return 1.0;
        }
    }

    private static void beginRawHit() {
        try {
            Class.forName("de.aetherion.items.combat.IncomingHits").getMethod("beginRaw").invoke(null);
        } catch (Throwable ignored) {
        }
    }

    private static void endRawHit() {
        try {
            Class.forName("de.aetherion.items.combat.IncomingHits").getMethod("endRaw").invoke(null);
        } catch (Throwable ignored) {
        }
    }
}
