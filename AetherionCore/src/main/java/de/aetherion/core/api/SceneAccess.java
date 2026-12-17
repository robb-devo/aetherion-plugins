package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.World;

/**
 * The island's moving scenes and its street lamps (round islelife, 2026-12-17), owned by AetherionCore's
 * {@code world.scene} (the world's own {@code scenes.json}, written by {@code AetherionHub/tools/mainisle/scenes.py}
 * next to {@code decor.json}). Other plugins' people take part through this: AetherionQuests' LifeDirector seats its
 * NPCs in a scene's boat or cart and has its lamplighters light and put out the lamps.
 *
 * <p>Robb, 2026-12-17: "ein boot kommt ab und zu an. npc und ein kran, laden das aus", "an den langen straßen und
 * wegen ... fackeln oder lichter ... npc's, die die vor einbruch der nacht ablaufen, und an machen".
 *
 * <p>Everything is a function of the world's clock (its full time: the day number and the time of day), so a caller
 * never has to be told when something happens: it asks. Nothing is saved.
 */
public interface SceneAccess {

    /**
     * Where seat {@code seat} of scene {@code scene} is right now: the rider's feet and the way it faces (yaw), or null
     * while that seat is not out (the boat lies moored and its crew is ashore, the scene is not watched or unknown).
     */
    Location seat(World world, String scene, int seat);

    /**
     * Lights ({@code lit} true) or puts out the lamp whose light block is at x y z (a lamp of the world's decor), as a
     * lamplighter does. It keeps that state until the next call or until its own hour comes round again (a lamp nobody
     * lit by its hour lights itself: the town is never dark for want of a lamplighter). False: no such lamp.
     */
    boolean lamp(World world, int x, int y, int z, boolean lit);

    /** Whether the lamp whose light block is at x y z burns now (false: no such lamp). */
    boolean lampLit(World world, int x, int y, int z);
}
