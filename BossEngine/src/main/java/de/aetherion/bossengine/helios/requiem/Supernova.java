package de.aetherion.bossengine.helios.requiem;

import org.bukkit.entity.Display;
import de.aetherion.core.api.HudStage;

import de.aetherion.bossengine.helios.core.HMath;
import de.aetherion.bossengine.helios.core.HeliosStage;
import de.aetherion.bossengine.helios.core.Score;
import de.aetherion.bossengine.helios.core.Shapes;
import de.aetherion.bossengine.helios.core.SkyControl;
import de.aetherion.bossengine.helios.encounter.HeliosEncounter;
import de.aetherion.bossengine.helios.world.Arena;
import de.aetherion.bossengine.helios.world.ArenaLayout;
import de.aetherion.bossengine.util.TextUtil;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.WeatherType;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * HELIOS DIES. The death of a star, staged in seven beats (ticks from the killing blow):
 *
 * <pre>
 *     0  LAST BREATH   every light in the arena goes out; the stars fade; the heart stutters, slower
 *    70  COLLAPSE      rings, mask, disk and rubble spiral into the heart; light streams in from the rim
 *   150  THE POINT     one white point. Absolute silence. One heartbeat.
 *   190  SWELL         four nested shells turning against each other, sixteen corona rays, the floor
 *                      turning to light ring by ring outward, the rumble climbing. The star is UNSTABLE:
 *                      it convulses on an accelerating stutter (shells lurch, rays flare, a metal crash,
 *                      the sky flickers), the point trembles harder and harder
 *   250  DETONATION    night becomes noon in one frame; flat shock rings on three levels and two upright
 *                      ones, a sphere of light plates, ejecta; everyone is lifted and floats. Then it keeps
 *                      going: a second wall of crashing metal and glass, a roar from beyond (wither, dragon,
 *                      thunder), the sky itself cracks into planes of light, aftershocks roll away
 *   265  NEBULA        coloured veils drift outward; a pulsar sweeps its two beams; dawn
 *   290  THE VAULT     the pulsar's point swells and bursts: the Star Vault is born out of the dead star,
 *                      sinks over the pit and builds its dais and four staircases, beat by beat
 *   300  GIVING BACK   the broken arena rebuilds from light, the floor's glow draws back inward
 * </pre>
 *
 * Pieces pushed every second tick use one tick of interpolation overlap ({@link HeliosStage#SMOOTH_2}):
 * continuous, and a late packet never freezes them. Displays are created ahead of the detonation over several ticks to respect the spawn budget.
 */
final class Supernova {

    static final int END = 520;
    private static final Color WHITE = Color.fromRGB(255, 250, 235);
    private static final Color GOLD = Color.fromRGB(255, 205, 90);
    private static final Material[] SHELLS = {
            Material.WHITE_CONCRETE, Material.YELLOW_STAINED_GLASS, Material.ORANGE_STAINED_GLASS, Material.RED_STAINED_GLASS
    };
    private static final float[] SHELL_R = {2.2f, 4.2f, 6.4f, 8.8f};
    private static final Material[] NEBULA = {
            Material.MAGENTA_STAINED_GLASS, Material.ORANGE_STAINED_GLASS, Material.LIGHT_BLUE_STAINED_GLASS,
            Material.PURPLE_STAINED_GLASS, Material.PINK_STAINED_GLASS
    };

    private final HeliosScript h;
    private final HeliosEncounter enc;
    private final HeliosStage stage;
    private final HeliosStage.Group g;
    private final Vector3f heart = new Vector3f(0f, 10f, 0f);

    private final List<Display> inflow = new ArrayList<>();
    private Display point;
    private final Display[][] shells = new Display[4][3];
    private final List<Display> rays = new ArrayList<>();
    private final List<Shapes.Ring> waves = new ArrayList<>();
    private final List<Quaternionf> waveOrient = new ArrayList<>();
    private final List<Float> waveY = new ArrayList<>();
    private final List<Display> sphere = new ArrayList<>();
    private final List<Vector3f> sphereDir = new ArrayList<>();
    private final List<Display> ejecta = new ArrayList<>();
    private final List<Vector3f> ejectaDir = new ArrayList<>();
    private final List<Display> nebula = new ArrayList<>();
    private final List<Vector3f> nebulaAt = new ArrayList<>();
    private final Display[] pulsar = new Display[3];

    private final List<ArenaLayout.Cell> lights = new ArrayList<>();
    private List<ArenaLayout.Cell> glow;
    private int glowCursor;
    private int glowBack;
    private List<ArenaLayout.Cell> rebuild;
    private int rebuildCursor;
    private float shellScale;
    private float raySpin;
    /** Instability: how hard the star is convulsing right now (decays every tick). */
    private float jolt;
    private int stutters;
    private int skyBackAt = -1;
    private static final int[] STUTTER = {204, 216, 226, 234, 240, 245, 248};
    private final List<Display> fractures = new ArrayList<>();
    private boolean afterglowGone;
    private final List<Quaternionf> fractureRot = new ArrayList<>();

    Supernova(HeliosScript h) {
        this.h = h;
        this.enc = h.encounter();
        this.stage = enc.stage();
        this.g = stage.group();
    }

    /** @return true when the whole death has played out */
    boolean tick(int t) {
        Score score = enc.score();
        if (t == 0) {
            lastBreath();
        }
        if (t < 70) {
            if (t % Math.max(8, 20 - t / 6) == 0) {
                score.play(Sound.ENTITY_WARDEN_HEARTBEAT, 1.3f, 0.9f - t / 140f, true);
            }
            h.rig().center.lerp(heart, 0.05f);
            if (t == 40) {
                score.silence(30);
            }
        }
        if (t == 70) {
            spawnInflow();
            score.unmute();
            score.sweep(null, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.4f, 2f, 0.5f, 78, 4);
            score.sweep(null, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.4f, 1.1f, 1.4f, 0.5f, 78, 8);
        }
        if (t >= 70 && t < 150) {
            collapse(HMath.window(t, 70, 148), t);
        }
        if (t == 150) {
            thePoint();
        }
        if (t == 172) {
            score.play(Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 0.5f, true);
            stage.push(point, HeliosStage.cube(heart, 0.7f, new Quaternionf()), 2);
        }
        if (t == 174) {
            stage.push(point, HeliosStage.cube(heart, 0.3f, new Quaternionf()), 4);
        }
        // Spread the detonation's displays over several ticks (spawn budget).
        if (t == 185) {
            spawnShells();
        }
        if (t == 188) {
            spawnRays();
        }
        if (t == 192) {
            spawnWaves();
        }
        if (t == 196) {
            spawnSphere();
        }
        if (t == 200) {
            spawnNebula();
        }
        if (t >= 190 && t < 250) {
            swell(HMath.window(t, 190, 250), t);
        }
        if (t == 250) {
            detonate();
        }
        if (t >= 250 && t < 300) {
            aftershocks(t);
        }
        if (t >= 282 && t <= 290) {
            vaultBirth(t);
        }
        if (t > 250 && t < 330) {
            expand(t - 250);
        }
        if (t >= 265 && t < END) {
            afterglow(t);
        }
        if (t == 300) {
            beginRebuild();
        }
        if (t > 300) {
            tickRebuild();
        }
        if (t == 420) {
            enc.sky().to(1000f, 30f);
            score.chord(Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, Score.semi(0), Score.semi(4), Score.semi(7), Score.semi(12));
            score.play(Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1f);
        }
        return t >= END && rebuild != null && rebuildCursor >= rebuild.size() && glowBack >= (glow == null ? 0 : glow.size());
    }

    /* ================================================================== 0: last breath */

    private void lastBreath() {
    h.blows().gather(stage.at(h.rig().center), 8.0, 60);
    h.blows().sign(stage.at(h.rig().center), 3.0, 40);
        enc.sky().to(SkyControl.NIGHT, 120f);
        enc.sky().weather(WeatherType.DOWNFALL);
        enc.sky().darken(true);
        enc.sky().fog(true);
        h.rig().spin(0.15f);
        h.rig().crack(1f);
        // Every light in the arena dies.
        Arena arena = enc.arena();
        for (ArenaLayout.Cell c : ArenaLayout.cells()) {
            if (c.layer() < 0 && c.data().getMaterial() == Material.LIGHT) {
                arena.swap(c.dx(), c.dy(), c.dz(), Material.AIR);
                lights.add(c);
            }
        }
        enc.score().play(Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 0.5f, true);
        enc.score().play(Sound.BLOCK_GLASS_BREAK, 1f, 0.5f, true);
    }

    /* ================================================================== 70: collapse */

    private void spawnInflow() {
        int n = stage.budget().scaled(10, 6);
        for (int i = 0; i < n; i++) {
            Display d = g.block(Material.WHITE_CONCRETE.createBlockData(), WHITE, 15, true);
            stage.push(d, HeliosStage.gone(heart), 0);
            inflow.add(d);
        }
    }

    private void collapse(float f, int t) {
        float e = HMath.inCubic(f);
        h.rig().collapse(e);
        h.collapseWorld(e);
        // Light streams in from the rim: rays that shorten toward the heart.
        if (t % 2 == 0) {
            for (int i = 0; i < inflow.size(); i++) {
                float a = i * HMath.TAU / inflow.size() + f * 1.5f;
                float y = (HMath.hash(i, 5) - 0.5f) * 20f;
                float outer = 45f * (1f - e) + 2f;
                Vector3f from = new Vector3f(heart).add(HMath.ring(outer, a, y * (1f - e)));
                Vector3f to = new Vector3f(from).lerp(heart, 0.35f + 0.6f * e);
                stage.push(inflow.get(i), HeliosStage.beam(from, to, 0.08f + 0.1f * e), HeliosStage.SMOOTH_2);
            }
        }
    }

    /* ================================================================== 150: the point */

    private void thePoint() {
    h.blows().turning(stage.at(heart), 4.0, WHITE);
        enc.score().silence(40);
        h.rig().visible(false);
        h.releaseWorld();
        for (Display d : inflow) {
            stage.push(d, HeliosStage.gone(heart), 2);
        }
        point = g.block(Material.WHITE_CONCRETE.createBlockData(), WHITE, 15, true);
        stage.push(point, HeliosStage.cube(heart, 0.3f, new Quaternionf()), 0);
    }

    /* ================================================================== 190: swell */

    private void spawnShells() {
        for (int s = 0; s < shells.length; s++) {
            for (int i = 0; i < 3; i++) {
                Display d = g.block(SHELLS[s].createBlockData(), s == 0 ? WHITE : null, 15, true);
                stage.push(d, HeliosStage.gone(heart), 0);
                shells[s][i] = d;
            }
        }
    }

    private void spawnRays() {
        int n = stage.budget().scaled(8, 5);
        for (int i = 0; i < n; i++) {
            Display d = g.block((i % 2 == 0 ? Material.WHITE_CONCRETE : Material.YELLOW_STAINED_GLASS).createBlockData(),
                    i % 2 == 0 ? GOLD : null, 15, true);
            stage.push(d, HeliosStage.gone(heart), 0);
            rays.add(d);
        }
    }

    private void swell(float f, int t) {
        float e = HMath.inExpo(f);
        boolean stutter = stutters < STUTTER.length && t == STUTTER[stutters];
        if (stutter) {
            convulse(stutters++, t);
        }
        jolt *= 0.62f;
        shellScale = 0.15f + e + jolt;
        raySpin += 0.01f + 0.05f * f;
        if (t % 2 == 0 || stutter) {
            int interp = stutter ? 1 : HeliosStage.SMOOTH_2;
            poseShells(interp, t);
            poseRays(interp, (2f + 14f * e) * (1f + jolt), (0.12f + 0.25f * e) * (1f + 2f * jolt));
            // The point trembles harder and harder: it cannot hold itself together.
            float tremble = HMath.window(t, 226, 250) * 0.45f;
            Vector3f at = new Vector3f(heart).add((HMath.hash(t, 3) - 0.5f) * tremble, (HMath.hash(t, 5) - 0.5f) * tremble,
                    (HMath.hash(t, 7) - 0.5f) * tremble);
            stage.push(point, HeliosStage.cube(at, 0.3f + 1.2f * e + jolt, new Quaternionf().rotateY(t * 0.2f)), interp);
        }
        if (t == skyBackAt) {
            enc.sky().now(SkyControl.NIGHT);
        }
        glowFloor(f);
        enc.camera().vignetteAll(0.15f + 0.6f * f);
        if (t == 190) {
            enc.score().unmute();
            enc.score().play(Sound.BLOCK_END_PORTAL_SPAWN, 1.5f, 0.5f, true);
            enc.score().sweep(null, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.8f, 1.4f, 0.5f, 2f, 60, 5);
            enc.score().sweep(null, Sound.BLOCK_BEACON_AMBIENT, 0.6f, 1.4f, 0.5f, 2f, 60, 4);
        }
        // A rising chord every eight ticks: the star's last phrase.
        if ((t - 190) % 8 == 0) {
            int step = (t - 190) / 8;
            enc.score().chord(Sound.BLOCK_NOTE_BLOCK_BELL, 0.6f, Score.semi(-12 + step), Score.semi(-5 + step), Score.semi(step));
        }
    }

    private void poseShells(int interp, int t) {
        for (int s = 0; s < shells.length; s++) {
            float r = SHELL_R[s] * shellScale;
            for (int i = 0; i < 3; i++) {
                float dir = (s % 2 == 0) ? 1f : -1f;
                Quaternionf rot = new Quaternionf().rotateXYZ(dir * t * 0.05f * (i + 1), dir * t * 0.07f, t * 0.03f * i);
                stage.push(shells[s][i], HeliosStage.cube(heart, r * 1.6f, rot), interp);
            }
        }
    }

    private void poseRays(int interp, float len, float width) {
        for (int i = 0; i < rays.size(); i++) {
            Vector3f dir = new Vector3f((float) Math.cos(i * 2.4f + raySpin), (float) Math.sin(i * 1.3f) * 0.55f,
                    (float) Math.sin(i * 2.4f + raySpin)).normalize();
            Vector3f from = new Vector3f(dir).mul(SHELL_R[3] * shellScale * 0.6f).add(heart);
            Vector3f to = new Vector3f(dir).mul(len * (0.8f + HMath.hash(i, 3) * 0.5f)).add(from);
            stage.push(rays.get(i), HeliosStage.beam(from, to, width), interp);
        }
    }

    /** The floor turns to light ring by ring outward (real blocks, restored afterwards). */
    private void glowFloor(float f) {
        if (glow == null) {
            glow = new ArrayList<>(ArenaLayout.surface());
            glow.sort(Comparator.comparingDouble(ArenaLayout.Cell::radius));
        }
        float reach = (float) enc.config().d("helios.supernova.floor-glow-radius", 30.0) * HMath.outCubic(f);
        Arena arena = enc.arena();
        while (glowCursor < glow.size() && glow.get(glowCursor).radius() <= reach) {
            ArenaLayout.Cell c = glow.get(glowCursor++);
            Material m = c.ring() == 0 ? Material.PEARLESCENT_FROGLIGHT : c.ring() == 1 ? Material.OCHRE_FROGLIGHT : Material.SHROOMLIGHT;
            arena.swap(c.dx(), c.dy(), c.dz(), m);
        }
    }

    /**
     * One convulsion of the unstable star: the shells lurch outward and snap back, the rays flare, a crash
     * of metal and glass, the camera jolts; each one harder than the last. The last three strobe the sky.
     */
    private void convulse(int k, int t) {
        float power = 0.35f + 0.1f * k;
        h.blows().ending(stage.at(heart), 2.6, Math.min(k, 6));
        jolt = power;
        Score score = enc.score();
        score.play(Sound.BLOCK_ANVIL_LAND, 0.7f + 0.12f * k, 0.5f + 0.03f * k, true);
        score.play(Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 0.8f + 0.1f * k, 0.5f, true);
        score.play(Sound.BLOCK_CHAIN_BREAK, 0.8f, 0.5f + 0.05f * k, true);
        score.play(Sound.BLOCK_GLASS_BREAK, 0.6f + 0.1f * k, 0.5f + 0.1f * (k % 3), true);
        if (k >= 3) {
            score.play(Sound.ENTITY_WARDEN_SONIC_BOOM, 0.4f + 0.1f * k, 0.5f + 0.05f * k, true);
            score.play(Sound.BLOCK_BELL_RESONATE, 0.8f, 0.5f + 0.1f * (k - 3), true);
        }
        if (k >= STUTTER.length - 2) {
            enc.camera().shakeAll(4, 4);
        }
        // (the sky strobe and the flashes are gone: Robb 2026-12-11, far too many effects at the death)
    }

    /** Huge thin planes through the heart, hidden until the detonation: the sky cracking. */
    private void spawnFractures() {
        int n = stage.budget().scaled(7, 4);
        for (int i = 0; i < n; i++) {
            Display d = g.block((i % 2 == 0 ? Material.WHITE_STAINED_GLASS : Material.WHITE_CONCRETE).createBlockData(),
                    i % 2 == 0 ? null : WHITE, 15, true);
            stage.push(d, HeliosStage.gone(heart), 0);
            fractures.add(d);
            fractureRot.add(new Quaternionf().rotateXYZ(HMath.hash(i, 3) * HMath.PI, HMath.hash(i, 5) * HMath.PI, HMath.hash(i, 7) * HMath.PI));
        }
    }

    private void fracture(int i, float size, int hold) {
        if (i >= fractures.size()) {
            return;
        }
        Display d = fractures.get(i);
        stage.push(d, HeliosStage.box(heart, new Vector3f(size, i % 2 == 0 ? 0.06f : 0.03f, size), fractureRot.get(i)), 0);
        org.bukkit.Bukkit.getScheduler().runTaskLater(enc.module().plugin(), () -> {
            if (d.isValid()) {
                stage.push(d, HeliosStage.box(heart, new Vector3f(size * 1.3f, 0.001f, size * 1.3f), fractureRot.get(i)), 3);
            }
        }, hold);
    }

    /**
     * The explosion doesn't stop at one: a second wall of crashing metal and glass, a roar from beyond, the
     * sky splitting into planes of light, then aftershocks rolling away. Over-dimensional, on purpose.
     */
    private void aftershocks(int t) {
        Score score = enc.score();
        if (t == 250) {
            fracture(0, 90f, 3);
            fracture(1, 70f, 2);
        }
        if (t == 253) {
            // The crash: everything metal and glass in the universe breaking at once.
            score.play(Sound.BLOCK_ANVIL_DESTROY, 1.6f, 0.5f, true);
            score.play(Sound.ITEM_SHIELD_BREAK, 1.2f, 0.5f, true);
            score.play(Sound.BLOCK_GLASS_BREAK, 1.4f, 0.5f, true);
            score.play(Sound.BLOCK_GLASS_BREAK, 1.2f, 0.75f, true);
            score.play(Sound.BLOCK_GLASS_BREAK, 1f, 1.1f, true);
            score.play(Sound.BLOCK_CHAIN_BREAK, 1.2f, 0.5f, true);
            score.play(Sound.ENTITY_IRON_GOLEM_DEATH, 1f, 0.5f, true);
            score.play(Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1f, 0.5f, true);
            score.play(Sound.ENTITY_GENERIC_EXPLODE, 1.6f, 0.75f, true);
            enc.camera().shakeAll(6, 4);
            fracture(2, 110f, 3);
            fracture(3, 80f, 2);
        }
        if (t == 258) {
            // A roar from somewhere that is not here.
            score.play(Sound.ENTITY_WITHER_SPAWN, 1.3f, 0.5f, true);
            score.play(Sound.ENTITY_ENDER_DRAGON_GROWL, 1.6f, 0.5f, true);
            score.play(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.6f, 0.6f, true);
            score.play(Sound.ENTITY_WARDEN_SONIC_BOOM, 1.4f, 0.6f, true);
            fracture(4, 130f, 4);
            fracture(5, 60f, 2);
            fracture(6, 100f, 3);
        }
        if (t == 264 || t == 274 || t == 288) {
            // Aftershocks, rolling away.
            int k = t == 264 ? 0 : t == 274 ? 1 : 2;
            score.play(Sound.ENTITY_GENERIC_EXPLODE, 1.2f - 0.3f * k, 0.5f, true);
            score.play(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1f - 0.25f * k, 0.5f + 0.1f * k, true);
            score.play(Sound.BLOCK_DEEPSLATE_BRICKS_BREAK, 1f, 0.5f, true);
        }
    }

    /** The pulsar's point swells, and the vault is born out of the dead star. */
    private void vaultBirth(int t) {
        if (t < 290) {
            float f = HMath.window(t, 282, 290);
            stage.push(pulsar[0], HeliosStage.cube(heart, 0.5f + 1.3f * HMath.inCubic(f), new Quaternionf().rotateY(t * 0.3f)), 1);
            if (t == 282) {
                enc.score().sweep(null, Sound.BLOCK_BEACON_AMBIENT, 0.8f, 1.2f, 1f, 2f, 8, 2);
            }
            return;
        }
        enc.birthVault(new Vector3f(heart));
    }

    /* ================================================================== 250: detonation */

    private void spawnWaves() {
        // three flat shock rings (the three upright ones are gone: fewer blocks in the air at the death)
        float[][] orient = {{0f, 0f}, {0f, 0f}, {0f, 0f}};
        float[] ys = {-9.7f, -6f, 0f};
        int segs = stage.budget().scaled(16, 10);
        for (int i = 0; i < orient.length; i++) {
            Shapes.Ring r = new Shapes.Ring(stage, g, segs, i < 3 ? Material.WHITE_CONCRETE : Material.ORANGE_STAINED_GLASS,
                    i < 3 ? WHITE : null, 15, true);
            r.hide(heart, 0);
            waves.add(r);
            waveOrient.add(new Quaternionf().rotateY(orient[i][1]).rotateX(orient[i][0]));
            waveY.add(ys[i]);
        }
    }

    private void spawnSphere() {
        int n = stage.budget().scaled(10, 6);
        Vector3f[] dirs = HMath.sphere(n);
        for (int i = 0; i < n; i++) {
            Display d = g.block(Material.WHITE_STAINED_GLASS.createBlockData(), null, 15, true);
            stage.push(d, HeliosStage.gone(heart), 0);
            sphere.add(d);
            sphereDir.add(dirs[i]);
        }
        int m = stage.budget().scaled(10, 6);
        Material[] mats = {Material.SHROOMLIGHT, Material.MAGMA_BLOCK, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT, Material.GILDED_BLACKSTONE};
        Vector3f[] edirs = HMath.sphere(m);
        for (int i = 0; i < m; i++) {
            Display d = g.block(mats[i % mats.length].createBlockData(), null, 15, true);
            stage.push(d, HeliosStage.gone(heart), 0);
            ejecta.add(d);
            ejectaDir.add(edirs[i]);
        }
    }

    private void spawnNebula() {
        int n = stage.budget().scaled(5, 3);
        for (int i = 0; i < n; i++) {
            Display d = g.block(NEBULA[i % NEBULA.length].createBlockData(), null, 15, true);
            stage.push(d, HeliosStage.gone(heart), 0);
            nebula.add(d);
            // high and far out: the veils never hang between the players and the vault's stairs
            nebulaAt.add(new Vector3f(heart).add(HMath.ring(16f + HMath.hash(i, 7) * 8f, i * 2.1f, 6f + HMath.hash(i, 9) * 6f)));
        }
        for (int i = 0; i < pulsar.length; i++) {
            pulsar[i] = g.block((i == 0 ? Material.WHITE_CONCRETE : Material.WHITE_STAINED_GLASS).createBlockData(), i == 0 ? WHITE : null, 15, true);
            stage.push(pulsar[i], HeliosStage.gone(heart), 0);
        }
    }

    private void detonate() {
    h.blows().blast(stage.at(heart), 9.0);
    h.blows().pulse(stage.at(heart.x, 0f, heart.z), 1.0, 40.0, 30);
    h.blows().pulse(stage.at(heart.x, 0f, heart.z), 1.0, 28.0, 20, WHITE);
        Score score = enc.score();
        score.unmute();
        // Night becomes noon in one frame.
        enc.sky().weather(null);
        enc.sky().darken(false);
        enc.sky().fog(false);
        enc.sky().now(SkyControl.NOON);
        enc.camera().flash(6, 20);
        enc.camera().vignetteAll(0f);
        enc.camera().shakeAll(10, 4);
        score.play(Sound.ENTITY_ENDER_DRAGON_DEATH, 1.2f, 0.5f, true);
        score.play(Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.5f, true);
        score.play(Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.65f, true);
        score.play(Sound.ENTITY_WARDEN_SONIC_BOOM, 1.8f, 0.5f, true);
        score.play(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.6f, 0.5f, true);
        score.play(Sound.ITEM_TOTEM_USE, 1f, 0.6f, true);
        score.play(Sound.BLOCK_END_PORTAL_SPAWN, 1.2f, 0.7f, true);
        stage.push(point, HeliosStage.gone(heart), 2);
        for (Player p : enc.audience()) {
            HudStage.title(p, net.kyori.adventure.title.Title.title(de.aetherion.bossengine.util.BossBarsDe.component(p, "&f&lSUPERNOVA"),
                    de.aetherion.bossengine.util.BossBarsDe.component(p, "&7The star is gone. The light is not."),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(0),
                            java.time.Duration.ofMillis(2200), java.time.Duration.ofMillis(1800))));
            p.setVelocity(p.getVelocity().add(new Vector(0, 0.55, 0)));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 120, 0, false, false, false));
        }
    }

    private void expand(int t) {
        float f = HMath.outExpo(HMath.window(t, 0, 70));
        if (t % 2 != 0) {
            return;
        }
        // The swollen shells burst outward and thin to nothing.
        shellScale = 1.15f + 1.2f * f;
        for (int s = 0; s < shells.length; s++) {
            for (int i = 0; i < 3; i++) {
                if (t > 16) {
                    stage.push(shells[s][i], HeliosStage.gone(heart), HeliosStage.SMOOTH_2);
                } else {
                    Quaternionf rot = new Quaternionf().rotateXYZ(t * 0.2f * (i + 1), t * 0.15f, 0f);
                    stage.push(shells[s][i], HeliosStage.cube(heart, SHELL_R[s] * shellScale * 1.6f * (1f - t / 17f), rot), HeliosStage.SMOOTH_2);
                }
            }
        }
        poseRays(HeliosStage.SMOOTH_2, 20f + 70f * f, Math.max(0.03f, 0.4f * (1f - f)));
        for (int i = 0; i < waves.size(); i++) {
            float r = 2f + 72f * f * (1f - i * 0.06f);
            float thick = 1.1f * (1f - f) + 0.06f;
            Vector3f at = new Vector3f(heart).add(0f, waveY.get(i), 0f);
            waves.get(i).pose(at, waveOrient.get(i), r, thick, thick, t * 0.03f, 0f, 0f, HeliosStage.SMOOTH_2);
        }
        for (int i = 0; i < sphere.size(); i++) {
            Vector3f dir = sphereDir.get(i);
            Vector3f at = new Vector3f(dir).mul(3f + 58f * f).add(heart);
            float size = 5f * (1f - f) + 0.2f;
            stage.push(sphere.get(i), HeliosStage.box(at, new Vector3f(size, 0.08f, size), HMath.alignY(dir)), HeliosStage.SMOOTH_2);
        }
        for (int i = 0; i < ejecta.size(); i++) {
            Vector3f at = new Vector3f(ejectaDir.get(i)).mul(4f + 50f * f * (0.6f + HMath.hash(i, 3) * 0.6f)).add(heart);
            stage.push(ejecta.get(i), HeliosStage.cube(at, 1.3f * (1f - f) + 0.08f, new Quaternionf().rotateXYZ(t * 0.1f + i, t * 0.07f, 0f)), HeliosStage.SMOOTH_2);
        }
        if (t == 68) {
            for (Shapes.Ring r : waves) {
                r.hide(heart, 2);
            }
            for (Display d : sphere) {
                stage.push(d, HeliosStage.gone(heart), 2);
            }
            for (Display d : ejecta) {
                stage.push(d, HeliosStage.gone(heart), 2);
            }
            for (Display d : rays) {
                stage.push(d, HeliosStage.gone(heart), 2);
            }
        }
    }

    /* ================================================================== 265: nebula, pulsar, dawn */

    private void afterglow(int t) {
        if (t == 265) {
            enc.sky().to(SkyControl.DAWN, 90f);
        }
        if (t % 2 != 0) {
            return;
        }
        float life = HMath.window(t, 265, END - 20);
        // gone before the vault has settled (t ~370), so the stairs and the chest are seen clearly
        float fade = 1f - HMath.smooth(HMath.window(t, 300, 350));
        if (fade <= 0f) {
            if (!afterglowGone) {
                afterglowGone = true;
                for (Display d : nebula) {
                    stage.push(d, HeliosStage.gone(heart), 4);
                }
                for (Display d : pulsar) {
                    if (d != null) {
                        stage.push(d, HeliosStage.gone(heart), 4);
                    }
                }
            }
            return;
        }
        for (int i = 0; i < nebula.size(); i++) {
            Vector3f base = nebulaAt.get(i);
            Vector3f out = new Vector3f(base).sub(heart).mul(1f + life * 0.8f).add(heart);
            float size = (6f + HMath.hash(i, 13) * 6f) * fade;
            Quaternionf rot = new Quaternionf().rotateY(i + t * 0.004f).rotateX(0.6f + HMath.hash(i, 17));
            stage.push(nebula.get(i), HeliosStage.box(out, new Vector3f(size, 0.05f, size * 0.6f), rot), HeliosStage.SMOOTH_2);
        }
        // The pulsar: a white point sweeping two beams like a lighthouse.
        float spin = t * 0.12f;
        if (t < 282 || t > 292) {
            // (282-290 the point swells and gives birth to the vault: see vaultBirth)
            stage.push(pulsar[0], HeliosStage.cube(heart, 0.5f, new Quaternionf().rotateY(spin)), HeliosStage.SMOOTH_2);
        }
        Vector3f axis = new Vector3f((float) Math.cos(spin), 0.35f, (float) Math.sin(spin)).normalize();
        float len = 10f * fade;
        stage.push(pulsar[1], HeliosStage.beam(heart, new Vector3f(axis).mul(len).add(heart), 0.12f), HeliosStage.SMOOTH_2);
        stage.push(pulsar[2], HeliosStage.beam(heart, new Vector3f(axis).mul(-len).add(heart), 0.12f), HeliosStage.SMOOTH_2);
        if (t % 24 == 0 && t < 440) {
            enc.score().at(heart, Sound.BLOCK_BEACON_POWER_SELECT, 0.5f, 1.8f);
        }
    }

    /* ================================================================== 300: giving back */

    private void beginRebuild() {
        Arena arena = enc.arena();
        rebuild = new ArrayList<>(arena.damaged());
        rebuild.sort(Comparator.comparingDouble(ArenaLayout.Cell::radius).thenComparingDouble(ArenaLayout.Cell::angle));
        rebuildCursor = 0;
        enc.score().sweep(null, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 0.8f, 0.8f, 1.6f, 160, 5);
    }

    private void tickRebuild() {
        Arena arena = enc.arena();
        if (rebuild != null && rebuildCursor < rebuild.size()) {
            int per = Math.max(20, rebuild.size() / 120 + 1);
            int end = Math.min(rebuild.size(), rebuildCursor + per);
            List<ArenaLayout.Cell> batch = new ArrayList<>(rebuild.subList(rebuildCursor, end));
            arena.restore(batch);
            rebuildCursor = end;
        }
        // The glow draws back inward at the same time, from the rim to the heart, in about two seconds; the lights
        // come back last. (The rebuilt ground no longer arrives glowing: the floor was one bright sheet while the
        // vault built its stairs, Robb 2026-12-11.)
        if (glow != null && glowBack < glow.size()) {
            int per = Math.max(30, glow.size() / 40 + 1);
            for (int i = 0; i < per && glowBack < glow.size(); i++, glowBack++) {
                ArenaLayout.Cell c = glow.get(glow.size() - 1 - glowBack);
                arena.clearTemp(c.dx(), c.dy(), c.dz());
            }
            if (glowBack >= glow.size()) {
                // The lights were layout cells turned to air: put them back from the layout itself.
                arena.revertTempsIn(lights);
                arena.restore(lights);
                arena.revertTemps();
            }
        }
    }

    void clear() {
        g.clear();
    }
}
