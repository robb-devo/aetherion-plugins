package de.aetherion.items.gun;

/** What one player's gun is doing. Lives in memory only: a restart or a new login starts with a full cylinder. */
final class GunState {

    /** The gun is in the hand and looked after (false once it was put away and everything was undone). */
    boolean active;
    GunLook.Variant variant = GunLook.Variant.HIP;

    int rounds;
    /** Tick from which the next shot may leave (pump or bolt). */
    long readyAt;
    long shotAt = Long.MIN_VALUE;
    int cooldown = 1;

    long lastRight = Long.MIN_VALUE;
    long lastTrigger = Long.MIN_VALUE;
    long lastDrop = Long.MIN_VALUE;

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

    long hasteAt = Long.MIN_VALUE;
    long checkedAt = Long.MIN_VALUE;

    GunState(int rounds) {
        this.rounds = rounds;
    }

    boolean reloading() {
        return reloadEnd > 0L;
    }
}
