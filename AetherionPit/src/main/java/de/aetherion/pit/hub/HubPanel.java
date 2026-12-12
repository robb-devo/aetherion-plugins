package de.aetherion.pit.hub;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * One floating panel for one player, in the look of the network's talk bubbles (AetherionQuests TalkChrome /
 * TalkPanel: dark ink, light text, a thin rim in an accent colour made of a slightly larger twin behind it).
 * The hub has no Quests, so the few constants are repeated here. Only the viewer sees it; it blooms out and tucks
 * away like the talk UI does.
 */
public final class HubPanel {

    public static final String TAG = "ae_hub_panel";
    public static final TextColor TEXT = TextColor.color(0xF6EEDD);
    public static final TextColor MUTED = TextColor.color(0xBBAD94);
    public static final TextColor FAINT = TextColor.color(0x7F715E);
    public static final TextColor GOLD = TextColor.color(0xF5C451);
    public static final TextColor READY = TextColor.color(0x7CE8A0);
    public static final TextColor WARN = TextColor.color(0xF08C78);
    private static final int INK_R = 30, INK_G = 22, INK_B = 16;
    private static final int BODY_ALPHA = 222;
    private static final int RIM_ALPHA = 130;
    private static final float PX = 0.025f;
    private static final int LINE_PX = 10;
    private static final float RIM_PX = 1.25f;
    private static final float RIM_DEPTH = 0.012f;
    private static final float COLLAPSED = 0.01f;
    private static final byte INVISIBLE_TEXT = 12;

    private final Plugin plugin;
    private final TextDisplay body;
    private final TextDisplay rim;
    private final float scale;
    private float sx = 1f;
    private float sy = 1f;

    private HubPanel(Plugin plugin, TextDisplay body, TextDisplay rim, float scale) {
        this.plugin = plugin;
        this.body = body;
        this.rim = rim;
        this.scale = scale;
    }

    /** Opens collapsed at {@code at} (its bottom middle), shows it to {@code viewer} and lets it bloom. */
    public static HubPanel open(Plugin plugin, Player viewer, Location at, List<Component> lines, TextColor accent, float scale) {
        Location spot = at.clone();
        spot.setYaw(0f);
        spot.setPitch(0f);
        TextDisplay body = spot.getWorld().spawn(spot, TextDisplay.class, d -> {
            base(d);
            d.setShadowed(true);
            d.setBackgroundColor(Color.fromARGB(BODY_ALPHA, INK_R, INK_G, INK_B));
            d.setTransformation(scaled(COLLAPSED, 1f, 1f, 0f));
        });
        TextDisplay rim = spot.getWorld().spawn(spot, TextDisplay.class, d -> {
            base(d);
            d.setShadowed(false);
            d.setTextOpacity(INVISIBLE_TEXT);
            TextColor c = accent == null ? GOLD : accent;
            d.setBackgroundColor(Color.fromARGB(RIM_ALPHA, c.red(), c.green(), c.blue()));
            d.setTransformation(scaled(COLLAPSED, 1f, 1f, -RIM_DEPTH));
        });
        HubPanel panel = new HubPanel(plugin, body, rim, scale);
        panel.content(lines);
        viewer.showEntity(plugin, body);
        viewer.showEntity(plugin, rim);
        Bukkit.getScheduler().runTaskLater(plugin, () -> panel.apply(scale * 1.06f, 3), 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> panel.apply(scale, 3), 4L);
        return panel;
    }

    private static void base(TextDisplay d) {
        d.setPersistent(false);
        d.setVisibleByDefault(false);
        d.addScoreboardTag(TAG);
        d.setBillboard(Display.Billboard.CENTER);
        d.setAlignment(TextDisplay.TextAlignment.CENTER);
        d.setLineWidth(260);
        d.setSeeThrough(false);
        d.setDefaultBackground(false);
        d.setBrightness(new Display.Brightness(15, 15));
        d.setViewRange(0.4f);
    }

    public boolean valid() {
        return body != null && body.isValid();
    }

    /** New text; the rim is sized to wrap it evenly. */
    public void content(List<Component> lines) {
        if (!valid()) {
            return;
        }
        Component text = HubScrolls.joinLines(lines);
        body.text(text);
        int widest = 1;
        for (Component c : lines) {
            widest = Math.max(widest, HubScrolls.px(c));
        }
        if (rim != null && rim.isValid()) {
            rim.text(text);
            float w = widest + 1f;
            float h = Math.max(1, lines.size()) * (float) LINE_PX;
            sx = (w + 2f * RIM_PX) / w;
            sy = (h + 2f * RIM_PX) / h;
        }
    }

    private void apply(float s, int ticks) {
        if (!valid()) {
            return;
        }
        body.setInterpolationDelay(0);
        body.setInterpolationDuration(ticks);
        body.setTransformation(scaled(s, 1f, 1f, 0f));
        if (rim != null && rim.isValid()) {
            rim.setInterpolationDelay(0);
            rim.setInterpolationDuration(ticks);
            rim.setTransformation(new Transformation(new Vector3f(0f, -RIM_PX * PX * s, -RIM_DEPTH), new AxisAngle4f(),
                    new Vector3f(s * sx, s * sy, s), new AxisAngle4f()));
        }
    }

    /** Bump and settle (a click that changed something). */
    public void nudge() {
        apply(scale * 1.1f, 2);
        Bukkit.getScheduler().runTaskLater(plugin, () -> apply(scale, 3), 3L);
    }

    public void close() {
        if (!valid()) {
            kill();
            return;
        }
        apply(COLLAPSED, 3);
        Bukkit.getScheduler().runTaskLater(plugin, this::kill, 4L);
    }

    private void kill() {
        if (body != null && body.isValid()) {
            body.remove();
        }
        if (rim != null && rim.isValid()) {
            rim.remove();
        }
    }

    private static Transformation scaled(float s, float kx, float ky, float z) {
        return new Transformation(new Vector3f(0f, 0f, z), new AxisAngle4f(), new Vector3f(s * kx, s * ky, s), new AxisAngle4f());
    }
}
