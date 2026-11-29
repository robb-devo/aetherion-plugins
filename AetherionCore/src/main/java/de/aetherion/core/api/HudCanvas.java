package de.aetherion.core.api;

import org.bukkit.entity.Player;

/**
 * The pack-drawn HUD (AetherionItems' carrier: status frame, compass, and since 2026-11-29 the cards under the
 * compass and the focus element under the crosshair).
 *
 * <p>{@link HudTop} and {@link HudFocus} only keep what each player should see. Whether the pack can draw it, and
 * when it gets drawn, is the painter's: AetherionItems registers one. Without a painter (Items off, classic HUD,
 * spectators) both fall back to plain boss bars, so nothing a plugin reports is ever lost.
 */
public final class HudCanvas {

    /** Implemented by the HUD painter (AetherionItems). */
    public interface Painter {
        /** Redraw this player's HUD now (it sends nothing when the picture did not change). */
        void repaint(Player player);

        /** True while this player's carrier is up and the pack draws cards and the focus element for them. */
        boolean draws(Player player);
    }

    private static volatile Painter painter;
    /** A repaint asked for while one runs (the carrier being created) is dropped: the next paint has it. */
    private static boolean painting;

    private HudCanvas() {
    }

    public static void register(Painter owner) {
        painter = owner;
    }

    public static void unregister(Painter owner) {
        if (painter == owner) {
            painter = null;
        }
    }

    /** True when the pack draws cards and the focus element for {@code player}. */
    public static boolean draws(Player player) {
        Painter owner = painter;
        if (owner == null || player == null) {
            return false;
        }
        try {
            return owner.draws(player);
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Ask the painter to redraw now (cards or focus changed). */
    static void repaint(Player player) {
        Painter owner = painter;
        if (owner == null || player == null || painting || !org.bukkit.Bukkit.isPrimaryThread()) {
            return;
        }
        painting = true;
        try {
            owner.repaint(player);
        } catch (RuntimeException | LinkageError ignored) {
            // A broken HUD must not take the caller's loop down with it.
        } finally {
            painting = false;
        }
    }

    /** The painter brackets its own paint with this, so a repaint asked for inside it is not run twice. */
    public static boolean beginPaint() {
        if (painting) {
            return false;
        }
        painting = true;
        return true;
    }

    public static void endPaint() {
        painting = false;
    }
}
