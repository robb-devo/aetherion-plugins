package de.aetherion.foraging;

import de.aetherion.core.api.ActionBarLane;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Fell loop feedback: telegraph (glow + knock) → aim (line + gold ring, see {@link FellAim}) →
 * hit (Clean / Perfect / Rough) → the tree falls ({@link TreeFall}) → tally after the thud.
 * Everything is small and local; the tree coming down is the spectacle.
 */
final class ForagingFx {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private ForagingFx() {
    }

    /** Fell-mark spark while chopping — keep subtle. Teaching sparks live at the lumberjack. */
    static void spark(Location at) {
        World world = at.getWorld();
        if (world == null) {
            return;
        }
        Location center = at.clone().add(0.5, 0.35, 0.5);
        de.aetherion.core.api.Vfx.puff(center, Particle.HAPPY_VILLAGER, 2, Math.max(0.16, 0.16), null);
        de.aetherion.core.api.Vfx.puff(center, Particle.COMPOSTER, 1, Math.max(0.12, 0.12), null);
    }

    static void start(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_WOOD_HIT, 0.6f, 1.15f);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.35f, 1.5f);
    }

    /** Telegraph: knock + a small glow on the marked trunk so the eye goes there. */
    static void start(Player player, Location fellAt) {
        start(player);
        if (fellAt != null && fellAt.getWorld() != null) {
            Location center = fellAt.clone().add(0.5, 0.35, 0.5);
            player.spawnParticle(Particle.HAPPY_VILLAGER, center, 5, 0.22, 0.25, 0.22, 0.0);
            player.spawnParticle(Particle.COMPOSTER, center, 3, 0.18, 0.2, 0.18, 0.0);
        }
    }

    /** A soft creak (tutorial beats). */
    static void creak(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_WOOD_HIT, 0.45f, 0.65f);
    }

    /** Fail telegraph — the aim time is running out. One soft, low knock per fell. */
    static void slip(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.45f, 0.7f);
    }

    static void success(Player player, Location at) {
        ActionBarLane.show(player, Component.text("Clean fell.", NamedTextColor.GREEN));
        impact(player, at);
    }

    /** Sound + chips of the cut itself (no text) — shared by every success path. */
    private static void impact(Player player, Location at) {
        player.playSound(player.getLocation(), Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.4f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_WOOD_BREAK, 0.85f, 0.75f);
        if (at != null && at.getWorld() != null) {
            Location center = at.clone().add(0.5, 0.5, 0.5);
            de.aetherion.core.api.Vfx.puff(center, Particle.CRIT, 14, Math.max(0.3, 0.3), null);
            de.aetherion.core.api.Vfx.puff(center, Particle.BLOCK, 18, Math.max(0.35, 0.35), Material.OAK_LOG.createBlockData());
        }
    }

    static void success(Player player, Location at, boolean perfect, int streak) {
        // One result line — no "Clean fell." flash before "Perfect fell.".
        impact(player, at);
        ActionBarLane.show(player, LEGACY.deserialize(word(perfect) + ForagingStrike.streakTag(streak)));
        if (perfect) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6f, 2.0f);
            player.playSound(player.getLocation(), Sound.ITEM_AXE_STRIP, 0.7f, 1.2f);
            if (at != null && at.getWorld() != null) {
                de.aetherion.core.api.Vfx.puff(at.clone().add(0.5, 0.8, 0.5), Particle.WAX_ON, 10, Math.max(0.3, 0.3), null);
            }
        }
    }

    /** Rough fell: the tree comes down anyway; the line says why and how a clean one works. */
    static void rough(Player player, Location at, String reason) {
        impact(player, at);
        boolean slow = "too slow".equals(reason);
        ActionBarLane.show(player, LEGACY.deserialize(slow
                ? de.aetherion.core.exile.Say.t(player,
                        "§eRough fell §8· §7too slow, it twisted its own way §8· §7hit again while the line is §agreen",
                        "§eGrober Fall §8· §7zu langsam, er hat sich selbst gedreht §8· §7schlag zu, solange die Linie §agrün§7 ist")
                : de.aetherion.core.exile.Say.t(player,
                        "§eRough fell §8· §7it hung up on something §8· §7aim where the line stays §agreen",
                        "§eGrober Fall §8· §7er ist hängen geblieben §8· §7ziel dorthin, wo die Linie §agrün§7 bleibt")));
    }

    static String word(boolean perfect) {
        return perfect ? "§6Perfect fell." : "§aClean fell.";
    }

    static void miss(Player player) {
        ActionBarLane.show(player, Component.text("Missed the fell.", NamedTextColor.RED));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.55f, 0.55f);
    }

    /** Readable fail: why, what it cost, and that other trees are fine. */
    static void miss(Player player, String reason, int lostStreak, long cooldownSeconds) {
        StringBuilder line = new StringBuilder("§cMissed the fell §8· §7").append(reason);
        if (lostStreak >= 2) {
            line.append(" §8· §7streak §e✦").append(lostStreak).append(" §7lost");
        }
        line.append(" §8· §7trunk cools ").append(cooldownSeconds).append('s');
        ActionBarLane.show(player, LEGACY.deserialize(line.toString()));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.55f, 0.55f);
        player.playSound(player.getLocation(), Sound.BLOCK_WOOD_HIT, 0.5f, 0.5f);
    }

    /** Reward beat once the canopy is down. */
    static void tally(Player player, String line) {
        ActionBarLane.show(player, LEGACY.deserialize(line));
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.45f, 0.9f);
    }
}
