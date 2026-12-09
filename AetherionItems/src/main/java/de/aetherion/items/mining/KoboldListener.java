package de.aetherion.items.mining;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.MiningAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.util.InventoryDrops;

import com.destroystokyo.paper.entity.Pathfinder;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Kobold of the deep shafts (Robb 2026-12-09: "eigene Custom Monster ... mit eigenem Körper, eigenen Sounds",
 * the plan: "seltene Monster nur in den tiefen Schächten"). The mine spirit of the old miners' tales, the one cobalt
 * is named after: it helps itself to the ore of honest people.
 *
 * <p>Deep on the Mining Isle (from the Deep Works down), now and then a struck ore lets one out: it climbs out of
 * the vein with a sack of that vein's ore on its back, chuckles, and runs. It never comes to blows, but it looks
 * back and throws a stone at whoever is close behind it. Every blow with a pickaxe shakes some ore out of the sack
 * and makes it bolt;
 * bring it down and the sack bursts (that ore, coins, Mining EXP). After half a minute it sinks into the rock, ore
 * and all. One at a time per miner, and a pause of some minutes after each.
 *
 * <p>Underneath it is an unseen, silent baby zombie without any goals of its own (this class walks it); its body
 * and its voice are {@link BipedBody#KOBOLD}. It wears the Ore Troll's rule: only a pickaxe hurts it
 * ({@link OreTrollListener} holds that gate for both). Everything it says to a player is a note of the HUD.
 */
public final class KoboldListener implements Listener {

    public static final String DISPLAY = "Kobold";
    private static final double MAX_HP = 24.0d;
    /** A stone that lands: a tap, not a wound. */
    private static final double PEBBLE_DAMAGE = 2.0d;
    private static final int RISE_TICKS = 16;
    private static final int PEBBLE_FLIGHT = 9;
    private static final double RUN_SPEED = 0.215d;
    /** Struck, it bolts: for this long it outruns a running miner. */
    private static final int BOLT_TICKS = 30;

    private final JavaPlugin plugin;
    private final NamespacedKey tag;
    private final NamespacedKey seenKey;
    private final BipedBody look;
    private final Map<UUID, Run> live = new ConcurrentHashMap<>();
    /** Per miner: not before this time (ms) does the next one come. */
    private final Map<UUID, Long> pause = new ConcurrentHashMap<>();
    private final List<Pebble> pebbles = new ArrayList<>();

    /** One Kobold on the run. */
    private static final class Run {
        final Zombie kobold;
        final UUID owner;
        final Material ore;
        int age;
        int nextMove;
        int nextThrow;
        /** A throw wound up: ticks until the stone leaves the hand, 0 when none is. */
        int windUp;
        int shaken;

        Run(Zombie kobold, UUID owner, Material ore) {
            this.kobold = kobold;
            this.owner = owner;
            this.ore = ore;
            this.nextThrow = 50 + ThreadLocalRandom.current().nextInt(30);
        }
    }

    /** A thrown stone on its arc. */
    private static final class Pebble {
        final ItemDisplay stone;
        final UUID thrower;
        final Vector from;
        final Vector to;
        int age;

        Pebble(ItemDisplay stone, UUID thrower, Vector from, Vector to) {
            this.stone = stone;
            this.thrower = thrower;
            this.from = from;
            this.to = to;
        }
    }

    public KoboldListener(JavaPlugin plugin) {
        this.plugin = plugin;
        this.tag = key();
        this.seenKey = ItemKeys.key("kobold_seen");
        this.look = new BipedBody(plugin, BipedBody.KOBOLD);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private static NamespacedKey key() {
        return ItemKeys.key("kobold");
    }

    public static boolean isKobold(Entity entity) {
        return entity instanceof LivingEntity living
                && living.getPersistentDataContainer().has(key(), PersistentDataType.BYTE);
    }

    // ------------------------------------------------------------------ settings

    private boolean enabled() {
        return plugin.getConfig().getBoolean("kobold.enabled", true);
    }

    private double chance() {
        return plugin.getConfig().getDouble("kobold.chance", 0.012d);
    }

    /** Until a miner has seen their first one it comes sooner, so that nobody mines for an hour without it. */
    private double firstChance() {
        return plugin.getConfig().getDouble("kobold.first-chance", 0.05d);
    }

    private long pauseMillis() {
        return Math.max(0L, plugin.getConfig().getLong("kobold.pause-seconds", 420L)) * 1000L;
    }

    /** The Deep Works' ring lies at y -36: from a little above it down to the floor. */
    private int topY() {
        return plugin.getConfig().getInt("kobold.top-y", -20);
    }

    private int lifeTicks() {
        return Math.max(10, plugin.getConfig().getInt("kobold.seconds", 30)) * 20;
    }

    // ------------------------------------------------------------------ where it comes from

    /** A struck ore may let one out (from the harvest, after the ore has paid). */
    public void maybeSpawn(Player player, Location at, Material ore, boolean vacuumed) {
        if (player == null || at == null || at.getWorld() == null || !enabled() || loot(ore) == null) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE || at.getBlockY() > topY() || !onIsle(at)) {
            return;
        }
        UUID id = player.getUniqueId();
        if (running(id) || System.currentTimeMillis() < pause.getOrDefault(id, 0L)) {
            return;
        }
        boolean first = !player.getPersistentDataContainer().has(seenKey, PersistentDataType.BYTE);
        double roll = !vacuumed && first ? firstChance() : chance();
        if (ThreadLocalRandom.current().nextDouble() >= roll) {
            return;
        }
        Location vein = at.clone();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && !running(id)) {
                spawn(OreTrollListener.crawlOutSpot(vein, player), player, ore);
            }
        });
    }

    private static boolean onIsle(Location at) {
        try {
            MiningAccess mining = AetherServices.mining();
            return mining != null && mining.onMineIsle(at);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private boolean running(UUID owner) {
        for (Run run : live.values()) {
            if (run.owner.equals(owner)) {
                return true;
            }
        }
        return false;
    }

    /** What its sack holds for a vein of this ore: what that ore pays, or null for a block no Kobold cares for. */
    static Material loot(Material ore) {
        if (ore == null) {
            return null;
        }
        String name = ore.name();
        if (name.startsWith("DEEPSLATE_")) {
            name = name.substring("DEEPSLATE_".length());
        }
        return switch (name) {
            case "COAL_ORE" -> Material.COAL;
            case "IRON_ORE" -> Material.IRON_INGOT;
            case "COPPER_ORE" -> Material.COPPER_INGOT;
            case "GOLD_ORE" -> Material.GOLD_INGOT;
            case "REDSTONE_ORE" -> Material.REDSTONE;
            case "LAPIS_ORE" -> Material.LAPIS_LAZULI;
            case "EMERALD_ORE" -> Material.EMERALD;
            case "DIAMOND_ORE" -> Material.DIAMOND;
            case "AMETHYST_CLUSTER" -> Material.AMETHYST_SHARD;
            default -> null;
        };
    }

    /** How much of it the whole sack is worth: the dearer the ore, the less. */
    static int sack(Material loot) {
        return switch (loot) {
            case DIAMOND, EMERALD -> 4;
            case GOLD_INGOT, LAPIS_LAZULI, REDSTONE, AMETHYST_SHARD -> 8;
            case IRON_INGOT, COPPER_INGOT -> 12;
            default -> 16;
        };
    }

    /** Lets one out at {@code at} for {@code owner} (also the DEV menu's button). */
    public LivingEntity spawn(Location at, Player owner, Material ore) {
        if (at == null || at.getWorld() == null || owner == null) {
            return null;
        }
        Material vein = loot(ore) == null ? Material.IRON_ORE : ore;
        Location spot = at.clone();
        Vector toOwner = owner.getLocation().toVector().subtract(spot.toVector());
        if (toOwner.lengthSquared() > 0.001) {
            spot.setDirection(toOwner);
        }
        Zombie kobold = at.getWorld().spawn(spot, Zombie.class, CreatureSpawnEvent.SpawnReason.CUSTOM, zombie -> {
            zombie.setBaby(true);
            zombie.setShouldBurnInDay(false);
            zombie.setCanPickupItems(false);
            zombie.setRemoveWhenFarAway(false);
            // it lives half a minute: nothing of it is ever saved with a chunk
            zombie.setPersistent(false);
            // unseen and silent: BipedBody draws the Kobold over it and gives it its voice
            zombie.setSilent(true);
            zombie.setInvisible(true);
            zombie.customName(net.kyori.adventure.text.Component.text(DISPLAY,
                    net.kyori.adventure.text.format.NamedTextColor.AQUA));
            zombie.setCustomNameVisible(true);
            zombie.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1);
            if (zombie.getEquipment() != null) {
                zombie.getEquipment().clear();
            }
            attr(zombie, Attribute.GENERIC_MAX_HEALTH, MAX_HP);
            attr(zombie, Attribute.GENERIC_ATTACK_DAMAGE, 0.0d);
            // with a baby's half again on top: a little faster than a miner walks, slower than one runs
            attr(zombie, Attribute.GENERIC_MOVEMENT_SPEED, RUN_SPEED);
            zombie.setHealth(MAX_HP);
        });
        if (kobold == null || !kobold.isValid()) {
            return null;
        }
        // it hunts nobody and wanders nowhere on its own: every step is this class's
        Bukkit.getMobGoals().removeAllGoals(kobold);
        kobold.setTarget(null);
        Run run = new Run(kobold, owner.getUniqueId(), vein);
        live.put(kobold.getUniqueId(), run);
        look.dress(kobold);
        look.watch(kobold, owner);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (kobold.isValid() && !kobold.isDead()) {
                de.aetherion.items.world.WildlifeLooks.attachOreTroll(kobold);
            }
        });
        owner.getPersistentDataContainer().set(seenKey, PersistentDataType.BYTE, (byte) 1);
        boolean de = OreTrollListener.german(owner);
        OreTrollListener.note(owner, de ? "Ein Kobold!" : "A Kobold!",
                de ? "Er hat Erz aus deiner Ader." : "It took ore from your vein.",
                de ? "Erwisch ihn mit der Spitzhacke." : "Catch it with your pickaxe.");
        return kobold;
    }

    // ------------------------------------------------------------------ every tick

    private void tick() {
        if (!live.isEmpty()) {
            Iterator<Run> it = live.values().iterator();
            while (it.hasNext()) {
                Run run = it.next();
                if (!run.kobold.isValid() || run.kobold.isDead()) {
                    it.remove();
                    continue;
                }
                if (!look.wears(run.kobold)) {
                    // on its way into the ground
                    continue;
                }
                run.age++;
                Player owner = Bukkit.getPlayer(run.owner);
                boolean lost = owner == null || !owner.isOnline() || !owner.getWorld().equals(run.kobold.getWorld())
                        || owner.getLocation().distanceSquared(run.kobold.getLocation()) > 48 * 48;
                if (lost || run.age >= lifeTicks()) {
                    leave(run, owner);
                    continue;
                }
                if (run.age < RISE_TICKS) {
                    continue;
                }
                Player near = nearest(run.kobold.getLocation(), 24.0);
                look.watch(run.kobold, near != null ? near : owner);
                if (--run.nextMove <= 0 || !run.kobold.getPathfinder().hasPath()) {
                    run.nextMove = 12;
                    flee(run, near != null ? near : owner);
                }
                throwing(run, near);
            }
        }
        if (!pebbles.isEmpty()) {
            Iterator<Pebble> it = pebbles.iterator();
            while (it.hasNext()) {
                Pebble pebble = it.next();
                if (!fly(pebble)) {
                    pebble.stone.remove();
                    it.remove();
                }
            }
        }
    }

    /** It has had enough: into the rock with it, and the miner waits a while for the next. */
    private void leave(Run run, Player owner) {
        look.burrow(run.kobold);
        pause.put(run.owner, System.currentTimeMillis() + pauseMillis());
        if (owner != null && owner.isOnline()) {
            boolean de = OreTrollListener.german(owner);
            OreTrollListener.note(owner, de ? "Der Kobold ist weg" : "The Kobold is gone",
                    de ? "Im Fels verschwunden, samt Erz." : "Into the rock, ore and all.");
        }
    }

    /**
     * Away from whoever is after it: of a ring of spots about nine blocks off it takes the one farthest from the
     * hunter that it can walk to. With its back to the wall it stays and throws.
     */
    private void flee(Run run, Player from) {
        Zombie kobold = run.kobold;
        Location here = kobold.getLocation();
        if (from == null) {
            return;
        }
        Pathfinder walker = kobold.getPathfinder();
        Location hunter = from.getLocation();
        double start = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        Pathfinder.PathResult best = null;
        double bestScore = here.distanceSquared(hunter) + 4.0;
        for (int i = 0; i < 8; i++) {
            double turn = start + Math.PI * 2 * i / 8;
            Location spot = stand(here.clone().add(Math.cos(turn) * 9.0, 0, Math.sin(turn) * 9.0));
            if (spot == null) {
                continue;
            }
            double score = spot.distanceSquared(hunter);
            if (score <= bestScore) {
                continue;
            }
            Pathfinder.PathResult path = walker.findPath(spot);
            if (path == null || path.getFinalPoint() == null) {
                continue;
            }
            // where the walk really ends counts, not where it was meant to
            double reached = path.getFinalPoint().distanceSquared(hunter);
            if (reached > bestScore) {
                bestScore = reached;
                best = path;
            }
        }
        if (best != null) {
            walker.moveTo(best, 1.0);
        }
    }

    /** A spot to stand on at or near {@code at}: free at the feet and the head, ground under it, within three up or down. */
    private static Location stand(Location at) {
        World world = at.getWorld();
        int x = at.getBlockX();
        int z = at.getBlockZ();
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        for (int dy : new int[] {0, -1, 1, -2, 2, -3, 3}) {
            int y = at.getBlockY() + dy;
            Block feet = world.getBlockAt(x, y, z);
            if (feet.isPassable() && !feet.isLiquid() && world.getBlockAt(x, y + 1, z).isPassable()
                    && world.getBlockAt(x, y - 1, z).getType().isSolid()) {
                return new Location(world, x + 0.5, y, z + 0.5);
            }
        }
        return null;
    }

    private static Player nearest(Location at, double range) {
        Player best = null;
        double bestDist = range * range;
        for (Player player : at.getWorld().getPlayers()) {
            if (!player.isOnline() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            double dist = player.getLocation().distanceSquared(at);
            if (dist <= bestDist) {
                bestDist = dist;
                best = player;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ the stones it throws

    private void throwing(Run run, Player near) {
        Zombie kobold = run.kobold;
        if (run.windUp > 0) {
            if (--run.windUp == 0 && near != null && near.getWorld().equals(kobold.getWorld())) {
                launch(kobold, near);
            }
            return;
        }
        if (--run.nextThrow > 0) {
            return;
        }
        run.nextThrow = 55 + ThreadLocalRandom.current().nextInt(35);
        if (near == null || near.getLocation().distanceSquared(kobold.getLocation()) > 9.0 * 9.0
                || !kobold.hasLineOfSight(near)) {
            return;
        }
        // arms up (the body's strike), the stone leaves the hand as they come down
        look.punch(kobold);
        run.windUp = 4;
    }

    private void launch(Zombie kobold, Player at) {
        Location hand = kobold.getLocation().add(0, 0.75, 0);
        Vector to = at.getLocation().add(0, 1.0, 0).toVector();
        ItemDisplay stone = kobold.getWorld().spawn(hand, ItemDisplay.class, d -> {
            ItemStack item = new ItemStack(Material.POPPED_CHORUS_FRUIT);
            item.editMeta(meta -> meta.setCustomModelData(BipedBody.TROLL.chunk()));
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setPersistent(false);
            d.setTeleportDuration(1);
            d.setViewRange(0.6f);
            d.setTransformationMatrix(new Matrix4f().scale(0.45f));
            d.addScoreboardTag(BipedBody.TAG);
        });
        kobold.getWorld().playSound(hand, Sound.ENTITY_SNOWBALL_THROW, SoundCategory.HOSTILE, 0.7f, 0.7f);
        pebbles.add(new Pebble(stone, kobold.getUniqueId(), hand.toVector(), to));
    }

    /** One tick of a stone's arc; false when it has landed (or lost its world). */
    private boolean fly(Pebble pebble) {
        if (!pebble.stone.isValid()) {
            return false;
        }
        pebble.age++;
        double t = Math.min(1.0, pebble.age / (double) PEBBLE_FLIGHT);
        Vector at = pebble.from.clone().multiply(1.0 - t).add(pebble.to.clone().multiply(t));
        at.setY(at.getY() + Math.sin(t * Math.PI) * 0.9);
        World world = pebble.stone.getWorld();
        Location spot = at.toLocation(world);
        pebble.stone.teleport(spot);
        if (t < 1.0) {
            return true;
        }
        world.playSound(spot, Sound.BLOCK_STONE_HIT, SoundCategory.HOSTILE, 0.8f, 1.2f);
        Entity thrower = Bukkit.getEntity(pebble.thrower);
        for (Player player : world.getPlayers()) {
            if (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE) {
                // who stepped aside in time is missed
                if (player.getLocation().add(0, 1.0, 0).distanceSquared(spot) <= 1.2 * 1.2) {
                    if (thrower != null && thrower.isValid()) {
                        player.damage(PEBBLE_DAMAGE, thrower);
                    } else {
                        player.damage(PEBBLE_DAMAGE);
                    }
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ blows and the end

    /** A blow that stood and did not bring it down: it yelps, some ore falls out of the sack, and it darts off. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity kobold) || !isKobold(kobold)) {
            return;
        }
        Run run = live.get(kobold.getUniqueId());
        if (run == null || event.getFinalDamage() <= 0 || kobold.getHealth() - event.getFinalDamage() <= 0) {
            return;
        }
        look.flinch(kobold);
        run.nextMove = 0;
        kobold.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, BOLT_TICKS, 0, false, false, false));
        if (event instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Player striker && run.shaken < 3) {
            run.shaken++;
            Material loot = loot(run.ore);
            if (loot != null) {
                InventoryDrops.give(striker, new ItemStack(loot, Math.max(1, sack(loot) / 8)), kobold.getLocation());
                striker.playSound(kobold.getLocation(), Sound.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.6f, 1.4f);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!isKobold(event.getEntity())) {
            return;
        }
        Run run = live.remove(event.getEntity().getUniqueId());
        event.getDrops().clear();
        event.setDroppedExp(0);
        look.crumble(event.getEntity());
        Player killer = event.getEntity().getKiller();
        if (run == null || killer == null) {
            return;
        }
        pause.put(run.owner, System.currentTimeMillis() + pauseMillis());
        Material loot = loot(run.ore);
        int amount = loot == null ? 0 : sack(loot);
        if (amount > 0) {
            InventoryDrops.give(killer, new ItemStack(loot, amount), event.getEntity().getLocation());
        }
        long coins = Math.max(0L, plugin.getConfig().getLong("kobold.coins", 250L));
        int xp = Math.max(0, plugin.getConfig().getInt("kobold.xp", 200));
        AetherionItems items = AetherionItems.getInstance();
        if (items != null) {
            if (coins > 0 && items.getCoins() != null) {
                items.getCoins().add(killer, coins);
            }
            if (xp > 0 && items.getSkills() != null) {
                items.getSkills().grantGatherBonus(killer, AetherSkill.Category.MINING, xp);
            }
        }
        killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.7f, 0.8f);
        boolean de = OreTrollListener.german(killer);
        OreTrollListener.note(killer, de ? "Kobold erwischt" : "Kobold caught",
                de ? "Sein Sack platzt: +" + amount + " Erz" : "Its sack bursts: +" + amount + " ore",
                "+" + coins + (de ? " Münzen · +" : " coins · +") + xp + (de ? " Mining-EXP" : " Mining EXP"));
    }

    /** A Kobold that comes back with a chunk belongs to no run: away with it. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (isKobold(entity) && !live.containsKey(entity.getUniqueId())) {
                entity.remove();
            }
        }
    }

    /** Plugin stop: the Kobolds, their bodies and their stones go with it. */
    public void shutdown() {
        look.shutdown();
        for (Run run : live.values()) {
            run.kobold.remove();
        }
        live.clear();
        for (Pebble pebble : pebbles) {
            pebble.stone.remove();
        }
        pebbles.clear();
    }

    private static void attr(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }
}
