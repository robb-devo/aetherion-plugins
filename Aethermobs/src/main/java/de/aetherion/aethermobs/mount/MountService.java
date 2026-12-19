package de.aetherion.aethermobs.mount;

import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.pet.PetDefinition;
import de.aetherion.aethermobs.model.PetVariant;
import de.aetherion.aethermobs.pet.PetInstance;
import de.aetherion.aethermobs.pet.body.PetBody;
import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;
import de.aetherion.core.api.HudNotes;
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
    private final NamespacedKey toldKey;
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
        /** False while it waits in front of its rider (called, not mounted yet). */
        boolean ridden;
        int waiting;
        /** Server tick of the climb. The click that puts the rider up also "uses" the horseshoes in their hand. */
        int mountedTick;
        /** Breath left, 0..type.stamina(). */
        double stamina;
        /** Ticks into the running gallop, -1 while it trots. */
        int gallop = -1;
        /** Ticks since the last gallop ended. */
        int rested = 1000;
        /** Out of breath: no new gallop until some of it is back. */
        boolean winded;
        /** Pace on the horse right now, times the kind's speed. */
        double pace = 1.0;
        boolean forwardHeld;
        int lastPress = -1000;
        int released;
        /** Ticks forward has been held in a row (steering packets), and ticks the horse has moved in a row. */
        int heldTicks;
        int movingTicks;
        int still;
        double lastX;
        double lastZ;

        Active(MountType type, Horse horse, ItemDisplay anchor, PetBody body) {
            this.type = type;
            this.horse = horse;
            this.anchor = anchor;
            this.body = body;
            this.stamina = type.stamina();
        }
    }

    /** The stamina strip's id under the crosshair (drawn slim, see HudFocus.slim). */
    private static final String FOCUS = "mount";
    /** Two presses of forward this close together start a gallop (the client's own sprint tap is 7 ticks). */
    private static final int DOUBLE_TAP = 8;
    /** A gallop's start costs this share of the breath on top (no burst after burst). */
    private static final double START_COST = 0.12;
    /** No start below this share of the breath; a winded mount needs {@link #WINDED_BACK} first. */
    private static final double START_MIN = 0.20;
    private static final double WINDED_BACK = 0.40;
    /** Breath comes back after this long at a trot. */
    private static final int REST_TICKS = 20;
    /** The burst eases into the gallop over this many ticks. */
    private static final int DASH_EASE = 8;
    /**
     * The horse's own max health. Under 1.5 the client draws no mount hearts over the hotbar and keeps the hunger
     * row (Robb 2026-12-05: "leben vom pferd bitte ausblenden"); the mount takes no damage anyway.
     */
    private static final double HIDDEN_HEALTH = 1.0;

    /** How long a called mount waits for its rider before it trots off (ticks). */
    private static final int WAIT_TICKS = 15 * 20;
    /** A waiting mount trots off when its rider walks further than this. */
    private static final double WAIT_LEASH = 24.0;
    private static final int APPEAR_TICKS = 14;

    public MountService(AetherMobs plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "mount_type");
        this.ownerKey = new NamespacedKey(plugin, "mount_owner");
        this.ownedKey = new NamespacedKey(plugin, "mounts_owned");
        this.entityKey = new NamespacedKey(plugin, "mount_entity");
        // a new key (Robb 2026-12-19: he never noticed the old action bar line), so everybody sees the card again
        this.toldKey = new NamespacedKey(plugin, "mount_gallop_told2");
        try {
            de.aetherion.core.api.HudFocus.slim(FOCUS);
        } catch (LinkageError older) {
            // an older Core: the strip is drawn at full size
        }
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

    /** Temper's Iron Horseshoes' look (AetherionQuests MountChain, pack model on minecraft:iron_nugget). */
    private static final int HORSESHOES_CMD = 8611;

    /** The saddle that calls one mount for its owner. */
    public ItemStack saddle(MountType type, Player owner) {
        boolean de = owner != null && AetherServices.german(owner);
        // Robb 2026-12-04: the horse's item looks like Temper's horseshoes in the bag and in the hand
        // (Quests' CustomModelData 8611 on minecraft:iron_nugget); other mounts keep the saddle.
        boolean shoes = type == MountType.STEPPE_HORSE;
        ItemStack item = new ItemStack(shoes ? Material.IRON_NUGGET : Material.SADDLE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (shoes) {
                meta.setCustomModelData(HORSESHOES_CMD);
                meta.setMaxStackSize(1);
            }
            meta.displayName(Component.text("✦ " + type.name(de), NamedTextColor.GOLD)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            lore.add(line(de ? "Rechtsklick: dein Reittier rufen." : "Right-click: call your mount.", NamedTextColor.GRAY));
            lore.add(line(de ? "Rechtsklick aufs Reittier: aufsteigen." : "Right-click the mount: climb on.", NamedTextColor.GRAY));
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
        if (item == null || (item.getType() != Material.SADDLE && item.getType() != Material.IRON_NUGGET)
                || !item.hasItemMeta()) {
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
        de.aetherion.core.api.Stash.overflow(player, left.values());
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

        // 2026-11-30 (Robb: "das reittier, wenn man es ruft, kommt quasi einfach vor einem ... Und man kann
        // aufsteigen"): it appears a few steps ahead, turned towards the rider, and waits to be climbed on. Where
        // there is no room ahead it appears under the rider as before.
        Location ahead = spotAhead(player);
        boolean waits = ahead != null;
        Location at = waits ? ahead : player.getLocation().clone();
        at.setPitch(0f);
        if (!waits) {
            at.setYaw(player.getLocation().getYaw());
        }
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
                // a waiting mount stands still (no wandering off); it gets its legs when the rider is up
                setBase(h, Attribute.GENERIC_MOVEMENT_SPEED, waits ? 0.0 : type.speed());
                setBase(h, Attribute.GENERIC_MAX_HEALTH, HIDDEN_HEALTH);
                h.setHealth(HIDDEN_HEALTH);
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
        // The rider first: a horse is steered by its first passenger. A waiting mount carries only its body.
        if ((!waits && !horse.addPassenger(player)) || !horse.addPassenger(anchor)) {
            horse.remove();
            anchor.remove();
            return de ? "Aufsteigen ging hier nicht." : "Could not get on here.";
        }
        PetBody body;
        try {
            body = PetBody.mount(new PetInstance(def, type.bodyRarity(), PetVariant.NORMAL), type.height());
            body.attach(plugin, anchor);
            if (waits) {
                // Robb 2026-12-04: growing out of nothing looked like a mud pile rising. It now arrives as a horse,
                // a little small, and settles to full size over a soft moment.
                body.presence(0.62f, 1f, APPEAR_TICKS);
            }
        } catch (Throwable ex) {
            plugin.getLogger().warning("[Mounts] body failed for " + type.id() + ": " + ex);
            horse.remove();
            anchor.remove();
            return de ? "Das Reittier hat gerade keinen Körper." : "This mount has no body right now.";
        }
        Active a = new Active(type, horse, anchor, body);
        a.ridden = !waits;
        active.put(player.getUniqueId(), a);
        if (waits) {
            puff(at, true);
            at.getWorld().playSound(at, Sound.ENTITY_HORSE_GALLOP, SoundCategory.NEUTRAL, 0.7f, 1.0f);
            at.getWorld().playSound(at, Sound.ENTITY_HORSE_BREATHE, SoundCategory.NEUTRAL, 0.8f, 1.0f);
            ActionBarLane.show(player, Component.text(de ? "Rechtsklick auf dein Reittier: aufsteigen."
                    : "Right-click your mount to climb on.", NamedTextColor.GRAY));
        } else {
            player.playSound(player.getLocation(), Sound.ENTITY_HORSE_SADDLE, SoundCategory.PLAYERS, 0.8f, 1.0f);
            player.playSound(player.getLocation(), Sound.ENTITY_HORSE_AMBIENT, SoundCategory.NEUTRAL, 0.5f, 1.05f);
        }
        return null;
    }

    /** The rider climbs onto their waiting mount: it gets its legs, the saddle creaks. */
    private boolean climbOn(Player player, Active a) {
        if (a == null || a.ridden || !a.horse.isValid() || player.isInsideVehicle()) {
            return false;
        }
        setBase(a.horse, Attribute.GENERIC_MOVEMENT_SPEED, a.type.speed());
        // the rider must be the first passenger (the one who steers): the body's anchor goes back on after
        a.horse.removePassenger(a.anchor);
        if (!a.horse.addPassenger(player)) {
            a.horse.addPassenger(a.anchor);
            setBase(a.horse, Attribute.GENERIC_MOVEMENT_SPEED, 0.0);
            return false;
        }
        a.horse.addPassenger(a.anchor);
        a.ridden = true;
        a.mountedTick = Bukkit.getCurrentTick();
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_SADDLE, SoundCategory.PLAYERS, 0.8f, 1.0f);
        tellGallop(player);
        return true;
    }

    /** The first five rides say how to gallop (the short line, never chat). */
    private void tellGallop(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        int told = pdc.getOrDefault(toldKey, PersistentDataType.INTEGER, 0);
        if (told >= 5) {
            return;
        }
        pdc.set(toldKey, PersistentDataType.INTEGER, told + 1);
        boolean de = AetherServices.german(player);
        // Robb 2026-12-19: show it properly, the action bar line went unnoticed. A note card beside the compass
        // (the same as every other hint), the action bar only where the pack's HUD is off.
        boolean shown = false;
        try {
            shown = HudNotes.show(player, BarChrome.Icon.PAW,
                    Component.text(de ? "Schneller reiten" : "Ride faster"), NamedTextColor.GOLD,
                    java.util.List.of(
                            Component.text(de ? "Zweimal kurz W oder Sprint-Taste: Galopp" : "Double-tap W or Sprint: gallop",
                                    NamedTextColor.GRAY),
                            Component.text(de ? "Linksklick treibt auch an" : "Left-click spurs it on too",
                                    NamedTextColor.GRAY)), 160);
        } catch (LinkageError | RuntimeException older) {
            // an older Core: the action bar below
        }
        if (!shown) {
            ActionBarLane.show(player, Component.text(de ? "Galopp: zweimal kurz W, Sprint-Taste oder Linksklick."
                    : "Gallop: double-tap W, Sprint or left-click.", NamedTextColor.GRAY), 120, 0);
        }
    }

    // ------------------------------------------------------------------ gallop + breath

    /**
     * One tick of a ridden mount's pace and breath.
     * <p>
     * The horse is steered by its rider's client, which takes the horse's speed attribute from the server: a gallop
     * is that attribute raised (a burst for a few ticks, then the gallop's pace), so it stays as smooth as the trot.
     * A gallop starts on a double tap of forward (RideInput; the client does not send its sprint key on a horse) or
     * a left-click, runs while forward is held and there is breath, and ends at once otherwise. Breath comes back at
     * a trot. The strip under the crosshair shows only while breath is missing.
     */
    private void pace(Player rider, Active a) {
        MountType type = a.type;
        int now = Bukkit.getCurrentTick();
        boolean knows = false;
        boolean forward = false;
        try {
            knows = de.aetherion.core.api.RideInput.known() && de.aetherion.core.api.RideInput.fresh(rider);
            forward = knows && de.aetherion.core.api.RideInput.forward(rider) > 0.5f;
        } catch (LinkageError older) {
            // an older Core: gallop by left-click only
        }
        if (knows) {
            if (forward && !a.forwardHeld) {
                if (now - a.lastPress <= DOUBLE_TAP) {
                    startGallop(rider, a);
                }
                a.lastPress = now;
            }
            a.forwardHeld = forward;
            a.released = forward ? 0 : a.released + 1;
            a.heldTicks = forward ? a.heldTicks + 1 : 0;
        }
        Location at = a.horse.getLocation();
        double moved = Math.abs(at.getX() - a.lastX) + Math.abs(at.getZ() - a.lastZ);
        a.lastX = at.getX();
        a.lastZ = at.getZ();
        a.still = moved < 0.06 ? a.still + 1 : 0;
        a.movingTicks = moved < 0.06 ? 0 : a.movingTicks + 1;
        // 2026-12-06 (Robb's fourth run: "das pferd sprintet automatisch ... es soll nur sprinten, wenn man es
        // bedient"): no gallop by itself any more (for one day it started after half a second of forward). It starts
        // on a double tap of forward or a left-click, nothing else. The sprint key cannot do it: a 1.21.1 client
        // does not send it while it sits on a horse, and sneak is the dismount.
        if (a.gallop >= 0) {
            a.gallop++;
            a.stamina -= 1.0;
            boolean stopped = knows ? a.released > 3 : a.still > 8;
            if (a.stamina <= 0.0) {
                a.stamina = 0.0;
                a.winded = true;
                endGallop(rider, a, true);
            } else if (stopped || a.still > 12) {
                endGallop(rider, a, false);
            } else {
                double want;
                if (a.gallop <= type.dashTicks()) {
                    want = type.dash();
                } else if (a.gallop < type.dashTicks() + DASH_EASE) {
                    double t = (a.gallop - type.dashTicks()) / (double) DASH_EASE;
                    want = type.dash() + (type.gallop() - type.dash()) * t;
                } else {
                    want = type.gallop();
                }
                setPace(a, want);
            }
        } else {
            a.rested++;
            if (a.rested > REST_TICKS && a.stamina < type.stamina()) {
                a.stamina = Math.min(type.stamina(), a.stamina + type.stamina() / (double) Math.max(1, type.recover()));
                if (a.winded && a.stamina >= type.stamina() * WINDED_BACK) {
                    a.winded = false;
                }
            }
        }
        strip(rider, a);
    }

    private void startGallop(Player rider, Active a) {
        if (a.gallop >= 0 || !a.ridden) {
            return;
        }
        MountType type = a.type;
        if (a.winded || a.stamina < type.stamina() * START_MIN) {
            rider.playSound(rider.getLocation(), Sound.ENTITY_HORSE_BREATHE, SoundCategory.NEUTRAL, 0.7f, 0.8f);
            return;
        }
        a.stamina = Math.max(1.0, a.stamina - type.stamina() * START_COST);
        a.gallop = 0;
        a.still = 0;
        a.released = 0;
        setPace(a, type.dash());
        Location at = a.horse.getLocation();
        at.getWorld().playSound(at, Sound.ENTITY_HORSE_GALLOP, SoundCategory.NEUTRAL, 1.0f, 1.15f);
        at.getWorld().playSound(at, Sound.ENTITY_HORSE_ANGRY, SoundCategory.NEUTRAL, 0.35f, 1.2f);
        try {
            if (de.aetherion.core.api.Vfx.active()) {
                // one breath of dust at the hooves (the network's own look, no vanilla particles)
                de.aetherion.core.api.Vfx.mist(at.clone().add(0.0, 0.25, 0.0), de.aetherion.core.api.Vfx.PALE, 1.1,
                        new org.bukkit.util.Vector(0.0, 0.02, 0.0), 12);
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: no dust
        }
    }

    private void endGallop(Player rider, Active a, boolean spent) {
        a.gallop = -1;
        a.rested = 0;
        setPace(a, 1.0);
        if (spent) {
            rider.playSound(rider.getLocation(), Sound.ENTITY_HORSE_BREATHE, SoundCategory.NEUTRAL, 0.9f, 0.85f);
        }
    }

    private static void setPace(Active a, double pace) {
        if (Math.abs(pace - a.pace) < 0.004) {
            return;
        }
        a.pace = pace;
        setBase(a.horse, Attribute.GENERIC_MOVEMENT_SPEED, a.type.speed() * pace);
    }

    /** The breath strip under the crosshair: up while galloping or catching breath, gone when full. */
    private void strip(Player rider, Active a) {
        if (a.gallop < 0 && a.stamina >= a.type.stamina()) {
            return;
        }
        if ((a.age & 1) != 0) {
            return;
        }
        try {
            double fill = a.stamina / Math.max(1, a.type.stamina());
            boolean german = AetherServices.german(rider);
            HudFocus.Tint tint = a.winded ? HudFocus.Tint.BAD
                    : a.gallop < 0 ? HudFocus.Tint.IDLE
                    : fill < 0.25 ? HudFocus.Tint.WARN
                    : HudFocus.Tint.GOOD;
            String label = a.winded ? (german ? "§7Außer Atem" : "§7Out of breath")
                    : a.gallop >= 0 ? (german ? "§fGalopp" : "§fGallop") : (german ? "§7Atem" : "§7Breath");
            HudFocus.show(rider, HudFocus.Focus
                    .bar(FOCUS, BarChrome.Icon.PAW, label, Math.max(0.001, fill), tint)
                    .priority(-5), 8);
        } catch (LinkageError older) {
            // an older Core: no strip
        }
    }

    /** A left-click in the saddle spurs the mount on (the second way into a gallop). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onSpur(org.bukkit.event.player.PlayerAnimationEvent event) {
        if (event.getAnimationType() != org.bukkit.event.player.PlayerAnimationType.ARM_SWING) {
            return;
        }
        Player player = event.getPlayer();
        Active a = active.get(player.getUniqueId());
        if (a == null || !a.ridden || Bukkit.getCurrentTick() - a.mountedTick < 10 || !isRiding(player)) {
            return;
        }
        startGallop(player, a);
    }

    /**
     * Where a called mount appears: about three steps ahead of the rider on the same ground, with room for a horse
     * (two blocks of air over a solid floor, no water), else a little to either side. Null when there is no room.
     * Turned towards the rider, a little to the side, so its whole body shows.
     */
    private static Location spotAhead(Player player) {
        Location eye = player.getLocation();
        double yaw = Math.toRadians(eye.getYaw());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double[][] tries = {{2.8, 0.0}, {2.2, 0.0}, {3.4, 0.0}, {2.6, 1.3}, {2.6, -1.3}, {1.8, 1.6}, {1.8, -1.6}};
        for (double[] t : tries) {
            double x = eye.getX() + fx * t[0] - fz * t[1];
            double z = eye.getZ() + fz * t[0] + fx * t[1];
            Location spot = standable(player.getWorld(), x, eye.getY(), z);
            if (spot != null) {
                // facing back at the rider, thirty degrees off, so the head and the flank are in view
                spot.setYaw(eye.getYaw() + 150f);
                return spot;
            }
        }
        return null;
    }

    /** Feet on a solid floor within a step of {@code y}, two blocks of air above (a horse's height), dry. */
    private static Location standable(org.bukkit.World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int by = (int) Math.floor(y);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
            return null;
        }
        for (int dy : new int[] {0, 1, -1}) {
            int feet = by + dy;
            org.bukkit.block.Block floor = world.getBlockAt(bx, feet - 1, bz);
            org.bukkit.block.Block low = world.getBlockAt(bx, feet, bz);
            org.bukkit.block.Block high = world.getBlockAt(bx, feet + 1, bz);
            if (!floor.isSolid() || floor.isLiquid() || !low.isPassable() || low.isLiquid()
                    || !high.isPassable() || high.isLiquid()) {
                continue;
            }
            return new Location(world, bx + 0.5, feet, bz + 0.5);
        }
        return null;
    }

    /** The mount's arrival or leaving: a breath of pale mist and a ring on the ground (the network's own look). */
    private static void puff(Location at, boolean arrive) {
        if (at == null || at.getWorld() == null || !de.aetherion.core.api.Vfx.active()) {
            return;
        }
        try {
            Location mid = at.clone().add(0.0, 0.9, 0.0);
            de.aetherion.core.api.Vfx.mist(mid, de.aetherion.core.api.Vfx.PALE, arrive ? 1.7 : 1.4,
                    new org.bukkit.util.Vector(0.0, 0.035, 0.0), arrive ? 22 : 16);
            de.aetherion.core.api.Vfx.ring(at.clone().add(0.0, 0.05, 0.0), de.aetherion.core.api.Vfx.GOLD,
                    arrive ? 1.4 : 1.1, arrive ? 16 : 12);
            if (arrive) {
                de.aetherion.core.api.Vfx.burst(mid, de.aetherion.core.api.Vfx.SPARK, 1.1, 10);
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: the mount simply appears
        }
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

    /**
     * The mount leaves the way it came (2026-11-30): it shrinks into a breath of mist where it stands, then it is
     * gone. For stepping off, the saddle's "go home" and a mount that waited in vain; everything else (quit, death,
     * another world, a teleport) takes it away at once.
     */
    public void leave(UUID rider, String reason) {
        Active a = active.get(rider);
        if (a == null || !plugin.isEnabled() || !a.horse.isValid()) {
            remove(rider, reason);
            return;
        }
        active.remove(rider);
        a.dropped = true;
        clearStrip(rider);
        Player player = Bukkit.getPlayer(rider);
        if (player != null && a.horse.getPassengers().contains(player)) {
            a.horse.removePassenger(player);
        }
        setBase(a.horse, Attribute.GENERIC_MOVEMENT_SPEED, 0.0);
        puff(a.horse.getLocation(), false);
        try {
            a.body.fade(8);
        } catch (Throwable ignored) {
            // the body is only displays
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            try {
                a.body.remove();
            } catch (Throwable ignored) {
                // the body is only displays
            }
            if (a.anchor.isValid()) {
                a.anchor.remove();
            }
            if (a.horse.isValid()) {
                a.horse.remove();
            }
        }, 9L);
        if (player != null && reason != null) {
            ActionBarLane.show(player, Component.text(reason, NamedTextColor.GRAY));
        }
    }

    private static void clearStrip(UUID rider) {
        try {
            de.aetherion.core.api.HudFocus.clear(rider, FOCUS);
        } catch (LinkageError older) {
            // an older Core: there was no strip
        }
    }

    /** Sends the rider's mount away at once (null reason: quietly). */
    public void remove(UUID rider, String reason) {
        Active a = active.remove(rider);
        if (a == null) {
            return;
        }
        a.dropped = true;
        clearStrip(rider);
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
        List<UUID> wandered = null;
        for (Map.Entry<UUID, Active> e : active.entrySet()) {
            Active a = e.getValue();
            Player rider = Bukkit.getPlayer(e.getKey());
            if (!a.ridden && rider != null && a.horse.isValid() && a.anchor.isValid()) {
                if (rider.getVehicle() != null && rider.getVehicle().equals(a.horse)) {
                    // climbed on some other way (a mod of the client, a plugin): it is ridden now
                    a.ridden = true;
                    setBase(a.horse, Attribute.GENERIC_MOVEMENT_SPEED, a.type.speed());
                } else if (++a.waiting > WAIT_TICKS || rider.getWorld() != a.horse.getWorld()
                        || rider.getLocation().distanceSquared(a.horse.getLocation()) > WAIT_LEASH * WAIT_LEASH) {
                    // waited long enough, or the rider walked off: it trots home
                    if (wandered == null) {
                        wandered = new ArrayList<>();
                    }
                    wandered.add(e.getKey());
                    continue;
                }
            } else if (rider == null || !a.horse.isValid() || !a.anchor.isValid()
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
            if (a.ridden) {
                pace(rider, a);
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
        if (wandered != null) {
            for (UUID id : wandered) {
                Player rider = Bukkit.getPlayer(id);
                boolean de = rider != null && AetherServices.german(rider);
                leave(id, rider == null ? null : de ? "Dein Reittier ist zurück in den Stall getrabt."
                        : "Your mount trotted back to the stable.");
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
        if (type == MountType.STEPPE_HORSE && event.getItem().getType() == Material.SADDLE) {
            // an old saddle in the hand: it becomes the horseshoes (same mount, same owner)
            UUID was = ownerOf(event.getItem());
            if (was == null || was.equals(player.getUniqueId())) {
                player.getInventory().setItemInMainHand(saddle(type, player));
            }
        }
        boolean de = AetherServices.german(player);
        if (isRiding(player)) {
            Active mine = active.get(player.getUniqueId());
            if (mine != null && Bukkit.getCurrentTick() - mine.mountedTick < 10) {
                // The same right-click that put the rider in the saddle (on the horse, horseshoes in the hand) also
                // arrives here as a use of the horseshoes: that sent the mount away at once (Robb 2026-12-04).
                return;
            }
            leave(player.getUniqueId(), de ? "Dein Reittier läuft zurück in den Stall." : "Your mount trots back to the stable.");
            return;
        }
        Active waiting = active.get(player.getUniqueId());
        if (waiting != null && !waiting.ridden && waiting.horse.isValid() && waiting.horse.getWorld() == player.getWorld()
                && waiting.horse.getLocation().distanceSquared(player.getLocation()) <= 8.0 * 8.0) {
            // the saddle again while it waits close by: up you go
            if (climbOn(player, waiting)) {
                return;
            }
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
            if (a != null && a.ridden && event.getDismounted().equals(a.horse) && !a.dropped) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Active now = active.get(player.getUniqueId());
                    if (now == a) {
                        leave(player.getUniqueId(), null);
                    }
                });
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

    /**
     * Nobody else climbs on, leashes or feeds somebody's mount, and a mount's saddle never goes on an animal. The
     * rider's own right-click on their waiting mount puts them in the saddle.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTouch(PlayerInteractEntityEvent event) {
        if (isMountEntity(event.getRightClicked())) {
            event.setCancelled(true);
            if (event.getHand() != EquipmentSlot.HAND) {
                return;
            }
            Player player = event.getPlayer();
            Active a = active.get(player.getUniqueId());
            if (a != null && !a.ridden && a.horse.equals(event.getRightClicked())) {
                climbOn(player, a);
            }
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
