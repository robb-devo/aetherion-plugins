package de.aetherion.core.network;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.CharacterTransport;
import de.aetherion.core.api.ExileArrivalEvent;
import de.aetherion.core.exile.BlockRig;
import de.aetherion.core.exile.CineCam;
import de.aetherion.core.exile.ExileProps;
import de.aetherion.core.exile.ExileQuay;
import de.aetherion.core.exile.Say;
import de.aetherion.core.exile.Spline;
import de.aetherion.core.exile.VeilFog;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The crossing, the second half of the shot the Veil Quay began. The lens never leaves the stern: it sits where
 * the departure on the main world put it ({@link ExileQuay#STERN_EYE}, looking {@link ExileQuay#LOOK_AHEAD}) and
 * rides the barge all the way down, so the white of the hop is the only cut.
 *
 * <pre>
 *  white      the screen is still the white the player left the Veil Quay in; the character settles meanwhile
 *  0-2 s      the white clears onto the mist under the giant chain, the Ferryman at the bow
 *  2 s        the bell strikes once; the Veil tears open in front of the bow
 *  2-11 s     the island in the evening backlight ahead, the cut moorings and the quay wall coming up
 *  11-14 s    the barge sinks into its berth, the Ferryman fades; the player stands where the lens stopped
 * </pre>
 *
 * The crossing was 47.5 seconds, sixteen of them in the mist before anything showed (Robb 2026-12-10: "die kamera
 * fahrt am anfang, is VIIIIEL zu lang. wesentlich kürzer. das sind fast 30 sekunden, nichts"). It is the same line
 * from the edge of the Veil on, at three times the pace: fourteen seconds, the Veil tears after two.
 *
 * The barge is the real berth barge copied into displays (the copy sinks back exactly onto its blocks), the
 * camera is one spectated display moved every tick with the barge. As on the Veil Quay the barge hangs on a cable:
 * two trolleys ride it and four slings carry the barge down to the berth, where it is lowered off the cable and the
 * rope lets go with the Ferryman. The white holds until the chunks along the line are loaded (and kept loaded while
 * a crossing runs) and the player has the ground around them. Nothing persists; quit, kick or a crash leaves the
 * player on the quay in adventure mode.
 */
public final class ExileArrival implements Listener {

    /** Legacy tag of the old armor-stand camera (purged on boot). */
    public static final String TAG = "aetherion_exile_arrival";

    /**
     * Client-side smoothing of every moving part (camera, barge, slings). Rotations travel as bytes (1.4 degree
     * steps) and packets arrive in bursts over the internet; at 3 ticks both showed as a stutter.
     */
    private static final int TP_TICKS = 6;
    /** The white holds until every chunk this close to the lens has reached the client (meshing happens in the white). */
    private static final int SENT_RADIUS = 9;

    // ------------------------------------------------------------------ authored against Runde 7 anchors
    /** Barge origin when docked: deck surface centre of the berth barge (ferry_box 156..170 / 70..77 / 11..17). */
    private static final double[] DOCK = {163.5, 72.0, 14.5};
    /** The barge itself inside the berth (stone rim excluded by material). */
    private static final int[] BARGE_BOX = {157, 70, 12, 169, 76, 16};
    /** Where a ride cut short (skip, quit) leaves the player: on the deck at the stern, looking at the Ferryman's hut. */
    private static final double[] FEET = {167.5, 72.0, 14.5};
    private static final double[] FERRYMAN_SPOT = {160.5, 74.6, 7.5};
    /** The real chain ends at its top link here; the display chain carries it on up into the Veil. */
    private static final double[][] CHAIN_UP = {{199.5, 147.5, 0.5}, {232.0, 164.0, 0.5}, {270.0, 177.0, 0.5}, {336.0, 193.0, 0.5}};

    private static final double[] BT = {0.0, 1.2, 2.9, 5.0, 7.4, 9.4, 11.0, 12.2, 14.0};
    private static final double[][] BP = {
            {244.0, 151.3, 15.0},
            {232.0, 147.0, 14.8},
            {216.0, 140.0, 14.6},
            {200.0, 125.0, 14.5},
            {186.0, 104.0, 14.5},
            {174.0, 88.0, 14.5},
            {167.0, 79.5, 14.5},
            {163.5, 76.4, 14.5},
            DOCK
    };

    /** The Veil's own line up into the mist (x, y), for the fog that hangs where the ferry comes down. */
    private static final double[][] VEIL_LINE = {{305.0, 172.0}, {268.0, 160.0}, {232.0, 147.0}, {216.0, 140.0}, {200.0, 125.0}};

    private static final double RIDE_SECONDS = BT[BT.length - 1];
    private static final double TEAR_AT = 1.9;
    private static final double TITLE_AT = 3.2;
    private static final double FADE_FERRYMAN_AT = 12.9;
    private static final int RIDE_TICKS = (int) Math.round(RIDE_SECONDS * 20);
    private static final int PREROLL_MIN = 30;
    private static final int PREROLL_MAX = 300;

    /** The ferry cable runs this high over the barge's deck, along its line (sampled every {@link #CABLE_STEP}). */
    private static final double CABLE_UP = 8.0;
    /** From here the barge is lowered into its berth; cable and trolleys stay where they are. */
    private static final double CABLE_END_T = 12.2;
    private static final double CABLE_STEP = 0.2;
    private static final int CABLE_STEPS = (int) Math.round(CABLE_END_T / CABLE_STEP);
    /** The cable runs on this far behind the barge's first position, up into the Veil. */
    private static final double CABLE_HEAD = 36.0;
    /** Trolleys ride the cable this far fore and aft of the barge's middle; slings go down to both gunwales. */
    private static final double SLING_SPREAD = 2.6;
    /** The slings' feet: this far fore and aft of the deck's middle, on both gunwales. */
    private static final double FOOT_SPREAD = 4.6;
    private static final double SLING_SIDE = 2.3;
    private static final double SLING_FOOT = 0.8;
    private static final int UNHOOK_TICKS = 18;
    /** Chunks along the line (x1, z1, x2, z2), kept loaded while a crossing runs. */
    private static final int[] LINE_CHUNKS = {9, -1, 21, 1};
    /** View distance a rider gets for the crossing, so the island is there when the Veil tears. */
    private static final int RIDE_VIEW = 14;

    /** Bell hymn (OriginBells): the Ferryman hums the first notes and loses the rest. */
    private static final float[] HYMN = {0.749f, 0.841f, 0.944f, 1.122f, 1.26f, 1.498f, 1.682f};

    private final AetherionCore plugin;
    private final ExileHost host;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Set<UUID> shown = ConcurrentHashMap.newKeySet();
    private final Set<UUID> driving = ConcurrentHashMap.newKeySet();
    private final File storeFile;
    private final Spline barge;
    /** The cable's points (world) and the length along it up to each. */
    private final List<Vector> cable = new ArrayList<>();
    private final List<Double> cableAt = new ArrayList<>();
    /** For every step of the line the cable point it made, or -1 where the barge had barely moved. */
    private final List<Integer> stepAt = new ArrayList<>();
    private boolean lineHeld;

    ExileArrival(AetherionCore plugin, ExileHost host) {
        this.plugin = plugin;
        this.host = host;
        this.storeFile = new File(plugin.getDataFolder(), "exile-arrivals.yml");
        this.barge = new Spline(BT, BP);
        layCable();
        loadShown();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    boolean enabled() {
        return plugin.getConfig().getBoolean("exile.cutscene.enabled", true);
    }

    boolean hasSeen(UUID id) {
        return id != null && shown.contains(id);
    }

    /** First crossing always rides; later crossings ride (skippable) unless config turns that off. */
    boolean wantsRide(Player player, boolean byFerry) {
        if (player == null || !enabled()) {
            return false;
        }
        if (!hasSeen(player.getUniqueId())) {
            return true;
        }
        return byFerry && plugin.getConfig().getBoolean("exile.cutscene.replay-on-return", true);
    }

    /** Starts the crossing at once (the screen opens in the white the Veil Quay left it in). */
    void begin(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            return;
        }
        if (!start(player)) {
            host.finishArrival(player, false, null);
        }
    }

    public void replay(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (sessions.containsKey(player.getUniqueId())) {
            player.sendMessage("§cThe ferry is already under way.");
            return;
        }
        if (!start(player)) {
            player.sendMessage("§cExile world not loaded — no crossing.");
        }
    }

    public boolean isPlaying(Player player) {
        return player != null && sessions.containsKey(player.getUniqueId());
    }

    public void stop(Player player) {
        if (player == null) {
            return;
        }
        Session s = sessions.get(player.getUniqueId());
        if (s != null) {
            finish(player, s, false);
        }
    }

    // ------------------------------------------------------------------ session

    private final class Session {
        final UUID id;
        final GameMode prior;
        final boolean canSkip;
        CineCam cam;
        BlockRig rig;
        BlockRig chain;
        VeilFog fog;
        ExileProps.Ferryman ferryman;
        final List<BlockDisplay> rope = new ArrayList<>();
        final List<BlockDisplay> slings = new ArrayList<>();
        BukkitTask task;
        int preroll;
        int tick = -1;
        String line;
        int lineUntil;
        boolean torn;
        boolean titled;
        boolean faded;
        boolean ended;
        boolean quitting;
        boolean hung;
        int unhookAt = -1;
        int viewWas = -1;
        int sendWas = -1;

        Session(UUID id, GameMode prior, boolean canSkip) {
            this.id = id;
            this.prior = prior;
            this.canSkip = canSkip;
        }
    }

    private boolean start(Player player) {
        World world = host.exileWorld();
        if (world == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        boolean canSkip = hasSeen(id) || player.hasPermission("aetherion.core.admin");
        Session s = new Session(id, player.getGameMode(), canSkip);
        sessions.put(id, s);
        try {
            Vector b0 = barge.at(0.0);
            Location rootAt = new Location(world, b0.getX(), b0.getY(), b0.getZ());
            world.getChunkAt(rootAt).load();
            world.getChunkAt((int) Math.floor(DOCK[0]) >> 4, (int) Math.floor(DOCK[2]) >> 4).load();

            Location first = frameAt(world, 0.0);
            driving.add(id);
            s.cam = CineCam.start(plugin, player, first, TP_TICKS);
            driving.remove(id);
            s.cam.addWhite(4, 0x8C);

            s.rig = BlockRig.spawn(plugin, rootAt, TP_TICKS, List.of(player));
            Location dock = new Location(world, DOCK[0], DOCK[1], DOCK[2]);
            s.rig.copy(world, BARGE_BOX[0], BARGE_BOX[1], BARGE_BOX[2], BARGE_BOX[3], BARGE_BOX[4], BARGE_BOX[5],
                    ExileArrival::isBarge, true, dock);
            s.ferryman = ExileProps.ferryman(s.rig, new Vector3f(-3.9f, 0f, 0.75f));
            s.rig.hideStatic(player);

            Location chainAt = new Location(world, CHAIN_UP[0][0], CHAIN_UP[0][1], CHAIN_UP[0][2]);
            s.chain = BlockRig.spawn(plugin, chainAt, 0, List.of(player));
            List<Vector> pts = new ArrayList<>();
            for (double[] p : CHAIN_UP) {
                pts.add(new Vector(p[0] - CHAIN_UP[0][0], p[1] - CHAIN_UP[0][1], p[2] - CHAIN_UP[0][2]));
            }
            ExileProps.chain(s.chain, pts, 6.0, 3.0, Material.IRON_BLOCK);

            s.fog = VeilFog.corridor(plugin, world, List.of(player), false, 302, 222, 7.0, 16.0,
                            x -> fogLine(x) + 3.0, 74, 52, 0x2C, 0x4A, id.getLeastSignificantBits())
                    .with(VeilFog.corridor(plugin, world, List.of(player), false, 219, 207, 3.5, 14.0,
                            x -> fogLine(x) + 4.0, 90, 64, 0x60, 0x88, id.getMostSignificantBits()));
            widen(player, s);
            holdLine(world, () -> hang(world, player, s));
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Exile crossing could not start for " + player.getName() + ": " + ex.getMessage());
            cleanup(s);
            narrow(player, s);
            sessions.remove(id);
            driving.remove(id);
            releaseLine();
            return false;
        }
        s.task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> tick(player, s), 1L, 1L);
        return true;
    }

    /** Barge line height at x (for hanging fog where the ferry passes). */
    private double fogLine(double x) {
        if (x >= VEIL_LINE[0][0]) {
            return VEIL_LINE[0][1];
        }
        for (int i = 0; i + 1 < VEIL_LINE.length; i++) {
            double xa = VEIL_LINE[i][0];
            double xb = VEIL_LINE[i + 1][0];
            if (x <= xa && x >= xb) {
                double u = (xa - x) / Math.max(1e-6, xa - xb);
                return VEIL_LINE[i][1] + (VEIL_LINE[i + 1][1] - VEIL_LINE[i][1]) * u;
            }
        }
        return VEIL_LINE[VEIL_LINE.length - 1][1];
    }

    private static boolean isBarge(BlockData data) {
        Material m = data.getMaterial();
        return m != Material.STONE_BRICKS && m != Material.POLISHED_ANDESITE && m != Material.STONE_BRICK_SLAB;
    }

    /** The lens at {@code t}: on the stern of the barge, looking past the Ferryman at the bow, as on the Veil Quay. */
    private Location frameAt(World world, double t) {
        Vector b = barge.at(t);
        Vector c = b.clone().add(ExileQuay.STERN_EYE.clone());
        Vector l = b.clone().add(ExileQuay.LOOK_AHEAD.clone());
        Location at = new Location(world, c.getX(), c.getY(), c.getZ());
        Vector dir = l.subtract(c);
        if (dir.lengthSquared() < 1.0e-6) {
            dir = new Vector(-1, 0, 0);
        }
        at.setDirection(dir);
        return at;
    }

    private void tick(Player player, Session s) {
        if (s.ended) {
            return;
        }
        if (!player.isOnline() || s.cam == null || !s.cam.valid()) {
            finish(player, s, false);
            return;
        }
        World world = s.cam.entity().getWorld();
        driving.add(s.id);
        try {
            s.cam.hold();
        } finally {
            driving.remove(s.id);
        }

        if (s.tick < 0) {
            // The white: hold still inside the Veil until the character has landed on this backend.
            s.preroll++;
            Location f = frameAt(world, 0.0);
            s.cam.frame(f);
            if (s.preroll % 4 == 0) {
                VeilFog.breathe(player, f, 5.0, 6, 3.6f);
            }
            if (s.preroll == 2) {
                sound(player, f, Sound.ITEM_ELYTRA_FLYING, 0.16f, 0.5f);
            }
            if (s.preroll >= PREROLL_MAX
                    || (s.preroll >= PREROLL_MIN && s.cam.attached() && settled(player) && s.hung && groundSent(player))) {
                s.tick = 0;
                // the lens once more while the screen is still white: every rider opens on the same frame
                driving.add(s.id);
                try {
                    s.cam.rebind();
                } finally {
                    driving.remove(s.id);
                }
                s.cam.clearWhite(36);
            }
            return;
        }

        int k = s.tick;
        double t = k / 20.0;
        Vector b = barge.at(t);
        s.rig.moveTo(new Location(world, b.getX(), b.getY(), b.getZ()));
        if (!s.slings.isEmpty()) {
            if (s.unhookAt < 0 && t >= FADE_FERRYMAN_AT) {
                // lowered into the berth: the Veil's rope lets go with the Ferryman
                s.unhookAt = k;
                s.rope.forEach(d -> thin(d, UNHOOK_TICKS));
                for (int i = 0; i < s.slings.size(); i += 3) {
                    VeilFog.breathe(player, s.slings.get(i).getLocation(), 0.8, 3, 1.4f);
                }
            }
            int gone = s.unhookAt < 0 ? 0 : k - s.unhookAt;
            if (gone > UNHOOK_TICKS + 2) {
                dropRigging(s);
            } else {
                moveSlings(world, s, t, TP_TICKS, 1f - Math.min(1f, gone / (float) UNHOOK_TICKS));
            }
        }
        Location f = frameAt(world, t);
        s.cam.frame(f);
        cues(player, s, k, t, f);

        if (k % 25 == 0 && t < CABLE_END_T) {
            boolean left = (k / 25) % 2 == 0;
            s.rig.sway(left ? 1.1f : -1.1f, left ? 0.35f : -0.35f, 25);
        }
        if (k % 40 == 0 && s.ferryman != null && t < FADE_FERRYMAN_AT) {
            boolean push = (k / 40) % 2 == 0;
            Quaternionf q = new Quaternionf().rotateZ((float) Math.toRadians(push ? 30 : 40));
            s.rig.pose(s.ferryman.pole, s.ferryman.poleRest, q, 38);
            Vector3f tip = q.transform(new Vector3f(0f, 3.4f, 0f));
            Vector3f lantern = new Vector3f(s.ferryman.poleRest).add(tip).add(-0.25f, -0.95f, -0.25f);
            s.rig.pose(s.ferryman.lantern, lantern, new Quaternionf(), 38);
        }
        if (k % 40 == 0) {
            s.rig.hideStatic(player);
        }
        if (s.line != null) {
            if (k <= s.lineUntil) {
                if (k % 20 == 0) {
                    ActionBarLane.show(player, Component.text(s.line));
                }
            } else {
                s.line = null;
            }
        }
        if (s.canSkip && k % 60 == 30 && t < RIDE_SECONDS - 4.0 && s.line == null) {
            ActionBarLane.show(player, Component.text(Say.t(player, "§8Sneak to step off early", "§8Schleichen zum Aussteigen"), NamedTextColor.DARK_GRAY));
        }
        if (k >= RIDE_TICKS) {
            finish(player, s, true);
            return;
        }
        s.tick++;
    }

    private boolean settled(Player player) {
        NetworkRouter router = plugin.router();
        CharacterTransport transport = router == null ? null : router.transport();
        return transport == null || !transport.isArriving(player.getUniqueId());
    }

    /** A line of the ferryman: the film's caption at the bottom of the frame (it was an action bar line). */
    private void line(Player player, Session s, String en, String de, double seconds) {
        s.line = null;
        HudStage.caption(player, Say.german(player) ? "Fährmann" : "Ferryman",
                Say.t(player, en, de), (int) (seconds * 20));
    }

    private void cues(Player player, Session s, int k, double t, Location f) {
        // weather of the Veil
        if (t < TEAR_AT + 0.5) {
            if (k % 3 == 0) {
                Location ahead = f.clone().add(f.getDirection().multiply(6));
                VeilFog.breathe(player, ahead, 7.0, 7, 4.0f);
            }
            if (k % 80 == 0) {
                sound(player, f, Sound.ITEM_ELYTRA_FLYING, 0.14f, 0.5f);
            }
        } else if (t < 7.5 && k % 6 == 0) {
            VeilFog.breathe(player, f.clone().add(f.getDirection().multiply(10)), 9.0, 2, 3.0f);
        }
        if (k % 31 == 7 && t < RIDE_SECONDS - 1.0) {
            sound(player, f, Sound.BLOCK_CHAIN_STEP, 0.32f, 0.55f + (float) (Math.random() * 0.1));
        }
        if (k % 53 == 11 && t < CABLE_END_T) {
            sound(player, f, Sound.BLOCK_LADDER_STEP, 0.22f, 0.6f);
        }
        if (k % 37 == 3 && t < FADE_FERRYMAN_AT && s.ferryman != null) {
            sound(player, f, Sound.BLOCK_LANTERN_STEP, 0.12f, 1.4f);
        }

        // the Ferryman hums the lullaby and loses it after four notes, then tries again and loses it sooner
        int[] hum = {4, 12, 20, 28, 100, 110, 120};
        int[] note = {0, 1, 2, 3, 0, 1, 2};
        for (int i = 0; i < hum.length; i++) {
            if (k == hum[i]) {
                sound(player, f, Sound.BLOCK_NOTE_BLOCK_FLUTE, 0.45f, HYMN[note[i]]);
            }
        }

        // three lines are all a crossing of fourteen seconds holds: one in the mist, two on the way down
        if (k == 8) {
            line(player, s, "Hold the rail. The Veil doesn't like being crossed.",
                    "Halt dich an der Reling fest. Der Schleier mag es nicht, wenn man ihn quert.", 2.4);
        }

        if (!s.torn && t >= TEAR_AT) {
            s.torn = true;
            Location bell = f.clone().add(f.getDirection().multiply(12));
            sound(player, bell, Sound.BLOCK_BELL_USE, 1.0f, 0.5f);
            sound(player, bell, Sound.BLOCK_BELL_RESONATE, 0.9f, 0.6f);
            sound(player, f, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.5f, 0.5f);
            s.fog.tear(f.getX() - 1.0, 26);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && !s.ended) {
                    sound(player, player.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.5f, 0.5f);
                }
            }, 30L);
        }
        if (!s.titled && t >= TITLE_AT) {
            s.titled = true;
            boolean de = Say.german(player);
            // the place card every arrival uses (Robb 2026-12-05: "es soll ruhig überall diese neuen orts karten
            // nutzen"); where the pack HUD is not drawn it falls back to the big title by itself
            HudStage.place(player, de ? "Das Exil" : "The Exile",
                    de ? "der alte Hof von Eldervale" : "the old court of Eldervale");
        }
        switch (k) {
            case 140 -> line(player, s, "Sixteen moorings. One rope left. Ours.",
                    "Sechzehn Liegeplätze. Ein Tau ist übrig. Unseres.", 3.0);
            case 222 -> {
                sound(player, f, Sound.BLOCK_CHAIN_PLACE, 0.6f, 0.6f);
                line(player, s, "Mind the step. Some of the planks are only habit.",
                        "Pass auf die Stufe auf. Manche Planken sind nur noch Gewohnheit.", 2.8);
            }
            case 262 -> {
                sound(player, f, Sound.BLOCK_WOOD_PLACE, 0.8f, 0.55f);
                sound(player, f, Sound.BLOCK_CHAIN_FALL, 0.5f, 0.6f);
            }
            default -> {
            }
        }
        if (!s.faded && t >= FADE_FERRYMAN_AT && s.ferryman != null) {
            s.faded = true;
            List<org.bukkit.entity.Display> him = new ArrayList<>(s.ferryman.body);
            him.add(s.ferryman.pole);
            him.add(s.ferryman.lantern);
            s.rig.fade(him, 18);
            Location at = s.rig.location().clone().add(-3.9, 1.0, 0.75);
            VeilFog.breathe(player, at, 0.9, 5, 1.6f);       // he goes as the Veil does: our mist, no vanilla dust
            sound(player, at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 0.6f);
        }
    }

    private static void sound(Player player, Location at, Sound sound, float volume, float pitch) {
        player.playSound(at, sound, SoundCategory.AMBIENT, volume, pitch);
    }

    // ------------------------------------------------------------------ ending

    private void finish(Player player, Session s, boolean completed) {
        if (s.ended) {
            return;
        }
        s.ended = true;
        sessions.remove(s.id);
        if (s.task != null) {
            s.task.cancel();
        }
        boolean online = player != null && player.isOnline();
        World world = host.exileWorld();
        Location feet = world == null ? host.spawnLocation()
                : new Location(world, FEET[0], FEET[1], FEET[2]);
        if (feet != null && world != null) {
            if (s.tick >= RIDE_TICKS) {
                // ridden to the berth: the player gets their body exactly under the last frame, so there is no cut
                Location lens = frameAt(world, RIDE_TICKS / 20.0);
                feet = new Location(world, lens.getX(), DOCK[1], lens.getZ(), lens.getYaw(), lens.getPitch());
            } else {
                Location eye = feet.clone().add(0, 1.62, 0);
                eye.setDirection(new Vector(FERRYMAN_SPOT[0], FERRYMAN_SPOT[1], FERRYMAN_SPOT[2]).subtract(eye.toVector()));
                feet.setYaw(eye.getYaw());
                feet.setPitch(eye.getPitch());
            }
        }
        if (online && s.rig != null) {
            s.rig.restoreStatic(player);
        }
        if (online) {
            driving.add(s.id);
            GameMode mode = restoreMode(s.prior);
            if (s.cam != null) {
                s.cam.end(feet, mode);
            } else {
                player.setGameMode(mode);
                if (feet != null) {
                    player.teleport(feet);
                }
            }
            driving.remove(s.id);
        } else if (s.cam != null) {
            s.cam.remove();
        }
        // one tick later the copy goes; the real barge is already back under it
        BlockRig rig = s.rig;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (rig != null) {
                rig.remove();
            }
        }, 2L);
        if (s.chain != null) {
            s.chain.remove();
        }
        if (s.fog != null) {
            s.fog.remove();
        }
        dropRigging(s);
        narrow(player, s);
        releaseLine();
        boolean reached = completed || s.tick >= (int) (TEAR_AT * 20);
        boolean first = !hasSeen(s.id);
        if (reached) {
            markShown(s.id);
        }
        if (online) {
            host.finishArrival(player, true, feet);
            if (!s.quitting && (completed || s.tick >= 0)) {
                // on the caption plate, not in the chat (the chat is the players')
                boolean de = Say.german(player);
                HudStage.caption(player, de ? "Der Königskai" : "The King's Quay",
                        de ? "Hier endet die Kette. Der Fährmann bringt dich zurück." : "The chain ends here. The Ferryman takes you back.",
                        90);
                Bukkit.getPluginManager().callEvent(new ExileArrivalEvent(player, first && reached));
            }
        }
    }

    private static GameMode restoreMode(GameMode prior) {
        if (prior == GameMode.CREATIVE) {
            return GameMode.CREATIVE;
        }
        return GameMode.ADVENTURE;
    }

    private void cleanup(Session s) {
        if (s.cam != null) {
            s.cam.remove();
        }
        if (s.rig != null) {
            s.rig.remove();
        }
        if (s.chain != null) {
            s.chain.remove();
        }
        if (s.fog != null) {
            s.fog.remove();
        }
        dropRigging(s);
    }

    // ------------------------------------------------------------------ the ferry cable

    /** The cable's line: up in the Veil behind the start, along the barge's line in short steps, out past the berth. */
    private void layCable() {
        Vector up = new Vector(0, CABLE_UP, 0);
        Vector back = barge.at(0.0).subtract(barge.at(0.5));
        if (back.lengthSquared() < 1.0e-6) {
            back = new Vector(1, 0, 0);
        }
        cable.add(barge.at(0.0).add(up).add(back.normalize().multiply(CABLE_HEAD)));
        for (int step = 0; step <= CABLE_STEPS; step++) {
            Vector next = barge.at(step * CABLE_STEP).add(up);
            // the barge starts from rest: steps that barely move would be bars of no length
            if (step == 0 || step == CABLE_STEPS || next.distance(cable.get(cable.size() - 1)) > 0.5) {
                cable.add(next);
                stepAt.add(cable.size() - 1);
            } else {
                stepAt.add(-1);
            }
        }
        Vector last = cable.get(cable.size() - 1);
        cable.add(new Vector(last.getX() - SLING_SPREAD - 1.5, last.getY(), last.getZ()));
        double along = 0.0;
        cableAt.add(along);
        for (int i = 1; i < cable.size(); i++) {
            along += cable.get(i).distance(cable.get(i - 1));
            cableAt.add(along);
        }
    }

    /** How far along the cable the barge's middle is at {@code t} (it stops at {@link #CABLE_END_T}). */
    private double lineAt(double t) {
        double c = Math.max(0.0, Math.min(CABLE_END_T, t)) / CABLE_STEP;
        int i = Math.min((int) Math.floor(c), CABLE_STEPS - 1);
        double u = c - i;
        return along(i) + (along(i + 1) - along(i)) * u;
    }

    /** How far along the cable the barge is at step {@code i} (a step that added no point lies on the one before). */
    private double along(int i) {
        int k = i;
        while (k > 0 && stepAt.get(k) < 0) {
            k--;
        }
        return cableAt.get(stepAt.get(k));
    }

    /** The point {@code along} blocks down the cable. */
    private Vector linePoint(double along) {
        double at = Math.max(0.0, Math.min(cableAt.get(cableAt.size() - 1), along));
        for (int i = 1; i < cable.size(); i++) {
            if (at <= cableAt.get(i) || i == cable.size() - 1) {
                double a = cableAt.get(i - 1);
                double len = Math.max(1.0e-6, cableAt.get(i) - a);
                return cable.get(i - 1).clone().add(cable.get(i).clone().subtract(cable.get(i - 1)).multiply((at - a) / len));
            }
        }
        return cable.get(cable.size() - 1).clone();
    }

    /** Cable, end block, two trolleys and four slings, for this rider only; the white holds until they hang. */
    private void hang(World world, Player player, Session s) {
        if (s.ended || sessions.get(s.id) != s || !player.isOnline()) {
            return;
        }
        try {
            BlockData rope = Material.BLACK_CONCRETE.createBlockData();
            for (int i = 0; i + 1 < cable.size(); i++) {
                s.rope.add(bar(player, loc(world, cable.get(i)), loc(world, cable.get(i + 1)), rope, 0.13f));
            }
            Vector end = cable.get(cable.size() - 1);
            s.rope.add(bar(player, loc(world, end.clone().add(new Vector(0, -0.35, 0))), loc(world, end.clone().add(new Vector(0, 0.35, 0))),
                    Material.POLISHED_DEEPSLATE.createBlockData(), 0.7f));
            BlockData trolley = Material.IRON_BLOCK.createBlockData();
            BlockData chain = Material.CHAIN.createBlockData("[axis=y]");
            Location at = loc(world, barge.at(0.0));
            Location above = at.clone().add(0, 1, 0);
            for (int n = 0; n < 2; n++) {
                s.slings.add(bar(player, at, above, trolley, 0.5f));
                s.slings.add(bar(player, at, above, chain, 1.0f));
                s.slings.add(bar(player, at, above, chain, 1.0f));
            }
            moveSlings(world, s, 0.0, 0, 1f);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Exile crossing: ferry cable not hung for " + player.getName() + " (" + ex + ")");
        }
        s.hung = true;
    }

    /**
     * Trolleys on the cable fore and aft of the barge's middle, slings down to the gunwales; {@code width} 1 is
     * full, toward 0 they thin away. Past {@link #CABLE_END_T} the trolleys stay and the slings pay out.
     */
    private void moveSlings(World world, Session s, double t, int ticks, float width) {
        double mid = lineAt(t);
        Vector b = barge.at(t);
        float w = Math.max(1.0e-3f, width);
        int i = 0;
        for (int end = -1; end <= 1 && i + 2 < s.slings.size(); end += 2) {
            Vector top = linePoint(mid + end * SLING_SPREAD);
            Location hook = loc(world, top.getX(), top.getY() - 0.3, top.getZ());
            ExileQuay.place(s.slings.get(i++), hook, loc(world, top.getX(), top.getY() + 0.25, top.getZ()), 0.5f * w, ticks);
            double footX = b.getX() - end * FOOT_SPREAD;
            for (double side : new double[] {-SLING_SIDE, SLING_SIDE}) {
                ExileQuay.place(s.slings.get(i++), hook, loc(world, footX, b.getY() + SLING_FOOT, b.getZ() + side), w, ticks);
            }
        }
    }

    /** Thins a bar to nothing about its own axis over {@code ticks}. */
    private static void thin(BlockDisplay d, int ticks) {
        if (d == null || !d.isValid()) {
            return;
        }
        Transformation now = d.getTransformation();
        float w = Math.max(1.0e-3f, now.getScale().x());
        float k = 1.0e-3f / w;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(new Vector3f(now.getTranslation()).mul(k), now.getLeftRotation(),
                new Vector3f(1.0e-3f, now.getScale().y(), 1.0e-3f), now.getRightRotation()));
    }

    private static void dropRigging(Session s) {
        for (BlockDisplay d : s.rope) {
            d.remove();
        }
        for (BlockDisplay d : s.slings) {
            d.remove();
        }
        s.rope.clear();
        s.slings.clear();
    }

    private BlockDisplay bar(Player viewer, Location a, Location b, BlockData data, float w) {
        BlockDisplay d = a.getWorld().spawn(a, BlockDisplay.class, bd -> {
            bd.setPersistent(false);
            bd.setVisibleByDefault(false);
            bd.setSilent(true);
            bd.addScoreboardTag(BlockRig.TAG);
            bd.setTeleportDuration(TP_TICKS);
            bd.setViewRange(4.0f);
            bd.setBlock(data);
            bd.setTransformation(ExileQuay.barShape(a, b, w));
        });
        viewer.showEntity(plugin, d);
        return d;
    }

    private static Location loc(World world, Vector v) {
        return new Location(world, v.getX(), v.getY(), v.getZ());
    }

    private static Location loc(World world, double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    // ------------------------------------------------------------------ smooth arrival

    /**
     * Loads the line's chunks off the main thread and keeps them loaded while any crossing runs (no chunk load
     * mid-shot), then runs {@code then} on the main thread.
     */
    private void holdLine(World world, Runnable then) {
        List<CompletableFuture<?>> loads = new ArrayList<>();
        for (int cx = LINE_CHUNKS[0]; cx <= LINE_CHUNKS[2]; cx++) {
            for (int cz = LINE_CHUNKS[1]; cz <= LINE_CHUNKS[3]; cz++) {
                loads.add(world.getChunkAtAsync(cx, cz));
            }
        }
        CompletableFuture.allOf(loads.toArray(new CompletableFuture<?>[0])).whenComplete((done, ex) -> {
            if (!plugin.isEnabled()) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!lineHeld && !sessions.isEmpty()) {
                    for (int cx = LINE_CHUNKS[0]; cx <= LINE_CHUNKS[2]; cx++) {
                        for (int cz = LINE_CHUNKS[1]; cz <= LINE_CHUNKS[3]; cz++) {
                            world.addPluginChunkTicket(cx, cz, plugin);
                        }
                    }
                    lineHeld = true;
                }
                then.run();
            });
        });
    }

    /** The last crossing ended: the line's chunks may unload again. */
    private void releaseLine() {
        if (!lineHeld || !sessions.isEmpty()) {
            return;
        }
        lineHeld = false;
        World world = host.exileWorld();
        if (world == null) {
            return;
        }
        for (int cx = LINE_CHUNKS[0]; cx <= LINE_CHUNKS[2]; cx++) {
            for (int cz = LINE_CHUNKS[1]; cz <= LINE_CHUNKS[3]; cz++) {
                world.removePluginChunkTicket(cx, cz, plugin);
            }
        }
    }

    /** The chunks around the rider have reached their client, so the white never clears onto a hole. */
    private static boolean groundSent(Player player) {
        try {
            int cx = player.getLocation().getBlockX() >> 4;
            int cz = player.getLocation().getBlockZ() >> 4;
            int r = Math.max(1, Math.min(SENT_RADIUS, Math.min(player.getClientViewDistance(), player.getSendViewDistance()) - 1));
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > r * r) {
                        continue;
                    }
                    long key = ((long) (cx + dx) & 0xffffffffL) | (((long) (cz + dz) & 0xffffffffL) << 32);
                    if (!player.isChunkSent(key)) {
                        return false;
                    }
                }
            }
            return true;
        } catch (Throwable ex) {
            return true;
        }
    }

    /** A wider view for the crossing (the island is there when the Veil tears); given back at the end. */
    private static void widen(Player player, Session s) {
        try {
            int view = player.getViewDistance();
            if (view >= RIDE_VIEW) {
                return;
            }
            s.sendWas = player.getSendViewDistance();
            s.viewWas = view;
            player.setViewDistance(RIDE_VIEW);
            player.setSendViewDistance(RIDE_VIEW);
        } catch (Throwable ex) {
            narrow(player, s);
        }
    }

    private static void narrow(Player player, Session s) {
        if (s.viewWas < 0) {
            return;
        }
        int view = s.viewWas;
        s.viewWas = -1;
        if (player == null || !player.isOnline()) {
            return;
        }
        try {
            player.setSendViewDistance(s.sendWas);
            player.setViewDistance(view);
        } catch (Throwable ignored) {
        }
    }

    /** Boot hygiene: old armor-stand cameras, display rigs and Veil sheets from a crash. */
    void purgeRigs(World world) {
        if (world == null) {
            return;
        }
        for (ArmorStand stand : world.getEntitiesByClass(ArmorStand.class)) {
            if (stand.getScoreboardTags().contains(TAG)) {
                stand.remove();
            }
        }
        BlockRig.purge(plugin, world);
        VeilFog.purge(plugin, world);
    }

    public void shutdown() {
        for (Session s : List.copyOf(sessions.values())) {
            Player p = Bukkit.getPlayer(s.id);
            finish(p, s, false);
        }
    }

    // ------------------------------------------------------------------ shown store

    private void markShown(UUID id) {
        if (id == null || !shown.add(id)) {
            return;
        }
        saveShown();
    }

    /** A player wipe: the crossing film plays again for this player. */
    public void forget(UUID id) {
        if (id != null && shown.remove(id)) {
            saveShown();
        }
    }

    private void loadShown() {
        shown.clear();
        if (!storeFile.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(storeFile);
        for (String raw : yaml.getStringList("shown")) {
            try {
                shown.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void saveShown() {
        YamlConfiguration yaml = new YamlConfiguration();
        List<String> list = new ArrayList<>();
        for (UUID id : shown) {
            list.add(id.toString());
        }
        yaml.set("shown", list);
        try {
            de.aetherion.core.persist.AtomicYaml.save(yaml, storeFile);
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not save exile-arrivals.yml: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ guards

    /** Sneak while spectating = "let me off": skip when allowed, otherwise stay on the lens. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s == null || s.ended || CineCam.rebinding(event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
        if (s.canSkip && !driving.contains(s.id)) {
            Bukkit.getScheduler().runTask(plugin, () -> finish(event.getPlayer(), s, true));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTeleport(PlayerTeleportEvent event) {
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s == null || s.ended || driving.contains(s.id)) {
            return;
        }
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE) {
            return;
        }
        // Something else wants this player elsewhere (a command, a transfer): end the ride cleanly first.
        if (event.getTo() != null && event.getTo().getWorld() != null
                && !event.getTo().getWorld().equals(event.getFrom().getWorld())) {
            finish(event.getPlayer(), s, false);
            return;
        }
        event.setCancelled(true);
    }

    /** A chunk under the berth reached the rider late (arrival): hide the real barge again at once, not on the next sweep. */
    @EventHandler
    public void onChunkSent(PlayerChunkLoadEvent event) {
        Player player = event.getPlayer();
        Session s = sessions.get(player.getUniqueId());
        if (s == null || s.ended || s.rig == null) {
            return;
        }
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();
        if (cx < BARGE_BOX[0] >> 4 || cx > BARGE_BOX[3] >> 4 || cz < BARGE_BOX[2] >> 4 || cz > BARGE_BOX[5] >> 4) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!s.ended && player.isOnline()) {
                s.rig.hideStatic(player);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (sessions.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** Quit / kick mid-ride: the saved player is an adventurer on the quay, never a spectator in the sky. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s != null) {
            s.quitting = true;
            finish(event.getPlayer(), s, false);
        }
    }
}
