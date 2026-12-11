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
 * ({@link HitFeedback}); the boss weapons of the Borderlands and of the Exile each have a strike of their own, in
 * two sizes: the plain charged hit and the big one (heavy, dash, aerial, finisher, riposte).
 *
 * <ul>
 * <li>Bridged Axe: a gold cut, and on a big hit the wake of the axe through the air and the toll's coins struck out
 *     of the foe.</li>
 * <li>Warped Blade: a teal cut that sheds spores; a big hit pops a spore pod on the foe.</li>
 * <li>Gravwell Cleaver: a violet cut that pulls the air into it; a big hit leaves a small well that falls shut.</li>
 * <li>Parity Gauntlets: no cut, fists: an impact ring thrown back at the striker and splinters of light.</li>
 * <li>Judgment Staff: the seal stamped where the staff lands; a big hit splits the foe with a line of light and
 *     rings the floor under it.</li>
 * <li>Meteor Mace: a molten impact that spits embers; a big hit cracks the floor under the foe.</li>
 * <li>Stormcaller Maul: a cyan impact with a spark; a big hit calls a short bolt down into the foe.</li>
 * <li>Seraphine Needle: a gold stitch through the foe; a big hit sews a cross and breaks off porcelain.</li>
 * <li>Vesper Bell: the toll rings out of the foe; a big hit rings the floor and lifts motes of light.</li>
 * <li>Helios Solstice: a white-gold cut; a big hit stamps the cyan sun ring and throws sparks of the sun.</li>
 * <li>Cataclysm Rod: a small star bursts on the foe; a big hit rings it in violet.</li>
 * <li>Cyclone Rod: a gust whirls on the foe; a big hit winds a small whirl round it.</li>
 * <li>Echo Blade: a steel cut and, a moment later, its violet echo; a big hit leaves a ring of the echo.</li>
 * <li>Worldbite: two cuts closing like a jaw; a big hit pulls the air into a maw that falls shut.</li>
 * <li>World Splitter: a cut straight down; a big hit splits the floor under the foe.</li>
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
    private static final Color METEOR_EMBER = Color.fromRGB(255, 130, 30);
    private static final Color METEOR_MOLTEN = Color.fromRGB(255, 205, 90);
    private static final Color STORM_CYAN = Color.fromRGB(120, 215, 255);
    private static final Color STORM_WHITE = Color.fromRGB(235, 250, 255);
    private static final Color NEEDLE_GOLD = Color.fromRGB(235, 192, 92);
    private static final Color NEEDLE_PORCELAIN = Color.fromRGB(242, 236, 226);
    private static final Color BELL_BRONZE = Color.fromRGB(214, 160, 76);
    private static final Color BELL_PALE = Color.fromRGB(255, 238, 196);
    private static final Color SUN_WHITE = Color.fromRGB(255, 244, 210);
    private static final Color SUN_GOLD = Color.fromRGB(255, 200, 80);
    private static final Color SUN_CYAN = Color.fromRGB(96, 222, 255);
    private static final Color STAR_HOT = Color.fromRGB(255, 240, 210);
    private static final Color STAR_FIRE = Color.fromRGB(255, 112, 34);
    private static final Color STAR_VIOLET = Color.fromRGB(164, 70, 255);
    private static final Color WIND_TEAL = Color.fromRGB(122, 232, 212);
    private static final Color WIND_PALE = Color.fromRGB(222, 255, 250);
    private static final Color ECHO_STEEL = Color.fromRGB(208, 212, 228);
    private static final Color ECHO_GHOST = Color.fromRGB(216, 184, 255);
    private static final Color BITE_ENAMEL = Color.fromRGB(242, 232, 212);
    private static final Color BITE_CYAN = Color.fromRGB(92, 232, 232);
    private static final Color BITE_VOID = Color.fromRGB(70, 40, 110);
    private static final Color SPLIT_VOID = Color.fromRGB(132, 70, 220);
    private static final Color SPLIT_GOLD = Color.fromRGB(255, 205, 92);
    private static final Vector UP = new Vector(0, 1, 0);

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
            case "meteor_mace" -> {
                WeaponVfx.shock(front, toPlayer, METEOR_EMBER, 0.2, big ? 1.2 : 0.8, big ? 8 : 6);
                WeaponVfx.fling(front, WeaponVfx.Piece.EMBER, METEOR_MOLTEN, big ? 6 : 3, toPlayer, 0.7, 0.28, 0.06, 0.16, 12);
                if (big) {
                    Vfx.burst(front, METEOR_MOLTEN, 1.4, 7);
                    WeaponVfx.crack(victim.getLocation().add(0, 0.05, 0), METEOR_EMBER, 1.3, 24);
                }
            }
            case "stormcaller_maul" -> {
                WeaponVfx.shock(front, toPlayer, STORM_CYAN, 0.15, big ? 1.1 : 0.7, big ? 7 : 5);
                Vfx.spark(front, STORM_WHITE, big ? 1.0 : 0.7);
                if (big) {
                    Vfx.bolt(front.clone().add(0, 4.5, 0), front, STORM_WHITE, 6);
                    WeaponVfx.shock(victim.getLocation().add(0, 0.06, 0), UP, STORM_CYAN, 0.3, 1.6, 8);
                    WeaponVfx.fling(front, WeaponVfx.Piece.SPARK, STORM_CYAN, 4, UP, 0.8, 0.3, 0.03, 0.14, 8);
                }
            }
            case "seraphine_needle" -> {
                // a stitch: a thin gold thread run through the foe, and the knot where it went in
                Vector side = toPlayer.getCrossProduct(UP);
                if (side.lengthSquared() < 1.0E-4) {
                    side = new Vector(1, 0, 0);
                }
                side.normalize().multiply(fromRight ? 0.45 : -0.45);
                WeaponVfx.trail(front.clone().add(side).add(0, 0.25, 0), front.clone().subtract(side).add(0, -0.25, 0),
                        NEEDLE_GOLD, 0.06, big ? 10 : 8);
                WeaponVfx.stamp(front, WeaponVfx.Seal.RING, NEEDLE_GOLD, big ? 0.35 : 0.22, big ? 10 : 8);
                if (big) {
                    swing(player, at, fromRight, NEEDLE_PORCELAIN, 4);
                    WeaponVfx.trail(front.clone().add(side).add(0, -0.25, 0), front.clone().subtract(side).add(0, 0.25, 0),
                            NEEDLE_GOLD, 0.06, 10);
                    WeaponVfx.fling(front, WeaponVfx.Piece.SHARD, NEEDLE_PORCELAIN, 4, toPlayer, 0.6, 0.24, 0.06, 0.13, 10);
                }
            }
            case "vesper_bell" -> {
                WeaponVfx.shock(front, toPlayer, BELL_BRONZE, 0.15, big ? 1.2 : 0.8, big ? 9 : 7);
                WeaponVfx.stamp(front, WeaponVfx.Seal.WAVE, BELL_PALE, big ? 0.45 : 0.3, 9);
                if (big) {
                    WeaponVfx.seal(victim.getLocation().add(0, 0.06, 0), UP, WeaponVfx.Seal.RING, BELL_BRONZE, 0.3, 1.8, 10);
                    WeaponVfx.drift(front, WeaponVfx.Piece.MOTE, BELL_PALE, 4, 0.3, new Vector(0, 0.8, 0), 0.12, 18);
                }
            }
            case "helios_solstice" -> {
                WeaponVfx.gash(front, SUN_WHITE, big ? reach * 1.35 : reach, roll, big ? 10 : 8);
                Vfx.spark(front, SUN_GOLD, big ? 0.9 : 0.6);
                if (big) {
                    swing(player, at, fromRight, SUN_GOLD, 4);
                    WeaponVfx.stamp(front, WeaponVfx.Seal.RING, SUN_CYAN, 0.5, 10);
                    WeaponVfx.fling(front, WeaponVfx.Piece.EMBER, SUN_GOLD, 4, toPlayer, 0.7, 0.26, 0.04, 0.14, 10);
                }
            }
            case "cataclysm_rod" -> {
                Vfx.burst(front, STAR_HOT, big ? 1.2 : 0.8, big ? 7 : 6);
                WeaponVfx.fling(front, WeaponVfx.Piece.EMBER, STAR_FIRE, big ? 5 : 3, toPlayer, 0.8, 0.26, 0.04, 0.14, 10);
                if (big) {
                    WeaponVfx.shock(front, toPlayer, STAR_VIOLET, 0.2, 1.3, 8);
                    WeaponVfx.fling(front, WeaponVfx.Piece.SPARK, STAR_HOT, 3, UP, 1.0, 0.3, 0.0, 0.12, 8);
                }
            }
            case "cyclone_rod" -> {
                WeaponVfx.seal(front, toPlayer, WeaponVfx.Seal.SWIRL, WIND_TEAL, 0.2, big ? 1.1 : 0.8, big ? 8 : 7);
                WeaponVfx.fling(front, WeaponVfx.Piece.MOTE, WIND_PALE, big ? 4 : 2, toPlayer, 0.9, 0.3, -0.01, 0.12, 9);
                if (big) {
                    swing(player, at, fromRight, WIND_TEAL, 4);
                    Vfx.spiral(victim.getLocation(), WIND_PALE, 0.8, victim.getHeight() + 0.4, 10, 3);
                }
            }
            case "echo_blade" -> {
                WeaponVfx.gash(front, ECHO_STEEL, big ? reach * 1.3 : reach, roll, big ? 10 : 8);
                // the echo: the same cut again a moment later, a hair off, in the ghost's violet
                Location echo = front.clone().add(0, 0.12, 0);
                float echoRoll = roll + (fromRight ? 12f : -12f);
                double echoReach = big ? reach * 1.2 : reach * 0.9;
                org.bukkit.Bukkit.getScheduler().runTaskLater(items,
                        () -> WeaponVfx.gash(echo, ECHO_GHOST, echoReach, echoRoll, 9), 3L);
                if (big) {
                    swing(player, at, fromRight, ECHO_GHOST, 5);
                    WeaponVfx.stamp(front, WeaponVfx.Seal.RING, ECHO_GHOST, 0.45, 12);
                    WeaponVfx.drift(front, WeaponVfx.Piece.MOTE, ECHO_GHOST, 3, 0.3, new Vector(0, 0.5, 0), 0.11, 16);
                }
            }
            case "worldbite" -> {
                // a jaw: two cuts closing on the foe, the upper falling, the lower rising
                WeaponVfx.gash(front.clone().add(0, 0.22, 0), BITE_ENAMEL, big ? reach * 1.2 : reach * 0.95, 18f, big ? 10 : 8);
                WeaponVfx.gash(front.clone().add(0, -0.22, 0), BITE_ENAMEL, big ? reach * 1.2 : reach * 0.95, -18f, big ? 10 : 8);
                Vfx.spark(front, BITE_CYAN, big ? 0.8 : 0.5);
                if (big) {
                    WeaponVfx.seal(front, toPlayer, WeaponVfx.Seal.SWIRL, BITE_VOID, 1.2, 0.15, 8);
                    WeaponVfx.converge(front, WeaponVfx.Piece.MOTE, BITE_CYAN, 5, 1.4, 0.14, 6);
                }
            }
            case "world_splitter" -> {
                WeaponVfx.gash(front, SPLIT_VOID, big ? reach * 1.5 : reach * 1.1, 90f, big ? 11 : 8);
                Vfx.spark(front, SPLIT_GOLD, big ? 0.8 : 0.5);
                if (big) {
                    swing(player, at, fromRight, SPLIT_GOLD, 5);
                    WeaponVfx.crack(victim.getLocation().add(0, 0.05, 0), SPLIT_VOID, 1.4, 26);
                    WeaponVfx.fling(front, WeaponVfx.Piece.SHARD, SPLIT_GOLD, 4, UP, 0.6, 0.26, 0.06, 0.13, 10);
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
