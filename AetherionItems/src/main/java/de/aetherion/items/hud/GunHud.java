package de.aetherion.items.hud;

import de.aetherion.items.gun.GunService;

import org.bukkit.entity.Player;

/**
 * The Lullbreaker's sights, drawn round the crosshair on the carrier like the swing ring (tools/gen_carrier.py,
 * CP_GUN: the art and its order).
 *
 * <ul>
 *   <li>At the hip: the scatter ring, as wide as the shot spreads; dim while the pump is on its way.</li>
 *   <li>At the eye: four ticks that close on the crosshair while the player stands still, and lock (gold) when the
 *       shot is a sure crit. They jump back out after every shot and stay out until the bolt is home.</li>
 *   <li>Right of the crosshair: the cylinder with its six chambers, lit where a round is left; during the reload a
 *       ring runs round it and the chambers fill one by one. Red when it is empty.</li>
 *   <li>The hit mark for a few ticks after a shot that found a foe: white, gold for a crit or a head, red for a
 *       kill.</li>
 * </ul>
 */
final class GunHud {

    private static final int GUN = 0xEA50;
    private static final int HIP = GUN;
    private static final int AIM = GUN + 1;          // + 0..4 closing, + 5 the lock
    private static final int CYLINDER = GUN + 7;
    private static final int ROUNDS = GUN + 7;       // + 1..6 loaded chambers
    private static final int HIT = GUN + 14;
    static final int LAST = HIT;

    private static final int RETICLE_SIZE = 30;
    private static final int CYLINDER_SIZE = 16;
    private static final int HIT_SIZE = 14;
    /** The cylinder's box, from the crosshair: right of it and a little below. */
    private static final int CYLINDER_X = 19;
    private static final int CYLINDER_Y = 5;

    private GunHud() {
    }

    /** Draws the sights of a player who holds the gun; true while something of them moves (repaint next tick). */
    static boolean paint(HudPen pen, Player player) {
        GunService.View v = GunService.view(player);
        if (v == null) {
            return false;
        }
        int r = -RETICLE_SIZE / 2;
        if (!v.reloading()) {
            if (v.aiming()) {
                int tint = v.locked() ? PanelPalette.FOCUS_HOT : v.aimFrame() == 0 && !v.ready() ? PanelPalette.STRIP_TRACK
                        : PanelPalette.DEF;
                pen.at(r).glyph(AIM + v.aimFrame(), RETICLE_SIZE + 1, PanelPalette.focus(r, tint));
            } else {
                pen.at(r).glyph(HIP, RETICLE_SIZE + 1,
                        PanelPalette.focus(r, v.ready() ? PanelPalette.WHITE : PanelPalette.STRIP_TRACK));
            }
        }
        boolean empty = v.rounds() <= 0 && !v.reloading();
        pen.at(CYLINDER_X).glyph(CYLINDER, CYLINDER_SIZE + 1,
                PanelPalette.focus(CYLINDER_Y, empty ? PanelPalette.DENY : PanelPalette.WHITE));
        int rounds = Math.max(0, Math.min(6, v.rounds()));
        if (rounds > 0) {
            pen.at(CYLINDER_X).glyph(ROUNDS + rounds, CYLINDER_SIZE + 1, PanelPalette.focus(CYLINDER_Y, PanelPalette.DEF));
        }
        if (v.reloading()) {
            // the swing ring's arc is two pixels wider than the cylinder: it runs round it
            int x = CYLINDER_X - (HudPen.SWING_SIZE - CYLINDER_SIZE) / 2;
            int y = CYLINDER_Y - (HudPen.SWING_SIZE - CYLINDER_SIZE) / 2;
            pen.at(x).swing(v.reloadEighths(), PanelPalette.focus(y, PanelPalette.FOCUS_HOT));
        }
        if (v.hit() > 0) {
            int h = -HIT_SIZE / 2;
            int tint = v.hit() == 3 ? PanelPalette.DENY : v.hit() == 2 ? PanelPalette.FOCUS_HOT : PanelPalette.WHITE;
            pen.at(h).glyph(HIT, HIT_SIZE + 1, PanelPalette.focus(h, tint));
        }
        return v.aiming() || v.reloading() || v.hit() > 0 || !v.ready();
    }
}
