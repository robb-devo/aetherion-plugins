package de.aetherion.dungeons.run.pool;

/** What a template is for (pool.yml {@code class}). */
public enum RoomClass {
    LOBBY, SMALL, MEDIUM, LARGE, HUGE, WARDEN, BOSS, EXIT, CORRIDOR, HUB;

    /** Rooms a party fights in on the way: the spine and branch draws. */
    public boolean combat() {
        return this == SMALL || this == MEDIUM || this == LARGE || this == HUGE;
    }
}
