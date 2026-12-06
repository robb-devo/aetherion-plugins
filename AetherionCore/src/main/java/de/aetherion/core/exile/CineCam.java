package de.aetherion.core.exile;

import io.papermc.paper.entity.TeleportFlag;

import net.kyori.adventure.text.Component;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One player's film camera: an invisible display the player spectates. Moving it every tick with a short
 * {@code teleport_duration} gives one continuous, sub-tick-smooth shot (no armor-stand hops).
 *
 * <p>Also carries the "white": billboarded mist sheets riding the camera, stacked to fade the screen into the
 * Veil (departure) or peeled away to fade out of it (arrival).
 *
 * <p>The client only knows the lens once the lens's chunk has reached it. A camera packet sent before that is
 * dropped by the client while the server believes the player is on the lens, so the player floated as a free
 * spectator wherever they had joined (the exile arrival, which starts one tick after a server hop). The lens is
 * therefore attached only once its chunk is sent, and {@link #rebind()} sends it again before a shot opens.
 */
public final class CineCam {

    /** Players whose lens is being sent again: a stop-spectating guard lets that brief release through. */
    private static final Set<UUID> REBINDING = ConcurrentHashMap.newKeySet();
    /** Hold calls the lens's chunk must have been on the client before the camera goes to it (entity pairing). */
    private static final int SENT_HOLDS = 2;
    /**
     * The glide (teleport duration, ticks) for a film that should look like a film (Robb 2026-12-04: the lens
     * followed the ship "stockend", the rides looked "shaky").
     *
     * <p>Why it twitched: an entity's yaw and pitch reach the client as one byte each, steps of 1.4 degrees. With
     * a glide of 3 ticks a slow pan was a third of a step per tick at best: the picture turned, stopped, turned.
     * Every tick the client moves the lens one {@code 1 / glide} of the way to the newest frame, so a longer glide
     * averages more of those steps (12 ticks: a quarter of the old twitch) and rounds the path as well. The price
     * is that the lens trails its frames by {@code glide - 1} ticks: feed it frames {@link #LEAD} ticks ahead of
     * the film's clock, and give anything that must stay in the picture with it (the ship) the same glide and
     * the same lead.
     */
    public static final int GLIDE = 12;
    /** How many ticks ahead of the film's clock a lens with {@link #GLIDE} wants its frames. */
    public static final double LEAD = GLIDE - 1;

    /**
     * Every running lens by its viewer. 2026-12-05: the live log of the mainland boat film showed "moved too
     * quickly" for both testers, every ten blocks: the server had the player on the lens, the client was not on it
     * (a free spectator the server dragged after the lens in hops). That was the "camera in steps", not the
     * heading. The server cannot see which entity the client looks through, but a client that is on a lens sends
     * no movement at all, and the server keeps a spectating player exactly on their lens: a player who stands
     * anywhere else when the film's next tick begins was put there by their own client's movement packet, so the
     * lens was lost ({@link #hold()} counts that and sends the lens again). Inside the white it is sent again
     * every {@link #VEIL_RESEND} ticks whatever happens, so the picture never opens on a client that is not on it.
     */
    private static final Map<UUID, CineCam> ACTIVE = new ConcurrentHashMap<>();
    /** Inside the white the lens is sent again this often (nothing of it shows there). */
    private static final int VEIL_RESEND = 10;
    /** In the open picture a lost lens is sent again at most this often. */
    private static final int OPEN_RESEND = 20;
    /** A client answers every send with one movement packet: movement this soon after a send is that answer. */
    private static final int GRACE = 15;

    private final Plugin plugin;
    private final Player viewer;
    private final ItemDisplay cam;
    private final List<TextDisplay> white = new ArrayList<>();
    private boolean attached;
    private int attachTick;
    /** The client's eyes are covered by the pack's white overlay until the lens has them (see coverUntilAttached). */
    private boolean covered;
    private static final int COVER_KEEP = 14;
    private int sentHolds;
    private final int bornTick = Bukkit.getCurrentTick();
    private int lastSendTick;
    private int lastHoldTick;
    private boolean wantResend;
    private boolean closed;
    private boolean letGo;
    private int strays;
    private int openResends;
    private int veilResends;
    private org.bukkit.scheduler.BukkitTask fade;

    /** The running lens of {@code player}, or null. */
    public static CineCam of(Player player) {
        return player == null ? null : ACTIVE.get(player.getUniqueId());
    }

    /**
     * True while a film holds {@code player} on this lens: the film called {@link #hold()} within the last ticks
     * and has not let the player go. A guard may cancel "stop spectating" for such a player (sneak releases the
     * camera in vanilla); a film that has stopped holding never traps anybody.
     */
    public boolean holding() {
        return !closed && !letGo && attached && Bukkit.getCurrentTick() - lastHoldTick <= 3;
    }

    private CineCam(Plugin plugin, Player viewer, ItemDisplay cam) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.cam = cam;
    }

    /** True while {@code player}'s lens is being sent again ({@link #rebind()}); guards must not cancel that. */
    public static boolean rebinding(Player player) {
        return player != null && REBINDING.contains(player.getUniqueId());
    }

    public static CineCam start(Plugin plugin, Player viewer, Location at, int teleportTicks) {
        NamespacedKey key = BlockRig.key(plugin);
        ItemDisplay cam = at.getWorld().spawn(at.clone(), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setSilent(true);
            d.addScoreboardTag(BlockRig.TAG);
            d.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            d.setTeleportDuration(teleportTicks);
            d.setViewRange(2.0f);
            d.setRotation(at.getYaw(), at.getPitch());
        });
        CineCam c = new CineCam(plugin, viewer, cam);
        ACTIVE.put(viewer.getUniqueId(), c);
        viewer.closeInventory();
        viewer.setGameMode(GameMode.SPECTATOR);
        viewer.teleport(at);
        viewer.showEntity(plugin, cam);
        // the film's frame round the screen (drawn by the pack's HUD, gone again in end / remove)
        de.aetherion.core.api.HudStage.filmOpens(viewer);
        if (c.lensSent()) {
            // the player already has that ground (a shot starting where they stand): on the lens at once
            c.attach();
        }
        return c;
    }

    public ItemDisplay entity() {
        return cam;
    }

    public boolean valid() {
        return cam.isValid() && viewer.isOnline();
    }

    /** The client is on the lens (its chunk had arrived when the camera went to it). */
    public boolean attached() {
        return attached;
    }

    /**
     * Sends the lens to the client once more (release and attach in the same tick, so nothing shows): a client
     * that dropped the first camera packet is on the lens afterwards. Call it inside the white.
     */
    public void rebind() {
        if (!attached || !viewer.isOnline() || !cam.isValid() || viewer.getGameMode() != GameMode.SPECTATOR) {
            return;
        }
        UUID id = viewer.getUniqueId();
        REBINDING.add(id);
        try {
            viewer.setSpectatorTarget(null);
        } catch (Throwable ignored) {
        } finally {
            REBINDING.remove(id);
        }
        viewer.setSpectatorTarget(cam);
        lastSendTick = Bukkit.getCurrentTick();
    }

    private void attach() {
        attached = true;
        attachTick = Bukkit.getCurrentTick();
        viewer.setSpectatorTarget(cam);
        lastSendTick = Bukkit.getCurrentTick();
    }

    /**
     * Covers the client's own eyes until the lens has them (Robb 2026-12-06: "wenn man auf mmo-r ankommt, kann man
     * ganz am anfang bei der cutscene kurz sich umschauen"). After a join the lens and its white sheets are
     * entities: they reach the client a moment after the ground does, and in that moment a free spectator saw the
     * bay and could turn. The game draws one picture over the whole screen without any entity: the overlay of a
     * carved pumpkin on the own head, and the served pack paints that overlay in the films' white. So the client is
     * told (it alone, nothing changes on the server) that it wears one, at once and again every few ticks, and gets
     * its real head slot back {@link #COVER_KEEP} ticks after the lens took hold, inside the white. Without the pack
     * it is the game's own pumpkin frame for that second.
     */
    public void coverUntilAttached() {
        if (covered || attached || !viewer.isOnline()) {
            return;
        }
        covered = true;
        cover();
    }

    private void cover() {
        try {
            viewer.sendEquipmentChange(viewer, org.bukkit.inventory.EquipmentSlot.HEAD,
                    new org.bukkit.inventory.ItemStack(org.bukkit.Material.CARVED_PUMPKIN));
        } catch (Throwable ex) {
            covered = false;
        }
    }

    private void uncover() {
        if (!covered) {
            return;
        }
        covered = false;
        if (viewer.isOnline()) {
            try {
                viewer.sendEquipmentChange(viewer, org.bukkit.inventory.EquipmentSlot.HEAD,
                        viewer.getInventory().getHelmet());
                viewer.updateInventory();
            } catch (Throwable ignored) {
                // the next inventory update puts the real slot back
            }
        }
    }

    private boolean lensSent() {
        Location l = cam.getLocation();
        if (l.getWorld() == null || !l.getWorld().equals(viewer.getWorld())) {
            return false;
        }
        try {
            long key = ((long) (l.getBlockX() >> 4) & 0xffffffffL) | (((long) (l.getBlockZ() >> 4) & 0xffffffffL) << 32);
            return viewer.isChunkSent(key);
        } catch (Throwable ex) {
            return true;
        }
    }

    /** Next frame (position + yaw/pitch). */
    public void frame(Location at) {
        if (!cam.isValid()) {
            return;
        }
        cam.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
    }

    /** Keeps the player locked to the lens (another plugin may have reset game mode or target). */
    public void hold() {
        if (!viewer.isOnline() || !cam.isValid()) {
            return;
        }
        lastHoldTick = Bukkit.getCurrentTick();
        if (viewer.getGameMode() != GameMode.SPECTATOR) {
            viewer.setGameMode(GameMode.SPECTATOR);
        }
        if (covered) {
            if (attached && lastHoldTick - attachTick >= COVER_KEEP) {
                uncover();
            } else if (lastHoldTick % 5 == 0) {
                cover();                                // an inventory update in between took it off: on again
            }
        }
        if (!attached) {
            // waiting for the lens's chunk: the player stays on the spot (inside the white), not where they joined
            if (viewer.getWorld() != cam.getWorld() || viewer.getLocation().distanceSquared(cam.getLocation()) > 0.25) {
                viewer.teleport(cam.getLocation());
            }
            if (!lensSent()) {
                sentHolds = 0;
                return;
            }
            if (++sentHolds >= SENT_HOLDS) {
                attach();
            }
            return;
        }
        Entity target = viewer.getSpectatorTarget();
        if (target == null || !target.getUniqueId().equals(cam.getUniqueId())) {
            if (viewer.getWorld() != cam.getWorld() || viewer.getLocation().distanceSquared(cam.getLocation()) > 64 * 64) {
                viewer.teleport(cam.getLocation());
            }
            viewer.setSpectatorTarget(cam);
            lastSendTick = Bukkit.getCurrentTick();
            return;
        }
        // the client may not be on the lens although the server is (see ACTIVE): inside the white the lens goes
        // out again on a beat, in the open picture as soon as the client's own movement gives it away
        int now = Bukkit.getCurrentTick();
        if (now - lastSendTick > GRACE && viewer.getWorld() == cam.getWorld()
                && viewer.getLocation().distanceSquared(cam.getLocation()) > 0.01) {
            // the server holds a spectator exactly on the lens: only the client's own movement puts them elsewhere
            strays++;
            wantResend = true;
        }
        boolean veil = !white.isEmpty();
        if (veil) {
            if (now - lastSendTick >= VEIL_RESEND) {
                veilResends++;
                wantResend = false;
                rebind();
            }
        } else if (wantResend && now - lastSendTick >= OPEN_RESEND) {
            openResends++;
            wantResend = false;
            rebind();
        }
    }

    /**
     * Adds {@code layers} pairs of white sheets around the lens. Each layer is a little more opaque screen.
     */
    public void addWhite(int layers, int alpha) {
        for (int i = 0; i < layers; i++) {
            sheets(i, alpha);
        }
    }

    /** One pair of sheets (before and behind the lens) at depth {@code index}. */
    private List<TextDisplay> sheets(int index, int alpha) {
        List<TextDisplay> pair = new ArrayList<>(2);
        for (int dir = -1; dir <= 1; dir += 2) {
            final float z = dir * (1.1f + index * 0.05f);
            TextDisplay t = cam.getWorld().spawn(cam.getLocation(), TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.addScoreboardTag(BlockRig.TAG);
                d.getPersistentDataContainer().set(BlockRig.key(plugin), PersistentDataType.BYTE, (byte) 1);
                d.text(Component.text(" "));
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(alpha, 232, 233, 240));
                d.setShadowed(false);
                d.setBillboard(Display.Billboard.CENTER);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(new Transformation(new Vector3f(0f, -3f, z), new Quaternionf(),
                        new Vector3f(96f, 24f, 1f), new Quaternionf()));
            });
            viewer.showEntity(plugin, t);
            cam.addPassenger(t);
            white.add(t);
            pair.add(t);
        }
        return pair;
    }

    /**
     * The white closes in over {@code ticks} as one soft fade (2026-12-05: the films added whole sheets in three
     * to five hard steps, and each step showed). One sheet thickens tick by tick from the thinnest veil the
     * client draws (a tenth) to nearly solid, a second closes the rest, and the last tick puts the full white on
     * top. Driven here every tick, so it needs nothing from the client but drawing what it is sent.
     */
    public void fadeWhite(int ticks) {
        if (fade != null) {
            fade.cancel();
            fade = null;
        }
        if (!cam.isValid()) {
            return;
        }
        final int span = Math.max(6, ticks);
        final int firstSpan = Math.max(4, (int) Math.round(span * 0.8));
        final int thin = 26;
        final int thick = 235;
        final int base = white.size() / 2;
        final List<TextDisplay> first = sheets(base + 1, thin);
        final List<TextDisplay> second = new ArrayList<>();
        final int[] step = {0};
        fade = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int i = ++step[0];
            if (closed || !cam.isValid()) {
                if (fade != null) {
                    fade.cancel();
                    fade = null;
                }
                return;
            }
            if (i <= firstSpan) {
                shade(first, thin + (thick - thin) * i / firstSpan);
            } else if (i < span) {
                if (second.isEmpty()) {
                    second.addAll(sheets(base + 2, thin));
                }
                shade(second, thin + (thick - thin) * (i - firstSpan) / Math.max(1, span - firstSpan));
            } else {
                addWhite(2, thick);
                if (fade != null) {
                    fade.cancel();
                    fade = null;
                }
            }
        }, 1L, 1L);
    }

    private static void shade(List<TextDisplay> sheets, int alpha) {
        int a = Math.max(26, Math.min(255, alpha));
        for (TextDisplay t : sheets) {
            if (t.isValid()) {
                t.setInterpolationDelay(0);
                t.setInterpolationDuration(1);
                t.setBackgroundColor(Color.fromARGB(a, 232, 233, 240));
            }
        }
    }

    /** Peels the white away over {@code ticks} (shrinks every layer to nothing), then drops it. */
    public void clearWhite(int ticks) {
        if (fade != null) {
            fade.cancel();
            fade = null;
        }
        List<TextDisplay> going = new ArrayList<>(white);
        white.clear();
        int k = 0;
        for (TextDisplay t : going) {
            if (!t.isValid()) {
                continue;
            }
            Transformation now = t.getTransformation();
            t.setInterpolationDelay(k++ % 3);
            t.setInterpolationDuration(ticks);
            t.setTransformation(new Transformation(now.getTranslation(), now.getLeftRotation(),
                    new Vector3f(0.01f, 0.01f, 1f), now.getRightRotation()));
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> going.forEach(TextDisplay::remove), ticks + 4L);
    }

    /**
     * Ends the shot: the player gets their body back at {@code feet} in {@code mode}. Put {@code feet} one eye
     * height below the last frame and the cut is invisible.
     */
    public void end(Location feet, GameMode mode) {
        letGo = true;
        uncover();
        try {
            viewer.setSpectatorTarget(null);
        } catch (Throwable ignored) {
        }
        if (viewer.isOnline()) {
            if (mode != null) {
                viewer.setGameMode(mode);
            }
            if (feet != null) {
                viewer.teleport(feet);
                viewer.setFallDistance(0f);
            }
        }
        remove();
    }

    public void remove() {
        letGo = true;
        uncover();
        ACTIVE.remove(viewer.getUniqueId(), this);
        if (fade != null) {
            fade.cancel();
            fade = null;
        }
        if (!closed) {
            closed = true;
            // evidence for what nobody can see from the server: did the client stay on the lens?
            plugin.getLogger().info("[Proof] film " + viewer.getName() + ": "
                    + (strays == 0 ? "client stayed on the lens" : "client LEFT the lens, " + strays
                            + " stray moves, sent again " + openResends + " times")
                    + " (" + (Bukkit.getCurrentTick() - bornTick) + " ticks, " + veilResends
                    + " sends inside the white" + (attached ? "" : ", never attached") + ")");
        }
        de.aetherion.core.api.HudStage.filmCloses(viewer);
        for (TextDisplay t : white) {
            try {
                t.remove();
            } catch (Throwable ignored) {
            }
        }
        white.clear();
        try {
            for (Entity p : cam.getPassengers()) {
                p.remove();
            }
            cam.remove();
        } catch (Throwable ignored) {
        }
    }
}
