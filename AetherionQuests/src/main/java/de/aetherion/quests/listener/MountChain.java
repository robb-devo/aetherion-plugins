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
 * Temper; he wants six iron and says what it takes; the player mines them at the front of the Shabby Mine, and Temper
 * shoes the horse at his anvil (a short scene) and hands it over himself. Since 2026-12-03 (Robb, after the playtest
 * with David: one clean progression) nothing stands in between: a player whose own gear breaks iron ore goes
 * straight to the ore, everybody else gets Temper's own pick on loan ({@link LoanPick}). The Shaft Foreman and the
 * Mining Pickaxe 2 come after Miss Ledger's stamp, as the start of Mining ({@link Strands}). The Craftsman's old part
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
    /** Temper lent his pick once (a second time he asks where it went). */
    private static final String LOANED = "fs_temper_loaned";
    private static final int IRON_NEEDED = 6;
    private static final List<String> IRON_PICKS = List.of("mining_pickaxe_2", "mining_pickaxe_3", "mining_pickaxe_4",
            "mining_pickaxe_5");
    private static final NamespacedKey SHOE_KEY = new NamespacedKey("aetherionquests", "horseshoes");
    /**
     * The horseshoes' own look: CustomModelData on minecraft:iron_nugget, drawn by
     * AetherionItems/tools/gen_quest_items.py. Without the pack they stay an iron nugget.
     */
    private static final int CMD_SHOES = 8611;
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
        int iron = count(player, Material.IRON_INGOT);
        if (iron >= IRON_NEEDED) {
            // 2026-12-02 (Robb): six iron is the price, however it was got (the Foreman's pay, the island, the mine).
            // Before, Temper first wanted a Mining Pickaxe 2 he never named as the price.
            if (FirstSteps.once(player, TEMPER_HELLO)) {
                say(player, npc, "booster_tutor.horse_iron_ready",
                        "A horse? Six iron and I shoe her. You've got them on you already.");
            }
            forge(player, npc, plugin);
            return true;
        }
        // 2026-12-03 (Robb): first see whether the player's own gear breaks iron ore; only if not, his pick on loan
        boolean own = LoanPick.ownGearBreaksIron(player);
        LoanPick.Lend lend = own ? LoanPick.Lend.FAILED : LoanPick.lend(player);
        boolean first = FirstSteps.once(player, TEMPER_HELLO);
        if (first) {
            say(player, npc, "booster_tutor.horse_hello_1", "A horse? Gladly. Bring me six iron and I shoe her.");
        }
        switch (lend) {
            case GIVEN -> {
                if (FirstSteps.once(player, LOANED)) {
                    say(player, npc, "booster_tutor.horse_hello_loan",
                            "Your pick is too weak for iron ore. Take mine. It comes back to me with the six iron.");
                } else {
                    say(player, npc, "booster_tutor.loan_again",
                            "Lost my pick? Here, once more. Six iron, then it comes back to me.");
                }
                loanNote(player);
            }
            case FULL -> say(player, npc, "booster_tutor.loan_full",
                    "Iron ore wants my pick, and your bag is full. Make room, then talk to me again.");
            case HAS -> LivingNpcProfile.say(player, npc, LangPack.say(player, "booster_tutor.horse_iron_loan",
                    "Iron {n} of six. My pick breaks the iron ore at the front of the Shabby Mine.")
                    .replace("{n}", Integer.toString(iron)));
            default -> {
                if (first) {
                    say(player, npc, "booster_tutor.horse_hello_own",
                            "Your pick breaks iron ore already. It sits at the front of the Shabby Mine.");
                } else {
                    LivingNpcProfile.say(player, npc, LangPack.say(player, "booster_tutor.horse_iron",
                            "Iron {n} of six. The iron ore in the mine is yours now.").replace("{n}", Integer.toString(iron)));
                }
            }
        }
        // the arrow goes to the ore, not to him (it pointed at Temper the whole time before)
        QuestHint.clearPending(player);
        return true;
    }

    /** The small popup under the compass: what the pick in the hand is. */
    private static void loanNote(Player player) {
        boolean german = LangPack.german(player);
        try {
            var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
            de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.PICK,
                    legacy.deserialize(german ? "Tempers Spitzhacke" : "Temper's Pickaxe"),
                    net.kyori.adventure.text.format.NamedTextColor.GOLD,
                    List.of(legacy.deserialize(german ? "§7Geliehen. Sie bricht Eisenerz." : "§7On loan. It breaks iron ore."),
                            legacy.deserialize(german ? "§7Sechs Eisen, dann zurück zu Temper." : "§7Six iron, then back to Temper.")),
                    200);
        } catch (LinkageError | RuntimeException ignored) {
            // his line already said it
        }
    }

    /** Six iron off the player, then the shoes at the anvil (a short scene) and the horse. */
    private static void forge(Player player, QuestNPC npc, AetherionQuests plugin) {
        UUID id = player.getUniqueId();
        take(player, Material.IRON_INGOT, IRON_NEEDED);
        LoanPick.takeBack(player);
        mark(player, SHOES);
        FORGING.add(id);
        say(player, npc, "booster_tutor.shoes_forge", "Hold still. Iron listens to the hammer, not to you.");
        Location anvil = findAnvil(NpcPresence.locate(npc.getId()));
        if (anvil == null) {
            FORGING.remove(id);
            handOverHorse(player, npc);
            return;
        }
        ForgeScene.play(plugin, player, anvil, horseshoes(player), () -> {
            // Temper's arm comes down with every blow (Robb after the playtest: he should visibly work the anvil)
            de.aetherion.quests.npc.LivingNpcLife life = de.aetherion.quests.npc.LivingNpcLife.get();
            if (life != null) {
                life.strike(npc.getId());
            }
        }, () -> {
            FORGING.remove(id);
            if (player.isOnline()) {
                handOverHorse(player, npc);
            }
        });
    }

    private static boolean hasIronPick(Player player) {
        for (String pick : IRON_PICKS) {
            if (de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, pick)) {
                return true;
            }
        }
        return false;
    }

    /** The Mining Pickaxe 2 was made on the Mining road, after the horse: the pay for it, once ({@link Strands}). */
    static void pickMade(Player player, QuestManager quests) {
        if (player != null && quests != null) {
            pickPay(player, quests, true);
        }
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

    /**
     * Temper hands over the first horse himself (it used to wait at the Clucksworth stable). Then the thread goes back
     * to Miss Ledger (2026-11-30, Robb: "nach pferd, honestly nich DIREKT grappling hook ... upgrades, sollen spürbar
     * sein ... nach pferd, zu miss ledger"); the hook stays where it is (Vex and Cinder), nobody is sent there now.
     */
    private static void handOverHorse(Player player, QuestNPC npc) {
        mark(player, MOUNT);
        LoanPick.takeBack(player);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "aemount grant " + player.getName() + " steppe_horse");
        player.playSound(player.getLocation(), Sound.ENTITY_HORSE_AMBIENT, SoundCategory.NEUTRAL, 0.9f, 1.0f);
        say(player, npc, "booster_tutor.horse_done",
                "There, shod and yours. Right-click the saddle and she comes, right-click her to climb on. Step off and she trots home.");
        if (Strands.stashFirst(player)) {
            say(player, npc, "booster_tutor.horse_quartermaster",
                    "Ride her up to the capital, to the Quartermaster behind the small market. He has something for you.");
        } else {
            say(player, npc, "booster_tutor.horse_ledger",
                    "Ride her up to Miss Ledger in the capital. She knows where the roads go.");
        }
        horseCard(player);
        QuestHint.clearPending(player);
        FirstSteps.point(player, FirstSteps.Step.LEDGER);
    }

    private static void horseCard(Player player) {
        boolean german = LangPack.german(player);
        boolean stash = Strands.stashFirst(player);
        try {
            de.aetherion.quests.api.Cards.big(player,
                    german ? "ERSTES REITTIER" : "FIRST MOUNT",
                    german ? "Steppenpferd" : "Steppe Horse",
                    List.of(german ? "§7Rechtsklick auf den Sattel: sie kommt." : "§7Right-click the saddle: she comes.",
                            german ? "§7Rechtsklick auf sie: aufsteigen." : "§7Right-click her: climb on.",
                            german ? "§7Absteigen: sie läuft heim." : "§7Step off: she trots home."),
                    List.of(new ItemStack(Material.SADDLE), new ItemStack(Material.IRON_NUGGET), new ItemStack(Material.STRING)),
                    stash ? (german ? "Als Nächstes: der Quartermaster in der Hauptstadt" : "Next: the Quartermaster in the capital")
                            : (german ? "Als Nächstes: Miss Ledger in der Hauptstadt" : "Next: Miss Ledger in the capital"),
                    "§6",
                    german ? "§6✦ §fErstes Reittier: Steppenpferd" : "§6✦ §fFirst mount: Steppe Horse");
        } catch (LinkageError | RuntimeException ignored) {
            // the lines already said it
        }
    }

    // ------------------------------------------------------------------ where the thread points

    /** One step of the way to the first horse: what the soft arrow points at and what its card says. */
    public record ThreadHint(String target, String label, String questLine, String place) {
    }

    /** Temper has spoken, or his horseshoes are forged: past Miss Ledger's welcome either way. */
    static boolean startedHorse(Player player) {
        return flag(player, TEMPER_HELLO) || flag(player, SHOES);
    }

    /** Soft-arrow target ids this chain sets (the hint refresh only replaces its own arrows, never a side trail). */
    public static boolean ownsHint(String target) {
        return target != null && (target.equals("booster_tutor") || target.equals("foreman") || target.equals("ledger")
                || target.equals(QuestHint.SPOT_PREFIX + MineWay.ORE) || target.equals(QuestHint.SPOT_PREFIX + "recipe_book"));
    }

    /**
     * Where the thread stands while the first horse is next, as a soft arrow (2026-11-30, Robb: "der hint an der
     * seite, zeigt iwie fast die ganze zeit zu ihm. auch, wenn man eigentlich recourcen minen soll. das muss
     * sauber sein"): Temper until he has spoken, the ore in the mine until six iron are in the bag, then Temper
     * again. Back to Temper too when the ore is out of reach: the own gear does not break it and his pick is gone.
     * Null when the horse is out.
     */
    public static ThreadHint horseHint(Player player, QuestManager quests) {
        if (player == null || quests == null || flag(player, MOUNT) || !QuestStoryGate.tutorialDone(player, quests)) {
            return null;
        }
        if (FirstSteps.step(player) == FirstSteps.Step.MEET) {
            // the thread starts at Miss Ledger (Robb 2026-12-05): she welcomes you and names Temper
            return new ThreadHint("ledger",
                    LangPack.ui(player, "hint_label.ledger_meet", "Talk to Miss Ledger · right ahead"),
                    LangPack.ui(player, "thread.horse_ledger", "Talk to Miss Ledger in the capital"),
                    LangPack.ui(player, "thread.place_ledger", "Miss Ledger · the capital"));
        }
        if (flag(player, SHOES)) {
            return new ThreadHint("booster_tutor", LangPack.ui(player, "hint_label.temper_horse", "Temper · a horse"),
                    LangPack.ui(player, "thread.horse_shod", "Your horseshoes are forged: Temper has your horse"),
                    LangPack.ui(player, "thread.place_temper", "Temper · the forge"));
        }
        if (!flag(player, TEMPER_HELLO)) {
            return new ThreadHint("booster_tutor", LangPack.ui(player, "hint_label.temper_horse", "Temper · a horse"),
                    LangPack.ui(player, "thread.horse_temper", "Talk to Temper at the forge down south"),
                    LangPack.ui(player, "thread.place_temper", "Temper · the forge"));
        }
        int iron = count(player, Material.IRON_INGOT);
        if (iron >= IRON_NEEDED) {
            // six iron in the bag, from wherever (the mine, the island): straight to Temper
            return new ThreadHint("booster_tutor", LangPack.ui(player, "hint_label.temper_iron", "Temper · six iron"),
                    LangPack.ui(player, "thread.horse_bring", "Bring the six iron to Temper"),
                    LangPack.ui(player, "thread.place_temper", "Temper · the forge"));
        }
        if (!LoanPick.has(player) && !LoanPick.ownGearBreaksIron(player)) {
            return new ThreadHint("booster_tutor", LangPack.ui(player, "hint_label.temper_loan", "Temper · his pickaxe"),
                    LangPack.ui(player, "thread.horse_loan", "Temper lends you his pickaxe for the iron ore"),
                    LangPack.ui(player, "thread.place_temper", "Temper · the forge"));
        }
        String n = Math.min(iron, IRON_NEEDED) + "/" + IRON_NEEDED;
        return new ThreadHint(QuestHint.SPOT_PREFIX + MineWay.ORE,
                LangPack.ui(player, "hint_label.iron_ore", "Iron ore {n} · Shabby Mine").replace("{n}", n),
                LangPack.ui(player, "thread.horse_iron", "Mine iron ore in the Shabby Mine: {n}").replace("{n}", n),
                LangPack.ui(player, "thread.place_mine", "Shabby Mine"));
    }

    /** The first horse has no Journal tile of its own any more (the Recipe Book step went with the Foreman's detour). */
    public static de.aetherion.core.api.QuestProgressAccess.JournalCall journalCall(Player player, QuestManager quests) {
        return null;
    }

    /** The thread as one line in the Journal (Today): its step, where that is, Temper's advice. */
    public static de.aetherion.core.api.QuestProgressAccess.JournalQuest journalLine(Player player, QuestManager quests,
                                                                                    boolean tracked) {
        ThreadHint hint = horseHint(player, quests);
        if (hint == null) {
            return null;
        }
        boolean german = LangPack.german(player);
        Location target = QuestHint.locate(player, hint.target());
        String detail = german
                ? "Temper beschlägt dir ein Pferd aus sechs Eisen. Das Eisenerz liegt vorne in der Shabby Mine. Reicht deine Spitzhacke nicht, leiht er dir seine."
                : "Temper shoes you a horse from six iron. The iron ore sits at the front of the Shabby Mine. If your pick is too weak, he lends you his.";
        return new de.aetherion.core.api.QuestProgressAccess.JournalQuest("first_horse",
                german ? "Ein Pferd von Temper" : "A horse from Temper", detail, false, tracked, hint.questLine(),
                target == null ? null : hint.place(), target);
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
        FirstSteps.point(player, FirstSteps.Step.LEDGER);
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
            meta.setCustomModelData(CMD_SHOES);
            meta.getPersistentDataContainer().set(SHOE_KEY, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static boolean isShoes(ItemStack item) {
        return item != null && item.getType() == Material.IRON_NUGGET && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(SHOE_KEY, PersistentDataType.BYTE);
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
        // the Stash counts like the bag (2026-12-15)
        return n + de.aetherion.core.api.Stash.count(player, material);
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
        if (left > 0) {
            de.aetherion.core.api.Stash.take(player, material, left);
        }
    }

    private static void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        de.aetherion.core.api.Stash.overflow(player, left.values());
    }

    private static void say(Player player, QuestNPC npc, String key, String english) {
        LivingNpcProfile.say(player, npc, LangPack.say(player, key, english));
    }
}
