package de.aetherion.items.gun;

import org.bukkit.entity.Player;

import java.lang.reflect.Method;

/**
 * The zoom of the aim. The client widens or narrows its field of view by the ratio of the player's movement speed
 * to the "walking speed" of their abilities: factor = (speed / walking + 1) / 2. The walking speed moves nobody
 * (the attribute does), so it is free to say how near the world should be: HealthListener already keeps the two in
 * step so that fast players get no fish eye; the aim sets them apart on purpose.
 *
 * <p>A factor below one half needs a negative walking speed, which the client takes; it clamps the factor to
 * 0.1 .. 1.5 and scales the whole effect by the player's own "FOV Effects" setting.
 */
final class GunZoom {

    private static Method getHandle;
    private static Method getAbilities;
    private static Method setWalking;
    private static Method getWalking;
    private static Method update;
    private static boolean broken;

    private GunZoom() {
    }

    /** The walking speed that shows the world {@code zoom} times nearer to a player moving at {@code attribute}. */
    static float walkingSpeed(double attribute, double zoom) {
        double ratio = 2.0 / Math.max(1.0, zoom) - 1.0;          // speed / walking for a factor of 1 / zoom
        if (Math.abs(ratio) < 0.001) {
            ratio = 0.001;                                       // zoom 2: the walking speed would be endless
        }
        return (float) (attribute / ratio);
    }

    /** What the client makes of the two numbers (before its clamp and the player's setting). */
    static double factor(double attribute, double walking) {
        return (attribute / walking + 1.0) / 2.0;
    }

    /** Sets the abilities' walking speed and tells the client; false when this server has no such handle. */
    static boolean set(Player player, float walking) {
        if (broken) {
            return false;
        }
        try {
            Object abilities = abilities(player);
            Object now = getWalking.invoke(abilities);
            if (now instanceof Float f && Math.abs(f - walking) < 1.0E-5f) {
                return true;
            }
            setWalking.invoke(abilities, walking);
            update.invoke(getHandle.invoke(player));
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            broken = true;
            return false;
        }
    }

    private static Object abilities(Player player) throws ReflectiveOperationException {
        if (getHandle == null) {
            Method handle = player.getClass().getMethod("getHandle");
            Object nms = handle.invoke(player);
            Method abilitiesOf = nms.getClass().getMethod("getAbilities");
            Object abilities = abilitiesOf.invoke(nms);
            setWalking = abilities.getClass().getMethod("setWalkingSpeed", float.class);
            getWalking = abilities.getClass().getMethod("getWalkingSpeed");
            update = nms.getClass().getMethod("onUpdateAbilities");
            getAbilities = abilitiesOf;
            getHandle = handle;
        }
        return getAbilities.invoke(getHandle.invoke(player));
    }
}
