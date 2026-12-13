package de.aetherion.items.combat.system;

import de.aetherion.core.AetherKeys;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code /combat dummy}: an iron training golem that fights back on a loop from {@code dummy.pattern}.
 * <ul>
 *   <li>jab: yellow "! PARRY" over its head, single target. Parry it (F) when the mark turns green ("NOW!").</li>
 *   <li>slam: red "!! ROLL" and a ring on the ground at its reach. Cannot be parried; roll when it turns green.</li>
 * </ul>
 * It never moves (no AI), never dies, never kills (its hits stop at 1 HP and never trigger set death
 * saves), drops nothing, and is not saved with the chunk. The name shows the damage dealt to it over the
 * last five seconds. Turning the kit off removes every golem.
 */
final class TrainingDummy {

    private static final int MAX_DUMMIES = 12;
    private static final double MAX_HP = 1024.0;
    private static final int DPS_WINDOW = 100;
    private static final TextColor JAB = TextColor.color(0xFFD24A);
    private static final TextColor SLAM = TextColor.color(0xFF5A4A);
    private static final Particle.DustOptions SLAM_DUST = new Particle.DustOptions(Color.fromRGB(0xFF5A4A), 1.6f);
    private static final Particle.DustOptions SLAM_CORE = new Particle.DustOptions(Color.fromRGB(0xB0201A), 1.1f);
    private static final Color SLAM_COLOR = Color.fromRGB(0xFF5A4A);
    /**
     * The "now" beat (Robb 2026-12-05: the mark was white "gefühlt ne millisekunde", four ticks, less than anyone's
     * reaction time; and yellow to white was no contrast). The mark now flips this many ticks before the blow, long
     * enough to see it and then press: it turns {@link #NOW} green on a dark plate, grows, and names the keys.
     * One signal for both moves and for everything that uses these marks (the crab on Morningbell too):
     * the answer's colour means "get ready", green means "now".
     */
    private static final int SLAM_BEAT = 12;
    private static final int JAB_BEAT = 10;
    static final TextColor NOW = TextColor.color(0x3DFF7A);
    static final Color NOW_PLATE = Color.fromARGB(200, 8, 20, 10);
    /** Extra windup of the straw dummy (ticks): its phases are to be read, not survived. */
    private static final int PUPPET_HOLD = 10;
    /** A roll started this recently when the slam lands counts, through it or out of it (it's a drill). */
    private static final int SLAM_ROLL_GRACE = 14;

    enum Move { JAB, SLAM }

    private final CombatSystem system;
    private final NamespacedKey key;
    private final Map<UUID, Dummy> dummies = new ConcurrentHashMap<>();
    /** Set while a dummy's own hit is being dealt, so the guard can tell a slam from a jab. */
    private Move striking;
    private boolean strikingPuppet;

    TrainingDummy(CombatSystem system) {
        this.system = system;
        this.key = new NamespacedKey(system.plugin(), "training_dummy");
    }

    /* =========================================================
     * SPAWN / REMOVE
     * ========================================================= */

    /** Spawns the owner's golem a few blocks ahead (replacing their old one). Returns false if there is no room. */
    boolean spawn(Player owner) {
        clear(owner);
        return canSpawn() && place(owner, CombatSystem.facing(owner));
    }

    /**
     * Sergeant Vex's drill: the owner usually faces the NPC who sent them, so the golem goes beside them
     * first, then behind, then ahead. False when there is no open ground or the spawn was refused.
     */
    boolean spawnNear(Player owner) {
        clear(owner);
        if (!canSpawn()) {
            return false;
        }
        Vector ahead = CombatSystem.facing(owner);
        Vector side = new Vector(-ahead.getZ(), 0.0, ahead.getX());
        for (Vector dir : List.of(side, side.clone().multiply(-1), ahead.clone().multiply(-1), ahead)) {
            if (place(owner, dir)) {
                return true;
            }
        }
        return false;
    }

    /** A lesson's golem on a spot of its own, turned toward the owner. False when the spawn was refused. */
    boolean spawnAt(Player owner, Location at) {
        return spawnAt(owner, at, false);
    }

    /** As {@link #spawnAt(Player, Location)}; {@code puppet} = it wears the straw dummy ({@link DummyPuppet}). */
    boolean spawnAt(Player owner, Location at, boolean puppet) {
        clear(owner);
        if (!canSpawn() || at == null || at.getWorld() != owner.getWorld()) {
            return false;
        }
        Location spot = clearOf(at.clone(), owner);
        Location you = owner.getLocation();
        spot.setYaw((float) Math.toDegrees(Math.atan2(-(you.getX() - spot.getX()), you.getZ() - spot.getZ())));
        spot.setPitch(0.0f);
        return stand(owner, spot, puppet);
    }

    /**
     * Two players' dummies on one spot stood inside each other (Robb 2026-12-04, Hilde's ring). The spot is kept
     * when it is free, else the first free place on a ring round it.
     */
    private Location clearOf(Location spot, Player owner) {
        if (free(spot, owner)) {
            return spot;
        }
        for (double radius : new double[] {2.2, 3.4}) {
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * 2.0 * i / 8.0;
                Location ring = spot.clone().add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
                ring.setY(spot.getY());
                if (ring.getBlock().isPassable() && ring.clone().add(0, 1, 0).getBlock().isPassable()
                        && !ring.clone().add(0, -1, 0).getBlock().isPassable() && free(ring, owner)) {
                    return ring;
                }
            }
        }
        return spot;
    }

    private boolean free(Location spot, Player owner) {
        for (Dummy dummy : dummies.values()) {
            if (!dummy.owner.equals(owner.getUniqueId()) && dummy.golem.isValid() && dummy.golem.getWorld() == spot.getWorld()
                    && dummy.golem.getLocation().distanceSquared(spot) < 1.8 * 1.8) {
                return false;
            }
        }
        return true;
    }

    /**
     * What the owner's golem does from now on: "idle" (nothing), "jab" or "slam" (only that), else the configured
     * pattern. A strike that is winding up right now is dropped. False when they have no golem.
     */
    boolean mode(Player owner, String mode) {
        String only = mode == null ? null : mode.toLowerCase(Locale.ROOT);
        if (only != null && !only.equals("idle") && !only.equals("jab") && !only.equals("slam")) {
            only = null;
        }
        boolean any = false;
        long tick = Bukkit.getCurrentTick();
        for (Dummy dummy : dummies.values()) {
            if (!dummy.owner.equals(owner.getUniqueId())) {
                continue;
            }
            any = true;
            if (java.util.Objects.equals(dummy.only, only)) {
                continue;
            }
            dummy.only = only;
            dummy.move = null;
            dummy.clearMarker();
            dummy.nextAt = tick + 40;
            if (dummy.puppet != null) {
                dummy.puppet.rest(tick);
            }
        }
        return any;
    }

    /** True while the owner's golem stands within {@code range} blocks of them. */
    boolean hasNear(Player owner, double range) {
        for (Dummy dummy : dummies.values()) {
            if (dummy.owner.equals(owner.getUniqueId()) && dummy.golem.isValid()
                    && dummy.golem.getWorld() == owner.getWorld()
                    && dummy.golem.getLocation().distanceSquared(owner.getLocation()) <= range * range) {
                return true;
            }
        }
        return false;
    }

    private boolean canSpawn() {
        return system.config().enabled && dummies.size() < MAX_DUMMIES;
    }

    /** One golem {@code 2..3} blocks from the owner along {@code facing}, turned toward them. */
    private boolean place(Player owner, Vector facing) {
        double room = Mobility.safeReach(owner, facing, 3.0);
        if (room < 2.0) {
            return false;
        }
        Location at = owner.getLocation().add(facing.clone().multiply(room));
        at.setYaw((float) Math.toDegrees(Math.atan2(facing.getX(), -facing.getZ())));
        at.setPitch(0.0f);
        return stand(owner, at, false);
    }

    private boolean stand(Player owner, Location at, boolean puppet) {
        String name = puppet ? CombatSystem.t(owner, "Training Dummy", "Übungspuppe")
                : CombatSystem.t(owner, "Training Golem", "Übungsgolem");
        IronGolem golem = owner.getWorld().spawn(at, IronGolem.class, spawned -> {
            spawned.setAI(false);
            spawned.setPersistent(false);
            spawned.setRemoveWhenFarAway(false);
            spawned.setPlayerCreated(true);
            spawned.setCanPickupItems(false);
            spawned.customName(Component.text(name, NamedTextColor.GOLD));
            spawned.setCustomNameVisible(true);
            spawned.addScoreboardTag("aetherion_training_dummy");
            spawned.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            AttributeInstance health = spawned.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(MAX_HP);
            }
            spawned.setHealth(MAX_HP);
            if (puppet) {
                // the golem only takes the hits; what is seen and heard is the straw dummy
                spawned.setInvisible(true);
                spawned.setSilent(true);
            }
        });
        if (!golem.isValid()) {
            // A protection plugin cancelled the spawn: nothing stands there.
            golem.remove();
            return false;
        }
        World world = golem.getWorld();
        world.playSound(at, puppet ? Sound.BLOCK_WOOD_PLACE : Sound.ENTITY_IRON_GOLEM_REPAIR, 0.8f, 0.8f);
        de.aetherion.core.api.Vfx.wave(at.clone().add(0, 0.05, 0), Color.fromRGB(0xE7E2D8), 1.8, 10);
        long tick = Bukkit.getCurrentTick();
        Dummy dummy = new Dummy(golem, owner.getUniqueId(), name, tick);
        if (puppet) {
            dummy.puppet = new DummyPuppet(golem.getLocation());
        }
        dummy.nextAt = tick + 30;
        dummies.put(golem.getUniqueId(), dummy);
        return true;
    }

    int clear(Player owner) {
        int removed = 0;
        Iterator<Dummy> it = dummies.values().iterator();
        while (it.hasNext()) {
            Dummy dummy = it.next();
            if (dummy.owner.equals(owner.getUniqueId())) {
                discard(dummy);
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    void removeAll() {
        for (Dummy dummy : dummies.values()) {
            discard(dummy);
        }
        dummies.clear();
    }

    private static void discard(Dummy dummy) {
        dummy.clearMarker();
        if (dummy.puppet != null) {
            dummy.puppet.remove();
            dummy.puppet = null;
        }
        if (dummy.golem.isValid()) {
            dummy.golem.remove();
        }
    }

    boolean isDummy(Entity entity) {
        return entity != null && dummies.containsKey(entity.getUniqueId());
    }

    /** True while a slam is being dealt: the guard lets it through, only a roll avoids it. */
    boolean unparryable() {
        return striking == Move.SLAM;
    }

    /**
     * The straw dummy's jab is landing right now: on the lesson's dummy a guard raised anywhere in the "now" beat
     * counts as the clean parry (a real foe keeps the narrow window).
     */
    boolean lessonJab() {
        return striking == Move.JAB && strikingPuppet;
    }

    /** A perfect parry on a jab: the golem reels, skips its sequence and stays open for a riposte. */
    void parried(Entity entity, long tick) {
        Dummy dummy = dummies.get(entity.getUniqueId());
        if (dummy == null) {
            return;
        }
        dummy.staggerUntil = tick + system.config().staggerTicks;
        dummy.move = null;
        dummy.clearMarker();
        dummy.nextAt = dummy.staggerUntil + 10;
        IronGolem golem = dummy.golem;
        World world = golem.getWorld();
        Location head = golem.getLocation().add(0, golem.getHeight() + 0.2, 0);
        if (dummy.puppet == null) {
            de.aetherion.core.api.Vfx.burst(head, Color.fromRGB(0xFFD24A), 1.2, 8);
        }
        if (dummy.puppet != null) {
            // it stands on a post: it reels on its foot and stays where it is
            dummy.puppet.hit(true, tick);
            return;
        }
        golem.playEffect(EntityEffect.HURT);
        world.playSound(head, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1.0f, 0.7f);
        world.playSound(head, Sound.ENTITY_IRON_GOLEM_REPAIR, 0.6f, 0.6f);
        Vector back = forward(golem).multiply(-0.35).setY(0.15);
        golem.setVelocity(back);
    }

    /* =========================================================
     * TICK
     * ========================================================= */

    void tick(long tick) {
        if (dummies.isEmpty()) {
            return;
        }
        CombatConfig cfg = system.config();
        if (!cfg.enabled) {
            removeAll();
            return;
        }
        Iterator<Dummy> it = dummies.values().iterator();
        while (it.hasNext()) {
            Dummy dummy = it.next();
            Player owner = Bukkit.getPlayer(dummy.owner);
            IronGolem golem = dummy.golem;
            if (!golem.isValid() || owner == null || owner.getWorld() != golem.getWorld()
                    || owner.getLocation().distanceSquared(golem.getLocation()) > 64 * 64
                    || tick - dummy.bornTick > cfg.dummyLifetimeSeconds * 20L) {
                discard(dummy);
                it.remove();
                continue;
            }
            Player focus = focus(golem, owner, cfg.dummyReach + 6.0);
            if (focus != null) {
                face(golem, focus);
            }
            if (dummy.puppet != null) {
                if (!golem.isInvisible()) {
                    // something showed the golem again: only the straw dummy is seen
                    golem.setInvisible(true);
                }
                dummy.puppet.follow(golem.getLocation());
                dummy.puppet.tick(tick);
            }
            if (tick % 10 == 0) {
                rename(dummy, tick);
            }
            if (tick < dummy.staggerUntil) {
                continue;
            }
            if (dummy.move == null) {
                if ("idle".equals(dummy.only)) {
                    // a lesson about hitting: it only stands there
                    dummy.nextAt = tick + 20;
                } else if (focus == null || horizontal(golem, focus) > cfg.dummyReach + 3.0) {
                    dummy.nextAt = Math.max(dummy.nextAt, tick + 10);
                } else if (tick >= dummy.nextAt) {
                    windup(dummy, cfg, tick);
                }
                continue;
            }
            telegraph(dummy, cfg, tick);
            if (tick == dummy.strikeAt - 3 && dummy.puppet == null) {
                golem.playEffect(EntityEffect.IRON_GOLEN_ATTACK);
            }
            if (tick >= dummy.strikeAt) {
                strike(dummy, cfg, tick);
            }
        }
    }

    private void windup(Dummy dummy, CombatConfig cfg, long tick) {
        List<String> pattern = cfg.dummyPattern;
        String raw = dummy.only != null ? dummy.only : pattern.get(dummy.step % pattern.size());
        dummy.step++;
        dummy.move = "slam".equals(raw) ? Move.SLAM : Move.JAB;
        dummy.windupTicks = "slam".equals(raw) ? cfg.dummySlamWindup : cfg.dummyWindup;
        if (dummy.puppet != null) {
            // the straw dummy is the lesson: it holds its "ready" pose half a second longer than a real foe would
            dummy.windupTicks += PUPPET_HOLD;
        }
        dummy.strikeAt = tick + dummy.windupTicks;
        if (dummy.puppet != null) {
            dummy.puppet.windup(dummy.move == Move.SLAM, dummy.windupTicks, tick);
        }
        IronGolem golem = dummy.golem;
        Player owner = Bukkit.getPlayer(dummy.owner);
        boolean slam = dummy.move == Move.SLAM;
        String label = slam
                ? (owner == null ? "!! ROLL" : CombatSystem.t(owner, "!! ROLL", "!! ROLLEN"))
                : (owner == null ? "! PARRY" : CombatSystem.t(owner, "! PARRY", "! PARIEREN"));
        Location over = golem.getLocation().add(0, golem.getHeight() + 0.75, 0);
        dummy.marker = golem.getWorld().spawn(over, TextDisplay.class, display -> {
            // the keys stand on the mark for the whole windup (Robb 2026-12-06: people got stuck at Hilde): the client
            // fills in the player's OWN binding, so it is right even for a rebound key
            display.text(Component.text(label + "  ", slam ? SLAM : JAB).decorate(TextDecoration.BOLD)
                    .append(keyHint(slam)));
            display.setBillboard(Display.Billboard.CENTER);
            display.setPersistent(false);
            display.setShadowed(true);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setSeeThrough(false);
            display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    slam ? new Vector3f(2.1f, 2.1f, 2.1f) : new Vector3f(1.7f, 1.7f, 1.7f), new Quaternionf()));
        });
        World world = golem.getWorld();
        if (slam) {
            // One ground warning (display entities: dashed edge + a fill that grows to the edge as the slam lands).
            de.aetherion.core.api.Vfx.telegraph(golem.getLocation(), cfg.dummyReach, dummy.windupTicks, SLAM_COLOR);
            world.playSound(golem.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.8f, 1.3f);
            world.playSound(golem.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.9f, 0.7f);
            world.playSound(golem.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.8f);
            // Sekiro perilous-attack tell: the red 危 glyph flashes on screen for everyone in the blast zone.
            for (Player near : world.getPlayers()) {
                if (horizontal(golem, near) <= cfg.dummyReach + 3.0) {
                    CombatGlyphs.flash(system, near, CombatGlyphs.Glyph.PERIL);
                }
            }
        } else {
            world.playSound(golem.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.6f);
            world.playSound(golem.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.4f);
            world.playSound(golem.getLocation(), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.9f, 1.2f);
        }
    }

    /**
     * Windup tells, mostly sound and the marker. Jab: a few gold motes at the fist and a rising tick every 4 ticks;
     * 4 ticks out the marker flips to white with a chime (that is the "press F now" beat). Slam: the display
     * telegraph from {@link #windup} (a thin particle ring only when no display renderer runs) and a bass pulse
     * that speeds up; the last 6 ticks the ground cracks.
     */
    private void telegraph(Dummy dummy, CombatConfig cfg, long tick) {
        IronGolem golem = dummy.golem;
        World world = golem.getWorld();
        Location base = golem.getLocation();
        long left = dummy.strikeAt - tick;
        double share = Math.max(0.0, left / (double) Math.max(1, dummy.windupTicks));
        if (dummy.move == Move.SLAM) {
            if (!de.aetherion.core.api.Vfx.active() && tick % 4 == 0) {
                ring(world, base, cfg.dummyReach, 20, SLAM_DUST);
                ring(world, base, cfg.dummyReach * (1.0 - share * 0.85), 10, SLAM_CORE);
            }
            if (left == Math.min(SLAM_BEAT, dummy.windupTicks - 4)) {
                now(dummy, true);
                if (dummy.puppet != null) {
                    dummy.puppet.beat(tick);
                }
                world.playSound(base, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 0.7f);
                world.playSound(base, Sound.ITEM_TRIDENT_RETURN, 0.9f, 1.4f);
            }
            int every = left > 12 ? 6 : left > 6 ? 4 : 2;
            if (tick % every == 0) {
                world.playSound(base, Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, (float) (0.5 + (1.0 - share) * 0.5));
            }
            if (left <= 6 && tick % 2 == 0) {
                world.playSound(base, Sound.BLOCK_DEEPSLATE_BREAK, 0.6f, 0.6f);
            }
        } else {
            Location fist = base.clone().add(forward(golem).multiply(0.9)).add(0, 1.6, 0);
            if (left == dummy.windupTicks - 1 && dummy.puppet == null) {
                // the jab charges in the fist: one orb that swells until the strike. Not on the straw dummy
                // (Robb 2026-12-05: "sieht aus wie ein licht klumpen"): its pose and its outline say it.
                de.aetherion.core.api.Vfx.orb(fist, null, Color.fromRGB(0xFFD24A), 0.45, dummy.windupTicks);
            }
            if (tick % 4 == 0 && left > JAB_BEAT) {
                world.playSound(base, Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, (float) (1.0 + (1.0 - share) * 0.9));
            }
            if (left == Math.min(JAB_BEAT, dummy.windupTicks - 4)) {
                now(dummy, false);
                if (dummy.puppet != null) {
                    dummy.puppet.beat(tick);
                }
                world.playSound(base, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 1.9f);
                world.playSound(base, Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 2.0f);
            }
        }
    }

    /** The "now" beat on the mark over the head: green on a dark plate, bigger, with the keys to press. */
    private void now(Dummy dummy, boolean slam) {
        if (dummy.marker == null || !dummy.marker.isValid()) {
            return;
        }
        Player owner = Bukkit.getPlayer(dummy.owner);
        dummy.marker.text(nowText(owner, slam));
        dummy.marker.setBackgroundColor(NOW_PLATE);
        float s = slam ? 2.5f : 2.2f;
        dummy.marker.setInterpolationDelay(0);
        dummy.marker.setInterpolationDuration(2);
        dummy.marker.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(s, s, s), new Quaternionf()));
    }

    /** The keys of a move in the player's own bindings: swap hands, or sneak + jump. */
    static Component keyHint(boolean roll) {
        Component keys = roll
                ? Component.text("[", NamedTextColor.GRAY).append(Component.keybind("key.sneak", NamedTextColor.WHITE))
                        .append(Component.text(" + ", NamedTextColor.GRAY))
                        .append(Component.keybind("key.jump", NamedTextColor.WHITE)).append(Component.text("]", NamedTextColor.GRAY))
                : Component.text("[", NamedTextColor.GRAY).append(Component.keybind("key.swapOffhand", NamedTextColor.WHITE))
                        .append(Component.text("]", NamedTextColor.GRAY));
        return keys.decorate(TextDecoration.BOLD);
    }

    /** "NOW! F" or "NOW! Shift + Space" (the player's own keys), green and bold. */
    static Component nowText(Player viewer, boolean roll) {
        Component word = Component.text(viewer == null ? "NOW! " : CombatSystem.t(viewer, "NOW! ", "JETZT! "), NOW)
                .decorate(TextDecoration.BOLD);
        Component keys = roll
                ? Component.keybind("key.sneak", NamedTextColor.WHITE).append(Component.text(" + ", NOW))
                        .append(Component.keybind("key.jump", NamedTextColor.WHITE))
                : Component.keybind("key.swapOffhand", NamedTextColor.WHITE);
        return Component.text(" ").append(word).append(keys.decorate(TextDecoration.BOLD)).append(Component.text(" "));
    }

    private void strike(Dummy dummy, CombatConfig cfg, long tick) {
        Move move = dummy.move;
        dummy.move = null;
        dummy.nextAt = tick + cfg.dummyGap;
        dummy.clearMarker();
        if (dummy.puppet != null) {
            dummy.puppet.strike(move == Move.SLAM, tick);
        }
        IronGolem golem = dummy.golem;
        World world = golem.getWorld();
        Location base = golem.getLocation();

        List<Player> targets = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            if (!player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)
                    && Math.abs(player.getLocation().getY() - base.getY()) <= 3.0
                    && horizontal(golem, player) <= cfg.dummyReach) {
                targets.add(player);
            }
        }
        if (move == Move.JAB && targets.size() > 1) {
            targets.sort((a, b) -> Double.compare(horizontal(golem, a), horizontal(golem, b)));
            targets = List.of(targets.get(0));
        }

        if (move == Move.SLAM) {
            world.playSound(base, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.0f, 0.8f);
            world.playSound(base, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.2f);
            world.playSound(base, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 0.8f, 0.7f);
            de.aetherion.core.api.Vfx.ring(base, SLAM_COLOR, cfg.dummyReach, 10);
            BlockData ground = world.getBlockAt(base.getBlockX(), base.getBlockY() - 1, base.getBlockZ()).getBlockData();
            if (ground.getMaterial().isAir()) {
                ground = org.bukkit.Material.STONE.createBlockData();
            }
            de.aetherion.core.api.Vfx.wave(base.clone().add(0, 0.05, 0), SLAM_COLOR, cfg.dummyReach + 0.6, 12);
            if (!de.aetherion.core.api.Vfx.active()) {
                for (int i = 0; i < 12; i++) {
                    double angle = Math.PI * 2 * i / 12.0;
                    Location at = base.clone().add(Math.cos(angle) * cfg.dummyReach, 0.15, Math.sin(angle) * cfg.dummyReach);
                    de.aetherion.core.api.Vfx.particle(world, Particle.BLOCK, at, 2, 0.15, 0.1, 0.15, 0.0, ground);
                }
            }
        } else {
            world.playSound(base, dummy.puppet != null ? Sound.ENTITY_PLAYER_ATTACK_SWEEP : Sound.ENTITY_IRON_GOLEM_ATTACK,
                    1.0f, 1.1f);
            if (dummy.puppet == null) {
                Location fist = base.clone().add(forward(golem).multiply(1.4)).add(0, 1.3, 0);
                de.aetherion.core.api.Vfx.slash(fist, Color.fromRGB(0xFFD24A), 1.6, 0f);
            }
        }

        if (move == Move.SLAM) {
            for (Player near : world.getPlayers()) {
                if (horizontal(golem, near) <= cfg.dummyReach + 4.5 && rolledClear(near, tick)) {
                    targets.remove(near);
                } else if (near.getUniqueId().equals(dummy.owner) && horizontal(golem, near) <= cfg.dummyReach + 4.5) {
                    slamVerdict(near, targets.contains(near), tick - dummy.windupTicks, tick);
                }
            }
        }
        for (Player target : targets) {
            double before = target.getHealth() + target.getAbsorptionAmount();
            // Never lethal before mitigation either, so the set death saves never see a killing blow.
            double amount = Math.min(cfg.dummyHitShare * system.maxHealth(target), Math.max(0.0, before - 1.0));
            if (amount <= 0.05) {
                continue;
            }
            PersistentDataContainer data = target.getPersistentDataContainer();
            boolean flagged = data.has(AetherKeys.NO_SET_SAVE, PersistentDataType.BYTE);
            if (!flagged) {
                data.set(AetherKeys.NO_SET_SAVE, PersistentDataType.BYTE, (byte) 1);
            }
            striking = move;
            strikingPuppet = dummy.puppet != null;
            try {
                target.damage(amount, golem);
            } finally {
                striking = null;
                strikingPuppet = false;
                if (!flagged) {
                    data.remove(AetherKeys.NO_SET_SAVE);
                }
            }
            boolean landed = target.getHealth() + target.getAbsorptionAmount() < before - 1.0E-3;
            if (move == Move.SLAM && landed && target.isValid()) {
                Vector away = target.getLocation().toVector().subtract(base.toVector()).setY(0);
                if (away.lengthSquared() > 1.0E-4) {
                    target.setVelocity(away.normalize().multiply(0.5).setY(0.35));
                }
            }
        }
    }

    /**
     * A slam that was not rolled through says why, on the line over the hotbar (2026-12-06: Ben stood five minutes
     * at Hilde's roll; the slam hit him again and again and nothing told him what was wrong): no weapon in the hand,
     * a roll that came before the mark turned green, or no roll at all.
     */
    private void slamVerdict(Player player, boolean hit, long windupStart, long tick) {
        CombatState state = system.peek(player);
        String enText;
        String deText;
        boolean keys = false;
        if (!system.armed(player)) {
            enText = "No roll without a weapon: take your sword in your hand";
            deText = "Ohne Waffe keine Rolle: Nimm dein Schwert in die Hand";
        } else if (state != null && state.rollStartTick >= windupStart && tick - state.rollStartTick > SLAM_ROLL_GRACE) {
            enText = "Too early: wait until the mark turns green, then roll";
            deText = "Zu früh: Warte, bis das Zeichen grün wird, dann rollen";
        } else if (hit) {
            enText = "Roll when the mark turns green: ";
            deText = "Rolle, wenn das Zeichen grün wird: ";
            keys = true;
        } else {
            return;
        }
        Component line = Component.text(CombatSystem.t(player, enText, deText), TextColor.color(0xFFC94A));
        if (keys) {
            line = line.append(Component.keybind("key.sneak", NamedTextColor.WHITE))
                    .append(Component.text(" + ", TextColor.color(0xFFC94A)))
                    .append(Component.keybind("key.jump", NamedTextColor.WHITE));
        }
        de.aetherion.core.api.ActionBarLane.show(player, line, 60);
    }

    /** Rolled since the "now" beat: the dodge counts (refund, glyph, drill) and the slam skips them. */
    private boolean rolledClear(Player player, long tick) {
        CombatState state = system.peek(player);
        if (state == null || tick - state.rollStartTick > SLAM_ROLL_GRACE) {
            return false;
        }
        if (!state.rollDodged) {
            state.rollDodged = true;
            system.refund(state, system.config().perfectDodgeRefund);
            system.feedback().perfectDodge(player);
            system.drill(player, CombatSystem.DRILL_DODGE);
        }
        return true;
    }

    /* =========================================================
     * DAMAGE (called from CombatListener)
     * ========================================================= */

    /** HIGHEST, registered last: the golem never dies and the player never dies to it. */
    void clampLethal(EntityDamageEvent event) {
        Entity victim = event.getEntity();
        if (victim instanceof IronGolem golem && isDummy(golem)) {
            double fin = event.getFinalDamage();
            double max = maxHp(golem);
            if (fin >= golem.getHealth() - 1.0) {
                golem.setHealth(max);
                if (fin >= max - 1.0) {
                    event.setDamage(event.getDamage() * (max - 2.0) / fin);
                }
            }
            return;
        }
        if (victim instanceof Player player && event instanceof EntityDamageByEntityEvent byEntity
                && isDummy(byEntity.getDamager())) {
            double fin = event.getFinalDamage();
            double room = player.getHealth() - 1.0;
            if (fin > room && fin > 0.0) {
                event.setDamage(event.getDamage() * Math.max(0.0, room) / fin);
            }
        }
    }

    /** MONITOR: tally for the name readout, refill next tick. */
    void recordHit(EntityDamageEvent event) {
        Dummy dummy = dummies.get(event.getEntity().getUniqueId());
        if (dummy == null) {
            return;
        }
        double fin = event.getFinalDamage();
        if (fin <= 0.0) {
            return;
        }
        long tick = Bukkit.getCurrentTick();
        if (dummy.puppet != null) {
            dummy.puppet.hit(false, tick);
        }
        dummy.hitTicks.addLast(tick);
        dummy.hitAmounts.addLast(fin);
        if (!dummy.healQueued) {
            dummy.healQueued = true;
            Bukkit.getScheduler().runTask(system.plugin(), () -> {
                dummy.healQueued = false;
                if (dummy.golem.isValid() && !dummy.golem.isDead()) {
                    dummy.golem.setHealth(maxHp(dummy.golem));
                }
            });
        }
        rename(dummy, tick);
    }

    /** LOWEST: belt and braces. A golem that still reaches 0 HP is revived; no drops, no XP. */
    void preventDeath(EntityDeathEvent event) {
        if (!isDummy(event.getEntity())) {
            return;
        }
        event.setCancelled(true);
        event.setReviveHealth(event.getEntity() instanceof IronGolem golem ? maxHp(golem) : MAX_HP);
        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    /* =========================================================
     * HELPERS
     * ========================================================= */

    private void rename(Dummy dummy, long tick) {
        while (!dummy.hitTicks.isEmpty() && tick - dummy.hitTicks.peekFirst() > DPS_WINDOW) {
            dummy.hitTicks.pollFirst();
            dummy.hitAmounts.pollFirst();
        }
        double total = 0.0;
        for (double amount : dummy.hitAmounts) {
            total += amount;
        }
        String label = total <= 0.0 ? dummy.name : dummy.name + " · 5s " + format(total);
        if (!label.equals(dummy.lastLabel)) {
            dummy.lastLabel = label;
            dummy.golem.customName(Component.text(label, NamedTextColor.GOLD));
        }
    }

    private static double maxHp(IronGolem golem) {
        AttributeInstance max = golem.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return max == null ? 100.0 : Math.max(2.0, max.getValue());
    }

    private static String format(double value) {
        return value >= 100.0 ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    private Player focus(IronGolem golem, Player owner, double range) {
        Player best = null;
        double bestDist = range * range;
        for (Player player : golem.getWorld().getPlayers()) {
            if (player.isDead() || (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE)) {
                continue;
            }
            double dist = player.getLocation().distanceSquared(golem.getLocation());
            if (player.getUniqueId().equals(owner.getUniqueId())) {
                dist *= 0.8;
            }
            if (dist < bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }

    private static void face(IronGolem golem, Player target) {
        Vector to = target.getLocation().toVector().subtract(golem.getLocation().toVector());
        if (to.lengthSquared() < 1.0E-4) {
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
        float delta = Math.abs(((yaw - golem.getLocation().getYaw()) % 360.0f + 540.0f) % 360.0f - 180.0f);
        if (delta < 3.0f) {
            return;
        }
        golem.setRotation(yaw, 0.0f);
        golem.setBodyYaw(yaw);
    }

    private static Vector forward(Entity entity) {
        double yaw = Math.toRadians(entity.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0.0, Math.cos(yaw));
    }

    private static double horizontal(Entity a, Entity b) {
        double dx = a.getLocation().getX() - b.getLocation().getX();
        double dz = a.getLocation().getZ() - b.getLocation().getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void ring(World world, Location centre, double radius, int points, Particle.DustOptions dust) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            Location at = centre.clone().add(Math.cos(angle) * radius, 0.1, Math.sin(angle) * radius);
            de.aetherion.core.api.Vfx.particle(world, Particle.DUST, at, 1, 0, 0, 0, 0, dust);
        }
    }

    private static final class Dummy {
        final IronGolem golem;
        final UUID owner;
        final String name;
        final long bornTick;
        final ArrayDeque<Long> hitTicks = new ArrayDeque<>();
        final ArrayDeque<Double> hitAmounts = new ArrayDeque<>();
        int step;
        /** A lesson's golem does one thing only: "idle", "jab", "slam"; null = the configured pattern. */
        String only;
        long nextAt;
        long strikeAt;
        long staggerUntil;
        Move move;
        int windupTicks;
        TextDisplay marker;
        /** The straw dummy drawn in the golem's place, or null for the plain golem. */
        DummyPuppet puppet;
        String lastLabel;
        boolean healQueued;

        Dummy(IronGolem golem, UUID owner, String name, long bornTick) {
            this.golem = golem;
            this.owner = owner;
            this.name = name;
            this.bornTick = bornTick;
        }

        void clearMarker() {
            if (marker != null && marker.isValid()) {
                marker.remove();
            }
            marker = null;
        }
    }
}
