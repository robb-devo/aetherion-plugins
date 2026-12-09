package de.aetherion.aethermobs.pet;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.menu.PetMenu;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.model.Rarity;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BetaSphereManager implements Listener {

    public static final NamespacedKey BETA_SPHERE_KEY =
            new NamespacedKey(
                    "aethermobs",
                    "beta_sphere"
            );

    public static final NamespacedKey BETA_PROJECTILE_KEY =
            new NamespacedKey(
                    "aethermobs",
                    "beta_projectile"
            );

    public static final NamespacedKey PET_MENU_KEY =
            new NamespacedKey(
                    "aethermobs",
                    "pet_menu"
            );

    public static final NamespacedKey CATCH_SPHERE_KEY =
            new NamespacedKey(
                    "aethermobs",
                    "catch_sphere"
            );

    public static final NamespacedKey SPHERE_PROJECTILE_KEY =
            new NamespacedKey(
                    "aethermobs",
                    "sphere_projectile"
            );

    private final CatchSphereRegistry sphereRegistry;

    private final Map<UUID, Long> cooldowns =
            new ConcurrentHashMap<>();

    private final PetMenu petMenu;

    /**
     * Spheres in flight and where each one came from (Robb, 2026-12-02): a sphere that hits no pet goes back onto
     * the very stack it was thrown from; a sphere that hits a pet is spent, caught or not.
     */
    private record Thrown(UUID player, int slot, ItemStack one) {
    }

    private final Map<UUID, Thrown> inFlight = new ConcurrentHashMap<>();

    public BetaSphereManager(
            CatchSphereRegistry sphereRegistry
    ) {

        this.sphereRegistry =
                sphereRegistry;

        AetherMobs plugin =
                (AetherMobs) Bukkit.getPluginManager()
                        .getPlugin("AetherMobs");

        this.petMenu =
                new PetMenu(plugin);
    }

    public ItemStack createCatchSphere(String id) {
        CatchSphere sphere = sphereRegistry.get(id);

        if (sphere == null) {
            return new ItemStack(Material.SNOWBALL);
        }

        ItemStack item = new ItemStack(Material.SNOWBALL);
        ItemMeta meta = item.getItemMeta();

        if (meta == null) {
            return item;
        }

        Rarity rarity = switch (sphere.getId()) {
            case "rare" -> Rarity.RARE;
            case "epic" -> Rarity.EPIC;
            case "legendary" -> Rarity.LEGENDARY;
            case "beta" -> Rarity.MYTHIC;
            default -> Rarity.COMMON;
        };

        meta.setDisplayName(sphereName(sphere));
        meta.setLore(sphereLore(sphere));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        // The sphere's own model in the hand and in the bag (pack: snowball CMD 3601..3605, the same whole sphere
        // the throw shows). Stacks made before this carry no model and do not stack with new ones.
        meta.setCustomModelData(SphereModelFix.model(sphere.getId()));

        if (sphere.isInfinite()) {
            meta.setMaxStackSize(1);
        }

        meta.getPersistentDataContainer().set(
                CATCH_SPHERE_KEY,
                PersistentDataType.STRING,
                sphere.getId()
        );

        meta.getPersistentDataContainer().set(
                ItemKeys.item(),
                PersistentDataType.STRING,
                "catch_sphere_" + sphere.getId()
        );

        meta.getPersistentDataContainer().set(
                ItemKeys.rarity(),
                PersistentDataType.STRING,
                rarity.name()
        );

        if (sphere.isInfinite()) {
            meta.getPersistentDataContainer().set(
                    BETA_SPHERE_KEY,
                    PersistentDataType.BYTE,
                    (byte) 1
            );
        }

        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createBetaSphere() {
        return createCatchSphere("beta");
    }

    private String sphereName(CatchSphere sphere) {
        return switch (sphere.getId()) {
            case "common" -> "§fCommon Catch Sphere";
            case "rare" -> "§bRare Catch Sphere";
            case "epic" -> "§dEpic Catch Sphere";
            case "legendary" -> "§6Legendary Catch Sphere";
            default -> "§d§l✦ BETA SPHERE ✦";
        };
    }

    private List<String> sphereLore(CatchSphere sphere) {
        if (!sphere.hasRarityTable()) {
            return List.of(
                    "§7Admin Catch Sphere",
                    "",
                    "§d✦ §fCatch Chance: §d" + formatChance(sphere.getCatchChance()),
                    "§d✦ §fAny pet rarity",
                    "§d✦ §fNot consumed on throw",
                    "",
                    "§8AetherMobs Admin"
            );
        }

        // Lore is baked into stacks players already hold — changing it breaks stacking.
        return List.of(
                "§7Catch Sphere",
                "",
                "§7Common: §f" + formatChance(sphere.getCatchChance(Rarity.COMMON)),
                "§7Uncommon: §a" + formatChance(sphere.getCatchChance(Rarity.UNCOMMON)),
                "§7Rare: §b" + formatChance(sphere.getCatchChance(Rarity.RARE)),
                "§7Epic: §d" + formatChance(sphere.getCatchChance(Rarity.EPIC)),
                "§7Legendary: §6" + formatChance(sphere.getCatchChance(Rarity.LEGENDARY)),
                "§7Mythic: §5" + formatChance(sphere.getCatchChance(Rarity.MYTHIC)),
                "",
                "§8Consumed on throw"
        );
    }

    public ItemStack createPetMenuItem() {

        ItemStack item =
                new ItemStack(
                        Material.ENDER_CHEST
                );

        ItemMeta meta =
                item.getItemMeta();

        if (meta == null) {
            return item;
        }

        meta.setDisplayName(
                "§b§l✦ PET COLLECTION ✦"
        );

        meta.setLore(
                List.of(
                        "§7Open your Pet Collection.",
                        "",
                        "§b✦ §fManage your pets",
                        "§b✦ §fEquip & unequip pets",
                        "§b✦ §fView pet information",
                        "",
                        "§eClick to open"
                )
        );

        meta.addItemFlags(
                ItemFlag.HIDE_ATTRIBUTES
        );

        meta.getPersistentDataContainer().set(
                PET_MENU_KEY,
                PersistentDataType.BYTE,
                (byte) 1
        );

        item.setItemMeta(
                meta
        );

        return item;
    }

    public boolean isPetMenuItem(
            ItemStack item
    ) {

        if (item == null
                || item.getType()
                != Material.ENDER_CHEST
                || !item.hasItemMeta()) {

            return false;
        }

        return item.getItemMeta()
                .getPersistentDataContainer()
                .has(
                        PET_MENU_KEY,
                        PersistentDataType.BYTE
                );
    }

    public CatchSphere getBetaSphere() {
        return sphereRegistry.get("beta");
    }

    /**
     * Robb 2026-12-04: spheres from the Aetherlex did not stack onto the ones in the bag (older stacks carry older lore
     * or no model). Every finite sphere of this id in the player's inventory gets today's look first, so a new one
     * stacks onto it.
     */
    public void freshen(org.bukkit.entity.Player player, String id) {
        if (player == null || id == null) {
            return;
        }
        ItemStack fresh = createCatchSphere(id);
        if (fresh == null || fresh.getItemMeta() == null || fresh.getItemMeta().getPersistentDataContainer()
                .has(BETA_SPHERE_KEY, PersistentDataType.BYTE)) {
            return;
        }
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (ItemStack item : contents) {
            if (item == null || !id.equals(getSphereId(item)) || item.isSimilar(fresh)) {
                continue;
            }
            if (item.getItemMeta() != null && item.getItemMeta().getPersistentDataContainer()
                    .has(BETA_SPHERE_KEY, PersistentDataType.BYTE)) {
                continue;
            }
            item.setItemMeta(fresh.getItemMeta());
        }
        player.getInventory().setStorageContents(contents);
    }

    public String getSphereId(ItemStack item) {
        if (item == null || item.getType() != Material.SNOWBALL || !item.hasItemMeta()) {
            return null;
        }

        String id = item.getItemMeta()
                .getPersistentDataContainer()
                .get(CATCH_SPHERE_KEY, PersistentDataType.STRING);

        if (id != null && !id.isBlank()) {
            return id;
        }

        if (item.getItemMeta()
                .getPersistentDataContainer()
                .has(BETA_SPHERE_KEY, PersistentDataType.BYTE)) {
            return "beta";
        }

        String itemId = item.getItemMeta()
                .getPersistentDataContainer()
                .get(ItemKeys.item(), PersistentDataType.STRING);

        if (itemId != null && itemId.startsWith("catch_sphere_")) {
            return itemId.substring("catch_sphere_".length());
        }

        return null;
    }

    public CatchSphere getSphere(ItemStack item) {
        return sphereRegistry.get(getSphereId(item));
    }

    public CatchSphere getThrownSphere(Snowball snowball) {
        String id = snowball.getPersistentDataContainer()
                .get(SPHERE_PROJECTILE_KEY, PersistentDataType.STRING);

        if (id == null && isBetaProjectile(snowball)) {
            id = "beta";
        }

        return sphereRegistry.get(id);
    }

    public boolean isCatchSphere(ItemStack item) {
        return getSphere(item) != null;
    }

    public boolean isBetaSphere(ItemStack item) {
        if (item == null || item.getType() != Material.SNOWBALL || !item.hasItemMeta()) {
            return false;
        }

        if (item.getItemMeta()
                .getPersistentDataContainer()
                .has(BETA_SPHERE_KEY, PersistentDataType.BYTE)) {
            return true;
        }

        String id = item.getItemMeta()
                .getPersistentDataContainer()
                .get(CATCH_SPHERE_KEY, PersistentDataType.STRING);

        return "beta".equalsIgnoreCase(id);
    }

    public boolean isBetaProjectile(Snowball snowball) {
        return snowball.getPersistentDataContainer()
                .has(BETA_PROJECTILE_KEY, PersistentDataType.BYTE)
                || snowball.getPersistentDataContainer()
                .has(SPHERE_PROJECTILE_KEY, PersistentDataType.STRING);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();

        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        ItemStack item = event.getItem();
        Player player = event.getPlayer();

        if (isPetMenuItem(item)) {
            event.setCancelled(true);
            petMenu.open(player);
            return;
        }

        CatchSphere sphere = getSphere(item);

        if (sphere == null) {
            return;
        }

        event.setCancelled(true);

        if (event.getHand() == EquipmentSlot.OFF_HAND
                && getSphere(player.getInventory().getItemInMainHand()) != null) {
            return;
        }

        // The same click also locks the catch timing — never spend a second sphere on it.
        AetherMobs mobs = AetherMobs.getInstance();
        if (mobs != null
                && mobs.getPetCatchListener() != null
                && mobs.getPetCatchListener().isInRitual(player)) {
            return;
        }

        if (isOnCooldown(player, sphere)) {
            double seconds = getRemainingCooldown(player, sphere) / 1000.0;
            ActionBarLane.show(player, 
                    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                            .legacySection()
                            .deserialize(
                                    "§7Sphere ready in §d"
                                            + String.format("%.1f", seconds)
                                            + "s"
                            )
            );
            return;
        }

        Snowball projectile = player.launchProjectile(Snowball.class);
        projectile.getPersistentDataContainer().set(
                SPHERE_PROJECTILE_KEY,
                PersistentDataType.STRING,
                sphere.getId()
        );

        // Fly the sphere's own ball model (resource pack), never the held stack itself.
        projectile.setItem(de.aetherion.aethermobs.pet.body.CatchBall.thrownLook(sphere.getId()));

        if (sphere.isInfinite()) {
            projectile.getPersistentDataContainer().set(
                    BETA_PROJECTILE_KEY,
                    PersistentDataType.BYTE,
                    (byte) 1
            );
        } else {
            EquipmentSlot hand = event.getHand() == null ? EquipmentSlot.HAND : event.getHand();
            ItemStack held = player.getInventory().getItem(hand);
            if (isCatchSphere(held)) {
                ItemStack one = held.clone();
                one.setAmount(1);
                int slot = hand == EquipmentSlot.OFF_HAND ? 40 : player.getInventory().getHeldItemSlot();
                inFlight.put(projectile.getUniqueId(), new Thrown(player.getUniqueId(), slot, one));
            }
            consumeSphere(player, hand);
        }

        player.playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.8f, 1.15f);
        setCooldown(player);
    }

    /**
     * A sphere comes down. Close enough to a wild pet it still counts as a hit (it can pass the tracker's reach in a
     * single tick and land at the pet's feet or on its body): the catch starts and the sphere is spent. Otherwise it
     * hit no pet: a small glass tink, and it goes back onto the stack it was thrown from.
     */
    @EventHandler(ignoreCancelled = true)
    public void onSphereLand(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) {
            return;
        }
        if (!snowball.getPersistentDataContainer().has(SPHERE_PROJECTILE_KEY, PersistentDataType.STRING)) {
            return;
        }
        Location at = snowball.getLocation();
        if (at.getWorld() == null) {
            return;
        }
        AetherMobs mobs = AetherMobs.getInstance();
        if (mobs == null || !mobs.isEnabled()) {
            return;
        }
        CatchSphere sphere = getThrownSphere(snowball);
        if (sphere != null && snowball.getShooter() instanceof Player shooter && mobs.getPetCatchListener() != null
                && mobs.getPetCatchListener().tryCatch(snowball, shooter, sphere)) {
            return;
        }
        at.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.45f, 1.7f);
        de.aetherion.core.api.Vfx.puff(at, Particle.WHITE_ASH, 4, Math.max(0.1, 0.1), null);
        String id = snowball.getPersistentDataContainer().get(SPHERE_PROJECTILE_KEY, PersistentDataType.STRING);
        de.aetherion.aethermobs.pet.body.CatchBall.miss(mobs, at, snowball.getVelocity(), id, event.getHitBlockFace());
        returnToStack(snowball, 30L, null);
    }

    /** The sphere hit a pet: it is spent, caught or not. Nothing comes back. */
    public void spent(Snowball snowball) {
        if (snowball != null) {
            inFlight.remove(snowball.getUniqueId());
        }
    }

    /**
     * The sphere hit no pet (it landed, bounced off a companion, or left the world): it goes back onto the stack
     * it was thrown from after {@code delayTicks}. Once per throw; a sphere that was spent or already returned does
     * nothing here. {@code note} replaces the usual line on the action bar (null = "rolls back to you").
     */
    public void returnToStack(Snowball snowball, long delayTicks, String note) {
        Thrown thrown = snowball == null ? null : inFlight.remove(snowball.getUniqueId());
        AetherMobs mobs = AetherMobs.getInstance();
        if (thrown == null || mobs == null || !mobs.isEnabled()) {
            return;
        }
        Runnable back = () -> {
            Player player = Bukkit.getPlayer(thrown.player());
            if (player == null || !player.isOnline()) {
                return;
            }
            org.bukkit.inventory.PlayerInventory inventory = player.getInventory();
            ItemStack there = inventory.getItem(thrown.slot());
            if (there == null || there.getType().isAir()) {
                // it was the last one of that stack: it lies in the same slot again
                inventory.setItem(thrown.slot(), thrown.one().clone());
            } else if (sameSphere(there, thrown.one()) && there.getAmount() < there.getMaxStackSize()) {
                // the same kind of sphere still lies there: one more on that stack. Compared by the sphere's kind,
                // not by every line of the item: a stack whose text was redrawn meanwhile (language, lore refresh)
                // no longer counted as "the same" and the sphere landed in another slot.
                there.setAmount(there.getAmount() + 1);
            } else {
                // the slot holds something else now: onto a stack of the same kind, or a free slot
                ItemStack back1 = thrown.one().clone();
                for (ItemStack other : inventory.getStorageContents()) {
                    if (other != null && sameSphere(other, back1) && other.getAmount() < other.getMaxStackSize()) {
                        other.setAmount(other.getAmount() + 1);
                        back1 = null;
                        break;
                    }
                }
                if (back1 != null) {
                    inventory.addItem(back1).values()
                            .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
                }
            }
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.55f, 1.35f);
            ActionBarLane.show(player, note != null
                    ? net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(note)
                    : net.kyori.adventure.text.Component.text(
                    de.aetherion.core.exile.Say.t(player, "No pet hit: the sphere rolls back to you.",
                            "Kein Pet getroffen: Die Sphere rollt zu dir zurück."),
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
        };
        if (delayTicks <= 0L) {
            back.run();
        } else {
            Bukkit.getScheduler().runTaskLater(mobs, back, delayTicks);
        }
    }

    /** Two stacks of the same kind of Catch Sphere, whatever their text looks like right now. */
    private boolean sameSphere(ItemStack a, ItemStack b) {
        if (a == null || b == null || a.getType() != b.getType()) {
            return false;
        }
        CatchSphere first = getSphere(a);
        CatchSphere second = getSphere(b);
        return first != null && second != null && first.getId().equals(second.getId());
    }

    private void consumeSphere(Player player, EquipmentSlot hand) {
        if (hand == null) {
            hand = EquipmentSlot.HAND;
        }

        ItemStack item = player.getInventory().getItem(hand);

        if (!isCatchSphere(item)) {
            return;
        }

        int amount = item.getAmount() - 1;

        if (amount <= 0) {
            player.getInventory().setItem(hand, null);
        } else {
            item.setAmount(amount);
        }
    }

    private boolean isOnCooldown(Player player, CatchSphere sphere) {
        Long lastUse = cooldowns.get(player.getUniqueId());

        if (lastUse == null) {
            return false;
        }

        return System.currentTimeMillis() - lastUse < sphere.getCooldownMillis();
    }

    private long getRemainingCooldown(Player player, CatchSphere sphere) {
        Long lastUse = cooldowns.get(player.getUniqueId());

        if (lastUse == null) {
            return 0L;
        }

        long elapsed = System.currentTimeMillis() - lastUse;
        return Math.max(0L, sphere.getCooldownMillis() - elapsed);
    }

    private void setCooldown(
            Player player
    ) {

        cooldowns.put(
                player.getUniqueId(),
                System.currentTimeMillis()
        );
    }

    public void giveBetaSphere(Player player) {
        player.getInventory().addItem(createBetaSphere());
    }

    public void removePetMenuItems(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (isPetMenuItem(player.getInventory().getItem(slot))) {
                player.getInventory().setItem(slot, null);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(
                Bukkit.getPluginManager().getPlugin("AetherMobs"),
                () -> removePetMenuItems(event.getPlayer())
        );
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Bukkit.getScheduler().runTask(
                Bukkit.getPluginManager().getPlugin("AetherMobs"),
                () -> removePetMenuItems(event.getPlayer())
        );
    }

    private String formatChance(
            double chance
    ) {

        if (chance == Math.floor(chance)) {

            return String.format(
                    "%.0f%%",
                    chance
            );
        }

        return String.format(
                "%.2f%%",
                chance
        );
    }
}