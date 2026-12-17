package de.aetherion.dungeons.hub;

import de.aetherion.dungeons.run.pool.GateSpec;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.world.Props;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * One of the Undercroft's three floor doors, since Robb's second run (2026-12-17: "wenn man einen Run starten möchte,
 * dann kann das Tor auch gerne aufbleiben. Vielleicht auch wirklich dem Tor quasi Kollision geben, dass das jeweilige
 * Tor nur für den Spieler aufgeht, wenn er auch wirklich den jeweiligen Dungeon Floor angenommen hat").
 *
 * <p>The gate everybody sees stays shut, and barriers across its mouth make it solid. A party the Keeper opened the
 * floor for sees a gate of its own in that place, which rises for them alone; the shut one is hidden from them while
 * their door stands open. They are taken down before they touch the barriers: the door's reach (hub.door-reach, 3
 * blocks from the gate's middle) is wider than half the mouth.
 */
final class HubDoor {

    /** The mouth of a floor door in the hub's wall: five blocks wide, four high (tools/dungeon/hub.py, portal_air). */
    static final int HALF_WIDTH = 2;
    static final int HEIGHT = 4;

    private final Plugin plugin;
    private final Location spot;
    private final GateSpec spec;
    private final float yaw;
    private final ItemDisplay shut;
    /** Each waiting party's own gate, by the party's wait. */
    private final Map<Object, ItemDisplay> risen = new IdentityHashMap<>();

    HubDoor(Plugin plugin, Location spot, GateSpec spec) {
        this.plugin = plugin;
        this.spot = spot.clone();
        this.spec = spec;
        this.yaw = spot.getYaw();
        this.shut = Props.spawn(spot, Props.item(spec.cmd()), yaw, spec.scale(), spec.lift(), PropRow.DEFAULT_VIEW);
        seal(spot.getWorld());
    }

    /** Barriers in the mouth's empty cells (never in place of the stone round it). */
    private void seal(World world) {
        for (int[] cell : mouth(spot.getBlockX(), spot.getBlockY(), spot.getBlockZ(), yaw)) {
            Block block = world.getBlockAt(cell[0], cell[1], cell[2]);
            if (block.getType().isAir()) {
                block.setType(Material.BARRIER, false);
            }
        }
    }

    /**
     * The cells across the mouth through the gate's own block: five wide and four high, standing across the way in.
     * The way in runs along the mark's look (yaw 0 or 180: along z, so the cells line up along x).
     */
    static List<int[]> mouth(int x, int y, int z, float yaw) {
        boolean alongX = Math.abs(Math.sin(Math.toRadians(yaw))) < 0.5;
        List<int[]> out = new ArrayList<>();
        for (int d = -HALF_WIDTH; d <= HALF_WIDTH; d++) {
            for (int h = 0; h < HEIGHT; h++) {
                out.add(alongX ? new int[] {x + d, y + h, z} : new int[] {x, y + h, z + d});
            }
        }
        return out;
    }

    /**
     * A spot {@code blocks} in front of the gate, on the side the way comes from: the door mark looks into the door
     * (Minecraft's yaw: 0 south, 90 west, 180 north), so in front is the other way.
     */
    static double[] front(double x, double z, float yaw, double blocks) {
        double rad = Math.toRadians(yaw);
        return new double[] {x + Math.sin(rad) * blocks, z - Math.cos(rad) * blocks};
    }

    /** Where the arrows lead: two blocks in front of the gate, at the gate's own height. */
    Location approach() {
        double[] at = front(spot.getX(), spot.getZ(), yaw, 2.0);
        return new Location(spot.getWorld(), at[0], spot.getY(), at[1]);
    }

    /** The party's own gate rises for them; everybody else still sees the shut one. */
    void rise(Object party, Collection<Player> members) {
        if (risen.containsKey(party)) {
            return;
        }
        ItemDisplay own = Props.spawn(spot, Props.item(spec.cmd()), yaw, spec.scale(), spec.lift(),
                PropRow.DEFAULT_VIEW, false);
        risen.put(party, own);
        for (Player member : members) {
            member.hideEntity(plugin, shut);
            member.showEntity(plugin, own);
        }
        // once their client holds it in its shut pose, so they see it rise
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (own.isValid()) {
                Props.glide(own, Props.pose(yaw, spec.scale(), spec.lift(), spec.rise()), spec.ticks());
            }
        }, 3L);
    }

    /** A member is through (or gone from the Undercroft): from now on they see the shut gate like everybody. */
    void leave(Object party, Player member) {
        member.showEntity(plugin, shut);
        ItemDisplay own = risen.get(party);
        if (own != null) {
            member.hideEntity(plugin, own);
        }
    }

    /** The party's gate drops for those still in front of it, then the shut one stands there again. */
    void fall(Object party, Collection<Player> here) {
        ItemDisplay own = risen.remove(party);
        if (own == null) {
            return;
        }
        int ticks = Math.max(4, spec.ticks() / 3);
        Props.glide(own, Props.pose(yaw, spec.scale(), spec.lift(), 0f), ticks);
        List<Player> still = new ArrayList<>(here);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Player member : still) {
                if (member.isOnline()) {
                    member.showEntity(plugin, shut);
                }
            }
            own.remove();
        }, ticks + 1L);
    }

    void remove() {
        risen.values().forEach(ItemDisplay::remove);
        risen.clear();
        shut.remove();
    }
}
