package de.aetherion.fishing.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.Vfx;
import de.aetherion.fishing.Feed;
import de.aetherion.fishing.FishingSkills;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The waters' levels and their gates (Skywater, 2026-12-12). The lake is one body of water and a player can swim, so
 * the lock is a rule, not a wall: <em>nothing bites in a water you have not opened</em>. A water opens at a Fishing
 * level ({@code fish-waters-gates.waters.<id>.level}, one table written by the isle generator's {@code places.py}),
 * and when it has a gate, once the player walked up to that gate with the level (the gate swings open for them, the
 * strand's step is done). Below the level the deck or islet behind a gate sends the player back in front of it with
 * a note under the compass; a cast into a shut water sits still and the Feed says what opens it.
 *
 * <p>The gate props are this class's. Since 2026-12-19 (Robb: "die Tore ... etwas smoother", "die Props wirklich auf
 * dem Steg bzw Boden") a gate is a frame ({@code pier_gate_frame} 8526: piles, lintel, sign; everyone sees it) and two
 * leaves ({@code pier_gate_leaf} 8527) per state, shut and swung open, hidden by default; every player is shown the
 * pair that fits them, and the moment a gate opens for someone its leaves swing open for them in a glide. Each gate is
 * fitted to the walkway it stands on ({@link Fit}): centred on it, its piles on the walkway's outer cells, on top of a
 * slab where the path is slabs. WorldDecor never draws them.
 */
public final class FishGates implements Listener {

    /** Steps on the profile: {@code gate_<water>} once its gate was opened. */
    static final String GATE = "gate_";
    static final int FRAME_CMD = 8526;
    static final int LEAF_CMD = 8527;
    /** The model's piles stand this far either side of its middle (blocks at scale 1.5: 21.6 px from the middle). */
    static final double MODEL_PILE = 21.6 / 16.0 * 1.5;
    private static final float SCALE = 1.5f;
    private static final int SWING_TICKS = 16;
    private static final String TAG = "ae_fish_gate";
    private static final double OPEN_REACH = 4.5d;
    private static final long NOTE_COOLDOWN_MS = 6_000L;
    private static final long CAST_NOTE_COOLDOWN_MS = 20_000L;
    /** Gates further away than this are not kept in step for a player (their client does not draw them anyway). */
    private static final double SHOW_RANGE = 96.0d;

    /** One water's lock: its level and, for most, the gate on the way to it. */
    public record Lock(String water, int level, Location gate, float yaw, Location front,
                       double x1, double z1, double x2, double z2, int minY) {

        boolean gated() {
            return gate != null && front != null;
        }

        /** Standing on the deck or islet behind the gate (from its floor up). */
        boolean behind(Location at) {
            return gate != null && at.getY() >= minY && at.getY() < minY + 40
                    && at.getX() >= x1 && at.getX() < x2 + 1 && at.getZ() >= z1 && at.getZ() < z2 + 1;
        }
    }

    private final FishIsle isle;
    private final Map<String, Lock> locks = new LinkedHashMap<>();
    private final Map<String, Location> marks = new HashMap<>();
    /** Per gate: frame, shut left, shut right, open left, open right. */
    private final Map<String, ItemDisplay[]> bodies = new HashMap<>();
    /** Per gate: how it sits on its walkway. */
    private final Map<String, Fit> fits = new HashMap<>();
    /** player:water while that gate's leaves swing for that player. */
    private final Set<String> swinging = ConcurrentHashMap.newKeySet();
    /** Per player: the bodies they are shown. */
    private final Map<UUID, Set<UUID>> shownTo = new ConcurrentHashMap<>();
    private final Map<String, Long> noted = new ConcurrentHashMap<>();
    private final Set<String> toldReady = ConcurrentHashMap.newKeySet();
    private BukkitTask task;

    FishGates(FishIsle isle) {
        this.isle = isle;
        reload();
    }

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 40L, 10L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        clearBodies();
    }

    /** Re-read {@code fish-waters-gates} (start, config reload). */
    void reload() {
        clearBodies();
        locks.clear();
        marks.clear();
        ConfigurationSection root = isle.plugin().getConfig().getConfigurationSection("fish-waters-gates");
        if (root == null) {
            return;
        }
        World world = Bukkit.getWorld(root.getString("world", "world"));
        if (world == null) {
            return;
        }
        ConfigurationSection markSection = root.getConfigurationSection("marks");
        if (markSection != null) {
            for (String key : markSection.getKeys(false)) {
                Location at = point(world, markSection.getString(key));
                if (at != null) {
                    marks.put(key.toLowerCase(Locale.ROOT), at);
                }
            }
        }
        ConfigurationSection waters = root.getConfigurationSection("waters");
        if (waters == null) {
            return;
        }
        for (String id : waters.getKeys(false)) {
            ConfigurationSection w = waters.getConfigurationSection(id);
            if (w == null) {
                continue;
            }
            double[] box = LakeText.numbers(w.getString("box"), 4);
            Location gate = point(world, w.getString("gate"));
            Location front = point(world, w.getString("front"));
            if (front != null && gate != null) {
                front.setYaw(yawTowards(front, gate));
            }
            locks.put(id.toLowerCase(Locale.ROOT), new Lock(id.toLowerCase(Locale.ROOT), Math.max(0, w.getInt("level", 0)),
                    gate, (float) w.getDouble("yaw", 0.0d), front,
                    box == null ? 0 : Math.min(box[0], box[2]), box == null ? 0 : Math.min(box[1], box[3]),
                    box == null ? 0 : Math.max(box[0], box[2]), box == null ? 0 : Math.max(box[1], box[3]),
                    w.getInt("min-y", gate == null ? 0 : gate.getBlockY() - 1)));
        }
        isle.plugin().getLogger().info("Fishing Isle gates: " + locks.size() + " waters with a level, "
                + locks.values().stream().filter(Lock::gated).count() + " gates, " + marks.size() + " marks.");
    }

    // ------------------------------------------------------------------ reads

    /** The Fishing level a water opens at (0: always open, or unknown). */
    public int levelOf(String water) {
        Lock lock = water == null ? null : locks.get(water.toLowerCase(Locale.ROOT));
        return lock == null ? 0 : lock.level();
    }

    public Lock lock(String water) {
        return water == null ? null : locks.get(water.toLowerCase(Locale.ROOT));
    }

    public List<Lock> all() {
        return List.copyOf(locks.values());
    }

    /** True when this player may fish this water: the level and, when it has one, its gate opened. */
    public boolean open(Player player, String water) {
        Lock lock = lock(water);
        if (lock == null || lock.level() <= 0) {
            return true;
        }
        return FishingSkills.level(player) >= lock.level() && (!lock.gated() || opened(player, lock));
    }

    /** The gate was walked to with the level (gateless waters: the level is enough). */
    public boolean opened(Player player, Lock lock) {
        return lock == null || lock.level() <= 0 || !lock.gated() || isle.profiles().of(player).did(GATE + lock.water());
    }

    public boolean mayPass(Player player, Lock lock) {
        return lock == null || lock.level() <= 0 || staff(player) || FishingSkills.level(player) >= lock.level();
    }

    /**
     * A cast just settled in a water this player has not opened: the HUD tag for the bobber (and a Feed note, not every
     * cast), else null.
     */
    String closed(Player player, Location hook) {
        Waters.Water water = isle.waters().at(hook);
        if (water == null || open(player, water.id())) {
            return null;
        }
        Lock lock = lock(water.id());
        boolean levelOk = FishingSkills.level(player) >= lock.level();
        String key = "cast:" + player.getUniqueId() + ":" + water.id();
        long now = System.currentTimeMillis();
        Long last = noted.get(key);
        if (last == null || now - last > CAST_NOTE_COOLDOWN_MS) {
            noted.put(key, now);
            Feed.note(player, BarChrome.Icon.GATE, NamedTextColor.GOLD, 140, "§6" + water.name(),
                    levelOk ? Feed.t(player, "§fNothing bites here until its gate is open.",
                            "§fHier beißt nichts, bis sein Tor offen ist.")
                            : Feed.t(player, "§fOpens at Fishing " + lock.level() + " §7· you: " + FishingSkills.level(player),
                            "§fÖffnet bei Fishing " + lock.level() + " §7· du: " + FishingSkills.level(player)),
                    levelOk ? Feed.t(player, "§7Walk up to its gate; it swings open for you.",
                            "§7Geh zu seinem Tor; es schwingt für dich auf.")
                            : Feed.t(player, "§7Fish the waters you have open; every catch brings you closer.",
                            "§7Angle in den offenen Gewässern; jeder Fang bringt dich näher."));
        }
        return levelOk ? Feed.t(player, "§6gate shut", "§6Tor zu") : Feed.t(player, "§6Fishing " + lock.level(), "§6Fishing " + lock.level());
    }

    /**
     * A spot for the strand's arrow ({@code FishAccess#fishIsleSpot}): {@code gate_<water>}, {@code front_<water>},
     * {@code water_<water>}, {@code mark_<mark>}; null when unknown.
     */
    public Location spot(String key) {
        if (key == null) {
            return null;
        }
        String k = key.toLowerCase(Locale.ROOT);
        if (k.startsWith("mark_")) {
            Location at = marks.get(k.substring(5));
            return at == null ? null : at.clone();
        }
        if (k.startsWith("water_")) {
            Waters.Water water = isle.waters().byId(k.substring(6));
            return water == null ? null : water.center(LakeWorld.world());
        }
        int cut = k.indexOf('_');
        if (cut < 0) {
            return null;
        }
        Lock lock = lock(k.substring(cut + 1));
        if (lock == null) {
            return null;
        }
        Location at = switch (k.substring(0, cut)) {
            case "gate" -> lock.gate();
            case "front" -> lock.front();
            default -> null;
        };
        return at == null ? null : at.clone();
    }

    public Location mark(String key) {
        Location at = key == null ? null : marks.get(key.toLowerCase(Locale.ROOT));
        return at == null ? null : at.clone();
    }

    // ------------------------------------------------------------------ the gate

    private static boolean staff(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    /** The highest-level shut gate whose deck or islet holds this spot, or null. */
    private Lock shutBehind(Player player, Location at) {
        Lock best = null;
        for (Lock lock : locks.values()) {
            if (lock.gated() && lock.behind(at) && !mayPass(player, lock) && (best == null || lock.level() > best.level())) {
                best = lock;
            }
        }
        return best;
    }

    /** Behind a gate below its level: back in front of it at once. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to == null || (to.getBlockX() == from.getBlockX() && to.getBlockY() == from.getBlockY()
                && to.getBlockZ() == from.getBlockZ())) {
            return;
        }
        Player player = event.getPlayer();
        if (staff(player) || !LakeWorld.onIsle(to) || player.isInsideVehicle()) {
            return;
        }
        Lock lock = shutBehind(player, to);
        if (lock != null && !lock.behind(from)) {
            event.setTo(back(lock, to));
            refuse(player, lock);
        }
    }

    /** Hooks, pearls, a ride: landing behind a shut gate sends the player in front of it. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();
        Player player = event.getPlayer();
        if (to == null || staff(player) || event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || event.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) {
            return;
        }
        Lock lock = shutBehind(player, to);
        if (lock != null) {
            event.setTo(back(lock, to));
            refuse(player, lock);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        shownTo.remove(id);
        String prefix = id.toString();
        noted.keySet().removeIf(key -> key.contains(prefix));
        toldReady.removeIf(key -> key.startsWith(prefix));
    }

    private void tick() {
        keepBodies();
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean here = LakeWorld.onIsle(player);
            showBodies(player, here);
            if (!here || staff(player)) {
                continue;
            }
            Location at = player.getLocation();
            // up there without the level (a lag, a wave, a jump): back in front of the gate
            if (player.isOnGround() && !player.isInsideVehicle()) {
                Lock lock = shutBehind(player, at);
                if (lock != null) {
                    player.teleport(back(lock, at), PlayerTeleportEvent.TeleportCause.PLUGIN);
                    refuse(player, lock);
                    continue;
                }
            }
            boolean told = false;
            for (Lock lock : sortedByLevel()) {
                if (!lock.gated() || opened(player, lock) || !mayPass(player, lock)) {
                    continue;
                }
                if (near(at, lock.gate(), OPEN_REACH)) {
                    open(player, lock);
                } else if (!told && toldReady.add(player.getUniqueId() + ":" + lock.water())) {
                    Waters.Water water = isle.waters().byId(lock.water());
                    String name = water == null ? lock.water() : water.name();
                    Feed.note(player, BarChrome.Icon.GATE_OPEN, NamedTextColor.GOLD, 160, "§6" + name + " §7· Fishing " + lock.level(),
                            Feed.t(player, "§fIts gate opens for you now.", "§fSein Tor öffnet sich jetzt für dich."),
                            Feed.t(player, "§7Walk up to it; then the fish there bite for you.",
                                    "§7Geh hin; dann beißen die Fische dort für dich."));
                    told = true;
                }
            }
        }
    }

    private List<Lock> sortedByLevel() {
        List<Lock> out = new ArrayList<>(locks.values());
        out.sort((a, b) -> Integer.compare(a.level(), b.level()));
        return out;
    }

    private static boolean near(Location here, Location spot, double reach) {
        return spot != null && spot.getWorld() != null && spot.getWorld().equals(here.getWorld())
                && here.distanceSquared(spot) <= reach * reach;
    }

    private static Location back(Lock lock, Location was) {
        Location front = lock.front().clone();
        front.setPitch(was.getPitch());
        return front;
    }

    private void refuse(Player player, Lock lock) {
        String key = "gate:" + player.getUniqueId() + ":" + lock.water();
        long now = System.currentTimeMillis();
        Long last = noted.get(key);
        if (last != null && now - last < NOTE_COOLDOWN_MS) {
            return;
        }
        noted.put(key, now);
        Waters.Water water = isle.waters().byId(lock.water());
        String name = water == null ? lock.water() : water.name();
        int have = FishingSkills.level(player);
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.7f, 0.8f);
        Feed.note(player, BarChrome.Icon.GATE, NamedTextColor.GOLD, 120, "§6" + name,
                Feed.t(player, "§fThe gate opens at Fishing " + lock.level() + " §7· you: " + have,
                        "§fDas Tor öffnet bei Fishing " + lock.level() + " §7· du: " + have),
                Feed.t(player, "§7Every catch in the waters you have open brings you closer.",
                        "§7Jeder Fang in deinen offenen Gewässern bringt dich näher."));
    }

    /** The player reached the gate with the level: it swings open for them, once. */
    void open(Player player, Lock lock) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        if (!profile.steps.add(GATE + lock.water())) {
            return;
        }
        isle.profiles().markDirty();
        swingOpen(player, lock);
        Waters.Water water = isle.waters().byId(lock.water());
        String name = water == null ? lock.water() : water.name();
        player.playSound(player.getLocation(), Sound.BLOCK_FENCE_GATE_OPEN, SoundCategory.PLAYERS, 0.9f, 0.8f);
        player.playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_SPLASH, SoundCategory.PLAYERS, 0.6f, 0.9f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.3f);
        Location centre = lock.gate().clone().add(0, 1.0, 0);
        Vfx.only(player, () -> {
            Vfx.wave(centre, Color.fromRGB(0x5EC8F0), 3.0d, 26);
            Vfx.ring(centre, Color.fromRGB(0xF0D060), 1.8d, 22);
        });
        Feed.note(player, BarChrome.Icon.GATE_OPEN, NamedTextColor.GREEN, 160,
                Feed.t(player, "§a" + name + " is open", "§a" + name + " ist offen"),
                water == null || water.blurb(player).isBlank() ? null : "§f" + water.blurb(player),
                Feed.t(player, "§7The fish here bite for you now.", "§7Die Fische hier beißen jetzt für dich."));
        isle.strand().gateOpened(player, lock.water());
    }

    /** DEV: open every gate for this player, or shut them all again. */
    String dev(Player player, boolean openAll) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        for (Lock lock : locks.values()) {
            if (openAll) {
                profile.steps.add(GATE + lock.water());
            } else {
                profile.steps.remove(GATE + lock.water());
            }
        }
        toldReady.removeIf(key -> key.startsWith(player.getUniqueId().toString()));
        isle.profiles().markDirty();
        showBodies(player, LakeWorld.onIsle(player));
        return openAll ? "§aEvery gate open for you (the levels still count)." : "§eEvery gate shut for you.";
    }

    // ------------------------------------------------------------------ the bodies, per player

    /** Each gate keeps its frame and both pairs of leaves while its chunk is loaded. */
    private void keepBodies() {
        for (Lock lock : locks.values()) {
            if (!lock.gated()) {
                continue;
            }
            Location at = lock.gate();
            World world = at.getWorld();
            if (world == null || !world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                continue;
            }
            ItemDisplay[] set = bodies.get(lock.water());
            if (set != null && java.util.Arrays.stream(set).allMatch(Entity::isValid)) {
                continue;
            }
            if (set != null) {
                for (ItemDisplay d : set) {
                    d.remove();
                }
            }
            Fit fit = fits.computeIfAbsent(lock.water(), k -> Fit.of(lock));
            bodies.put(lock.water(), new ItemDisplay[] {
                    spawn(lock, FRAME_CMD, fit.frame(lock), true),
                    spawn(lock, LEAF_CMD, fit.leaf(lock, false, 0.0), false),
                    spawn(lock, LEAF_CMD, fit.leaf(lock, true, 0.0), false),
                    spawn(lock, LEAF_CMD, fit.leaf(lock, false, fit.swing(lock, false)), false),
                    spawn(lock, LEAF_CMD, fit.leaf(lock, true, fit.swing(lock, true)), false)});
        }
    }

    private ItemDisplay spawn(Lock lock, int cmd, Transformation pose, boolean everyone) {
        Location at = lock.gate().clone();
        at.setYaw(0f);
        at.setPitch(0f);
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(everyone);
            d.addScoreboardTag(TAG);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(1.5f);
            d.setShadowRadius(0f);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(pose);
        });
    }

    /**
     * How a gate sits on its walkway, read once from the world: the walkway's cells across the gate (solid floor, room
     * to stand), its middle as the gate's middle, its outer cells as the piles' places, a slab's half block as lift.
     */
    record Fit(double shift, double half, double lift) {

        static Fit of(Lock lock) {
            Location g = lock.gate();
            World world = g.getWorld();
            double[] across = across(lock.yaw());
            int lo = 0;
            int hi = 0;
            boolean[] walk = new boolean[9];
            for (int s = -4; s <= 4; s++) {
                walk[s + 4] = walkable(world, g.getX() + s * across[0], g.getY(), g.getZ() + s * across[1]);
            }
            int seed = walk[4] ? 0 : walk[3] ? -1 : walk[5] ? 1 : Integer.MIN_VALUE;
            if (seed == Integer.MIN_VALUE) {
                return new Fit(0.0, MODEL_PILE, lift(world, g));
            }
            lo = seed;
            hi = seed;
            while (lo > -4 && walk[lo - 1 + 4]) {
                lo--;
            }
            while (hi < 4 && walk[hi + 1 + 4]) {
                hi++;
            }
            double half = Math.max(1.0, Math.min(MODEL_PILE, (hi - lo) / 2.0));
            return new Fit((lo + hi) / 2.0, half, lift(world, g.clone().add(across[0] * (lo + hi) / 2.0, 0, across[1] * (lo + hi) / 2.0)));
        }

        /** The model's +x in the world for a gate at this yaw (the flip and the face turn it so). */
        static double[] across(float yaw) {
            double r = Math.toRadians(yaw);
            return new double[] {-Math.cos(r), -Math.sin(r)};
        }

        private static boolean walkable(World world, double x, double y, double z) {
            org.bukkit.block.Block floor = world.getBlockAt((int) Math.floor(x), (int) Math.floor(y) - 1, (int) Math.floor(z));
            org.bukkit.block.Block feet = floor.getRelative(org.bukkit.block.BlockFace.UP);
            boolean slabFeet = feet.getBlockData() instanceof org.bukkit.block.data.type.Slab slab
                    && slab.getType() == org.bukkit.block.data.type.Slab.Type.BOTTOM;
            return floor.getType().isSolid() && (feet.isPassable() || slabFeet);
        }

        private static double lift(World world, Location at) {
            org.bukkit.block.Block feet = at.getBlock();
            return feet.getBlockData() instanceof org.bukkit.block.data.type.Slab slab
                    && slab.getType() == org.bukkit.block.data.type.Slab.Type.BOTTOM ? 0.5 : 0.0;
        }

        /** The width factor that puts the model's piles on the walkway's outer cells. */
        float wide() {
            return (float) (half / MODEL_PILE);
        }

        Transformation frame(Lock lock) {
            double[] a = across(lock.yaw());
            return new Transformation(new Vector3f((float) (a[0] * shift), (float) (0.75 + lift), (float) (a[1] * shift)),
                    face(lock), new Vector3f(SCALE * wide(), SCALE, SCALE), flip());
        }

        /**
         * A leaf: its hinge at its pile (the leaf model's middle), {@code turn} radians about it. The right leaf is the
         * left one turned half round, so it reaches back towards the middle.
         */
        Transformation leaf(Lock lock, boolean right, double turn) {
            double[] a = across(lock.yaw());
            double hinge = shift + (right ? half : -half);
            Quaternionf left = face(lock).rotateY((float) turn);
            Quaternionf back = right ? flip().rotateY((float) Math.PI) : flip();
            return new Transformation(new Vector3f((float) (a[0] * hinge), (float) (0.75 + lift), (float) (a[1] * hinge)),
                    left, new Vector3f(SCALE * wide(), SCALE, SCALE), back);
        }

        /** The quarter turn that swings this leaf away from the gate's front (onto the deck it opens). */
        double swing(Lock lock, boolean right) {
            double best = Math.PI / 2;
            double far = -1;
            for (double turn : new double[] {Math.PI / 2, -Math.PI / 2}) {
                Transformation t = leaf(lock, right, turn);
                Vector3f tip = new Vector3f(1.0f, 0f, 0f);
                t.getRightRotation().transform(tip);
                tip.mul(t.getScale());
                t.getLeftRotation().transform(tip);
                tip.add(t.getTranslation());
                double dx = lock.gate().getX() + tip.x - lock.front().getX();
                double dz = lock.gate().getZ() + tip.z - lock.front().getZ();
                double d = dx * dx + dz * dz;
                if (d > far) {
                    far = d;
                    best = turn;
                }
            }
            return best;
        }

        private static Quaternionf face(Lock lock) {
            return new Quaternionf().rotateY((float) Math.toRadians(-lock.yaw()));
        }

        /** Item displays draw their item turned half way round (as WorldDecor does): this turns it back. */
        private static Quaternionf flip() {
            return new Quaternionf().rotateY((float) Math.PI);
        }
    }

    /** The leaves swing open for this player: a pair only they see glides from shut to open, then the open pair. */
    private void swingOpen(Player player, Lock lock) {
        Fit fit = fits.get(lock.water());
        ItemDisplay[] set = bodies.get(lock.water());
        if (fit == null || set == null) {
            return;
        }
        String key = player.getUniqueId() + ":" + lock.water();
        if (!swinging.add(key)) {
            return;
        }
        showBodies(player, true);
        ItemDisplay[] pair = {
                spawn(lock, LEAF_CMD, fit.leaf(lock, false, 0.0), false),
                spawn(lock, LEAF_CMD, fit.leaf(lock, true, 0.0), false)};
        for (ItemDisplay d : pair) {
            player.showEntity(isle.plugin(), d);
        }
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            for (int i = 0; i < 2; i++) {
                if (pair[i].isValid()) {
                    pair[i].setInterpolationDelay(0);
                    pair[i].setInterpolationDuration(SWING_TICKS);
                    pair[i].setTransformation(fit.leaf(lock, i == 1, fit.swing(lock, i == 1)));
                }
            }
            if (player.isOnline()) {
                player.playSound(lock.gate(), Sound.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 0.8f, 0.7f);
            }
        }, 3L);
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            swinging.remove(key);
            if (player.isOnline()) {
                showBodies(player, LakeWorld.onIsle(player));
            }
            for (ItemDisplay d : pair) {
                d.remove();
            }
        }, 3L + SWING_TICKS + 2L);
    }

    /** Show this player the body of every gate that fits them (open or closed); off the isle: none. */
    private void showBodies(Player player, boolean here) {
        Set<UUID> shown = shownTo.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>());
        Set<UUID> want = new HashSet<>();
        if (here) {
            for (Lock lock : locks.values()) {
                ItemDisplay[] set = bodies.get(lock.water());
                if (set == null || !near(player.getLocation(), lock.gate(), SHOW_RANGE)
                        || swinging.contains(player.getUniqueId() + ":" + lock.water())) {
                    continue;
                }
                boolean isOpen = opened(player, lock) && mayPass(player, lock);
                for (int i = isOpen ? 3 : 1; i <= (isOpen ? 4 : 2); i++) {
                    if (set[i].isValid()) {
                        want.add(set[i].getUniqueId());
                    }
                }
            }
        }
        for (UUID id : new ArrayList<>(shown)) {
            if (!want.contains(id)) {
                Entity e = Bukkit.getEntity(id);
                if (e != null) {
                    player.hideEntity(isle.plugin(), e);
                }
                shown.remove(id);
            }
        }
        for (UUID id : want) {
            if (shown.add(id)) {
                Entity e = Bukkit.getEntity(id);
                if (e != null) {
                    player.showEntity(isle.plugin(), e);
                }
            }
        }
    }

    private void clearBodies() {
        for (ItemDisplay[] pair : bodies.values()) {
            for (ItemDisplay d : pair) {
                d.remove();
            }
        }
        bodies.clear();
        fits.clear();
        swinging.clear();
        shownTo.clear();
        World world = LakeWorld.world();
        if (world != null) {
            for (ItemDisplay d : world.getEntitiesByClass(ItemDisplay.class)) {
                if (d.getScoreboardTags().contains(TAG)) {
                    d.remove();
                }
            }
        }
    }

    // ------------------------------------------------------------------ parsing

    static Location point(World world, String raw) {
        double[] xyz = LakeText.numbers(raw, 3);
        return xyz == null ? null : new Location(world, xyz[0], xyz[1], xyz[2]);
    }

    private static float yawTowards(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }
}
