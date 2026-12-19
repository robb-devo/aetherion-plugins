package de.aetherion.quests.listener;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.ui.QuestHint;
import de.aetherion.quests.util.QuestStoryGate;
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
 * <p>
 * 2026-12-05 (Robb's third run): the thread starts AT Miss Ledger. The first arrow after the ferry says "talk to
 * Miss Ledger"; she sends you to Temper, Temper back to her, and from her closing on everything is a
 * recommendation. She no longer calls her welcome across the square on her own.
 */
public final class FirstSteps {

    static final String LEDGER_HELLO = "fs_ledger_hello";
    static final String LEDGER_HORSE = "fs_ledger_horse";
    static final String LEDGER_OPEN = "fs_ledger_open";

    /**
     * Where a graduate stands on the red thread: Miss Ledger's welcome, the horse, back to Miss Ledger with it,
     * then open.
     */
    public enum Step { MEET, HORSE, LEDGER, OPEN }

    private FirstSteps() {
    }

    public static Step step(Player player) {
        if (!MountChain.flag(player, MountChain.MOUNT)) {
            // somebody who has been to Temper already (or carries his shoes) is past the welcome
            return MountChain.flag(player, LEDGER_HELLO) || MountChain.startedHorse(player) ? Step.HORSE : Step.MEET;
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
     * After the arrival film (and on every later join): the arrow points at the next step of the thread, Miss
     * Ledger first.
     */
    public static void land(Player player, QuestManager questManager) {
        if (player == null || !QuestStoryGate.tutorialDone(player, questManager)) {
            return;
        }
        Step step = step(player);
        if (step != Step.MEET
                && (questManager.findActiveOrReadyQuest(player) != null || QuestHint.pendingNpc(player) != null)) {
            return;
        }
        point(player, step);
    }

    // ------------------------------------------------------------------ Miss Ledger

    /** Miss Ledger for a graduate on the thread; false = her usual desk (the roads to everywhere). */
    public static boolean ledger(Player player, QuestNPC npc, QuestManager questManager) {
        if (player == null || npc == null || !QuestStoryGate.tutorialDone(player, questManager)) {
            return false;
        }
        switch (step(player)) {
            case MEET, HORSE -> {
                if (once(player, LEDGER_HELLO)) {
                    ledgerWelcome(player);
                } else {
                    say(player, "ledger", "first_steps.ledger_horse_status", "Horse first: Temper, at the forge down south.");
                }
                QuestHint.clearPending(player);
                point(player, Step.HORSE);
                return true;
            }
            case LEDGER -> {
                if (quartermasterFirst(player)) {
                    return true;
                }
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
                if (quartermasterFirst(player)) {
                    return true;
                }
                if (Strands.needsClosing(player, questManager)) {
                    // past her before the closing existed (the playtest friends): it plays once
                    Strands.ledgerClosing(player, npc, questManager);
                    return true;
                }
                // the roads are open: one short line and her menu at once (Robb 2026-12-19)
                if (Strands.ledgerMenu(player, npc, questManager)) {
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

    /** Back with the horse but without the Stash: she sends them to the Quartermaster, her stamp comes after him. */
    private static boolean quartermasterFirst(Player player) {
        if (!Strands.stashFirst(player)) {
            return false;
        }
        say(player, "ledger", "first_steps.ledger_stash_first",
                "Nice horse, {player}. Now the Quartermaster, at the storehouse in town: he keeps a Stash for you. Then come back and pick your road.");
        QuestHint.clearPending(player);
        point(player, Step.LEDGER);
        return true;
    }

    private static void ledgerWelcome(Player player) {
        say(player, "ledger", "first_steps.ledger_hello_1", "Welcome to Lullvane, {player}. On foot this island is too big for you.");
        say(player, "ledger", "first_steps.ledger_hello_2", "Temper at the forge down south shoes you a horse. The rest I show you after.");
    }

    // ------------------------------------------------------------------ the thread

    /**
     * The arrow for a step: Temper for the horse (the way there then follows the thread's own steps, see
     * {@link MountChain#horseHint}), Miss Ledger with the horse, nothing once the island is open.
     */
    static void point(Player player, Step step) {
        switch (step) {
            case MEET -> QuestHint.show(player, "ledger",
                    LangPack.ui(player, "hint_label.ledger_meet", "Talk to Miss Ledger · right ahead"));
            case HORSE -> QuestHint.show(player, "booster_tutor",
                    LangPack.ui(player, "hint_label.temper_horse", "Temper · a horse"));
            case LEDGER -> {
                if (Strands.stashFirst(player)) {
                    QuestHint.show(player, "quartermaster",
                            LangPack.ui(player, "strand.label.stash", "Talk to the Quartermaster · your Stash"));
                } else {
                    QuestHint.show(player, "ledger",
                            LangPack.ui(player, "hint_label.ledger_horse", "Miss Ledger · the capital"));
                }
            }
            default -> {
            }
        }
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
