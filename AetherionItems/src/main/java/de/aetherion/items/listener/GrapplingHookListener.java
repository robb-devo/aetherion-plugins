package de.aetherion.items.listener;

import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.Vfx;

import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The grappling hook. A right click throws its head: a modelled grapnel that flies out of the hand, spinning, on
 * its line, bites into what it meets (a wall, a ceiling, a monster) and pulls its owner all the way there. Where
 * it bit into a wall just under an edge, the pull ends with a lift over that edge, so the owner stands on the
 * ledge instead of sliding down the wall under it. A throw that finds nothing flies out, hangs and comes back.
 *
 * <p>Robb: "enterhacken brauch eine eigene textur, is aber schonmal sehr gut soweit. kann man hier evt mehr raus
 * holen ?" The pull itself (its speed, its reach, sneak lets go) is what it was. What it shows is its own now:
 * the head and the line are the models of the set "hook" (BossEngine/tools/bossforge/props.py), no glass bead and
 * no outline that is seen through walls.
 */
public final class GrapplingHookListener implements Listener {

    private static final String ID = "grappling_hook";
    private static final double RANGE = 42.0;
    private static final long COOLDOWN_MS = 550L;
    private static final double ARRIVE_DIST = 1.25;
    private static final int MAX_PULL_TICKS = 90;
    /** Blocks a tick: the head on its way out, and on its way back into the hand. */
    private static final double SHOT_SPEED = 6.0;
    private static final double RETURN_SPEED = 8.0;
    /** How far a throw that finds nothing flies before it comes back. */
    private static final double MISS_REACH = 24.0;
    private static final Color LINE = Color.fromRGB(90, 210, 230);

    /**
     * The hook's own models, CustomModelData on {@link #MODEL_ITEM}: the rows "hook/head" and "hook/line" of
     * BossEngine/tools/bossforge/prop_codes.json (GrapplingHookModelTest holds the two files together).
     */
    static final Material MODEL_ITEM = Material.MUSIC_DISC_RELIC;
    static final int HEAD_MODEL = 9328;
    static final int LINE_MODEL = 9329;
    /** A prop is modelled 32 pixels to a block and an item display shows a model half as large, turned round. */
    private static final float PROP_SCALE = 0.5f;
    private static final Quaternionf HALF_TURN = new Quaternionf().rotateY((float) Math.PI);
    private static final Vector3f FORWARD = new Vector3f(0f, 0f, 1f);
    private static final float HEAD_SIZE = 1.7f;
    private static final float LINE_THICK = 2.6f;
    /** The line is laid in pieces at most this long, so its twist is never stretched into streaks. */
    private static final double SEGMENT = 1.5;
    /** From the middle of the head back to the ring the line is tied to, in blocks. */
    private static final float RING = 0.5f;

    private static final int OUT = 0;
    private static final int PULL = 1;
    private static final int BACK = 2;

    private static final List<Display> LIVE = new CopyOnWriteArrayList<>();
    private static GrapplingHookListener instance;

    private final JavaPlugin plugin;
    private final Map<UUID, Long> cooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Cast> casts = new ConcurrentHashMap<>();

    public GrapplingHookListener(JavaPlugin plugin) {
        this.plugin = plugin;
        instance = this;
    }

    public static void shutdown() {
        if (instance != null) {
            for (Cast cast : instance.casts.values()) {
                cast.remove();
            }
            instance.casts.clear();
            instance.cooldown.clear();
            instance = null;
        }
        for (Display display : LIVE) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        LIVE.clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        EquipmentSlot hand = event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
        if (hand != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!isHook(player.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        if (player.isSneaking()) {
            letGo(player);
            return;
        }
        fire(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onFish(org.bukkit.event.player.PlayerFishEvent event) {
        if (!isHook(event.getPlayer().getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            letGo(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Cast cast = casts.remove(event.getPlayer().getUniqueId());
        if (cast != null) {
            cast.remove();
        }
        cooldown.remove(event.getPlayer().getUniqueId());
    }

    private void fire(Player player) {
        UUID id = player.getUniqueId();
        Long next = cooldown.get(id);
        if (next != null && System.currentTimeMillis() < next) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.3f, 1.6f);
            return;
        }
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        World world = eye.getWorld();
        if (world == null) {
            return;
        }
        if (noHold(world)) {
            boolean german = de.aetherion.core.api.AetherServices.german(player);
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    german ? "Der Haken findet hier keinen Halt." : "The hook finds no hold here.",
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.4f, 0.55f);
            return;
        }
        // a throw while the hook is still out: the old cast is dropped where it is and the head flies anew
        Cast existing = casts.remove(id);
        if (existing != null) {
            existing.remove();
        }
        RayTraceResult hit = world.rayTrace(eye, dir, RANGE, FluidCollisionMode.NEVER, true, 0.3,
                entity -> entity instanceof Enemy && entity instanceof LivingEntity living && !living.isDead()
                        && entity.isValid());
        cooldown.put(id, System.currentTimeMillis() + COOLDOWN_MS);
        Cast cast;
        if (hit != null && hit.getHitEntity() instanceof LivingEntity prey) {
            cast = new Cast(player, prey.getLocation().add(0, prey.getHeight() * 0.6, 0), true, prey, null, null);
        } else if (hit != null && hit.getHitPosition() != null && hit.getHitBlock() != null) {
            Location latch = hit.getHitPosition().toLocation(world);
            BlockFace face = hit.getHitBlockFace();
            if (face != null) {
                latch.add(face.getDirection().multiply(0.15));
            }
            cast = new Cast(player, latch, true, null, hit.getHitBlock(), face);
        } else {
            cast = new Cast(player, eye.clone().add(dir.clone().multiply(MISS_REACH)), false, null, null, null);
        }
        casts.put(id, cast);
        cast.start(player);
        de.aetherion.core.api.Vfx.own(player, "hook.shoot", 0.8f, 1.0f);
    }

    /**
     * Worlds where a pull would skip what is built to be walked: the tutorial isle, the old dungeon worlds and the
     * instanced boss arenas. Open worlds (main world, islands, mines, Exile) keep the hook, and so does the Deep: the
     * Undercroft and every run ({@code aedun_*}) (Robb 2026-12-18: "grappling hook und sowas alles, soll hier
     * funktionieren").
     */
    static boolean noHold(World world) {
        String w = world.getName().toLowerCase(java.util.Locale.ROOT);
        return w.equals("morningbell") || w.startsWith("dungeon") || w.contains("_dungeon")
                || w.equals("helios_requiem") || w.equals("world_eater") || w.equals("ashen_void");
    }

    /** Sneak lets go: the pull stops where it is and the head comes back into the hand. */
    private void letGo(Player player) {
        Cast cast = casts.get(player.getUniqueId());
        if (cast != null && cast.phase != BACK) {
            cast.comeBack();
            player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.5f, 1.1f);
        }
    }

    private static boolean isHook(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        String stamped = stack.getItemMeta().getPersistentDataContainer().get(
                AetherKeys.namespaced("aetherion", "test_gear"),
                PersistentDataType.STRING
        );
        return ID.equalsIgnoreCase(stamped);
    }

    /** Where the hand that throws is: a little before the shoulder, on the side of the main hand. */
    private static Location hand(Player player) {
        Location eye = player.getEyeLocation();
        double yaw = Math.toRadians(eye.getYaw());
        Vector forward = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        double side = player.getMainHand() == MainHand.LEFT ? -0.38 : 0.38;
        return eye.add(right.multiply(side)).add(forward.multiply(0.35)).add(0, -0.5, 0);
    }

    /** The matrix that shows a hook prop with its own origin at {@code at}: see BossEngine's BossProps.frame. */
    private static Matrix4f frame(Vector3f at, Quaternionf rot, float sx, float sy, float sz, float centreZ) {
        return new Matrix4f().translation(at).rotate(rot).scale(sx, sy, sz).translate(0f, 0f, centreZ)
                .rotate(HALF_TURN).scale(PROP_SCALE);
    }

    /** One throw of the hook: its head, its line, and where it is in its flight, its pull or its way back. */
    private final class Cast {
        private final UUID playerId;
        /** Where every piece of this cast stands; the pieces themselves are moved by their matrices. */
        private final Location anchor;
        private final Location target;
        private final boolean holds;
        private final LivingEntity prey;
        private final Block bitten;
        private final BlockFace face;
        private final List<ItemDisplay> line = new ArrayList<>();
        private ItemDisplay head;
        private Location headAt;
        private Quaternionf headRot;
        private float spin;
        private int phase = OUT;
        private int tick;
        private int budget;
        private double arrive = ARRIVE_DIST;
        private BukkitTask task;

        Cast(Player player, Location target, boolean holds, LivingEntity prey, Block bitten, BlockFace face) {
            this.playerId = player.getUniqueId();
            this.target = target.clone();
            this.holds = holds;
            this.prey = prey;
            this.bitten = bitten;
            this.face = face;
            Location from = hand(player);
            this.anchor = new Location(from.getWorld(), from.getX(), from.getY(), from.getZ());
            this.headAt = anchor.clone();
        }

        void start(Player player) {
            World world = anchor.getWorld();
            if (world == null) {
                return;
            }
            double reach = Math.max(1.0, anchor.distance(target));
            int pieces = Math.max(2, Math.min(30, (int) Math.ceil(reach / SEGMENT)));
            head = piece(HEAD_MODEL, false);
            for (int i = 0; i < pieces; i++) {
                line.add(piece(LINE_MODEL, true));
            }
            draw(hand(player), 0);
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        }

        private ItemDisplay piece(int model, boolean lit) {
            ItemStack stack = new ItemStack(MODEL_ITEM);
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                meta.setCustomModelData(model);
                stack.setItemMeta(meta);
            }
            ItemDisplay display = anchor.getWorld().spawn(anchor, ItemDisplay.class, spawned -> {
                spawned.setItemStack(stack);
                spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                spawned.setPersistent(false);
                spawned.setGravity(false);
                spawned.setBillboard(Display.Billboard.FIXED);
                spawned.setShadowRadius(0f);
                spawned.setShadowStrength(0f);
                spawned.setViewRange(2.0f);
                spawned.setTeleportDuration(0);
                spawned.setInterpolationDelay(0);
                spawned.setInterpolationDuration(0);
                if (lit) {
                    spawned.setBrightness(new Display.Brightness(15, 15));
                }
                spawned.setTransformationMatrix(new Matrix4f().scale(0.001f));
            });
            LIVE.add(display);
            return display;
        }

        /** Where the hook bites, now: a monster moves, a wall does not. */
        private Location aim() {
            if (prey != null && prey.isValid() && !prey.isDead()) {
                return prey.getLocation().add(0, prey.getHeight() * 0.6, 0);
            }
            return target;
        }

        void tick() {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player == null || !player.isOnline() || player.isDead() || player.getWorld() != anchor.getWorld()) {
                drop();
                return;
            }
            Location hand = hand(player);
            if (phase == OUT) {
                Location to = aim();
                Vector left = to.toVector().subtract(headAt.toVector());
                if (left.length() <= SHOT_SPEED) {
                    headAt = to.clone();
                    if (holds) {
                        bite(player, hand);
                    } else {
                        phase = BACK;
                        boolean german = de.aetherion.core.api.AetherServices.german(player);
                        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                                german ? "Kein Halt in Reichweite." : "Nothing to latch.",
                                net.kyori.adventure.text.format.NamedTextColor.GRAY));
                        de.aetherion.core.api.Vfx.own(player, "hook.miss", 0.7f, 1.0f);
                    }
                } else {
                    headAt.add(left.normalize().multiply(SHOT_SPEED));
                }
                spin += 0.9f;
            } else if (phase == PULL) {
                pull(player);
            } else {
                Vector home = hand.toVector().subtract(headAt.toVector());
                if (home.length() <= RETURN_SPEED) {
                    player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 0.5f, 1.5f);
                    drop();
                    return;
                }
                headAt.add(home.normalize().multiply(RETURN_SPEED));
            }
            draw(hand, 1);
        }

        /** The head is there: it bites, the line goes taut, and from here on its owner is pulled. */
        private void bite(Player player, Location hand) {
            phase = PULL;
            tick = 0;
            Vector3f along = new Vector3f((float) (headAt.getX() - hand.getX()), (float) (headAt.getY() - hand.getY()),
                    (float) (headAt.getZ() - hand.getZ()));
            if (along.lengthSquared() > 1.0e-6f) {
                headRot = new Quaternionf().rotationTo(FORWARD, along.normalize()).rotateZ(spin);
            }
            double distance = headAt.distance(player.getLocation().add(0, 0.9, 0));
            /* ~1 block / tick at cruise — never starve long shots. */
            budget = Math.min(MAX_PULL_TICKS, Math.max(18, (int) Math.ceil(distance / 0.85) + 8));
            if (prey != null) {
                arrive = Math.max(ARRIVE_DIST, prey.getWidth() * 0.5 + 1.0);
                Vfx.spark(headAt, LINE, 0.9);
                de.aetherion.core.api.Vfx.own(headAt, "hook.grab", 0.8f, 1.0f);
            } else {
                BlockData data = bitten == null ? null : bitten.getBlockData();
                if (data != null && !data.getMaterial().isAir()) {
                    Vfx.chips(headAt, data, 8, 0.45);
                }
                Vfx.spark(headAt, LINE, 0.7);
                de.aetherion.core.api.Vfx.own(headAt, "hook.bite", 0.8f, 1.0f);
            }
            de.aetherion.core.api.Vfx.own(player, "hook.pull", 0.6f, 1.0f);
        }

        private void pull(Player player) {
            if (player.isSneaking() || (prey != null && (!prey.isValid() || prey.isDead()))) {
                comeBack();
                return;
            }
            tick++;
            Location latch = aim();
            if (prey != null) {
                headAt = latch.clone();
            }
            Location from = player.getLocation().add(0, 0.9, 0);
            Vector delta = latch.toVector().subtract(from.toVector());
            double dist = delta.length();
            if (dist <= arrive || tick >= budget) {
                /* Arrived, or out of time: a last push toward the latch instead of dying mid-air. */
                land(player, delta);
                comeBack();
                return;
            }
            double progress = Math.min(1.0, tick / (double) budget);
            double speed = 0.72 + 1.05 * progress;
            Vector pull = delta.normalize().multiply(Math.min(speed, dist * 0.55));
            Vector current = player.getVelocity();
            player.setVelocity(current.multiply(0.28).add(pull));
            player.setFallDistance(0f);
        }

        private void land(Player player, Vector delta) {
            double lift = vault(player);
            if (lift > 0 && face != null) {
                // over the edge it bit under: up, and a step onto the ledge
                player.setVelocity(face.getDirection().multiply(-0.3).setY(lift));
            } else if (prey != null) {
                player.setVelocity(delta.lengthSquared() > 0.01 ? delta.normalize().multiply(0.28) : new Vector(0, 0.08, 0));
            } else {
                // a little hop at the end, about a block (Robb 2026-12-10: "beim ankommen ca 1 block hoch ziehen, so
                // dass man 1 block tiefer als das ziel landen kann"): a latch just over a step still gets you onto it
                Vector on = delta.lengthSquared() > 0.01 ? delta.normalize().multiply(0.28) : new Vector();
                player.setVelocity(on.setY(Math.max(on.getY(), 0.46)));
            }
            player.setFallDistance(0f);
            if (lift > 0 && face != null) {
                de.aetherion.core.api.Vfx.own(player, "hook.lift", 0.7f, 1.0f);
            } else {
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.35f, 1.6f);
                player.playSound(headAt, Sound.BLOCK_CHAIN_PLACE, 0.55f, 1.4f);
            }
        }

        /**
         * The lift that carries the owner over the edge the hook bit under: the hook is in the side of a wall,
         * the top of that wall is at most three blocks further up and there is room to stand on it. 0 when there is
         * no such ledge (a ceiling, a floor, a monster, a wall that goes on up).
         */
        private double vault(Player player) {
            if (prey != null || bitten == null || face == null || face.getModY() != 0) {
                return 0;
            }
            Block top = bitten;
            for (int rise = 0; rise < 3 && !top.getRelative(BlockFace.UP).isPassable(); rise++) {
                top = top.getRelative(BlockFace.UP);
            }
            Block feet = top.getRelative(BlockFace.UP);
            if (!feet.isPassable() || !feet.getRelative(BlockFace.UP).isPassable()) {
                return 0;
            }
            double climb = top.getY() + 1.0 - player.getLocation().getY();
            if (climb <= 0.1 || climb > 4.2) {
                return 0;
            }
            // one block more than the ledge asks for: the arrival lifts you over it with room to spare
            return Math.min(0.95, Math.sqrt(0.16 * (climb + 1.0)) * 1.1);
        }

        /** The hook lets go of what it bit and flies back into the hand. */
        void comeBack() {
            phase = BACK;
        }

        /**
         * Lays the head and the line for this tick: the line runs from the hand to the ring of the head, in
         * pieces of equal length; {@code glide} is the ticks the client takes to get there.
         */
        private void draw(Location hand, int glide) {
            Vector3f h = offset(hand);
            Vector3f p = offset(headAt);
            Vector3f along = new Vector3f(p).sub(h);
            float length = along.length();
            if (length < 1.0e-3f) {
                along.set(FORWARD);
            } else {
                along.div(length);
            }
            Quaternionf rot = new Quaternionf().rotationTo(FORWARD, along);
            Quaternionf turned = phase == PULL && headRot != null ? headRot : new Quaternionf(rot).rotateZ(spin);
            push(head, frame(p, turned, HEAD_SIZE, HEAD_SIZE, HEAD_SIZE, 0f), glide);
            float rope = Math.max(0.05f, length - RING * HEAD_SIZE * 0.6f);
            float each = rope / line.size();
            for (int i = 0; i < line.size(); i++) {
                Vector3f at = new Vector3f(along).mul(each * i).add(h);
                push(line.get(i), frame(at, rot, LINE_THICK, LINE_THICK, each, 0.5f), glide);
            }
        }

        private Vector3f offset(Location at) {
            return new Vector3f((float) (at.getX() - anchor.getX()), (float) (at.getY() - anchor.getY()),
                    (float) (at.getZ() - anchor.getZ()));
        }

        private void push(ItemDisplay display, Matrix4f matrix, int glide) {
            if (display == null || !display.isValid()) {
                return;
            }
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(glide);
            display.setTransformationMatrix(matrix);
        }

        /** The cast is over: nothing of it stays in the world. */
        private void drop() {
            remove();
            casts.remove(playerId, this);
        }

        void remove() {
            if (task != null) {
                task.cancel();
                task = null;
            }
            if (head != null) {
                LIVE.remove(head);
                if (head.isValid()) {
                    head.remove();
                }
                head = null;
            }
            for (ItemDisplay piece : line) {
                LIVE.remove(piece);
                if (piece != null && piece.isValid()) {
                    piece.remove();
                }
            }
            line.clear();
        }
    }
}
