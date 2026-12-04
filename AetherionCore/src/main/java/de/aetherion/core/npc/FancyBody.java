package de.aetherion.core.npc;

import de.aetherion.core.AetherionCore;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A person-shaped FancyNpcs body for a plugin-owned NPC: the one way the network puts an NPC into the world
 * (Robb 2026-12-02: no villagers anywhere, every NPC is a fancy NPC with its own skin).
 *
 * <p>Usage: build a {@link Spec} (unique FancyNpcs name, spot, painted cast skin from the owner's
 * {@code skins/cast/<castId>.png}, what it holds and wears), {@link #spawn} it, route clicks with {@link #onClick}
 * (a name prefix per owner), {@link #remove} it when the owner despawns. Bodies are packet NPCs: no entity in the
 * world, nothing to save in a chunk; by default FancyNpcs does not save them either, so the owner places them again
 * on every start (as before with its villagers).
 *
 * <p>When FancyNpcs is still loading its NPCs, {@link #spawn} queues the body and places it once FancyNpcs is ready.
 * When FancyNpcs is missing nothing is placed (a warning, no stand-in body: the network has no villagers).
 */
public final class FancyBody {

    private static final Map<String, Spec> LIVE = new ConcurrentHashMap<>();
    private static final Map<String, Spec> QUEUED = new LinkedHashMap<>();
    private static final Map<String, Route> ROUTES = new ConcurrentHashMap<>();
    private static final Map<String, Long> CLICK_COOL = new ConcurrentHashMap<>();
    /** Players whose current NPC click already went on in a paged talk (Quests), with the time it did. */
    private static final Map<UUID, Long> CONSUMED = new ConcurrentHashMap<>();
    private static boolean clickBridge;
    private static BukkitTask queueTask;

    /** Click on a body: {@code name} is the full FancyNpcs name, {@code left} a left-click (punch). */
    @FunctionalInterface
    public interface Click {
        void click(Player player, String name, boolean left);
    }

    private record Route(Plugin owner, String prefix, Click handler) {
    }

    private FancyBody() {
    }

    public static boolean available() {
        return FancyNpcFacade.isAvailable();
    }

    /** What a body looks like and where it stands. Names must be unique network-wide, e.g. {@code ae_mine_wick}. */
    public static final class Spec {
        private final Plugin owner;
        private final String name;
        private Location at;
        private String castId;
        private boolean slim;
        private final Map<String, ItemStack> equipment = new LinkedHashMap<>();
        private boolean turnToPlayer = true;
        private int turnDistance = 8;
        private int visibility = 48;
        private boolean glowing;
        private boolean saveToFile;
        private float interactionCooldown = 0.5f;

        public Spec(Plugin owner, String name, Location at) {
            this.owner = owner;
            this.name = name.toLowerCase(Locale.ROOT);
            this.at = at == null ? null : at.clone();
        }

        /** Painted skin {@code skins/cast/<castId>.png} in the owner's jar. */
        public Spec skin(String castId, boolean slim) {
            this.castId = castId;
            this.slim = slim;
            return this;
        }

        public Spec hand(ItemStack item) {
            return wear("MAINHAND", item);
        }

        public Spec offHand(ItemStack item) {
            return wear("OFFHAND", item);
        }

        /** Slot is a FancyNpcs equipment slot name: MAINHAND, OFFHAND, HEAD, CHEST, LEGS, FEET. */
        public Spec wear(String slot, ItemStack item) {
            if (slot != null && item != null) {
                equipment.put(slot.toUpperCase(Locale.ROOT), item.clone());
            }
            return this;
        }

        public Spec turnToPlayer(boolean turn, int distance) {
            this.turnToPlayer = turn;
            this.turnDistance = Math.max(1, distance);
            return this;
        }

        public Spec visibility(int blocks) {
            this.visibility = blocks;
            return this;
        }

        public Spec glowing(boolean glowing) {
            this.glowing = glowing;
            return this;
        }

        /** True keeps the body in FancyNpcs' npcs.yml across restarts (default false: the owner places it). */
        public Spec saveToFile(boolean save) {
            this.saveToFile = save;
            return this;
        }

        public Spec interactionCooldown(float seconds) {
            this.interactionCooldown = Math.max(0f, seconds);
            return this;
        }

        public String name() {
            return name;
        }

        public Location location() {
            return at == null ? null : at.clone();
        }
    }

    /**
     * Places (or replaces) the body. True when it stands or is queued until FancyNpcs has loaded.
     */
    public static boolean spawn(Spec spec) {
        if (spec == null || spec.at == null || spec.at.getWorld() == null) {
            return false;
        }
        if (!FancyNpcFacade.isAvailable()) {
            if (spec.owner != null) {
                spec.owner.getLogger().warning("FancyNpcs missing: NPC " + spec.name + " is not placed (no villager stand-ins).");
            }
            return false;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            if (manager == null || !FancyNpcFacade.isManagerLoaded(manager)) {
                queue(spec);
                return true;
            }
            Object existing = FancyNpcFacade.getNpc(manager, spec.name);
            if (existing != null) {
                FancyNpcFacade.removeFromPlayersQuiet(existing);
                FancyNpcFacade.unregister(manager, existing);
            }
            UUID creator = new UUID(0L, Math.abs((long) spec.name.hashCode()));
            Object data = FancyNpcFacade.createNpcData(spec.name, creator, spec.at);
            FancyNpcFacade.invoke(data, "setDisplayName", String.class, "<empty>");
            FancyNpcFacade.invokeQuiet(data, "setType", EntityType.class, EntityType.PLAYER);
            FancyNpcFacade.invokeQuiet(data, "setShowInTab", boolean.class, false);
            FancyNpcFacade.invokeQuiet(data, "setCollidable", boolean.class, false);
            FancyNpcFacade.invokeQuiet(data, "setGlowing", boolean.class, spec.glowing);
            FancyNpcFacade.invokeQuiet(data, "setTurnToPlayer", boolean.class, spec.turnToPlayer);
            FancyNpcFacade.invokeQuiet(data, "setTurnToPlayerDistance", int.class, spec.turnDistance);
            FancyNpcFacade.invokeQuiet(data, "setInteractionCooldown", float.class, spec.interactionCooldown);
            FancyNpcFacade.applyVisibility(data, spec.visibility);
            equip(data, spec);
            if (spec.castId != null) {
                CastSkins.apply(spec.owner, data, spec.castId, spec.slim, () -> refreshSkin(spec.name));
            }
            Object npc = FancyNpcFacade.adapt(data);
            FancyNpcFacade.setSaveToFile(npc, spec.saveToFile);
            FancyNpcFacade.create(npc);
            FancyNpcFacade.register(manager, npc);
            FancyNpcFacade.spawnForAll(npc);
            if (spec.saveToFile) {
                FancyNpcFacade.saveNpcs(manager, false);
            }
            LIVE.put(spec.name, spec);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            if (spec.owner != null) {
                spec.owner.getLogger().warning("NPC body " + spec.name + " could not be placed: " + ex.getMessage());
            }
            return false;
        }
    }

    /** True when FancyNpcs holds a body of that name right now. */
    public static boolean exists(String name) {
        if (name == null || !FancyNpcFacade.isAvailable()) {
            return false;
        }
        try {
            return FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name.toLowerCase(Locale.ROOT)) != null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Where the body stands now (null when absent). */
    public static Location location(String name) {
        if (name == null || !FancyNpcFacade.isAvailable()) {
            return null;
        }
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name.toLowerCase(Locale.ROOT));
            return npc == null ? null : FancyNpcFacade.locationOf(npc);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return null;
        }
    }

    /** Moves a standing body (keeps skin and gear). False when absent. */
    public static boolean move(String name, Location to) {
        if (name == null || to == null || to.getWorld() == null || !FancyNpcFacade.isAvailable()) {
            return false;
        }
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name.toLowerCase(Locale.ROOT));
            if (npc == null) {
                return false;
            }
            Location from = FancyNpcFacade.locationOf(npc);
            FancyNpcFacade.setLocation(FancyNpcFacade.data(npc), to);
            if (from != null && from.getWorld() != null && !from.getWorld().equals(to.getWorld())) {
                FancyNpcFacade.removeFromPlayersQuiet(npc);
                FancyNpcFacade.spawnForAll(npc);
            } else {
                FancyNpcFacade.moveForAll(npc, false);
            }
            Spec spec = LIVE.get(name.toLowerCase(Locale.ROOT));
            if (spec != null) {
                spec.at = to.clone();
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Swaps one piece of gear on a standing body (e.g. MAINHAND); null or AIR empties the slot. */
    public static boolean wear(String name, String slot, ItemStack item) {
        if (name == null || slot == null || !FancyNpcFacade.isAvailable()) {
            return false;
        }
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name.toLowerCase(Locale.ROOT));
            if (npc == null) {
                return false;
            }
            Object data = FancyNpcFacade.data(npc);
            Method add = data.getClass().getMethod("addEquipment", FancyNpcFacade.equipmentSlotClass(), ItemStack.class);
            add.invoke(data, FancyNpcFacade.equipmentSlot(slot.toUpperCase(Locale.ROOT)),
                    item == null ? new ItemStack(org.bukkit.Material.AIR) : item.clone());
            FancyNpcFacade.updateForAll(npc, false);
            Spec spec = LIVE.get(name.toLowerCase(Locale.ROOT));
            if (spec != null) {
                spec.wear(slot, item == null ? new ItemStack(org.bukkit.Material.AIR) : item);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Takes the body away (also a queued one). True when something was removed. */
    public static boolean remove(String name) {
        if (name == null) {
            return false;
        }
        String key = name.toLowerCase(Locale.ROOT);
        LIVE.remove(key);
        boolean queued;
        synchronized (QUEUED) {
            queued = QUEUED.remove(key) != null;
        }
        if (!FancyNpcFacade.isAvailable()) {
            return queued;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            Object npc = FancyNpcFacade.getNpc(manager, key);
            if (npc == null) {
                return queued;
            }
            boolean saved = false;
            try {
                saved = Boolean.TRUE.equals(npc.getClass().getMethod("isSaveToFile").invoke(npc));
            } catch (ReflectiveOperationException ignored) {
            }
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            FancyNpcFacade.unregister(manager, npc);
            if (saved) {
                FancyNpcFacade.saveNpcs(manager, false);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return queued;
        }
    }

    /** Removes every body whose name starts with {@code prefix} (leftovers of an older build or a reload). */
    public static int removeAll(String prefix) {
        if (prefix == null || !FancyNpcFacade.isAvailable()) {
            return 0;
        }
        String p = prefix.toLowerCase(Locale.ROOT);
        int removed = 0;
        try {
            for (Object npc : FancyNpcFacade.allNpcs(FancyNpcFacade.manager())) {
                String name = FancyNpcFacade.nameOf(npc);
                if (name != null && name.toLowerCase(Locale.ROOT).startsWith(p) && remove(name)) {
                    removed++;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        return removed;
    }

    /**
     * The click this player is making right now already turned a page of a paged talk (Quests calls this from its
     * LOW click bridge). The body's own route then skips it: one click is one step, never "next page" AND "start
     * the talk again" (2026-12-04, Robb: Old Wick's lesson looped, Kalle got stuck after one chip).
     */
    public static void consumeClick(UUID player) {
        if (player != null) {
            CONSUMED.put(player, System.currentTimeMillis());
        }
    }

    private static boolean consumed(UUID player) {
        Long at = CONSUMED.remove(player);
        return at != null && System.currentTimeMillis() - at < 250L;
    }

    /**
     * Routes clicks on bodies whose name starts with {@code prefix} to {@code handler} (main thread, the click itself is
     * cancelled so FancyNpcs runs no actions of its own). One route per prefix; the longest matching prefix wins.
     */
    public static void onClick(Plugin owner, String prefix, Click handler) {
        if (owner == null || prefix == null || handler == null) {
            return;
        }
        ROUTES.put(prefix.toLowerCase(Locale.ROOT), new Route(owner, prefix.toLowerCase(Locale.ROOT), handler));
        bridge();
    }

    private static synchronized void bridge() {
        AetherionCore core = AetherionCore.get();
        if (clickBridge || core == null || !core.isEnabled() || !FancyNpcFacade.isAvailable()) {
            return;
        }
        try {
            Class<? extends Event> eventClass = FancyNpcFacade.interactEventClass();
            EventExecutor executor = (listener, event) -> {
                if (!eventClass.isInstance(event)) {
                    return;
                }
                try {
                    FancyNpcFacade.Interact click = FancyNpcFacade.readInteract(event);
                    if (click.player() == null || click.name() == null) {
                        return;
                    }
                    String name = click.name().toLowerCase(Locale.ROOT);
                    Route route = route(name);
                    if (route == null || !route.owner().isEnabled()) {
                        return;
                    }
                    FancyNpcFacade.cancel(event);
                    boolean left = isLeft(event);
                    Player player = click.player();
                    if (consumed(player.getUniqueId())) {
                        return; // the paged talk took this click
                    }
                    String coolKey = player.getUniqueId() + "|" + name + "|" + left;
                    long now = System.currentTimeMillis();
                    Long until = CLICK_COOL.get(coolKey);
                    if (until != null && until > now) {
                        return;
                    }
                    CLICK_COOL.put(coolKey, now + 150L);
                    Runnable run = () -> {
                        try {
                            route.handler().click(player, name, left);
                        } catch (RuntimeException ex) {
                            route.owner().getLogger().warning("NPC click on " + name + " failed: " + ex.getMessage());
                        }
                    };
                    if (Bukkit.isPrimaryThread()) {
                        run.run();
                    } else {
                        Bukkit.getScheduler().runTask(route.owner(), run);
                    }
                } catch (ReflectiveOperationException ex) {
                    core.getLogger().fine("NPC click bridge: " + ex.getMessage());
                }
            };
            Bukkit.getPluginManager().registerEvent(eventClass, new Listener() {
            }, EventPriority.NORMAL, executor, core, false);
            clickBridge = true;
        } catch (ClassNotFoundException | LinkageError ex) {
            core.getLogger().warning("FancyNpcs interact event missing: NPC bodies cannot be clicked.");
        }
    }

    private static Route route(String name) {
        Route best = null;
        for (Route route : ROUTES.values()) {
            if (name.startsWith(route.prefix()) && (best == null || route.prefix().length() > best.prefix().length())) {
                best = route;
            }
        }
        return best;
    }

    private static boolean isLeft(Object event) {
        for (String method : List.of("getInteractionType", "getActionTrigger", "getClickType")) {
            try {
                Object type = event.getClass().getMethod(method).invoke(event);
                if (type != null) {
                    return String.valueOf(type).toUpperCase(Locale.ROOT).contains("LEFT");
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return false;
    }

    private static void equip(Object data, Spec spec) throws ReflectiveOperationException {
        if (spec.equipment.isEmpty()) {
            return;
        }
        Method add = data.getClass().getMethod("addEquipment", FancyNpcFacade.equipmentSlotClass(), ItemStack.class);
        for (Map.Entry<String, ItemStack> entry : spec.equipment.entrySet()) {
            add.invoke(data, FancyNpcFacade.equipmentSlot(entry.getKey()), entry.getValue().clone());
        }
    }

    /** The skin was signed after the body went up: put it on and show the body again. */
    private static void refreshSkin(String name) {
        Spec spec = LIVE.get(name);
        if (spec == null || spec.castId == null || !FancyNpcFacade.isAvailable()) {
            return;
        }
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), name);
            if (npc == null) {
                return;
            }
            CastSkins.apply(spec.owner, FancyNpcFacade.data(npc), spec.castId, spec.slim, null);
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            FancyNpcFacade.spawnForAll(npc);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    private static void queue(Spec spec) {
        synchronized (QUEUED) {
            QUEUED.put(spec.name, spec);
        }
        AetherionCore core = AetherionCore.get();
        if (queueTask != null || core == null || !core.isEnabled()) {
            return;
        }
        queueTask = Bukkit.getScheduler().runTaskTimer(core, () -> {
            try {
                if (!FancyNpcFacade.isAvailable() || !FancyNpcFacade.isManagerLoaded(FancyNpcFacade.manager())) {
                    return;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                return;
            }
            List<Spec> ready;
            synchronized (QUEUED) {
                ready = new ArrayList<>(QUEUED.values());
                QUEUED.clear();
            }
            for (Spec waiting : ready) {
                if (waiting.owner == null || waiting.owner.isEnabled()) {
                    spawn(waiting);
                }
            }
            if (queueTask != null) {
                queueTask.cancel();
                queueTask = null;
            }
        }, 20L, 20L);
    }
}
