package de.aetherion.quests.listener;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ProgressAccess;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.util.QuestStoryGate;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * The Quartermaster behind the small market keeps the Stash (Robb 2026-12-15: the backpacks go, a Stash in the
 * Journal under Storage takes their place, and the player is led to it on mmo-r). The red thread sends everyone to
 * him right after the first horse, before Miss Ledger's stamp ({@link Strands}); the first talk hands the Stash over (the Journal's STASH
 * flag), every later talk opens it. His old harbour lines are gone for whoever has it.
 */
public final class StashDesk {

    /** The flag in Items' {@code ProgressionService} that opens the Stash. */
    public static final String FLAG = "STASH";

    private StashDesk() {
    }

    /** This player has the Stash already. */
    public static boolean unlocked(Player player) {
        try {
            ProgressAccess progress = AetherServices.progress();
            return player != null && progress != null && progress.hasFlag(player, FLAG);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /**
     * A click on the Quartermaster. True = handled (the Stash handed over, or opened); false = his normal talk
     * (the Morningbell tutorial is not done yet, or the Stash is not running on this server).
     */
    public static boolean visit(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        QuestManager quests = plugin == null ? null : plugin.getQuestManager();
        ProgressAccess progress = AetherServices.progress();
        if (player == null || npc == null || quests == null || progress == null
                || !QuestStoryGate.tutorialDone(player, quests) || !running()) {
            return false;
        }
        if (unlocked(player)) {
            // like the shops: a hello, and the shelves open at once
            say(player, npc, "quartermaster.stash_shelves", "Your shelves, {player}. All counted, twice.");
            open(player);
            return true;
        }
        hand(player, npc, progress);
        return true;
    }

    private static void hand(Player player, QuestNPC npc, ProgressAccess progress) {
        int[] numbers = numbers();
        say(player, npc, "quartermaster.stash_1", "{player}! You're on my list. From me you get a Stash.");
        LivingNpcProfile.say(player, npc, LangPack.say(player, "quartermaster.stash_2",
                        "Ore, wood, crops, fish and monster loot: every kind gets its own shelf there. {base} of each to start, and every {every} levels in its skill doubles that.")
                .replace("{base}", Integer.toString(numbers[0]))
                .replace("{every}", Integer.toString(numbers[1])));
        say(player, npc, "quartermaster.stash_3",
                "It lives in your Journal, under Character, right below Storage. One switch per skill: your bag first, or the Stash first.");
        if (!Strands.flag(player, Strands.LEDGER_CLOSED)) {
            say(player, npc, "quartermaster.stash_ledger", "Open it once. Then off to Miss Ledger, she picks your road with you.");
        }
        boolean carded = card(player, numbers[0], numbers[1]);
        boolean german = LangPack.german(player);
        if (carded) {
            progress.unlockSilent(player, FLAG);
        } else {
            progress.unlock(player, FLAG, german ? "Vorrat" : "Stash",
                    german ? "Journal › Charakter › Vorrat" : "Journal › Character › Stash");
        }
        progress.refreshManager(player);
        player.playSound(player.getLocation(), Sound.BLOCK_BARREL_OPEN, SoundCategory.PLAYERS, 0.8f, 1.0f);
        Strands.stashGiven(player);
    }

    /** What one shelf holds at first and every how many skill levels it doubles, from the Stash's own table. */
    private static int[] numbers() {
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items != null && items.stash() != null) {
                return new int[] {items.stash().table().base(), items.stash().table().doubleEvery()};
            }
        } catch (LinkageError | RuntimeException ignored) {
            // the plan's numbers
        }
        return new int[] {250, 20};
    }

    /** The big card: what the Stash is. */
    private static boolean card(Player player, int base, int every) {
        boolean german = LangPack.german(player);
        try {
            return de.aetherion.quests.api.Cards.big(player,
                    german ? "FREIGESCHALTET" : "UNLOCKED",
                    german ? "Vorrat" : "Stash",
                    List.of(german ? "§7Ein Fach pro Ressource: " + base + " von jedem."
                                    : "§7A shelf for every resource: " + base + " each.",
                            german ? "§7Alle " + every + " Skill-Level verdoppelt es sich."
                                    : "§7Every " + every + " skill levels double it.",
                            german ? "§7Pro Skill ein Schalter: Inventar oder Vorrat zuerst."
                                    : "§7A switch per skill: bag or Stash first."),
                    List.of(new ItemStack(Material.BARREL), new ItemStack(Material.EXPERIENCE_BOTTLE),
                            new ItemStack(Material.LEVER)),
                    german ? "Als Nächstes: Journal › Charakter › Vorrat" : "Next: Journal › Character › Stash",
                    "§6",
                    null,
                    new ItemStack(Material.BARREL));
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /** The Stash runs on this server (Items is there with its Stash). */
    static boolean running() {
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            return items != null && items.stash() != null && items.stashMenu() != null;
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    private static void open(Player player) {
        try {
            de.aetherion.items.AetherionItems.getInstance().stashMenu().open(player);
        } catch (LinkageError | RuntimeException ignored) {
            // the Journal still has it
        }
    }

    private static void say(Player player, QuestNPC npc, String key, String english) {
        LivingNpcProfile.say(player, npc, LangPack.say(player, key, english));
    }
}
