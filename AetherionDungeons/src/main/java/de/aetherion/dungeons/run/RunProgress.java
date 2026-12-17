package de.aetherion.dungeons.run;

import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.plan.RunPlan;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a run stands, room by room, without a world: which rooms are sealed, open, awake and cleared, and
 * from that which gates are up. The lobby holds the party until it is ready; a room wakes when the first living
 * player enters; cleared, the doors on to the rooms behind it open; the Warden's hall is the only way to the arena,
 * so the arena stays shut until the Warden fell; the arena's far door opens when the boss is dead.
 *
 * <p>The door a room was entered by stays open while it fights (Robb and Nicki's run, 2026-12-17: "Türe davor kann
 * aber weiterhin offen bleiben. Warum wird die denn zu? Warum werden dann einfach alle dahin teleportiert?"). Until
 * then a waking room shut every gate round it and pulled the rest of the party in behind.
 */
public final class RunProgress {

    public enum Stage { SEALED, OPEN, ACTIVE, CLEARED }

    private final RunPlan plan;
    private final Stage[] stages;
    /** Counts every change of a stage (the compass's plan is laid out again when it moves). */
    private int version;

    public RunProgress(RunPlan plan) {
        this.plan = plan;
        this.stages = new Stage[plan.rooms.size()];
        java.util.Arrays.fill(stages, Stage.SEALED);
        stages[0] = Stage.ACTIVE;
    }

    public Stage stage(int room) {
        return stages[room];
    }

    public boolean cleared(int room) {
        return stages[room] == Stage.CLEARED;
    }

    public int version() {
        return version;
    }

    /** The party is ready: the lobby's doors open. Returns the rooms that opened. */
    public List<Integer> begin() {
        return stages[0] == Stage.ACTIVE ? clear(0) : List.of();
    }

    public boolean begun() {
        return stages[0] == Stage.CLEARED;
    }

    /**
     * A living player stands inside an open room. A room with a fight (and the arena) wakes; the exit is simply
     * reached. Returns true when the room woke and its gates must fall.
     */
    public boolean enter(int room) {
        if (stages[room] != Stage.OPEN) {
            return false;
        }
        Role role = plan.rooms.get(room).role;
        version++;
        if (role.fight() || role == Role.BOSS) {
            stages[room] = Stage.ACTIVE;
            return true;
        }
        stages[room] = Stage.CLEARED;
        return false;
    }

    /** A room's fight is over (or the lobby's ready check). Returns the rooms that opened. */
    public List<Integer> clear(int room) {
        if (stages[room] != Stage.ACTIVE) {
            return List.of();
        }
        stages[room] = Stage.CLEARED;
        version++;
        List<Integer> opened = new ArrayList<>();
        for (Link link : plan.from(room)) {
            if (stages[link.to()] == Stage.SEALED) {
                stages[link.to()] = Stage.OPEN;
                opened.add(link.to());
            }
        }
        return opened;
    }

    /** True when both gates of a link are up: its near room is cleared and its far room is open, awake or done. */
    public boolean open(Link link) {
        return stages[link.from()] == Stage.CLEARED && stages[link.to()] != Stage.SEALED;
    }

    /** The room that is awake now, or -1. */
    public int active() {
        for (int i = 1; i < stages.length; i++) {
            if (stages[i] == Stage.ACTIVE) {
                return i;
            }
        }
        return -1;
    }

    public boolean bossDown() {
        PlacedRoom boss = plan.first(Role.BOSS);
        return boss != null && stages[boss.index] == Stage.CLEARED;
    }

    public boolean wardenDown() {
        PlacedRoom warden = plan.first(Role.WARDEN);
        return warden != null && stages[warden.index] == Stage.CLEARED;
    }

    /** Fights won and fights in all (spine rooms, the Warden's hall, branches). */
    public int[] fights() {
        int won = 0;
        int all = 0;
        for (PlacedRoom room : plan.rooms) {
            if (room.role.fight()) {
                all++;
                if (stages[room.index] == Stage.CLEARED) {
                    won++;
                }
            }
        }
        return new int[] {won, all};
    }

    public int branchesCleared() {
        int n = 0;
        for (PlacedRoom room : plan.rooms) {
            if (room.role == Role.BRANCH && stages[room.index] == Stage.CLEARED) {
                n++;
            }
        }
        return n;
    }
}
