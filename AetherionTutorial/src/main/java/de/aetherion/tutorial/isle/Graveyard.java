package de.aetherion.tutorial.isle;

import de.aetherion.tutorial.TutorialPlugin;

import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The old graveyard under the Old Watch (2026-12-04, Robb: "das man erstmal alles grob an nem dummy durch geht. und
 * dann sagt er, man solle bei echten monstern testen. DANN is man echt für den boss gewappnet"). After the straw
 * dummy Hilde sends her recruit down here: the dead of these four graves do not rest. They are the mainland's plain
 * zombies (same plate over the head, same health, same blows), they rise out of their graves two at a time, and
 * {@link #GOAL} of them have to be put back.
 *
 * <p>Every zombie belongs to one player: it hunts only them, only they can hurt it, and it leaves with them. They
 * drop nothing (the lesson's pockets stay as the lessons packed them). Nothing sparkles when they rise: the earth
 * is heard, and the dead come up through it.
 *
 * <p>The place is built by the island's generator ({@code tools/isle/site_graves.py}); an island that was built
 * before it gets its blocks from a deploy bundle and its marks from this jar ({@code isle/graveyard.json}). Where
 * the lychgate does not stand, {@link #open()} is false and the lessons go straight on to the Flat.
 */
final class Graveyard implements Listener {

    /** How many have to be put back to rest. */
    static final int GOAL = 4;
    private static final int AT_ONCE = 2;
    private static final int RISE_TICKS = 28;
    private static final double RISE_DEPTH = 1.9;

    private record Rising(Zombie mob, Location top, long from) {
    }

    private final TutorialPlugin plugin;
    private final Isle isle;
    /** Which player each zombie that is out belongs to. */
    private final Map<UUID, UUID> owner = new HashMap<>();
    private final Map<UUID, Zombie> mobs = new HashMap<>();
    /** The tick from which the next one may rise for a player. */
    private final Map<UUID, Long> next = new HashMap<>();
    private final List<Rising> rising = new ArrayList<>();
    private int turn;
    private boolean built;
    private long looked;
    private boolean eased;

    Graveyard(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    /**
     * The graveyard stands, and the combat kit on this server knows lesson mobs. While it does not stand it is
     * looked for again every half minute (its blocks may arrive after the server is up).
     */
    boolean open() {
        if (built) {
            return true;
        }
        long now = plugin.getServer().getCurrentTick();
        if (looked != 0L && now - looked < 600L) {
            return false;
        }
        boolean first = looked == 0L;
        looked = Math.max(1L, now);
        built = stands();
        if (!built && first) {
            plugin.getLogger().warning("[Morningbell] The old graveyard does not stand (no lychgate at its mark, "
                    + "or an Items build without lesson mobs): Hilde sends her recruits straight to the Flat.");
        } else if (built && !first) {
            plugin.getLogger().info("[Morningbell] The old graveyard stands now: Hilde sends her recruits there.");
        }
        return built;
    }

    private boolean stands() {
        Location gate = isle.marks().block(isle.world(), "graveyard_gate");
        if (gate == null || !isle.marks().has("graveyard") || !isle.marks().has("grave_1")) {
            return false;
        }
        try {
            de.aetherion.items.world.WildlifeLooks.isLessonMob(null);
        } catch (LinkageError ex) {
            return false;
        }
        // the lychgate's posts stand one step in from the mark, left and right of the way in
        for (int dx = -1; dx <= 2; dx++) {
            if (Tag.LOGS.isTagged(gate.clone().add(dx, 0, 1).getBlock().getType())) {
                return true;
            }
        }
        return false;
    }

    Location centre() {
        return isle.marks().at(isle.world(), "graveyard");
    }

    /** How many of this player's dead are out. */
    private List<Zombie> of(Player player) {
        List<Zombie> out = new ArrayList<>();
        for (Map.Entry<UUID, UUID> e : owner.entrySet()) {
            if (e.getValue().equals(player.getUniqueId())) {
                Zombie mob = mobs.get(e.getKey());
                if (mob != null && mob.isValid()) {
                    out.add(mob);
                }
            }
        }
        return out;
    }

    /**
     * Twice a second while the step runs: the dead rise while the player is in the graveyard and fewer than
     * {@link #AT_ONCE} of theirs are out; they lie down again when the player walks away.
     *
     * @param fallen how many this player has put back already
     */
    void tend(Player player, int fallen, long tick) {
        Location centre = centre();
        if (centre == null || !open()) {
            return;
        }
        mobs.values().removeIf(mob -> !mob.isValid());
        owner.keySet().retainAll(mobs.keySet());
        List<Zombie> mine = of(player);
        double away = player.getWorld() == centre.getWorld() ? player.getLocation().distance(centre) : Double.MAX_VALUE;
        if (away > 26.0) {
            if (!mine.isEmpty()) {
                clear(player);
            }
            return;
        }
        for (Zombie mob : mine) {
            // one that fell off the wall to the shore, or was led away: it lies down, another rises
            if (mob.getLocation().distance(centre) > 16.0 || mob.isInWater()) {
                drop(mob);
            } else if (mob.hasAI() && mob.getTarget() != player) {
                mob.setTarget(player);
            }
        }
        mine = of(player);
        double reach = isle.marks().radius("graveyard", 6.0) + (mine.isEmpty() && fallen == 0 ? 1.5 : 6.0);
        if (away > reach || mine.size() >= Math.min(AT_ONCE, GOAL - fallen) || tick < next.getOrDefault(player.getUniqueId(), 0L)) {
            return;
        }
        Location grave = grave(player);
        if (grave != null) {
            rise(player, grave, tick);
            next.put(player.getUniqueId(), tick + (mine.isEmpty() ? 30L : 70L));
        }
    }

    /** The next grave in turn that is not right under the player's feet and that nobody is rising from. */
    private Location grave(Player player) {
        List<Location> graves = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            Location at = isle.marks().at(isle.world(), "grave_" + i);
            if (at == null) {
                break;
            }
            graves.add(at);
        }
        if (graves.isEmpty()) {
            return null;
        }
        Location pick = null;
        for (int i = 0; i < graves.size(); i++) {
            Location at = graves.get((turn + i) % graves.size());
            boolean busy = false;
            for (Rising r : rising) {
                busy |= r.top().distanceSquared(at) < 1.0;
            }
            if (busy) {
                continue;
            }
            if (pick == null) {
                pick = at;
            }
            if (at.distanceSquared(player.getLocation()) > 9.0) {
                pick = at;
                turn = (turn + i + 1) % graves.size();
                break;
            }
        }
        return pick;
    }

    private void rise(Player player, Location grave, long tick) {
        World world = grave.getWorld();
        if (!eased && world.getDifficulty() == Difficulty.PEACEFUL) {
            // a peaceful world takes every monster away again in the same tick
            world.setDifficulty(Difficulty.EASY);
            plugin.getLogger().info("[Morningbell] The island's world was peaceful: set to easy, so the graveyard's dead "
                    + "can stand (natural spawns stay off).");
        }
        eased = true;
        Location top = grave.clone();
        top.setYaw(Guide.yaw(top, player.getLocation()));
        top.setPitch(0f);
        Location start = top.clone().subtract(0.0, RISE_DEPTH, 0.0);
        // as it is, not as the game would roll it: no child, no rider, nothing in its hands
        Zombie mob = world.spawn(start, Zombie.class, false, z -> {
            z.setAdult();
            z.setAI(false);
            z.setInvulnerable(true);
            z.setGravity(false);
            z.setPersistent(false);
            z.setRemoveWhenFarAway(false);
            z.setCanPickupItems(false);
            z.setShouldBurnInDay(false);
            z.setCanBreakDoors(false);
            if (z.getEquipment() != null) {
                z.getEquipment().clear();
            }
            z.addScoreboardTag("morningbell_restless");
            // the Restless Sleeper's own body (Items MonsterLooks): the plain zombie is never seen, not even rising
            try {
                if (de.aetherion.items.world.MonsterLooks.wouldDress(EntityType.ZOMBIE)) {
                    de.aetherion.items.world.MonsterLooks.prepare(z);
                }
            } catch (LinkageError ignored) {
                // an Items without monster bodies: it rises as it always did
            }
        });
        if (!mob.isValid()) {
            return;
        }
        try {
            de.aetherion.items.world.WildlifeLooks.lessonMob(mob);
        } catch (LinkageError ex) {
            mob.remove();
            built = false;
            return;
        }
        try {
            if (mob.isInvisible()) {
                de.aetherion.items.world.MonsterLooks.dressNamed(mob, "mob_restless_sleeper");
            }
        } catch (LinkageError ignored) {
            mob.setInvisible(false);
        }
        owner.put(mob.getUniqueId(), player.getUniqueId());
        mobs.put(mob.getUniqueId(), mob);
        rising.add(new Rising(mob, top, tick));
        world.playSound(top, Sound.BLOCK_ROOTED_DIRT_BREAK, SoundCategory.HOSTILE, 1.0f, 0.6f);
        world.playSound(top, Sound.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 0.8f, 0.7f);
    }

    /** Every tick: whoever is rising comes a little further out of the ground, then starts to hunt. */
    void tick(long now) {
        if (rising.isEmpty()) {
            return;
        }
        Iterator<Rising> it = rising.iterator();
        while (it.hasNext()) {
            Rising r = it.next();
            Zombie mob = r.mob();
            if (!mob.isValid()) {
                it.remove();
                continue;
            }
            double k = Math.min(1.0, (now - r.from()) / (double) RISE_TICKS);
            // quick out of the earth, slower at the end
            double up = 1.0 - (1.0 - k) * (1.0 - k);
            Location at = r.top().clone().subtract(0.0, RISE_DEPTH * (1.0 - up), 0.0);
            if (!mob.teleport(at, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS)) {
                mob.eject();
                mob.teleport(at);
            }
            if ((now - r.from()) % 7L == 3L && k < 1.0) {
                at.getWorld().playSound(r.top(), Sound.BLOCK_GRAVEL_BREAK, SoundCategory.HOSTILE, 0.7f, 0.7f);
            }
            if (k >= 1.0) {
                it.remove();
                mob.setGravity(true);
                mob.setInvulnerable(false);
                mob.setAI(true);
                Player player = plugin.getServer().getPlayer(owner.getOrDefault(mob.getUniqueId(), new UUID(0L, 0L)));
                if (player != null && player.getWorld() == mob.getWorld()) {
                    mob.setTarget(player);
                }
            }
        }
    }

    /** It would have been the end for the player: their dead lie down, and wait a moment before they rise again. */
    void breather(Player player) {
        clear(player);
        next.put(player.getUniqueId(), plugin.getServer().getCurrentTick() + 160L);
    }

    /** This player's dead go back into the ground (the step is over, the player left). */
    void clear(Player player) {
        for (Zombie mob : of(player)) {
            drop(mob);
        }
        owner.values().removeIf(id -> id.equals(player.getUniqueId()));
        next.remove(player.getUniqueId());
    }

    void close() {
        for (Zombie mob : new ArrayList<>(mobs.values())) {
            drop(mob);
        }
        owner.clear();
        mobs.clear();
        rising.clear();
        next.clear();
    }

    private void drop(Zombie mob) {
        owner.remove(mob.getUniqueId());
        mobs.remove(mob.getUniqueId());
        rising.removeIf(r -> r.mob() == mob);
        try {
            de.aetherion.items.world.WildlifeLooks.discard(mob);
        } catch (LinkageError ignored) {
            // no plate to take down
        }
        mob.remove();
    }

    private Player ownerOf(Entity entity) {
        UUID id = owner.get(entity.getUniqueId());
        return id == null ? null : plugin.getServer().getPlayer(id);
    }

    // ------------------------------------------------------------------ what the game asks

    /** One of them fell: nothing drops, and the one it belonged to has one fewer to go. */
    @EventHandler(priority = EventPriority.LOW)
    public void onDeath(EntityDeathEvent event) {
        UUID mob = event.getEntity().getUniqueId();
        UUID id = owner.remove(mob);
        if (id == null) {
            return;
        }
        mobs.remove(mob);
        event.getDrops().clear();
        event.setDroppedExp(0);
        Player player = plugin.getServer().getPlayer(id);
        if (player != null) {
            next.put(id, plugin.getServer().getCurrentTick() + 40L);
            isle.director().restlessFell(player);
        }
    }

    /** They hunt the one they rose for, nobody and nothing else. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (!owner.containsKey(event.getEntity().getUniqueId())) {
            return;
        }
        Player player = ownerOf(event.getEntity());
        if (event.getTarget() == null || event.getTarget().equals(player)) {
            return;
        }
        if (player != null && player.getWorld() == event.getEntity().getWorld()) {
            event.setTarget(player);
        } else {
            event.setCancelled(true);
        }
    }

    /** Only the one they rose for can hurt them, and they hurt only that one. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (owner.containsKey(event.getEntity().getUniqueId())) {
            if (damager instanceof Player player && !player.equals(ownerOf(event.getEntity()))) {
                event.setCancelled(true);
            }
        } else if (owner.containsKey(damager.getUniqueId()) && event.getEntity() instanceof Player player
                && !player.equals(ownerOf(damager))) {
            event.setCancelled(true);
        }
    }

    /** A zombie that stood in the sea too long stays what it is (it lies down on the next beat anyway). */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (owner.containsKey(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }
}
