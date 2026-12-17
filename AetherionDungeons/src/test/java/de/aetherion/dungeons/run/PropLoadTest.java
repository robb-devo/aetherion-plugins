package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.plan.RunPlanner;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.pool.RoomDef;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a player's game draws at once in a run (Robb's second run, 2026-12-17: "die Performance ist allein schon am
 * ersten Floor extrem gering"). A prop is drawn while the camera is within its view range (view x 64 blocks at the
 * game's default entity distance), walls or no walls: the game does not hide entities behind stone. So the count that
 * matters is the props within their own range of where the player stands, here from the middle of every room and every
 * corridor of a few hundred planned runs.
 */
class PropLoadTest {

    private static final int SEEDS = 200;

    /**
     * At most this many props drawn at once anywhere in a run of a floor. With view 1.5 on every prop it was 653
     * (Floor 1), 728 and 772; with each prop's own range (export.py) and Floor 1's repeated props thinned out, 201,
     * 291 and 298 (2026-12-17).
     */
    private static final int[] MOST = {0, 240, 360, 360};

    record Load(double mean, int most, double perRun) {
    }

    static Load load(String folder) {
        FloorPool pool = Pools.real(folder, false);
        RunPlanner planner = new RunPlanner(pool);
        long seen = 0;
        int spots = 0;
        int most = 0;
        long props = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            RunPlan plan = planner.plan(seed);
            List<double[]> placed = new ArrayList<>();
            for (PlacedRoom room : plan.rooms) {
                place(room.room, room.rot, room.minX(), room.minZ(), placed);
            }
            for (Link link : plan.links) {
                RoomDef corridor = link.corridor() == null ? null : pool.rooms.get(link.corridor());
                if (corridor != null) {
                    place(corridor, link.corridorRot(), link.cx() - corridor.size / 2, link.cz() - corridor.size / 2,
                            placed);
                }
            }
            props += placed.size();
            List<double[]> eyes = new ArrayList<>();
            for (PlacedRoom room : plan.rooms) {
                eyes.add(new double[] {room.cx + 0.5, 2.6, room.cz + 0.5});
            }
            for (Link link : plan.links) {
                eyes.add(new double[] {link.cx() + 0.5, 2.6, link.cz() + 0.5});
            }
            for (double[] eye : eyes) {
                int drawn = 0;
                for (double[] p : placed) {
                    double dx = p[0] - eye[0];
                    double dy = p[1] - eye[1];
                    double dz = p[2] - eye[2];
                    double range = p[3] * 64.0;
                    if (dx * dx + dy * dy + dz * dz < range * range) {
                        drawn++;
                    }
                }
                seen += drawn;
                spots++;
                most = Math.max(most, drawn);
            }
        }
        return new Load(seen / (double) spots, most, props / (double) SEEDS);
    }

    private static void place(RoomDef room, int rot, int minX, int minZ, List<double[]> out) {
        for (PropRow row : room.props()) {
            PropRow turned = row.turned(room.size, rot);
            out.add(new double[] {minX + turned.x(), turned.y(), minZ + turned.z(), turned.view()});
        }
    }

    @Test
    void aRunDrawsFewPropsAtOnce() {
        StringBuilder over = new StringBuilder();
        for (int floor = 1; floor <= 3; floor++) {
            Load load = load("floor" + floor);
            System.out.printf(Locale.ROOT, "floor%d: %.0f props per run, drawn at once %.0f on average, %d at most%n",
                    floor, load.perRun(), load.mean(), load.most());
            if (load.most() > MOST[floor]) {
                over.append(" floor").append(floor).append(": ").append(load.most());
            }
        }
        assertTrue(over.isEmpty(), "props drawn at once over the budget:" + over);
    }
}
