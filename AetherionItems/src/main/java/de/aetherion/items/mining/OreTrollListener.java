package de.aetherion.items.mining;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.blueprint.BlueprintKind;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.Rarity;
import de.aetherion.items.util.InventoryDrops;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Tiny Ore Troll — 0.7% from any Shabby Mine ore (T1) once the Shaft Foreman has handed out the
 * First Shift (or the Surveyor already opened the hunt). Soft ores (coal / iron / copper) can still
 * spawn them outside the mine. Crawls out of the vein toward the player. Pickaxe-only; 65% blueprint
 * drop, and a kind the player hasn't found yet until they own all six.
 */
public final class OreTrollListener implements Listener {

    public static final String DISPLAY = "Tiny Ore Troll";
    private static final double MAX_HP = 25.0;
    /** Soft slap — not a real fight threat. */
    private static final double TROLL_ATTACK = 2.0d;
    private static final double TROLL_HIT_CAP = 2.5d;
    private static final double SPAWN_CHANCE = 0.007d;
    /** Before a player's first page: trolls come quickly and the first one always drops (the mining road waits on it). */
    private static final double FIRST_SPAWN_CHANCE = 0.12d;
    private static final double BLUEPRINT_CHANCE = 0.65d;
    /** The Shaft Foreman's quest. Trolls start crawling once it has been handed out. */
    private static final String FOREMAN_QUEST = "first_shift";
    private static final double KEEP_RANGE = 48.0d;

    private final JavaPlugin plugin;
    private final ItemManager itemManager;
    private final NamespacedKey tag;
    /** Live trolls — kept even if their target dies / walks off briefly. */
    private final Map<UUID, UUID> liveTrolls = new ConcurrentHashMap<>();
    /** Players for whom trolls are open. Once open it stays open, so the quest lookup runs only until then. */
    private final java.util.Set<UUID> trollsOpen = ConcurrentHashMap.newKeySet();
    /** The troll's own body and voice over the zombie. */
    private final BipedBody look;

    public OreTrollListener(JavaPlugin plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
        this.tag = ItemKeys.key("ore_troll");
        this.look = new BipedBody(plugin, BipedBody.TROLL);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickKeepAlive, 40L, 40L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickSteps, 9L, 9L);
    }

    public static boolean canSpawnFrom(Material material, Location at) {
        if (isTrollOre(material)) {
            return true;
        }
        return HarvestRules.ore(material) && inShabbyMine(at);
    }

    public static boolean isTrollOre(Material material) {
        if (material == null) {
            return false;
        }
        return switch (material) {
            case COAL_ORE, DEEPSLATE_COAL_ORE,
                 IRON_ORE, DEEPSLATE_IRON_ORE,
                 COPPER_ORE, DEEPSLATE_COPPER_ORE -> true;
            default -> false;
        };
    }

    private static boolean inShabbyMine(Location at) {
        if (at == null) {
            return false;
        }
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items != null
                    && items.getAreas() != null
                    && items.getAreas().isType(at, de.aetherion.items.world.AreaType.SHABBY_MINE);
        } catch (NoClassDefFoundError ignored) {
            return false;
        }
    }

    public void maybeSpawn(Player player, Location at) {
        maybeSpawn(player, at, false);
    }

    /**
     * @param vacuumed the ore was pulled in by Vein Siphon, not struck by hand. Such ore rolls the plain chance only:
     *                 with the quick first-page chance on every pulled ore, the first troll stood there at the very
     *                 first strike (playtest 2026-12-03).
     */
    public void maybeSpawn(Player player, Location at, boolean vacuumed) {
        if (player == null || at == null || at.getWorld() == null) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        if (!trollsOpen(player)) {
            return;
        }
        double chance = !vacuumed && firstPage(player) ? FIRST_SPAWN_CHANCE : SPAWN_CHANCE;
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }
        Location ore = at.clone();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            Location spot = crawlOutSpot(ore, player);
            LivingEntity troll = spawn(spot, player);
            if (troll == null || !troll.isValid()) {
                player.sendMessage("§cOre Troll failed to crawl out — tell DEV.");
            }
        });
    }

    /** No blueprint collected or stamped yet: the first page is on its way. */
    private static boolean firstPage(Player player) {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.blueprintUnlocks() == null || player == null) {
            return false;
        }
        return items.blueprintUnlocks().collectedOf(player).isEmpty() && !items.blueprintUnlocks().hasStampedAny(player);
    }

    /**
     * Trolls crawl once the player is kitted (Robb 2026-12-03: full gear and a few boosters first, then the trolls):
     * Quests decides ({@code Strands#trollsReady}: on the Mining road the pick carries its first booster). Players the
     * Surveyor already sent hunting stay open too.
     */
    private boolean trollsOpen(Player player) {
        UUID id = player.getUniqueId();
        if (trollsOpen.contains(id)) {
            return true;
        }
        if (BlueprintHunt.unlocked(player) || questsSayReady(player)) {
            trollsOpen.add(id);
            return true;
        }
        return false;
    }

    /** Quests' answer; an older Quests jar without it keeps the old rule (First Shift handed out, R-24). */
    private static boolean questsSayReady(Player player) {
        try {
            Object result = Class.forName("de.aetherion.quests.listener.Strands")
                    .getMethod("trollsReady", Player.class)
                    .invoke(null, player);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return foremanShiftStarted(player);
        }
    }

    /** A living troll that crawled out for this player (the Mining road's arrow points at it), or null. */
    public Location trollOf(Player player) {
        if (player == null) {
            return null;
        }
        for (Map.Entry<UUID, UUID> entry : liveTrolls.entrySet()) {
            if (!player.getUniqueId().equals(entry.getValue())) {
                continue;
            }
            Entity troll = plugin.getServer().getEntity(entry.getKey());
            if (troll != null && troll.isValid() && !troll.isDead() && troll.getWorld().equals(player.getWorld())) {
                return troll.getLocation();
            }
        }
        return null;
    }

    static boolean german(Player player) {
        try {
            return de.aetherion.core.api.AetherServices.german(player);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** The small popup under the compass; false where the pack-drawn HUD is off. */
    static boolean note(Player player, String title, String... rows) {
        try {
            var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
            java.util.List<net.kyori.adventure.text.Component> lines = new java.util.ArrayList<>();
            for (String row : rows) {
                lines.add(legacy.deserialize("§7" + row));
            }
            return de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.PICK,
                    legacy.deserialize(title), net.kyori.adventure.text.format.NamedTextColor.GOLD, lines, 200);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** First Shift is ACTIVE, READY or COMPLETED. Uses only long-standing Quests API, so old Quests jars still answer. */
    private static boolean foremanShiftStarted(Player player) {
        try {
            Object quests = Class.forName("de.aetherion.quests.AetherionQuests")
                    .getMethod("getInstance")
                    .invoke(null);
            if (quests == null) {
                return false;
            }
            Object qm = quests.getClass().getMethod("getQuestManager").invoke(quests);
            if (qm == null) {
                return false;
            }
            Object quest = qm.getClass().getMethod("getQuest", String.class).invoke(qm, FOREMAN_QUEST);
            if (quest == null) {
                return false;
            }
            Object state = qm.getClass()
                    .getMethod("getQuestState", Player.class, Class.forName("de.aetherion.quests.model.Quest"))
                    .invoke(qm, player, quest);
            return state instanceof Enum<?> e && !"AVAILABLE".equals(e.name());
        } catch (Throwable ignored) {
            return false;
        }
    }

    public LivingEntity spawn(Location at, Player aggro) {
        if (at == null || at.getWorld() == null) {
            return null;
        }
        World world = at.getWorld();
        Location spot = at.clone();
        if (aggro != null) {
            Vector look = aggro.getLocation().toVector().subtract(spot.toVector());
            if (look.lengthSquared() > 0.001) {
                spot.setDirection(look);
            }
        }
        Zombie troll = world.spawn(spot, Zombie.class, CreatureSpawnEvent.SpawnReason.CUSTOM, zombie -> {
            zombie.setBaby(true);
            zombie.setShouldBurnInDay(false);
            zombie.setCanPickupItems(false);
            zombie.setRemoveWhenFarAway(false);
            zombie.setPersistent(true);
            // unseen and silent: BipedBody draws the troll over it and gives it its voice
            zombie.setSilent(true);
            zombie.setInvisible(true);
            zombie.customName(net.kyori.adventure.text.Component.text(
                    DISPLAY,
                    net.kyori.adventure.text.format.NamedTextColor.GOLD
            ));
            zombie.setCustomNameVisible(true);
            zombie.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1);
            if (zombie.getEquipment() != null) {
                zombie.getEquipment().clear();
            }
            setAttr(zombie, Attribute.GENERIC_MAX_HEALTH, MAX_HP);
            setAttr(zombie, Attribute.GENERIC_ATTACK_DAMAGE, TROLL_ATTACK);
            // Robb 2026-12-19: "viel zu schnell ... minimal slowen": a baby zombie runs at 0.23 x 1.5; 0.18 base is
            // about a fifth slower, still quicker than a walking player
            setAttr(zombie, Attribute.GENERIC_MOVEMENT_SPEED, 0.18);
            zombie.setHealth(MAX_HP);
        });
        if (troll == null || !troll.isValid()) {
            return null;
        }
        UUID owner = aggro != null ? aggro.getUniqueId() : null;
        liveTrolls.put(troll.getUniqueId(), owner);
        if (aggro != null) {
            troll.setTarget(aggro);
        }
        look.dress(troll);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (troll.isValid() && !troll.isDead()) {
                de.aetherion.items.world.WildlifeLooks.attachOreTroll(troll);
            }
        });
        if (aggro != null) {
            // nothing of it in the chat (Robb 2026-12-05): a note under the compass, the action bar where the
            // pack's HUD is off
            boolean de = german(aggro);
            boolean shown = firstPage(aggro)
                    // the first one is announced (playtest 2026-12-03: "nichts reagiert darauf")
                    ? note(aggro, de ? "Erz-Troll!" : "Ore Troll!",
                            de ? "Er trägt eine Blaupausen-Seite." : "It carries a blueprint page.",
                            de ? "Schlag ihn mit der Spitzhacke." : "Strike it with your pickaxe.")
                    : note(aggro, de ? "Erz-Troll!" : "Ore Troll!",
                            de ? "Nur die Spitzhacke trifft ihn." : "Only a pickaxe hurts it.",
                            de ? "Seltenheit = Schaden" : "Rarity = damage");
            if (!shown) {
                ActionBarLane.show(aggro, net.kyori.adventure.text.Component.text(
                        de ? "Erz-Troll! Nur mit der Spitzhacke · Seltenheit = Schaden"
                                : "Ore Troll! Pickaxe only · rarity = damage",
                        net.kyori.adventure.text.format.NamedTextColor.YELLOW
                ));
            }
        }
        return troll;
    }

    static Location crawlOutSpot(Location ore, Player player) {
        Location vein = ore.clone().add(0.5, 0.0, 0.5);
        Vector toward = player.getLocation().toVector().subtract(vein.toVector());
        toward.setY(0);
        if (toward.lengthSquared() < 0.0001) {
            toward = player.getLocation().getDirection();
            toward.setY(0);
        }
        if (toward.lengthSquared() < 0.0001) {
            toward = new Vector(1, 0, 0);
        }
        toward.normalize();

        for (double dist = 0.85; dist <= 2.4; dist += 0.35) {
            Location candidate = vein.clone().add(toward.clone().multiply(dist));
            candidate.setY(ore.getY());
            if (isFreeStanding(candidate)) {
                return candidate;
            }
            Location up = candidate.clone().add(0, 1, 0);
            if (isFreeStanding(up)) {
                return up;
            }
        }

        int[][] offsets = {
                {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
                {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}
        };
        for (int[] o : offsets) {
            Location candidate = ore.clone().add(o[0] + 0.5, o[1], o[2] + 0.5);
            if (isFreeStanding(candidate)) {
                return candidate;
            }
        }
        return player.getLocation().clone();
    }

    private static boolean isFreeStanding(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        World world = at.getWorld();
        Block feet = world.getBlockAt(at.getBlockX(), at.getBlockY(), at.getBlockZ());
        Block head = world.getBlockAt(at.getBlockX(), at.getBlockY() + 1, at.getBlockZ());
        return feet.isPassable() && head.isPassable();
    }

    public boolean isOreTroll(LivingEntity entity) {
        return isOreTroll((Entity) entity);
    }

    /**
     * One of the rock's own creatures: a Tiny Ore Troll or a Kobold ({@link KoboldListener}). The spawn guards, the
     * zones and the combat listeners ask this to leave both alone; both are hurt by a pickaxe only.
     */
    public static boolean isOreTroll(Entity entity) {
        return isTroll(entity) || KoboldListener.isKobold(entity);
    }

    /** A Tiny Ore Troll itself (not a Kobold). */
    static boolean isTroll(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        return living.getPersistentDataContainer().has(
                ItemKeys.key("ore_troll"),
                PersistentDataType.BYTE
        );
    }

    /** The name over one of the rock's creatures (the wildlife nameplate takes it). */
    public static String title(Entity entity) {
        return KoboldListener.isKobold(entity) ? "§b" + KoboldListener.DISPLAY : "§6" + DISPLAY;
    }

    /** What a pickaxe blow takes off this creature: a Kobold is brought down in a few blows whatever the pick. */
    private int blow(Entity target, ItemStack tool) {
        int dmg = miningBossDamage(tool);
        return dmg > 0 && KoboldListener.isKobold(target) ? 5 + dmg : dmg;
    }

    /**
     * Player → troll: flat pickaxe damage via vanilla apply (snappy hits).
     * Non-pickaxe: cancel + chat.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onPlayerHitTroll(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target) || !isOreTroll(target)) {
            return;
        }
        Player attacker = attackerOf(event);
        if (attacker == null) {
            event.setCancelled(true);
            return;
        }
        ItemStack hand = attacker.getInventory().getItemInMainHand();
        if (!isPickaxe(hand)) {
            event.setCancelled(true);
            ActionBarLane.show(attacker, net.kyori.adventure.text.Component.text(
                    german(attacker) ? "Nur die Spitzhacke trifft ihn" : "Only a pickaxe hurts it",
                    net.kyori.adventure.text.format.NamedTextColor.RED
            ));
            return;
        }
        int dmg = blow(target, hand);
        if (dmg <= 0) {
            event.setCancelled(true);
            return;
        }
        // Let vanilla apply — no cancel/setHealth (that felt delayed).
        event.setCancelled(false);
        event.setDamage(dmg);
        if (isTroll(target)) {
            // a troll takes blows as fast as they come; a Kobold gets the usual breath between two, to bolt in
            target.setNoDamageTicks(0);
        }
    }

    /**
     * Last word on every hit a troll takes. Combat listeners at HIGH un-cancel refused hits on purpose (WorldGuard,
     * invulnerable wildlife), which let swords, bows and pets through to trolls (R-25). Here, after all of them, a hit
     * stands only as a pickaxe swing, with the flat pickaxe damage.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void enforcePickaxeOnly(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target) || !isOreTroll(target)) {
            return;
        }
        Player attacker = attackerOf(event);
        if (attacker == null || !(event.getDamager() instanceof Player)) {
            event.setCancelled(true);
            return;
        }
        int dmg = blow(target, attacker.getInventory().getItemInMainHand());
        if (dmg <= 0) {
            event.setCancelled(true);
            return;
        }
        if (!event.isCancelled()) {
            event.setDamage(dmg);
        }
    }

    private static Player attackerOf(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof org.bukkit.entity.Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    /** Troll → player: soft tap only. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTrollHitPlayer(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof org.bukkit.entity.Projectile projectile
                && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (!isOreTroll(damager) || !(event.getEntity() instanceof Player)) {
            return;
        }
        event.setDamage(Math.min(event.getDamage(), TROLL_HIT_CAP));
        look.punch(damager);
    }

    /** A hit that stood (and did not kill it): the troll flinches and yelps. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrollHurt(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getEntity() instanceof LivingEntity troll && isTroll(troll)
                && event.getFinalDamage() > 0 && troll.getHealth() - event.getFinalDamage() > 0) {
            look.flinch(troll);
        }
    }

    /** Plugin stop: the trolls' bodies go with it (the zombies under them are leftovers the next start removes). */
    public void shutdown() {
        look.shutdown();
    }

    /** Don't vanish when your target dies — retarget or hold the spot. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player dead = event.getEntity();
        for (Map.Entry<UUID, UUID> entry : liveTrolls.entrySet()) {
            Entity raw = Bukkit.getEntity(entry.getKey());
            if (!(raw instanceof Mob mob) || !mob.isValid() || mob.isDead()) {
                continue;
            }
            if (!isOreTroll(mob)) {
                continue;
            }
            LivingEntity current = mob.getTarget();
            if (current != null && current.getUniqueId().equals(dead.getUniqueId())) {
                mob.setTarget(null);
            }
            if (entry.getValue() != null && entry.getValue().equals(dead.getUniqueId())) {
                Player next = nearestPlayer(mob.getLocation(), dead.getUniqueId());
                if (next != null) {
                    mob.setTarget(next);
                    liveTrolls.put(mob.getUniqueId(), next.getUniqueId());
                }
            }
        }
    }

    /**
     * Trolls are saved with their chunk, but the hunt that owns them ends once the chunk unloads (or the server
     * restarts). Untracked trolls coming back with a chunk are leftovers: remove them so none pile up.
     */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (isTroll(entity) && !liveTrolls.containsKey(entity.getUniqueId())) {
                entity.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!isTroll(event.getEntity())) {
            return;
        }
        liveTrolls.remove(event.getEntity().getUniqueId());
        event.getDrops().clear();
        event.setDroppedExp(0);
        look.crumble(event.getEntity());
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 0.8f);
        boolean de = german(killer);
        boolean first = firstPage(killer);
        if (!first && ThreadLocalRandom.current().nextDouble() >= BLUEPRINT_CHANCE) {
            ActionBarLane.show(killer, net.kyori.adventure.text.Component.text(
                    de ? "Der Erz-Troll zerbröselt. Diesmal ohne Seite." : "The Ore Troll crumbles. No page this time.",
                    net.kyori.adventure.text.format.NamedTextColor.GRAY
            ));
            return;
        }
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getCustomItem() == null) {
            return;
        }
        BlueprintKind kind = items.blueprintUnlocks() == null
                ? BlueprintKind.random()
                : BlueprintKind.randomMissing(items.blueprintUnlocks().collectedOf(killer));
        ItemStack blueprint = kind.createBlueprint(items.getCustomItem());
        InventoryDrops.setDropAt(event.getEntity().getLocation());
        try {
            InventoryDrops.give(killer, blueprint);
        } finally {
            InventoryDrops.clearDropAt();
        }
        if (items.blueprintUnlocks() != null) {
            items.blueprintUnlocks().markCollected(killer, kind.id());
        }
        // the page is named in a note, not in the chat; the chat only where the pack's HUD is off
        boolean shown = first
                ? note(killer, (de ? "Blaupause: " : "Blueprint: ") + kind.display(),
                        de ? "Der Surveyor stempelt sie," : "The Surveyor stamps it",
                        de ? "am Miner's Leap." : "at Miner's Leap.")
                : note(killer, (de ? "Blaupause: " : "Blueprint: ") + kind.display(),
                        de ? "Bring sie zum Surveyor." : "Take it to the Surveyor.");
        if (!shown) {
            killer.sendMessage(de ? "§b✦ §fBlaupause: " + kind.display() + " §7· bring sie zum §eSurveyor§7."
                    : "§b✦ §fBlueprint: " + kind.display() + " §7· take it to the §eSurveyor§7.");
        }
        killer.playSound(killer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.75f, 1.35f);
    }

    /** A walking troll's footfalls (the mob itself is silent since it wears its own body). */
    private void tickSteps() {
        for (UUID id : liveTrolls.keySet()) {
            Entity troll = Bukkit.getEntity(id);
            if (troll instanceof Mob mob && mob.isValid() && !mob.isDead() && mob.isOnGround()
                    && mob.getPathfinder().hasPath()) {
                de.aetherion.core.api.Vfx.own(mob.getLocation(), "mob.ore_troll.step", 0.5f, 1.0f);
            }
        }
    }

    private void tickKeepAlive() {
        Iterator<Map.Entry<UUID, UUID>> it = liveTrolls.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> entry = it.next();
            Entity raw = Bukkit.getEntity(entry.getKey());
            if (!(raw instanceof Mob mob) || !mob.isValid() || mob.isDead() || !isOreTroll(mob)) {
                it.remove();
                continue;
            }
            mob.setRemoveWhenFarAway(false);
            mob.setPersistent(true);
            LivingEntity target = mob.getTarget();
            if (target instanceof Player player && player.isOnline() && !player.isDead()) {
                continue;
            }
            Player next = nearestPlayer(mob.getLocation(), null);
            if (next != null) {
                mob.setTarget(next);
                entry.setValue(next.getUniqueId());
            }
        }
    }

    private static Player nearestPlayer(Location at, UUID exclude) {
        if (at == null || at.getWorld() == null) {
            return null;
        }
        Player best = null;
        double bestDist = KEEP_RANGE * KEEP_RANGE;
        for (Player player : at.getWorld().getPlayers()) {
            if (player == null || !player.isOnline() || player.isDead()
                    || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (exclude != null && player.getUniqueId().equals(exclude)) {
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

    public int miningBossDamage(ItemStack tool) {
        if (!isPickaxe(tool)) {
            return 0;
        }
        Rarity rarity = itemManager.getRarity(tool);
        if (rarity == null) {
            rarity = Rarity.COMMON;
        }
        int tier = rarity.ordinal() + 1;
        String id = itemManager.getItemId(tool);
        if (id != null && "vein_siphon".equalsIgnoreCase(id)) {
            return 10 + tier;
        }
        return tier;
    }

    private static boolean isPickaxe(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        Material type = stack.getType();
        String name = type.name();
        return name.endsWith("_PICKAXE") || org.bukkit.Tag.ITEMS_PICKAXES.isTagged(type);
    }

    private static void setAttr(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance attr = entity.getAttribute(attribute);
        if (attr == null) {
            try {
                String modern = attribute.name().replace("GENERIC_", "");
                attr = entity.getAttribute(Attribute.valueOf(modern));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (attr != null) {
            attr.setBaseValue(value);
        }
    }
}
