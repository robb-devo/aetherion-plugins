package de.aetherion.items.combat.system;

import de.aetherion.core.api.Vfx;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.hud.WeaponVfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What a hit with a boss weapon looks like. Every other weapon gets the plain crescent in its rarity colour
 * ({@link HitFeedback}); the five boss weapons that are swung each have a strike of their own, in two sizes: the
 * plain charged hit and the big one (heavy, dash, aerial, finisher, riposte).
 *
 * <ul>
 * <li>Bridged Axe: a gold cut, and on a big hit the wake of the axe through the air and the toll's coins struck out
 *     of the foe.</li>
 * <li>Warped Blade: a teal cut that sheds spores; a big hit pops a spore pod on the foe.</li>
 * <li>Gravwell Cleaver: a violet cut that pulls the air into it; a big hit leaves a small well that falls shut.</li>
 * <li>Parity Gauntlets: no cut, fists: an impact ring thrown back at the striker and splinters of light.</li>
 * <li>Judgment Staff: the seal stamped where the staff lands; a big hit splits the foe with a line of light and
 *     rings the floor under it.</li>
 * </ul>
 *
 * Presentation only: nothing here touches damage.
 */
final class BossWeaponStrike {

    private static final Color AXE_GOLD = Color.fromRGB(255, 196, 70);
    private static final Color AXE_PALE = Color.fromRGB(255, 236, 190);
    private static final Color WARP_TEAL = Color.fromRGB(20, 210, 190);
    private static final Color WARP_GLOW = Color.fromRGB(150, 255, 230);
    private static final Color WELL_VIOLET = Color.fromRGB(150, 84, 235);
    private static final Color WELL_PALE = Color.fromRGB(235, 200, 255);
    private static final Color PARITY_CYAN = Color.fromRGB(0x6FE7FF);
    private static final Color PARITY_WHITE = Color.fromRGB(0xF2FDFF);
    private static final Color VERDICT_GOLD = Color.fromRGB(255, 205, 90);
    private static final Color VERDICT_LIGHT = Color.fromRGB(255, 246, 215);

    /** Which side the last swing came from, so two hits in a row cross each other. */
    private static final Map<UUID, Boolean> FROM_RIGHT = new ConcurrentHashMap<>();

    private BossWeaponStrike() {
    }

    /**
     * Draws the strike of the boss weapon in the player's hand.
     *
     * @return false when the weapon has no strike of its own (the caller draws the plain crescent)
     */
    static boolean draw(Player player, LivingEntity victim, Location at, boolean big) {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getItemManager() == null || !WeaponVfx.ready()) {
            return false;
        }
        String id = items.getItemManager().getItemId(player.getInventory().getItemInMainHand());
        if (id == null) {
            return false;
        }
        Vector toPlayer = player.getEyeLocation().toVector().subtract(at.toVector());
        toPlayer.setY(toPlayer.getY() * 0.3);
        if (toPlayer.lengthSquared() < 1.0E-4) {
            toPlayer = new Vector(0, 0, 1);
        }
        toPlayer.normalize();
        // on the side of the body the striker sees
        Location front = at.clone().add(toPlayer.clone().multiply(Math.max(0.3, victim.getWidth() * 0.5 + 0.08)));
        boolean fromRight = FROM_RIGHT.merge(player.getUniqueId(), Boolean.TRUE, (old, v) -> !old);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        float roll = (fromRight ? -1f : 1f) * (float) rng.nextDouble(28.0, 52.0);
        double reach = Math.max(1.3, Math.min(2.4, victim.getHeight() * 0.95));
        switch (id.toLowerCase()) {
            case "bridged_axe" -> {
                WeaponVfx.gash(front, AXE_GOLD, big ? reach * 1.35 : reach, roll, big ? 10 : 8);
                WeaponVfx.fling(front, WeaponVfx.Piece.SHARD, AXE_PALE, big ? 5 : 2, toPlayer, 0.6, 0.26, 0.05, 0.14, 9);
                if (big) {
                    swing(player, at, fromRight, AXE_GOLD, 4);
                    WeaponVfx.shock(front, toPlayer, AXE_PALE, 0.2, 1.0, 6);
                    WeaponVfx.fling(front, WeaponVfx.Piece.COIN, AXE_GOLD, 3, new Vector(0, 1, 0), 0.6, 0.24, 0.06, 0.2, 12);
                }
            }
            case "warped_blade" -> {
                WeaponVfx.gash(front, big ? WARP_GLOW : WARP_TEAL, big ? reach * 1.3 : reach, roll, big ? 10 : 8);
                WeaponVfx.drift(front, WeaponVfx.Piece.SPORE, WARP_TEAL, big ? 5 : 2, 0.25, new Vector(0, 0.6, 0), 0.12, 20);
                if (big) {
                    swing(player, at, fromRight, WARP_TEAL, 4);
                    WeaponVfx.stamp(front.clone().add(0, 0.25, 0), WeaponVfx.Seal.POP, WARP_GLOW, 0.55, 9);
                }
            }
            case "gravwell_cleaver" -> {
                WeaponVfx.gash(front, big ? WELL_PALE : WELL_VIOLET, big ? reach * 1.45 : reach * 1.1, roll, big ? 11 : 8);
                WeaponVfx.converge(front, WeaponVfx.Piece.MOTE, WELL_PALE, big ? 6 : 3, 1.3, 0.15, 5);
                if (big) {
                    swing(player, at, fromRight, WELL_VIOLET, 5);
                    // a small well opens on the wound and falls shut
                    WeaponVfx.seal(front, toPlayer, WeaponVfx.Seal.SWIRL, WELL_VIOLET, 1.1, 0.15, 8);
                    WeaponVfx.seal(front, toPlayer, WeaponVfx.Seal.RING, WELL_PALE, 1.3, 0.2, 7);
                }
            }
            case "parity_gauntlets" -> {
                WeaponVfx.shock(front, toPlayer, PARITY_CYAN, big ? 0.2 : 0.12, big ? 1.1 : 0.6, big ? 7 : 5);
                Vfx.spark(front, PARITY_WHITE, big ? 1.0 : 0.6);
                if (big) {
                    Vfx.burst(front, PARITY_CYAN, 1.3, 7);
                    WeaponVfx.fling(front, WeaponVfx.Piece.SHARD, PARITY_WHITE, 6, toPlayer, 0.7, 0.3, 0.04, 0.14, 9);
                }
            }
            case "judgment_staff" -> {
                WeaponVfx.stamp(front, WeaponVfx.Seal.VERDICT, VERDICT_GOLD, big ? 0.5 : 0.3, big ? 12 : 8);
                Vfx.spark(front, VERDICT_LIGHT, big ? 0.9 : 0.5);
                if (big) {
                    WeaponVfx.gash(front, VERDICT_LIGHT, reach * 1.5, 90f, 10);
                    WeaponVfx.shock(victim.getLocation().add(0, 0.06, 0), new Vector(0, 1, 0), VERDICT_GOLD, 0.3, 1.5, 8);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /**
     * The wake of the blade through the air: a swing across the striker's front, level but for a lean, from the
     * side the weapon came from to the other, reaching as far as the foe.
     */
    private static void swing(Player player, Location at, boolean fromRight, Color color, int ticks) {
        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        Vector right = look.getCrossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1.0E-4) {
            return;
        }
        right.normalize();
        Vector up = right.getCrossProduct(look).normalize();
        double lean = Math.toRadians(ThreadLocalRandom.current().nextDouble(14.0, 34.0));
        // the side the swing starts on, lifted by the lean: the blade comes down across the body
        Vector start = right.clone().multiply(fromRight ? 1 : -1).multiply(Math.cos(lean)).add(up.clone().multiply(Math.sin(lean)));
        Location pivot = eye.clone().add(0, -0.4, 0);
        double radius = Math.max(1.3, Math.min(2.8, pivot.distance(at) + 0.1));
        WeaponVfx.sweep(pivot, look, start, color, radius, 78, -72, ticks);
    }
}
