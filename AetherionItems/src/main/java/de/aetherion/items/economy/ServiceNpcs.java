package de.aetherion.items.economy;

import de.aetherion.items.core.ItemKeys;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Items service desks (Trader, Gear Trader, Silas Markup, Crystal Liquidator, Bazaar Clerk, Auctioneer) are living
 * quest NPCs: AetherionQuests owns their FancyNpcs body, skin, badge, voice and saved spot, and opens the shop on click.
 * Items has no compile link to Quests, so everything here goes through reflection.
 *
 * <p>Older builds stood a villager at every desk. On boot (before the Core backstop clears villagers) and whenever a
 * chunk's entities load, each tagged villager is removed and its desk becomes a person on the spot it held
 * ({@code trader_home} when the old TraderAnchor wrote one, else where it stood). When Quests already has a saved spot
 * for that desk on this server the villager was an extra copy and only goes away.
 */
public final class ServiceNpcs implements Listener {

    public static final String TRADER = "trader";
    public static final String GEAR_TRADER = "gear_trader";
    public static final String FENCE = "fence";
    public static final String LIQUIDATOR = "liquidator";
    public static final String BAZAAR = "bazaar";
    public static final String AUCTION_HOUSE = "auction_house";

    private static final String SPAWN_SERVICE = "de.aetherion.quests.service.QuestNPCSpawnService";
    private static final String QUESTS_MAIN = "de.aetherion.quests.AetherionQuests";

    /** Before the Core backstop removes villagers (100 ticks after load, sweep at 200). */
    private static final long BOOT_DELAY = 40L;

    private final JavaPlugin plugin;
    private final NamespacedKey homeKey;

    public ServiceNpcs(JavaPlugin plugin) {
        this.plugin = plugin;
        // Same key the old TraderAnchor wrote on every trader villager.
        this.homeKey = new NamespacedKey(plugin, "trader_home");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskLater(plugin, this::convertLoaded, BOOT_DELAY);
    }

    /** Display name of a desk, for logs and DEV messages. */
    public static String label(String npcId) {
        if (npcId == null) {
            return "service NPC";
        }
        return switch (npcId) {
            case TRADER -> "Trader";
            case GEAR_TRADER -> "Gear Trader";
            case FENCE -> "Silas Markup";
            case LIQUIDATOR -> "Crystal Liquidator";
            case BAZAAR -> "Bazaar Clerk";
            case AUCTION_HOUSE -> "Auctioneer";
            default -> npcId;
        };
    }

    /**
     * Quest NPC id of an old villager desk body (tagged by an Items build before the desks became people),
     * or null when the entity is none.
     */
    public static String legacyId(Entity entity) {
        if (entity == null || entity instanceof Player) {
            return null;
        }
        var data = entity.getPersistentDataContainer();
        String tag = data.get(ItemKeys.traderNpc(), PersistentDataType.STRING);
        if (tag != null) {
            return switch (tag) {
                case "trader" -> TRADER;
                case GearTraderService.NPC_ID -> GEAR_TRADER;
                case FenceService.NPC_ID -> FENCE;
                case LiquidatorService.NPC_ID -> LIQUIDATOR;
                default -> null;
            };
        }
        if (data.has(ItemKeys.bazaarNpc(), PersistentDataType.STRING)) {
            return BAZAAR;
        }
        if (data.has(ItemKeys.auctionNpc(), PersistentDataType.STRING)) {
            return AUCTION_HOUSE;
        }
        return null;
    }

    /**
     * DEV anchor: place (or move) the desk's person at {@code location} and save the spot.
     *
     * @return false when Quests or FancyNpcs is missing (nothing is placed)
     */
    public static boolean place(JavaPlugin plugin, String npcId, Location location) {
        if (npcId == null || location == null || location.getWorld() == null) {
            return false;
        }
        // Old villager bodies of this desk near the spot go first.
        for (Entity entity : location.getWorld().getNearbyEntities(location, 2.5, 2.5, 2.5)) {
            if (npcId.equals(legacyId(entity))) {
                entity.remove();
            }
        }
        try {
            Object service = Class.forName(SPAWN_SERVICE).getDeclaredConstructor().newInstance();
            Object result = service.getClass()
                    .getMethod("spawnNPC", String.class, Location.class)
                    .invoke(service, npcId, location);
            return result != null;
        } catch (ReflectiveOperationException | NoClassDefFoundError ex) {
            plugin.getLogger().warning(label(npcId) + " could not be placed (AetherionQuests missing?): " + ex.getMessage());
            return false;
        }
    }

    /** DEV anchor sneak-click: remove the desk's person and forget its saved spot. */
    public static boolean forget(String npcId) {
        try {
            Object service = Class.forName(SPAWN_SERVICE).getDeclaredConstructor().newInstance();
            Object ok = service.getClass().getMethod("forget", String.class).invoke(service, npcId);
            return ok instanceof Boolean b && b;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }

    /** Quests already keeps a spot for this desk on this server. */
    private static boolean hasSavedSpot(String npcId) {
        try {
            Object quests = Class.forName(QUESTS_MAIN).getMethod("getInstance").invoke(null);
            if (quests == null) {
                return false;
            }
            Object storage = quests.getClass().getMethod("getNpcDataStorage").invoke(quests);
            if (storage == null) {
                return false;
            }
            Object saved = storage.getClass().getMethod("hasSavedNPC", String.class).invoke(storage, npcId);
            return saved instanceof Boolean b && b;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        List<Entity> found = new ArrayList<>();
        for (Entity entity : event.getEntities()) {
            if (legacyId(entity) != null) {
                found.add(entity);
            }
        }
        if (found.isEmpty()) {
            return;
        }
        // Next tick: the load event is no place to remove entities or spawn NPCs.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (Entity entity : found) {
                convert(entity);
            }
        });
    }

    /** Every old desk villager in the loaded worlds. */
    public void convertLoaded() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                if (legacyId(entity) != null) {
                    convert(entity);
                }
            }
        }
    }

    private void convert(Entity entity) {
        if (entity == null || !entity.isValid()) {
            return;
        }
        String npcId = legacyId(entity);
        if (npcId == null) {
            return;
        }
        Location spot = home(entity);
        if (spot == null) {
            spot = entity.getLocation().clone();
        }
        entity.remove();
        String where = where(spot);
        if (hasSavedSpot(npcId)) {
            plugin.getLogger().info("Removed an extra " + label(npcId) + " villager at " + where
                    + " (the person already has a spot on this server).");
            return;
        }
        if (place(plugin, npcId, spot)) {
            plugin.getLogger().info(label(npcId) + " is now a person at " + where);
        } else {
            plugin.getLogger().warning(label(npcId) + " villager removed at " + where
                    + " but no person was placed (FancyNpcs / AetherionQuests missing?). Place the anchor there again.");
        }
    }

    private Location home(Entity entity) {
        String raw = entity.getPersistentDataContainer().get(homeKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        String[] p = raw.split(";");
        if (p.length < 5) {
            return null;
        }
        World world = Bukkit.getWorld(p[0]);
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                    Float.parseFloat(p[4]), 0f);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String where(Location at) {
        return String.format(Locale.ROOT, "%s %.1f %.1f %.1f",
                at.getWorld() == null ? "?" : at.getWorld().getName(), at.getX(), at.getY(), at.getZ());
    }
}
