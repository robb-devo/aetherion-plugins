package de.aetherion.dungeons.run.mob;

import de.aetherion.core.AetherKeys;
import de.aetherion.core.combat.IncomingHits;
import de.aetherion.dungeons.bridge.PlayerStats;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * What a monster's blow takes from a player. The rule of floors.yml: a blow is worth {@code step-toughness / blows}
 * (it kills a player on the floor's step in {@code blows} blows), softened by the player's own Defense with the
 * rule the bosses use, 100 / (100 + Defense); never less than a small share of the player's health.
 */
public final class MobHits {

    private static final NamespacedKey APPLYING = new NamespacedKey("aetheriondungeons", "mob_hit");

    private MobHits() {
    }

    /** The damage of a hit of {@code power} blows on a player with this Defense and max health. */
    public static double taken(double stepToughness, double blows, double power, double defense, double maxHealth,
                               double leastShare) {
        if (blows <= 0.0 || power <= 0.0) {
            return 0.0;
        }
        double raw = stepToughness / blows * power;
        double taken = raw * 100.0 / (100.0 + Math.max(0.0, defense));
        return Math.max(Math.max(1.0, maxHealth * leastShare), taken);
    }

    /** True while one of our own hits is being dealt to this player (the listeners let it pass untouched). */
    public static boolean applying(Player player) {
        return player.getPersistentDataContainer().has(APPLYING, PersistentDataType.BYTE);
    }

    /** Deals the hit as true damage (the rule above already counted the Defense). Returns what was dealt. */
    public static double hit(Player player, Entity source, FloorSpec floor, MonsterKind kind, double power,
                             FloorTable table) {
        if (player == null || !player.isValid() || player.isDead() || applying(player)) {
            return 0.0;
        }
        double taken = taken(floor.stepToughness(), kind.blows(), power, PlayerStats.defense(player),
                PlayerStats.maxHealth(player), table.leastHitShare);
        if (taken <= 0.0) {
            return 0.0;
        }
        var data = player.getPersistentDataContainer();
        data.set(APPLYING, PersistentDataType.BYTE, (byte) 1);
        data.set(AetherKeys.TRUE_DAMAGE, PersistentDataType.BYTE, (byte) 1);
        raw(true);
        try {
            player.setNoDamageTicks(0);
            player.damage(taken, source);
        } finally {
            raw(false);
            data.remove(APPLYING);
            data.remove(AetherKeys.TRUE_DAMAGE);
        }
        return taken;
    }

    private static void raw(boolean begin) {
        try {
            if (begin) {
                IncomingHits.beginRaw();
            } else {
                IncomingHits.endRaw();
            }
        } catch (Throwable ignored) {
            // an older Core without the raw-hit marker: the true-damage flag alone carries it
        }
    }
}
