package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.ui.ForgeScene;
import de.aetherion.quests.ui.QuestHint;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The first mount, earned in the world (mmo-r plan, chapter 2, 2026-11-29): after the Mining Pickaxe 2 the player
 * mines sixteen iron, Temper forges horseshoes from it at his anvil (a short scene), and the stable at Clucksworth
 * (the Farmer) trades them for the first horse. The mount itself lives in AetherMobs ({@code /aemount grant}).
 * <p>
 * Progress are three marks in the player's quest file: {@link #IRON} (the Craftsman saw the Mining Pickaxe 2),
 * {@link #SHOES} (Temper forged), {@link #MOUNT} (the stable handed out the horse).
 */
public final class MountChain {

    public static final String IRON = "craftsman_iron_pick_gift";
    public static final String SHOES = "temper_horseshoes";
    public static final String MOUNT = "stable_first_mount";
    /** The horseshoe coins were paid (once; a lost pair that Temper forges again pays nothing). */
    static final String SHOES_PAID = "temper_horseshoes_paid";
    static final int SHOES_COINS = 100;
    static final int MOUNT_COINS = 115;
    private static final int IRON_NEEDED = 16;
    private static final NamespacedKey SHOE_KEY = new NamespacedKey("aetherionquests", "horseshoes");
    private static final Set<UUID> FORGING = ConcurrentHashMap.newKeySet();

    private MountChain() {
    }

    public static boolean flag(Player player, String key) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        return player != null && plugin != null && plugin.getPlayerQuestStorage() != null
                && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), key);
    }

    private static void mark(Player player, String key) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getPlayerQuestStorage() != null) {
            plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), key);
        }
    }

    /** Temper's forge is next on the path: the iron pick is shown, no horseshoes yet. */
    public static boolean temperNext(Player player) {
        return flag(player, IRON) && !flag(player, SHOES);
    }

    /** The stable is next on the path: horseshoes forged, no horse yet. */
    public static boolean stableNext(Player player) {
        return flag(player, SHOES) && !flag(player, MOUNT);
    }

    // ------------------------------------------------------------------ Temper

    /** Handles Temper while the horseshoes are next; false = his normal talk. */
    public static boolean temper(Player player, QuestNPC npc) {
        if (player == null || npc == null) {
            return false;
        }
        if (flag(player, SHOES) && !flag(player, MOUNT) && !hasShoes(player) && !FORGING.contains(player.getUniqueId())) {
            // forged, but the pair never arrived (left during the scene) or got lost: a new pair, no iron again
            give(player, horseshoes(player));
            if (!flag(player, SHOES_PAID)) {
                // left during the forging scene: the pair and its coins arrive now
                mark(player, SHOES_PAID);
                pay(player, SHOES_COINS);
            }
            say(player, npc, "booster_tutor.shoes_again", "Lost them? Here, a fresh pair. The stable at Clucksworth is waiting.");
            pointStable(player);
            return true;
        }
        if (!temperNext(player)) {
            return false;
        }
        if (FORGING.contains(player.getUniqueId())) {
            return true;
        }
        if (count(player, Material.IRON_INGOT) < IRON_NEEDED) {
            say(player, npc, "booster_tutor.shoes_need",
                    "Your first horse needs shoes. Bring me sixteen iron from your own pick and I forge them.");
            say(player, npc, "booster_tutor.shoes_where",
                    "Iron sits in the Mines. Your Mining Pickaxe 2 breaks it now. Smelt it, then come back.");
            return true;
        }
        take(player, Material.IRON_INGOT, IRON_NEEDED);
        mark(player, SHOES);
        FORGING.add(player.getUniqueId());
        say(player, npc, "booster_tutor.shoes_forge", "Hold still. Iron listens to the hammer, not to you.");
        AetherionQuests plugin = AetherionQuests.getInstance();
        Location anvil = findAnvil(NpcPresence.locate(npc.getId()));
        if (plugin == null || anvil == null) {
            FORGING.remove(player.getUniqueId());
            handOverShoes(player, npc);
            return true;
        }
        ForgeScene.play(plugin, player, anvil, horseshoes(player), () -> {
            FORGING.remove(player.getUniqueId());
            if (player.isOnline()) {
                handOverShoes(player, npc);
            }
        });
        return true;
    }

    private static void handOverShoes(Player player, QuestNPC npc) {
        give(player, horseshoes(player));
        if (!flag(player, SHOES_PAID)) {
            mark(player, SHOES_PAID);
            pay(player, SHOES_COINS);
        }
        say(player, npc, "booster_tutor.shoes_done",
                "There. Four shoes, your own iron. The stable at Clucksworth has a horse that has waited for these.");
        pointStable(player);
    }

    /**
     * Coins for the steps of the new first hours (2026-11-29): the errands that were cut paid 365 coins together
     * (forge_coal, first_hunt, farm_hand, gravel_ambition, sidewalk_survey), and coins open the talent slots. The
     * horseshoes, the first horse and Cinder's hook pay them now, so the slots do not open later than before.
     */
    public static void pay(Player player, int coins) {
        de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
        if (player == null || coins <= 0 || items == null || items.getCoins() == null) {
            return;
        }
        items.getCoins().add(player, coins);
        de.aetherion.core.api.ActionBarLane.show(player,
                net.kyori.adventure.text.Component.text("§6+" + coins + " §fCoins"), 60, 5);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.6f, 1.3f);
    }

    private static void pointStable(Player player) {
        QuestHint.clearPending(player);
        QuestHint.show(player, "farmer", LangPack.ui(player, "hint_label.stable", "Stable · Clucksworth"));
    }

    /** The real anvil next to the NPC (the smithy's), searched in a small box. */
    private static Location findAnvil(Location near) {
        if (near == null || near.getWorld() == null) {
            return null;
        }
        Location best = null;
        double bestSq = Double.MAX_VALUE;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    Block b = near.getWorld().getBlockAt(near.getBlockX() + dx, near.getBlockY() + dy, near.getBlockZ() + dz);
                    Material m = b.getType();
                    if (m != Material.ANVIL && m != Material.CHIPPED_ANVIL && m != Material.DAMAGED_ANVIL) {
                        continue;
                    }
                    double sq = b.getLocation().add(0.5, 0.5, 0.5).distanceSquared(near);
                    if (sq < bestSq) {
                        bestSq = sq;
                        best = b.getLocation();
                    }
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ the stable

    /** Handles the stable (the Farmer) while the horse is next; false = his normal talk. */
    public static boolean stable(Player player, QuestNPC npc) {
        if (player == null || npc == null || !stableNext(player)) {
            return false;
        }
        if (!takeShoes(player)) {
            say(player, npc, "farmer.shoes_missing",
                    "Temper forged you horseshoes? Bring them along, and the horse in the last stall is yours.");
            return true;
        }
        mark(player, MOUNT);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "aemount grant " + player.getName() + " steppe_horse");
        pay(player, MOUNT_COINS);
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_AMBIENT, SoundCategory.NEUTRAL, 0.9f, 1.0f);
        say(player, npc, "farmer.horse_yours", "Shoes fit. She's yours: a Steppe Horse, the quickest legs in Clucksworth.");
        say(player, npc, "farmer.horse_how", "Right-click the saddle and she comes. Step off and she trots home on her own.");
        boolean german = LangPack.german(player);
        try {
            de.aetherion.quests.api.Cards.big(player,
                    german ? "ERSTES REITTIER" : "FIRST MOUNT",
                    german ? "Steppenpferd" : "Steppe Horse",
                    List.of(german ? "§7Rechtsklick auf den Sattel: sie kommt." : "§7Right-click the saddle: she comes.",
                            german ? "§7Absteigen: sie läuft heim." : "§7Step off: she trots home.",
                            german ? "§7Ein Treffer im Kampf wirft dich ab." : "§7A hit in a fight throws you off.",
                            "§6+" + MOUNT_COINS + " §fCoins"),
                    List.of(new ItemStack(Material.SADDLE), new ItemStack(Material.IRON_NUGGET), new ItemStack(Material.IRON_SWORD)),
                    german ? "Als Nächstes: Sergeant Vex am Borderlands-Tor" : "Next: Sergeant Vex at the Borderlands gate",
                    "§6",
                    german ? "§6✦ §fErstes Reittier: Steppenpferd" : "§6✦ §fFirst mount: Steppe Horse");
        } catch (LinkageError | RuntimeException ignored) {
            // the lines above already said it
        }
        QuestHint.clearPending(player);
        QuestHint.show(player, "vex", LangPack.ui(player, "hint_label.vex", "Sergeant Vex · Borderlands"));
        return true;
    }

    // ------------------------------------------------------------------ items

    private static ItemStack horseshoes(Player player) {
        boolean de = LangPack.german(player);
        ItemStack item = new ItemStack(Material.IRON_NUGGET);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(de ? "§fEiserne Hufeisen" : "§fIron Horseshoes");
            meta.setLore(List.of(
                    de ? "§7Von Temper geschmiedet, aus deinem eigenen Eisen." : "§7Forged by Temper from your own iron.",
                    de ? "§7Bring sie zum Stall in Clucksworth." : "§7Bring them to the stable at Clucksworth."));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(SHOE_KEY, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static boolean isShoes(ItemStack item) {
        return item != null && item.getType() == Material.IRON_NUGGET && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(SHOE_KEY, PersistentDataType.BYTE);
    }

    private static boolean hasShoes(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isShoes(item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean takeShoes(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isShoes(contents[i])) {
                ItemStack item = contents[i];
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.getInventory().setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }

    private static int count(Player player, Material material) {
        int n = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            // plain iron only: custom items made of iron keep their meta and stay out of it
            if (item != null && item.getType() == material && !item.hasItemMeta()) {
                n += item.getAmount();
            }
        }
        return n;
    }

    private static void take(Player player, Material material, int amount) {
        int left = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType() != material || item.hasItemMeta()) {
                continue;
            }
            int use = Math.min(left, item.getAmount());
            left -= use;
            if (use >= item.getAmount()) {
                player.getInventory().setItem(i, null);
            } else {
                item.setAmount(item.getAmount() - use);
            }
        }
    }

    private static void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        for (ItemStack rest : left.values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
    }

    private static void say(Player player, QuestNPC npc, String key, String english) {
        LivingNpcProfile.say(player, npc, LangPack.say(player, key, english));
    }
}
