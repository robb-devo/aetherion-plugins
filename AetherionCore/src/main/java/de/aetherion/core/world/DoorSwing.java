package de.aetherion.core.world;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Doors that swing (2026-12-19, Robb: "eigene Türen ... die wie normale Türen funktionieren, aber smooth sich
 * öffnen"). The pack dresses every oak, spruce, dark oak and warped door in one of our four designs
 * ({@code AetherionItems/tools/door_props.py}): the lower half wears the whole two-block leaf, the upper half is
 * empty. The door stays a vanilla door; the game toggles it, the hitbox jumps as always. This only makes the look
 * glide: when such a door opens or shuts by a click or by redstone, every player near it is sent the lower half as
 * {@code half=upper} (the pack draws nothing for that, the hitbox is the same), an item display showing that
 * design's leaf glides from the old pose to the new one about the hinge, and then the real block comes back,
 * standing exactly where the leaf ended. Nothing is saved; no door, no cost. Doors a villager or a mob opens just
 * snap, as before.
 *
 * <p>The game sends a toggled block at its own time in the tick, so the hidden half is sent at the end of the tick the
 * door turned in and again at the end of the next one: whichever packet the client gets last is ours.
 */
public final class DoorSwing implements Listener {

    /** Door type -> leaf codes on minecraft:turtle_scute (left, right); mirrors door_props.py CODES. */
    static final Map<Material, int[]> CODES = Map.of(
            Material.OAK_DOOR, new int[] {9760, 9761},          // cottage
            Material.SPRUCE_DOOR, new int[] {9762, 9763},       // townhouse
            Material.WARPED_DOOR, new int[] {9764, 9765},       // harbour
            Material.DARK_OAK_DOOR, new int[] {9766, 9767});    // keep
    static final String TAG = "ae_door_swing";
    /** How long the leaf glides (ticks): about a third of a second. */
    static final int SWING_TICKS = 7;
    /** Ticks between the display's spawn and its glide (the client needs the spawn first). */
    static final int SETTLE = 2;
    private static final double RANGE = 48.0;
    /** The hinge axis in the facing=east frame, in px: the leaf's corner on the block's west face. */
    private static final float PIVOT = 1.5f;

    private final Plugin plugin;
    /** Lower halves seen turning this tick -> were they open before. */
    private final Map<Block, Boolean> watched = new LinkedHashMap<>();
    private final Map<Block, Swing> swings = new HashMap<>();
    private long tick;

    public DoorSwing(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void shutdown() {
        for (Swing s : swings.values()) {
            s.finish();
        }
        swings.clear();
        watched.clear();
    }

    private static final class Swing {
        final Block lower;
        final ItemDisplay leaf;
        final List<Player> viewers;
        final BlockData ghost;
        final long glideAt;
        final long endAt;
        final Transformation to;

        Swing(Block lower, ItemDisplay leaf, List<Player> viewers, BlockData ghost, long now, Transformation to) {
            this.lower = lower;
            this.leaf = leaf;
            this.viewers = viewers;
            this.ghost = ghost;
            this.glideAt = now + SETTLE;
            this.endAt = now + SETTLE + SWING_TICKS;
            this.to = to;
        }

        void hide() {
            Location at = lower.getLocation();
            for (Player p : viewers) {
                if (p.isOnline() && p.getWorld().equals(lower.getWorld())) {
                    p.sendBlockChange(at, ghost);
                }
            }
        }

        void finish() {
            Location at = lower.getLocation();
            BlockData real = lower.getBlockData();
            for (Player p : viewers) {
                if (p.isOnline() && p.getWorld().equals(lower.getWorld())) {
                    p.sendBlockChange(at, real);
                }
            }
            if (leaf.isValid()) {
                leaf.remove();
            }
        }
    }

    // --- what turns a door --------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.useInteractedBlock() == Event.Result.DENY
                || !CODES.containsKey(block.getType())) {
            return;
        }
        watch(block);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRedstone(BlockRedstoneEvent event) {
        if (CODES.containsKey(event.getBlock().getType())) {
            watch(event.getBlock());
        }
    }

    private void watch(Block block) {
        Block lower = lower(block);
        if (lower != null && lower.getBlockData() instanceof Door door) {
            watched.putIfAbsent(lower, door.isOpen());
        }
    }

    private static Block lower(Block block) {
        if (!(block.getBlockData() instanceof Door door)) {
            return null;
        }
        return door.getHalf() == Bisected.Half.TOP ? block.getRelative(BlockFace.DOWN) : block;
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        tick++;
        if (!watched.isEmpty()) {
            Map<Block, Boolean> seen = new LinkedHashMap<>(watched);
            watched.clear();
            for (Map.Entry<Block, Boolean> e : seen.entrySet()) {
                Block lower = e.getKey();
                if (lower.getBlockData() instanceof Door door && door.getHalf() == Bisected.Half.BOTTOM
                        && door.isOpen() != e.getValue() && CODES.containsKey(lower.getType())) {
                    begin(lower, door);
                }
            }
        }
        if (swings.isEmpty()) {
            return;
        }
        for (Iterator<Swing> it = swings.values().iterator(); it.hasNext(); ) {
            Swing s = it.next();
            if (tick <= s.glideAt) {
                s.hide();                       // again: the game's own packet for the toggle may come after ours
            }
            if (tick == s.glideAt && s.leaf.isValid()) {
                s.leaf.setInterpolationDelay(0);
                s.leaf.setInterpolationDuration(SWING_TICKS);
                s.leaf.setTransformation(s.to);
            }
            if (tick >= s.endAt) {
                s.finish();
                it.remove();
            }
        }
    }

    private void begin(Block lower, Door door) {
        Swing old = swings.remove(lower);
        if (old != null) {
            old.finish();
        }
        World world = lower.getWorld();
        Location at = lower.getLocation();
        List<Player> viewers = new ArrayList<>();
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(at) <= RANGE * RANGE) {
                viewers.add(p);
            }
        }
        if (viewers.isEmpty()) {
            return;
        }
        int yaw = facingY(door.getFacing());
        boolean right = door.getHinge() == Door.Hinge.RIGHT;
        int[] codes = CODES.get(lower.getType());
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(codes[right ? 1 : 0]);
            item.setItemMeta(meta);
        }
        Transformation from = pose(yaw, right, !door.isOpen());
        ItemDisplay leaf = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setShadowRadius(0f);
            d.setViewRange(1.0f);
            d.setTransformation(from);
        });
        BlockData ghost = door.clone();
        ((Door) ghost).setHalf(Bisected.Half.TOP);
        Swing s = new Swing(lower, leaf, viewers, ghost, tick, pose(yaw, right, door.isOpen()));
        s.hide();
        swings.put(lower, s);
    }

    // --- where the leaf stands (pure maths, see DoorSwingTest) ----------------------------------------------------

    /** The blockstate's y for this facing, as vanilla's door blockstates: east 0, south 90, west 180, north 270. */
    static int facingY(BlockFace facing) {
        return switch (facing) {
            case SOUTH -> 90;
            case WEST -> 180;
            case NORTH -> 270;
            default -> 0;
        };
    }

    /**
     * The display's pose for a door at its block's corner: the leaf model has its hinge axis at the model middle, so
     * the translation puts that axis on the door's hinge and the left rotation turns the leaf about it. In the
     * facing=east frame a shut leaf lies along the west face (turned -90 degrees from leaf space), an open left leaf
     * along the north face (0), an open right leaf along the south face (-180); the facing then turns the whole
     * door clockwise like the blockstate's y. The right rotation undoes the half turn item displays draw their item
     * with.
     */
    static Transformation pose(int facingY, boolean right, boolean open) {
        float px = PIVOT;
        float pz = right ? 16f - PIVOT : PIVOT;
        for (int k = 0; k < (facingY / 90) % 4; k++) {           // clockwise seen from above, about the middle
            float x = 16f - pz;
            pz = px;
            px = x;
        }
        double swing = open ? (right ? -Math.PI : 0.0) : -Math.PI / 2;
        Quaternionf left = new Quaternionf().rotateY((float) Math.toRadians(-facingY)).rotateY((float) swing);
        return new Transformation(new Vector3f(px / 16f, 0.5f, pz / 16f), left, new Vector3f(1f, 1f, 1f),
                new Quaternionf().rotateY((float) Math.PI));
    }
}
