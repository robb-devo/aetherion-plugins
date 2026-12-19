package de.aetherion.dungeons.hub;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The board behind the Scribe's records: a marquee in the manner of Lucky Vince's over his casino door (Robb
 * 2026-12-19: "das is dunkle schrift, mit dunklen blöcken als hintergrund [...] als hintergrund, etwas, wie grob bei
 * lucky vince ? sein casino hat ja auch nen geiles schild. was wenn wir sowas machen, für hinter the scribe, und dann
 * darüber unsere anzeige legen"). A black board on the wall, deep red velvet inside a gold frame, a row of lit bulbs
 * along its head and foot; the records are laid over it in their own light.
 *
 * <p>Block displays only (no model of the pack): they stand where the wall's mark stands and face the way it looks,
 * not saved, spawned at every start like the hub's other displays.
 */
final class RecordsBoard {

    /** Frame, bulbs and velvet in front of the wall's face (blocks): the text floats just over the velvet. */
    static final float BACK = 0.04f;
    static final float VELVET = 0.07f;
    static final float FRAME = 0.13f;
    static final float TEXT = 0.10f;
    /** The gold frame's width, and the black rim left round it. */
    static final float RIM = 0.08f;
    static final float GOLD = 0.12f;
    static final float BULB = 0.11f;
    /** About one bulb per this many blocks along the head and the foot. */
    static final float BULB_STEP = 0.5f;

    private final List<BlockDisplay> parts = new ArrayList<>();

    /**
     * Raises the board: {@code at} is the middle of its face on the wall, looking out of it; {@code width} and
     * {@code height} its outer size in blocks.
     */
    void raise(Location at, float width, float height) {
        remove();
        float w = width / 2f;
        float h = height / 2f;
        // the black board
        box(at, -w, -h, 0.005f, w, h, BACK, Material.POLISHED_BLACKSTONE, 6);
        // the velvet inside the frame
        float in = RIM + GOLD;
        box(at, -w + in, -h + in, BACK, w - in, h - in, VELVET, Material.RED_WOOL, 9);
        // the gold frame: head, foot and the two sides between them
        float o = RIM;
        box(at, -w + o, h - o - GOLD, BACK, w - o, h - o, FRAME, Material.GOLD_BLOCK, 12);
        box(at, -w + o, -h + o, BACK, w - o, -h + o + GOLD, FRAME, Material.GOLD_BLOCK, 12);
        box(at, -w + o, -h + o + GOLD, BACK, -w + o + GOLD, h - o - GOLD, FRAME, Material.GOLD_BLOCK, 12);
        box(at, w - o - GOLD, -h + o + GOLD, BACK, w - o, h - o - GOLD, FRAME, Material.GOLD_BLOCK, 12);
        // the bulbs on the frame's head and foot
        int count = Math.max(2, Math.round((width - 2f * o) / BULB_STEP));
        float span = width - 2f * o - 2f * GOLD;
        for (int i = 0; i < count; i++) {
            float x = -w + o + GOLD + span * (i + 0.5f) / count;
            for (float y : new float[] {h - o - GOLD / 2f, -h + o + GOLD / 2f}) {
                box(at, x - BULB / 2f, y - BULB / 2f, FRAME, x + BULB / 2f, y + BULB / 2f, FRAME + 0.06f,
                        Material.GLOWSTONE, 15);
            }
        }
    }

    void remove() {
        parts.forEach(BlockDisplay::remove);
        parts.clear();
    }

    /** One box of the board in its own frame (x along the wall, y up, z out of it) and in its own light. */
    private void box(Location at, float x0, float y0, float z0, float x1, float y1, float z1, Material material,
                     int light) {
        BlockData data = material.createBlockData();
        parts.add(at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.setBlock(data);
            d.setBrightness(new Display.Brightness(light, 0));
            d.setViewRange(0.9f);
            d.setTransformation(new Transformation(new Vector3f(x0, y0, z0), new Quaternionf(),
                    new Vector3f(x1 - x0, y1 - y0, z1 - z0), new Quaternionf()));
        }));
    }
}
