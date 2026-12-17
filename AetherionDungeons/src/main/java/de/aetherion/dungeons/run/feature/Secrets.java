package de.aetherion.dungeons.run.feature;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.loot.LootTables;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.ui.Notes;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cracked walls ({@code secret} marks: the cell that breaks and the cell of the cache behind it). A few hits break
 * the wall: the cell becomes air and a casket waits behind it.
 */
public final class Secrets {

    private static final class Secret {
        int room;
        Block block;
        Location cache;
        float yaw;
        ItemDisplay prop;
        int hits;
        int lastHit = -1000;
        boolean found;
    }

    private final Run run;
    private final List<Secret> secrets = new ArrayList<>();

    public Secrets(Run run) {
        this.run = run;
        float scale = (float) run.tune.d("secret.prop.scale");
        for (PlacedRoom room : run.built.plan.rooms) {
            for (Mark mark : room.room.marks("secret")) {
                Secret secret = new Secret();
                secret.room = room.index;
                int[] cell = run.built.cell(room, mark);
                secret.block = run.built.world.getBlockAt(cell[0], cell[1], cell[2]);
                Mark cache = mark.more("cache");
                int[] behind = cache == null ? cell : run.built.cell(room, cache);
                secret.cache = new Location(run.built.world, behind[0] + 0.5, behind[1], behind[2] + 0.5);
                // the wall looks away from its cache, into the room
                secret.yaw = (float) Math.toDegrees(Math.atan2(-(cell[0] - behind[0]), cell[2] - behind[2]));
                secret.prop = Props.spawn(new Location(run.built.world, cell[0] + 0.5, cell[1], cell[2] + 0.5),
                        Props.item(run.tune.i("secret.prop.cmd")), secret.yaw, scale,
                        (float) run.tune.d("secret.prop.lift") * scale, PropRow.DEFAULT_VIEW);
                secrets.add(secret);
            }
        }
    }

    public int total() {
        return secrets.size();
    }

    public int found() {
        int n = 0;
        for (Secret secret : secrets) {
            if (secret.found) {
                n++;
            }
        }
        return n;
    }

    /** The rooms that still hide something (for a reader with the Chest Sight). */
    public Set<Integer> hiddenRooms() {
        Set<Integer> out = new HashSet<>();
        for (Secret secret : secrets) {
            if (!secret.found) {
                out.add(secret.room);
            }
        }
        return out;
    }

    /** The player swung at something: true when a cracked wall took the hit. */
    public boolean swing(Player player) {
        double reach = run.tune.d("secret.reach");
        Location eye = player.getEyeLocation();
        for (Secret secret : secrets) {
            if (secret.found || run.age() - secret.lastHit < run.tune.i("secret.hit-gap-ticks")) {
                continue;
            }
            Location middle = secret.block.getLocation().add(0.5, 0.5, 0.5);
            if (middle.distanceSquared(eye) > (reach + 1.0) * (reach + 1.0)) {
                continue;
            }
            BoundingBox box = BoundingBox.of(secret.block).expand(0.15);
            if (box.rayTrace(eye.toVector(), eye.getDirection(), reach) == null) {
                continue;
            }
            secret.lastHit = run.age();
            secret.hits++;
            BlockData dust = secret.block.getType().isAir() ? Material.DEEPSLATE_BRICKS.createBlockData()
                    : secret.block.getBlockData();
            Vfx.chips(middle, dust, 6, 0.5);
            if (secret.hits < run.tune.i("secret.hits")) {
                run.sounds.at(middle, "secret-hit");
                return true;
            }
            open(secret, middle, dust);
            return true;
        }
        return false;
    }

    private void open(Secret secret, Location middle, BlockData dust) {
        secret.found = true;
        secret.block.setType(Material.AIR, false);
        if (secret.prop != null) {
            secret.prop.remove();
        }
        Vfx.chips(middle, dust, 16, 0.9);
        run.sounds.at(middle, "secret-break");
        run.caskets.placeEach(LootTables.Kind.SECRET, secret.cache, secret.yaw, run.memberIds(),
                player -> run.casketDraws(player, LootTables.Kind.SECRET));
        for (Player member : run.members()) {
            Notes.feed(member, BarChrome.Icon.EYE, Say.t(member, "Secret found", "Geheimnis entdeckt"), Notes.GOLD,
                    List.of("§7" + found() + " / " + total()), 70);
        }
    }
}
