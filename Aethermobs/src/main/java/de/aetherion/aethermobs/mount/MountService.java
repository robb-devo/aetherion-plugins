package de.aetherion.aethermobs.mount;

import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.pet.PetDefinition;
import de.aetherion.aethermobs.model.PetVariant;
import de.aetherion.aethermobs.pet.PetInstance;
import de.aetherion.aethermobs.pet.body.PetBody;
import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.AbstractHorseInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mounts (beta prototype, 2026-11-29): call your mount with its saddle, ride, step off and it is gone.
 * <ul>
 *   <li>Underneath: a vanilla horse, invisible, invulnerable, tamed by the rider, never saved. The client steers it,
 *   so riding is as smooth as any horse.</li>
 *   <li>On top: a pet body (Rig) riding an invisible anchor that rides the horse. The body follows the horse on the
 *   client for free; the server only writes keyframes (gait extremes, turns) under the pet bodies' shared budget.</li>
 *   <li>Cheap by design: one mount per rider, a hard cap per server, nothing left behind (dismount, quit, death,
 *   world change, teleport or a hit all send it away; leftovers are swept on start).</li>
 * </ul>
 * Ownership is a list on the player (travels with the character); the saddle item names its mount and its owner.
 */
public final class MountService implements Listener, Runnable {

    public static final int MAX_ACTIVE = 40;
    private static final long CALL_COOLDOWN_MS = 3_000L;

    private final AetherMobs plugin;
    private final NamespacedKey typeKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey ownedKey;
    private final NamespacedKey entityKey;
    private final Map<UUID, Active> active = new HashMap<>();
    private final Map<UUID, Long> lastCall = new HashMap<>();
    private BukkitTask task;

    private static final class Active {
        final MountType type;
        final Horse horse;
        final ItemDisplay anchor;
        final PetBody body;
        int age;
        boolean dropped;

        Active(MountType type, Horse horse, ItemDisplay anchor, PetBody body) {
            this.type = type;
            this.horse = horse;
            this.anchor = anchor;
            this.body = body;
        }
    }

    public MountService(AetherMobs plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "mount_type");
        this.ownerKey = new NamespacedKey(plugin, "mount_owner");
        this.ownedKey = new NamespacedKey(plugin, "mounts_owned");
        this.entityKey = new NamespacedKey(plugin, "mount_entity");
    }

    public void start() {
        sweep();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (UUID rider : new ArrayList<>(active.keySet())) {
            remove(rider, null);
        }
        sweep();
    }

    /** Leftovers from a crash: every entity tagged as a mount part, in every loaded world. */
    private void sweep() {
        int removed = 0;
        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(entityKey, PersistentDataType.STRING)) {
                    entity.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("[Mounts] swept " + removed + " leftover mount entities.");
        }
    }

    // ------------------------------------------------------------------ items + ownership

    /** The saddle that calls one mount for its owner. */
    public ItemStack saddle(MountType type, Player owner) {
        boolean de = owner != null && AetherServices.german(owner);
        ItemStack item = new ItemStack(Material.SADDLE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text("✦ " + type.name(de), NamedTextColor.GOLD)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(line(de ? "Rechtsklick: dein Reittier rufen." : "Right-click: call your mount.", NamedTextColor.GRAY));
            lore.add(line(de ? "Absteigen schickt es zurück in den Stall." : "Step off and it goes back to the stable.", NamedTextColor.GRAY));
            lore.add(line(de ? "Ein Treffer im Kampf wirft dich ab." : "A hit in a fight throws you off.", NamedTextColor.DARK_GRAY));
            if (owner != null) {
                lore.add(line((de ? "Gehört " : "Belongs to ") + owner.getName(), NamedTextColor.DARK_GRAY));
            }
            meta.lore(lore);
            meta.setEnchantmentGlintOverride(true);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(typeKey, PersistentDataType.STRING, type.id());
            if (owner != null) {
                pdc.set(ownerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false);
    }

    public MountType typeOf(ItemStack item) {
        if (item == null || item.getType() != Material.SADDLE || !item.hasItemMeta()) {
            return null;
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        return MountType.byId(id);
    }

    private UUID ownerOf(ItemStack item) {
        String raw = item == null || !item.hasItemMeta() ? null
                : item.getItemMeta().getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public Set<MountType> owned(Player player) {
        Set<MountType> out = new LinkedHashSet<>();
        String raw = player.getPersistentDataContainer().get(ownedKey, PersistentDataType.STRING);
        if (raw != null) {
            for (String id : raw.split(",")) {
                MountType type = MountType.byId(id);
                if (type != null) {
                    out.add(type);
                }
            }
        }
        return out;
    }

    /** Owns the mount from now on and gets its saddle (also a lost saddle again). */
    public void grant(Player player, MountType type) {
        Set<MountType> have = owned(player);
        have.add(type);
        StringBuilder ids = new StringBuilder();
        for (MountType t : have) {
            if (ids.length() > 0) {
                ids.append(',');
            }
            ids.append(t.id());
        }
        player.getPersistentDataContainer().set(ownedKey, PersistentDataType.STRING, ids.toString());
        Map<Integer, ItemStack> left = player.getInventory().addItem(saddle(type, player));
        for (ItemStack rest : left.values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
    }

    public boolean isRiding(Player player) {
        Active a = active.get(player.getUniqueId());
        return a != null && player.getVehicle() != null && player.getVehicle().equals(a.horse);
    }

    public int activeCount() {
        return active.size();
    }

    // ------------------------------------------------------------------ call + send away

    /** Calls the mount under the rider. Returns a refusal line (already in the player's language) or null. */
    public String call(Player player, MountType type) {
        boolean de = AetherServices.german(player);
        if (type == null) {
            return de ? "Dieses Reittier gibt es nicht." : "That mount does not exist.";
        }
        if (!owned(player).contains(type) && !player.hasPermission("aetherion.dev")) {
            return de ? "Das ist nicht dein Reittier." : "That is not your mount.";
        }
        if (player.getGameMode() == GameMode.SPECTATOR || player.isInsideVehicle() || player.isGliding()
                || player.isFlying() || player.isSwimming()) {
            return de ? "Jetzt nicht: steh erst fest auf dem Boden." : "Not now: stand on solid ground first.";
        }
        if (!player.isOnGround()) {
            return de ? "Erst landen, dann rufen." : "Land first, then call.";
        }
        if (!plugin.getConfig().getBoolean("mounts.enabled", true) || blockedWorld(player.getWorld().getName())) {
            return de ? "Hier kommt kein Reittier hin." : "No mount can reach you here.";
        }
        long now = System.currentTimeMillis();
        Long last = lastCall.get(player.getUniqueId());
        if (last != null && now - last < CALL_COOLDOWN_MS) {
            return de ? "Gleich. Es ist noch unterwegs." : "In a moment. It is still on its way.";
        }
        if (active.size() >= MAX_ACTIVE && !active.containsKey(player.getUniqueId())) {
            return de ? "Gerade sind zu viele Reittiere unterwegs." : "Too many mounts are out right now.";
        }
        PetDefinition def = plugin.getPetRegistry() == null ? null : plugin.getPetRegistry().get(type.species());
        if (def == null) {
            return de ? "Dieses Reittier hat gerade keinen Körper." : "This mount has no body right now.";
        }
        lastCall.put(player.getUniqueId(), now);
        remove(player.getUniqueId(), null);

        Location at = player.getLocation().clone();
        at.setPitch(0f);
        Horse horse;
        ItemDisplay anchor;
        try {
            horse = at.getWorld().spawn(at, Horse.class, h -> {
                h.setPersistent(false);
                h.setRemoveWhenFarAway(false);
                h.setAdult();
                h.setAgeLock(true);
                h.setTamed(true);
                h.setOwner(player);
                h.setColor(Horse.Color.BROWN);
                h.setStyle(Horse.Style.NONE);
                h.getInventory().setSaddle(new ItemStack(Material.SADDLE));
                h.setInvisible(true);
                h.setInvulnerable(true);
                h.setCollidable(false);
                h.setCanPickupItems(false);
                h.setJumpStrength(type.jump());
                setBase(h, Attribute.GENERIC_MOVEMENT_SPEED, type.speed());
                setBase(h, Attribute.GENERIC_MAX_HEALTH, type.health());
                h.setHealth(type.health());
                h.getPersistentDataContainer().set(entityKey, PersistentDataType.STRING, player.getUniqueId().toString());
                // Pet-owned: the spawn guards, the Borderlands animal cull and the wildlife labels all leave it alone.
                h.getPersistentDataContainer().set(AetherKeys.PET_ENTITY, PersistentDataType.BYTE, (byte) 1);
            });
            anchor = at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setBillboard(Display.Billboard.FIXED);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setTeleportDuration(2);
                d.getPersistentDataContainer().set(entityKey, PersistentDataType.STRING, player.getUniqueId().toString());
                d.getPersistentDataContainer().set(AetherKeys.PET_ENTITY, PersistentDataType.BYTE, (byte) 1);
            });
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("[Mounts] could not spawn a mount for " + player.getName() + ": " + ex);
            return de ? "Das Reittier kam nicht durch." : "The mount could not get through.";
        }
        // The rider first: a horse is steered by its first passenger.
        if (!horse.addPassenger(player) || !horse.addPassenger(anchor)) {
            horse.remove();
            anchor.remove();
            return de ? "Aufsteigen ging hier nicht." : "Could not get on here.";
        }
        PetBody body;
        try {
            body = PetBody.mount(new PetInstance(def, type.bodyRarity(), PetVariant.NORMAL), type.height());
            body.attach(plugin, anchor);
        } catch (Throwable ex) {
            plugin.getLogger().warning("[Mounts] body failed for " + type.id() + ": " + ex);
            horse.remove();
            anchor.remove();
            return de ? "Das Reittier hat gerade keinen Körper." : "This mount has no body right now.";
        }
        active.put(player.getUniqueId(), new Active(type, horse, anchor, body));
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_SADDLE, SoundCategory.PLAYERS, 0.8f, 1.0f);
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_AMBIENT, SoundCategory.NEUTRAL, 0.5f, 1.05f);
        return null;
    }

    /** The tutorial isle and the dungeon instances stay on foot; config {@code mounts.blocked-worlds} adds more. */
    private boolean blockedWorld(String world) {
        if (world == null) {
            return true;
        }
        String w = world.toLowerCase(java.util.Locale.ROOT);
        // the tutorial isle, the dungeon floors (aedun_*) and the instanced boss arenas
        if (w.equals("morningbell") || w.startsWith("aedun_") || w.startsWith("dungeon") || w.contains("_dungeon")
                || w.equals("helios_requiem") || w.equals("world_eater") || w.equals("ashen_void")) {
            return true;
        }
        return plugin.getConfig().getStringList("mounts.blocked-worlds").contains(world);
    }

    private static void setBase(Horse horse, Attribute attribute, double value) {
        AttributeInstance inst = horse.getAttribute(attribute);
        if (inst != null) {
            inst.setBaseValue(value);
        }
    }

    /** Sends the rider's mount away (null reason: quietly). */
    public void remove(UUID rider, String reason) {
        Active a = active.remove(rider);
        if (a == null) {
            return;
        }
        a.dropped = true;
        try {
            a.body.remove();
        } catch (Throwable ignored) {
            // the body is only displays
        }
        Player player = Bukkit.getPlayer(rider);
        if (player != null && a.horse.isValid() && a.horse.getPassengers().contains(player)) {
            a.horse.removePassenger(player);
        }
        if (a.anchor.isValid()) {
            a.anchor.remove();
        }
        if (a.horse.isValid()) {
            a.horse.remove();
        }
        if (player != null && reason != null) {
            ActionBarLane.show(player, Component.text(reason, NamedTextColor.GRAY));
        }
    }

    // ------------------------------------------------------------------ the tick: drive the bodies

    @Override
    public void run() {
        if (active.isEmpty()) {
            return;
        }
        List<UUID> gone = null;
        for (Map.Entry<UUID, Active> e : active.entrySet()) {
            Active a = e.getValue();
            Player rider = Bukkit.getPlayer(e.getKey());
            if (rider == null || !a.horse.isValid() || !a.anchor.isValid()
                    || rider.getVehicle() == null || !rider.getVehicle().equals(a.horse)) {
                if (gone == null) {
                    gone = new ArrayList<>();
                }
                gone.add(e.getKey());
                continue;
            }
            a.age++;
            if (a.age == 2) {
                // The anchor rides at the horse's saddle point: drop the body back to the horse's feet.
                double drop = a.horse.getLocation().getY() - a.anchor.getLocation().getY();
                a.body.setBaseY((float) drop);
            }
            try {
                Location at = a.horse.getLocation();
                a.body.tick(1, at, at.getYaw(), false);
            } catch (Throwable ex) {
                plugin.getLogger().warning("[Mounts] body tick failed for " + rider.getName() + ": " + ex);
                if (gone == null) {
                    gone = new ArrayList<>();
                }
                gone.add(e.getKey());
            }
        }
        if (gone != null) {
            for (UUID id : gone) {
                remove(id, null);
            }
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        MountType type = typeOf(event.getItem());
        if (type == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        boolean de = AetherServices.german(player);
        if (isRiding(player)) {
            remove(player.getUniqueId(), de ? "Dein Reittier läuft zurück in den Stall." : "Your mount trots back to the stable.");
            return;
        }
        UUID owner = ownerOf(event.getItem());
        if (owner != null && !owner.equals(player.getUniqueId()) && !player.hasPermission("aetherion.dev")) {
            ActionBarLane.show(player, Component.text(de ? "Dieser Sattel gehört jemand anderem." : "This saddle belongs to someone else.",
                    NamedTextColor.RED));
            return;
        }
        String refused = call(player, type);
        if (refused != null) {
            ActionBarLane.show(player, Component.text(refused, NamedTextColor.YELLOW));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player && active.containsKey(player.getUniqueId())) {
            Active a = active.get(player.getUniqueId());
            if (a != null && event.getDismounted().equals(a.horse) && !a.dropped) {
                Bukkit.getScheduler().runTask(plugin, () -> remove(player.getUniqueId(), null));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        remove(event.getPlayer().getUniqueId(), null);
        lastCall.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        remove(event.getEntity().getUniqueId(), null);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        remove(event.getPlayer().getUniqueId(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.DISMOUNT
                || event.getCause() == PlayerTeleportEvent.TeleportCause.EXIT_BED) {
            return;
        }
        if (active.containsKey(event.getPlayer().getUniqueId())) {
            remove(event.getPlayer().getUniqueId(), null);
        }
    }

    /** A hit in a fight throws the rider off (either way round); the mount itself takes nothing. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity victim = event.getEntity();
        Entity damager = event.getDamager();
        if (damager instanceof org.bukkit.entity.Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        for (Entity who : new Entity[] {victim, damager}) {
            if (who instanceof Player player && active.containsKey(player.getUniqueId())) {
                boolean de = AetherServices.german(player);
                Bukkit.getScheduler().runTask(plugin, () -> remove(player.getUniqueId(),
                        de ? "Im Kampf steigst du ab." : "In a fight you are on foot."));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMountDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Horse horse && isMountEntity(horse)) {
            event.setCancelled(true);
        }
    }

    /** Nobody else climbs on, leashes or feeds somebody's mount, and a mount's saddle never goes on an animal. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTouch(PlayerInteractEntityEvent event) {
        if (isMountEntity(event.getRightClicked())) {
            event.setCancelled(true);
            return;
        }
        ItemStack hand = event.getHand() == EquipmentSlot.OFF_HAND
                ? event.getPlayer().getInventory().getItemInOffHand()
                : event.getPlayer().getInventory().getItemInMainHand();
        if (typeOf(hand) != null) {
            event.setCancelled(true);
        }
    }

    /** The horse's own inventory (saddle slot) stays shut. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventory(InventoryOpenEvent event) {
        if (event.getInventory() instanceof AbstractHorseInventory inv
                && inv.getHolder() instanceof Horse horse && isMountEntity(horse)) {
            event.setCancelled(true);
        }
    }

    private boolean isMountEntity(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(entityKey, PersistentDataType.STRING);
    }

    // ------------------------------------------------------------------ dev bench (load test)

    /** DEV: n riderless mounts with bodies wander near the player for some seconds (body cost without riders). */
    public int bench(Player near, MountType type, int count, int seconds) {
        PetDefinition def = plugin.getPetRegistry() == null ? null : plugin.getPetRegistry().get(type.species());
        if (def == null) {
            return 0;
        }
        List<Object[]> spawned = new ArrayList<>();
        for (int i = 0; i < Math.min(count, MAX_ACTIVE); i++) {
            double angle = Math.PI * 2 * i / Math.max(1, count);
            Location at = near.getLocation().clone().add(Math.cos(angle) * 6, 0, Math.sin(angle) * 6);
            at = at.getWorld().getHighestBlockAt(at).getLocation().add(0.5, 1, 0.5);
            Horse horse = at.getWorld().spawn(at, Horse.class, h -> {
                h.setPersistent(false);
                h.setAdult();
                h.setTamed(true);
                h.setInvisible(true);
                h.setInvulnerable(true);
                h.setStyle(Horse.Style.NONE);
                h.getPersistentDataContainer().set(entityKey, PersistentDataType.STRING, "bench");
                h.getPersistentDataContainer().set(AetherKeys.PET_ENTITY, PersistentDataType.BYTE, (byte) 1);
            });
            ItemDisplay anchor = at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setTeleportDuration(2);
                d.getPersistentDataContainer().set(entityKey, PersistentDataType.STRING, "bench");
            });
            horse.addPassenger(anchor);
            PetBody body = PetBody.mount(new PetInstance(def, type.bodyRarity(), PetVariant.NORMAL), type.height());
            body.attach(plugin, anchor);
            spawned.add(new Object[] {horse, anchor, body});
        }
        final int[] age = {0};
        final BukkitTask[] loop = new BukkitTask[1];
        loop[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            age[0]++;
            for (Object[] o : spawned) {
                Horse h = (Horse) o[0];
                ItemDisplay d = (ItemDisplay) o[1];
                PetBody b = (PetBody) o[2];
                if (!h.isValid() || !d.isValid()) {
                    continue;
                }
                if (age[0] == 2) {
                    b.setBaseY((float) (h.getLocation().getY() - d.getLocation().getY()));
                }
                Location at = h.getLocation();
                b.tick(1, at, at.getYaw(), false);
            }
            if (age[0] >= seconds * 20) {
                for (Object[] o : spawned) {
                    ((PetBody) o[2]).remove();
                    ((ItemDisplay) o[1]).remove();
                    ((Horse) o[0]).remove();
                }
                loop[0].cancel();
            }
        }, 1L, 1L);
        return spawned.size();
    }
}
