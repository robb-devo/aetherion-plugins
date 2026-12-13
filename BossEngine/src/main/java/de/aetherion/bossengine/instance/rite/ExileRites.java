package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.BossEngine;
import de.aetherion.bossengine.body.BossBlocks;

import de.aetherion.core.api.Vfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What an Exile boss site shows between the vial and the boss (Core {@code exile/ExileDoors} calls it through
 * {@code BossSpawnAccess.prelude}): the same idea as the altar's {@link RitePrelude}, for the five sites of the
 * island. Every piece is the boss's own modelled matter ({@link BossBlocks}); the sounds are recorded sounds of the
 * game. A rite takes itself down when its ticks have run out, or when its handle is run.
 *
 * <ul>
 *   <li>{@code hollow_sun}: a crown of rays stands up out of the crater round Caedmon's sword, opens as the blade
 *   climbs and follows it into the sky; the crust of the crater floor lifts with it.</li>
 *   <li>{@code hanging_saint}: the key in the back of the music box turns, three threads of gold climb out of it
 *   through the roof.</li>
 *   <li>{@code helios}: the sixteen shards of Helios' mask circle the star ring and close round a heart that
 *   kindles.</li>
 *   <li>{@code world_eater}: the Maw grows its teeth, and the eye Nihil kept opens in the dark of it.</li>
 *   <li>{@code dungeon_aetherion}: five seals over the Great Doors, one for each stroke of the bell; at the fifth
 *   they burn, and the seam of the doors opens in fire.</li>
 * </ul>
 */
public final class ExileRites {

    private interface Step {
        void at(Rite rite, int t);
    }

    private static final List<Rite> LIVE = new ArrayList<>();
    private static final Color EMBER = Color.fromRGB(0xFF9A28);
    private static final Color GOLD = Color.fromRGB(0xFFCD5A);
    private static final Color STAR = Color.fromRGB(0xFFF078);
    private static final Color VOID = Color.fromRGB(0x8D4DFF);

    /** One running rite: its pieces, its clock. */
    private static final class Rite {
        final World world;
        final Location at;
        final int total;
        final List<Display> shown = new ArrayList<>();
        Step step;
        BukkitTask task;
        int t;

        Rite(Location at, int total) {
            this.world = at.getWorld();
            this.at = at;
            this.total = total;
        }

        Display piece(String set, String piece, Material material, int light) {
            Display d = BossBlocks.spawn(world, at, set, piece, material, x -> {
                x.setPersistent(false);
                x.setBillboard(Display.Billboard.FIXED);
                x.setViewRange(2.5f);
                x.setShadowRadius(0f);
                x.setShadowStrength(0f);
                x.setBrightness(new Display.Brightness(light, light));
                x.setInterpolationDelay(0);
                x.setInterpolationDuration(0);
                x.setTeleportDuration(0);
                x.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.001f), new Quaternionf()));
            });
            shown.add(d);
            return d;
        }

        /** A box of {@code size} whose middle is {@code centre} (blocks from the rite's spot), turned by {@code rot}. */
        void put(Display d, Vector3f centre, Vector3f size, Quaternionf rot, int glide) {
            if (d == null || !d.isValid()) {
                return;
            }
            Vector3f t = new Vector3f(centre).sub(new Quaternionf(rot).transform(new Vector3f(size).mul(0.5f)));
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(glide);
            d.setTransformation(new Transformation(t, new Quaternionf(rot), new Vector3f(size), new Quaternionf()));
        }

        void hide(Display d, int glide) {
            if (d == null || !d.isValid()) {
                return;
            }
            Transformation now = d.getTransformation();
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(glide);
            d.setTransformation(new Transformation(now.getTranslation(), now.getLeftRotation(), new Vector3f(0.001f), now.getRightRotation()));
        }

        Location spot(double x, double y, double z) {
            return at.clone().add(x, y, z);
        }

        void sound(Sound sound, float volume, float pitch) {
            world.playSound(at, sound, SoundCategory.HOSTILE, volume, pitch);
        }

        void stop() {
            if (task != null) {
                task.cancel();
                task = null;
            }
            for (Display d : shown) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
            shown.clear();
            LIVE.remove(this);
        }
    }

    private ExileRites() {
    }

    /** The rite of {@code id} on {@code at}, {@code ticks} long; null when this is no Exile site's boss. */
    public static Runnable start(BossEngine plugin, String id, Location at, int ticks) {
        if (plugin == null || id == null || at == null || at.getWorld() == null || BossBlocks.count() == 0) {
            return null;
        }
        Location spot = at.clone();
        spot.setYaw(0f);
        spot.setPitch(0f);
        Rite rite = new Rite(spot, Math.max(20, ticks));
        rite.step = switch (id.toLowerCase(Locale.ROOT)) {
            case "hollow_sun" -> crown(rite);
            case "hanging_saint" -> musicBox(rite);
            case "helios", "helios_herald", "helios_requiem" -> starRing(rite);
            case "world_eater", "world_eater_unbroken" -> maw(rite);
            case "dungeon_aetherion" -> greatDoors(rite);
            default -> null;
        };
        if (rite.step == null) {
            return null;
        }
        LIVE.add(rite);
        rite.task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            rite.t++;
            try {
                rite.step.at(rite, rite.t);
            } catch (RuntimeException broken) {
                rite.stop();
                return;
            }
            if (rite.t >= rite.total) {
                rite.stop();
            }
        }, 1L, 1L);
        return rite::stop;
    }

    /** Server stop: nothing of a rite stays. */
    public static void clearAll() {
        for (Rite rite : new ArrayList<>(LIVE)) {
            rite.stop();
        }
    }

    private static float ease(float x) {
        float c = Math.max(0f, Math.min(1f, x));
        return c * c * (3f - 2f * c);
    }

    /* ------------------------------------------------------------------ the crater: a crown for the sword */

    private static Step crown(Rite r) {
        int rays = 8;
        Display[] ray = new Display[rays];
        for (int i = 0; i < rays; i++) {
            ray[i] = r.piece("sun", "ray", Material.END_ROD, 15);
        }
        int lumps = 6;
        Display[] crust = new Display[lumps];
        for (int i = 0; i < lumps; i++) {
            crust[i] = r.piece("sun", "crust", Material.BLACKSTONE, 12);
        }
        Display star = r.piece("sun", "star", Material.SHROOMLIGHT, 15);
        // The sword trembles for 24 ticks and climbs for 46 (Core HollowSword): the crown keeps that time.
        return (rite, t) -> {
            if (t == 24) {
                de.aetherion.core.api.Vfx.own(rite.spot(0, 2, 0), "exile.sun.rite", 3.0f, 1.0f);
            }
            float stand = ease(t / 22f);
            float climb = ease((t - 24) / 44f);
            float away = ease((t - (rite.total - 8)) / 8f);
            for (int i = 0; i < rays; i++) {
                double a = i * Math.PI * 2 / rays + t * 0.012;
                float rad = 3.0f + climb * 2.2f;
                float len = 0.4f + stand * 2.6f + climb * 3.4f;
                float lean = 0.12f + climb * 0.55f;
                // the rod's length is its +y: stand it on the ring, lean it out
                Quaternionf rot = new Quaternionf().rotateY((float) -a).rotateZ(-lean);
                Vector3f foot = new Vector3f((float) Math.cos(a) * rad, -0.3f + away * 40f, (float) Math.sin(a) * rad);
                Vector3f mid = new Vector3f(foot).add(new Quaternionf(rot).transform(new Vector3f(0f, len * 0.5f, 0f)));
                rite.put(ray[i], mid, new Vector3f(0.9f, len * (1f - away * 0.6f), 0.9f), rot, 2);
            }
            for (int i = 0; i < lumps; i++) {
                double a = i * Math.PI * 2 / lumps + 0.4 - t * 0.02;
                float lift = climb * (2.5f + i * 0.9f) + away * 30f;
                float size = (0.5f + (i % 3) * 0.18f) * stand * (1f - away);
                Quaternionf rot = new Quaternionf().rotateXYZ(t * 0.03f * (i + 1), t * 0.021f * (i + 2), 0f);
                rite.put(crust[i], new Vector3f((float) Math.cos(a) * 2.0f, 0.2f + lift, (float) Math.sin(a) * 2.0f),
                        new Vector3f(Math.max(0.001f, size)), rot, 2);
            }
            // a star kindles on the pommel and rides the blade up (the blade climbs RISE = 46 with p^3)
            float p = Math.max(0f, (t - 24) / 46f);
            float y = 11.2f + 46f * p * p * p;
            float s = 0.3f + stand * 0.5f + climb * 1.4f;
            rite.put(star, new Vector3f(0f, y, 0f), new Vector3f(s), new Quaternionf().rotateY(t * 0.2f).rotateX(t * 0.07f), 2);
            if (t == 1) {
                rite.sound(Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.6f);
            } else if (t == 12 || t == 24) {
                rite.sound(Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, t == 12 ? 0.8f : 1.1f);
            } else if (t == 26) {
                rite.sound(Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.5f);
            } else if (t == rite.total - 8) {
                rite.sound(Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 0.6f);
            }
            if (t % 9 == 0) {
                Vfx.ring(rite.spot(0, 0.15, 0), EMBER, 3.0 + climb * 2.2, 10);
            }
        };
    }

    /* ------------------------------------------------------------------ the theatre: the key turns */

    private static Step musicBox(Rite r) {
        Display key = r.piece("sites", "key", Material.GOLD_BLOCK, 15);
        Display[] thread = new Display[3];
        for (int i = 0; i < thread.length; i++) {
            thread[i] = r.piece("saint", null, Material.GOLD_BLOCK, 15);
        }
        Display[] note = new Display[4];
        for (int i = 0; i < note.length; i++) {
            note[i] = r.piece("saint", null, Material.OCHRE_FROGLIGHT, 15);
        }
        return (rite, t) -> {
            if (t == 2) {
                de.aetherion.core.api.Vfx.own(rite.spot(0, 2, 0), "exile.saint.rite", 3.0f, 1.0f);
            }
            float in = ease(t / 10f);
            float out = ease((t - (rite.total - 6)) / 6f);
            // the key stands out of the back of the box and turns a quarter with every beat (a beat is 20 ticks)
            float turn = (float) (Math.floor(t / 20.0) * Math.PI / 2 + ease((t % 20) / 8f) * Math.PI / 2);
            rite.put(key, new Vector3f(0f, 1.9f, 0f), new Vector3f(0.9f * in * (1f - out), 1.24f * in * (1f - out), 0.25f),
                    new Quaternionf().rotateY(turn), 2);
            if (t % 20 == 1) {
                rite.sound(Sound.BLOCK_CHAIN_PLACE, 0.8f, 1.4f);
            }
            // the threads: three lines of gold out of the box, through the roof, a little longer every tick
            float reach = Math.min(76f, 3f + t * 0.95f) * (1f - out);
            for (int i = 0; i < thread.length; i++) {
                double a = i * (Math.PI * 2 / 3) + t * 0.05;
                Vector3f mid = new Vector3f((float) Math.cos(a) * 0.6f, 1.0f + reach * 0.5f, (float) Math.sin(a) * 0.6f);
                rite.put(thread[i], mid, new Vector3f(0.05f, Math.max(0.001f, reach), 0.05f), new Quaternionf(), 2);
            }
            // a note for every bar of the hymn the box plays: it leaves the box and climbs a thread
            for (int i = 0; i < note.length; i++) {
                int born = i * 20;
                float life = (t - born) / 34f;
                if (life <= 0f || life >= 1f) {
                    rite.hide(note[i], 2);
                    continue;
                }
                double a = i * (Math.PI * 2 / 3) + t * 0.05;
                float size = 0.22f * (float) Math.sin(life * Math.PI);
                rite.put(note[i], new Vector3f((float) Math.cos(a) * 0.6f, 1.2f + life * 9f, (float) Math.sin(a) * 0.6f),
                        new Vector3f(Math.max(0.001f, size)), new Quaternionf().rotateXYZ(t * 0.2f, t * 0.13f, 0f), 2);
            }
        };
    }

    /* ------------------------------------------------------------------ the observatory: the mask gathers */

    private static Step starRing(Rite r) {
        int shards = 16;
        Display[] mask = new Display[shards];
        for (int i = 0; i < shards; i++) {
            mask[i] = r.piece("helios", "r_mask" + i, Material.GOLD_BLOCK, 15);
        }
        Display heart = r.piece("helios", "r_heart0", Material.PEARLESCENT_FROGLIGHT, 15);
        return (rite, t) -> {
            float in = ease(t / 12f);
            float close = ease((t - 8) / (float) Math.max(10, rite.total - 14));
            float out = ease((t - (rite.total - 5)) / 5f);
            for (int i = 0; i < shards; i++) {
                double a = i * Math.PI * 2 / shards + t * (0.05 + close * 0.12);
                float rad = 4.2f - close * 2.8f;
                float bob = (float) Math.sin(t * 0.2 + i) * 0.25f * (1f - close);
                float size = 0.75f * in * (1f - out);
                Quaternionf rot = new Quaternionf().rotateY((float) (-a + Math.PI / 2));
                rite.put(mask[i], new Vector3f((float) Math.cos(a) * rad, bob, (float) Math.sin(a) * rad),
                        new Vector3f(Math.max(0.001f, size)), rot, 2);
            }
            float beat = 1f + 0.12f * (float) Math.sin(t * 0.9);
            float hs = (0.2f + close * 1.3f) * beat * (1f - out);
            rite.put(heart, new Vector3f(0f, 0f, 0f), new Vector3f(Math.max(0.001f, hs)),
                    new Quaternionf().rotateY(t * 0.15f).rotateX(t * 0.05f), 2);
            if (t == 1) {
                rite.sound(Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0f, 0.6f);
            } else if (t % 8 == 0 && t < rite.total - 6) {
                rite.sound(Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 0.7f + close * 0.9f);
            } else if (t == rite.total - 5) {
                rite.sound(Sound.BLOCK_BEACON_ACTIVATE, 0.9f, 1.5f);
                Vfx.burst(rite.spot(0, 0, 0), STAR, 2.2, 10);
            }
        };
    }

    /* ------------------------------------------------------------------ the Root-Ground: the Maw has teeth */

    private static Step maw(Rite r) {
        int teeth = 10;
        Display[] fang = new Display[teeth];
        for (int i = 0; i < teeth; i++) {
            fang[i] = r.piece("nihil", "fang", Material.POINTED_DRIPSTONE, 12);
        }
        Display eye = r.piece("nihil", "eye", Material.ENDER_EYE, 15);
        return (rite, t) -> {
            float grow = ease(t / 14f);
            float shut = ease((t - (rite.total - 10)) / 9f);
            for (int i = 0; i < teeth; i++) {
                double a = i * Math.PI * 2 / teeth;
                float rad = 1.9f - shut * 1.1f;
                float len = (0.5f + (i % 2) * 0.35f) * 1.9f * grow;
                // a tooth's length is its +y: root on the ring, point to the middle and a little up
                float tip = 1.15f + shut * 0.35f;
                Quaternionf rot = new Quaternionf().rotateY((float) (-a - Math.PI / 2)).rotateZ(tip);
                Vector3f root = new Vector3f((float) Math.cos(a) * rad, 0.1f, (float) Math.sin(a) * rad);
                Vector3f mid = new Vector3f(root).add(new Quaternionf(rot).transform(new Vector3f(0f, len * 0.5f, 0f)));
                rite.put(fang[i], mid, new Vector3f(0.42f * grow, Math.max(0.001f, len), 0.42f * grow), rot, 2);
            }
            float open = ease((t - 8) / 12f) * (1f - shut);
            float look = (float) Math.sin(t * 0.11) * 0.5f;
            rite.put(eye, new Vector3f(0f, 0.9f + open * 0.3f, 0f), new Vector3f(Math.max(0.001f, open * 1.5f)),
                    new Quaternionf().rotateY(look), 2);
            if (t == 1) {
                rite.sound(Sound.BLOCK_ROOTS_BREAK, 1.0f, 0.5f);
                rite.sound(Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.35f, 0.5f);
            } else if (t == 10) {
                rite.sound(Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.0f, 0.6f);
            } else if (t == rite.total - 9) {
                rite.sound(Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.7f);
                rite.sound(Sound.BLOCK_ROOTS_BREAK, 1.0f, 0.4f);
            }
            if (t % 10 == 0) {
                Vfx.ring(rite.spot(0, 0.1, 0), VOID, 1.9 - shut * 1.1, 10);
            }
        };
    }

    /* ------------------------------------------------------------------ the forecourt: five seals, five strokes */

    private static Step greatDoors(Rite r) {
        // The doors face the forecourt (+x): the seals hang in an arc across them, the seam runs down their middle.
        int seals = 5;
        Display[] seal = new Display[seals];
        boolean[] lit = new boolean[seals];
        for (int i = 0; i < seals; i++) {
            seal[i] = r.piece("sites", "seal", Material.BLACK_CONCRETE, 13);
        }
        Display seam = r.piece("aetherion", null, Material.SHROOMLIGHT, 15);
        Display seamCore = r.piece("aetherion", null, Material.WHITE_STAINED_GLASS, 15);
        // Core ExileDoors: the strokes fall at 10 + i * 22, the doors open 40 ticks after the fifth.
        return (rite, t) -> {
            float in = ease(t / 10f);
            int fifth = 10 + 4 * 22;
            float gather = ease((t - fifth - 6) / 14f);
            float out = ease((t - (rite.total - 8)) / 8f);
            for (int i = 0; i < seals; i++) {
                int stroke = 10 + i * 22;
                if (!lit[i] && t >= stroke) {
                    lit[i] = true;
                    BossBlocks.show(seal[i], "sites", "seal", Material.SHROOMLIGHT);
                    Vfx.burst(rite.spot(0.8, 5.2, (i - 2) * 1.5), EMBER, 1.0, 10);
                    de.aetherion.core.api.Vfx.own(rite.spot(0, 4, 0), "exile.aetherion.bell", 3.0f, 1.0f + i * 0.04f);
                }
                float pulse = lit[i] ? 1f + 0.5f * Math.max(0f, 1f - (t - stroke) / 8f) : 1f;
                float z = (i - 2) * 1.5f * (1f - gather);
                float y = 5.2f + (1f - Math.abs(i - 2) / 2f) * 1.2f * (1f - gather) - gather * 1.2f;
                float size = 1.1f * in * pulse * (1f - out);
                // the plate looks out of the doors (+x), stood on its point
                Quaternionf rot = new Quaternionf().rotateY((float) Math.PI / 2).rotateZ((float) Math.PI / 4 + (lit[i] ? t * 0.02f : 0f));
                rite.put(seal[i], new Vector3f(0.8f, y, z), new Vector3f(Math.max(0.001f, size), Math.max(0.001f, size), 0.3f), rot, 2);
            }
            float crack = ease((t - fifth) / 30f) * (1f - out);
            rite.put(seam, new Vector3f(0.55f, 4f, 0f), new Vector3f(0.12f, Math.max(0.001f, 8f * crack), Math.max(0.001f, 0.1f + crack * 0.5f)), new Quaternionf(), 2);
            rite.put(seamCore, new Vector3f(0.6f, 4f, 0f), new Vector3f(0.1f, Math.max(0.001f, 8f * crack), Math.max(0.001f, 0.04f + crack * 0.16f)), new Quaternionf(), 2);
            if (t == fifth + 6) {
                rite.sound(Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.5f);
                rite.sound(Sound.BLOCK_FIRE_AMBIENT, 1.0f, 0.6f);
            } else if (t == fifth + 20) {
                Vfx.burst(rite.spot(0.9, 4.0, 0), EMBER, 2.4, 12);
            }
        };
    }
}
