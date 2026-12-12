package de.aetherion.fishing;

import java.util.Random;

/**
 * The tug of a rare or legendary fish, before the reel. The fish runs left and right along the track; the angler
 * keeps the line on it by turning the view after it (the window follows the eyes). While the fish is in the window
 * the grip grows, outside it drains: a full grip tires the fish (then the reel on green), an empty one or a fight
 * that drags on tears it free. Pure logic: the controller feeds it the view each tick.
 */
final class Fight {

    enum State {
        RUNNING,
        WON,
        LOST
    }

    private final Minigame.FightShape shape;
    private final int cells;
    private final Random random;
    private int hold;
    private double fish;
    private double target;
    private int rest;
    private double centre;
    private double grip;
    private int ticks;

    Fight(Minigame.FightShape shape, int cells, int extraHold, Random random) {
        this.shape = shape;
        this.cells = Math.max(5, cells);
        this.random = random;
        this.hold = Math.max(2, Math.min(this.cells - 2, shape.holdCells() + Math.max(0, extraHold)));
        this.fish = (this.cells - 1) / 2.0d;
        this.centre = this.fish;
        this.grip = shape.gripStart();
        this.rest = 10;                 // a breath before the first run, so the first tick is never a loss
        this.target = this.fish;
    }

    /**
     * One tick. {@code view} is where the angler looks, -1 (far left of the track) .. 1 (far right), 0 = where they
     * looked when the fish bit.
     */
    State tick(double view) {
        ticks++;
        double v = Double.isNaN(view) ? 0.0d : Math.max(-1.0d, Math.min(1.0d, view));
        centre = (cells - 1) / 2.0d * (1.0d + v);
        if (rest > 0) {
            rest--;
            if (rest == 0) {
                target = nextTarget();
            }
        } else {
            double step = Math.min(shape.speed(), Math.abs(target - fish));
            fish += Math.signum(target - fish) * step;
            if (Math.abs(target - fish) < 0.01d) {
                rest = Math.max(1, shape.restTicks() + random.nextInt(Math.max(1, shape.restTicks() + 1)));
            }
        }
        grip += on() ? 1.0d / shape.winTicks() : -1.0d / shape.drainTicks();
        if (grip >= 1.0d) {
            grip = 1.0d;
            return State.WON;
        }
        if (grip <= 0.0d) {
            grip = 0.0d;
            return State.LOST;
        }
        return ticks >= shape.maxTicks() ? State.LOST : State.RUNNING;
    }

    /** A run always crosses a good part of the track: the next stop is at least a third of it away. */
    private double nextTarget() {
        int lo = 1;
        int hi = cells - 2;
        for (int tries = 0; tries < 12; tries++) {
            int pick = lo + random.nextInt(hi - lo + 1);
            if (Math.abs(pick - fish) >= cells / 3.0d) {
                return pick;
            }
        }
        return fish < cells / 2.0d ? hi : lo;
    }

    int fishCell() {
        return Math.max(0, Math.min(cells - 1, (int) Math.round(fish)));
    }

    int holdFrom() {
        return Math.max(0, Math.min(cells - hold, (int) Math.round(centre - (hold - 1) / 2.0d)));
    }

    int holdSize() {
        return hold;
    }

    boolean on() {
        int cell = fishCell();
        return cell >= holdFrom() && cell < holdFrom() + hold;
    }

    double grip() {
        return grip;
    }

    int ticks() {
        return ticks;
    }

    /**
     * Where the angler looks on the track: the turn of the head since the bite, {@code degrees} wide for the whole
     * track. Turning right moves the window right.
     */
    static double view(float yawAtBite, float yawNow, double degrees) {
        double delta = (yawNow - yawAtBite) % 360.0d;
        if (delta > 180.0d) {
            delta -= 360.0d;
        } else if (delta < -180.0d) {
            delta += 360.0d;
        }
        return Math.max(-1.0d, Math.min(1.0d, delta / (Math.max(1.0d, degrees) / 2.0d)));
    }
}
