package de.aetherion.dungeons.run.plan;

/** What a placed room is in its run. */
public enum Role {
    LOBBY, ROOM, WARDEN, BOSS, EXIT, BRANCH;

    /** Monsters wake here. */
    public boolean fight() {
        return this == ROOM || this == WARDEN || this == BRANCH;
    }

    /** On the way every party walks: lobby to exit. */
    public boolean spine() {
        return this != BRANCH;
    }
}
