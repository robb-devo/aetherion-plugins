package de.aetherion.quests.listener;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.item.CustomItem;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.ui.TieScene;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The first Grappling Hook, earned in the Borderlands (mmo-r plan, chapter 3, 2026-11-29; Robb: the hook needs
 * materials you find in the Borderlands, woven into a quest). Temper sends you to Cinder with the first horse (since the
 * first-fifteen-minutes round; Vex's steel lesson comes after), the Ash Range scout, who climbs with a hook of her own.
 * She ties you one from three Borderland Silk (Borderlands spiders; six until the strand round, 2026-12-03), one Raider's Barb (Borderlands pillagers and
 * vindicators; both drop through Items {@code BorderlandsSalvage}) and six plain iron, in a short scene in front of her.
 * More hooks come from the Recipe Book (its own amounts).
 * <p>
 * Marks in the player's quest file: {@link #ASKED} (she named the materials), {@link #PAID} (she took them),
 * {@link #DONE} (the hook was handed over). A player who leaves during the scene gets the hook on the next talk,
 * without paying again; a lost hook is not replaced (the recipe makes another).
 */
public final class HookChain {

    public static final String ASKED = "cinder_hook_asked";
    public static final String PAID = "cinder_hook_paid";
    public static final String DONE = "cinder_hook";
    /** Three since the strand round (Robb 2026-12-02 23:06, "passende Mengen"). */
    static final int SILK = 3;
    static final int BARB = 1;
    /** Six since the first-fifteen-minutes round (Temper takes six, Cinder six: one trip into the mine). */
    static final int IRON = 6;
    private static final Set<UUID> TYING = ConcurrentHashMap.newKeySet();

    private HookChain() {
    }

    /** Cinder's arrow holds until she has handed over the hook. */
    public static boolean cinderNext(Player player) {
        return !MountChain.flag(player, DONE);
    }

    private static void mark(Player player, String key) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getPlayerQuestStorage() != null) {
            plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), key);
        }
    }

    /** Handles Cinder until the hook is handed over; false = her normal talk. */
    public static boolean cinder(Player player, QuestNPC npc) {
        if (player == null || npc == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        if (TYING.contains(id)) {
            return true;
        }
        if (MountChain.flag(player, DONE)) {
            return false;
        }
        ItemManager items = itemManager();
        if (items == null) {
            return false;
        }
        if (MountChain.flag(player, PAID)) {
            // paid, but left before the knot was done: the hook without paying again
            handOver(player, npc, items);
            return true;
        }
        int silk = countId(player, items, "borderland_silk");
        int barb = countId(player, items, "raider_barb");
        int iron = countPlain(player, Material.IRON_INGOT);
        boolean enough = silk >= SILK && barb >= BARB && iron >= IRON;
        if (!MountChain.flag(player, ASKED)) {
            mark(player, ASKED);
            say(player, npc, "ash_scout.hook_offer",
                    "The spiders and raiders out here carry §fsilk§f and §6barbs§f. Three silk, one barb and six iron, and I tie you a grappling hook.");
            if (!enough) {
                say(player, npc, "ash_scout.hook_where", "Only out here they give it up. Anywhere else it's just string.");
                status(player, silk, barb, iron);
                pointHere(player);
                return true;
            }
            // one visit is enough: whoever already carries it all gets the knot right away (strand B2)
        }
        if (!enough) {
            say(player, npc, "ash_scout.hook_missing", "Not yet. Bring the rest and I tie it while you watch.");
            status(player, silk, barb, iron);
            pointHere(player);
            return true;
        }
        takeId(player, items, "borderland_silk", SILK);
        takeId(player, items, "raider_barb", BARB);
        takePlain(player, Material.IRON_INGOT, IRON);
        mark(player, PAID);
        TYING.add(id);
        say(player, npc, "ash_scout.hook_tie", "Hold the barb. No, the other end. Silk goes round the shank, three knots, then it holds anything.");
        AetherionQuests plugin = AetherionQuests.getInstance();
        Location spot = spot(player, NpcPresence.locate(npc.getId()));
        if (plugin == null || spot == null) {
            TYING.remove(id);
            handOver(player, npc, items);
            return true;
        }
        ItemStack hook = new CustomItem(items).createGrapplingHook();
        TieScene.play(plugin, player, spot, new CustomItem(items).createRaiderBarb(), hook, () -> {
            TYING.remove(id);
            if (player.isOnline()) {
                handOver(player, npc, items);
            }
        });
        return true;
    }

    private static void handOver(Player player, QuestNPC npc, ItemManager items) {
        give(player, new CustomItem(items).createGrapplingHook());
        mark(player, DONE);
        say(player, npc, "ash_scout.hook_done", "There. Right-click a ledge and it pulls you up. Sneak and it lets go.");
        say(player, npc, "ash_scout.hook_next", "Your first boss waits at the Rite Warden, further east.");
        boolean german = LangPack.german(player);
        try {
            de.aetherion.quests.api.Cards.big(player,
                    german ? "ENTERHAKEN" : "GRAPPLING HOOK",
                    german ? "Von Cinder geknüpft" : "Tied by Cinder",
                    List.of(german ? "§7Rechtsklick auf eine Fläche: einhaken, hinziehen." : "§7Right-click a surface: latch and pull.",
                            german ? "§7Schleichen lässt los." : "§7Sneak lets go.",
                            german ? "§7Mehr davon macht das Rezeptbuch." : "§7The Recipe Book makes more."),
                    List.of(new CustomItem(items).createGrapplingHook(), new CustomItem(items).createBorderlandSilk(),
                            new CustomItem(items).createRaiderBarb()),
                    german ? "Als Nächstes: der Rite Warden am Pulver-Altar" : "Next: the Rite Warden at the powder altar",
                    "§3",
                    german ? "§3✦ §fEnterhaken von Cinder" : "§3✦ §fGrappling Hook from Cinder");
        } catch (LinkageError | RuntimeException ignored) {
            // the lines above already said it
        }
        QuestHint.clearPending(player);
        QuestHint.show(player, "rite_keeper", "Rite Warden");
    }

    /** One line with what is still missing, on the action bar. */
    private static void status(Player player, int silk, int barb, int iron) {
        boolean german = LangPack.german(player);
        String line = (german ? "§fSeide " : "§fSilk ") + tally(silk, SILK)
                + (german ? "  §6Widerhaken " : "  §6Barb ") + tally(barb, BARB)
                + (german ? "  §7Eisen " : "  §7Iron ") + tally(iron, IRON);
        de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.Component.text(line), 120, 10);
    }

    private static String tally(int have, int need) {
        return (have >= need ? "§a" : "§c") + Math.min(have, need) + "/" + need;
    }

    private static void pointHere(Player player) {
        QuestHint.show(player, "ash_scout", LangPack.ui(player, "hint_label.cinder", "Talk to Cinder · Borderlands"));
    }

    /** In front of Cinder, between her and the player, at hand height. */
    private static Location spot(Player player, Location npc) {
        if (npc == null || npc.getWorld() == null || !npc.getWorld().equals(player.getWorld())) {
            return null;
        }
        Vector to = player.getLocation().toVector().subtract(npc.toVector()).setY(0);
        if (to.lengthSquared() < 0.01) {
            to = new Vector(1, 0, 0);
        }
        to.normalize().multiply(Math.min(1.2, Math.max(0.6, player.getLocation().distance(npc) / 2.0)));
        return npc.clone().add(to).add(0, 1.15, 0);
    }

    // ------------------------------------------------------------------ inventory

    private static ItemManager itemManager() {
        AetherionItems items = AetherionItems.getInstance();
        return items == null ? null : items.getItemManager();
    }

    // the bag first, then the Stash (2026-12-15: the red thread counts it like the bag)
    private static int countId(Player player, ItemManager items, String itemId) {
        int n = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && itemId.equals(items.getItemId(item))) {
                n += item.getAmount();
            }
        }
        return n + de.aetherion.core.api.Stash.count(player, itemId);
    }

    private static void takeId(Player player, ItemManager items, String itemId, int amount) {
        int left = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (item == null || !itemId.equals(items.getItemId(item))) {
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
            de.aetherion.core.api.Stash.take(player, itemId, left);
        }
    }

    private static int countPlain(Player player, Material material) {
        int n = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            // plain iron only: custom items made of iron keep their meta and stay out of it
            if (item != null && item.getType() == material && !item.hasItemMeta()) {
                n += item.getAmount();
            }
        }
        return n + de.aetherion.core.api.Stash.count(player, material);
    }

    private static void takePlain(Player player, Material material, int amount) {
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
