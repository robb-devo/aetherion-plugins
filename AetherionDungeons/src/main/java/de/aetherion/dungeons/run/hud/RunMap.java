package de.aetherion.dungeons.run.hud;

import de.aetherion.core.api.HudMap;
import de.aetherion.dungeons.run.RunProgress;
import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.plan.RunPlan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The run in the compass (Core {@link HudMap}; Items draws it). Until 2026-12-17 the run map was a strip of tiles on a
 * fourth HUD card that never made it on screen ("die map oben rechts, wäre auch stark, wenn die funktioniert"); now
 * the floor itself turns in the compass: every room and passage where it lies on the floor's grid (a run world's x/z
 * are the plan's), a room in the paint of where it stands, a passage lit once its gates are up, and a mark on each
 * room that still hides a secret for a reader with the Dungeon tree's Chest Sight.
 */
public final class RunMap {

    private RunMap() {
    }

    /** The whole floor at {@code scale} blocks per pixel; {@code hidden} names the rooms that get a secret's mark. */
    public static HudMap.Plan lay(RunPlan plan, RunProgress progress, int scale, Set<Integer> hidden) {
        int perPx = Math.max(1, scale);
        double wide = perPx * 2.0;
        List<HudMap.Box> boxes = new ArrayList<>();
        for (Link link : plan.links) {
            HudMap.Paint paint = progress.open(link) || progress.cleared(link.to()) ? HudMap.Paint.PATH
                    : HudMap.Paint.PATH_DARK;
            // two pixels wide down the passage's middle, one block into each room so no seam shows at a door
            if (link.side().dx != 0) {
                double mid = link.cz() + 0.5;
                boxes.add(new HudMap.Box(link.minX() - 1, mid - wide / 2, link.maxX() + 2, mid + wide / 2, paint));
            } else {
                double mid = link.cx() + 0.5;
                boxes.add(new HudMap.Box(mid - wide / 2, link.minZ() - 1, mid + wide / 2, link.maxZ() + 2, paint));
            }
        }
        for (PlacedRoom room : plan.rooms) {
            boxes.add(new HudMap.Box(room.minX(), room.minZ(), room.maxX() + 1, room.maxZ() + 1,
                    paint(room, progress.stage(room.index))));
        }
        if (hidden != null) {
            for (PlacedRoom room : plan.rooms) {
                if (hidden.contains(room.index)) {
                    boxes.add(new HudMap.Box(room.cx + 0.5 - perPx, room.cz + 0.5 - perPx, room.cx + 0.5 + perPx,
                            room.cz + 0.5 + perPx, HudMap.Paint.MARK));
                }
            }
        }
        return new HudMap.Plan(perPx, List.copyOf(boxes));
    }

    /**
     * A room's paint: the way out always in its own; the lobby open until the party goes; a room that fights, one that
     * is done; the Warden's hall and the arena in their own colour from the start (a player sees where the way ends);
     * any other room dark while its gates are shut and plain once open.
     */
    public static HudMap.Paint paint(PlacedRoom room, RunProgress.Stage stage) {
        if (room.role == Role.EXIT) {
            return HudMap.Paint.EXIT;
        }
        if (room.role == Role.LOBBY) {
            return stage == RunProgress.Stage.CLEARED ? HudMap.Paint.CLEARED : HudMap.Paint.OPEN;
        }
        return switch (stage) {
            case CLEARED -> HudMap.Paint.CLEARED;
            case ACTIVE -> HudMap.Paint.FIGHT;
            case OPEN -> room.role == Role.WARDEN ? HudMap.Paint.WARDEN
                    : room.role == Role.BOSS ? HudMap.Paint.BOSS : HudMap.Paint.OPEN;
            case SEALED -> room.role == Role.WARDEN ? HudMap.Paint.WARDEN
                    : room.role == Role.BOSS ? HudMap.Paint.BOSS : HudMap.Paint.DARK;
        };
    }
}
