package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

/**
 * A marker's column of light, our own: one item display of the pack's {@code light_pillar} model (two see-through
 * tubes of moon light and a ring round the foot), drawn full bright, turning slowly. It stands where a vanilla
 * beacon beam or a column of particles would have marked a spot (Robb 2026-12-09: no beacon beams of our making,
 * and no vanilla particles anywhere).
 *
 * <p>The pillar is shown to nobody until {@link #show(Player)}; the owner decides who sees it and calls
 * {@link #tick()} now and then (any rhythm of a second or faster) so it turns and so a pillar whose chunk went
 * away is noticed ({@link #alive()}). It is never saved with the world.
 */
public final class LightPillar {

    public static final String TAG = "ae_light_pillar";

    /** The model's code on turtle scute (gen_world_props.py: {@code light_pillar}). */
    private static final int MODEL = 8476;
    /** The model's own height in blocks, from the display's position up. */
    private static final float MODEL_HEIGHT = 1.5f;
    /** A sixth of a turn every three seconds: once round in eighteen. */
    private static final int TURN_TICKS = 60;
    private static final float TURN = (float) (Math.PI / 3.0);

    private final Plugin plugin;
    private final ItemDisplay display;
    private final float width;
    private final float height;
    private final Set<UUID> viewers = new HashSet<>();
    private int turnedAt;
    private int steps;

    private LightPillar(Plugin plugin, ItemDisplay display, float width, float height) {
        this.plugin = plugin;
        this.display = display;
        this.width = width;
        this.height = height;
        this.turnedAt = Bukkit.getCurrentTick();
    }

    /**
     * Stands a pillar on {@code foot}: {@code height} blocks tall, its ring {@code width} blocks across (the light
     * itself is a third of that). Returns null where the world cannot take it (chunk not loaded).
     */
    public static LightPillar at(Plugin plugin, Location foot, double width, double height) {
        World world = foot.getWorld();
        if (world == null || !world.isChunkLoaded(foot.getBlockX() >> 4, foot.getBlockZ() >> 4)) {
            return null;
        }
        float w = (float) Math.max(0.4, width / 2.5);       // the model's ring is 2.5 blocks across at scale 1
        float h = (float) Math.max(1.0, height);
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(MODEL);
        item.setItemMeta(meta);
        ItemDisplay display = world.spawn(foot, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setShadowRadius(0f);
            d.setViewRange(1.3f);
            d.setTransformation(shape(w, h, 0));
        });
        return new LightPillar(plugin, display, w, h);
    }

    private static Transformation shape(float width, float height, int steps) {
        return new Transformation(new Vector3f(), new Quaternionf().rotateY(steps * TURN),
                new Vector3f(width, height / MODEL_HEIGHT, width), new Quaternionf());
    }

    public boolean alive() {
        return display.isValid();
    }

    /** Turns the pillar on when it is time, and forgets viewers who left. */
    public void tick() {
        if (!display.isValid()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now - turnedAt >= TURN_TICKS) {
            turnedAt = now;
            // twelve sixths before the numbers repeat: a quaternion comes round after two turns, so every
            // step is the same short sixth for the client and the pillar never swings back
            steps = (steps + 1) % 12;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(TURN_TICKS);
            display.setTransformation(shape(width, height, steps));
        }
        for (Iterator<UUID> it = viewers.iterator(); it.hasNext(); ) {
            Player player = Bukkit.getPlayer(it.next());
            if (player == null || player.getWorld() != display.getWorld()) {
                it.remove();
            }
        }
    }

    public void show(Player player) {
        if (display.isValid() && viewers.add(player.getUniqueId())) {
            player.showEntity(plugin, display);
        }
    }

    public void hide(Player player) {
        if (viewers.remove(player.getUniqueId()) && display.isValid()) {
            player.hideEntity(plugin, display);
        }
    }

    public boolean shownTo(Player player) {
        return viewers.contains(player.getUniqueId());
    }

    public boolean unseen() {
        return viewers.isEmpty();
    }

    public void remove() {
        viewers.clear();
        if (display.isValid()) {
            display.remove();
        }
    }

    /** Takes away pillars a crashed run left in a world (they are not saved, so this finds none in a clean start). */
    public static int sweep(World world) {
        int gone = 0;
        for (Entity entity : world.getEntitiesByClass(ItemDisplay.class)) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
                gone++;
            }
        }
        return gone;
    }
}
