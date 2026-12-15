package de.aetherion.quests.tutorial;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.bridge.QuestProgressBridge;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.util.QuestSkillGate;
import de.aetherion.quests.util.QuestStoryGate;

import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The orientation beats the game can't report by itself:
 * <ul>
 *   <li>Codex opened → {@value #CODEX} for Miss Ledger's loadout lesson (Items has no hook for it).</li>
 *   <li>Kit on + blade up → {@link CombatTeach#READY} for Vex's combat beat (checked once a second, only
 *       while that quest runs). If the Items combat kit went off after startup, the drill moves are credited
 *       with it, so the beat never waits on a kit that isn't there.</li>
 *   <li>Act cards for Act II and III, once per player.</li>
 * </ul>
 */
public final class OrientationWatch implements Listener {

    /** USE target: any Codex page opened (Collection, Bestiary, hub, …). */
    public static final String CODEX = "AETHER_CODEX";
    private static final String SKILL = "AETHER_SKILL";
    private static final String LOADOUT_QUEST = "lesson_manager";
    private static final String AUTOPICKUP_TOLD = "autopickup_told";

    private static OrientationWatch instance;

    private final AetherionQuests plugin;
    private final QuestManager questManager;
    private final Map<UUID, Integer> lastLevel = new ConcurrentHashMap<>();

    private OrientationWatch(AetherionQuests plugin, QuestManager questManager) {
        this.plugin = plugin;
        this.questManager = questManager;
    }

    public static void start(AetherionQuests plugin, QuestManager questManager) {
        if (instance != null || plugin == null || questManager == null) {
            return;
        }
        instance = new OrientationWatch(plugin, questManager);
        Bukkit.getPluginManager().registerEvents(instance, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, instance::tick, 40L, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        try {
            if (event.getInventory().getHolder(false) instanceof de.aetherion.items.codex.CodexView) {
                QuestProgressBridge.noteUsed(player, CODEX);
            }
            if (event.getInventory().getHolder(false) instanceof de.aetherion.items.storage.LoadoutHolder) {
                // the Mining strand's loadout step (after the armour): the page was opened
                de.aetherion.quests.listener.Strands.loadoutsOpened(player);
            }
            if (event.getInventory().getHolder(false) instanceof de.aetherion.items.stash.StashHolder) {
                // the Stash step on every road (after the Quartermaster): the page was opened
                de.aetherion.quests.listener.Strands.stashOpened(player);
            }
        } catch (NoClassDefFoundError ignored) {
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastLevel.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        Quest combat = questManager.getQuest(CombatTeach.QUEST_ID);
        // Drill on the quest but the Items kit switched off since startup: the kit check alone passes it.
        boolean kitDown = CombatTeach.live() && !CombatTeach.kitRunning();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (combat != null && questManager.getQuestState(player, combat) == QuestState.ACTIVE
                    && CombatTeach.ready(player)) {
                QuestProgressBridge.noteUsed(player, CombatTeach.READY);
                if (kitDown) {
                    for (String move : new String[] {CombatTeach.PARRY, CombatTeach.DODGE, CombatTeach.FINISHER}) {
                        questManager.addProgress(player, CombatTeach.QUEST_ID, move, 1);
                    }
                }
            }
            watchLevel(player);
        }
    }

    /** Marks the first crossing into auto pickup (the level card itself names the unlock). */
    private void watchLevel(Player player) {
        int level = QuestSkillGate.accountLevel(player);
        if (level < 0) {
            return;
        }
        Integer before = lastLevel.put(player.getUniqueId(), level);
        if (before == null || before >= QuestStoryGate.AUTO_PICKUP_LEVEL || level < QuestStoryGate.AUTO_PICKUP_LEVEL) {
            return;
        }
        if (plugin.getPlayerQuestStorage() == null
                || plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), AUTOPICKUP_TOLD)) {
            return;
        }
        plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), AUTOPICKUP_TOLD);
        // Robb 2026-12-06: Miss Ledger spoke here although many players never met her. The level card already names
        // the unlock ("Auto pickup: drops fly to you"), so nobody else says it a second time.
    }

    /**
     * Miss Ledger reacts while the player is still inside the Manager: one line per half of her lesson,
     * and only while the other half is open (the "objectives complete" banner covers the end).
     */
    public static void noteLesson(Player player, String questId, String target) {
        OrientationWatch watch = instance;
        if (watch == null || player == null || !LOADOUT_QUEST.equalsIgnoreCase(questId) || target == null) {
            return;
        }
        Quest quest = watch.questManager.getQuest(LOADOUT_QUEST);
        if (quest == null || watch.questManager.getQuestState(player, quest) != QuestState.ACTIVE) {
            return;
        }
        boolean skill = watch.questManager.getProgress(player, LOADOUT_QUEST, SKILL) >= 1;
        boolean codex = watch.questManager.getProgress(player, LOADOUT_QUEST, CODEX) >= 1;
        if (SKILL.equalsIgnoreCase(target) && skill && !codex) {
            watch.later(player, 20L, () -> {
                ledger(player, LangPack.say(player, "ledger.loadout_set",
                        "There, your first node. Every point grows the tree."));
                ledger(player, LangPack.say(player, "ledger.codex_next",
                        "Now your §eCodex§f — top-left of that same page, or §e/codex§f."));
            });
        } else if (CODEX.equalsIgnoreCase(target) && codex && !skill) {
            watch.later(player, 20L, () -> {
                ledger(player, LangPack.say(player, "ledger.codex_seen",
                        "Your ledger. Every tree, ore and kill lands in there — tiers pay coins."));
                ledger(player, LangPack.say(player, "ledger.skill_next",
                        "Now §dSkills§f — the blinking tab. Learn a node."));
            });
        }
    }

    private void later(Player player, long ticks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                task.run();
            }
        }, ticks);
    }

    private static void ledger(Player player, String line) {
        LivingNpcProfile.say(player, "ledger", "Miss Ledger", line);
    }
}
