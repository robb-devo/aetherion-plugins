package de.aetherion.fishing;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One live cast. Package code drives the phases; {@link CastHooks} may reshape the strike bar
 * (narrower window, faster marker, wider gold cell) and park per-cast data in {@link #tag()}.
 */
public final class CastSession {

    enum Phase {
        WAIT,
        APPROACH,
        /** A rare or legendary fish pulls: the angler follows it with the eyes until it tires. */
        FIGHT,
        STRIKE
    }

    /** How hard the fish on the line pulls: none (one clean reel), a heavy fish, a giant. */
    public enum Pull {
        NONE,
        HEAVY,
        GIANT
    }

    final UUID hookId;
    final LureSchool school;
    Phase phase = Phase.WAIT;
    int ticks;
    int approachTicks;
    int approachLimit;
    int strikeTicks;
    int strikeLimit;
    int marker;
    int zoneStart;
    int zoneSize;
    int direction = 1;
    boolean enteredZone;
    boolean resolved;
    boolean schoolSpawned;
    /** True until the bobber has settled in water — no minigame on land/players. */
    boolean waitingForWater = true;
    int waitTotal;
    int waitLeft;
    int lastRemaining;
    /** Approach telegraph fired ("ready…") — plays its cue once. */
    boolean readyCued;
    /** Fail telegraph fired ("slipping") — the fish is about to let go; cue plays once. */
    boolean slipCued;
    /** HUD suffix from the hooks, refreshed while waiting. */
    String hudTag;
    /** The water is shut for this angler (the isle's gates): the tag to show; nothing bites while it is set. */
    String shut;
    /** Gold cells in the middle of the window (1 normally). */
    private int perfectWidth = 1;
    /** Marker moves 2 cells every 3 ticks instead of 1 every 2. */
    private boolean fastMarker;
    private Object tag;
    /** The float dips without a bite when the wait has this many ticks left (latest first). */
    int[] nibbles = new int[0];
    int nibbleIndex;
    /** Ticks since the last nibble (large when there was none). */
    int sinceNibble = 10_000;
    private double markerAcc;
    /** The tug before the reel, while {@link Phase#FIGHT} runs. */
    Fight fight;
    float yawAtBite;
    /** The bite's own words (the isle's cue), shown in the focus element for the first moments of the strike. */
    String biteWord;
    Minigame.Temper temper = Minigame.Temper.PLAIN;
    private Pull pull = Pull.NONE;
    private boolean whole;
    private LureLook look;

    CastSession(UUID hookId, LureSchool school) {
        this.hookId = hookId;
        this.school = school;
    }

    void beginApproach(int approachLimit) {
        this.phase = Phase.APPROACH;
        this.approachTicks = 0;
        this.approachLimit = Math.max(16, approachLimit);
    }

    void beginStrike(double catchStat, int strikeLimit, int streak) {
        this.phase = Phase.STRIKE;
        this.strikeTicks = 0;
        this.strikeLimit = strikeLimit;
        this.zoneSize = StrikeBar.zoneSize(catchStat, streak);
        this.zoneStart = StrikeBar.randomZoneStart(zoneSize, ThreadLocalRandom.current());
        this.marker = 0;
        this.direction = 1;
        this.enteredZone = false;
        this.slipCued = false;
    }

    /**
     * Last stretch of the strike window — same share as the fell bar's "slipping" tell, so a
     * timeout is always telegraphed before it lands.
     */
    boolean slipping() {
        return phase == Phase.STRIKE && strikeLimit > 0 && strikeTicks >= strikeLimit * StrikeBar.SLIP_SHARE;
    }

    /**
     * Moves the marker by {@code cellsPerTick} (a part of a cell is carried to the next tick), a third faster for a
     * thrashing fish. Returns how many cells it stepped.
     */
    int advanceMarker(double cellsPerTick, double fastFactor) {
        markerAcc += Math.max(0.0d, cellsPerTick) * (fastMarker ? fastFactor : 1.0d);
        int steps = 0;
        while (markerAcc >= 1.0d) {
            markerAcc -= 1.0d;
            pulseMarker();
            steps++;
        }
        return steps;
    }

    /** The fight is won: the tired fish gives a slightly bigger window, and the strike starts fresh. */
    void beginReelAfterFight(int tiredCells) {
        fight = null;
        phase = Phase.STRIKE;
        strikeTicks = 0;
        marker = 0;
        direction = 1;
        markerAcc = 0.0d;
        enteredZone = false;
        slipCued = false;
        if (tiredCells > 0 && !whole) {
            resizeZone(tiredCells);
        }
    }

    void pulseMarker() {
        marker += direction;
        if (marker >= StrikeBar.SIZE - 1) {
            marker = StrikeBar.SIZE - 1;
            direction = -1;
        } else if (marker <= 0) {
            marker = 0;
            direction = 1;
        }
    }

    boolean inZone() {
        return StrikeBar.inZone(marker, zoneStart, zoneSize);
    }

    boolean onPerfect() {
        return phase == Phase.STRIKE && StrikeBar.onPerfect(marker, zoneStart, zoneSize, perfectWidth);
    }

    int perfectWidth() {
        return perfectWidth;
    }

    // ------------------------------------------------------------------ hooks API

    /** Current green window, in cells. */
    public int zoneSize() {
        return zoneSize;
    }

    /** Grow ({@code +}) or shrink ({@code -}) the green window; it stays at least two cells and on the bar. */
    public void resizeZone(int delta) {
        int size = Math.max(2, Math.min(StrikeBar.SIZE - 3, zoneSize + delta));
        if (whole || size == zoneSize) {
            return;
        }
        zoneSize = size;
        zoneStart = StrikeBar.randomZoneStart(zoneSize, ThreadLocalRandom.current());
        perfectWidth = Math.min(perfectWidth, zoneSize);
    }

    /** Easy Catch: the whole bar is green for this bite, so any reel lands the fish. */
    public void wholeBar() {
        zoneStart = 0;
        zoneSize = StrikeBar.SIZE;
        whole = true;
        perfectWidth = Math.min(perfectWidth, zoneSize);
    }

    /** Gold cells in the middle of the window (1–3). */
    public void perfectWidth(int width) {
        this.perfectWidth = Math.max(1, Math.min(Math.min(3, zoneSize), width));
    }

    /** A thrashing fish: the marker runs a third faster. */
    public void fastMarker(boolean fast) {
        this.fastMarker = fast;
    }

    public boolean fastMarker() {
        return fastMarker;
    }

    /** True once Easy Catch made the whole bar green: no fight, any reel lands it. */
    public boolean whole() {
        return whole;
    }

    /** The fish on the line pulls before it can be reeled (rare: HEAVY, legendary: GIANT). Set at the bite. */
    public void pull(Pull value) {
        this.pull = value == null ? Pull.NONE : value;
    }

    public Pull pull() {
        return pull;
    }

    /** What the fish under the float looks like (set when it starts to swim in). */
    public void look(LureLook value) {
        this.look = value;
    }

    public LureLook look() {
        return look;
    }

    /** Hook-owned data for this cast (e.g. what is on the line). */
    public Object tag() {
        return tag;
    }

    public void tag(Object value) {
        this.tag = value;
    }
}
