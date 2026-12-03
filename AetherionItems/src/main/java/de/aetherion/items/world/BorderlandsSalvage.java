package de.aetherion.items.world;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.item.CustomItem;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What the Grappling Hook is made of comes only from the Borderlands (Robb, 2026-11-29): spiders killed there drop
 * Borderland Silk, pillagers and vindicators a Raider's Barb. Straight into the killer's bag like the rite vials, a
 * short line on the action bar. Anywhere else these mobs drop only their vanilla loot.
 */
public final class BorderlandsSalvage implements Listener {

    // About one silk per spider and a barb every second or third raider. With the Borderlands mix (spiders and
    // raiders are each about a ninth of the mobs) Cinder's three silk, the sure first barb (V15) and the 16 bones
    // for the iron blade take some 36 to 40 kills, Vex's ten included (strand design r5, A3).
    static final double SILK_CHANCE = 0.75;
    static final double SILK_SECOND = 0.35;
    static final double BARB_PILLAGER = 0.3;
    static final double BARB_VINDICATOR = 0.55;

    /** Cinder's mark once she has taken the materials (Quests HookChain.PAID). */
    private static final String HOOK_PAID = "cinder_hook_paid";

    private final AetherionItems plugin;
    private final MobZoneService mobZones;
    /** V15: set on the player when the sure first barb dropped, so it comes once per player. */
    private final NamespacedKey barbSure;

    public BorderlandsSalvage(AetherionItems plugin, MobZoneService mobZones) {
        this.plugin = plugin;
        this.mobZones = mobZones;
        this.barbSure = new NamespacedKey(plugin, "barb_sure");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        EntityType type = dead.getType();
        boolean spider = type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER;
        boolean raider = type == EntityType.PILLAGER || type == EntityType.VINDICATOR;
        if (!spider && !raider) {
            return;
        }
        Player killer = dead.getKiller();
        if (killer == null || mobZones == null || plugin.getItemManager() == null) {
            return;
        }
        Location at = dead.getLocation();
        if (!mobZones.containsBorderlands(at)) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        CustomItem items = new CustomItem(plugin.getItemManager());
        ItemStack loot;
        if (spider) {
            if (random.nextDouble() >= SILK_CHANCE) {
                return;
            }
            loot = items.createBorderlandSilk();
            loot.setAmount(random.nextDouble() < SILK_SECOND ? 2 : 1);
        } else {
            double chance = type == EntityType.VINDICATOR ? BARB_VINDICATOR : BARB_PILLAGER;
            boolean sure = sureBarb(killer);
            if (!sure && random.nextDouble() >= chance) {
                return;
            }
            if (sure) {
                killer.getPersistentDataContainer().set(barbSure, PersistentDataType.BYTE, (byte) 1);
            }
            loot = items.createRaiderBarb();
        }
        int amount = loot.getAmount();
        Map<Integer, ItemStack> overflow = killer.getInventory().addItem(loot.clone());
        for (ItemStack rest : overflow.values()) {
            at.getWorld().dropItemNaturally(at, rest);
        }
        boolean german = AetherServices.german(killer);
        String name = spider
                ? (german ? "§fGrenzland-Seide" : "§fBorderland Silk")
                : (german ? "§6Plünderer-Widerhaken" : "§6Raider's Barb");
        ActionBarLane.show(killer, Component.text("§a+" + amount + " " + name));
        killer.playSound(killer.getLocation(), Sound.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.6f, spider ? 1.5f : 0.9f);
    }

    /**
     * V15 (strand design r5, A4): the first raider a player kills on the way to Cinder's hook always drops a barb, once
     * per player. Not while a barb or a hook is in the bag, and not after Cinder took the materials; otherwise every
     * Recipe Book hook would bring the sure barb back.
     */
    private boolean sureBarb(Player killer) {
        if (killer.getPersistentDataContainer().has(barbSure, PersistentDataType.BYTE)) {
            return false;
        }
        de.aetherion.core.api.QuestProgressAccess quests = AetherServices.quests();
        try {
            if (quests != null && quests.hasMark(killer, HOOK_PAID)) {
                return false;
            }
        } catch (RuntimeException ex) {
            return false;
        }
        for (ItemStack stack : killer.getInventory().getContents()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            String id = plugin.getItemManager().getItemId(stack);
            if ("raider_barb".equals(id) || "grappling_hook".equals(id)) {
                return false;
            }
        }
        return true;
    }
}
