package de.aetherion.items.gun;

/** What one player's gun is doing. Lives in memory only: a restart or a new login starts with a full cylinder. */
final class GunState {

    /**
     * "Long ago" for the tick stamps. Not Long.MIN_VALUE: {@code tick - Long.MIN_VALUE} overflows to a negative
     * number, so "dropped something just now" held forever and every trigger pull was swallowed (live bug
     * 2026-12-11: no shot, no sound, until the player dropped an item once).
     */
    static final long NEVER = -1_000_000L;

    /** The gun is in the hand and looked after (false once it was put away and everything was undone). */
    boolean active;
    GunLook.Variant variant = GunLook.Variant.HIP;

    int rounds;
    /** Tick from which the next shot may leave (pump or bolt). */
    long readyAt;
    long shotAt = NEVER;
    int cooldown = 1;

    long lastRight = NEVER;
    long lastTrigger = NEVER;
    long lastDrop = NEVER;

    boolean aiming;
    /** 0 loose .. 1 locked. */
    double steady;
    boolean locked;
    double x;
    double y;
    double z;

    long reloadStart;
    /** 0 = not reloading. */
    long reloadEnd;
    int reloadFrom;
    int loaded;

    long hitUntil;
    /** 1 hit, 2 crit or head, 3 kill. */
    int hitKind;

    long hasteAt = NEVER;
    long checkedAt = NEVER;

    GunState(int rounds) {
        this.rounds = rounds;
    }

    /** The trigger pull at this tick does nothing: the same click twice, a drop's swing, or the gun not in hand. */
    boolean triggerBlocked(long tick) {
        return lastTrigger == tick || tick - lastDrop <= 1 || !active;
    }

    boolean reloading() {
        return reloadEnd > 0L;
    }
}
