package de.aetherion.pit.hub;

import de.aetherion.core.api.TextWidth;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * The badge right over an NPC's head, the same one every quest NPC wears on the other servers: a capsule in the
 * NPC's colour holding the icon of what it carries and its name. Two displays at one anchor and one scale, the
 * capsule behind, the label a hair in front; everybody sees it.
 * <p>
 * The hub has no Quests, so what AetherionQuests' {@code NpcBadge} knows is repeated here: the glyphs come from the
 * pack font {@code aetherion:npc} (AetherionItems/tools/gen_npc_badges.py, code points mirrored below). The capsule
 * is drawn in greys, so the display's text colour (the accent) tints it. {@link HubField} grows out of it.
 */
final class HubBadge {

    static final String TAG = "ae_hub_badge";
    static final Key FONT = Key.key("aetherion", "npc");

    private static final char NEG = '';
    private static final char GAP = '';
    private static final char EMBLEM = '';
    /** The quest coin's gold "!" (Quests' {@code NpcBadge.coin}, AVAILABLE): this NPC has something for you. */
    private static final char COIN = '';
    private static final char CAP_LEFT = '';
    private static final char CAP_RIGHT = '';
    /** Fill pieces in px; code point = U+ED02 + index. */
    private static final int[] FILLS = {1, 2, 4, 8, 16, 32, 64};
    /** Index of what an NPC holds in gen_npc_badges.py's EMBLEMS (code point U+EC40 + index). */
    static final int EMBLEM_BELL = 20;

    /** Capsule height and its middle in px (the talk field's bottom edge sits on that middle). */
    static final int HEIGHT_PX = 13;
    static final float MID_PX = 6.5f;
    static final float SCALE = 0.7f;
    static final float PX = 0.025f;
    private static final int CAP_PX = 7;
    private static final int PAD_PX = 4;
    private static final int EMBLEM_ADVANCE = 9;
    private static final int GAP_PX = 2;
    private static final float Z_LABEL = 0.01f;
    private static final int COIN_PX = 11;
    private static final int COIN_OVERLAP_PX = 3;
    private static final float Z_COIN = 0.02f;

    private static final TextColor WHITE = TextColor.color(0xFFFFFF);

    private HubBadge() {
    }

    /** Visible width of the capsule for this name and emblem (or -1 for none), in px. */
    static int widthPx(String name, int emblem) {
        int label = width(name);
        if (emblem >= 0) {
            label += EMBLEM_ADVANCE + GAP_PX;
        }
        return Math.max(2 * CAP_PX, label - 1 + 2 * PAD_PX);
    }

    static int width(String text) {
        int w = TextWidth.of(Component.text(text));
        return w == TextWidth.UNKNOWN ? text.length() * 6 : w;
    }

    /** The capsule, {@code widthPx} wide: left cap, fills (widest first), right cap, joined by -1 spaces. */
    static Component capsule(int widthPx, TextColor accent) {
        StringBuilder out = new StringBuilder();
        out.append(CAP_LEFT).append(NEG);
        int rest = Math.max(0, widthPx - 2 * CAP_PX);
        for (int i = FILLS.length - 1; i >= 0; i--) {
            while (rest >= FILLS[i]) {
                out.append((char) (CAP_RIGHT + 1 + i)).append(NEG);
                rest -= FILLS[i];
            }
        }
        out.append(CAP_RIGHT);
        return Component.text(out.toString()).font(FONT).color(safe(accent));
    }

    /** Emblem and name, centred on the capsule by the display itself. */
    static Component label(String name, TextColor accent, int emblem) {
        Component out = Component.empty();
        if (emblem >= 0) {
            out = out.append(Component.text(String.valueOf((char) (EMBLEM + emblem)) + GAP).font(FONT).color(WHITE));
        }
        return out.append(Component.text(name, nameColor(accent)));
    }

    /** The name: the accent lifted most of the way to white, so it reads on the dark capsule. */
    static TextColor nameColor(TextColor accent) {
        return safe(mix(accent, WHITE, 0.6));
    }

    /** The HUD text shader moves GUI glyphs coloured (76..79, ...): never tint with those reds. */
    private static TextColor safe(TextColor c) {
        return c.red() >= 76 && c.red() <= 79 ? TextColor.color(80, c.green(), c.blue()) : c;
    }

    static TextColor mix(TextColor a, TextColor b, double t) {
        double k = Math.max(0.0, Math.min(1.0, t));
        return TextColor.color(
                (int) Math.round(a.red() + (b.red() - a.red()) * k),
                (int) Math.round(a.green() + (b.green() - a.green()) * k),
                (int) Math.round(a.blue() + (b.blue() - a.blue()) * k));
    }

    private static Transformation at(float z) {
        return new Transformation(new Vector3f(0f, 0f, z), new AxisAngle4f(), new Vector3f(SCALE, SCALE, SCALE),
                new AxisAngle4f());
    }

    /**
     * The coin on the capsule's left end at {@code k} times its size, kept on its spot (as Quests' {@code
     * NpcBadge.coinAt}: a display scales about its origin; the coin's centre sits at 0.5 / 6.5 px).
     */
    private static Transformation coinAt(int widthPx, float k) {
        float u = PX * SCALE;
        float cx = 0.5f - widthPx / 2f + COIN_OVERLAP_PX - COIN_PX / 2f;
        return new Transformation(new Vector3f((cx - 0.5f * k) * u, (MID_PX - MID_PX * k) * u, Z_COIN),
                new AxisAngle4f(), new Vector3f(SCALE * k, SCALE * k, SCALE * k), new AxisAngle4f());
    }

    /** One badge in the world. */
    static final class Badge {
        private final TextDisplay capsule;
        private final TextDisplay label;
        private final int widthPx;
        /** the gold "!" on the capsule's left end: hidden, shown only to whom it is meant for */
        private TextDisplay coin;
        private boolean coinBig;

        private Badge(TextDisplay capsule, TextDisplay label, int widthPx) {
            this.capsule = capsule;
            this.label = label;
            this.widthPx = widthPx;
        }

        /** Show the gold "!" to this player (spawned on first use). */
        void showCoin(Plugin plugin, Player player) {
            if (coin == null || !coin.isValid()) {
                Location at = capsule.getLocation();
                coin = part(at, Component.text(String.valueOf(COIN)).font(FONT).color(WHITE), false, coinAt(widthPx, 1f), false);
            }
            player.showEntity(plugin, coin);
        }

        void hideCoin(Plugin plugin, Player player) {
            if (coin != null && coin.isValid()) {
                player.hideEntity(plugin, coin);
            }
        }

        /** One slow breath of the coin (call about once a second): it swells a little and settles, never resent as is. */
        void breathe() {
            if (coin == null || !coin.isValid()) {
                return;
            }
            coinBig = !coinBig;
            coin.setInterpolationDelay(0);
            coin.setInterpolationDuration(16);
            coin.setTransformation(coinAt(widthPx, coinBig ? 1.13f : 1f));
        }

        int widthPx() {
            return widthPx;
        }

        boolean valid() {
            return capsule.isValid() && label.isValid();
        }

        void remove() {
            for (Entity part : new Entity[] {capsule, label, coin}) {
                if (part != null && part.isValid()) {
                    part.remove();
                }
            }
        }
    }

    /** Spawn the badge with its origin (the capsule's bottom edge) at {@code at}; null when it can't stand there. */
    static Badge spawn(Location at, String name, TextColor accent, int emblem) {
        World world = at == null ? null : at.getWorld();
        if (world == null || !world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return null;
        }
        int width = widthPx(name, emblem);
        TextDisplay capsule = part(at, capsule(width, accent), false, at(0f), true);
        TextDisplay label = part(at, label(name, accent, emblem), true, at(Z_LABEL), true);
        return new Badge(capsule, label, width);
    }

    private static TextDisplay part(Location at, Component text, boolean shadow, Transformation placed, boolean everybody) {
        return at.getWorld().spawn(at, TextDisplay.class, d -> {
            d.setVisibleByDefault(everybody);
            d.setPersistent(false);
            d.setGravity(false);
            d.setInvulnerable(true);
            d.addScoreboardTag(TAG);
            d.setBillboard(Display.Billboard.CENTER);
            d.setSeeThrough(false);
            d.setDefaultBackground(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setShadowed(shadow);
            d.setAlignment(TextDisplay.TextAlignment.CENTER);
            d.setLineWidth(1000);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setViewRange(0.5f);
            d.text(text);
            d.setTransformation(placed);
        });
    }

    /** Take every badge of this kind out of {@code world} (leftovers of a crashed run). */
    static void purge(World world) {
        if (world == null) {
            return;
        }
        for (TextDisplay display : world.getEntitiesByClass(TextDisplay.class)) {
            if (display.getScoreboardTags().contains(TAG)) {
                display.remove();
            }
        }
    }
}
