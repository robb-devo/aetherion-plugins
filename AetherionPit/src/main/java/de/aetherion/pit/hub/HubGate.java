package de.aetherion.pit.hub;

import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hub.fx.HubVfx;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The moon gate to Aetherion, the hub's main attraction (round 5, 2026-11-28): a ring of runes (the letters of
 * its name) circles the gate inside a thin band of light, motes drift into it, its name stands on the lintel.
 * Since 2026-11-29 it is always awake (Robb: from afar it looked off and asleep, and woke with a jump only when
 * somebody stood in front of it): the runes turn and glow brightly for everybody at any distance; coming close only
 * adds the chime and a wave of light. All of it is drawn with the network's display effects, no particles.
 *
 * <p>Read from the {@code portals.aetherion} box; the runes sit on the side the hub spawn is on.
 */
public final class HubGate {

    public static final String TAG = "ae_hub_gate";
    private static final Key RUNES = Key.key("minecraft", "alt");
    private static final String WORD = "lullvane";
    private static final double WAKE_RADIUS = 11.0;
    private static final TextColor RUNE_AWAKE = TextColor.color(0xF3D9FF);
    private static final Color RING_AWAKE = Color.fromRGB(0xFFD0F4);
    /** the ring's twin shade, one step of green away: the eye cannot tell them apart (see {@link #tick}) */
    private static final Color RING_TWIN = Color.fromRGB(0xFFD1F4);
    private static final float RUNE_S = 3.0f;

    private final AetherionPit plugin;
    private Location centre;          // middle of the opening, a little in front of the surface
    private Vector3f normal;          // points at the arriving players
    private Vector3f across;          // to the right of somebody who looks at the gate
    private float radius;
    private final List<TextDisplay> runes = new ArrayList<>();
    private TextDisplay ring;
    private TextDisplay title;
    private float angle;
    /** always true since 2026-11-29: the gate no longer sleeps when nobody stands in front of it */
    private boolean awake = true;
    private long lastWave;
    private int step;
    private final Map<UUID, Long> greeted = new HashMap<>();

    public HubGate(AetherionPit plugin) {
        this.plugin = plugin;
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        HubPortals.Gate gate = plugin.portals() == null ? null : plugin.portals().gate("aetherion");
        if (gate == null) {
            return;
        }
        Location c = gate.center();
        Location spawn = plugin.safeZone().spawn();
        boolean xAxis = gate.normalAxis() == 0;
        double side = spawn == null ? 1 : Math.signum(xAxis ? spawn.getX() - c.getX() : spawn.getZ() - c.getZ());
        if (side == 0) {
            side = 1;
        }
        normal = xAxis ? new Vector3f((float) side, 0, 0) : new Vector3f(0, 0, (float) side);
        // text looks along the normal: its own x axis (to the reader's right) is up x normal
        across = new Vector3f(0, 1, 0).cross(normal);
        double half = xAxis ? (gate.max()[0] - gate.min()[0] + 1) / 2.0 : (gate.max()[2] - gate.min()[2] + 1) / 2.0;
        // the frame may stand out in front of the gate's box: the runes go in front of the frame, not inside it
        double out = half + frameDepth(c.getWorld(), gate, xAxis, (int) side) + 0.12;
        centre = c.clone().add(normal.x * out, 0, normal.z * out);
        double w = xAxis ? gate.max()[2] - gate.min()[2] + 1 : gate.max()[0] - gate.min()[0] + 1;
        double h = gate.max()[1] - gate.min()[1] + 1;
        radius = (float) (Math.max(w, h) / 2.0 + 0.75);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 10L);
    }

    public boolean enabled() {
        return centre != null;
    }

    /** how many layers of solid blocks stand in front of the gate's box around its opening (its frame) */
    private static int frameDepth(World world, HubPortals.Gate gate, boolean xAxis, int side) {
        int front = xAxis ? (side > 0 ? gate.max()[0] : gate.min()[0]) : (side > 0 ? gate.max()[2] : gate.min()[2]);
        int a0 = (xAxis ? gate.min()[2] : gate.min()[0]) - 2, a1 = (xAxis ? gate.max()[2] : gate.max()[0]) + 2;
        int depth = 0;
        for (int d = 1; d <= 3; d++) {
            boolean any = false;
            for (int y = gate.min()[1]; y <= gate.max()[1] + 2 && !any; y++) {
                for (int a = a0; a <= a1 && !any; a++) {
                    any = (xAxis ? world.getBlockAt(front + d * side, y, a) : world.getBlockAt(a, y, front + d * side))
                            .getType().isOccluding();
                }
            }
            if (!any) {
                break;
            }
            depth = d;
        }
        return depth;
    }

    /** rotation of something that lies in the gate's plane, turned by {@code spin} about the gate's axis */
    private Quaternionf plane(float spin) {
        return HubVfx.basis(new Vector3f(across), new Vector3f(normal)).rotateZ(spin);
    }

    private Transformation ringAt(float r, float depth) {
        float s = r * 2f / HubVfx.GLYPH;
        return HubVfx.plane(plane(0f), new Vector3f(normal).mul(depth), s, s);
    }

    /** one rune on the circle at angle a (0 = to the right, counter-clockwise), its head pointing outwards */
    private Transformation runeAt(float a, float r) {
        Quaternionf q = plane(a - (float) Math.PI / 2f);
        Vector3f pos = new Vector3f(across).mul((float) Math.cos(a) * r).add(0, (float) Math.sin(a) * r, 0)
                .add(new Vector3f(normal).mul(0.05f));
        // a text display hangs on its bottom middle: pull it back by half a letter so the letter sits on the circle
        Vector3f down = q.transform(new Vector3f(0, 0.11f * RUNE_S, 0));
        return new Transformation(pos.sub(down), q, new Vector3f(RUNE_S, RUNE_S, RUNE_S), new Quaternionf());
    }

    private boolean alive() {
        if (ring == null || !ring.isValid() || title == null || !title.isValid() || runes.size() != WORD.length()) {
            return false;
        }
        for (TextDisplay d : runes) {
            if (!d.isValid()) {
                return false;
            }
        }
        return true;
    }

    private void spawn() {
        remove();
        HubVfx vfx = HubFx.vfx();
        if (vfx == null) {
            return;
        }
        World w = centre.getWorld();
        ring = vfx.hold(centre, HubVfx.RING, RING_AWAKE, Display.Billboard.FIXED, ringAt(radius + 0.55f, 0f), 2.0f);
        if (ring == null) {
            return;
        }
        ring.addScoreboardTag(TAG);
        ring.setTextOpacity((byte) 190);
        for (int i = 0; i < WORD.length(); i++) {
            float a = (float) (i * Math.PI * 2 / WORD.length());
            String ch = String.valueOf(WORD.charAt(i));
            Transformation at = runeAt(a, radius);
            runes.add(w.spawn(centre, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.text(Component.text(ch).font(RUNES).color(RUNE_AWAKE));
                d.setBillboard(Display.Billboard.FIXED);
                d.setShadowed(false);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(2.0f);
                d.setTransformation(at);
            }));
        }
        // the name on the lintel
        Location top = centre.clone().add(0, radius - 0.75 + 0.22, 0);
        title = w.spawn(top, TextDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.text(gradient("LULLVANE", TextColor.color(0xD9BBFF), TextColor.color(0xFFC6F2)).decorate(TextDecoration.BOLD));
            d.setBillboard(Display.Billboard.FIXED);
            d.setAlignment(TextDisplay.TextAlignment.CENTER);
            d.setShadowed(true);
            d.setSeeThrough(false);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(2.0f);
            float s = 2.3f;
            d.setTransformation(new Transformation(new Vector3f(), plane(0f), new Vector3f(s, s, s), new Quaternionf()));
        });
        angle = 0f;
        awake = true;
    }

    public void remove() {
        for (Entity e : new Entity[]{ring, title}) {
            if (e != null && e.isValid()) {
                e.remove();
            }
        }
        for (TextDisplay d : runes) {
            if (d.isValid()) {
                d.remove();
            }
        }
        runes.clear();
        ring = title = null;
    }

    private void tick() {
        World w = centre.getWorld();
        if (!w.isChunkLoaded(centre.getBlockX() >> 4, centre.getBlockZ() >> 4) || w.getPlayers().isEmpty()) {
            return;
        }
        if (!alive()) {
            spawn();
            return;
        }
        step++;
        // A client measures a text display's line once and keeps that width until the text changes. Whoever sees
        // the gate before the server pack has loaded measures the ring glyph without its font, and the ring then
        // hangs to the right of the gate for good (2026-11-29, Robb: the runes right, the circle off; before the
        // gate was always awake it jumped into place when it woke and changed colour). Two shades no eye can tell
        // apart, swapped every two seconds, make every client measure it again once its pack is in.
        if (step % 4 == 0) {
            HubVfx.recolor(ring, HubVfx.RING, (step / 4) % 2 == 0 ? RING_AWAKE : RING_TWIN);
        }
        long now = System.currentTimeMillis();
        boolean greet = false;
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(centre) < WAKE_RADIUS * WAKE_RADIUS) {
                Long last = greeted.get(p.getUniqueId());
                if (last == null || now - last > 25_000L) {
                    // somebody steps up to it: a chime and a wave of light (the gate itself is always awake)
                    p.playSound(centre, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.7f, 0.6f);
                    p.playSound(centre, Sound.BLOCK_BEACON_AMBIENT, 0.5f, 1.6f);
                    greet = true;
                }
                greeted.put(p.getUniqueId(), now);
            }
        }
        if (greet && now - lastWave > 4_000L) {
            lastWave = now;
            Vfx.wave(centre.clone().add(0, -radius + 0.9, 0), HubFx.AETHER_PINK, 2.6, 16);
        }
        angle += 0.2f;
        float breath = 1f + 0.015f * (float) Math.sin(step * 0.35);
        for (int i = 0; i < runes.size(); i++) {
            float a = angle + (float) (i * Math.PI * 2 / runes.size());
            animate(runes.get(i), runeAt(a, radius * breath));
        }
        // motes drift from around the ring into the gate
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int motes = awake ? 2 : 1;
        for (int i = 0; i < motes; i++) {
            double a = r.nextDouble(Math.PI * 2);
            double rr = radius * (1.1 + r.nextDouble() * 0.5);
            Location from = centre.clone().add(across.x * Math.cos(a) * rr + normal.x * 1.2, Math.sin(a) * rr,
                    across.z * Math.cos(a) * rr + normal.z * 1.2);
            Vector drift = centre.toVector().subtract(from.toVector()).multiply(0.9);
            Vfx.motes(from, r.nextBoolean() ? HubFx.AETHER : HubFx.AETHER_PINK, 1, 0.05, drift, 28);
        }
        if (awake && step % 6 == 0) {
            Vfx.spark(centre.clone().add(across.x * r.nextGaussian() * radius * 0.35, r.nextGaussian() * radius * 0.35,
                    across.z * r.nextGaussian() * radius * 0.35), HubFx.PALE, 0.4);
        }
    }

    /** set every ten ticks, each move glides fourteen: a late packet no longer makes the runes stand still (see HubEvents) */
    private static void animate(TextDisplay d, Transformation to) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(14);
        d.setTransformation(to);
    }

    /** Somebody walked through: a flash of the gate's own light. */
    public void flash() {
        if (centre == null) {
            return;
        }
        Vfx.burst(centre, HubFx.AETHER_PINK, radius * 2.2, 14);
        Vfx.orb(centre, null, HubFx.AETHER, radius * 1.6, 12);
        Vfx.motes(centre, HubFx.PALE, 6, radius * 0.4, new Vector(normal.x * 2.0, 0.6, normal.z * 2.0), 22);
    }

    /** The dragon streams into the gate (HubEvents, the greeting): a soft pulse of its light, lighter than {@link #flash}. */
    public void breathe() {
        if (centre == null) {
            return;
        }
        Vfx.wave(centre.clone().add(0, -radius + 0.9, 0), HubFx.AETHER_PINK, 2.6, 16);
        Vfx.motes(centre, HubFx.GOLD, 3, radius * 0.5, new Vector(-normal.x * 1.6, 0.2, -normal.z * 1.6), 18);
    }

    private static Component gradient(String text, TextColor from, TextColor to) {
        TextComponent.Builder b = Component.text();
        int n = Math.max(1, text.length() - 1);
        for (int i = 0; i < text.length(); i++) {
            b.append(Component.text(text.charAt(i), TextColor.lerp(i / (float) n, from, to)));
        }
        return b.build();
    }
}
