package de.aetherion.core.api;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A plan for the compass's minimap where no map can be painted ahead (2026-12-17, the Deep: its rooms are shuffled
 * for every run, Robb: "die map oben rechts, wäre auch stark, wenn die funktioniert"). A plugin hands over flat boxes
 * on the world's x and z, each in one of a few paints, and the HUD (Items {@code RadarHud}) lays them into the compass
 * at the plan's own scale, turned with the view like a painted sheet. A painted sheet of the place wins over a plan.
 *
 * <p>One source per plugin. It is asked on every paint of the HUD, so it answers from what it holds (no world access).
 * A player it has no plan for gets null.
 */
public final class HudMap {

    /** How a box looks: the pack's swatches (gen_minimap.py SWATCHES), in this order. */
    public enum Paint {
        /** A room nobody has opened yet. */
        DARK,
        /** A room whose door stands open: the way on. */
        OPEN,
        /** A room that is fighting now. */
        FIGHT,
        /** A room that is done. */
        CLEARED,
        /** The guardian's hall before the boss, until it is cleared. */
        WARDEN,
        /** The boss's arena, until the boss is down. */
        BOSS,
        /** The way out. */
        EXIT,
        /** A passage that stands open. */
        PATH,
        /** A passage that is still shut. */
        PATH_DARK,
        /** A small mark over a room (a secret that is still hidden). */
        MARK;

        /** Paths lie under the rooms, marks over them; a box is drawn with its layer. */
        public int layer() {
            return switch (this) {
                case PATH, PATH_DARK -> 0;
                case MARK -> 2;
                default -> 1;
            };
        }
    }

    /** A box on the world's x and z in blocks (min inclusive, max exclusive) and its paint. */
    public record Box(double minX, double minZ, double maxX, double maxZ, Paint paint) {
    }

    /** {@code blocksPerPx}: how many blocks one pixel of the compass spans (a painted sheet has 2). */
    public record Plan(int blocksPerPx, List<Box> boxes) {
    }

    /** What a plugin answers for a player: the plan, or null when it has none for them. */
    public interface Source {
        Plan plan(Player player);
    }

    private static final Map<String, Source> SOURCES = new ConcurrentHashMap<>();

    private HudMap() {
    }

    /** Registers (or replaces) the source of {@code owner}. */
    public static void source(String owner, Source source) {
        if (owner == null) {
            return;
        }
        if (source == null) {
            SOURCES.remove(owner);
        } else {
            SOURCES.put(owner, source);
        }
    }

    public static void remove(String owner) {
        if (owner != null) {
            SOURCES.remove(owner);
        }
    }

    /** The first plan a source has for this player, or null. */
    public static Plan of(Player player) {
        if (player == null || SOURCES.isEmpty()) {
            return null;
        }
        for (Source source : SOURCES.values()) {
            try {
                Plan plan = source.plan(player);
                if (plan != null && plan.blocksPerPx() > 0 && plan.boxes() != null && !plan.boxes().isEmpty()) {
                    return plan;
                }
            } catch (RuntimeException ignored) {
                // a source that fails draws nothing this time
            }
        }
        return null;
    }
}
