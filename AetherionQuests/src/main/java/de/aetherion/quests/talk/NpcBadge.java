package de.aetherion.quests.talk;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Material;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The badge right over an NPC's head: a capsule in the NPC's colour holding the icon of what the NPC carries and
 * its name, the quest coin pinned to its left end, and the talk field grows out of it (see {@link TalkField}).
 * <p>
 * Glyphs come from the pack font {@code aetherion:npc} (AetherionItems/tools/gen_npc_badges.py, code points
 * mirrored here). A badge is two displays at one anchor and one scale: the capsule behind, the label (emblem and
 * name) a hair in front; each player gets their own coin display. The capsule is drawn in greys, so the display's
 * text colour (the accent) tints it: the rim in the accent, the body a dark glass of the same hue.
 * <p>
 * On a one-line display the capsule runs from the box bottom (the display's origin) 13 px up, centred on the
 * capital letters at 6.5 px; the coin shares that centre.
 */
public final class NpcBadge {

    private NpcBadge() {
    }

    public static final Key FONT = Key.key("aetherion", "npc");

    private static final char NEG = '';
    private static final char GAP = '';
    private static final char COIN = '';
    private static final char EMBLEM = '';
    private static final char CAP_LEFT = '';
    private static final char CAP_RIGHT = '';
    /** Fill pieces in px; code point = U+ED02 + index. */
    private static final int[] FILLS = {1, 2, 4, 8, 16, 32, 64};

    /** Capsule height and its middle in px: the coin and the talk field's bottom edge sit on that middle. */
    public static final int HEIGHT_PX = 13;
    public static final float MID_PX = 6.5f;
    /** Each cap is 7 px: the narrowest capsule is just the two caps. */
    private static final int CAP_PX = 7;
    /** Capsule edge to the emblem / to the end of the name. */
    private static final int PAD_PX = 4;
    /** An emblem's advance: the 8 px icon + 1. A few icons are a pixel narrower: half a pixel off-centre at most. */
    private static final int EMBLEM_ADVANCE = 9;
    private static final int GAP_PX = 2;
    public static final int COIN_PX = 11;
    /** The coin overlaps the capsule's left end by this much. */
    private static final int COIN_OVERLAP_PX = 3;

    /** Depth (local +Z faces the viewer): the label in front of its capsule, the coin in front of both. */
    private static final float Z_LABEL = 0.01f;
    private static final float Z_COIN = 0.02f;

    private static final TextColor WHITE = TextColor.color(0xFFFFFF);
    /** Leather pieces are grey in vanilla (dyed at runtime): their emblems get the undyed leather colour. */
    private static final TextColor LEATHER = TextColor.color(0xA06540);

    /** Mirrors EMBLEMS in gen_npc_badges.py: code point order, append only. */
    private static final List<String> EMBLEMS = List.of(
            "IRON_SWORD", "IRON_PICKAXE", "IRON_AXE", "IRON_HOE", "IRON_CHESTPLATE", "IRON_NUGGET", "IRON_DOOR",
            "GOLDEN_SWORD", "GOLDEN_AXE", "GOLD_NUGGET", "MACE", "BOW", "FISHING_ROD", "SHEARS", "BRUSH",
            "FLINT_AND_STEEL", "SPYGLASS", "CLOCK", "LANTERN", "CANDLE", "BELL", "CHAIN", "LEAD", "BOOK",
            "WRITABLE_BOOK", "WRITTEN_BOOK", "PAPER", "MAP", "FILLED_MAP", "PAINTING", "GOAT_HORN", "STICK", "BONE",
            "BONE_MEAL", "INK_SAC", "HONEYCOMB", "SNOWBALL", "EGG", "ENDER_PEARL", "EXPERIENCE_BOTTLE",
            "GLASS_BOTTLE", "POTION", "EMERALD", "AMETHYST_SHARD", "AMETHYST_CLUSTER", "RAW_IRON", "COAL",
            "NAUTILUS_SHELL", "COD", "KELP", "OAK_BOAT", "BREAD", "APPLE", "CARROT", "WHEAT", "COOKED_CHICKEN",
            "RED_MUSHROOM", "OAK_SAPLING", "SPRUCE_SAPLING", "OAK_LOG", "SPRUCE_LOG", "COBBLESTONE", "GRAVEL",
            "ANVIL", "LEATHER_BOOTS", "LEATHER_LEGGINGS", "LEATHER_CHESTPLATE");

    /** Who a badge names: plain name, accent, and what the NPC holds (null = no emblem). */
    public record Spec(String name, TextColor accent, Material hand) {

        public Spec {
            name = name == null ? "" : TalkText.strip(name).trim();
            accent = accent == null ? TalkChrome.QUEST : accent;
        }

        public int widthPx() {
            return NpcBadge.widthPx(name, hand);
        }

        public Component capsule() {
            return NpcBadge.capsule(widthPx(), accent);
        }

        public Component label() {
            return NpcBadge.label(name, accent, hand);
        }
    }

    /* =====================================================================
     * Text
     * ===================================================================== */

    /** The emblem's code point for what an NPC holds, or 0 when there is none. */
    static char emblem(Material hand) {
        if (hand == null) {
            return 0;
        }
        int i = EMBLEMS.indexOf(hand.name());
        return i < 0 ? 0 : (char) (EMBLEM + i);
    }

    /** Visible width of the capsule for this name and emblem, in px. */
    public static int widthPx(String name, Material hand) {
        int label = TalkChrome.width(name, false);
        if (emblem(hand) != 0) {
            label += EMBLEM_ADVANCE + GAP_PX;
        }
        return Math.max(2 * CAP_PX, label - 1 + 2 * PAD_PX);
    }

    /** The capsule, {@code widthPx} wide: left cap, fills (widest first), right cap, joined by -1 spaces. */
    public static Component capsule(int widthPx, TextColor accent) {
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
    public static Component label(String name, TextColor accent, Material hand) {
        Component out = Component.empty();
        char e = emblem(hand);
        if (e != 0) {
            boolean leather = hand.name().startsWith("LEATHER_");
            out = out.append(Component.text(String.valueOf(e) + GAP).font(FONT).color(leather ? LEATHER : WHITE));
        }
        return out.append(Component.text(name == null ? "" : name, nameColor(accent)));
    }

    /** The name: the accent lifted most of the way to white, so it reads on the dark capsule. */
    public static TextColor nameColor(TextColor accent) {
        return safe(TalkChrome.mix(accent == null ? TalkChrome.QUEST : accent, WHITE, 0.6));
    }

    /** Quest coin: gold "!" (a job on offer), green "?" (hand it in), grey "?" (in progress). */
    public static Component coin(TalkChrome.Mark mark) {
        int k = switch (mark) {
            case AVAILABLE -> 0;
            case READY -> 1;
            case PENDING -> 2;
        };
        return Component.text(String.valueOf((char) (COIN + k))).font(FONT).color(WHITE);
    }

    /** The HUD text shader moves GUI glyphs coloured (76..79, …): never tint with those reds. */
    static TextColor safe(TextColor c) {
        if (c == null) {
            return WHITE;
        }
        return c.red() >= 76 && c.red() <= 79 ? TextColor.color(80, c.green(), c.blue()) : c;
    }

    /* =====================================================================
     * Displays
     * ===================================================================== */

    /** Capsule look: no shadow (it would draw a dark twin a pixel off), no background quad, never wraps. */
    public static void styleCapsule(TextDisplay d) {
        style(d, false);
    }

    /** Label look: a soft shadow under emblem and name. */
    public static void styleLabel(TextDisplay d) {
        style(d, true);
    }

    public static void styleCoin(TextDisplay d) {
        style(d, false);
    }

    private static void style(TextDisplay d, boolean shadow) {
        TalkChrome.base(d);
        d.setShadowed(shadow);
        d.setAlignment(TextDisplay.TextAlignment.CENTER);
        d.setLineWidth(1000);
        d.setBackgroundColor(TalkChrome.none());
    }

    public static Transformation capsuleAt() {
        return at(0f);
    }

    public static Transformation labelAt() {
        return at(Z_LABEL);
    }

    private static Transformation at(float z) {
        float s = TalkChrome.BADGE_SCALE;
        return new Transformation(new Vector3f(0f, 0f, z), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f());
    }

    /**
     * The coin of a capsule {@code widthPx} wide at {@code k} times its size, kept centred on its spot over the
     * capsule's left end (a display scales about its origin; the coin's own centre sits at 0.5 / 6.5 px, the
     * capsule's left edge at 0.5 - width / 2).
     */
    public static Transformation coinAt(int widthPx, float k) {
        float s = TalkChrome.BADGE_SCALE;
        float u = TalkChrome.PX * s;
        float kk = Math.max(0.01f, k);
        float cx = 0.5f - widthPx / 2f + COIN_OVERLAP_PX - COIN_PX / 2f;
        return new Transformation(
                new Vector3f((cx - 0.5f * kk) * u, (MID_PX - MID_PX * kk) * u, Z_COIN),
                new AxisAngle4f(),
                new Vector3f(s * kk, s * kk, s * kk),
                new AxisAngle4f());
    }
}
