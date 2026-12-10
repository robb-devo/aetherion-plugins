package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.BossEngine;

import org.bukkit.Location;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The rite at the altar, before the boss is there: the ten seconds between the vial and the body. Until now this
 * was a show of its own in AetherionItems (scaled vanilla blocks) that knew nothing of the boss's arrival, so an
 * entrance looked "teils überarbeitet" (Robb): an old rite, then a new body. Now each boss's kit builds its own
 * set here, out of the same modelled props its arrival, its attacks and its death use, and the arrival takes that
 * set over where the rite leaves it ({@link #take}): one entrance from the first second to the first blow.
 */
public final class RitePrelude {

    private static final List<RitePrelude> LIVE = new ArrayList<>();
    /** Ticks a set waits for its boss after the rite has run out before it takes itself down. */
    private static final int GRACE = 60;

    private final Stage stage;
    private final Location at;
    private final int total;
    private BukkitTask task;
    private int t;

    private RitePrelude(Stage stage, Location at, int total) {
        this.stage = stage;
        this.at = at;
        this.total = total;
    }

    /**
     * Starts the rite of this boss on {@code at} (the top of the altar), {@code ticks} long.
     *
     * @return a handle that stops it early (the caller left), or null when this boss has no rite of its own
     */
    public static Runnable start(BossEngine plugin, String bossId, Location at, int ticks) {
        if (plugin == null || bossId == null || at == null || at.getWorld() == null) {
            return null;
        }
        Stage stage = new Stage(plugin.getKeys(), UUID.randomUUID());
        Location spot = at.clone();
        spot.setYaw(0f);
        spot.setPitch(0f);
        int total = Math.max(40, ticks);
        Stage.Anim show = switch (bossId.toLowerCase(Locale.ROOT)) {
            case "hollow_lurker" -> LurkerKit.rite(stage, spot, total);
            case "bridge_troll" -> TrollKit.rite(stage, spot, total);
            case "mcnugget" -> NuggetKit.rite(stage, spot, total);
            case "skuldugery" -> SkullKit.rite(stage, spot, total);
            default -> null;
        };
        if (show == null) {
            // no altar rite of that name: the five boss sites of the Exile have theirs
            return ExileRites.start(plugin, bossId, at, ticks);
        }
        RitePrelude prelude = new RitePrelude(stage, spot, total);
        stage.play(show);
        LIVE.add(prelude);
        prelude.task = plugin.getServer().getScheduler().runTaskTimer(plugin, prelude::tick, 1L, 1L);
        return prelude::stop;
    }

    private void tick() {
        t++;
        try {
            stage.tick();
        } catch (RuntimeException broken) {
            stop();
            return;
        }
        if (t > total + GRACE) {
            stop();
        }
    }

    private void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        stage.clear();
        LIVE.remove(this);
    }

    /**
     * The boss has arrived on {@code at}: the rite that stood there is taken down this very tick, and the arrival
     * puts up the same set in the state the rite left it. True when there was one (the arrival then skips its own
     * short build-up).
     */
    static boolean take(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        for (RitePrelude prelude : new ArrayList<>(LIVE)) {
            if (prelude.at.getWorld() == at.getWorld() && prelude.at.distanceSquared(at) < 16.0) {
                prelude.stop();
                return true;
            }
        }
        return false;
    }

    /** Plugin disable: nothing of a rite stays in the world. */
    public static void stopAll() {
        for (RitePrelude prelude : new ArrayList<>(LIVE)) {
            prelude.stop();
        }
    }
}
