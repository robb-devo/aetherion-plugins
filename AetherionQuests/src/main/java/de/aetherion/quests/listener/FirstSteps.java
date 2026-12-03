package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.NpcPresence;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.util.QuestStoryGate;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * The first minutes on mmo-r (2026-11-29, Robb: "die Welt soll offen sein ... aber ne Art roten Faden"). The ferry
 * film lands a graduate in the capital. Miss Ledger welcomes them in two lines and sends them to Temper for a horse;
 * the Shaft Foreman pays the first shift in iron for the better pick; Temper shoes the horse from six iron of your
 * own ({@link MountChain}); with the horse the thread goes back to Miss Ledger, whose desk sends you anywhere (her
 * old roads). Since 2026-11-30 the grappling hook is not the next step any more (Robb: "nach pferd, honestly nich
 * DIREKT grappling hook ... upgrades, sollen spürbar sein"): Cinder still ties it ({@link HookChain}) when Vex sends
 * you, the thread does not. Nothing is locked on the way: the steps only point.
 * <p>
 * Every line here is said once (a mark in the quest file). A second talk shows where you stand, nothing more.
 */
public final class FirstSteps {

    static final String LEDGER_HELLO = "fs_ledger_hello";
    static final String LEDGER_HORSE = "fs_ledger_horse";
    static final String LEDGER_OPEN = "fs_ledger_open";
    static final String EGON_HELLO = "fs_egon_hello";

    /** Where a graduate stands on the red thread: the horse, then back to Miss Ledger with it, then open. */
    public enum Step { HORSE, LEDGER, OPEN }

    private FirstSteps() {
    }

    public static Step step(Player player) {
        if (!MountChain.flag(player, MountChain.MOUNT)) {
            return Step.HORSE;
        }
        if (!MountChain.flag(player, LEDGER_HORSE)) {
            return Step.LEDGER;
        }
        return Step.OPEN;
    }

    /** True the first time only (and marks it). */
    static boolean once(Player player, String key) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (player == null || plugin == null || plugin.getPlayerQuestStorage() == null) {
            return false;
        }
        if (plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), key)) {
            return false;
        }
        plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), key);
        return true;
    }

    // ------------------------------------------------------------------ arriving

    /**
     * After the arrival film (and on every later join): Miss Ledger, a few steps from the capital spawn, says her
     * welcome once; the arrow points at the next step of the thread.
     */
    public static void land(Player player, QuestManager questManager) {
        if (player == null || !QuestStoryGate.tutorialDone(player, questManager)) {
            return;
        }
        Step step = step(player);
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (step == Step.HORSE && !MountChain.flag(player, LEDGER_HELLO) && plugin != null) {
            // after the welcome card has had its moment
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> greetIfNear(player), 50L);
        }
        if (questManager.findActiveOrReadyQuest(player) != null || QuestHint.pendingNpc(player) != null) {
            return;
        }
        point(player, step);
    }

    private static void greetIfNear(Player player) {
        if (player == null || !player.isOnline() || step(player) != Step.HORSE) {
            return;
        }
        Location ledger = NpcPresence.locate("ledger");
        if (ledger != null && ledger.getWorld() != null && ledger.getWorld().equals(player.getWorld())
                && ledger.distanceSquared(player.getLocation()) <= 24 * 24 && once(player, LEDGER_HELLO)) {
            ledgerWelcome(player);
        }
    }

    // ------------------------------------------------------------------ Miss Ledger

    /** Miss Ledger for a graduate on the thread; false = her usual desk (the roads to everywhere). */
    public static boolean ledger(Player player, QuestNPC npc, QuestManager questManager) {
        if (player == null || npc == null || !QuestStoryGate.tutorialDone(player, questManager)) {
            return false;
        }
        switch (step(player)) {
            case HORSE -> {
                if (once(player, LEDGER_HELLO)) {
                    ledgerWelcome(player);
                } else {
                    say(player, "ledger", "first_steps.ledger_horse_status", "Horse first: Temper, at the forge down south.");
                }
                point(player, Step.HORSE);
                return true;
            }
            case LEDGER -> {
                if (Strands.enabled()) {
                    // back with the first horse: she closes the intro, stamp film, card and the four roads (2026-12-03)
                    Strands.ledgerClosing(player, npc, questManager);
                    return true;
                }
                // back with the first horse (2026-11-30): the island is open, her desk is next
                once(player, LEDGER_HORSE);
                say(player, "ledger", "first_steps.ledger_horse",
                        "A horse of your own, {player}! Now the island is truly open to you.");
                say(player, "ledger", "first_steps.ledger_roads",
                        "Ask me for a road whenever you like: the skill isles, the Borderlands, the Colosseum.");
                QuestHint.clearPending(player);
                return true;
            }
            default -> {
                if (Strands.needsClosing(player, questManager)) {
                    // past her before the closing existed (the playtest friends): it plays once
                    Strands.ledgerClosing(player, npc, questManager);
                    return true;
                }
                if (MountChain.flag(player, HookChain.DONE) && once(player, LEDGER_OPEN)) {
                    say(player, "ledger", "first_steps.ledger_open",
                            "Horse and hook: now the whole island is yours. Talk to me when you want a road, I send you anywhere.");
                    return true;
                }
                return false;
            }
        }
    }

    private static void ledgerWelcome(Player player) {
        say(player, "ledger", "first_steps.ledger_hello_1", "Welcome to Lullvane, {player}. On foot this island is too big for you.");
        say(player, "ledger", "first_steps.ledger_hello_2", "Temper at the forge down south shoes you a horse. The rest I show you after.");
    }

    // ------------------------------------------------------------------ Egon (harbour)

    /** Egon once for a graduate; afterwards only where the thread stands. */
    public static boolean egon(Player player, QuestNPC npc, QuestManager questManager) {
        if (player == null || npc == null || !QuestStoryGate.tutorialDone(player, questManager)) {
            return false;
        }
        if (once(player, EGON_HELLO)) {
            say(player, "egon", "first_steps.egon_hello", "Fish at Tackle's, goods at the Merchant's. The horse stays on land.");
        } else {
            status(player);
        }
        return true;
    }

    // ------------------------------------------------------------------ the thread

    /**
     * The arrow for a step: Temper for the horse (the way there then follows the thread's own steps, see
     * {@link MountChain#horseHint}), Miss Ledger with the horse, nothing once the island is open.
     */
    static void point(Player player, Step step) {
        switch (step) {
            case HORSE -> QuestHint.show(player, "booster_tutor",
                    LangPack.ui(player, "hint_label.temper_horse", "Temper · a horse"));
            case LEDGER -> QuestHint.show(player, "ledger",
                    LangPack.ui(player, "hint_label.ledger_horse", "Miss Ledger · the capital"));
            default -> {
            }
        }
    }

    /** One line on the action bar: where the thread stands (an NPC with nothing new to say). */
    static void status(Player player) {
        String line = switch (step(player)) {
            case HORSE -> LangPack.ui(player, "tip.first_steps_horse", "§7Next: §fa horse §7· Temper, forge down south");
            case LEDGER -> LangPack.ui(player, "tip.first_steps_ledger", "§7Next: §fMiss Ledger §7· the capital");
            default -> LangPack.ui(player, "tip.first_steps_open", "§7The island is yours. §fMiss Ledger §7sends you anywhere.");
        };
        de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.Component.text(line), 80, 10);
    }

    private static void say(Player player, String npcId, String key, String english) {
        QuestNPC npc = de.aetherion.quests.npc.QuestNPCRegistry.getNPC(npcId);
        String line = LangPack.say(player, key, english);
        if (npc != null) {
            LivingNpcProfile.say(player, npc, line);
        } else {
            LivingNpcProfile.say(player, npcId, npcId, line);
        }
    }
}
