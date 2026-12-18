package de.aetherion.dungeons.run.mob;

import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.dungeons.run.mob.move.Moves;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The monsters of one run. A monster is a vanilla carrier that is never seen or heard as itself (silent, bare,
 * nothing dropped, never burning) with its own pool of health, dressed in its modelled body when BossEngine has
 * one, under a plate with its name and health.
 */
public final class Monsters {

    private final MoveKit kit;
    private final Tactics tactics;
    private int age;
    private final NamespacedKey hpKey;
    private final NamespacedKey maxKey;
    private final Map<UUID, Monster> alive = new HashMap<>();
    private Consumer<Monster> onDeath = monster -> { };

    public Monsters(MoveKit kit) {
        this.kit = kit;
        this.tactics = new Tactics(kit);
        this.hpKey = new NamespacedKey(kit.plugin, "dungeon_hp");
        this.maxKey = new NamespacedKey(kit.plugin, "dungeon_max_hp");
    }

    public void onDeath(Consumer<Monster> listener) {
        this.onDeath = listener;
    }

    public Monster of(Entity entity) {
        return entity == null ? null : alive.get(entity.getUniqueId());
    }

    public List<Monster> all() {
        return new ArrayList<>(alive.values());
    }

    public int inRoom(int room) {
        int n = 0;
        for (Monster monster : alive.values()) {
            if (monster.room == room && !monster.thing && monster.alive()) {
                n++;
            }
        }
        return n;
    }

    /** Spawns a monster of a kind with {@code health} (the party's share already counted). */
    public Monster spawn(MonsterKind kind, Location at, int room, double health, boolean thing) {
        EntityType type;
        try {
            type = EntityType.valueOf(kind.entity());
        } catch (IllegalArgumentException e) {
            type = EntityType.ZOMBIE;
        }
        Class<? extends Entity> carrier = type.getEntityClass();
        if (carrier == null || !Mob.class.isAssignableFrom(carrier)) {
            carrier = Zombie.class;
        }
        double vanillaMax = Math.max(1.0, Math.min(1024.0, health));
        Entity spawned = at.getWorld().spawn(at, carrier, entity -> {
            Mob mob = (Mob) entity;
            mob.setSilent(true);
            mob.setPersistent(false);
            mob.setRemoveWhenFarAway(false);
            mob.setCanPickupItems(false);
            mob.setLootTable(null);
            if (mob instanceof Ageable ageable) {
                ageable.setAdult();
            }
            if (mob instanceof Zombie zombie) {
                zombie.setShouldBurnInDay(false);
            }
            if (mob instanceof AbstractSkeleton skeleton) {
                skeleton.setShouldBurnInDay(false);
            }
            if (mob instanceof Wolf wolf) {
                wolf.setAngry(true);
            }
            EntityEquipment equipment = mob.getEquipment();
            if (equipment != null) {
                equipment.clear();
            }
            set(mob, Attribute.GENERIC_MAX_HEALTH, vanillaMax);
            mob.setHealth(vanillaMax);
            set(mob, Attribute.GENERIC_MOVEMENT_SPEED, thing ? 0.0 : kind.speed());
            set(mob, Attribute.GENERIC_FOLLOW_RANGE, kit.table.followRange);
            set(mob, Attribute.GENERIC_KNOCKBACK_RESISTANCE, thing ? 1.0 : kind.knockbackResist());
            set(mob, Attribute.GENERIC_SCALE, kind.scale());
            set(mob, Attribute.GENERIC_ARMOR, 0.0);
            set(mob, Attribute.GENERIC_ARMOR_TOUGHNESS, 0.0);
            var data = mob.getPersistentDataContainer();
            data.set(AetherKeys.DUNGEON_MOB, PersistentDataType.STRING, kind.id());
            data.set(hpKey, PersistentDataType.DOUBLE, health);
            data.set(maxKey, PersistentDataType.DOUBLE, health);
            if (thing) {
                mob.setAI(false);
                mob.setInvisible(true);
            } else if (kit.table.tactics.on()) {
                Tactics.tame(mob);
            }
        });
        Mob mob = (Mob) spawned;
        Monster monster = new Monster(mob, kind, room, health);
        monster.thing = thing;
        BossSpawnAccess bosses = AetherServices.bosses();
        if (!thing && bosses != null) {
            try {
                if (bosses.hasBody(kind.body())) {
                    bosses.dress(mob, kind.body());
                }
            } catch (RuntimeException | LinkageError e) {
                kit.plugin.getLogger().warning("No body for " + kind.id() + ": " + e.getMessage());
            }
        }
        plates(monster);
        alive.put(mob.getUniqueId(), monster);
        return monster;
    }

    private static void set(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    // ------------------------------------------------------------------ plates

    private void plates(Monster monster) {
        monster.plateEn = plate(monster);
        monster.plateDe = plate(monster);
        monster.plateDe.setVisibleByDefault(false);
        monster.mob.addPassenger(monster.plateEn);
        monster.mob.addPassenger(monster.plateDe);
        for (Player player : monster.mob.getWorld().getPlayers()) {
            show(monster, player);
        }
        refresh(monster);
    }

    private TextDisplay plate(Monster monster) {
        float scale = kit.table.plateScale;
        return monster.mob.getWorld().spawn(monster.mob.getLocation(), TextDisplay.class, d -> {
            d.setPersistent(false);
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.setSeeThrough(false);
            d.setDefaultBackground(false);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setViewRange(kit.table.plateViewRange);
            d.setTransformation(new Transformation(new Vector3f(0f, kit.table.plateLift, 0f), new Quaternionf(),
                    new Vector3f(scale, scale, scale), new Quaternionf()));
        });
    }

    /** Each player reads the plate of their own language. */
    public void show(Monster monster, Player player) {
        boolean german = AetherServices.german(player);
        if (monster.plateEn == null || monster.plateDe == null) {
            return;
        }
        if (german) {
            player.hideEntity(kit.plugin, monster.plateEn);
            player.showEntity(kit.plugin, monster.plateDe);
        } else {
            player.showEntity(kit.plugin, monster.plateEn);
            player.hideEntity(kit.plugin, monster.plateDe);
        }
    }

    public void showAll(Player player) {
        for (Monster monster : alive.values()) {
            show(monster, player);
        }
    }

    private void refresh(Monster monster) {
        if (monster.plateEn != null && monster.plateEn.isValid()) {
            monster.plateEn.text(text(monster, monster.kind.name()));
        }
        if (monster.plateDe != null && monster.plateDe.isValid()) {
            monster.plateDe.text(text(monster, kit.table.german(monster.kind.name())));
        }
    }

    private Component text(Monster monster, String name) {
        int cells = kit.table.plateCells;
        int full = (int) Math.ceil(monster.share() * cells);
        String bar = "§c" + "▌".repeat(Math.max(0, full)) + "§8" + "▌".repeat(Math.max(0, cells - full));
        MonsterKind.Role role = monster.kind.role();
        String head = monster.thing ? "§f" + name : role.color + role.icon + " §f" + name;
        return LegacyComponentSerializer.legacySection().deserialize(head + "\n" + bar);
    }

    // ------------------------------------------------------------------ hits and death

    /**
     * A hit on a monster goes to its own pool: returns the damage the vanilla event must carry (0 while the
     * monster lives, a killing blow when the pool is empty). {@code damage} is what the attacker dealt.
     */
    public double hurt(Monster monster, Entity attacker, double damage) {
        if (!monster.alive() || damage <= 0.0) {
            return 0.0;
        }
        tactics.hurt(monster, attacker, all(), age);
        double taken = damage * (1.0 - Math.max(0.0, Math.min(0.9, monster.hardened)));
        for (String id : monster.kind.moves()) {
            Move move = Moves.of(id);
            MoveSpec spec = kit.table.move(id);
            if (move != null && spec != null) {
                taken = move.taken(monster, spec, kit, attacker, taken);
            }
        }
        // the real hit for this tick, the way BossEngine leaves it for the damage numbers
        monster.mob.setMetadata("aetherion_boss_hit", new FixedMetadataValue(kit.plugin,
                new double[] {kit.plugin.getServer().getCurrentTick(), taken}));
        monster.health -= taken;
        monster.mob.getPersistentDataContainer().set(hpKey, PersistentDataType.DOUBLE, monster.health);
        if (monster.health <= 0.0) {
            monster.health = 0.0;
            refresh(monster);
            // the carrier dies of this hit; should anything soften the blow, it dies a tick later all the same
            kit.plugin.getServer().getScheduler().runTask(kit.plugin, () -> {
                if (monster.dead) {
                    return;
                }
                if (monster.mob.isValid() && !monster.mob.isDead()) {
                    monster.mob.setNoDamageTicks(0);
                    monster.mob.setHealth(0.0);
                }
                slay(monster);
            });
            return Math.max(monster.mob.getHealth() + 1.0, 50.0);
        }
        AttributeInstance max = monster.mob.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        double vanillaMax = max == null ? 20.0 : max.getValue();
        try {
            monster.mob.setHealth(Math.max(1.0, vanillaMax * monster.share()));
        } catch (IllegalArgumentException ignored) {
            // the attribute changed under us: the pool is what counts
        }
        refresh(monster);
        return 0.0;
    }

    /** The carrier died (or is taken away): plates and running move go, the room hears of it. */
    public void died(Monster monster, boolean burst) {
        if (monster.dead) {
            return;
        }
        monster.dead = true;
        alive.remove(monster.mob.getUniqueId());
        if (monster.action != null) {
            monster.action.end();
            monster.action = null;
        }
        for (Object note : monster.notes.values()) {
            if (note instanceof Entity entity && entity.isValid()) {
                entity.remove();
            }
        }
        if (monster.plateEn != null) {
            monster.plateEn.remove();
        }
        if (monster.plateDe != null) {
            monster.plateDe.remove();
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        if (burst && bosses != null) {
            try {
                bosses.burst(monster.mob);
            } catch (RuntimeException | LinkageError ignored) {
                // no body on this backend
            }
        }
        kit.sounds.at(monster.mob.getLocation(), monster.thing ? "banner-fall" : "mob-death");
        onDeath.accept(monster);
    }

    /** Takes a monster out of the run at once (a cinderling that burst, a banner whose room is won). */
    public void slay(Monster monster) {
        if (monster.dead) {
            return;
        }
        died(monster, true);
        if (monster.mob.isValid()) {
            monster.mob.remove();
        }
    }

    public void clear() {
        for (Monster monster : all()) {
            monster.dead = true;
            if (monster.action != null) {
                monster.action.end();
            }
            if (monster.plateEn != null) {
                monster.plateEn.remove();
            }
            if (monster.plateDe != null) {
                monster.plateDe.remove();
            }
            if (monster.mob.isValid()) {
                monster.mob.remove();
            }
        }
        alive.clear();
    }

    // ------------------------------------------------------------------ what they do

    /** Every tick. */
    public void tick(int age) {
        this.age = age;
        List<Player> living = kit.host.living();
        List<Monster> everyone = all();
        for (Monster monster : everyone) {
            if (!monster.alive()) {
                died(monster, false);
                continue;
            }
            if (monster.thing) {
                continue;
            }
            brain(monster, living, everyone, age);
        }
        if (age % 10 == 0) {
            harden();
        }
    }

    /** The monster's plain blow landed on a player. */
    public void struck(Monster monster) {
        tactics.struck(monster, age);
    }

    private void brain(Monster monster, List<Player> living, List<Monster> everyone, int age) {
        if ((age + monster.stagger) % 10 == 0 || monster.target == null || !living.contains(monster.target)) {
            monster.target = tactics.choose(monster, living, age);
        }
        List<String> ids = monster.kind.moves();
        for (int i = 0; i < ids.size(); i++) {
            if (monster.cooldown[i] > 0) {
                monster.cooldown[i]--;
            }
            Move move = Moves.of(ids.get(i));
            MoveSpec spec = kit.table.move(ids.get(i));
            if (move != null && spec != null && move.passive()) {
                move.passive(monster, spec, kit);
            }
        }
        if (monster.action != null) {
            boolean running;
            try {
                running = monster.action.tick();
            } catch (RuntimeException e) {
                kit.plugin.getLogger().warning(monster.kind.id() + ": a move broke off: " + e);
                running = false;
            }
            if (!running) {
                monster.action = null;
                kit.hold(monster, false);
                monster.mob.setTarget(monster.target);
            }
            return;
        }
        if (monster.target == null || ids.isEmpty() || age % 4 != 0) {
            steer(monster, everyone, age);
            return;
        }
        double distance = monster.mob.getLocation().distance(monster.target.getLocation());
        for (int step = 0; step < ids.size(); step++) {
            int index = (monster.next + step) % ids.size();
            Move move = Moves.of(ids.get(index));
            MoveSpec spec = kit.table.move(ids.get(index));
            if (move == null || spec == null || move.passive() || monster.cooldown[index] > 0
                    || !spec.inRange(distance) || !monster.mob.hasLineOfSight(monster.target)) {
                continue;
            }
            Move.Action action = move.start(monster, monster.target, spec, kit);
            if (action != null) {
                monster.action = action;
                monster.cooldown[index] = spec.cooldown();
                monster.next = (index + 1) % ids.size();
                return;
            }
        }
        steer(monster, everyone, age);
    }

    private void steer(Monster monster, List<Monster> everyone, int age) {
        try {
            tactics.steer(monster, everyone, age);
        } catch (RuntimeException e) {
            // a thought that broke falls back to the plain chase
            monster.mob.setTarget(monster.target);
        }
    }


    /** Monsters near a standing banner shrug off a share of every hit. */
    private void harden() {
        MoveSpec banner = kit.table.move("banner");
        List<Monster> banners = new ArrayList<>();
        for (Monster monster : alive.values()) {
            if (monster.thing && monster.alive()) {
                banners.add(monster);
            }
        }
        for (Monster monster : alive.values()) {
            monster.hardened = 0.0;
            if (monster.thing || banner == null) {
                continue;
            }
            for (Monster thing : banners) {
                double radius = banner.d("radius");
                if (thing.room == monster.room
                        && MoveKit.flatSq(thing.mob.getLocation(), monster.mob.getLocation()) <= radius * radius) {
                    monster.hardened = banner.d("harden");
                    break;
                }
            }
        }
    }
}
