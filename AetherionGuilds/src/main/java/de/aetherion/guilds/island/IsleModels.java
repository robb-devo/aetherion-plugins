package de.aetherion.guilds.island;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.joml.Quaternionf;

/**
 * Island prop and airship models in the served pack (AetherionItems/tools/gen_isle_props.py):
 * minecraft:armadillo_scute + CustomModelData. A model is drawn in model space (16 px = 1 block) round its
 * centre (8, 8, 8); an item display shows it there, so offsets between parts are (point - 8) / 16 blocks.
 */
public final class IsleModels {

    public static final Material BASE = Material.ARMADILLO_SCUTE;

    public static final int LAMP_POST = 8301;
    public static final int STONE_LANTERN = 8302;
    public static final int PAPER_LANTERN = 8303;
    public static final int BENCH = 8304;
    public static final int TELESCOPE = 8305;
    public static final int BELL_POST = 8306;
    public static final int BELL = 8307;
    public static final int ANCHOR = 8308;
    public static final int CRATES = 8309;
    public static final int NET_BARREL = 8310;
    public static final int BOLLARD = 8311;
    public static final int PLANTER = 8312;
    public static final int WHEEL_STAND = 8313;
    public static final int WHEEL = 8314;
    public static final int FLAG_POLE = 8315;
    public static final int FLAG = 8316;
    public static final int BUOY = 8317;
    public static final int GOLDEN_ANCHOR = 8318;
    public static final int GLOBE_STAND = 8319;
    public static final int GLOBE = 8320;
    public static final int MODEL_STAND = 8321;

    public static final int ENVELOPE_WHITE = 8330;
    public static final int GONDOLA = 8340;
    public static final int PROPELLER = 8341;

    private IsleModels() {
    }

    /** The envelope's code for an airship paint id (white when unknown). */
    public static int envelope(String paint) {
        return switch (paint == null ? "white" : paint) {
            case "crimson" -> 8331;
            case "azure" -> 8332;
            case "emerald" -> 8333;
            case "gold" -> 8334;
            case "night" -> 8335;
            case "gilded" -> 8336;
            default -> ENVELOPE_WHITE;
        };
    }

    /**
     * Item displays draw their item turned half way round (the renderer adds a 180 degree turn about y). Used as
     * the right rotation of a display's transformation, the model stands exactly as it is drawn.
     */
    public static Quaternionf flip() {
        return new Quaternionf().rotateY((float) Math.PI);
    }

    /** Turns a model's front (+z, south) to the Minecraft yaw {@code yawDeg}. */
    public static Quaternionf face(float yawDeg) {
        return new Quaternionf().rotateY((float) Math.toRadians(-yawDeg));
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
