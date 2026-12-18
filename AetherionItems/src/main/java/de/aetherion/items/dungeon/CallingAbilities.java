package de.aetherion.items.dungeon;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.DungeonAccess;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.exile.Say;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.combat.AbilityCooldownHud;
import de.aetherion.items.combat.ScriptedHits;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.listener.ProgressionEffects;
import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.manager.ItemManager;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the callings do: the five abilities Sneak + F casts during a run (the worn chestplate decides which), and the
 * five passives. (Until 2026-12-18 a sigil in the ninth slot cast them; old sigils are taken back.) Every number is {@link Callings}'s; nothing here works outside a run.
 *
 * <p>Effects are drawn with the display kit ({@link Vfx}); sounds are recorded ones from the pack, used as
 * stand-ins until the callings have their own.
 */
public final class CallingAbilities implements Listener {

    /** The key of the cooldown row in the Status rows. */
    private static final String COOLDOWN_KEY = "deep_calling";
    private static final int SYNC_TICKS = 20;
    private static final int PULSE_TICKS = 10;

    private record Buff(long until, double size) {
    }

    private static final class Totem {
        private final Location at;
        private final long until;
        private final double strength;
        private final ItemDisplay body;

        private Totem(Location at, long until, double strength, ItemDisplay body) {
            this.at = at;
            this.until = until;
            this.strength = strength;
            this.body = body;
        }
    }

    private record Ring(UUID owner, Location at, long until, double strength) {
    }

    private static CallingAbilities instance;

    private final AetherionItems plugin;
    private final ItemManager items;
    private final DeepItems deep;

    private final Map<UUID, Long> readyAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> hushedUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Buff> standFast = new ConcurrentHashMap<>();
    private final Map<UUID, Buff> warcry = new ConcurrentHashMap<>();
    private final Map<UUID, Long> staggering = new ConcurrentHashMap<>();
    private final Map<UUID, Buff> sureCrit = new ConcurrentHashMap<>();
    private final Map<UUID, Long> unseen = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> hits = new ConcurrentHashMap<>();
    private final Map<UUID, List<Long>> wisps = new ConcurrentHashMap<>();
    private final List<Totem> totems = new ArrayList<>();
    private final List<Ring> rings = new ArrayList<>();

    public CallingAbilities(AetherionItems plugin, ItemManager items, DeepItems deep) {
        this.plugin = plugin;
        this.items = items;
        this.deep = deep;
        instance = this;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::syncAll, SYNC_TICKS, SYNC_TICKS);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::pulse, PULSE_TICKS, PULSE_TICKS);
    }

    /** Plugin disable: every sigil goes back, every totem is taken down. */
    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            takeSigil(player);
        }
        for (Totem totem : totems) {
            if (totem.body != null) {
                totem.body.remove();
            }
        }
        totems.clear();
        rings.clear();
        if (instance == this) {
            instance = null;
        }
    }

    // ------------------------------------------------------------------ what the rest of the module asks

    /** In a run: the dungeon service says so, or the world's name does (the safety net). */
    public static boolean inRun(Player player) {
        if (player == null) {
            return false;
        }
        DungeonAccess dungeons = AetherServices.dungeons();
        return (dungeons != null && dungeons.inRun(player)) || DeepWear.inRun(player);
    }

    /**
     * Slip's sure crit: the factor on the crit multiplier if this player's next hit is one, taken with this call;
     * 0 when none is waiting.
     */
    public static double takeSureCrit(Player player) {
        CallingAbilities self = instance;
        if (self == null || player == null) {
            return 0.0;
        }
        Buff waiting = self.sureCrit.remove(player.getUniqueId());
        return waiting == null || waiting.until < Bukkit.getCurrentTick() ? 0.0 : waiting.size;
    }

    /**
     * What the callings put on a hit of this player on this target: Shade's blow from behind, Warcry, the
     * Spiritbind's wisps, a totem's mark on the target. 1 when nothing applies.
     */
    public static double outgoing(Player attacker, Entity target) {
        CallingAbilities self = instance;
        if (self == null || attacker == null || target == null || !inRun(attacker)) {
            return 1.0;
        }
        long now = Bukkit.getCurrentTick();
        double factor = 1.0;
        DungeonCalling calling = DeepWear.calling(attacker, self.items);
        if (calling == DungeonCalling.SHADE && behind(attacker.getLocation(), target.getLocation())) {
            factor *= 1.0 + Callings.SHADE_BEHIND_BONUS;
        }
        Buff cry = self.warcry.get(attacker.getUniqueId());
        if (cry != null && cry.until >= now) {
            factor *= 1.0 + cry.size;
        }
        if (calling == DungeonCalling.SPIRITBIND) {
            factor *= 1.0 + Callings.WISP_BONUS * self.liveWisps(attacker.getUniqueId(), now);
        }
        double mark = 0.0;
        for (Totem totem : self.totems) {
            if (totem.until >= now && near(totem.at, target.getLocation(), Callings.TOTEM_RADIUS)) {
                mark = Math.max(mark, Callings.TOTEM_VULNERABLE * totem.strength);
            }
        }
        return factor * (1.0 + mark);
    }

    /** The share of dealt damage the Leech traits of the worn pieces give back (0.01 = 1 %). */
    public static double leechFraction(Player player) {
        CallingAbilities self = instance;
        return self == null ? 0.0 : self.traitTotal(player, DeepTrait.LEECH) / 100.0;
    }

    public void hush(Player player, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        hushedUntil.merge(player.getUniqueId(), (long) Bukkit.getCurrentTick() + ticks, Math::max);
    }

    // ------------------------------------------------------------------ the sigil

    /**
     * The ninth slot stays the player's own (the Journal) everywhere, in the Deep too (Robb 2026-12-18: "im dungeon
     * is auf dem letzten slot einfach immernoch die kack dungeon map" / "Es ist Ausrüstung, Bro"): the calling is
     * worn, its ability is Sneak + F ({@link #onCallingKey}). This only takes back a sigil an older build handed out
     * and gives the kept item back.
     */
    public void sync(Player player) {
        if (player == null || !player.isOnline() || player.isDead()) {
            return;
        }
        takeSigil(player);
    }

    /** Takes the sigil and gives the player's own ninth-slot item back. */
    public void takeSigil(Player player) {
        if (player == null) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (isSigil(inventory.getItem(Callings.SIGIL_SLOT))) {
            inventory.setItem(Callings.SIGIL_SLOT, null);
        }
        purge(player, false);
        ItemStack kept = kept(player);
        if (kept != null) {
            player.getPersistentDataContainer().remove(keptKey());
            if (inventory.getItem(Callings.SIGIL_SLOT) == null) {
                inventory.setItem(Callings.SIGIL_SLOT, kept);
            } else {
                de.aetherion.core.api.Stash.overflow(player, kept);
            }
        }
    }

    private ItemStack sigil(Player player, DungeonCalling calling, int rank) {
        try (de.aetherion.items.item.LoreLocale.Scope ignored = de.aetherion.items.item.LoreLocale.viewing(player)) {
            ItemStack sigil = deep.sigil(calling, rank);
            items.refreshItemLore(sigil);
            return sigil;
        }
    }

    /** The player's own item is written onto the player, so a crash or a quit in a run cannot lose it. */
    private void keep(Player player, ItemStack own) {
        if (own == null || own.getType().isAir()) {
            return;
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        if (pdc.has(keptKey(), PersistentDataType.BYTE_ARRAY)) {
            // one is already kept safe (should not happen): this one must not overwrite it
            de.aetherion.core.api.Stash.overflow(player, own);
            return;
        }
        pdc.set(keptKey(), PersistentDataType.BYTE_ARRAY, own.serializeAsBytes());
    }

    private ItemStack kept(Player player) {
        byte[] bytes = player.getPersistentDataContainer().get(keptKey(), PersistentDataType.BYTE_ARRAY);
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try {
            return ItemStack.deserializeBytes(bytes);
        } catch (RuntimeException unreadable) {
            plugin.getLogger().warning("Kept ninth-slot item of " + player.getName() + " could not be read.");
            return null;
        }
    }

    /** Removes sigils that sit anywhere they must not: every slot outside a run, every slot but the ninth in one. */
    private void purge(Player player, boolean keepNinth) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (keepNinth && slot == Callings.SIGIL_SLOT) {
                continue;
            }
            if (isSigil(inventory.getItem(slot))) {
                inventory.setItem(slot, null);
            }
        }
        if (isSigil(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
    }

    private boolean isSigil(ItemStack item) {
        return item != null && item.getType() == Material.PRISMARINE_SHARD && DeepGear.isSigil(items.getItemId(item));
    }

    private void syncAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            sync(player);
        }
    }

    private void later(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, () -> sync(player));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        later(event.getPlayer());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        later(player);
        // tooltips tell the values that count where the player stands: write them again on the way in and out
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                items.refreshPlayerItems(player);
            }
        });
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        later(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        takeSigil(player);
        forget(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        event.getDrops().removeIf(this::isSigil);
        if (!event.getKeepInventory()) {
            // the inventory falls: the kept item falls with it instead of waiting for a slot that is gone
            ItemStack kept = kept(player);
            if (kept != null) {
                player.getPersistentDataContainer().remove(keptKey());
                event.getDrops().add(kept);
            }
            player.getInventory().setItem(Callings.SIGIL_SLOT, null);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        boolean ninth = event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() == Callings.SIGIL_SLOT
                && isSigil(event.getWhoClicked().getInventory().getItem(Callings.SIGIL_SLOT));
        if (ninth || isSigil(event.getCurrentItem()) || isSigil(event.getCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (isSigil(event.getOldCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isSigil(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (isSigil(event.getMainHandItem()) || isSigil(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ casting

    /**
     * Sneak + F in a run casts the worn calling's ability. F alone is the guard / parry everyone knows; with Sneak it
     * was only a plain hand swap, which nobody needs mid-fight.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCallingKey(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!player.isSneaking() || !inRun(player)) {
            return;
        }
        DungeonCalling calling = DeepWear.calling(player, items);
        if (calling == null) {
            return;
        }
        event.setCancelled(true);
        cast(player, calling, Math.max(1, DeepWear.rank(player, items)));
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!isSigil(player.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        DungeonCalling calling = inRun(player) ? DeepWear.calling(player, items) : null;
        if (calling == null) {
            takeSigil(player);
            return;
        }
        cast(player, calling, Math.max(1, DeepWear.rank(player, items)));
    }

    private void cast(Player player, DungeonCalling calling, int rank) {
        UUID id = player.getUniqueId();
        long tick = Bukkit.getCurrentTick();
        Long hushed = hushedUntil.get(id);
        if (hushed != null && hushed > tick) {
            ActionBarLane.show(player, Say.t(player, "§7Hushed. Your calling does not answer.",
                    "§7Verstummt. Deine Berufung antwortet nicht."), 30);
            Vfx.own(player, "ui.deny", 0.7f, 0.8f);
            return;
        }
        long now = System.currentTimeMillis();
        Long ready = readyAt.get(id);
        if (ready != null && ready > now) {
            AbilityCooldownHud.denied(player, COOLDOWN_KEY);
            Vfx.own(player, "ui.deny", 0.6f, 1.0f);
            return;
        }
        double strength = Callings.strength(rank);
        switch (calling) {
            case BULWARK -> standFast(player, strength, tick);
            case SHADE -> slip(player, strength, tick);
            case VANGUARD -> warcry(player, strength, tick);
            case SANCTUARY -> mend(player, strength, tick);
            case SPIRITBIND -> totem(player, strength, tick);
        }
        long cooldown = Math.max(1L, Math.round(
                ProgressionEffects.cooldownMs(player, items, Callings.cooldownSeconds(calling) * 1000L)
                        * echoFactor(player)));
        readyAt.put(id, now + cooldown);
        AbilityCooldownHud.armPinnedMs(player, COOLDOWN_KEY, Callings.ability(calling, Say.german(player)), cooldown);
        player.setCooldown(Material.PRISMARINE_SHARD, (int) Math.max(1L, cooldown / 50L));
    }

    /** Echo: every piece with the trait recharges the ability faster, together never past the ladder's cap. */
    private double echoFactor(Player player) {
        return 1.0 - Math.min(DungeonLadder.ECHO_CAP, traitTotal(player, DeepTrait.ECHO) / 100.0);
    }

    private double traitTotal(Player player, DeepTrait trait) {
        if (player == null) {
            return 0.0;
        }
        double total = 0.0;
        for (EquippedGear.Slot slot : EquippedGear.ALL) {
            DeepGear.Kind kind = DeepGear.parse(EquippedGear.itemId(player, slot, items));
            if (kind == null || !DeepGear.fits(kind, slot)) {
                continue;
            }
            ItemStack piece = switch (slot) {
                case MAIN_HAND -> player.getInventory().getItemInMainHand();
                case OFF_HAND -> player.getInventory().getItemInOffHand();
                case HELMET -> player.getInventory().getHelmet();
                case CHESTPLATE -> player.getInventory().getChestplate();
                case LEGGINGS -> player.getInventory().getLeggings();
                case BOOTS -> player.getInventory().getBoots();
            };
            ItemMeta meta = piece == null ? null : piece.getItemMeta();
            if (meta != null && DeepGear.trait(meta) == trait) {
                total += DungeonLadder.traitSize(trait, kind.rung(), DeepGear.marked(meta));
            }
        }
        return inRun(player) ? total : total * DungeonLadder.OUTSIDE_SHARE;
    }

    // ------------------------------------------------------------------ the five abilities

    /** Bulwark: a wall of shields. The caster and everyone behind them take less; monsters near turn on them. */
    private void standFast(Player player, double strength, long tick) {
        long until = tick + Callings.STAND_FAST_SECONDS * 20L;
        standFast.put(player.getUniqueId(), new Buff(until, Callings.STAND_FAST_REDUCTION * strength));
        taunt(player);
        Location feet = player.getLocation();
        Vfx.arc(feet.clone().add(0, 1.0, 0), Vfx.ICE, 2.2, feet.getYaw(), Callings.STAND_FAST_SECONDS * 20);
        Vfx.ring(feet, Vfx.ICE, Callings.STAND_FAST_BEHIND, 14);
        Vfx.own(feet, "combat.parry", 1.3f, 0.7f);
    }

    private void taunt(Player player) {
        for (Entity entity : player.getNearbyEntities(Callings.STAND_FAST_TAUNT, Callings.STAND_FAST_TAUNT,
                Callings.STAND_FAST_TAUNT)) {
            if (entity instanceof Mob mob && !mob.isDead()) {
                mob.setTarget(player);
            }
        }
    }

    /** Shade: a dash through anything, unseen for a moment, the next hit a sure crit. */
    private void slip(Player player, double strength, long tick) {
        Location from = player.getLocation();
        Location to = dashEnd(player);
        player.setFallDistance(0f);
        player.teleport(to);
        int unseenTicks = (int) Math.round(Callings.SLIP_UNSEEN_SECONDS * 20.0 * strength);
        unseen.put(player.getUniqueId(), tick + unseenTicks);
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, unseenTicks, 0, false, false, false));
        for (Entity entity : player.getNearbyEntities(24, 12, 24)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget()) && !AetherEntities.isBoss(mob)) {
                mob.setTarget(null);
            }
        }
        sureCrit.put(player.getUniqueId(), new Buff(tick + Callings.SLIP_CRIT_WINDOW_SECONDS * 20L,
                1.0 + (Callings.SLIP_CRIT_FACTOR - 1.0) * strength));
        Vfx.streak(from.clone().add(0, 1.0, 0), to.clone().add(0, 1.0, 0), Vfx.VOID, 0.5, 8);
        Vfx.mist(from.clone().add(0, 0.8, 0), Vfx.SMOKE, 1.4, new Vector(0, 0.02, 0), 16);
        Vfx.mist(to.clone().add(0, 0.8, 0), Vfx.SMOKE, 1.0, new Vector(0, 0.02, 0), 12);
        Vfx.own(from, "combat.dash", 1.0f, 1.1f);
    }

    /** The furthest spot along the look, up to the dash length, where the player can stand. */
    private static Location dashEnd(Player player) {
        Location start = player.getLocation();
        Vector step = start.getDirection().setY(0);
        if (step.lengthSquared() < 1.0e-6) {
            return start;
        }
        step.normalize().multiply(0.5);
        Location best = start;
        Location probe = start.clone();
        int steps = (int) Math.round(Callings.SLIP_DASH / 0.5);
        for (int i = 0; i < steps; i++) {
            probe.add(step);
            if (!probe.getWorld().getWorldBorder().isInside(probe)) {
                break;
            }
            if (probe.getBlock().isPassable() && probe.clone().add(0, 1, 0).getBlock().isPassable()
                    && !probe.clone().add(0, -1, 0).getBlock().isPassable()) {
                best = probe.clone();
            }
        }
        return best;
    }

    /** Vanguard: the party near hits harder, the caster's hits stagger. */
    private void warcry(Player player, double strength, long tick) {
        long until = tick + Callings.WARCRY_SECONDS * 20L;
        Location at = player.getLocation();
        for (Player member : party(player)) {
            if (near(at, member.getLocation(), Callings.WARCRY_RADIUS)) {
                warcry.put(member.getUniqueId(), new Buff(until, Callings.WARCRY_BONUS * strength));
                Vfx.pillar(member.getLocation(), Vfx.BLOOD, 0.6, 2.2, 14);
            }
        }
        staggering.put(player.getUniqueId(), until);
        Vfx.wave(at, Vfx.BLOOD, Callings.WARCRY_RADIUS, 14);
        Vfx.own(at, "hub.horn", 1.6f, 1.15f);
    }

    /** Sanctuary: a ring of light that heals everyone in it, second by second. */
    private void mend(Player player, double strength, long tick) {
        Location at = player.getLocation();
        rings.add(new Ring(player.getUniqueId(), at, tick + Callings.MEND_SECONDS * 20L, strength));
        Vfx.rune(at, Vfx.GOLD, Callings.MEND_RADIUS, Callings.MEND_SECONDS * 20);
        Vfx.ring(at, Vfx.LIFE, Callings.MEND_RADIUS, Callings.MEND_SECONDS * 20);
        Vfx.own(at, "hub.chime", 1.3f, 1.0f);
    }

    /** Spiritbind: a totem that slows enemies around it and marks them for everyone. */
    private void totem(Player player, double strength, long tick) {
        Location at = player.getLocation();
        ItemDisplay body = at.getWorld().spawn(at.clone().add(0, 0.9, 0), ItemDisplay.class, display -> {
            ItemStack model = new ItemStack(Material.TURTLE_SCUTE);
            ItemMeta meta = model.getItemMeta();
            if (meta != null) {
                meta.setCustomModelData(Callings.TOTEM_MODEL);
                model.setItemMeta(meta);
            }
            display.setItemStack(model);
            display.setPersistent(false);
            display.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
        });
        totems.add(new Totem(at, tick + Callings.TOTEM_SECONDS * 20L, strength, body));
        Vfx.ring(at, Vfx.SOUL, Callings.TOTEM_RADIUS, Callings.TOTEM_SECONDS * 20);
        Vfx.spiral(at, Vfx.SOUL, 0.7, 2.4, 20, 2);
        Vfx.own(at, "mine.lull_resonate", 1.3f, 0.9f);
    }

    /** Twice a second: rings heal on the second, totems slow, Stand Fast holds its taunt, what is over goes. */
    private void pulse() {
        long tick = Bukkit.getCurrentTick();
        boolean second = (tick / PULSE_TICKS) % 2 == 0;
        for (Iterator<Ring> it = rings.iterator(); it.hasNext(); ) {
            Ring ring = it.next();
            if (ring.until < tick) {
                it.remove();
                continue;
            }
            Player owner = Bukkit.getPlayer(ring.owner);
            if (!second || owner == null) {
                continue;
            }
            for (Player member : party(owner)) {
                if (near(ring.at, member.getLocation(), Callings.MEND_RADIUS)) {
                    heal(member, maxHealth(member) * Callings.MEND_HEAL_PER_SECOND * ring.strength);
                    Vfx.spark(member.getLocation().add(0, 1.6, 0), Vfx.LIFE, 0.5);
                }
            }
        }
        for (Iterator<Totem> it = totems.iterator(); it.hasNext(); ) {
            Totem totem = it.next();
            if (totem.until < tick || totem.at.getWorld() == null) {
                if (totem.body != null) {
                    totem.body.remove();
                }
                it.remove();
                continue;
            }
            int level = (int) Math.round(Callings.TOTEM_SLOW * totem.strength / 0.15) - 1;
            if (level < 0) {
                continue;
            }
            for (Entity entity : totem.at.getWorld().getNearbyEntities(totem.at, Callings.TOTEM_RADIUS,
                    Callings.TOTEM_RADIUS, Callings.TOTEM_RADIUS)) {
                if (entity instanceof Mob mob && !AetherEntities.isBoss(mob)
                        && near(totem.at, mob.getLocation(), Callings.TOTEM_RADIUS)) {
                    mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, PULSE_TICKS + 6, level, false,
                            false, false));
                }
            }
        }
        for (Map.Entry<UUID, Buff> entry : standFast.entrySet()) {
            Player bulwark = entry.getValue().until >= tick ? Bukkit.getPlayer(entry.getKey()) : null;
            if (bulwark != null && second) {
                taunt(bulwark);
            }
        }
        standFast.values().removeIf(buff -> buff.until < tick);
        warcry.values().removeIf(buff -> buff.until < tick);
        sureCrit.values().removeIf(buff -> buff.until < tick);
        staggering.values().removeIf(until -> until < tick);
        unseen.values().removeIf(until -> until < tick);
        hushedUntil.values().removeIf(until -> until < tick);
    }

    // ------------------------------------------------------------------ passives and what the abilities leave

    /** Bulwark's front, Stand Fast for the caster and for those behind them. Before Defense is counted. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !inRun(victim)) {
            return;
        }
        long tick = Bukkit.getCurrentTick();
        double taken = 1.0;
        if (event instanceof EntityDamageByEntityEvent by && DeepWear.calling(victim, items) == DungeonCalling.BULWARK) {
            Entity source = by.getDamager() instanceof Projectile projectile
                    && projectile.getShooter() instanceof Entity shooter ? shooter : by.getDamager();
            if (!behind(source.getLocation(), victim.getLocation())) {
                taken *= 1.0 - Callings.BULWARK_FRONT_REDUCTION;
            }
        }
        double wall = 0.0;
        for (Map.Entry<UUID, Buff> entry : standFast.entrySet()) {
            if (entry.getValue().until < tick) {
                continue;
            }
            if (entry.getKey().equals(victim.getUniqueId())) {
                wall = Math.max(wall, entry.getValue().size);
                continue;
            }
            Player bulwark = Bukkit.getPlayer(entry.getKey());
            if (bulwark != null && near(bulwark.getLocation(), victim.getLocation(), Callings.STAND_FAST_BEHIND)
                    && behind(victim.getLocation(), bulwark.getLocation())) {
                wall = Math.max(wall, entry.getValue().size);
            }
        }
        taken *= 1.0 - wall;
        if (taken < 1.0) {
            event.setDamage(event.getDamage() * taken);
        }
    }

    /** After the hit is final: Vanguard's cleave and stagger, Sanctuary's share for the weakest ally. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (ScriptedHits.isActive() || !(event.getEntity() instanceof LivingEntity target) || target instanceof Player) {
            return;
        }
        boolean melee = event.getDamager() instanceof Player;
        Player attacker = melee ? (Player) event.getDamager()
                : event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter
                ? shooter : null;
        if (attacker == null || !inRun(attacker)) {
            return;
        }
        double dealt = event.getFinalDamage();
        if (dealt <= 0.0) {
            return;
        }
        long tick = Bukkit.getCurrentTick();
        DungeonCalling calling = DeepWear.calling(attacker, items);
        if (calling == DungeonCalling.VANGUARD && melee
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            int count = hits.merge(attacker.getUniqueId(), 1, Integer::sum);
            if (count % Callings.VANGUARD_CLEAVE_EVERY == 0) {
                cleave(attacker, target, dealt * Callings.VANGUARD_CLEAVE_SHARE);
            }
        }
        Long stagger = staggering.get(attacker.getUniqueId());
        if (melee && stagger != null && stagger >= tick && target instanceof Mob mob && !AetherEntities.isBoss(mob)) {
            mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Callings.WARCRY_STAGGER_TICKS, 6, false,
                    false, false));
            Vfx.spark(mob.getLocation().add(0, 1.0, 0), Vfx.SPARK, 0.6);
        }
        if (calling == DungeonCalling.SANCTUARY) {
            Player weakest = null;
            double lowest = 1.0;
            for (Player member : party(attacker)) {
                if (member.equals(attacker) || member.isDead()
                        || !near(attacker.getLocation(), member.getLocation(), Callings.NEAR)) {
                    continue;
                }
                double share = member.getHealth() / Math.max(1.0, maxHealth(member));
                if (share < lowest) {
                    lowest = share;
                    weakest = member;
                }
            }
            if (weakest != null) {
                heal(weakest, dealt * Callings.SANCTUARY_HEAL_SHARE);
                Vfx.orb(target.getLocation().add(0, 1.0, 0), weakest.getLocation().add(0, 1.2, 0), Vfx.GOLD, 0.25, 10);
            }
        }
    }

    private void cleave(Player attacker, LivingEntity struck, double amount) {
        Location centre = struck.getLocation();
        Vfx.arc(centre.clone().add(0, 0.9, 0), Vfx.BLOOD, Callings.VANGUARD_CLEAVE_RADIUS, attacker.getLocation().getYaw(), 8);
        Vfx.own(centre, "combat.heavy", 0.9f, 1.1f);
        List<LivingEntity> others = new ArrayList<>();
        for (Entity entity : struck.getNearbyEntities(Callings.VANGUARD_CLEAVE_RADIUS, Callings.VANGUARD_CLEAVE_RADIUS,
                Callings.VANGUARD_CLEAVE_RADIUS)) {
            if (entity instanceof Mob mob && !mob.isDead()
                    && near(centre, mob.getLocation(), Callings.VANGUARD_CLEAVE_RADIUS)) {
                others.add(mob);
            }
        }
        // a hit with its own number: the weapon's stats must not be rolled onto it a second time
        ScriptedHits.run(() -> {
            for (LivingEntity other : others) {
                other.damage(amount, attacker);
            }
        });
    }

    /** Spiritbind: a slain monster leaves a wisp. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || event.getEntity() instanceof Player || !inRun(killer)
                || DeepWear.calling(killer, items) != DungeonCalling.SPIRITBIND) {
            return;
        }
        long tick = Bukkit.getCurrentTick();
        List<Long> live = wisps.computeIfAbsent(killer.getUniqueId(), id -> new ArrayList<>());
        live.removeIf(until -> until < tick);
        if (live.size() >= Callings.WISP_MAX) {
            live.remove(0);
        }
        live.add(tick + Callings.WISP_SECONDS * 20L);
        Vfx.orb(event.getEntity().getLocation().add(0, 0.8, 0), killer.getLocation().add(0, 1.4, 0), Vfx.SOUL, 0.3, 12);
        Vfx.own(killer, "pet.catch_success", 0.5f, 1.5f);
    }

    /** Unseen: nothing picks the Shade as its target while Slip hides them. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getTarget() instanceof Player player)) {
            return;
        }
        Long until = unseen.get(player.getUniqueId());
        if (until != null && until >= Bukkit.getCurrentTick() && !AetherEntities.isBoss(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ small things

    private int liveWisps(UUID player, long tick) {
        List<Long> live = wisps.get(player);
        if (live == null) {
            return 0;
        }
        live.removeIf(until -> until < tick);
        return Math.min(Callings.WISP_MAX, live.size());
    }

    /** The run's party; without the dungeon service, everyone in the same run world. */
    private static List<Player> party(Player player) {
        DungeonAccess dungeons = AetherServices.dungeons();
        List<Player> party = dungeons == null ? null : dungeons.runParty(player);
        if (party == null || party.isEmpty()) {
            party = new ArrayList<>(player.getWorld().getPlayers());
        }
        List<Player> here = new ArrayList<>();
        for (Player member : party) {
            if (member != null && member.isOnline() && member.getWorld().equals(player.getWorld())) {
                here.add(member);
            }
        }
        return here;
    }

    private void heal(Player player, double amount) {
        if (plugin.getHealthListener() != null) {
            plugin.getHealthListener().heal(player, amount);
        }
    }

    private static double maxHealth(Player player) {
        AttributeInstance max = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return max == null ? 20.0 : max.getValue();
    }

    private static boolean near(Location a, Location b, double reach) {
        return a.getWorld() != null && a.getWorld().equals(b.getWorld()) && a.distanceSquared(b) <= reach * reach;
    }

    /** True when {@code who} stands behind {@code whom}: on the far side of where {@code whom} looks. */
    private static boolean behind(Location who, Location whom) {
        if (who.getWorld() == null || !who.getWorld().equals(whom.getWorld())) {
            return false;
        }
        Vector facing = whom.getDirection().setY(0);
        Vector to = who.toVector().subtract(whom.toVector()).setY(0);
        if (facing.lengthSquared() < 1.0e-6 || to.lengthSquared() < 1.0e-6) {
            return false;
        }
        return facing.normalize().dot(to.normalize()) < 0.0;
    }

    private void forget(UUID id) {
        hushedUntil.remove(id);
        standFast.remove(id);
        warcry.remove(id);
        staggering.remove(id);
        sureCrit.remove(id);
        unseen.remove(id);
        hits.remove(id);
        wisps.remove(id);
    }

    private static org.bukkit.NamespacedKey keptKey() {
        return ItemKeys.key("deep_kept_ninth");
    }

}
