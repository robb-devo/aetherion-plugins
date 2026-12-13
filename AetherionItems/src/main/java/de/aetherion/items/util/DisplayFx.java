package de.aetherion.items.util;

import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;

/** Display and colour helpers the weapon effects share (they used to keep one private copy each). */
public final class DisplayFx {

    private DisplayFx() {
    }

    /** Glides {@code display} to {@code transformation} over {@code ticks}, starting now. Does nothing once it is gone. */
    public static void ease(Display display, Transformation transformation, int ticks) {
        if (display == null || !display.isValid()) {
            return;
        }
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(transformation);
    }

    /** {@code a} blended toward {@code b} by {@code t} (clamped to 0..1); each channel is truncated, not rounded. */
    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return Color.fromRGB(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t)
        );
    }
}
