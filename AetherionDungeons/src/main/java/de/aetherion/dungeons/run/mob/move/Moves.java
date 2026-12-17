package de.aetherion.dungeons.run.mob.move;

import de.aetherion.dungeons.run.mob.Move;

import java.util.Map;
import java.util.Set;

/** The moves by the name floors.yml gives them. A new move is a small class and one line here. */
public final class Moves {

    private static final Map<String, Move> ALL = Map.ofEntries(
            Map.entry("lunge", new Lunge()),
            Map.entry("pack_leap", new PackLeap()),
            Map.entry("hook_drag", new HookDrag()),
            Map.entry("slam", new Slam()),
            Map.entry("hush", new Hush()),
            Map.entry("spear_thrust", new SpearThrust()),
            Map.entry("icicle", new Icicle()),
            Map.entry("ice_shield", new IceShield()),
            Map.entry("frost_ring", new FrostRing()),
            Map.entry("flurry", new Flurry()),
            Map.entry("rush_burst", new RushBurst()),
            Map.entry("ember_lance", new EmberLance()),
            Map.entry("halberd_sweep", new HalberdSweep()),
            Map.entry("banner", new Banner()));

    private Moves() {
    }

    public static Move of(String id) {
        return ALL.get(id);
    }

    public static Set<String> ids() {
        return ALL.keySet();
    }
}
