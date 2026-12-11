package de.aetherion.bossengine.instance;

import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.Vfx;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.combat.Openings;
import de.aetherion.bossengine.instance.rite.WardenFx;
import de.aetherion.bossengine.music.FightMusic;
import de.aetherion.bossengine.music.NbsSong;
import de.aetherion.bossengine.util.TextUtil;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Early pathblocker: a sluggish giant with the two swords that were modelled for him, and everything he does he
 * does with them. A blade cyclone that drags you in (both points cut their ring through the floor), a smash (the
 * azure blade rammed into the path at his feet), an iron rebuke (both blades into the floor beside him), an iron
 * verdict that falls where runners are about to be (a cage of gate iron), and at 75, 50 and 25 % health a
 * judgment: the crimson blade thrown into the sky, down on the ground he marks, back into his fist. His own two
 * swords end him: the cut takes his helm, he sinks to his knees between them and bursts into light.
 *
 * <p>Circling him used to dodge everything (he only smashed inside 3 blocks and spun in place). Now the cyclone
 * drifts after the nearest player and pulls, the smash reaches 4 blocks, the judgment leads its target, and anyone
 * who keeps their distance gets a cage dropped on the spot their circle is carrying them to.
 */
final class PathwardenDirector {

    private static final Color AZURE = Color.fromRGB(80, 180, 255);
    private static final Color CRIMSON = Color.fromRGB(220, 40, 55);
    private static final Color WHITE = Color.fromRGB(255, 245, 240);
    private static final int SPIN_COOLDOWN = 160;
    private static final int SPIN_WINDUP = 35;
    private static final int SPIN_ACTIVE = 70;
    private static final double SPIN_RADIUS = 5.8;
    private static final double SMASH_RADIUS = 4.4;
    private static final int SMASH_TELL = 8;
    private static final int BEAM_SEEK = 60;
    // Locked to blast in 0.8 s: only a player already running gets out.
    private static final int BEAM_LOCK = 16;
    private static final int BEAM_FIRE = 14;
    /** His arm whips up over this many ticks; the blade leaves his fist on tick CAST_RELEASE of them. */
    private static final int CAST_TICKS = 14;
    private static final int CAST_RELEASE = 8;
    /** The blade falls for the last ticks of the lock: it is in the ground on the tick of the blast. */
    private static final int BEAM_FALL = 3;
    /** The smash: he starts down this many ticks before the blow, so the point is in the floor when it hits. */
    private static final int SMASH_FALL = 3;
    /** How far his swords draw back before the cut that ends him. */
    private static final double DEATH_DRAW = 0.75;
    private static final double BEAM_ZONE = 4.2;
    private static final double BEAM_BLAST = 4.2;
    private static final int DEATH_TICKS = 156;
    /** After the cut the body sags this far into the floor (he drops to his knees) until the shatter. */
    private static final int SHATTER_TICK = 136;
    private static final int PATH_OPEN_TICK = 142;
    private static final double SINK_DEPTH = 4.2;
    private static final double SPIN_DRIFT = 0.12;
    private static final double SPIN_PULL = 12.0;
    private static final double SMASH_REACH = 4.0;
    private static final double KITE_RANGE = 4.5;
    private static final int KITE_TICKS = 70;
    private static final int VERDICT_TELL = 20;
    private static final double VERDICT_RADIUS = 2.2;
    private static final int BEAM_LEAD = 8;
    private static final double REBUKE_RANGE = 5.0;
    private static final int REBUKE_CROWD = 50;
    private static final int REBUKE_TELL = 10;
    private static final int REBUKE_WAVE = 8;
    private static final double REBUKE_RADIUS = 7.5;
    /** He reels after the cyclone and after a judgment line: openings for the combat system's charged hits. */
    private static final int DAZE_AFTER_SPIN = 40;
    private static final int DAZE_AFTER_BEAM = 30;

    private static final double MUSIC_RANGE = 48.0;

    private final BossInstance instance;
    private final boolean[] beamUsed = new boolean[3];
    private final WardenFx fx;
    /** Per player, polar track around him: angle, radius, smoothed angle and radius change per tick. */
    private final Map<UUID, double[]> tracks = new HashMap<>();

    private int spinCd;
    private int spinPhase = -1;
    private float spinYaw;
    private int beamPhase = -1;
    private int beamTick;
    private Location beamFocus;
    private UUID beamTarget;
    /** True once the crimson blade has left his fist in this judgment. */
    private boolean beamCast;
    private int deathTicks = -1;
    private Location deathFocus;
    private double deathSink;
    private Location bladeAzure;
    private Location bladeCrimson;
    private Location deathAzureStart;
    private Location deathCrimsonStart;
    private Vector deathAzureVel;
    private Vector deathCrimsonVel;
    private Vector deathAzureHilt;
    private Vector deathCrimsonHilt;
    private Location deathAzureHold;
    private Location deathCrimsonHold;
    private WardenFx.Sword deathAzure;
    private WardenFx.Sword deathCrimson;
    /** Where the blades were when the cut was through him (they sweep out to his sides from there). */
    private Location cutAzure;
    private Location cutCrimson;
    private int smashCd;
    private int kiteTicks;
    private int verdictCd;
    private int crowdTicks;
    private int rebukeCd;
    private int rebukeTick = -1;
    private Location rebukeAt;
    private final Set<UUID> rebukeHit = new HashSet<>();
    private int dazedTicks;
    private FightMusic music;
    /** The modelled body he is seen in (null: the old dressed giant). */
    private de.aetherion.bossengine.body.BossBody body;

    PathwardenDirector(BossInstance instance) {
        this.instance = instance;
        this.fx = new WardenFx(instance);
    }

    boolean isPathwarden() {
        return instance.getTemplate() != null
                && "pathwarden".equalsIgnoreCase(instance.getTemplate().getId());
    }

    boolean isDying() {
        return deathTicks >= 0;
    }

    /** True while he makes his entrance: he cannot be hurt and does nothing but that. */
    boolean isArriving() {
        return introTick >= 0;
    }

    void onBind(boolean fresh) {
        if (!isPathwarden()) {
            return;
        }
        clearProps();
        LivingEntity entity = instance.getEntity();
        if (entity == null) {
            return;
        }
        dressIronGate(entity);
        // his armour and blades are part of the body; what the armour protected stays on him as an attribute
        body = de.aetherion.bossengine.body.BossBody.dress(instance.getPlugin(), entity, "pathwarden");
        spinCd = 60;
        smashCd = 40;
        verdictCd = 120;
        kiteTicks = 0;
        rebukeCd = 100;
        crowdTicks = 0;
        rebukeTick = -1;
        dazedTicks = 0;
        tracks.clear();
        spinPhase = -1;
        beamPhase = -1;
        for (int i = 0; i < beamUsed.length; i++) {
            beamUsed[i] = false;
        }
        endLeap();
        leapCd = 90;
        judgeAgainCd = JUDGE_AGAIN;
        introTick = -1;
        sky.to(SKY_DUSK, 50);
        if (fresh && body != null && instance.getSpawnCause() != de.aetherion.bossengine.api.SpawnCause.UNKNOWN) {
            beginIntro(entity);
        } else {
            startMusic();
        }
    }

    /* ================================================================== entrance: the statue wakes */

    private static final int INTRO_TICKS = 156;
    private static final int INTRO_OPEN = 58;
    private static final int INTRO_RISE = 66;
    private static final int INTRO_CLAIM = 100;
    private static final int INTRO_CROSS = 120;
    /** Ticks into his entrance; -1 when he is not making one. */
    private int introTick = -1;
    private WardenFx.Shrine shrine;
    private WardenFx.Sword introAzure;
    private WardenFx.Sword introCrimson;
    /** The sky over his fight: deep dusk from the moment he is there, midnight from his last judgment on. */
    private final de.aetherion.bossengine.fx.FightSky sky = new de.aetherion.bossengine.fx.FightSky();
    private static final long SKY_DUSK = 13_800L;
    private static final long SKY_NIGHT = 18_000L;

    private Location skyAt() {
        LivingEntity entity = instance.getEntity();
        if (entity != null && entity.isValid()) {
            return entity.getLocation();
        }
        return deathFocus != null ? deathFocus : instance.getSpawnLocation();
    }

    /** A point of the modelled body (a fist, the point of a blade); null for the old dressed giant. */
    private Location point(String name) {
        return body != null && body.alive() ? body.point(name) : null;
    }

    /** One of his blades in his fist ("r": azure, "l": crimson): the whole sword shows, or his fist is empty. */
    private void bladeShown(String side, boolean shown) {
        if (body != null) {
            body.hide("blade_" + side, !shown);
            body.hide("blade_tip_" + side, !shown);
            body.hide("hilt_" + side, !shown);
        }
    }

    /** A spot before him: {@code left} and {@code forward} in blocks, measured the way he faces. */
    private static Location before(Location at, double left, double forward) {
        double rad = Math.toRadians(at.getYaw());
        return at.clone().add(Math.cos(rad) * left - Math.sin(rad) * forward, 0,
                Math.sin(rad) * left + Math.cos(rad) * forward);
    }

    /** How high over the path the shut box hangs when his entrance starts, and when it comes down. */
    private static final float DROP_FROM = 34f;
    private static final int FALL_START = 8;
    private static final int FALL_TICKS = 16;
    private static final int LANDED = FALL_START + FALL_TICKS;

    /**
     * He comes down shut in his gate (Robb's test, 2026-12-10: "die box fällt, mit ihm drin. box + schwerter
     * fallen, dann kommt er raus"). A box of gate iron, lidded, hangs high over the path with him kneeling in it;
     * it drops and hits the path, and his two swords come down out of the sky after it and drive into the path
     * either side. Something inside knocks, twice. The lid is shoved off, the slabs fall outward and he kneels
     * there, the eyes lit. He stands up to his whole height, his foot comes down, he holds out his hands, and the
     * two swords tear out of the ground and fly into them. He crosses the blades before his chest and tears them
     * apart. Only then can he be fought.
     */
    private void beginIntro(LivingEntity entity) {
        introTick = 0;
        body.hide("blade", true);
        body.hide("hilt", true);
        body.hide("eyes", true);
        body.play("kneel", 6);
        body.sink(DROP_FROM);
        World world = entity.getWorld();
        Location at = entity.getLocation();
        shrine = fx.shrine(at, at.getYaw());
        shrine.hang(DROP_FROM);
        Location high = at.clone().add(0, DROP_FROM, 0);
        world.playSound(high, Sound.BLOCK_CHAIN_PLACE, 2.0f, 0.5f);
        world.playSound(high, Sound.BLOCK_BELL_RESONATE, 2.0f, 0.5f);
    }

    private void tickIntro(LivingEntity entity) {
        int t = ++introTick;
        World world = entity.getWorld();
        Location at = entity.getLocation();
        Location floor = ground(at);
        entity.setVelocity(new Vector(0, 0, 0));
        java.util.concurrent.ThreadLocalRandom rng = java.util.concurrent.ThreadLocalRandom.current();
        if (t < FALL_START && t % 3 == 1) {
            // grit trickles off the hanging gate
            Vfx.mist(at.clone().add(rng.nextDouble(-3.0, 3.0), DROP_FROM - 0.5, rng.nextDouble(-3.0, 3.0)),
                    Vfx.ASH, 2.0, new Vector(0, -0.12, 0), 30);
        }
        if (t == FALL_START) {
            world.playSound(at.clone().add(0, DROP_FROM, 0), Sound.BLOCK_CHAIN_BREAK, 2.0f, 0.45f);
        }
        if (t > FALL_START && t < LANDED && shrine != null) {
            double u = (t - FALL_START) / (double) FALL_TICKS;
            float lift = (float) (DROP_FROM * (1.0 - u * u));
            shrine.drop(lift, 1);
            body.sink(lift);
        }
        if (t == LANDED) {
            body.sink(0f);
            if (shrine != null) {
                shrine.land();
            }
            for (Player p : world.getPlayers()) {
                if (p.getGameMode() != GameMode.SPECTATOR && p.isOnGround()
                        && p.getLocation().distanceSquared(floor) <= 16.0 * 16.0) {
                    p.setVelocity(p.getVelocity().setY(0.34));
                }
            }
        }
        if (t == LANDED - 2) {
            // his swords come down after the box, out of the sky, into the path either side of it
            introAzure = fx.sword(true, floor);
            fx.swordFall(introAzure, before(floor, -7.5, 7.5), 46.0, 6, null);
        }
        if (t == LANDED + 3) {
            introCrimson = fx.sword(false, floor);
            fx.swordFall(introCrimson, before(floor, 7.5, 7.5), 46.0, 6, null);
        }
        if (t == 42 && shrine != null) {
            shrine.knock(0);
        }
        if (t == 50 && shrine != null) {
            shrine.knock(0);
            world.playSound(at, Sound.ENTITY_IRON_GOLEM_HURT, 1.4f, 0.4f);
        }
        if (t == INTRO_OPEN && shrine != null) {
            shrine.open();
            world.playSound(at, Sound.BLOCK_IRON_DOOR_OPEN, 1.8f, 0.5f);
        }
        if (t == INTRO_OPEN + 4) {
            body.hide("eyes", false);
            body.flash(8);
            world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 1.6f, 0.5f);
        }
        if (t == INTRO_RISE) {
            body.play("rise", 30);
            world.playSound(at, Sound.BLOCK_ANVIL_USE, 1.2f, 0.5f);
            world.playSound(at, Sound.BLOCK_CHAIN_BREAK, 1.4f, 0.5f);
            startMusic();
        }
        if (t > INTRO_RISE + 14 && t <= INTRO_RISE + 28) {
            // he steps out of what is left of his gate, toward the path, as he comes up to his height
            Location next = before(at, 0, 0.14);
            next.setYaw(at.getYaw());
            next.setPitch(0f);
            instance.runInternalTeleport(() -> {
                if (entity.isValid()) {
                    entity.teleport(next);
                }
            });
        }
        if (t == INTRO_RISE + 28) {
            // his foot comes down
            world.playSound(floor, Sound.BLOCK_ANVIL_LAND, 1.6f, 0.4f);
            world.playSound(floor, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, 0.5f);
            Vfx.wave(floor.clone().add(0, 0.12, 0), Vfx.PALE, 9.0, 12);
            Material under = floor.clone().add(0, -0.5, 0).getBlock().getType();
            Vfx.chips(floor.clone().add(0, 0.3, 0),
                    (under.isAir() || !under.isSolid() ? Material.STONE : under).createBlockData(), 30, 0.55);
            for (Player p : world.getPlayers()) {
                if (p.getGameMode() != GameMode.SPECTATOR && p.isOnGround()
                        && p.getLocation().distanceSquared(floor) <= 14.0 * 14.0) {
                    p.setVelocity(p.getVelocity().setY(0.26));
                }
            }
        }
        if (t == INTRO_CLAIM - 2) {
            // both hands out: he calls his swords
            body.play("reach", 10);
            world.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 1.2f, 0.5f);
        }
        if (t == INTRO_CLAIM) {
            claim(introAzure, "r");
        }
        if (t == INTRO_CLAIM + 6) {
            claim(introCrimson, "l");
        }
        if (t == INTRO_CROSS) {
            body.play("cross", 34);
        }
        if (t == INTRO_CROSS + 10) {
            // the blades meet
            Location meet = at.clone().add(0, entity.getHeight() * 0.7, 0);
            Vfx.burst(meet, Vfx.PALE, 3.0, 8);
            world.playSound(meet, Sound.BLOCK_ANVIL_LAND, 1.4f, 1.5f);
            world.playSound(meet, Sound.ITEM_TRIDENT_HIT, 1.4f, 0.5f);
        }
        if (t == INTRO_CROSS + 21) {
            // ... and he tears them apart
            Vfx.wave(floor.clone().add(0, 0.14, 0), AZURE, 13.0, 16);
            Vfx.wave(floor.clone().add(0, 0.2, 0), CRIMSON, 10.0, 14);
            world.playSound(at, Sound.ITEM_TRIDENT_THUNDER, 1.2f, 0.7f);
            world.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 1.4f, 0.45f);
            world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.4f);
            body.flash(6);
        }
        if (t >= INTRO_TICKS) {
            endIntro();
        }
    }

    /** A sword in the ground tears free and flies into his fist; from then on it is the blade of his body again. */
    private void claim(WardenFx.Sword sword, String side) {
        if (sword == null || !sword.alive()) {
            bladeShown(side, true);
            return;
        }
        fx.swordFly(sword, () -> point("hand_" + side), () -> point("blade_" + side), 12, () -> {
            sword.remove();
            bladeShown(side, true);
            if (body != null) {
                body.flash(4);
            }
        });
    }

    /** The entrance is over (or was cut short): both swords are in his fists, nothing of the shrine stays shut. */
    private void endIntro() {
        introTick = -1;
        if (introAzure != null) {
            introAzure.remove();
            introAzure = null;
        }
        if (introCrimson != null) {
            introCrimson.remove();
            introCrimson = null;
        }
        if (shrine != null) {
            shrine.open();
            shrine = null;
        }
        if (body != null) {
            body.sink(0f);
            body.hide("blade", false);
            body.hide("hilt", false);
            body.hide("eyes", false);
        }
    }

    void abort() {
        introTick = -1;
        shrine = null;
        introAzure = null;
        introCrimson = null;
        deathAzure = null;
        deathCrimson = null;
        sky.clear();
        stopMusic();
        clearProps();
        dropBody();
        deathTicks = -1;
        spinPhase = -1;
        beamPhase = -1;
        rebukeTick = -1;
        endLeap();
    }

    boolean beginDeath() {
        if (!isPathwarden() || isDying()) {
            return false;
        }
        if (introTick >= 0) {
            endIntro();
        }
        LivingEntity entity = instance.getEntity();
        // the crimson blade may be out of his hand (a judgment): it ends him from where it hangs
        WardenFx.Sword away = fx.judgmentSword();
        Location awayPoint = away != null ? away.point() : null;
        Vector awayHilt = away != null ? away.hilt() : null;
        clearCombatFx();
        deathTicks = 0;
        deathSink = 0.0;
        cutAzure = null;
        cutCrimson = null;
        deathFocus = entity != null && entity.isValid()
                ? entity.getLocation().clone()
                : instance.getSpawnLocation().clone();
        if (deathFocus.getWorld() == null) {
            deathTicks = -1;
            return false;
        }
        if (entity != null && entity.isValid()) {
            entity.setInvulnerable(true);
            entity.setGravity(false);
            de.aetherion.bossengine.body.BossBody.glow(entity, true);
            entity.setVelocity(new Vector(0, 0, 0));
            if (entity instanceof Mob mob) {
                mob.setAI(false);
                mob.setAware(false);
            }
            clearHands(entity);
        }
        World world = deathFocus.getWorld();
        world.playSound(deathFocus, Sound.ENTITY_WITHER_SPAWN, 0.7f, 0.5f);
        world.playSound(deathFocus, Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 0.55f);
        world.playSound(deathFocus, Sound.ITEM_TRIDENT_THUNDER, 0.9f, 0.65f);
        shout("&4&lPathwarden&7: &fThe gate keeps the toll.");
        // the day comes back while he falls: the gate unlatches under the world's own sky
        sky.home(DEATH_TICKS - 20);
        stopMusic();
        // His own two swords end him. They leave his fists as the swords they are: each starts exactly where the
        // blade of his body is, and from here on his fists are empty.
        initDeathBlades(deathFocus);
        if (body != null && body.alive()) {
            deathAzureStart = body.point("blade_r");
            deathAzureHilt = toward(deathAzureStart, body.point("hand_r"));
            deathCrimsonStart = body.point("blade_l");
            deathCrimsonHilt = toward(deathCrimsonStart, body.point("hand_l"));
            body.hide("blade", true);
            body.hide("hilt", true);
            body.release();
            body.play("stagger", 12);
        }
        if (awayPoint != null) {
            deathCrimsonStart = awayPoint;
            deathCrimsonHilt = awayHilt;
        }
        bladeAzure = deathAzureStart.clone();
        bladeCrimson = deathCrimsonStart.clone();
        deathAzure = fx.sword(true, deathFocus);
        deathCrimson = fx.sword(false, deathFocus);
        // both flats face the way he faced, the whole way through: the blades swing and cut without rolling
        Vector facing = deathFocus.getDirection().setY(0);
        deathAzure.keepFlat(facing);
        deathCrimson.keepFlat(facing);
        deathAzure.set(bladeAzure, deathAzureHilt, WardenFx.SWORD, 0);
        deathCrimson.set(bladeCrimson, deathCrimsonHilt, WardenFx.SWORD, 0);
        fx.slip(deathAzure);
        fx.slip(deathCrimson);
        return true;
    }

    private void startMusic() {
        stopMusic();
        JavaPlugin plugin = instance.getPlugin();
        FileConfiguration cfg = plugin.getConfig();
        if (!cfg.getBoolean("pathwarden-music.enabled", true)) {
            return;
        }
        String track = cfg.getString("pathwarden-music.track", "balkan_bump");
        if (track == null || track.isBlank()) {
            track = "balkan_bump";
        }
        String resource = "melodies/" + track.trim().toLowerCase(Locale.ROOT) + ".nbs";
        try (InputStream in = plugin.getResource(resource)) {
            if (in == null) {
                plugin.getLogger().warning("[Pathwarden] Music missing: " + resource);
                return;
            }
            NbsSong song = NbsSong.load(in, plugin.getLogger());
            if (song.isEmpty()) {
                plugin.getLogger().warning("[Pathwarden] Music empty: " + resource);
                return;
            }
            music = new FightMusic(song, this::musicAudience, this::musicOrigin);
            music.volume((float) cfg.getDouble("pathwarden-music.volume", 0.85));
            music.loop(cfg.getBoolean("pathwarden-music.loop", true));
            music.followPlayers(cfg.getBoolean("pathwarden-music.follow-players", true));
            music.play();
            plugin.getLogger().info("[Pathwarden] Music: " + resource + " (" + music.size() + " notes, "
                    + song.ticksPerSecond() + " tps)");
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "[Pathwarden] Music load failed", ex);
        }
    }

    private void stopMusic() {
        if (music != null) {
            music.stop();
            music = null;
        }
    }

    private List<Player> musicAudience() {
        List<Player> out = new ArrayList<>();
        Location origin = musicOrigin();
        if (origin == null || origin.getWorld() == null) {
            return out;
        }
        double rangeSq = MUSIC_RANGE * MUSIC_RANGE;
        for (Player player : origin.getWorld().getPlayers()) {
            if (player == null || !player.isOnline()) {
                continue;
            }
            if (player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (player.getLocation().distanceSquared(origin) <= rangeSq) {
                out.add(player);
            }
        }
        return out;
    }

    private Location musicOrigin() {
        LivingEntity entity = instance.getEntity();
        if (entity != null && entity.isValid()) {
            return entity.getLocation();
        }
        if (deathFocus != null) {
            return deathFocus;
        }
        return instance.getSpawnLocation();
    }

    boolean tick() {
        if (!isPathwarden()) {
            return false;
        }
        if (music != null) {
            music.tick();
        }
        fx.tick();
        tickBody();
        sky.tick(skyAt());
        if (isDying()) {
            return tickDeath();
        }
        LivingEntity entity = instance.getEntity();
        if (entity == null || !entity.isValid() || instance.isTransitioning()) {
            return false;
        }
        if (introTick >= 0) {
            if (body == null || !body.alive()) {
                endIntro();         // no body to make an entrance in
                startMusic();
            } else {
                tickIntro(entity);
                return false;
            }
        }
        track(entity);
        if (beamPhase >= 0) {
            tickBeam(entity);
            return false;
        }
        if (leapTick >= 0) {
            tickLeap(entity);
            if (rebukeTick >= 0) {
                tickRebuke(entity);
            }
            return false;
        }
        if (rebukeTick >= 0) {
            tickRebuke(entity);
            return false;
        }
        if (dazedTicks > 0) {
            if (--dazedTicks == 0) {
                pose(null, 0);
            }
            return false;
        }
        maybeStartBeam(entity);
        if (beamPhase >= 0) {
            return false;
        }
        if (lastStand() && spinPhase < 0 && maybeLastStand(entity)) {
            return false;
        }
        if (spinPhase >= 0) {
            tickSpin(entity);
            return false;
        }
        if (spinCd > 0) {
            spinCd--;
        } else if (nearest(entity, 28) != null) {
            beginSpin(entity);
        }
        // The smash arms at SMASH_TELL + 1 and waits there until someone is in reach, so it always shows its tell.
        if (smashCd > SMASH_TELL + 1 || (smashCd > 0 && smashCd <= SMASH_TELL)
                || (smashCd == SMASH_TELL + 1 && nearest(entity, SMASH_REACH) != null)) {
            smashCd--;
        }
        watchKiters(entity);
        watchCrowd(entity);
        if (rebukeTick >= 0) {
            return false;
        }
        slowCrawl(entity);
        return false;
    }

    /** The body follows the giant: a giant has no path finding and is turned by hand, so the body is too. */
    private void tickBody() {
        if (body == null) {
            return;
        }
        LivingEntity entity = instance.getEntity();
        if (entity != null && entity.isValid()) {
            body.face(entity.getLocation().getYaw());
        }
        body.tick();
    }

    /** Plays a move of the body; null lets a held one go. Nothing happens for the old dressed giant. */
    private void pose(String move, int ticks) {
        if (body == null) {
            return;
        }
        if (move == null) {
            body.release();
        } else {
            body.play(move, ticks);
        }
    }

    private void dropBody() {
        if (body != null) {
            body.remove();
            body = null;
        }
    }

    /** Keeps the polar track of everyone near him, the data the cage and the beam lead with. */
    private void track(LivingEntity entity) {
        Location at = entity.getLocation();
        Set<UUID> seen = new HashSet<>();
        for (Player player : entity.getWorld().getPlayers()) {
            if (!vulnerable(player) || player.getLocation().distanceSquared(at) > 36 * 36) {
                continue;
            }
            Location l = player.getLocation();
            double dx = l.getX() - at.getX();
            double dz = l.getZ() - at.getZ();
            double ang = Math.atan2(dz, dx);
            double r = Math.sqrt(dx * dx + dz * dz);
            double[] tr = tracks.get(player.getUniqueId());
            if (tr == null) {
                tracks.put(player.getUniqueId(), new double[] {ang, r, 0, 0});
            } else {
                double da = ang - tr[0];
                if (da > Math.PI) {
                    da -= Math.PI * 2;
                } else if (da < -Math.PI) {
                    da += Math.PI * 2;
                }
                tr[2] = tr[2] * 0.75 + da * 0.25;
                tr[3] = tr[3] * 0.75 + (r - tr[1]) * 0.25;
                tr[0] = ang;
                tr[1] = r;
            }
            seen.add(player.getUniqueId());
        }
        tracks.keySet().retainAll(seen);
    }

    /** Where {@code player} will be in {@code lead} ticks if they keep circling (or running) the way they are. */
    private Location predict(LivingEntity entity, Player player, int lead) {
        double[] tr = tracks.get(player.getUniqueId());
        Location now = player.getLocation();
        if (tr == null) {
            return now;
        }
        Location at = entity.getLocation();
        double ang = tr[0] + Math.max(-2.4, Math.min(2.4, tr[2] * lead));
        double r = Math.max(0.5, Math.min(30, tr[1] + tr[3] * lead));
        return new Location(now.getWorld(), at.getX() + Math.cos(ang) * r, now.getY(), at.getZ() + Math.sin(ang) * r);
    }

    /** Nobody in melee for a while: the iron verdict falls on a runner's path. */
    private void watchKiters(LivingEntity entity) {
        if (verdictCd > 0) {
            verdictCd--;
        }
        if (nearest(entity, KITE_RANGE) == null && nearest(entity, 24) != null) {
            kiteTicks++;
        } else {
            kiteTicks = Math.max(0, kiteTicks - 2);
        }
        if (kiteTicks < KITE_TICKS || verdictCd > 0) {
            return;
        }
        List<Player> runners = new ArrayList<>();
        for (Player player : entity.getWorld().getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            double d = player.getLocation().distanceSquared(entity.getLocation());
            if (d > KITE_RANGE * KITE_RANGE && d <= 24 * 24) {
                runners.add(player);
            }
        }
        if (runners.isEmpty()) {
            return;
        }
        boolean late = instance.healthPercent() <= 50.0;
        verdictCd = late ? 110 : 150;
        kiteTicks = 0;
        Player runner = runners.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(runners.size()));
        Location ahead = predict(entity, runner, VERDICT_TELL + 3);
        dropCage(ahead);
        if (late && ahead.distanceSquared(runner.getLocation()) > 3.0 * 3.0) {
            // second cage on where they stand now, so stopping dead is no answer either
            dropCage(runner.getLocation());
        }
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_CHAIN_BREAK, 1.3f, 0.5f);
        world.playSound(entity.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.5f);
        ActionBarLane.show(runner, TextUtil.component(de.aetherion.core.api.AetherServices.german(runner)
                ? "&4Eisernes Urteil &7· es fällt, wohin du läufst"
                : "&4Iron Verdict &7· it falls where you are running"));
    }

    private void dropCage(Location spot) {
        Location at = spot.clone();
        fx.verdict(at, VERDICT_RADIUS, VERDICT_TELL, () -> {
            LivingEntity boss = instance.getEntity();
            if (boss == null || !boss.isValid() || isDying() || at.getWorld() == null) {
                return;
            }
            for (Player player : at.getWorld().getPlayers()) {
                if (!vulnerable(player)) {
                    continue;
                }
                Location l = player.getLocation();
                double dx = l.getX() - at.getX();
                double dz = l.getZ() - at.getZ();
                if (dx * dx + dz * dz > VERDICT_RADIUS * VERDICT_RADIUS || Math.abs(l.getY() - at.getY()) > 3.5) {
                    continue;
                }
                // the verdict's cage: get out of it or lose 72 % of your health, whatever you wear
                BossHits.fixed(player, boss, 0.72);
                player.addPotionEffect(new PotionEffect(slowness(), 40, 1, false, false, true));
            }
        });
    }

    /** Standing in his guard and hitting him is answered with the Iron Rebuke, a floor wave you have to jump. */
    private void watchCrowd(LivingEntity entity) {
        if (rebukeCd > 0) {
            rebukeCd--;
        }
        Location at = entity.getLocation();
        boolean crowded = false;
        for (Player player : entity.getWorld().getPlayers()) {
            Location l = player.getLocation();
            double dx = l.getX() - at.getX();
            double dz = l.getZ() - at.getZ();
            if (vulnerable(player) && dx * dx + dz * dz <= REBUKE_RANGE * REBUKE_RANGE && Math.abs(l.getY() - at.getY()) < 3.0) {
                crowded = true;
                break;
            }
        }
        crowdTicks = crowded ? crowdTicks + 1 : Math.max(0, crowdTicks - 2);
        if (crowdTicks < REBUKE_CROWD || rebukeCd > 0 || spinPhase >= 0 || (smashCd > 0 && smashCd <= SMASH_TELL)) {
            return;
        }
        crowdTicks = 0;
        rebukeCd = instance.healthPercent() <= 50.0 ? 100 : 140;
        rebukeTick = 0;
        // both blades up and out like wings, then into the floor on either side of him: they bite on the tick
        // the wave starts
        pose("rebuke", Math.round(REBUKE_TELL / 0.35f));
        rebukeAt = ground(at);
        rebukeHit.clear();
        World world = entity.getWorld();
        world.playSound(at, Sound.BLOCK_ANVIL_LAND, 0.9f, 0.5f);
        world.playSound(at, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.2f, 0.5f);
        for (Player player : world.getPlayers()) {
            if (vulnerable(player) && player.getLocation().distanceSquared(at) <= 14 * 14) {
                ActionBarLane.show(player, TextUtil.component(de.aetherion.core.api.AetherServices.german(player)
                        ? "&cEiserne Rüge &7· spring über die Welle"
                        : "&cIron Rebuke &7· jump the wave"));
            }
        }
    }

    /** Ten ticks of tell (iron ring, white on the last beat), then the wave runs out and hits whoever is on the floor at its front. */
    private void tickRebuke(LivingEntity entity) {
        rebukeTick++;
        World world = entity.getWorld();
        if (rebukeTick <= REBUKE_TELL) {
            boolean last = REBUKE_TELL - rebukeTick < 4;
            fx.halo("rebuke", rebukeAt, 1.8, last ? WardenFx.WHITE_TONE : WardenFx.IRON_TONE);
            if (rebukeTick == REBUKE_TELL) {
                fx.haloOff("rebuke");
                fx.shockwave(rebukeAt, REBUKE_RADIUS, REBUKE_WAVE, point("blade_r"), point("blade_l"));
                world.playSound(rebukeAt, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.3f, 0.6f);
                world.playSound(rebukeAt, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.8f);
            }
            return;
        }
        int k = rebukeTick - REBUKE_TELL;
        double r = 1.0 + (REBUKE_RADIUS - 1.0) * k / REBUKE_WAVE;
        for (Player player : world.getPlayers()) {
            if (!vulnerable(player) || rebukeHit.contains(player.getUniqueId())) {
                continue;
            }
            Location l = player.getLocation();
            double dx = l.getX() - rebukeAt.getX();
            double dz = l.getZ() - rebukeAt.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            double dy = l.getY() - rebukeAt.getY();
            // a jump clears the wave: anyone more than 0.7 above his floor is airborne
            if (d < r - 1.0 || d > r + 0.3 || dy > 0.7 || dy < -1.5) {
                continue;
            }
            rebukeHit.add(player.getUniqueId());
            // the rebuke's wave: jump it or lose 72 % of your health, whatever you wear
            BossHits.fixed(player, entity, 0.72);
            Vector away = d < 0.01 ? new Vector(1, 0, 0) : new Vector(dx / d, 0, dz / d);
            player.setVelocity(away.multiply(1.4).setY(0.45));
        }
        if (k >= REBUKE_WAVE) {
            rebukeTick = -1;
            rebukeHit.clear();
        }
    }

    /* ================================================================== the last stand (under 25 %) */

    /**
     * Robb's test (2026-12-10): in his last phase he must be much harder ("viel härter mit seinem eye beam angriff,
     * und oder sowas wie ein sprung angriff, wo er dann die schwerter in den boden rammt"). From his last judgment on
     * (midnight) the judgment comes again and again, wider and heavier, and between the judgments he leaps: he
     * crouches with both blades up, the ground he will land on shows (it follows whoever he leaps at, then holds,
     * white for the last beat), he jumps, and comes down blades first: both swords bite into the ground either side
     * of him, everyone inside is crushed, and the wave of the rebuke runs out from there (jump it). His blades are
     * stuck a moment after it: that is the opening.
     */
    private static final int LEAP_COOLDOWN = 170;
    private static final int JUDGE_AGAIN = 440;
    private static final int LEAP_CROUCH = 18;
    private static final int LEAP_AIR = 14;
    /** The rebuke clip bites at 35 % of its length: played over this many ticks from take-off it bites on landing. */
    private static final int LEAP_CLIP = Math.round(LEAP_AIR / 0.35f);
    private static final int LEAP_STUCK = LEAP_CLIP - LEAP_AIR;
    private static final double LEAP_RADIUS = 5.0;
    private static final double LEAP_HEIGHT = 7.5;
    private int leapCd = 90;
    private int judgeAgainCd = JUDGE_AGAIN;
    private int leapTick = -1;
    private Location leapFrom;
    private Location leapTo;
    private UUID leapTarget;
    private de.aetherion.bossengine.instance.rite.Fx.Zone leapZone;

    private void endLeap() {
        leapTick = -1;
        if (leapZone != null) {
            leapZone.end();
            leapZone = null;
        }
    }

    private boolean lastStand() {
        return beamUsed[2];
    }

    private double zoneR() {
        return lastStand() ? BEAM_ZONE * 1.4 : BEAM_ZONE;
    }

    private double blastR() {
        return lastStand() ? BEAM_BLAST * 1.4 : BEAM_BLAST;
    }

    /** True when the last stand started something this tick (a judgment again, or a leap). */
    private boolean maybeLastStand(LivingEntity entity) {
        if (judgeAgainCd > 0) {
            judgeAgainCd--;
        } else if (nearest(entity, 36) != null) {
            judgeAgainCd = JUDGE_AGAIN;
            leapCd = Math.max(leapCd, 120);
            beginBeam(entity, 3);
            return true;
        }
        if (leapCd > 0) {
            leapCd--;
            return false;
        }
        if (nearest(entity, 26) == null) {
            return false;
        }
        beginLeap(entity);
        return leapTick >= 0;
    }

    /** The highest floor at or under {@code at} (a target in the air is leapt at where it will come down). */
    private static Location floorUnder(Location at) {
        Location probe = at.clone();
        probe.setY(Math.floor(probe.getY()));
        for (int i = 0; i < 10; i++) {
            if (probe.clone().add(0, -1, 0).getBlock().getType().isSolid()) {
                return probe;
            }
            probe.add(0, -1, 0);
        }
        return ground(at);
    }

    private void beginLeap(LivingEntity entity) {
        Player target = nearest(entity, 26);
        if (target == null) {
            leapCd = 40;
            return;
        }
        cancelSmash();
        leapTick = 0;
        leapTarget = target.getUniqueId();
        leapFrom = entity.getLocation().clone();
        leapTo = floorUnder(target.getLocation());
        leapZone = de.aetherion.bossengine.instance.rite.Fx.zone(leapTo.clone().add(0, 0.05, 0), LEAP_RADIUS, CRIMSON);
        pose("leap", LEAP_CROUCH);
        if (entity instanceof Mob mob) {
            mob.setAI(false);
        }
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.6f, 0.45f);
        world.playSound(entity.getLocation(), Sound.BLOCK_ANVIL_USE, 1.2f, 0.45f);
        for (Player player : world.getPlayers()) {
            if (vulnerable(player) && player.getLocation().distanceSquared(leapTo) <= 12.0 * 12.0) {
                ActionBarLane.show(player, TextUtil.component(de.aetherion.core.api.AetherServices.german(player)
                        ? "&4Sprung &7· raus aus dem Kreis, spring über die Welle"
                        : "&4Leap &7· out of the circle, jump the wave"));
            }
        }
    }

    private void faceTo(LivingEntity entity, Location to) {
        Vector d = to.toVector().subtract(entity.getLocation().toVector()).setY(0);
        if (d.lengthSquared() > 0.25) {
            Location look = entity.getLocation().clone();
            look.setDirection(d);
            entity.setRotation(look.getYaw(), 0f);
        }
    }

    private void tickLeap(LivingEntity entity) {
        int t = ++leapTick;
        World world = entity.getWorld();
        if (t <= LEAP_CROUCH) {
            if (t <= LEAP_CROUCH - 8) {
                Player p = Bukkit.getPlayer(leapTarget);
                if (p != null && vulnerable(p) && p.getWorld().equals(world)
                        && p.getLocation().distanceSquared(leapFrom) <= 30.0 * 30.0) {
                    leapTo = lerp(leapTo, floorUnder(p.getLocation()), 0.25);
                    leapZone.move(leapTo.clone().add(0, 0.05, 0));
                }
            }
            leapZone.tick();
            faceTo(entity, leapTo);
            if (t == LEAP_CROUCH - 5) {
                leapZone.flash();
                world.playSound(leapTo, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.9f);
            }
            if (t == LEAP_CROUCH) {
                Location feet = entity.getLocation();
                Vfx.wave(feet.clone().add(0, 0.1, 0), Vfx.PALE, 6.0, 10);
                Material under = feet.clone().add(0, -0.5, 0).getBlock().getType();
                Vfx.chips(feet.clone().add(0, 0.3, 0),
                        (under.isAir() || !under.isSolid() ? Material.STONE : under).createBlockData(), 24, 0.6);
                world.playSound(feet, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.6f, 0.45f);
                world.playSound(feet, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.4f);
                pose("rebuke", LEAP_CLIP);
            }
            return;
        }
        int air = t - LEAP_CROUCH;
        if (air <= LEAP_AIR) {
            double u = air / (double) LEAP_AIR;
            Vector span = leapTo.toVector().subtract(leapFrom.toVector());
            Location next = leapFrom.clone().add(span.clone().multiply(u));
            next.setY(leapFrom.getY() + span.getY() * u + 4.0 * LEAP_HEIGHT * u * (1.0 - u));
            Location look = leapFrom.clone();
            if (span.clone().setY(0).lengthSquared() > 0.25) {
                look.setDirection(span.clone().setY(0));
            }
            next.setYaw(look.getYaw());
            next.setPitch(0f);
            leapZone.tick();
            instance.runInternalTeleport(() -> {
                if (entity.isValid()) {
                    entity.teleport(next);
                }
            });
            if (air == LEAP_AIR) {
                leapZone.end();
                leapZone = null;
                leapLands(entity);
            }
            return;
        }
        if (air - LEAP_AIR >= LEAP_STUCK) {
            leapTick = -1;
            leapCd = LEAP_COOLDOWN;
            pose(null, 0);
        }
    }

    /** Blades first into the ground: crushed inside, the rebuke's wave outside, the blades stuck a moment. */
    private void leapLands(LivingEntity entity) {
        World world = entity.getWorld();
        Location at = leapTo.clone();
        fx.shockwave(at, REBUKE_RADIUS + 2.0, REBUKE_WAVE + 2, point("blade_r"), point("blade_l"));
        Location low = at.clone().add(0, 0.1, 0);
        Vfx.wave(low, AZURE, LEAP_RADIUS + 5.0, 14);
        Vfx.wave(low.clone().add(0, 0.05, 0), CRIMSON, LEAP_RADIUS + 2.5, 12);
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2.0f, 0.4f);
        world.playSound(at, Sound.BLOCK_ANVIL_LAND, 2.0f, 0.45f);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.55f);
        world.playSound(at, Sound.ITEM_TRIDENT_HIT_GROUND, 2.0f, 0.5f);
        double r2 = LEAP_RADIUS * LEAP_RADIUS;
        for (Player player : world.getPlayers()) {
            if (!vulnerable(player) || player.getLocation().distanceSquared(at) > r2
                    || Math.abs(player.getLocation().getY() - at.getY()) > 3.0) {
                continue;
            }
            BossHits.crush(player, entity, 240);
            Vector away = player.getLocation().toVector().subtract(at.toVector()).setY(0);
            away = away.lengthSquared() < 0.01 ? new Vector(1, 0, 0) : away.normalize();
            player.setVelocity(away.multiply(1.9).setY(0.9));
        }
        // the rebuke's wave runs out from between the blades: jump it
        rebukeAt = at;
        rebukeHit.clear();
        rebukeTick = REBUKE_TELL;
        Openings.open(entity, LEAP_STUCK);
    }

    private void maybeStartBeam(LivingEntity entity) {
        if (spinPhase >= 0) {
            return;
        }
        double pct = instance.healthPercent();
        int idx = pct <= 25.0 ? 2 : pct <= 50.0 ? 1 : pct <= 75.0 ? 0 : -1;
        if (idx < 0 || beamUsed[idx]) {
            return;
        }
        beamUsed[idx] = true;
        if (idx == 2) {
            sky.to(SKY_NIGHT, 60);      // his last judgment falls at midnight
        }
        beginBeam(entity, idx);
    }

    /**
     * The blade cyclone. He starts to turn and his two swords come down as he gains speed, until their points
     * drag through the floor on the ring the spin hits in: each cuts its own line there, in its own colour.
     */
    private void beginSpin(LivingEntity entity) {
        cancelSmash();
        spinPhase = 0;
        pose("whirl", SPIN_WINDUP);
        spinYaw = entity.getLocation().getYaw();
        fx.cycloneBegin(entity.getLocation());
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.45f);
        world.playSound(entity.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.55f, 0.7f);
        world.playSound(entity.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 1.2f, 0.5f);
        if (entity instanceof Mob mob) {
            mob.setAI(false);
        }
    }

    private void tickSpin(LivingEntity entity) {
        spinPhase++;
        World world = entity.getWorld();
        Location at = entity.getLocation();
        if (spinPhase <= SPIN_WINDUP) {
            double t = spinPhase / (double) SPIN_WINDUP;
            spinYaw += 1.2f + (float) (t * 2.4);
            at.setYaw(spinYaw);
            entity.teleport(at);
            fx.cyclone(at, t, spinYaw, SPIN_RADIUS, point("blade_r"), point("blade_l"));
            // The ring is the real hit edge; the rim inside fills toward it as the clock.
            boolean strobe = SPIN_WINDUP - spinPhase < 6;
            fx.halo("spin", at, SPIN_RADIUS, strobe ? WardenFx.WHITE_TONE : WardenFx.CRIMSON_TONE);
            fx.rim("spinFill", at, 1.2 + t * (SPIN_RADIUS - 1.2), WardenFx.AZURE_TONE);
            if (spinPhase % 7 == 0) {
                world.playSound(at, Sound.BLOCK_NOTE_BLOCK_BASS, 0.9f, 0.5f + (float) t * 1.2f);
            }
            if (spinPhase == SPIN_WINDUP) {
                world.playSound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.9f, 0.55f);
                world.playSound(at, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.0f, 0.7f);
                world.playSound(at, Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, 0.5f);
                fx.haloOff("spinFill");
            }
            return;
        }
        int active = spinPhase - SPIN_WINDUP;
        if (active <= SPIN_ACTIVE) {
            spinYaw += 5.1f;
            // The cyclone walks after the nearest player and drags everyone in: circling him no longer helps,
            // only running straight out does.
            Player prey = nearest(entity, 24);
            if (prey != null) {
                Vector to = prey.getLocation().toVector().subtract(at.toVector()).setY(0);
                if (to.lengthSquared() > 1.0) {
                    at.add(to.normalize().multiply(SPIN_DRIFT));
                }
            }
            at.setYaw(spinYaw);
            entity.setVelocity(new Vector(0, 0, 0));
            Location step = at.clone();
            instance.runInternalTeleport(() -> {
                if (entity.isValid()) {
                    entity.teleport(step);
                }
            });
            fx.cyclone(at, 1.0, spinYaw, SPIN_RADIUS, point("blade_r"), point("blade_l"));
            fx.halo("spin", at, SPIN_RADIUS, WardenFx.CRIMSON_TONE);
            if (active % 4 == 0) {
                pullIn(entity, at);
            }
            if (active % 9 == 0) {
                world.playSound(at, Sound.BLOCK_GRINDSTONE_USE, 1.0f, 0.7f);
            }
            if (active == SPIN_ACTIVE) {
                world.playSound(at, Sound.ENTITY_IRON_GOLEM_REPAIR, 0.9f, 0.6f);
                fx.cycloneRelease(at, SPIN_RADIUS);
                fx.haloOff("spin");
                blowOut(at, SPIN_RADIUS + 4.0, 1.3, 0.55);
            }
            if (active % 5 == 0) {
                hitAround(entity, SPIN_RADIUS, 280);
                world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 0.65f);
            }
            return;
        }
        spinPhase = -1;
        spinCd = SPIN_COOLDOWN;
        if (entity instanceof Mob mob) {
            mob.setAI(true);
        }
        daze(entity, DAZE_AFTER_SPIN);
    }

    /** Reeling: he stands, stars circle his helm, and charged hits get the opening bonus. */
    private void daze(LivingEntity entity, int ticks) {
        dazedTicks = ticks;
        pose("stagger", Math.min(12, ticks));
        Openings.open(entity, ticks);
        fx.dazed(entity.getLocation().add(0, entity.getHeight() + 0.6, 0), ticks);
    }

    /** No damage: the blast throws everyone near him outward and off their feet. */
    private void blowOut(Location centre, double radius, double push, double lift) {
        for (Player player : centre.getWorld().getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            Vector away = player.getLocation().toVector().subtract(centre.toVector()).setY(0);
            double d = away.length();
            if (d > radius || Math.abs(player.getLocation().getY() - centre.getY()) > 4.0) {
                continue;
            }
            away = d < 0.01 ? new Vector(1, 0, 0) : away.multiply(1.0 / d);
            double fall = 1.0 - 0.5 * d / radius;
            player.setVelocity(away.multiply(push * fall).setY(lift * fall));
        }
    }

    private void pullIn(LivingEntity entity, Location eye) {
        double r2 = SPIN_PULL * SPIN_PULL;
        for (Player player : entity.getWorld().getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            Vector to = eye.toVector().subtract(player.getLocation().toVector()).setY(0);
            double d2 = to.lengthSquared();
            if (d2 > r2 || d2 < 4.0) {
                continue;
            }
            player.setVelocity(player.getVelocity().add(to.normalize().multiply(0.22)));
        }
    }

    /**
     * The judgment. His left arm goes back and whips up and the crimson blade leaves its fist for the sky; it
     * hangs point down over the ground he is judging and follows it, while his empty hand stays raised and the
     * azure blade points there. Then the ground holds still, the blade sinks and shakes, his hand comes down and
     * the blade with it: it stands in the middle of its blast. It tears out of the ground and flies back into his
     * fist while he reels.
     */
    private void beginBeam(LivingEntity entity, int idx) {
        beamPhase = 0;
        beamTick = 0;
        beamTarget = null;
        beamCast = false;
        cancelSmash();
        pose("cast", CAST_TICKS);
        Player first = nearest(entity, 36);
        beamFocus = first != null
                ? ground(first.getLocation())
                : ground(entity.getLocation().clone().add(entity.getLocation().getDirection().multiply(6)));
        if (entity instanceof Mob mob) {
            mob.setAI(false);
        }
        World world = entity.getWorld();
        world.playSound(entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.35f);
        world.playSound(entity.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 1.1f);
        if (idx <= 2) {
            shout(switch (idx) {
                case 0 -> "&4&lPathwarden&7 casts his &ccrimson blade&7 at the sky.";
                case 1 -> "&4&lPathwarden&7: &fNone pass unweighed.";
                default -> "&4&lPathwarden&7: &fThen I judge you all.";
            });
        }
    }

    /** The crimson blade leaves his left fist: from here on that hand is empty until the blade is back in it. */
    private void castBlade() {
        beamCast = true;
        Location hand = point("hand_l");
        Location tip = point("blade_l");
        if (hand == null || tip == null) {
            return;
        }
        fx.judgmentCast(hand, tip, beamFocus);
        bladeShown("l", false);
    }

    /** He turns, slowly, to the ground he is judging: his azure blade points at it. */
    private void faceFocus(LivingEntity entity) {
        Location at = entity.getLocation();
        Vector to = beamFocus.toVector().subtract(at.toVector()).setY(0);
        if (to.lengthSquared() < 4.0) {
            return;
        }
        Location look = at.clone();
        look.setDirection(to);
        float delta = (look.getYaw() - at.getYaw()) % 360f;
        if (delta > 180f) {
            delta -= 360f;
        } else if (delta < -180f) {
            delta += 360f;
        }
        entity.setRotation(at.getYaw() + Math.max(-3.5f, Math.min(3.5f, delta)), 0f);
    }

    private void tickBeam(LivingEntity entity) {
        beamTick++;
        World world = entity.getWorld();
        if (beamPhase == 0) {
            if (!beamCast && beamTick >= CAST_RELEASE) {
                castBlade();
            }
            if (beamTick % 10 == 0 || beamTarget == null) {
                Player pick = pickBeamCandidate(entity, 36);
                if (pick != null && (beamTarget == null || ThreadLocalRandomLike.chance(0.4))) {
                    beamTarget = pick.getUniqueId();
                }
            }
            Player locked = resolveTarget(entity.getWorld());
            Location want = locked != null ? ground(predict(entity, locked, BEAM_LEAD)) : beamFocus;
            beamFocus = lerp(beamFocus, want, 0.16);
            faceFocus(entity);
            drawDangerZone(beamFocus, WardenFx.AZURE_TONE);
            fx.judgmentHover(beamFocus, 0);
            if (beamTick >= BEAM_SEEK) {
                beamPhase = 1;
                beamTick = 0;
                if (locked == null) {
                    locked = nearest(entity, 36);
                }
                if (locked != null) {
                    beamTarget = locked.getUniqueId();
                    beamFocus = ground(locked.getLocation());
                }
                world.playSound(beamFocus, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.1f, 0.7f);
                for (Player player : world.getPlayers()) {
                    if (vulnerable(player) && player.getLocation().distanceSquared(beamFocus) <= (zoneR() + 1.5) * (zoneR() + 1.5)) {
                        ActionBarLane.show(player, TextUtil.component(de.aetherion.core.api.AetherServices.german(player)
                                ? "&4Urteil &7· raus aus dem Kreis"
                                : "&4Judgment &7· get out of the circle"));
                    }
                }
            }
            return;
        }
        if (beamPhase == 1) {
            // The ground holds still: leave the circle or take the blade.
            double t = beamTick / (double) BEAM_LOCK;
            boolean firing = BEAM_LOCK - beamTick < 6;
            drawDangerZone(beamFocus, firing && beamTick % 2 == 0 ? WardenFx.WHITE_TONE : WardenFx.CRIMSON_TONE);
            if (beamTick < BEAM_LOCK - BEAM_FALL) {
                fx.judgmentHover(beamFocus, t);
            }
            if (beamTick == BEAM_LOCK - BEAM_FALL) {
                // his hand comes down, and the blade with it
                pose("condemn", 12);
                fx.judgmentFall(beamFocus, BEAM_FALL);
            }
            if (beamTick % 3 == 0) {
                world.playSound(beamFocus, Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, (float) (0.7 + t));
            }
            if (beamTick == BEAM_LOCK - 6) {
                world.playSound(beamFocus, Sound.BLOCK_BEACON_POWER_SELECT, 2.0f, 1.6f);
                world.playSound(beamFocus, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 2.0f, 0.6f);
            }
            if (beamTick >= BEAM_LOCK) {
                beamPhase = 2;
                beamTick = 0;
                fx.haloOff("zone");
                world.playSound(beamFocus, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.25f, 0.55f);
                world.playSound(beamFocus, Sound.ENTITY_GENERIC_EXPLODE, 0.95f, 0.55f);
                world.playSound(beamFocus, Sound.ITEM_TRIDENT_HIT_GROUND, 2.0f, 0.5f);
            }
            return;
        }
        if (beamPhase == 2) {
            // the blade stands in the ground it judged
            if (beamTick == 1) {
                fireNuke(entity);
            }
            fx.judgmentSmoulder(beamFocus);
            if (beamTick >= BEAM_FIRE) {
                beamPhase = -1;
                beamTick = 0;
                beamCast = false;
                // ... and comes back to his hand while he reels
                fx.judgmentReturn(() -> point("hand_l"), () -> point("blade_l"), () -> {
                    bladeShown("l", true);
                    if (body != null && !isDying()) {
                        body.flash(4);
                    }
                });
                if (entity instanceof Mob mob) {
                    mob.setAI(true);
                }
                daze(entity, DAZE_AFTER_BEAM);
            }
        }
    }

    private void fireNuke(LivingEntity entity) {
        World world = entity.getWorld();
        double blast = blastR();
        fx.judgment(beamFocus, blast);
        if (lastStand()) {
            // midnight: the blade comes down with twice the weight; a second ring of each colour runs out
            Location low = beamFocus.clone().add(0, 0.1, 0);
            Vfx.wave(low, CRIMSON, blast + 6.0, 16);
            Vfx.wave(low.clone().add(0, 0.05, 0), AZURE, blast + 10.0, 20);
            world.playSound(beamFocus, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2.0f, 0.45f);
            world.playSound(beamFocus, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.6f);
        }
        boolean hitAnyone = false;
        double r2 = blast * blast;
        for (Player player : world.getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            if (player.getLocation().distanceSquared(beamFocus) > r2) {
                continue;
            }
            hitAnyone = true;
            BossHits.crush(player, entity, lastStand() ? 210 : 140);
            Vector away = player.getLocation().toVector().subtract(beamFocus.toVector());
            if (away.lengthSquared() < 0.01) {
                away = new Vector(0, 1, 0);
            } else {
                away.normalize();
            }
            away.multiply(2.35).setY(1.15);
            player.setVelocity(away);
            player.addPotionEffect(new PotionEffect(slowness(), 55, 2, false, false, true));
            world.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.95f, 0.55f);
        }
        // the shock rolls on past the blast: no damage, but nobody near keeps their footing
        for (Player player : world.getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            double d = player.getLocation().distance(beamFocus);
            if (d <= blast || d > blast + 9.0) {
                continue;
            }
            Vector away = player.getLocation().toVector().subtract(beamFocus.toVector()).setY(0);
            if (away.lengthSquared() > 0.01) {
                player.setVelocity(away.normalize().multiply(0.75).setY(0.35));
            }
        }
        if (!hitAnyone) {
            world.playSound(beamFocus, Sound.BLOCK_ANVIL_LAND, 1.1f, 0.7f);
            shout("&7Judgment &fmisses&7: the path holds.");
        }
    }

    /**
     * His end. He reels and his two swords leave his fists; they swing out and up, away from him, and turn their
     * points on him. They close in over his crown, one over each shoulder, and he reaches up for them with empty
     * hands. They shake with what they hold back, lightning between their points, and come down: the blades cross
     * in his neck and the helm is gone. They tear out of him to both sides and drive into the path left and right
     * of him, and between his own two swords he sinks to his knees and bursts into light. When the gate
     * unlatches, the path takes the swords.
     */
    private boolean tickDeath() {
        deathTicks++;
        LivingEntity entity = instance.getEntity();
        World world = deathFocus.getWorld();
        if (world == null || deathAzure == null || deathCrimson == null) {
            return endDeath(entity);
        }
        Location strike = strikePoint();
        Location gripAzure = deathAzure.grip();
        Location gripCrimson = deathCrimson.grip();

        // 0-14: he reels; the swords hang where he held them and his hands come away from them
        if (deathTicks < 15) {
            double form = deathTicks / 14.0;
            bladeAzure = deathAzureStart.clone().add(0, form * 0.6, 0);
            bladeCrimson = deathCrimsonStart.clone().add(0, form * 0.6, 0);
            swords(deathAzureHilt, deathCrimsonHilt, 2);
            if (deathTicks == 1 || deathTicks == 8) {
                world.playSound(deathFocus, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.55f + deathTicks * 0.04f);
                world.playSound(deathFocus, Sound.ITEM_TRIDENT_RETURN, 0.9f, 1.4f);
            }
            return false;
        }

        // 15-40: they swing out and up, away from him, and turn their points on him
        if (deathTicks < 41) {
            double u = smooth((deathTicks - 15) / 25.0);
            bladeAzure = deathAzureStart.clone().add(0, 0.6, 0).add(deathAzureVel.clone().multiply(3.4 * u));
            bladeCrimson = deathCrimsonStart.clone().add(0, 0.6, 0).add(deathCrimsonVel.clone().multiply(3.4 * u));
            swords(turn(deathAzureHilt, toward(bladeAzure, strike).multiply(-1), u),
                    turn(deathCrimsonHilt, toward(bladeCrimson, strike).multiply(-1), u), 2);
            fx.wake(deathAzure, gripAzure);
            fx.wake(deathCrimson, gripCrimson);
            if (deathTicks % 6 == 0) {
                world.playSound(bladeAzure, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.55f, 0.4f);
                world.playSound(bladeCrimson, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.55f, 0.55f);
            }
            return false;
        }

        // 41-72: they close in over his crown, one over each shoulder, both points on his neck; he reaches for them
        if (deathTicks < 73) {
            if (deathTicks == 41) {
                deathAzureHold = bladeAzure.clone();
                deathCrimsonHold = bladeCrimson.clone();
            }
            if (deathTicks == 45) {
                pose("lastgrasp", 16);
                world.playSound(deathFocus, Sound.ENTITY_IRON_GOLEM_HURT, 1.4f, 0.4f);
            }
            double t = (deathTicks - 41) / 31.0;
            bladeAzure = lerp(deathAzureHold, deathAim(true), easeOut(t));
            bladeCrimson = lerp(deathCrimsonHold, deathAim(false), easeOut(t));
            swords(toward(bladeAzure, strike).multiply(-1), toward(bladeCrimson, strike).multiply(-1), 2);
            fx.wake(deathAzure, gripAzure);
            fx.wake(deathCrimson, gripCrimson);
            if (deathTicks % 8 == 0) {
                world.playSound(strike, Sound.BLOCK_BEACON_AMBIENT, 0.7f, 0.6f + (float) t);
            }
            fx.halo("death", deathFocus, 2.2 + t * 2.5, WardenFx.CRIMSON_TONE);
            return false;
        }

        Location aimAzure = deathAim(true);
        Location aimCrimson = deathAim(false);
        Vector downAzure = toward(aimAzure, strike);
        Vector downCrimson = toward(aimCrimson, strike);

        // 73-88: they draw back for the stroke and shake with what they hold; it arcs between their points
        if (deathTicks < 89) {
            double back = DEATH_DRAW * (deathTicks - 72) / 16.0;
            double shake = Math.sin(deathTicks * 0.9) * 0.06;
            bladeAzure = aimAzure.add(downAzure.clone().multiply(-back + shake));
            bladeCrimson = aimCrimson.add(downCrimson.clone().multiply(-back - shake));
            swords(downAzure.clone().multiply(-1), downCrimson.clone().multiply(-1), 1);
            fx.strain(deathAzure, deathCrimson, (deathTicks - 73) / 15.0);
            boolean last = deathTicks >= 83 && deathTicks % 2 == 0;
            fx.halo("death", deathFocus, 4.7, last ? WardenFx.WHITE_TONE : WardenFx.CRIMSON_TONE);
            if (deathTicks % 3 == 0) {
                world.playSound(strike, Sound.BLOCK_NOTE_BLOCK_PLING, 0.45f, 1.6f);
                world.playSound(strike, Sound.BLOCK_RESPAWN_ANCHOR_AMBIENT, 0.5f, 1.8f);
            }
            if (deathTicks == 88) {
                world.playSound(strike, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.35f, 0.45f);
                world.playSound(strike, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.85f, 0.7f);
            }
            return false;
        }

        // 89-102: the cut. Both blades come down through his neck and cross there, four blocks of each beyond it
        if (deathTicks < 103) {
            if (deathTicks == 89) {
                fx.haloOff("death");
            }
            double through = -DEATH_DRAW + (aimAzure.distance(strike) + 4.0 + DEATH_DRAW) * easeIn((deathTicks - 89) / 11.0);
            bladeAzure = aimAzure.add(downAzure.clone().multiply(through));
            bladeCrimson = aimCrimson.add(downCrimson.clone().multiply(through));
            swords(downAzure.clone().multiply(-1), downCrimson.clone().multiply(-1), 1);
            fx.wake(deathAzure, gripAzure);
            fx.wake(deathCrimson, gripCrimson);
            if (deathTicks == 100) {
                guillotineImpact(world, strike);
                decapitate(world, entity, strike);
            }
            return false;
        }

        // 103-135: the swords tear out of him to both sides and drive into the path, one left, one right of him;
        // between them he staggers and drops to his knees
        if (deathTicks < SHATTER_TICK) {
            if (deathTicks == 103) {
                cutAzure = bladeAzure.clone();
                cutCrimson = bladeCrimson.clone();
                world.playSound(strike, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.4f);
                ironBurst(world, strike);
            }
            if (deathTicks <= 107 && cutAzure != null) {
                // out of his shoulders, each to its own side, in one sweep (it used to jump there in one tick)
                double k = easeOut((deathTicks - 102) / 5.0);
                Location sideAzure = before(strike, -6.0, 0.6).add(0, 1.5, 0);
                Location sideCrimson = before(strike, 6.0, 0.6).add(0, 1.5, 0);
                bladeAzure = lerp(cutAzure, sideAzure, k);
                bladeCrimson = lerp(cutCrimson, sideCrimson, k);
                swords(turn(downAzure.clone().multiply(-1),
                                toward(strike, sideAzure).add(new Vector(0, 0.8, 0)).normalize(), k),
                        turn(downCrimson.clone().multiply(-1),
                                toward(strike, sideCrimson).add(new Vector(0, 0.8, 0)).normalize(), k), 1);
            }
            if (deathTicks == 107) {
                fx.swordPlant(deathAzure, before(deathFocus, -6.5, 1.5), 9.0, 5, 3, null);
                fx.swordPlant(deathCrimson, before(deathFocus, 6.5, 1.5), 9.0, 5, 3, null);
            }
            if (deathTicks < 107) {
                fx.wake(deathAzure, gripAzure);
                fx.wake(deathCrimson, gripCrimson);
            }
            double t = (deathTicks - 103) / (double) (SHATTER_TICK - 103);
            deathSink = SINK_DEPTH * easeIn(t);
            aftermath(world, strikePoint());
            collapse(world, entity, t);
            return false;
        }

        // 136: what is left of him bursts into light
        if (deathTicks == SHATTER_TICK) {
            shatter(world, entity);
            return false;
        }

        // 137-end: the light settles between his two swords, then the gate he guarded unlatches and the path takes them
        if (deathTicks < DEATH_TICKS) {
            settle(world, (deathTicks - SHATTER_TICK) / (double) (DEATH_TICKS - SHATTER_TICK));
            if (deathTicks == PATH_OPEN_TICK) {
                pathOpens(world);
            }
            return false;
        }
        return endDeath(entity);
    }

    /** Nothing of him is left: no sword, no body, no sky of his. */
    private boolean endDeath(LivingEntity entity) {
        clearProps();
        sky.clear();
        dropBody();
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
        return true;
    }

    private void slowCrawl(LivingEntity entity) {
        Player target = nearest(entity, 30);
        if (target == null) {
            return;
        }
        Vector to = target.getLocation().toVector().subtract(entity.getLocation().toVector());
        to.setY(0);
        double distSq = to.lengthSquared();
        if (distSq < 0.01) {
            return;
        }
        to.normalize();
        Location look = entity.getLocation().clone();
        look.setDirection(to);
        // Giants have no pathfinding AI — crawl by teleport so he actually moves.
        if (distSq > 9.0) {
            Location next = entity.getLocation().clone().add(to.clone().multiply(0.11));
            next.setYaw(look.getYaw());
            next.setPitch(0f);
            instance.runInternalTeleport(() -> {
                if (entity.isValid()) {
                    entity.teleport(next);
                }
            });
        } else {
            entity.setRotation(look.getYaw(), 0f);
        }
        if (smashCd > 0 && smashCd <= SMASH_TELL) {
            smashTell(entity);
        }
        if (smashCd <= 0) {
            smashCd = 28;
            hitAround(entity, SMASH_RADIUS, 420);
            smashImpact(entity);
            entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.45f);
            entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 0.85f, 0.55f);
        }
        if (entity instanceof Mob mob) {
            mob.setTarget(target);
            mob.setAI(false);
            mob.setAware(true);
        }
    }

    /**
     * He turns the azure blade over in his fist and lifts it, point down: the ring of the blow lies on the floor,
     * a rim fills toward it as its clock, and it goes white on the last beat. Three ticks before the blow he
     * starts down, so the point is in the floor on the tick it hits.
     */
    private void smashTell(LivingEntity entity) {
        World world = entity.getWorld();
        Location at = entity.getLocation();
        boolean last = smashCd <= 2;
        double t = 1.0 - (smashCd - 1) / (double) SMASH_TELL;
        fx.halo("smash", at, SMASH_RADIUS, last ? WardenFx.WHITE_TONE : WardenFx.CRIMSON_TONE);
        fx.rim("smashFill", at, 0.8 + t * (SMASH_RADIUS - 0.8), WardenFx.AZURE_TONE);
        if (smashCd == SMASH_TELL) {
            pose("poise", SMASH_TELL - SMASH_FALL);
            world.playSound(at, Sound.ITEM_ARMOR_EQUIP_IRON, 1.1f, 0.5f);
            world.playSound(at, Sound.BLOCK_GRINDSTONE_USE, 0.6f, 0.55f);
            world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
        }
        if (smashCd == SMASH_FALL) {
            pose("ram", Math.round(SMASH_FALL / 0.3f));
            world.playSound(at, Sound.ITEM_TRIDENT_THROW, 1.2f, 0.5f);
        }
    }

    /** Another move starts while the smash was being announced: it is announced again, whole, afterwards. */
    private void cancelSmash() {
        if (smashCd > 0 && smashCd <= SMASH_TELL) {
            smashCd = SMASH_TELL + 1;
            fx.haloOff("smash");
            fx.haloOff("smashFill");
        }
    }

    private void smashImpact(LivingEntity entity) {
        Location at = entity.getLocation();
        fx.haloOff("smash");
        fx.haloOff("smashFill");
        // the floor breaks where the point of his blade really is
        Location tip = point("blade_r");
        fx.smash(at, SMASH_RADIUS, tip != null ? tip : before(at, -0.9, 3.5));
        entity.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.6f);
        entity.getWorld().playSound(at, Sound.ITEM_TRIDENT_HIT_GROUND, 1.4f, 0.5f);
    }

    private void dressIronGate(LivingEntity entity) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }
        equipment.setHelmet(trimmed(Material.IRON_HELMET, TrimMaterial.LAPIS, TrimPattern.SENTRY));
        equipment.setChestplate(trimmed(Material.IRON_CHESTPLATE, TrimMaterial.REDSTONE, TrimPattern.SILENCE));
        equipment.setLeggings(trimmed(Material.IRON_LEGGINGS, TrimMaterial.LAPIS, TrimPattern.DUNE));
        equipment.setBoots(trimmed(Material.IRON_BOOTS, TrimMaterial.REDSTONE, TrimPattern.SENTRY));
        // What the giant under the body wears and holds is never seen (the body hides it); it is only what the
        // old dressed giant shows when bodies are switched off.
        equipment.setItemInMainHand(glinted(Material.DIAMOND_SWORD));
        equipment.setItemInOffHand(glinted(Material.NETHERITE_SWORD));
        equipment.setHelmetDropChance(0f);
        equipment.setChestplateDropChance(0f);
        equipment.setLeggingsDropChance(0f);
        equipment.setBootsDropChance(0f);
        equipment.setItemInMainHandDropChance(0f);
        equipment.setItemInOffHandDropChance(0f);
    }

    private static ItemStack glinted(Material material) {
        ItemStack stack = new ItemStack(material);
        stack.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING, 1);
        org.bukkit.inventory.meta.ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static ItemStack trimmed(Material material, TrimMaterial trimMaterial, TrimPattern pattern) {
        ItemStack stack = new ItemStack(material);
        if (stack.getItemMeta() instanceof ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(trimMaterial, pattern));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private void clearHands(LivingEntity entity) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }
        equipment.setItemInMainHand(new ItemStack(Material.AIR));
        equipment.setItemInOffHand(new ItemStack(Material.AIR));
    }

    private Location strikePoint() {
        return deathFocus.clone().add(0, 8.8 - deathSink, 0);
    }

    /**
     * Where his end starts when there is no modelled body to read it from (his fists), and the way each sword
     * leaves him: out to its own side and up.
     */
    private void initDeathBlades(Location origin) {
        double rad = Math.toRadians(origin.getYaw());
        Vector right = new Vector(-Math.cos(rad), 0, -Math.sin(rad));
        Vector left = right.clone().multiply(-1);
        Vector forward = new Vector(-Math.sin(rad), 0, Math.cos(rad));
        deathAzureStart = origin.clone().add(0, 5.4, 0).add(right.clone().multiply(3.6)).add(forward.clone().multiply(1.2));
        deathCrimsonStart = origin.clone().add(0, 5.4, 0).add(left.clone().multiply(3.6)).add(forward.clone().multiply(1.2));
        deathAzureHilt = new Vector(0, 1, 0);
        deathCrimsonHilt = new Vector(0, 1, 0);
        deathAzureVel = right.clone().multiply(1.45).add(new Vector(0, 1.35, 0)).add(forward.clone().multiply(0.25));
        deathCrimsonVel = left.clone().multiply(1.45).add(new Vector(0, 1.3, 0)).add(forward.clone().multiply(-0.25));
        bladeAzure = deathAzureStart.clone();
        bladeCrimson = deathCrimsonStart.clone();
    }

    /** Where a sword hangs over his shoulder before the cut: its point is aimed at his neck from there. */
    private Location deathAim(boolean azure) {
        return before(strikePoint(), azure ? -2.6 : 2.6, 0).add(0, 3.4, 0);
    }

    /** Puts his two swords where this tick of his end has their points, hilts along the given directions. */
    private void swords(Vector azureHilt, Vector crimsonHilt, int glide) {
        if (deathAzure != null) {
            deathAzure.set(bladeAzure, azureHilt, WardenFx.SWORD, glide);
        }
        if (deathCrimson != null) {
            deathCrimson.set(bladeCrimson, crimsonHilt, WardenFx.SWORD, glide);
        }
    }

    private static Vector toward(Location from, Location to) {
        Vector dir = to.toVector().subtract(from.toVector());
        if (dir.lengthSquared() < 1.0e-4) {
            return new Vector(0, -1, 0);
        }
        return dir.normalize();
    }

    /** A direction on the way from {@code from} to {@code to}. */
    private static Vector turn(Vector from, Vector to, double u) {
        Vector mixed = from.clone().multiply(1.0 - u).add(to.clone().multiply(u));
        return mixed.lengthSquared() < 1.0e-4 ? to.clone() : mixed.normalize();
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double easeOut(double t) {
        t = Math.max(0, Math.min(1, t));
        return 1.0 - Math.pow(1.0 - t, 3.0);
    }

    private static double easeIn(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * t;
    }

    private void guillotineImpact(World world, Location strike) {
        world.playSound(strike, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.5f, 0.35f);
        world.playSound(strike, Sound.ENTITY_WITHER_BREAK_BLOCK, 1.15f, 0.5f);
        world.playSound(strike, Sound.ENTITY_GENERIC_EXPLODE, 1.05f, 0.55f);
        world.playSound(strike, Sound.ITEM_TRIDENT_THUNDER, 1.0f, 0.75f);
        world.playSound(strike, Sound.BLOCK_ANVIL_LAND, 1.4f, 1.4f);
        fx.cut(strike);
        ironBurst(world, strike);
    }

    /** The cut takes his helm: it bursts into iron shards, and the light in his eyes is gone with it. */
    private void decapitate(World world, LivingEntity entity, Location strike) {
        if (entity != null && entity.isValid()) {
            EntityEquipment equipment = entity.getEquipment();
            if (equipment != null) {
                equipment.setHelmet(null);
            }
        }
        if (body != null) {
            body.hide("head", true);
            body.hide("eyes", true);
            body.hurt();
        }
        Location head = strike.clone().add(0, 1.6, 0);
        Vfx.chips(head, Material.IRON_BLOCK.createBlockData(), 26, 1.1);
        Vfx.chips(head, Material.LAPIS_BLOCK.createBlockData(), 8, 1.0);
        fx.shards(head, 32, 0.8);
        world.playSound(head, Sound.ENTITY_ITEM_BREAK, 1.4f, 0.5f);
        world.playSound(head, Sound.BLOCK_ANVIL_BREAK, 1.1f, 0.6f);
        Vfx.wave(deathFocus.clone().add(0, 0.2, 0), WHITE, 8.5, 16);
    }

    /** The headless body sways and sinks to its knees between his two swords; the path breaks under him. */
    private void collapse(World world, LivingEntity entity, double t) {
        if (body != null && deathTicks == 103) {
            body.play("death", SHATTER_TICK - 103 - 4);
        }
        if (entity != null && entity.isValid()) {
            // the modelled body drops to its knees by itself; only the old dressed giant is sunk into the floor
            Location at = deathFocus.clone().add(0, body != null ? 0.0 : -0.05 - deathSink, 0);
            at.setYaw(deathFocus.getYaw() + (float) (Math.sin(deathTicks * 0.9) * 6.0 * (1.0 - t)));
            at.setPitch(0f);
            instance.runInternalTeleport(() -> {
                if (entity.isValid()) {
                    entity.teleport(at);
                }
            });
        }
        Location floor = deathFocus.clone().add(0, 0.3, 0);
        org.bukkit.block.data.BlockData ground = floorBlock();
        java.util.concurrent.ThreadLocalRandom rng = java.util.concurrent.ThreadLocalRandom.current();
        if (deathTicks % 3 == 0) {
            Vfx.chips(floor.clone().add(rng.nextDouble(-2.6, 2.6), 0, rng.nextDouble(-2.6, 2.6)), ground, 5, 0.5);
        }
        if (deathTicks % 8 == 0) {
            Vfx.mist(floor.clone().add(rng.nextDouble(-2.0, 2.0), 0.4, rng.nextDouble(-2.0, 2.0)), Vfx.ASH, 2.4,
                    new Vector(0, 0.03, 0), 30);
        }
        if (deathTicks % 6 == 0) {
            world.playSound(floor, Sound.BLOCK_DEEPSLATE_BREAK, 1.2f, 0.45f);
            world.playSound(floor, Sound.BLOCK_GRINDSTONE_USE, 0.5f, 0.4f);
        }
        // His knees hit the ground.
        if (deathTicks == SHATTER_TICK - 6) {
            world.playSound(floor, Sound.BLOCK_ANVIL_LAND, 1.4f, 0.45f);
            world.playSound(floor, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1.3f, 0.4f);
            world.playSound(floor, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.5f);
            Vfx.chips(floor, ground, 30, 1.0);
            Vfx.wave(floor, Color.fromRGB(190, 180, 165), 6.5, 14);
        }
    }

    /** What is left of him bursts into azure, crimson and white light; a column rises and his iron rains as shards. */
    private void shatter(World world, LivingEntity entity) {
        Location core = deathFocus.clone().add(0, Math.max(1.5, 5.0 - deathSink), 0);
        if (entity != null && entity.isValid()) {
            EntityEquipment equipment = entity.getEquipment();
            if (equipment != null) {
                equipment.clear();
            }
            de.aetherion.bossengine.body.BossBody.glow(entity, false);
            entity.setInvisible(true);
        }
        if (body != null) {
            body.shatter(14);
        }
        world.playSound(core, Sound.ENTITY_GENERIC_EXPLODE, 1.6f, 0.55f);
        world.playSound(core, Sound.ENTITY_IRON_GOLEM_DEATH, 1.4f, 0.45f);
        world.playSound(core, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.8f);
        world.playSound(core, Sound.BLOCK_BEACON_DEACTIVATE, 1.4f, 0.4f);
        world.playSound(core, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.4f, 0.5f);
        Vfx.burst(core, WHITE, 8.0, 16);
        Vfx.burst(core.clone().add(1.2, 0.8, 0), AZURE, 6.0, 14);
        Vfx.burst(core.clone().add(-1.2, -0.4, 0), CRIMSON, 6.0, 14);
        Vfx.pillar(deathFocus.clone().add(0, 0.1, 0), Color.fromRGB(255, 236, 190), 1.8, 18.0, 30);
        Vfx.wave(deathFocus.clone().add(0, 0.2, 0), AZURE, 10.0, 18);
        Vfx.wave(deathFocus.clone().add(0, 0.25, 0), CRIMSON, 7.0, 16);
        Vfx.motes(core, WHITE, 10, 2.4, new Vector(0, 3.0, 0), 40);
        Vfx.chips(core, Material.IRON_BLOCK.createBlockData(), 30, 1.6);
        fx.shards(core, 48, 0.9);
        net.kyori.adventure.title.Title.Times times = net.kyori.adventure.title.Title.Times.times(
                java.time.Duration.ofMillis(150), java.time.Duration.ofMillis(2600), java.time.Duration.ofMillis(800));
        for (Player player : musicAudience()) {
            HudStage.title(player, de.aetherion.bossengine.util.BossTitlesDe.title(player,
                    "&4PATHWARDEN FALLS", "&7The iron gives way.", times));
        }
    }

    /** Embers of his light drift up from where he knelt, between the two swords that still stand there. */
    private void settle(World world, double t) {
        Location spot = deathFocus.clone().add(0, 0.6, 0);
        if (deathTicks % 3 == 0) {
            Vfx.motes(spot, t < 0.5 ? AZURE : CRIMSON, 3, 1.8, new Vector(0, 1.8, 0), 30);
        }
    }

    private org.bukkit.block.data.BlockData floorBlock() {
        Material type = deathFocus.getBlock().getRelative(org.bukkit.block.BlockFace.DOWN).getType();
        if (type.isAir() || !type.isSolid()) {
            type = Material.STONE;
        }
        return type.createBlockData();
    }

    /** Final beat: the gate he guarded unlatches, and the path takes his swords. */
    private void pathOpens(World world) {
        Location floor = deathFocus.clone().add(0, 0.2, 0);
        world.playSound(floor, Sound.BLOCK_IRON_DOOR_OPEN, 1.4f, 0.5f);
        world.playSound(floor, Sound.BLOCK_BELL_RESONATE, 1.0f, 0.8f);
        world.playSound(floor, Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.3f);
        Vfx.wave(floor, Color.fromRGB(255, 236, 190), 4.2, 18);
        Vfx.pillar(floor, Color.fromRGB(150, 225, 255), 0.9, 7.0, 50);
        Vfx.motes(floor.clone().add(0, 0.6, 0), Color.fromRGB(150, 225, 255), 6, 0.8, new Vector(0, 2.4, 0), 40);
        fx.swordSink(deathAzure, 12);
        fx.swordSink(deathCrimson, 12);
        shout("&8&o…the iron gives way. &7The path is &fopen&7.");
    }

    /** After the cut: what held him together runs out of his neck while he goes down. */
    private void aftermath(World world, Location neck) {
        fx.leak(neck);
        if (deathTicks % 10 == 0) {
            world.playSound(neck, Sound.BLOCK_BEACON_DEACTIVATE, 0.5f, 1.6f);
        }
    }

    /** The ground he judges: one ring with the edge of the blast, azure while it follows, crimson once it holds. */
    private void drawDangerZone(Location center, int tone) {
        fx.halo("zone", center, zoneR(), tone);
    }

    private void hitAround(LivingEntity entity, double radius, double power) {
        World world = entity.getWorld();
        double r2 = radius * radius;
        Location at = entity.getLocation();
        for (Player player : world.getPlayers()) {
            if (!vulnerable(player) || player.getLocation().distanceSquared(at) > r2) {
                continue;
            }
            BossHits.peril(player, entity, power);
            Vector push = player.getLocation().toVector().subtract(at.toVector());
            if (push.lengthSquared() < 0.01) {
                push = new Vector(0, 0.4, 0);
            } else {
                push.normalize().multiply(0.85).setY(0.35);
            }
            player.setVelocity(player.getVelocity().add(push));
        }
    }

    /** Iron and sparks off him where a blade bit: he is a statue, there is no blood in him. */
    private void ironBurst(World world, Location at) {
        Vfx.burst(at, CRIMSON, 2.4, 10);
        Vfx.chips(at, Material.IRON_BLOCK.createBlockData(), 8, 1.4);
        fx.shards(at, 8, 0.5);
        world.playSound(at, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1.2f, 0.5f);
    }

    private Player nearest(LivingEntity entity, double range) {
        Player best = null;
        double bestDist = range * range;
        for (Player player : entity.getWorld().getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            double d = player.getLocation().distanceSquared(entity.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = player;
            }
        }
        return best;
    }

    private Player pickBeamCandidate(LivingEntity entity, double range) {
        List<Player> pool = new ArrayList<>();
        double r2 = range * range;
        for (Player player : entity.getWorld().getPlayers()) {
            if (!vulnerable(player)) {
                continue;
            }
            if (player.getLocation().distanceSquared(entity.getLocation()) <= r2) {
                pool.add(player);
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        return pool.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.size()));
    }

    private Player resolveTarget(World world) {
        if (beamTarget == null) {
            return null;
        }
        Player player = Bukkit.getPlayer(beamTarget);
        return vulnerable(player) ? player : null;
    }

    private static boolean vulnerable(Player player) {
        return player != null
                && player.isValid()
                && !player.isDead()
                && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR;
    }

    private static Location ground(Location loc) {
        Location at = loc.clone();
        at.setY(Math.floor(at.getY()));
        return at;
    }

    private static Location lerp(Location from, Location to, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Location(
                to.getWorld(),
                from.getX() + (to.getX() - from.getX()) * t,
                from.getY() + (to.getY() - from.getY()) * t,
                from.getZ() + (to.getZ() - from.getZ()) * t,
                from.getYaw(),
                from.getPitch()
        );
    }

    private static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return Color.fromRGB(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t)
        );
    }

    private static PotionEffectType slowness() {
        PotionEffectType type = PotionEffectType.getByName("SLOWNESS");
        return type != null ? type : PotionEffectType.getByName("SLOW");
    }

    /** His words on the caption plate, the narration as a note; never the chat. */
    private void shout(String line) {
        Location at = instance.getSpawnLocation();
        if (line.contains("&7: &f")) {
            de.aetherion.bossengine.util.BossSay.spoken(at, 48, line);
        } else {
            de.aetherion.bossengine.util.BossSay.near(at, 48, instance.getTemplate().getDisplayName(), line);
        }
    }

    /** Every attack stops where it is: what it drew is gone, and his crimson blade is in his fist again. */
    private void clearCombatFx() {
        endLeap();
        beamPhase = -1;
        beamCast = false;
        spinPhase = -1;
        rebukeTick = -1;
        dazedTicks = 0;
        pose(null, 0);
        fx.clear();
        bladeShown("l", true);
    }

    private void clearProps() {
        fx.clear();
        bladeAzure = null;
        bladeCrimson = null;
        deathAzureStart = null;
        deathCrimsonStart = null;
        deathAzureVel = null;
        deathCrimsonVel = null;
        deathAzureHold = null;
        deathCrimsonHold = null;
        deathAzure = null;
        deathCrimson = null;
        shrine = null;
        introAzure = null;
        introCrimson = null;
    }

    /** Tiny helper so we don't import ThreadLocalRandom just for one roll. */
    private static final class ThreadLocalRandomLike {
        static boolean chance(double p) {
            return java.util.concurrent.ThreadLocalRandom.current().nextDouble() < p;
        }
    }
}
