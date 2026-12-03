package de.aetherion.tutorial.isle;

import de.aetherion.tutorial.TutorialPlugin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The bell on the summit that every newcomer rings (Robb, 2026-12-02: his brother did not recognise the old one, a
 * game bell half a block small in a block frame, in the dark before sunrise: "ne eigene art prop bauen ... und evt
 * auch minimal markieren").
 *
 * <p>The frame is a world prop like any other (pack: minecraft:turtle_scute 8445, listed in the world's
 * {@code decor.json} by tools/isle, shown by Core's WorldDecor). The bell is ours: an item display of the bell model
 * (8446, drawn in the frame's own model space) standing exactly where the frame stands, with the frame's turn, scale
 * and lift, so it hangs under the beam. A click box round the bell and its pull rope rings it (right or left click).
 *
 * <p>Ringing swings the bell about its hinge (where the yoke meets the beam): three full swings, one stroke at each
 * toll of the sunrise, then it dies away. The ringer hears the tolls from the sunrise scene; everybody else near
 * hears them from the bell.
 *
 * <p>The mark, for whoever still has to ring it and nobody else: the bell sways a little, as if the morning air moved
 * it, and wears a soft gold outline. Two bells hang in the same place for that: the plain one everybody sees and an
 * outlined one only those players see (the plain one is hidden from them), so the outline never shows to anyone
 * past the first step. The bell catches the light (full brightness) so it reads in the hour before sunrise.
 *
 * <p>Nothing here is saved or changes a block; nothing exists while nobody is near.
 */
final class MorningBell implements Listener {

    static final String TAG = "ae_morningbell_bell";
    private static final int FRAME = 8445;
    private static final int BELL = 8446;
    /** Where the bell hangs, from the model's middle (model blocks before scale): px (8, 18, 8). */
    private static final Vector3f HINGE = new Vector3f(0f, (18f - 8f) / 16f, 0f);
    private static final double SEE = 64.0;
    private static final Color OUTLINE = de.aetherion.core.api.GroundArrows.MARK_COLOR;
    /** One swing there and back (ticks): a toll every swing, at the sunrise's own beat (0, 44, 88). */
    private static final int PERIOD = 44;
    private static final int TOLLS = 3;
    private static final float SWING = (float) Math.toRadians(26.0);
    private static final int STEP = 2;
    /** The idle sway of a bell that waits for somebody: half a swing in this many ticks, this far. */
    private static final int SWAY = 30;
    private static final float SWAY_ANGLE = (float) Math.toRadians(3.0);

    private final TutorialPlugin plugin;
    private final Isle isle;
    private Location at;
    private float yaw;
    private float scale = 1f;
    private float lift = 1.5f;

    private ItemDisplay plain;
    private ItemDisplay lit;
    private Interaction rope;
    /** Ticks since the last pull, or -1 while the bell hangs still. */
    private int swing = -1;
    /** The ringers whose sunrise plays the tolls (they get none from the bell) while this swing lasts. */
    private final Set<UUID> quiet = new HashSet<>();
    private int age;
    private boolean swaying;
    private boolean swayOut;
    /** The outlined bell is tilted by the sway (the plain one never sways). */
    private boolean tilted;

    MorningBell(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
        sweep();
        load();
    }

    private void sweep() {
        for (Entity entity : isle.world().getEntities()) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
    }

    /** Where the frame stands, from the world's decor.json. Without a frame the summit keeps its block bell. */
    private void load() {
        World world = isle.world();
        File file = new File(world.getWorldFolder(), "decor.json");
        if (!file.isFile()) {
            return;
        }
        try {
            JsonElement root = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            Iterable<JsonElement> list = root.isJsonArray() ? root.getAsJsonArray()
                    : root.getAsJsonObject().has("props") ? root.getAsJsonObject().getAsJsonArray("props") : List.of();
            for (JsonElement element : list) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject o = element.getAsJsonObject();
                String item = o.has("item") ? o.get("item").getAsString() : "";
                int cmd = o.has("cmd") ? o.get("cmd").getAsInt() : 0;
                if (!item.endsWith("turtle_scute") || cmd != FRAME) {
                    continue;
                }
                at = new Location(world, num(o, "x", 0), num(o, "y", 64), num(o, "z", 0));
                yaw = (float) num(o, "yaw", 0);
                scale = (float) num(o, "scale", 1);
                lift = (float) num(o, "lift", 1.5);
                break;
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("The summit bell: decor.json could not be read: " + ex);
        }
        plugin.getLogger().info(at == null ? "The summit has no bell frame in decor.json: the block bell rings there."
                : "The summit bell hangs at " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + ".");
    }

    private static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? o.get(key).getAsDouble() : fallback;
    }

    // ------------------------------------------------------------------ every tick

    void tick() {
        if (at == null) {
            return;
        }
        age++;
        if (age % 10 == 1 || plain == null) {
            if (!watched()) {
                remove();
                return;
            }
            if (plain == null || !plain.isValid() || lit == null || !lit.isValid() || rope == null || !rope.isValid()) {
                remove();
                if (!spawn()) {
                    return;
                }
            }
            if (age % 10 == 1) {
                marks();
            }
        }
        if (swing >= 0) {
            ringing();
        } else if (age % SWAY == 0) {
            sway();
        }
    }

    private boolean watched() {
        if (!at.isChunkLoaded()) {
            return false;
        }
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= SEE * SEE) {
                return true;
            }
        }
        return false;
    }

    /** The outlined bell for whoever still has to ring it, the plain one for everybody else. */
    private void marks() {
        boolean anyone = false;
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(at) > SEE * SEE) {
                continue;
            }
            boolean waiting = isle.director().waitsForBell(player);
            anyone |= waiting;
            if (waiting) {
                if (!player.canSee(lit)) {
                    player.showEntity(plugin, lit);
                }
                if (player.canSee(plain)) {
                    player.hideEntity(plugin, plain);
                }
            } else {
                if (player.canSee(lit)) {
                    player.hideEntity(plugin, lit);
                }
                if (!player.canSee(plain)) {
                    player.showEntity(plugin, plain);
                }
            }
        }
        swaying = anyone;
    }

    /**
     * A bell that waits sways a little, only the outlined one (only who still has to ring it sees it move); one
     * nobody waits for comes to rest.
     */
    private void sway() {
        if (swaying) {
            swayOut = !swayOut;
            tilted = true;
            pose(swayOut ? SWAY_ANGLE : -SWAY_ANGLE, SWAY, false);
        } else if (tilted) {
            swayOut = false;
            tilted = false;
            pose(0f, SWAY, false);
        }
    }

    private void ringing() {
        int t = swing;
        swing++;
        if (t % PERIOD == 0 && t < PERIOD * TOLLS) {
            toll(t == 0 ? 0.9f : t == PERIOD ? 0.8f : 0.7f);
        }
        if (t % STEP != 0) {
            return;
        }
        // full swings through the tolls, then it dies away
        double fade = t <= PERIOD * TOLLS ? 1.0 : Math.exp(-(t - PERIOD * TOLLS) / 26.0);
        float angle = (float) (SWING * fade * Math.cos(2.0 * Math.PI * t / PERIOD));
        if (fade < 0.04) {
            swing = -1;
            quiet.clear();
            swayOut = false;
            tilted = false;
            pose(0f, 10, true);
            return;
        }
        pose(angle, t == 0 ? 4 : STEP, true);
    }

    private void toll(float pitch) {
        for (Player player : isle.world().getPlayers()) {
            if (quiet.contains(player.getUniqueId()) || player.getLocation().distanceSquared(at) > 48.0 * 48.0) {
                continue;
            }
            player.playSound(at, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1.8f, pitch);
            player.playSound(at, Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.8f, pitch);
        }
    }

    // ------------------------------------------------------------------ ringing

    /** Somebody pulled the rope: the bell swings and the lesson hears of it. */
    void ring(Player player) {
        boolean waiting = isle.director().waitsForBell(player);
        // a newcomer's pull always starts the swing (their sunrise tolls with it); anybody else only once it is still
        if (swing < 0 || swing > PERIOD * TOLLS || waiting) {
            if (swing < 0 || swing > PERIOD * TOLLS) {
                quiet.clear();
            }
            swing = 0;
            if (waiting) {
                // an earlier ringer's sunrise still tolls for them: they stay quiet too
                quiet.add(player.getUniqueId());
            }
        }
        isle.director().onBell(player);
    }

    private boolean click(Player player, Entity clicked) {
        if (rope == null || !clicked.equals(rope)) {
            return false;
        }
        ring(player);
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && click(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        if (click(event.getPlayer(), event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    /** True when the summit has the bell prop (the block bell is gone there). */
    boolean present() {
        return at != null;
    }

    /** The point the frame and the bell stand on, or null. */
    Location spot() {
        return at == null ? null : at.clone();
    }

    // ------------------------------------------------------------------ the displays

    private boolean spawn() {
        if (!at.isChunkLoaded()) {
            return false;
        }
        try {
            plain = isle.world().spawn(at, ItemDisplay.class, d -> dress(d, false));
            lit = isle.world().spawn(at, ItemDisplay.class, d -> dress(d, true));
            rope = isle.world().spawn(at.clone().add(0, 0.3 * scale / 1.25, 0), Interaction.class, i -> {
                i.setPersistent(false);
                i.addScoreboardTag(TAG);
                i.addScoreboardTag("NPC");
                i.setInteractionWidth(1.3f * scale / 1.25f);
                i.setInteractionHeight(2.45f * scale / 1.25f);
                i.setResponsive(true);
            });
        } catch (RuntimeException ex) {
            remove();
            return false;
        }
        tilted = false;
        swayOut = false;
        marks();
        return true;
    }

    private void dress(ItemDisplay d, boolean outlined) {
        d.setPersistent(false);
        d.addScoreboardTag(TAG);
        d.setItemStack(model());
        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        d.setBillboard(Display.Billboard.FIXED);
        d.setViewRange(1.5f);
        d.setShadowRadius(0f);
        d.setBrightness(new Display.Brightness(15, 15));
        d.setTeleportDuration(0);
        d.setTransformation(transform(0f));
        if (outlined) {
            d.setVisibleByDefault(false);
            d.setGlowing(true);
            d.setGlowColorOverride(OUTLINE);
        }
    }

    private static ItemStack model() {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(BELL);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** The frame's own transformation (Core WorldDecor), turned about the hinge by {@code angle}. */
    private Transformation transform(float angle) {
        Quaternionf face = new Quaternionf().rotateY((float) Math.toRadians(-yaw));
        Quaternionf turn = new Quaternionf().rotateX(angle);
        Vector3f moved = turn.transform(new Vector3f(HINGE));
        Vector3f shift = face.transform(new Vector3f(HINGE).sub(moved).mul(scale));
        Vector3f translation = new Vector3f(0f, lift, 0f).add(shift);
        // item displays draw their item turned half way round: the right rotation turns it back
        Quaternionf flip = new Quaternionf().rotateY((float) Math.PI);
        return new Transformation(translation, new Quaternionf(face).mul(turn), new Vector3f(scale, scale, scale), flip);
    }

    /** Turns the bell on its hinge: both displays, or only the outlined one ({@code both} false: the sway). */
    private void pose(float angle, int ticks, boolean both) {
        for (ItemDisplay d : both ? new ItemDisplay[] {plain, lit} : new ItemDisplay[] {lit}) {
            if (d != null && d.isValid()) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(ticks);
                d.setTransformation(transform(angle));
            }
        }
    }

    private void remove() {
        for (Entity e : new Entity[] {plain, lit, rope}) {
            if (e != null) {
                e.remove();
            }
        }
        plain = null;
        lit = null;
        rope = null;
    }

    void clear() {
        remove();
        sweep();
    }
}
