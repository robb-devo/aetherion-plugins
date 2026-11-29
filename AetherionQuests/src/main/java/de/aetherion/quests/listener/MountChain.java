package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.util.QuestStoryGate;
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
 * The first mount, earned in the world (2026-11-29, round "first fifteen minutes"): Miss Ledger sends a graduate to
 * Temper; the Shaft Foreman pays the first shift in iron bars for the Mining Pickaxe 2; with it the player mines six
 * iron, and Temper shoes the horse at his anvil (a short scene) and hands it over himself. The Craftsman's old part
 * (the Mining Pickaxe check, {@code a_simple_craft}, his coins) is Temper's now: one smith in the forge. The mount
 * itself lives in AetherMobs ({@code /aemount grant}).
 * <p>
 * Marks in the player's quest file: {@link #IRON} (the Mining Pickaxe 2 was seen), {@link #SHOES} (Temper took the
 * iron), {@link #MOUNT} (the horse is yours). A player shod before this round (horseshoes from the old stable trip)
 * gets the horse from Temper too; the Clucksworth stable still takes such a pair.
 */
public final class MountChain {

    public static final String IRON = "craftsman_iron_pick_gift";
    public static final String SHOES = "temper_horseshoes";
    public static final String MOUNT = "stable_first_mount";
    private static final String PICK_GIFT = "craftsman_mining_pick_gift";
    private static final String TEMPER_HELLO = "fs_temper_hello";
    private static final int IRON_NEEDED = 6;
    private static final List<String> IRON_PICKS = List.of("mining_pickaxe_2", "mining_pickaxe_3", "mining_pickaxe_4",
            "mining_pickaxe_5");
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

    /** Temper is next on the path: a graduate without the first horse. */
    public static boolean temperNext(Player player) {
        return !flag(player, MOUNT);
    }

    /** Horseshoes from the old stable trip, no horse yet (Temper or the Clucksworth stable finish it). */
    public static boolean stableNext(Player player) {
        return flag(player, SHOES) && !flag(player, MOUNT);
    }

    // ------------------------------------------------------------------ Temper

    /** Handles Temper until the first horse is out; false = his normal talk. */
    public static boolean temper(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        QuestManager quests = plugin == null ? null : plugin.getQuestManager();
        if (player == null || npc == null || quests == null || !QuestStoryGate.tutorialDone(player, quests)
                || flag(player, MOUNT)) {
            return false;
        }
        UUID id = player.getUniqueId();
        if (FORGING.contains(id)) {
            return true;
        }
        if (flag(player, SHOES)) {
            // shod before (the old stable trip) or gone during the scene: the horse now, no iron again
            takeShoes(player);
            handOverHorse(player, npc);
            return true;
        }
        boolean ironPick = hasIronPick(player);
        pickPay(player, quests, ironPick);
        if (!ironPick) {
            if (FirstSteps.once(player, TEMPER_HELLO)) {
                say(player, npc, "booster_tutor.horse_hello_1",
                        "A horse? Gladly. Shoes take six iron, and your pick can't break iron yet.");
                say(player, npc, "booster_tutor.horse_hello_2",
                        "The Shaft Foreman in the mine down the road pays your first shift in iron. That makes you the better pick.");
            } else if (QuestStoryGate.questCompleted(player, quests, "first_shift")) {
                say(player, npc, "booster_tutor.horse_bars",
                        "Your bars make a Mining Pickaxe 2 in the Recipe Book. Then six iron, and she's shod.");
            } else {
                say(player, npc, "booster_tutor.horse_pick",
                        "Mining Pickaxe 2 first. The Foreman in the mine pays you the iron for it.");
            }
            if (!QuestStoryGate.questCompleted(player, quests, "first_shift")) {
                QuestHint.clearPending(player);
                QuestHint.show(player, "foreman", LangPack.ui(player, "hint_label.foreman", "Shaft Foreman"));
            }
            return true;
        }
        int iron = count(player, Material.IRON_INGOT);
        if (iron < IRON_NEEDED) {
            LivingNpcProfile.say(player, npc, LangPack.say(player, "booster_tutor.horse_iron",
                    "Iron {n} of six. The iron ore in the mine is yours now.").replace("{n}", Integer.toString(iron)));
            return true;
        }
        take(player, Material.IRON_INGOT, IRON_NEEDED);
        mark(player, SHOES);
        FORGING.add(id);
        say(player, npc, "booster_tutor.shoes_forge", "Hold still. Iron listens to the hammer, not to you.");
        Location anvil = findAnvil(NpcPresence.locate(npc.getId()));
        if (anvil == null) {
            FORGING.remove(id);
            handOverHorse(player, npc);
            return true;
        }
        ForgeScene.play(plugin, player, anvil, horseshoes(player), () -> {
            FORGING.remove(id);
            if (player.isOnline()) {
                handOverHorse(player, npc);
            }
        });
        return true;
    }

    private static boolean hasIronPick(Player player) {
        for (String pick : IRON_PICKS) {
            if (de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, pick)) {
                return true;
            }
        }
        return false;
    }

    /** The Craftsman's old pay, now at Temper: the first pick closes {@code a_simple_craft}, the iron pick pays more. */
    private static void pickPay(Player player, QuestManager quests, boolean ironPick) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getPlayerQuestStorage() == null) {
            return;
        }
        UUID id = player.getUniqueId();
        boolean gifted = plugin.getPlayerQuestStorage().hasStarterKit(id, PICK_GIFT);
        boolean firstPick = de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, "mining_pickaxe");
        int coins;
        if (ironPick && !flag(player, IRON)) {
            mark(player, IRON);
            mark(player, PICK_GIFT);
            coins = gifted ? 250 : 1250;
        } else if (firstPick && !gifted) {
            mark(player, PICK_GIFT);
            coins = 1000;
        } else {
            return;
        }
        quests.runRewardBlock(player, () -> {
            Quest craft = quests.getQuest("a_simple_craft");
            if (craft != null) {
                QuestState state = quests.getQuestState(player, craft);
                if (state == QuestState.ACTIVE || state == QuestState.READY || state == QuestState.AVAILABLE) {
                    quests.completeQuest(player, craft, false);
                }
            }
            quests.giftCoins(player, coins);
        });
    }

    /** Temper hands over the first horse himself (it used to wait at the Clucksworth stable). */
    private static void handOverHorse(Player player, QuestNPC npc) {
        mark(player, MOUNT);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "aemount grant " + player.getName() + " steppe_horse");
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_AMBIENT, SoundCategory.NEUTRAL, 0.9f, 1.0f);
        say(player, npc, "booster_tutor.horse_done",
                "There, shod and yours. Right-click the saddle and she comes, step off and she trots home.");
        say(player, npc, "booster_tutor.horse_next",
                "Ride east to Cinder in the Borderlands. She ties hooks for people who want to go up.");
        horseCard(player);
        QuestHint.clearPending(player);
        QuestHint.show(player, "ash_scout", LangPack.ui(player, "hint_label.cinder", "Cinder · Borderlands"));
    }

    private static void horseCard(Player player) {
        boolean german = LangPack.german(player);
        try {
            de.aetherion.quests.api.Cards.big(player,
                    german ? "ERSTES REITTIER" : "FIRST MOUNT",
                    german ? "Steppenpferd" : "Steppe Horse",
                    List.of(german ? "§7Rechtsklick auf den Sattel: sie kommt." : "§7Right-click the saddle: she comes.",
                            german ? "§7Absteigen: sie läuft heim." : "§7Step off: she trots home.",
                            german ? "§7Ein Treffer im Kampf wirft dich ab." : "§7A hit in a fight throws you off."),
                    List.of(new ItemStack(Material.SADDLE), new ItemStack(Material.IRON_NUGGET), new ItemStack(Material.STRING)),
                    german ? "Als Nächstes: Cinder in den Borderlands" : "Next: Cinder in the Borderlands",
                    "§6",
                    german ? "§6✦ §fErstes Reittier: Steppenpferd" : "§6✦ §fFirst mount: Steppe Horse");
        } catch (LinkageError | RuntimeException ignored) {
            // the lines already said it
        }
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
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_AMBIENT, SoundCategory.NEUTRAL, 0.9f, 1.0f);
        say(player, npc, "farmer.horse_yours", "Shoes fit. She's yours: a Steppe Horse, the quickest legs in Clucksworth.");
        say(player, npc, "farmer.horse_how", "Right-click the saddle and she comes. Step off and she trots home on her own.");
        horseCard(player);
        QuestHint.clearPending(player);
        QuestHint.show(player, "ash_scout", LangPack.ui(player, "hint_label.cinder", "Cinder · Borderlands"));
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
