package de.aetherion.pit.hub;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Hub prop models in the served pack (AetherionItems/tools/gen_hub_props.py): disc_fragment_5 + CustomModelData. */
public final class HubModels {

    public static final Material BASE = Material.DISC_FRAGMENT_5;
    public static final int SCROLL_PAPER = 8101;
    public static final int SCROLL_ROLLER = 8102;
    public static final int LAMP_POST = 8103;
    public static final int SIGN_BOARD = 8104;
    public static final int DUCKLING = 8105;
    public static final int CRYSTAL = 8106;
    public static final int SIGN_POST = 8107;
    public static final int RUNE_RING = 8108;
    public static final int SCROLL_PAPER_DARK = 8109;
    public static final int OWL_BODY = 8110;
    public static final int OWL_HEAD = 8111;
    public static final int OWL_HEAD_BLINK = 8112;
    public static final int OWL_WING = 8113;
    public static final int ENVELOPE = 8114;
    public static final int OWL_PERCH = 8115;
    public static final int CHEST_BASE = 8116;
    public static final int CHEST_LID = 8117;
    // 8118 was the storm orb of Sky Brawl (removed 2026-11-28); the model stays in the pack.
    public static final int BENCH = 8119;
    public static final int SCROLL_POST = 8120;
    public static final int SCROLL_BAR = 8121;
    public static final int SCROLL_ROLLER_TOP = 8122;
    public static final int PLAQUE = 8123;
    public static final int PAPER_LANTERN = 8124;
    public static final int STONE_LANTERN = 8125;
    public static final int WIND_BELL = 8126;
    public static final int TELESCOPE = 8127;
    public static final int SHIP_HULL = 8128;
    public static final int SHIP_SAIL = 8129;
    public static final int SHIP_FIN = 8130;
    public static final int DRAGON_HEAD = 8131;
    public static final int DRAGON_BODY = 8132;
    public static final int DRAGON_LEGS = 8133;
    public static final int DRAGON_TAIL = 8134;
    public static final int CLOUD_PUFF = 8135;
    /** the pearl the dragon chases (round 6, 2026-11-29) */
    public static final int DRAGON_PEARL = 8136;
    /** the sky ship's right wing: the left one mirrored, so its feathers trail aft too */
    public static final int SHIP_FIN_R = 8137;

    private HubModels() {
    }

    /**
     * Item displays draw their item turned half way round (the renderer adds a 180 degree turn about y). Use this
     * as the right rotation of a display's transformation and the models stand exactly as they are drawn.
     */
    public static org.joml.Quaternionf flip() {
        return new org.joml.Quaternionf().rotateY((float) Math.PI);
    }

    /** Rotation that turns a model's front (+z, south) to the Minecraft yaw {@code yawDeg}. */
    public static org.joml.Quaternionf face(float yawDeg) {
        return new org.joml.Quaternionf().rotateY((float) Math.toRadians(-yawDeg));
    }

    public static ItemStack item(int code) {
        ItemStack stack = new ItemStack(BASE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(code);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
