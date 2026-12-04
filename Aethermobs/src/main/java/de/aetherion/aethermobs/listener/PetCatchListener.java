package de.aetherion.aethermobs.listener;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.model.PetVariant;
import de.aetherion.aethermobs.pet.CatchSphere;
import de.aetherion.aethermobs.pet.PetEntity;
import de.aetherion.aethermobs.pet.PetInstance;
import de.aetherion.aethermobs.pet.PlayerPetCollection;
import de.aetherion.aethermobs.pet.body.CatchBall;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.model.Rarity;
import de.aetherion.aethermobs.event.PetCaughtEvent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The catch ritual. A sphere hit holds the pet; the player gets one timing window;
 * then the sphere settles, shakes, and either clicks shut or cracks open.
 *
 * <p>The sphere is a real ball now: it bonks off the pet, opens, the body streams in,
 * it snaps shut, drops, bounces and rocks while the timing bar runs, then shakes and
 * either clicks and flies home or cracks and the pet bursts back out. The catch odds,
 * timing window, flee rule and rewards are unchanged from the original flow.
 */
public class PetCatchListener implements Listener {

    private static final double CATCH_RADIUS = 2.0;

    private static final int FLEE_ANIMATION_TICKS = 14;
    private static final int FLEE_AFTER_ATTEMPTS = 3;
    private static final double FLEE_CHANCE = 50.0;

    /** Silence between the timing window and the first shake. */
    private static final int SETTLE_TICKS = 7;
    /** Ticks between shakes. */
    private static final int SHAKE_GAP = 9;
    private static final int SHAKES_TO_CATCH = 3;
    /** Ball rock per shake beat (degrees about the travel axis), keyed by tick within the gap. */
    private static final int[] SHAKE_BEAT_TICK = {0, 2, 5, 7};
    private static final float[] SHAKE_ROCK = {24.0f, -24.0f, 11.0f, 0.0f};
    private static final int[] SHAKE_INTERP = {2, 3, 2, 2};

    /** Window choreography (ticks into the 36-tick window). */
    private static final int BALL_OPEN_TICK = 4;
    private static final int BALL_ABSORB_TICKS = 7;
    private static final int BALL_CLOSE_TICK = 12;
    private static final int BALL_DROP_TICK = 14;

    private final AetherMobs plugin;
    private final Map<UUID, Ritual> rituals = new ConcurrentHashMap<>();

    public PetCatchListener(
            AetherMobs plugin
    ) {
        this.plugin = plugin;
    }

    /** A sphere is already holding a pet for this player — no second throw. */
    public boolean isInRitual(Player player) {
        return player != null && rituals.containsKey(player.getUniqueId());
    }

    @EventHandler
    public void onProjectileLaunch(
            ProjectileLaunchEvent event
    ) {

        Projectile projectile = event.getEntity();

        if (!(projectile instanceof Snowball snowball)) {
            return;
        }

        if (!(snowball.getShooter() instanceof Player player)) {
            return;
        }

        CatchSphere sphere = plugin.getBetaSphereManager().getThrownSphere(snowball);

        if (sphere == null) {
            sphere = plugin.getBetaSphereManager().getSphere(
                    player.getInventory().getItemInMainHand()
            );
        }

        if (sphere == null) {
            sphere = plugin.getBetaSphereManager().getSphere(
                    player.getInventory().getItemInOffHand()
            );
        }

        if (sphere == null) {
            return;
        }

        startTrackingSnowball(snowball, player, sphere);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onTimingClick(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_AIR
                && action != Action.LEFT_CLICK_BLOCK
                && action != Action.RIGHT_CLICK_AIR
                && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Ritual ritual = rituals.get(event.getPlayer().getUniqueId());
        if (ritual == null || ritual.phase != Phase.WINDOW || ritual.session.locked) {
            return;
        }
        event.setCancelled(true);
        if (!ritual.session.tryLock()) {
            return;
        }
        Player player = event.getPlayer();
        if (ritual.session.perfect) {
            ActionBarLane.show(player, legacy("§a✦ Perfect timing"));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.85f);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.35f, 1.7f);
        } else {
            ActionBarLane.show(player, legacy("§7Timing locked"));
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 0.8f);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Ritual ritual = rituals.remove(event.getPlayer().getUniqueId());
        if (ritual != null) {
            ritual.abort();
        }
    }

    private void startTrackingSnowball(
            Snowball snowball,
            Player player,
            CatchSphere sphere
    ) {

        Particle.DustOptions trail = new Particle.DustOptions(CatchBall.tierColor(sphere.getId()), 0.75f);

        new BukkitRunnable() {

            private int age;

            @Override
            public void run() {

                if (!snowball.isValid() || snowball.isDead()) {
                    // gone without a catch and without landing (out of the world, unloaded): it hit no pet
                    plugin.getBetaSphereManager().returnToStack(snowball, 20L, null);
                    cancel();
                    return;
                }

                // A sphere in flight leaves a short tier-coloured streak.
                Location streak = snowball.getLocation();
                de.aetherion.core.api.Vfx.puff(streak, Particle.DUST, 1, Math.max(0.02, 0.02), trail);
                if (age++ % 3 == 0) {
                    de.aetherion.core.api.Vfx.puff(streak, Particle.END_ROD, 1, Math.max(0.0, 0.0), null);
                }

                // An NPC's companion (Lark's parrot) is no catch: the sphere bounces back into the hand unspent.
                String owner = companionNear(snowball);
                if (owner != null) {
                    snowball.remove();
                    deflect(player, snowball, streak, owner);
                    cancel();
                    return;
                }

                if (tryCatch(snowball, player, sphere)) {
                    cancel();
                }
            }

        }.runTaskTimer(plugin, 0L, 1L);
    }

    /**
     * The sphere is within reach of a wild pet this player may catch: it hits, the catch starts and the sphere is
     * spent (Robb, 2026-12-02: a sphere that hits a pet is used up, caught or not). False when no pet is in reach.
     */
    public boolean tryCatch(Snowball snowball, Player player, CatchSphere sphere) {
        if (snowball == null || player == null || sphere == null) {
            return false;
        }
        for (PetEntity pet : plugin.getPetSpawnManager().getActivePets()) {

            if (!pet.isSpawned() || pet.isCatching()) {
                continue;
            }

            if (!pet.getEntity().getWorld().equals(snowball.getWorld())) {
                continue;
            }

            Location aim = pet.getCatchCenter();
            if (aim == null) {
                continue;
            }

            double distanceSquared = aim.distanceSquared(snowball.getLocation());
            double radius = CATCH_RADIUS + pet.getCatchRadiusBonus();

            if (distanceSquared > radius * radius) {
                continue;
            }

            if (!pet.canBeCaughtBy(player)) {
                NamespacedKey denied = new NamespacedKey(plugin, "catch_denied");
                if (snowball.getPersistentDataContainer().get(denied, PersistentDataType.BYTE) == null) {
                    snowball.getPersistentDataContainer().set(denied, PersistentDataType.BYTE, (byte) 1);
                    ActionBarLane.show(player, legacy("§7This catch isn't yours."));
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.45f, 0.55f);
                }
                continue;
            }

            Location hitAt = snowball.getLocation();
            Vector incoming = snowball.getVelocity();
            plugin.getBetaSphereManager().spent(snowball);
            snowball.remove();
            startCatch(player, pet, sphere, hitAt, incoming);
            return true;
        }
        return false;
    }

    /** Tag Quests puts on an NPC's companion pet ({@code ae_living_companion_<npc>}). */
    private static final String COMPANION_TAG = "ae_living_companion_";
    private static final double COMPANION_RADIUS = 1.8;

    /** The NPC whose companion the sphere is about to hit, or null. */
    private static String companionNear(Snowball snowball) {
        for (org.bukkit.entity.Entity near : snowball.getNearbyEntities(COMPANION_RADIUS, COMPANION_RADIUS, COMPANION_RADIUS)) {
            for (String tag : near.getScoreboardTags()) {
                if (tag.startsWith(COMPANION_TAG)) {
                    return tag.substring(COMPANION_TAG.length());
                }
            }
        }
        return null;
    }

    /** A sphere that hits a companion's body before the tracker saw it coming: same bounce, once. */
    @EventHandler(priority = EventPriority.LOW)
    public void onCompanionHit(org.bukkit.event.entity.ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball) || event.getHitEntity() == null
                || !(snowball.getShooter() instanceof Player player)) {
            return;
        }
        String owner = null;
        for (String tag : event.getHitEntity().getScoreboardTags()) {
            if (tag.startsWith(COMPANION_TAG)) {
                owner = tag.substring(COMPANION_TAG.length());
            }
        }
        if (owner == null) {
            return;
        }
        CatchSphere sphere = plugin.getBetaSphereManager().getThrownSphere(snowball);
        if (sphere == null) {
            return;
        }
        event.setCancelled(true);
        snowball.remove();
        deflect(player, snowball, snowball.getLocation(), owner);
    }

    private void deflect(Player player, Snowball snowball, Location at, String owner) {
        NamespacedKey done = new NamespacedKey(plugin, "companion_deflected");
        if (player.getPersistentDataContainer().has(done, PersistentDataType.LONG)
                && Bukkit.getCurrentTick() - player.getPersistentDataContainer().get(done, PersistentDataType.LONG) < 2) {
            return;
        }
        player.getPersistentDataContainer().set(done, PersistentDataType.LONG, (long) Bukkit.getCurrentTick());
        if (at.getWorld() != null) {
            at.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.6f, 1.4f);
        }
        de.aetherion.core.api.Vfx.puff(at, Particle.WHITE_ASH, 4, Math.max(0.1, 0.1), null);
        plugin.getBetaSphereManager().returnToStack(snowball, 0L, de.aetherion.core.exile.Say.t(player,
                "§7Sphere returned · catch §fwild§7 pets", "§7Sphäre zurück · fang §fwilde§7 Pets"));
        String line = "lark".equals(owner)
                ? de.aetherion.core.exile.Say.t(player,
                        "§8Lark §7· Oi, not him, he's mine! Your sphere's back. Throw it at a wild one.",
                        "§8Lark §7· He, nicht der, der gehört mir! Deine Sphäre ist zurück. Wirf sie auf ein wildes.")
                : de.aetherion.core.exile.Say.t(player,
                        "§7That's someone's companion. Your sphere bounced back.",
                        "§7Das ist ein Begleiter. Deine Sphäre ist zurückgeprallt.");
        player.sendMessage(legacy(line));
    }

    /*
     * =========================================================
     * THE RITUAL
     * =========================================================
     */

    private enum Phase {
        WINDOW,
        SETTLE,
        SHAKE
    }

    private void startCatch(
            Player player,
            PetEntity pet,
            CatchSphere sphere,
            Location hitAt,
            Vector incoming
    ) {

        Ritual prior = rituals.remove(player.getUniqueId());
        if (prior != null) {
            prior.abort();
        }

        pet.startCatching();

        PetInstance petInstance = pet.getPetInstance();

        if (petInstance.getDefinition() != null) {
            plugin.markPetSighted(player, petInstance.getDefinition().getId());
        }

        Ritual ritual = new Ritual(player, pet, sphere);
        ritual.throwBall(hitAt, incoming);
        rituals.put(player.getUniqueId(), ritual);
        ritual.announceHit();
        ritual.runTaskTimer(plugin, 0L, 1L);
    }

    private final class Ritual extends BukkitRunnable {

        private final Player player;
        private final UUID playerId;
        private final PetEntity pet;
        private final CatchSphere sphere;
        private final PetInstance instance;
        private final CatchTimingSession session;

        private Phase phase = Phase.WINDOW;
        private int phaseTick;
        private CatchBall ball;

        private boolean caught;
        private boolean firstSphere;
        private double finalChance;
        private int shakesPlanned;
        private int shakesDone;

        private Ritual(Player player, PetEntity pet, CatchSphere sphere) {
            this.player = player;
            this.playerId = player.getUniqueId();
            this.pet = pet;
            this.sphere = sphere;
            this.instance = pet.getPetInstance();
            this.session = new CatchTimingSession(
                    player,
                    pet,
                    getCatchChance(player, sphere, instance.getRarity())
            );
        }

        /** The sphere bonks off the pet and pops up, ready to open. */
        private void throwBall(Location hitAt, Vector incoming) {
            Location at = hitAt == null ? pet.getCatchCenter() : hitAt;
            if (at == null) {
                return;
            }
            ball = CatchBall.spawn(plugin, at, sphere.getId());
            Vector back = incoming == null ? new Vector() : incoming.clone().setY(0.0);
            if (back.lengthSquared() > 0.0001) {
                back.normalize().multiply(-0.07);
            }
            ball.toss(back.setY(0.27));
            ball.flash(Color.WHITE, 2);
        }

        private Location ballAt() {
            if (ball != null && ball.isValid()) {
                return ball.center();
            }
            Location c = pet.getCatchCenter();
            return c != null ? c : player.getLocation();
        }

        /** The sphere lands: one crystalline hit, one line, the bar appears. */
        private void announceHit() {
            Location at = ballAt();
            World world = at.getWorld();
            world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.9f, 1.3f);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.4f);
            de.aetherion.core.api.Vfx.puff(at, Particle.DUST, 10, Math.max(0.2, 0.2), new Particle.DustOptions(rarityDust(instance.getRarity()), 0.9f));

            String color = getRarityColor(instance.getRarity());
            String name = color + instance.getDefinition().getDisplayName();
            if (pet.isGuaranteedCatch()) {
                ActionBarLane.show(player, legacy("§5✦ §fSphere hit §8· " + name + " §8· §5this one is yours"));
            } else {
                ActionBarLane.show(player, legacy("§d✦ §fSphere hit §8· " + name
                        + " §8· " + color + formatRarity(instance.getRarity())
                        + " §8· §d" + formatChance(session.baseChance)
                        + " §8· §7click in the §agreen"));
            }
        }

        @Override
        public void run() {

            if (rituals.get(playerId) != this) {
                cancel();
                return;
            }

            if (!player.isOnline()) {
                rituals.remove(playerId, this);
                abort();
                return;
            }

            if (!pet.isSpawned() || pet.getEntity().isDead()) {
                rituals.remove(playerId, this);
                session.close();
                if (ball != null) {
                    ball.remove();
                }
                cancel();
                return;
            }

            switch (phase) {
                case WINDOW -> tickWindow();
                case SETTLE -> tickSettle();
                case SHAKE -> tickShake();
            }
        }

        private void tickWindow() {
            session.pulse();

            if (session.justEnteredZone()) {
                // The green is heard, not only seen.
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.45f, 1.75f);
            }

            choreograph(session.ticks);

            if (session.justEnteredZone() && ball != null) {
                ball.flash(Color.fromRGB(120, 255, 140), 2);
            }

            if (session.done()) {
                session.close();
                resolve();
                if (ball != null) {
                    ball.rock(0.0f, 0.0f, 3);
                }
                phase = Phase.SETTLE;
                phaseTick = 0;
            }
        }

        /** Open, absorb, snap shut, drop, then a restless rock until the window closes. */
        private void choreograph(int tick) {
            if (ball == null || !ball.isValid()) {
                return;
            }
            Location at = ball.center();
            World world = at.getWorld();
            if (tick == BALL_OPEN_TICK) {
                ball.hold();
                ball.lid(1.0f, 3);
                world.playSound(at, Sound.BLOCK_IRON_TRAPDOOR_OPEN, 0.6f, 1.75f);
                world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 0.35f, 1.9f);
                pet.captureInto(at, BALL_ABSORB_TICKS);
            }
            if (tick >= BALL_OPEN_TICK && tick < BALL_OPEN_TICK + BALL_ABSORB_TICKS) {
                Location from = pet.getCatchCenter();
                if (from != null) {
                    beam(from, at, tick - BALL_OPEN_TICK);
                }
            }
            if (tick == BALL_CLOSE_TICK) {
                ball.lid(0.0f, 2);
                ball.flash(rarityDust(instance.getRarity()), 3);
                world.playSound(at, Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.75f, 1.8f);
                de.aetherion.core.api.Vfx.puff(at, Particle.DUST, 6, Math.max(0.12, 0.12), new Particle.DustOptions(rarityDust(instance.getRarity()), 0.8f));
            }
            if (tick == BALL_DROP_TICK) {
                ball.toss(new Vector(0.0, 0.02, 0.0));
            }
            if (tick > BALL_DROP_TICK && ball.isResting() && tick % 5 == 0) {
                float rock = (tick / 5) % 2 == 0 ? 7.0f : -7.0f;
                ball.rock(0.0f, rock, 2);
            }
        }

        /** The body streams into the sphere along a rarity-coloured line. */
        private void beam(Location from, Location to, int step) {
            World world = to.getWorld();
            Particle.DustOptions dust = new Particle.DustOptions(rarityDust(instance.getRarity()), 0.7f);
            Vector line = to.toVector().subtract(from.toVector());
            double length = line.length();
            if (length < 0.05) {
                return;
            }
            int points = (int) Math.min(10, Math.max(3, length * 4));
            for (int i = 0; i < points; i++) {
                double k = ((i + step * 0.37) % points) / points;
                de.aetherion.core.api.Vfx.puff(from.clone().add(line.clone().multiply(k)), Particle.DUST, 1, Math.max(0.0, 0.0), dust);
            }
            if (step == 0) {
                de.aetherion.core.api.Vfx.puff(from, Particle.END_ROD, 4, Math.max(0.15, 0.15), null);
            }
        }

        /** Held breath: nothing moves, nothing sounds. */
        private void tickSettle() {
            phaseTick++;
            if (phaseTick >= SETTLE_TICKS) {
                phase = Phase.SHAKE;
                phaseTick = 0;
            }
        }

        private void tickShake() {
            int beat = phaseTick % SHAKE_GAP;

            if (beat == 0) {
                if (shakesDone >= shakesPlanned) {
                    rituals.remove(playerId, this);
                    cancel();
                    if (caught) {
                        finishCaught(this);
                    } else {
                        finishEscape(this);
                    }
                    return;
                }
                shake(shakesDone);
                shakesDone++;
            }

            if (ball != null) {
                for (int i = 0; i < SHAKE_BEAT_TICK.length; i++) {
                    if (beat == SHAKE_BEAT_TICK[i]) {
                        ball.rock(0.0f, SHAKE_ROCK[i], SHAKE_INTERP[i]);
                    }
                }
            }

            phaseTick++;
        }

        private void shake(int index) {
            Location at = ballAt();
            if (ball != null) {
                ball.flash(rarityDust(instance.getRarity()), 2);
                at.getWorld().playSound(at, Sound.BLOCK_STONE_BUTTON_CLICK_ON, 0.5f, 1.2f + index * 0.12f);
            }
            at.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.8f, 0.85f + index * 0.14f);
            de.aetherion.core.api.Vfx.puff(at, Particle.DUST, 3, Math.max(0.12, 0.12), new Particle.DustOptions(rarityDust(instance.getRarity()), 0.8f));

            StringBuilder dots = new StringBuilder();
            for (int i = 0; i < SHAKES_TO_CATCH; i++) {
                dots.append(i <= index ? "§d● " : "§8○ ");
            }
            ActionBarLane.show(player, legacy(dots.toString().trim()));
        }

        /** Roll once, when the window closes — exactly as before. */
        private void resolve() {
            finalChance = Math.max(0.0d, Math.min(100.0d,
                    getCatchChance(player, sphere, instance.getRarity()) * session.multiplier()));
            firstSphere = consumeFirstSphereGuarantee(player);
            caught = firstSphere
                    || pet.isGuaranteedCatch()
                    || Math.random() * 100.0 < finalChance;
            // A failed catch still teases: one or two shakes before it breaks.
            shakesPlanned = caught
                    ? SHAKES_TO_CATCH
                    : 1 + ThreadLocalRandom.current().nextInt(2);
        }

        private void abort() {
            cancel();
            session.close();
            if (ball != null) {
                ball.remove();
            }
            if (pet.isSpawned()) {
                pet.releaseFrom(4);
                pet.stopCatching();
            }
        }
    }

    /*
     * =========================================================
     * OUTCOMES
     * =========================================================
     */

    private void finishCaught(Ritual ritual) {

        Player player = ritual.player;
        PetEntity pet = ritual.pet;
        PetInstance petInstance = ritual.instance;
        boolean perfect = ritual.session.multiplier() > 1.0d;

        Location at = ritual.ballAt();
        World world = at.getWorld();

        // The click: sphere seals, then a warm lift for the owner.
        world.playSound(at, Sound.BLOCK_AMETHYST_CLUSTER_PLACE, 1.0f, 1.2f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.8f);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.55f, 1.45f);

        sealRing(at, petInstance);
        if (ritual.ball != null) {
            ritual.ball.seal(rarityDust(petInstance.getRarity()), player);
        }
        pet.vanish(6);

        String color = getRarityColor(petInstance.getRarity());
        String petName = petInstance.getDefinition().getDisplayName();
        boolean shiny = petInstance.getVariant() == PetVariant.SHINY;

        player.showTitle(Title.title(
                legacy("§a✦ Caught"),
                legacy(color + petName + " §8· §7Lv. " + petInstance.getLevel()
                        + (shiny ? " §8· §e✨ Shiny" : "")),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1500), Duration.ofMillis(600))
        ));

        StringBuilder header = new StringBuilder("§a✦ Caught ")
                .append(color).append("§l").append(petName).append("§r ")
                .append(color).append(formatRarity(petInstance.getRarity()));
        if (shiny) {
            header.append(" §e✨ Shiny");
        } else if (petInstance.getVariant() != null && petInstance.getVariant() != PetVariant.NORMAL) {
            header.append(" §7").append(formatVariant(petInstance.getVariant()));
        }
        header.append(" §8· §7Lv. ").append(petInstance.getLevel());
        if (perfect && !ritual.firstSphere && !pet.isGuaranteedCatch()) {
            header.append(" §8· §a✦ perfect");
        }
        String stats = statLine(petInstance).replace("§8  ▸ ", "");

        String petId = petInstance.getDefinition() == null
                ? ""
                : petInstance.getDefinition().getId();
        PlayerPetCollection collection = plugin.getPetCollection(player);
        collection.addPet(petInstance);
        boolean newEntry = collection.claimFirstCatchXp(petId);
        long xp = newEntry ? grantAetherionCatchXp(player) : 0L;
        grantGaffCatchXp(player, petInstance.getRarity());

        if (newEntry) {
            header.append(" §8· §b✦ new in the Aetherlex").append(xp > 0 ? " §8(§b+" + xp + " XP§8)" : "");
        }
        // one line in the chat (Robb, 2026-12-01: catching was too loud there); the stats on hover
        player.sendMessage(legacy(header.toString()).hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(legacy(stats))));
        if (newEntry) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1.25f);
                }
            }, 10L);
            try {
                lexMilestone(player, collection);
            } catch (RuntimeException | LinkageError ex) {
                // a reward that fails must never undo the catch (the save and the PetCaughtEvent come after it)
                plugin.getLogger().warning("Aetherlex reward for " + player.getName() + " failed: " + ex);
            }
        }

        if (collection.getSize() == 1) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    ActionBarLane.show(player, legacy(de.aetherion.core.exile.Say.t(player,
                            "§7Open your §dJournal§7, then §dPets§7, to send it out",
                            "§7Öffne dein §dJournal§7, dann §dPets§7, um es rauszuschicken")));
                }
            }, 50L);
        }

        // Catches were only saved on quit before — a crash lost them.
        if (plugin.getPetDataManager() != null) {
            plugin.getPetDataManager().save(collection);
        }

        Bukkit.getPluginManager().callEvent(new PetCaughtEvent(player, petId));
        de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
        if (quests != null) {
            try {
                quests.noteUsed(player, "PET_CATCH");
            } catch (RuntimeException ignored) {
                // a quest hook must never undo a catch
            }
        }
    }

    private void finishEscape(Ritual ritual) {

        Player player = ritual.player;
        PetEntity pet = ritual.pet;
        PetInstance petInstance = ritual.instance;

        Location at = ritual.ballAt();
        World world = at.getWorld();

        world.playSound(at, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.9f, 1.15f);
        de.aetherion.core.api.Vfx.puff(at, Particle.DUST, 8, Math.max(0.25, 0.25), new Particle.DustOptions(rarityDust(petInstance.getRarity()), 1.0f));

        pet.registerCatchAttempt();

        boolean flees = pet.getCatchAttempts() >= FLEE_AFTER_ATTEMPTS
                && Math.random() * 100.0 < FLEE_CHANCE;

        String name = getRarityColor(petInstance.getRarity()) + petInstance.getDefinition().getDisplayName();
        // the sphere hit the pet: it is spent, like a catch (Robb, 2026-12-02). No chat line, the bar says it.
        String warning = !flees && pet.getCatchAttempts() >= FLEE_AFTER_ATTEMPTS - 1
                ? " §8· §7it looks restless"
                : "";
        ActionBarLane.show(player, legacy("§c✦ " + name + " §7broke free §8(" + formatChance(ritual.finalChance) + ")" + warning));

        // The sphere cracks open and the pet bursts back out of it; a flee starts from there.
        Runnable out = () -> {
            if (!pet.isSpawned()) {
                return;
            }
            pet.releaseFrom(8);
            pet.stopCatching();
            if (flees) {
                startFleeAnimation(player, pet);
            }
        };
        if (ritual.ball != null) {
            ritual.ball.burst(out);
        } else {
            out.run();
        }

    }

    /** One ring in the pet's rarity colour, a few motes rising — then it's gone. */
    private void sealRing(Location at, PetInstance petInstance) {
        World world = at.getWorld();
        Particle.DustOptions dust = new Particle.DustOptions(rarityDust(petInstance.getRarity()), 1.0f);
        int points = 14;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0 * i / points;
            de.aetherion.core.api.Vfx.puff(at.clone().add(Math.cos(angle) * 0.6, 0.0, Math.sin(angle) * 0.6), Particle.DUST, 1, Math.max(0.0, 0.0), dust);
        }
        de.aetherion.core.api.Vfx.puff(at, Particle.END_ROD, 5, Math.max(0.12, 0.12), null);
    }

    private void startFleeAnimation(
            Player player,
            PetEntity pet
    ) {

        if (!pet.isSpawned()) {
            return;
        }

        pet.startCatching();

        Vector away = pet.getEntity()
                .getLocation()
                .toVector()
                .subtract(player.getLocation().toVector());
        away.setY(0);

        if (away.lengthSquared() < 0.01) {
            away = new Vector(1, 0, 0);
        }

        Vector fleeDirection = away.normalize().multiply(0.45);
        fleeDirection.setY(0.12);

        player.playSound(pet.getEntity().getLocation(), Sound.ENTITY_FOX_AMBIENT, 1.0f, 1.6f);

        new BukkitRunnable() {

            private int ticks = 0;

            @Override
            public void run() {

                if (!pet.isSpawned() || pet.getEntity().isDead()) {
                    cancel();
                    return;
                }

                Location location = pet.getEntity().getLocation().add(fleeDirection);
                location.setYaw((float) Math.toDegrees(Math.atan2(-fleeDirection.getX(), fleeDirection.getZ())));
                pet.nudge(location);

                if (ticks % 2 == 0) {
                    de.aetherion.core.api.Vfx.puff(location.clone().add(0, 0.3, 0), Particle.CLOUD, 1, Math.max(0.15, 0.15), null);
                }

                ticks++;

                if (ticks < FLEE_ANIMATION_TICKS) {
                    return;
                }

                cancel();

                Location last = pet.getEntity().getLocation().add(0, 0.4, 0);
                de.aetherion.core.api.Vfx.puff(last, Particle.POOF, 6, Math.max(0.25, 0.25), null);
                last.getWorld().playSound(last, Sound.ENTITY_BAT_TAKEOFF, 0.6f, 1.4f);

                String petName = pet.getPetInstance().getDefinition().getDisplayName();
                ActionBarLane.show(player, legacy("§e✦ " + getRarityColor(pet.getPetInstance().getRarity())
                        + petName + " §7ran away"));

                pet.vanish(8);
            }

        }.runTaskTimer(plugin, 0L, 1L);
    }

    /*
     * =========================================================
     * ODDS + REWARDS (unchanged)
     * =========================================================
     */

    private double getCatchChance(Player player, CatchSphere sphere, Rarity petRarity) {
        double chance = sphere != null ? sphere.getCatchChance(petRarity) : 0.0;

        AetherionItems items = AetherionItems.getInstance();

        if (items != null && items.getItemManager() != null) {
            double gear = new ActiveEquipmentStats(items.getItemManager())
                    .getStat(player, ItemCapability.PET_CATCH_RATE);
            // Gear scales the sphere rate (Skyblock-ish), never a flat +61% Mythic.
            double scale = 1.0d + Math.min(0.80d, Math.max(0.0d, gear) / 100.0d);
            chance *= scale;
        }

        return Math.max(0.0, Math.min(100.0, chance));
    }

    /** One-time Aetherion XP the first time this pet species is caught. */
    private long grantAetherionCatchXp(Player player) {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getSkills() == null) {
            return 0L;
        }
        long amount = 90L;
        items.getSkills().addBonusXp(player, amount);
        return amount;
    }

    /** Off-hand Catcher Gaff XP — rarer pets feed the tool harder. */
    /**
     * The Aetherlex pays its way (Robb, 2026-12-01: "dass man da alle paar Catches irgendwie ein paar Sphären
     * bekommt ... dass sich da die Progression direkt lohnt"): every {@code aetherlex.milestone-every} (3) new
     * entries give {@code aetherlex.milestone-spheres} (2) Common Catch Spheres, every tenth a Rare one on top. A bar
     * under the crosshair shows how far it is to the next reward.
     */
    public void lexMilestone(Player player, PlayerPetCollection collection) {
        int every = Math.max(1, plugin.getConfig().getInt("aetherlex.milestone-every", 3));
        int spheres = Math.max(0, plugin.getConfig().getInt("aetherlex.milestone-spheres", 2));
        int entries = collection.getCatchXpClaimed().size();
        int into = entries % every;
        if (into == 0 && spheres > 0 && plugin.getBetaSphereManager() != null) {
            List<org.bukkit.inventory.ItemStack> gifts = new ArrayList<>();
            org.bukkit.inventory.ItemStack common = plugin.getBetaSphereManager().createCatchSphere("common");
            if (common != null) {
                common.setAmount(spheres);
                gifts.add(common);
            }
            boolean rare = entries % 10 == 0;
            if (rare) {
                org.bukkit.inventory.ItemStack r = plugin.getBetaSphereManager().createCatchSphere("rare");
                if (r != null) {
                    gifts.add(r);
                }
            }
            plugin.getBetaSphereManager().freshen(player, "common");
            if (rare) {
                plugin.getBetaSphereManager().freshen(player, "rare");
            }
            for (org.bukkit.inventory.ItemStack gift : gifts) {
                for (org.bukkit.inventory.ItemStack left : player.getInventory().addItem(gift).values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), left);
                }
            }
            de.aetherion.core.api.ActionBarLane.show(player, de.aetherion.core.exile.Say.t(player,
                    "§d✦ Aetherlex reward §8· §f" + entries + " kinds found §8· §f+" + spheres + " Catch Spheres"
                            + (rare ? " §8· §b+1 Rare Catch Sphere" : ""),
                    "§d✦ Aetherlex-Belohnung §8· §f" + entries + " Arten gefunden §8· §f+" + spheres + " Catch Spheres"
                            + (rare ? " §8· §b+1 Rare Catch Sphere" : "")), 100);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
                }
            }, 18L);
        }
        int left = into == 0 ? every : every - into;
        double fill = into == 0 ? 1.0 : into / (double) every;
        String label = into == 0
                ? de.aetherion.core.exile.Say.t(player, "§fAetherlex reward! §7Next in " + every + " new kinds",
                "§fAetherlex-Belohnung! §7Nächste in " + every + " neuen Arten")
                : de.aetherion.core.exile.Say.t(player, "§fAetherlex §7· " + left + " more new " + (left == 1 ? "kind" : "kinds")
                + " to §f+" + spheres + " Spheres", "§fAetherlex §7· noch " + left + (left == 1 ? " neue Art" : " neue Arten")
                + " bis §f+" + spheres + " Spheres");
        try {
            de.aetherion.core.api.HudFocus.show(player, de.aetherion.core.api.HudFocus.Focus.bar("aetherlex",
                    de.aetherion.core.api.BarChrome.Icon.PAW, label, fill, de.aetherion.core.api.HudFocus.Tint.READY), 80);
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: the chat line says it
        }
    }

    /** How many new kinds to the next Aetherlex reward (for the menu). */
    public static String nextLexReward(org.bukkit.plugin.Plugin plugin, Player player, int entries) {
        int every = Math.max(1, plugin.getConfig().getInt("aetherlex.milestone-every", 3));
        int spheres = Math.max(0, plugin.getConfig().getInt("aetherlex.milestone-spheres", 2));
        if (spheres == 0) {
            return null;
        }
        int left = every - entries % every;
        return de.aetherion.core.exile.Say.t(player, "§7Next reward in §f" + left + " §7new " + (left == 1 ? "kind" : "kinds")
                + "§7: §f" + spheres + " Catch Spheres", "§7Nächste Belohnung in §f" + left + (left == 1 ? " §7neuen Art" : " §7neuen Arten")
                + "§7: §f" + spheres + " Catch Spheres");
    }

    private void grantGaffCatchXp(Player player, Rarity rarity) {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getItemManager() == null) {
            return;
        }
        int amount = de.aetherion.items.item.CatcherGaffProgress.xpForCatch(rarity);
        de.aetherion.items.item.CatcherGaffProgress.grantEquipped(player, items.getItemManager(), amount);
    }

    /**
     * Silent first-sphere guarantee: first catch attempt ever for this player always succeeds.
     * Not announced — soft tutorial safety so Lark's starter spheres aren't wasted.
     */
    private boolean consumeFirstSphereGuarantee(Player player) {
        if (player == null) {
            return false;
        }
        NamespacedKey key = new NamespacedKey(plugin, "first_sphere_done");
        if (player.getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
            return false;
        }
        player.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        return true;
    }

    /*
     * =========================================================
     * FORMAT
     * =========================================================
     */

    private String statLine(PetInstance pet) {
        StringBuilder line = new StringBuilder("§8  ▸ ");
        if (pet.getDefinition() != null && pet.getDefinition().isPercentBonus()) {
            line.append("§7Dungeon aura §f+")
                    .append(formatValue(pet.getStats().getScaledCoreValue(pet.getLevel())))
                    .append('%');
        } else {
            line.append("§7").append(formatCapability(pet.getStats().getCoreStat()))
                    .append(" §f").append(formatValue(pet.getStats().getCoreValue()));
        }
        List<String> bonus = new ArrayList<>();
        for (var entry : pet.getStats().getBonusStats().entrySet()) {
            bonus.add("§7" + formatCapability(entry.getKey()) + " §f" + formatValue(entry.getValue()));
        }
        if (!bonus.isEmpty()) {
            line.append(" §8· ").append(String.join(" §8· ", bonus));
        }
        return line.toString();
    }

    private static Component legacy(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(text);
    }

    private static Color rarityDust(Rarity rarity) {
        if (rarity == null) {
            return Color.fromRGB(235, 235, 235);
        }
        return switch (rarity) {
            case COMMON -> Color.fromRGB(235, 235, 235);
            case UNCOMMON -> Color.fromRGB(96, 230, 96);
            case RARE -> Color.fromRGB(96, 140, 255);
            case EPIC -> Color.fromRGB(176, 84, 232);
            case LEGENDARY -> Color.fromRGB(255, 176, 32);
            case MYTHIC -> Color.fromRGB(255, 110, 230);
            case AETHERED -> Color.fromRGB(176, 20, 40);
        };
    }

    private String formatRarity(Object rarity) {
        String text = rarity.toString().toLowerCase();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private String formatVariant(PetVariant variant) {
        String text = variant.toString().toLowerCase();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private String formatCapability(ItemCapability capability) {
        String text = capability.toString().toLowerCase().replace("_", " ");
        StringBuilder result = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            result.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1))
                    .append(' ');
        }
        return result.toString().trim();
    }

    private String formatValue(double value) {
        return String.format("%.2f", value);
    }

    private String formatChance(double chance) {
        if (chance == Math.floor(chance)) {
            return String.format("%.0f%%", chance);
        }
        return String.format("%.2f%%", chance);
    }

    private String getRarityColor(Object rarity) {
        return switch (rarity.toString()) {
            case "COMMON" -> ChatColor.WHITE.toString();
            case "UNCOMMON" -> ChatColor.GREEN.toString();
            case "RARE" -> ChatColor.BLUE.toString();
            case "EPIC" -> ChatColor.DARK_PURPLE.toString();
            case "LEGENDARY" -> ChatColor.GOLD.toString();
            case "MYTHIC" -> ChatColor.LIGHT_PURPLE.toString();
            case "AETHERED" -> ChatColor.DARK_RED.toString();
            default -> ChatColor.WHITE.toString();
        };
    }
}
