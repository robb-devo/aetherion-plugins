package de.aetherion.items.world;

import com.destroystokyo.paper.entity.ai.VanillaGoal;
import com.destroystokyo.paper.event.entity.WitchReadyPotionEvent;
import com.destroystokyo.paper.event.entity.WitchThrowPotionEvent;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.core.api.Vfx;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Guardian;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Every monster of ours wears a body of its own (Robb 2026-12-11: "so wie die bosse gemacht sind, in dem stil
 * quasi, auch die normalen monster ... nich stumpf zombie"). The bodies are the boss forge's
 * ({@code BossEngine/tools/bossforge/monsters.py}); BossEngine's Wardrobe wears them. This class says who wears
 * which, and keeps the plain mob from ever being seen:
 *
 * <ul>
 *   <li>{@link #prepare} runs inside the spawn call's own function: the mob is invisible, its armour off and what
 *       it holds shown as nothing before it is sent to anybody (Robb: "unsichtbar, bis die textur ... geladen
 *       is"). What the armour and the weapon did stays, as attribute modifiers.</li>
 *   <li>{@link #dress} hands the mob its body once its tier is rolled; a backend without BossEngine or without
 *       the body shows the mob as it is.</li>
 *   <li>What a ranged monster lets fly is its own model, never a vanilla arrow: the arrow is swapped for a
 *       carrier that shows the thrown model and hits as hard as the arrow would have (its damage, its slowness).
 *       A witch's potion flies as a light orb and keeps its brew; a guardian's laser is gone, it spits its lure.
 *       A lamp creature bursts in its own light, without the game's explosion and without breaking a block.</li>
 * </ul>
 *
 * <p>Only the look changes: health, damage, armour, speed, targets and drops stay the mob's (a spider in a body no
 * longer walks up walls, {@link CrawlerGrip}). {@code /monsters}
 * shows the staff how many there are and what they cost, {@code /monsters off} (and {@code monsters.bodies: false}
 * in the config) brings the old look back.
 */
public final class MonsterLooks implements Listener, CommandExecutor, TabCompleter {

    /** Where a monster stands decides who it is. */
    public enum Place {
        /** The Borderlands from Vex to the vial altar (T1), and anywhere else a zone puts hostiles. */
        FRONT,
        /** The deep waste past the altar (T2, T3). */
        WASTE,
        /** Under the Borderlands (T4). */
        CRYPT,
        /** The Mining Isle's deep works. */
        MINE,
        /** What bites on a fishing line, the first five bands. */
        SEA,
        /** ... and the deeper ones. */
        SEA_DEEP,
        /** Morningbell's graveyard (Hilde's lesson). */
        GRAVE
    }

    /** What a hidden mob holds in its hand: these keep their kind (the mob's goals need it), as nothing. */
    private static final Set<Material> KEPT = EnumSet.of(Material.BOW, Material.CROSSBOW, Material.POTION,
            Material.GOLDEN_AXE, Material.IRON_SWORD, Material.DIAMOND_SWORD, Material.NETHERITE_SWORD);
    /** BossBodies.NOTHING: the model that shows nothing, on every material in {@link #KEPT}. */
    private static final int NOTHING = 9100;
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};
    /** The bodies the staff can call up with {@code /monsters show}, and the mob that carries each. */
    private static final Map<String, EntityType> KINDS = new TreeMap<>();

    static {
        KINDS.put("mob_hollow_patrolman", EntityType.ZOMBIE);
        KINDS.put("mob_toll_slinger", EntityType.SKELETON);
        KINDS.put("mob_wall_crawler", EntityType.SPIDER);
        KINDS.put("mob_lampwretch", EntityType.CREEPER);
        KINDS.put("mob_ash_warden", EntityType.VINDICATOR);
        KINDS.put("mob_ash_warden_t3", EntityType.VINDICATOR);
        KINDS.put("mob_veil_choir", EntityType.WITCH);
        KINDS.put("mob_crypt_sexton", EntityType.ZOMBIE);
        KINDS.put("mob_bone_reliquary", EntityType.SKELETON);
        KINDS.put("mob_lost_collier", EntityType.ZOMBIE);
        KINDS.put("mob_slag_tosser", EntityType.SKELETON);
        KINDS.put("mob_dock_dredger", EntityType.DROWNED);
        KINDS.put("mob_dock_dredger_deep", EntityType.DROWNED);
        KINDS.put("mob_current_wretch", EntityType.GUARDIAN);
        KINDS.put("mob_restless_sleeper", EntityType.ZOMBIE);
    }

    private static volatile JavaPlugin plugin;
    private static volatile boolean enabled = true;
    private static NamespacedKey bodyKey;
    private static NamespacedKey shotKey;
    private static NamespacedKey shotBodyKey;
    private static NamespacedKey slowKey;
    private static NamespacedKey fixedKey;
    private static NamespacedKey arrowKey;
    private static NamespacedKey showKey;
    private static NamespacedKey handKey;
    /** One armour and one toughness modifier per slot: a new piece in a slot replaces what the last one gave. */
    private static final NamespacedKey[] ARMOUR_KEYS = new NamespacedKey[4];
    private static final NamespacedKey[] TOUGH_KEYS = new NamespacedKey[4];
    /** Guardians in a body: they spit their lure instead of the laser (their attack goal is taken out). */
    private static final Set<UUID> LURES = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Integer> LURE_READY = new ConcurrentHashMap<>();

    private MonsterLooks() {
    }

    /** Once at enable. */
    public static void register(JavaPlugin owner) {
        plugin = owner;
        enabled = owner.getConfig().getBoolean("monsters.bodies", true);
        bodyKey = new NamespacedKey(owner, "monster_body");
        shotKey = new NamespacedKey(owner, "monster_shot");
        shotBodyKey = new NamespacedKey(owner, "monster_shot_body");
        slowKey = new NamespacedKey(owner, "monster_shot_slow");
        fixedKey = new NamespacedKey(owner, "monster_shot_fixed");
        arrowKey = new NamespacedKey(owner, "monster_shot_arrow");
        showKey = new NamespacedKey(owner, "monster_show");
        handKey = new NamespacedKey(owner, "monster_hand");
        for (int i = 0; i < ARMOUR.length; i++) {
            String slot = ARMOUR[i].name().toLowerCase(Locale.ROOT);
            ARMOUR_KEYS[i] = new NamespacedKey(owner, "monster_armour_" + slot);
            TOUGH_KEYS[i] = new NamespacedKey(owner, "monster_toughness_" + slot);
        }
        MonsterLooks looks = new MonsterLooks();
        Bukkit.getPluginManager().registerEvents(looks, owner);
        if (owner.getCommand("monsters") != null) {
            owner.getCommand("monsters").setExecutor(looks);
            owner.getCommand("monsters").setTabCompleter(looks);
        }
        Bukkit.getScheduler().runTaskTimer(owner, MonsterLooks::lures, 40L, 5L);
        CrawlerGrip.register(owner);
        // BossEngine may enable after us: the proof line and the bodies of what is already standing come later
        Bukkit.getScheduler().runTaskLater(owner, () -> {
            int again = 0;
            for (World world : Bukkit.getWorlds()) {
                again += redress(world.getLivingEntities());
            }
            owner.getLogger().info("[Proof] Monster bodies: " + proof() + (again > 0 ? ", " + again + " dressed again" : "") + ".");
        }, 60L);
    }

    private static String proof() {
        BossSpawnAccess bosses = AetherServices.bosses();
        if (!enabled) {
            return "OFF (monsters.bodies false or /monsters off), every monster shows its old look";
        }
        if (bosses == null) {
            return "no BossEngine on this backend, every monster shows its old look";
        }
        int have = 0;
        for (String id : KINDS.keySet()) {
            if (bosses.hasBody(id)) {
                have++;
            }
        }
        return "on, " + have + " of " + KINDS.size() + " kinds in the catalog";
    }

    // ================================================================================================ who wears what

    /**
     * The body of a monster of this kind at this place and tier ({@code WildlifeLooks.TIER_*}), or null when it has
     * none (it keeps the look it has).
     */
    public static String bodyFor(EntityType type, Place place, byte tier) {
        if (type == null || place == null) {
            return null;
        }
        switch (place) {
            case GRAVE:
                return "mob_restless_sleeper";
            case SEA:
            case SEA_DEEP:
                if (type == EntityType.GUARDIAN) {
                    return "mob_current_wretch";
                }
                return type == EntityType.DROWNED ? (place == Place.SEA_DEEP ? "mob_dock_dredger_deep" : "mob_dock_dredger")
                        : null;
            case MINE:
                return ranged(type) ? "mob_slag_tosser" : "mob_lost_collier";
            case CRYPT:
                if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) {
                    return "mob_wall_crawler";
                }
                if (type == EntityType.CREEPER) {
                    return "mob_lampwretch";
                }
                return ranged(type) || type == EntityType.WITCH ? "mob_bone_reliquary" : "mob_crypt_sexton";
            case WASTE:
                // past the altar the wall's wardens hold the waste: who fights up close and who throws (spikes)
                // alike, the captains bigger and burning in their seams
                return switch (type) {
                    case ZOMBIE, HUSK, ZOMBIE_VILLAGER, DROWNED, VINDICATOR, SKELETON, STRAY, BOGGED, PILLAGER ->
                            tier == WildlifeLooks.TIER_BRUTE ? "mob_ash_warden_t3" : "mob_ash_warden";
                    case SPIDER, CAVE_SPIDER -> "mob_wall_crawler";
                    case CREEPER -> "mob_lampwretch";
                    case WITCH, ENDERMAN -> "mob_veil_choir";
                    default -> null;
                };
            default:
                break;
        }
        boolean brute = tier == WildlifeLooks.TIER_BRUTE;
        return switch (type) {
            case ZOMBIE, HUSK, ZOMBIE_VILLAGER, VINDICATOR -> brute ? "mob_ash_warden_t3" : "mob_hollow_patrolman";
            case DROWNED -> "mob_dock_dredger";
            case SKELETON, STRAY, BOGGED, PILLAGER -> brute ? "mob_ash_warden_t3" : "mob_toll_slinger";
            case SPIDER, CAVE_SPIDER -> "mob_wall_crawler";
            case CREEPER -> "mob_lampwretch";
            case WITCH, ENDERMAN -> "mob_veil_choir";
            default -> null;
        };
    }

    private static boolean ranged(EntityType type) {
        return type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.BOGGED
                || type == EntityType.PILLAGER;
    }

    /** What a body throws (a body of the forge with one part, {@code shot}). */
    static String shotOf(String body) {
        if (body == null) {
            return "mob_shot_stone";
        }
        return switch (body) {
            case "mob_ash_warden", "mob_ash_warden_t3" -> "mob_shot_spike";
            case "mob_bone_reliquary" -> "mob_shot_bone";
            case "mob_slag_tosser" -> "mob_shot_slag";
            case "mob_current_wretch" -> "mob_shot_lure";
            case "mob_veil_choir" -> "mob_shot_orb";
            default -> "mob_shot_stone";
        };
    }

    /**
     * True when a monster of this kind spawned now will wear a body: then its spawn function calls
     * {@link #prepare} and the spawn is followed by {@link #dress}.
     */
    public static boolean wouldDress(EntityType type) {
        if (!enabled || type == null || bodyFor(type, Place.FRONT, WildlifeLooks.TIER_NORMAL) == null
                && type != EntityType.GUARDIAN) {
            return false;
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        return bosses != null && bosses.hasBody("mob_hollow_patrolman");
    }

    /** The body this monster wears, or null. */
    public static String worn(Entity mob) {
        if (mob == null || bodyKey == null) {
            return null;
        }
        return mob.getPersistentDataContainer().get(bodyKey, PersistentDataType.STRING);
    }

    // ================================================================================================ never seen plain

    /**
     * Inside the spawn call's own function (before the mob is sent to anybody): invisible, grown up, alone (no
     * rider, no mount), nothing picked up, its armour and what it holds hidden (what they did stays).
     */
    public static void prepare(LivingEntity mob) {
        if (mob == null) {
            return;
        }
        mob.setInvisible(true);
        mob.setCanPickupItems(false);
        if (mob instanceof Ageable young && !young.isAdult()) {
            young.setAdult();
        }
        for (Entity rider : new ArrayList<>(mob.getPassengers())) {
            mob.removePassenger(rider);
            rider.remove();
        }
        Entity mount = mob.getVehicle();
        if (mount != null) {
            mount.removePassenger(mob);
            if (!(mount instanceof Player)) {
                mount.remove();
            }
        }
        conceal(mob);
    }

    /**
     * Its armour comes off and is kept as a modifier of the same armour (one per slot: a piece put on later
     * replaces what that slot gave, as wearing it would); what it holds is shown as nothing: a bow, crossbow,
     * potion or blade keeps its kind, anything else becomes an unseen iron sword and the difference in damage is
     * kept as a modifier. Nothing else in the hands drops any more (it never showed).
     */
    static void conceal(LivingEntity mob) {
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) {
            return;
        }
        for (int i = 0; i < ARMOUR.length; i++) {
            EquipmentSlot slot = ARMOUR[i];
            ItemStack piece = eq.getItem(slot);
            if (piece == null || piece.getType().isAir()) {
                continue;
            }
            set(mob, Attribute.GENERIC_ARMOR, ARMOUR_KEYS[i], sum(piece, slot, Attribute.GENERIC_ARMOR));
            set(mob, Attribute.GENERIC_ARMOR_TOUGHNESS, TOUGH_KEYS[i], sum(piece, slot, Attribute.GENERIC_ARMOR_TOUGHNESS));
            eq.setItem(slot, null);
        }
        ItemStack main = eq.getItemInMainHand();
        if (shown(main)) {
            if (KEPT.contains(main.getType())) {
                eq.setItemInMainHand(unseen(main));
                set(mob, Attribute.GENERIC_ATTACK_DAMAGE, handKey, 0.0);
            } else {
                ItemStack standIn = new ItemStack(Material.IRON_SWORD);
                double delta = sum(main, EquipmentSlot.HAND, Attribute.GENERIC_ATTACK_DAMAGE)
                        - sum(standIn, EquipmentSlot.HAND, Attribute.GENERIC_ATTACK_DAMAGE);
                eq.setItemInMainHand(unseen(standIn));
                set(mob, Attribute.GENERIC_ATTACK_DAMAGE, handKey, delta);
            }
            eq.setItemInMainHandDropChance(0f);
        }
        ItemStack off = eq.getItemInOffHand();
        if (off != null && !off.getType().isAir()) {
            eq.setItemInOffHand(null);
        }
    }

    private static boolean shown(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta == null || !meta.hasCustomModelData() || meta.getCustomModelData() != NOTHING;
    }

    /** The same item (its brew, its enchantments), shown as nothing. */
    static ItemStack unseen(ItemStack item) {
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(NOTHING);
            copy.setItemMeta(meta);
        }
        return copy;
    }

    /** What an item adds to an attribute when worn in this slot (its own modifiers, else its kind's). */
    private static double sum(ItemStack item, EquipmentSlot slot, Attribute attribute) {
        double total = 0.0;
        try {
            ItemMeta meta = item.getItemMeta();
            java.util.Collection<AttributeModifier> mods;
            if (meta != null && meta.hasAttributeModifiers()) {
                mods = meta.getAttributeModifiers(slot).get(attribute);
            } else {
                mods = item.getType().getDefaultAttributeModifiers(slot).get(attribute);
            }
            for (AttributeModifier mod : mods) {
                if (mod.getOperation() == AttributeModifier.Operation.ADD_NUMBER) {
                    total += mod.getAmount();
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // an item the server cannot tell the modifiers of: it adds nothing
        }
        return total;
    }

    /** This mob's own modifier of that name is {@code amount} from now on (none at 0). */
    private static void set(LivingEntity mob, Attribute attribute, NamespacedKey key, double amount) {
        AttributeInstance inst = mob.getAttribute(attribute);
        if (inst == null || key == null) {
            return;
        }
        for (AttributeModifier mod : new ArrayList<>(inst.getModifiers())) {
            if (key.equals(mod.getKey())) {
                inst.removeModifier(mod);
            }
        }
        if (Math.abs(amount) > 1.0e-6) {
            inst.addModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
    }

    /**
     * Gives the monster its body (after its tier was rolled: what the tier put on comes off as well). False when
     * this backend has no such body: the mob is shown as it is.
     */
    public static boolean dress(LivingEntity mob, String bodyId) {
        if (mob == null || !mob.isValid() || bodyId == null) {
            return false;
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        if (!enabled || bosses == null || !bosses.hasBody(bodyId)) {
            reveal(mob);
            return false;
        }
        conceal(mob);
        mob.setInvisible(true);
        mob.getPersistentDataContainer().set(bodyKey, PersistentDataType.STRING, bodyId);
        if (mob instanceof Guardian guardian) {
            // the laser is drawn by every client whatever the guardian looks like: it spits its lure instead
            try {
                Bukkit.getMobGoals().removeGoal(guardian, VanillaGoal.GUARDIAN_ATTACK);
            } catch (RuntimeException | LinkageError ignored) {
            }
            guardian.setLaser(false);
            LURES.add(guardian.getUniqueId());
        }
        if (mob instanceof Enderman enderman) {
            enderman.setCarriedBlock(null);
        }
        if (!bosses.dress(mob, bodyId)) {
            reveal(mob);
            return false;
        }
        // a spider in a body keeps its feet on the ground (Robb 2026-12-17: a crab does not walk up walls)
        CrawlerGrip.hold(mob);
        return true;
    }

    /** What a monster in a body is called on its plate (the stars beside the name still say its tier). */
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("mob_hollow_patrolman", "Hollow Patrolman"),
            Map.entry("mob_toll_slinger", "Toll Slinger"),
            Map.entry("mob_wall_crawler", "Wall Crawler"),
            Map.entry("mob_lampwretch", "Lampwretch"),
            Map.entry("mob_ash_warden", "Ash Warden"),
            Map.entry("mob_ash_warden_t3", "Ash Warden Captain"),
            Map.entry("mob_veil_choir", "Veil Choir"),
            Map.entry("mob_crypt_sexton", "Crypt Sexton"),
            Map.entry("mob_bone_reliquary", "Bone Reliquary"),
            Map.entry("mob_lost_collier", "Lost Collier"),
            Map.entry("mob_slag_tosser", "Slag Tosser"),
            Map.entry("mob_dock_dredger", "Dock Dredger"),
            Map.entry("mob_dock_dredger_deep", "Deep Dredger"),
            Map.entry("mob_current_wretch", "Current Wretch"),
            Map.entry("mob_restless_sleeper", "Restless Sleeper"));

    /** The plate's name for this body at this tier, in the tier's colour (null for a body without a name). */
    static String title(String body, byte tier) {
        String name = body == null ? null : NAMES.get(body);
        if (name == null) {
            return null;
        }
        return switch (tier) {
            case WildlifeLooks.TIER_STURDY -> "§6Sturdy " + name;
            case WildlifeLooks.TIER_BRUTE -> "§c" + name;
            case WildlifeLooks.TIER_CRYPT -> "§5" + name;
            default -> "§7" + name;
        };
    }

    /** As {@link #dress}, and the plate says the body's name from then on. */
    public static boolean dressNamed(LivingEntity mob, String bodyId) {
        if (!dress(mob, bodyId)) {
            return false;
        }
        WildlifeLooks.retitle(mob, title(bodyId, WildlifeLooks.tierOf(mob)));
        return true;
    }

    /** The zone monsters of {@code MobZoneService}: the place from where it stands and its tier. */
    public static boolean dressZone(LivingEntity mob, boolean borderlands, boolean eldervale) {
        if (mob == null) {
            return false;
        }
        byte tier = WildlifeLooks.tierOf(mob);
        Place place;
        if (eldervale) {
            place = Place.MINE;
        } else if (borderlands && tier == WildlifeLooks.TIER_CRYPT) {
            place = Place.CRYPT;
        } else if (borderlands && tier != WildlifeLooks.TIER_NORMAL) {
            place = Place.WASTE;
        } else {
            place = Place.FRONT;
        }
        return dressNamed(mob, bodyFor(mob.getType(), place, tier));
    }

    /** It shows itself again: visible, and what it holds as it is. */
    static void reveal(LivingEntity mob) {
        if (mob == null || !mob.isValid()) {
            return;
        }
        mob.getPersistentDataContainer().remove(bodyKey);
        mob.setInvisible(false);
        EntityEquipment eq = mob.getEquipment();
        if (eq != null && !shown(eq.getItemInMainHand())) {
            ItemStack held = eq.getItemInMainHand().clone();
            ItemMeta meta = held.getItemMeta();
            if (meta != null) {
                meta.setCustomModelData(null);
                held.setItemMeta(meta);
            }
            eq.setItemInMainHand(held);
        }
    }

    /** Monsters that wore a body come back with their chunk: they wear it again (or are seen, when it is off). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        List<LivingEntity> living = new ArrayList<>();
        for (Entity e : event.getEntities()) {
            if (e instanceof LivingEntity l && worn(l) != null) {
                living.add(l);
            }
        }
        if (!living.isEmpty()) {
            Bukkit.getScheduler().runTask(plugin, () -> redress(living));
        }
    }

    private static int redress(List<LivingEntity> mobs) {
        int n = 0;
        for (LivingEntity mob : mobs) {
            String body = worn(mob);
            if (body == null || !mob.isValid() || mob.isDead()) {
                continue;
            }
            if (dress(mob, body)) {
                n++;
            }
        }
        return n;
    }

    /**
     * A monster in a body stays what it is: a zombie that drowns does not turn into a plain drowned, a skeleton in
     * powder snow not into a stray (the new mob would stand there bare, without the body).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (worn(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    /** An enderman in a body never lifts a block (it would hang in the air beside the choir robe). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLift(EntityChangeBlockEvent event) {
        if (event.getEntity() instanceof Enderman && worn(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    // ================================================================================================ what they throw

    /** A bow's or crossbow's arrow: it flies as the body's own shot, as hard as the arrow would have hit. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        LivingEntity shooter = event.getEntity();
        String body = worn(shooter);
        if (body == null || !(event.getProjectile() instanceof AbstractArrow arrow)) {
            return;
        }
        int slow = 0;
        if (arrow instanceof Arrow tipped) {
            for (PotionEffect effect : tipped.getCustomEffects()) {
                if (effect.getType().equals(PotionEffectType.SLOWNESS)) {
                    slow = Math.max(slow, effect.getDuration() / 8);    // what an arrow gives of its effect
                }
            }
        }
        Snowball carrier = launch(shooter, shotOf(body), arrow.getLocation(), arrow.getVelocity(), arrow.getDamage(),
                false, slow, true);
        if (carrier != null) {
            event.setProjectile(carrier);
        }
    }

    /** A witch's thrown potion keeps its brew and flies as the choir's orb of light. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWitchThrow(WitchThrowPotionEvent event) {
        if (worn(event.getEntity()) == null || event.getPotion() == null) {
            return;
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        ItemStack orb = bosses == null ? null : bosses.bodyPart("mob_shot_orb", "shot");
        if (orb == null || !orb.hasItemMeta() || !orb.getItemMeta().hasCustomModelData()) {
            return;
        }
        ItemStack potion = event.getPotion().clone();
        ItemMeta meta = potion.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(orb.getItemMeta().getCustomModelData());
            potion.setItemMeta(meta);
            event.setPotion(potion);
        }
    }

    /**
     * The choir's orb bursts in its own light: the brew does to whoever it reaches what the splash would have done
     * (as strong as the splash's reach gives, the poison of a tiered one already made short by WildlifeLooks), but
     * without the game's cloud of particles and without the swirl on whoever it hit.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSplash(PotionSplashEvent event) {
        ThrownPotion potion = event.getPotion();
        if (!(potion.getShooter() instanceof LivingEntity thrower) || worn(thrower) == null) {
            return;
        }
        Map<LivingEntity, Double> reach = new java.util.HashMap<>();
        for (LivingEntity hit : event.getAffectedEntities()) {
            double intensity = event.getIntensity(hit);
            if (intensity > 0.0) {
                reach.put(hit, intensity);
            }
        }
        java.util.Collection<PotionEffect> effects = new ArrayList<>(potion.getEffects());
        event.setCancelled(true);
        for (Map.Entry<LivingEntity, Double> entry : reach.entrySet()) {
            LivingEntity target = entry.getKey();
            double intensity = entry.getValue();
            if (!target.isValid() || target.isDead()) {
                continue;
            }
            for (PotionEffect effect : effects) {
                brew(target, effect, intensity, potion, thrower);
            }
        }
        Location at = potion.getLocation();
        impact(at, "mob_shot_orb");
        if (at.getWorld() != null) {
            at.getWorld().playSound(at, Sound.ENTITY_SPLASH_POTION_BREAK, SoundCategory.HOSTILE, 0.8f, 1.0f);
        }
    }

    /** One effect of a splash at this strength, as the game deals it, without its particles. */
    private static void brew(LivingEntity target, PotionEffect effect, double intensity, Entity direct, LivingEntity thrower) {
        PotionEffectType type = effect.getType();
        boolean harm = type.equals(PotionEffectType.INSTANT_DAMAGE);
        boolean heal = type.equals(PotionEffectType.INSTANT_HEALTH);
        if (harm || heal) {
            if (undead(target)) {
                boolean swap = harm;
                harm = !swap;
                heal = swap;
            }
            double amount = (int) (intensity * (double) ((harm ? 6 : 4) << Math.max(0, effect.getAmplifier())) + 0.5);
            if (amount <= 0.0) {
                return;
            }
            if (harm) {
                target.damage(amount, DamageSource.builder(DamageType.INDIRECT_MAGIC).withDirectEntity(direct)
                        .withCausingEntity(thrower).build());
            } else {
                AttributeInstance max = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
                double cap = max == null ? target.getHealth() + amount : max.getValue();
                target.setHealth(Math.min(cap, target.getHealth() + amount));
            }
            return;
        }
        int duration = (int) (intensity * effect.getDuration() + 0.5);
        if (duration > 20) {
            target.addPotionEffect(new PotionEffect(type, duration, effect.getAmplifier(), false, false, true));
        }
    }

    private static boolean undead(LivingEntity target) {
        try {
            org.bukkit.Tag<EntityType> tag = Bukkit.getTag(org.bukkit.Tag.REGISTRY_ENTITY_TYPES,
                    NamespacedKey.minecraft("undead"), EntityType.class);
            return tag != null && tag.isTagged(target.getType());
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    /**
     * Whatever a monster in a body is given (the witch's own brews, a spider's speed) swirls no particles around
     * where its unseen mob stands: the same effect comes back without them.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent event) {
        PotionEffect next = event.getNewEffect();
        if (next == null || !next.hasParticles() || !(event.getEntity() instanceof LivingEntity mob) || worn(mob) == null) {
            return;
        }
        if (event.getAction() != EntityPotionEffectEvent.Action.ADDED
                && event.getAction() != EntityPotionEffectEvent.Action.CHANGED) {
            return;
        }
        event.setCancelled(true);
        PotionEffect quiet = new PotionEffect(next.getType(), next.getDuration(), next.getAmplifier(), next.isAmbient(),
                false, next.hasIcon());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (mob.isValid() && !mob.isDead()) {
                mob.addPotionEffect(quiet);
            }
        });
    }

    /** The potion a witch drinks is never seen in the hand of its unseen mob. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWitchDrink(WitchReadyPotionEvent event) {
        if (worn(event.getEntity()) != null && event.getPotion() != null && !event.getPotion().getType().isAir()) {
            event.setPotion(unseen(event.getPotion()));
        }
    }

    private static Snowball launch(LivingEntity shooter, String shot, Location at, Vector velocity, double damage,
                                   boolean fixed, int slowTicks, boolean arrowLike) {
        BossSpawnAccess bosses = AetherServices.bosses();
        ItemStack look = bosses == null ? null : bosses.bodyPart(shot, "shot");
        if (look == null || at.getWorld() == null) {
            return null;
        }
        return at.getWorld().spawn(at, Snowball.class, s -> {
            s.setItem(look);
            s.setShooter(shooter);
            s.setVelocity(velocity);
            PersistentDataContainer pdc = s.getPersistentDataContainer();
            pdc.set(shotKey, PersistentDataType.DOUBLE, damage);
            pdc.set(shotBodyKey, PersistentDataType.STRING, shot);
            if (fixed) {
                pdc.set(fixedKey, PersistentDataType.BYTE, (byte) 1);
            }
            if (arrowLike) {
                pdc.set(arrowKey, PersistentDataType.BYTE, (byte) 1);
            }
            if (slowTicks > 0) {
                pdc.set(slowKey, PersistentDataType.INTEGER, slowTicks);
            }
        });
    }

    /**
     * A carrier lands: it hits what it hit as its arrow would have (damage from its speed, the arrow's kind of
     * damage so shields, armour and guards work as they did) and goes without the game's crumbs.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLand(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball shot)) {
            return;
        }
        PersistentDataContainer pdc = shot.getPersistentDataContainer();
        Double base = pdc.get(shotKey, PersistentDataType.DOUBLE);
        if (base == null) {
            return;
        }
        event.setCancelled(true);
        Location at = shot.getLocation();
        String kind = pdc.getOrDefault(shotBodyKey, PersistentDataType.STRING, "mob_shot_stone");
        LivingEntity shooter = shot.getShooter() instanceof LivingEntity l ? l : null;
        if (event.getHitEntity() instanceof LivingEntity target && target != shooter) {
            boolean fixed = pdc.has(fixedKey, PersistentDataType.BYTE);
            double amount = fixed ? base : Math.ceil(Math.max(0.0, shot.getVelocity().length() * base));
            DamageSource.Builder source = DamageSource.builder(pdc.has(arrowKey, PersistentDataType.BYTE)
                    ? DamageType.ARROW : DamageType.THROWN).withDirectEntity(shot);
            if (shooter != null) {
                source.withCausingEntity(shooter);
            }
            shot.remove();
            if (amount > 0.0) {
                target.damage(amount, source.build());
            }
            Integer slow = pdc.get(slowKey, PersistentDataType.INTEGER);
            if (slow != null && slow > 0 && target.isValid() && !target.isDead()) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slow, 0, false, false, true));
            }
        } else {
            shot.remove();
        }
        impact(at, kind);
    }

    private static void impact(Location at, String kind) {
        World world = at.getWorld();
        if (world == null) {
            return;
        }
        Color color;
        Sound sound;
        float pitch;
        switch (kind) {
            case "mob_shot_spike" -> {
                color = Color.fromRGB(0x9a5a34);
                sound = Sound.BLOCK_CHAIN_HIT;
                pitch = 0.8f;
            }
            case "mob_shot_bone" -> {
                color = Color.fromRGB(0xe8e0c8);
                sound = Sound.BLOCK_BONE_BLOCK_HIT;
                pitch = 1.2f;
            }
            case "mob_shot_slag" -> {
                color = Color.fromRGB(0xff7a22);
                sound = Sound.BLOCK_LAVA_EXTINGUISH;
                pitch = 1.4f;
            }
            case "mob_shot_lure" -> {
                color = Color.fromRGB(0xffe08a);
                sound = Sound.BLOCK_BUBBLE_COLUMN_BUBBLE_POP;
                pitch = 0.7f;
            }
            case "mob_shot_orb" -> {
                color = Color.fromRGB(0xa99cff);
                sound = Sound.BLOCK_AMETHYST_BLOCK_BREAK;
                pitch = 1.1f;
            }
            default -> {
                color = Color.fromRGB(0x9a958a);
                sound = Sound.BLOCK_STONE_HIT;
                pitch = 0.9f;
            }
        }
        Vfx.burst(at, color, 0.45, 6);
        world.playSound(at, sound, SoundCategory.HOSTILE, 0.7f, pitch);
    }

    /** Guardians in a body: no laser; when their target is near and in sight they spit their lure at it. */
    private static void lures() {
        if (LURES.isEmpty()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        for (UUID id : new ArrayList<>(LURES)) {
            Entity e = Bukkit.getEntity(id);
            if (!(e instanceof Guardian guardian) || !guardian.isValid() || guardian.isDead()) {
                LURES.remove(id);
                LURE_READY.remove(id);
                continue;
            }
            if (guardian.hasLaser()) {
                guardian.setLaser(false);
            }
            LivingEntity target = guardian.getTarget();
            if (target == null || !target.isValid() || target.isDead() || target.getWorld() != guardian.getWorld()) {
                continue;
            }
            double d2 = target.getLocation().distanceSquared(guardian.getLocation());
            if (d2 > 16.0 * 16.0 || d2 < 1.0 || now < LURE_READY.getOrDefault(id, 0) || !guardian.hasLineOfSight(target)) {
                continue;
            }
            LURE_READY.put(id, now + 55 + ThreadLocalRandom.current().nextInt(25));
            guardian.lookAt(target);
            Location from = guardian.getEyeLocation();
            Vector to = target.getLocation().add(0, target.getHeight() * 0.55, 0).toVector().subtract(from.toVector());
            if (to.lengthSquared() < 1.0e-4) {
                continue;
            }
            to.normalize();
            AttributeInstance attack = guardian.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);
            double damage = attack == null ? 6.0 : attack.getValue();
            Snowball lure = launch(guardian, "mob_shot_lure", from.add(to.clone().multiply(0.7)), to.multiply(1.25),
                    damage, true, 0, false);
            if (lure != null) {
                lure.setGravity(false);
                guardian.getWorld().playSound(guardian.getLocation(), Sound.ENTITY_GUARDIAN_ATTACK, SoundCategory.HOSTILE,
                        0.6f, 1.4f);
            }
        }
    }

    // ================================================================================================ the lamp bursts

    /**
     * A lamp creature that has swelled to its end bursts in its own light: no explosion of the game (no smoke, no
     * broken block), the same hurt and push as the creeper's blast would have dealt, and it is gone as an
     * exploded creeper is (nothing dropped).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurst(ExplosionPrimeEvent event) {
        if (!(event.getEntity() instanceof Creeper creeper) || worn(creeper) == null) {
            return;
        }
        event.setCancelled(true);
        Location center = creeper.getLocation();
        World world = center.getWorld();
        double reach = Math.max(1.0, event.getRadius() * 2.0);
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses != null) {
            bosses.burst(creeper);
        }
        creeper.remove();
        Vfx.burst(center.clone().add(0, 0.8, 0), Color.fromRGB(0xffb04a), Math.max(1.2, event.getRadius() * 0.7), 10);
        Vfx.wave(center.clone().add(0, 0.1, 0), Color.fromRGB(0xffd27a), reach * 0.6, 12);
        world.playSound(center, Sound.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, 1.2f, 0.8f);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 0.9f, 1.3f);
        DamageSource blast = DamageSource.builder(DamageType.EXPLOSION).withCausingEntity(creeper)
                .withDirectEntity(creeper).withDamageLocation(center).build();
        for (Entity e : world.getNearbyEntities(center, reach + 1.0, reach + 1.0, reach + 1.0)) {
            if (!(e instanceof LivingEntity victim) || victim == creeper || victim.isDead()) {
                continue;
            }
            double dist = victim.getLocation().distance(center) / reach;
            if (dist > 1.0) {
                continue;
            }
            double impact = (1.0 - dist) * seen(center, victim);
            if (impact <= 0.0) {
                continue;
            }
            victim.damage((impact * impact + impact) / 2.0 * 7.0 * reach + 1.0, blast);
            Vector push = victim.getEyeLocation().toVector().subtract(center.toVector());
            if (push.lengthSquared() > 1.0e-6) {
                AttributeInstance resist = victim.getAttribute(Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE);
                double keep = resist == null ? 1.0 : Math.max(0.0, 1.0 - resist.getValue());
                victim.setVelocity(victim.getVelocity().add(push.normalize().multiply(impact * keep)));
            }
        }
    }

    /** How much of the victim the blast sees (as the game counts it: rays from a grid over its box). */
    private static double seen(Location center, LivingEntity victim) {
        World world = center.getWorld();
        BoundingBox box = victim.getBoundingBox();
        int clear = 0;
        int total = 0;
        for (double fx = 0.0; fx <= 1.0; fx += 0.5) {
            for (double fy = 0.0; fy <= 1.0; fy += 0.5) {
                for (double fz = 0.0; fz <= 1.0; fz += 0.5) {
                    Location from = new Location(world, box.getMinX() + fx * box.getWidthX(),
                            box.getMinY() + fy * box.getHeight(), box.getMinZ() + fz * box.getWidthZ());
                    Vector dir = center.toVector().subtract(from.toVector());
                    double len = dir.length();
                    total++;
                    if (len < 1.0e-3) {
                        clear++;
                        continue;
                    }
                    RayTraceResult hit = world.rayTraceBlocks(from, dir.multiply(1.0 / len), len,
                            FluidCollisionMode.NEVER, true);
                    if (hit == null || hit.getHitBlock() == null) {
                        clear++;
                    }
                }
            }
        }
        return total == 0 ? 1.0 : clear / (double) total;
    }

    // ================================================================================================ the staff

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        BossSpawnAccess bosses = AetherServices.bosses();
        switch (sub) {
            case "off" -> {
                enabled = false;
                int n = 0;
                for (World world : Bukkit.getWorlds()) {
                    for (LivingEntity mob : world.getLivingEntities()) {
                        if (worn(mob) != null) {
                            if (bosses != null) {
                                bosses.undress(mob);
                            }
                            String body = worn(mob);
                            reveal(mob);
                            // remembered, so "on" can dress it again
                            mob.getPersistentDataContainer().set(showKey, PersistentDataType.STRING, body);
                            n++;
                        }
                    }
                }
                sender.sendMessage("§eMonster bodies OFF until restart (config monsters.bodies decides then): " + n
                        + " monsters show their old look.");
                return true;
            }
            case "on" -> {
                enabled = true;
                int n = 0;
                for (World world : Bukkit.getWorlds()) {
                    for (LivingEntity mob : world.getLivingEntities()) {
                        String body = mob.getPersistentDataContainer().get(showKey, PersistentDataType.STRING);
                        if (body != null) {
                            mob.getPersistentDataContainer().remove(showKey);
                            if (dress(mob, body)) {
                                n++;
                            }
                        }
                    }
                }
                sender.sendMessage("§aMonster bodies ON: " + n + " monsters wear theirs again, new ones get theirs.");
                return true;
            }
            case "show" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Only in game.");
                    return true;
                }
                List<String> ids = new ArrayList<>();
                if (args.length < 2 || args[1].equalsIgnoreCase("all")) {
                    ids.addAll(KINDS.keySet());
                } else if (KINDS.containsKey(args[1].toLowerCase(Locale.ROOT))) {
                    ids.add(args[1].toLowerCase(Locale.ROOT));
                } else {
                    sender.sendMessage("§cNo such monster. /monsters show <" + String.join("|", KINDS.keySet()) + "|all>");
                    return true;
                }
                show(player, ids);
                return true;
            }
            default -> {
                status(sender, bosses);
                return true;
            }
        }
    }

    private static void status(CommandSender sender, BossSpawnAccess bosses) {
        Map<String, Integer> byBody = new TreeMap<>();
        int total = 0;
        for (World world : Bukkit.getWorlds()) {
            for (LivingEntity mob : world.getLivingEntities()) {
                String body = worn(mob);
                if (body != null) {
                    byBody.merge(body, 1, Integer::sum);
                    total++;
                }
            }
        }
        sender.sendMessage("§6Monster bodies: §f" + proof());
        sender.sendMessage("§7Wearing one here: §f" + total + (byBody.isEmpty() ? "" : " §8" + byBody));
        sender.sendMessage("§7Wardrobe: §f" + (bosses == null ? "no BossEngine here" : bosses.wardrobe()));
        sender.sendMessage(String.format(Locale.ROOT, "§7Server: §f%.1f ms a tick on average, %.1f TPS",
                Bukkit.getAverageTickTime(), Bukkit.getTPS()[0]));
        sender.sendMessage("§8/monsters show <kind|all> · /monsters off · /monsters on");
    }

    /** One of each (or the one asked for) in a ring before the staff member, standing still, gone in 90 seconds. */
    private static void show(Player player, List<String> ids) {
        Location base = player.getLocation();
        Vector ahead = base.getDirection().setY(0);
        if (ahead.lengthSquared() < 1.0e-4) {
            ahead = new Vector(0, 0, 1);
        }
        ahead.normalize();
        Location centre = base.clone().add(ahead.clone().multiply(ids.size() == 1 ? 3.0 : 6.0));
        int i = 0;
        List<LivingEntity> shown = new ArrayList<>();
        for (String id : ids) {
            EntityType type = KINDS.get(id);
            double angle = ids.size() == 1 ? 0.0 : (Math.PI * 2.0 * i++) / ids.size();
            double radius = ids.size() == 1 ? 0.0 : Math.max(3.0, ids.size() * 0.55);
            Location at = centre.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            at.setY(at.getWorld().getHighestBlockYAt(at) + 1.0);
            at.setDirection(base.toVector().subtract(at.toVector()));
            Class<? extends Entity> cls = type.getEntityClass();
            if (cls == null) {
                continue;
            }
            Entity e = at.getWorld().spawn(at, cls, CreatureSpawnEvent.SpawnReason.CUSTOM, spawned -> {
                spawned.setPersistent(false);
                if (spawned instanceof LivingEntity l) {
                    prepare(l);
                }
                if (spawned instanceof Mob mob) {
                    mob.setAI(false);
                    mob.setInvulnerable(true);
                    mob.setSilent(true);
                }
            });
            if (e instanceof LivingEntity l) {
                if (!dress(l, id)) {
                    l.remove();
                    continue;
                }
                shown.add(l);
            }
        }
        player.sendMessage("§a" + shown.size() + " monster" + (shown.size() == 1 ? "" : "s")
                + " to look at, gone in 90 seconds." + (shown.size() < ids.size() ? " §7(some have no body here)" : ""));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            BossSpawnAccess bosses = AetherServices.bosses();
            for (LivingEntity l : shown) {
                if (l.isValid()) {
                    if (bosses != null) {
                        bosses.undress(l);
                    }
                    l.remove();
                }
            }
        }, 90L * 20L);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("status", "show", "off", "on")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("show")) {
            for (String s : KINDS.keySet()) {
                if (s.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
            if ("all".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                out.add("all");
            }
        }
        return out;
    }
}
