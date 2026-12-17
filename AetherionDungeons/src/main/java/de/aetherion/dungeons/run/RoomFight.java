package de.aetherion.dungeons.run;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.MonsterKind;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.pool.RoomClass;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The fight of one room: the waves floors.yml gives its class, each monster rising on a pad after a short tell;
 * the next wave comes when the one before is dead, the room is won when the last is.
 */
final class RoomFight {

    private final Run run;
    final PlacedRoom room;
    private final List<Map<String, Integer>> waves;
    private final List<Location> pads = new ArrayList<>();
    private final int total;
    private int wave = -1;
    private int nextAt = -1;
    private int pending;
    private int pad;
    int slain;
    int lastHurt;
    boolean done;

    RoomFight(Run run, PlacedRoom room, RoomClass cls) {
        this.run = run;
        this.room = room;
        this.waves = run.spec.waves(cls);
        for (int[] spot : room.room.pads) {
            pads.add(run.built.onFloor(room, spot));
        }
        if (pads.isEmpty()) {
            pads.add(new Location(run.built.world, room.cx + 0.5, run.built.floorY + 1, room.cz + 0.5));
        }
        Collections.shuffle(pads, new Random(run.built.plan.seed + room.index));
        this.total = run.spec.count(cls);
        this.lastHurt = run.age();
    }

    /** Monsters still to be beaten in this room, the waves to come counted. */
    int left() {
        return Math.max(0, total - slain);
    }

    int total() {
        return total;
    }

    /** Every fifth tick. */
    void tick() {
        if (done || pending > 0) {
            return;
        }
        int alive = run.monsters.inRoom(room.index);
        if (alive > 0) {
            if (run.age() % 20 == 0) {
                stragglers();
            }
            return;
        }
        if (wave + 1 >= waves.size()) {
            done = true;
            run.roomCleared(room);
            return;
        }
        if (nextAt < 0) {
            nextAt = run.age() + (wave < 0 ? 0 : run.tune.i("run.wave-gap-ticks"));
        }
        if (run.age() >= nextAt) {
            nextAt = -1;
            spawn(waves.get(++wave));
        }
    }

    private void spawn(Map<String, Integer> kinds) {
        int tell = Math.max(1, run.tune.i("run.spawn-tell-ticks"));
        double share = 1.0 + run.table.partyHealthPerExtra * Math.max(0, run.partySize() - 1);
        for (Map.Entry<String, Integer> entry : kinds.entrySet()) {
            MonsterKind kind = run.spec.monsters().get(entry.getKey());
            if (kind == null) {
                continue;
            }
            for (int i = 0; i < entry.getValue(); i++) {
                Location at = pads.get(pad++ % pads.size()).clone();
                Vfx.rune(at.clone().add(0, 0.1, 0), kind.warden() ? Vfx.BLOOD : Vfx.ASH, 0.9 * kind.scale(), tell);
                run.sounds.at(at, "mob-spawn");
                pending++;
                Bukkit.getScheduler().runTaskLater(run.plugin, () -> {
                    pending--;
                    if (!run.closed() && !done) {
                        run.monsters.spawn(kind, at, room.index, kind.health() * share, false);
                    }
                }, tell);
            }
        }
        lastHurt = run.age();
    }

    /** Monsters that fell out of the room come back; a fight nobody touches is brought to the party. */
    private void stragglers() {
        boolean idle = run.age() - lastHurt > run.tune.ticks("run.straggler-seconds");
        List<Player> living = run.living();
        for (Monster monster : run.monsters.all()) {
            if (monster.room != room.index || monster.thing || !monster.alive()) {
                continue;
            }
            Location at = monster.mob.getLocation();
            boolean lost = at.getY() < run.built.floorY - 6 || !room.contains(at.getX(), at.getZ(), 0);
            if (!lost && !idle) {
                continue;
            }
            Location to = pads.get(pad++ % pads.size());
            if (idle && !living.isEmpty()) {
                Location near = living.get(0).getLocation();
                for (Location candidate : pads) {
                    if (candidate.distanceSquared(near) < to.distanceSquared(near)) {
                        to = candidate;
                    }
                }
            }
            monster.mob.setFallDistance(0f);                // out of a fall into the void: no landing hurt
            monster.mob.teleport(to);
        }
        if (idle) {
            lastHurt = run.age();
        }
    }
}
