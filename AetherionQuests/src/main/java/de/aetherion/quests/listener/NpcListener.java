package de.aetherion.quests.listener;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.HudStage;


import de.aetherion.core.api.ActionBarLane;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.dialog.DialogManager;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.ObjectiveType;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.LivingNpcProfile;
import de.aetherion.quests.npc.NPCType;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.npc.QuestNpcAppearance;
import de.aetherion.quests.service.QuestNPCSpawnService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;


import java.util.HashMap;
import java.util.Map;
import java.util.UUID;


public class NpcListener implements Listener {


    private final QuestManager questManager;

    private final DialogManager dialogManager;

    private final Map<UUID, Integer> lastClickTick = new HashMap<>();


    public NpcListener(
            QuestManager questManager,
            DialogManager dialogManager
    ) {

        this.questManager = questManager;

        this.dialogManager = dialogManager;

    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClickTick.remove(event.getPlayer().getUniqueId());
    }



    @EventHandler(priority = EventPriority.HIGH)
    public void onNpcClick(
            PlayerInteractEntityEvent event
    ) {

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event instanceof PlayerInteractAtEntityEvent) {
            return;
        }

        QuestNPC npc = resolveNpc(event.getRightClicked());
        if (npc == null) {
            return;
        }

        event.setCancelled(true);
        handleClick(event.getPlayer(), npc);
    }


    @EventHandler(priority = EventPriority.HIGH)
    public void onNpcClickAt(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        QuestNPC npc = resolveNpc(event.getRightClicked());
        if (npc == null) {
            return;
        }

        event.setCancelled(true);
        handleClick(event.getPlayer(), npc);
    }


    /** Entry for FancyNpcs / living hosts — same dialog pipeline as villagers. */
    public void handleLivingClick(Player player, QuestNPC npc) {
        handleClick(player, npc);
    }

    private void handleClick(Player player, QuestNPC npc) {
        // Paged talk with this NPC: a click goes on to the next line (it never restarts the conversation).
        de.aetherion.quests.talk.TalkUx paging = de.aetherion.quests.talk.TalkUx.get();
        if (paging != null && paging.advance(player, npc.getId())) {
            return;
        }
        // Absorb double-fires (Entity + AtEntity, hologram + body) and spam clicks.
        int tick = Bukkit.getCurrentTick();
        UUID id = player.getUniqueId();
        Integer last = lastClickTick.get(id);
        if (last != null && tick - last < 10) {
            return;
        }
        lastClickTick.put(id, tick);

        // Reply chips are up for this NPC: the click is meant for a reply, not a restart.
        de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
        if (talk != null && talk.hasOfferWith(player, npc.getId())) {
            talk.pulseChips(player);
            return;
        }
        if (talk != null && talk.hasChipsWith(player, npc.getId())) {
            // Small-talk chips: a fresh click simply starts over.
            talk.clearChips(player);
        }
        if (talk != null && talk.recentlyPicked(player)) {
            return;
        }

        // Same NPC mid-speech: ignore spam. Other NPCs may interrupt and start fresh.
        if (dialogManager.isSpeakingWith(player, npc)) {
            return;
        }

        // Pending Accept/Decline from another NPC must not stick across conversations.
        dialogManager.clearPendingChoice(player);


        if (player.isSneaking()
                && player.hasPermission("aetherionquests.admin")) {

            String heldId =
                    NpcAnchorListener.npcId(
                            player.getInventory().getItemInMainHand()
                    );

            if (heldId != null
                    && heldId.equalsIgnoreCase(npc.getId())) {

                // Clear npcs.yml so the guard sweep cannot bring them straight back.
                if (new QuestNPCSpawnService().forget(npc.getId())) {
                    player.sendMessage(
                            "§eDespawned §f"
                                    + npc.getName()
                                    + "§e. Place the anchor again to set a new spot."
                    );
                }
                return;

            }

        }



        /*
         * =========================================================
         * QUEST NPC
         * =========================================================
         *
         * Neue Quest:
         *
         * NPC
         *   ↓
         * Dialog
         *   ↓
         * Accept / Decline
         *   ↓
         * Quest ACTIVE
         *
         * Aktive Deliver-Quest:
         *
         * NPC
         *   ↓
         * Items abgeben
         *   ↓
         * Progress
         *   ↓
         * Quest COMPLETE
         *
         * =========================================================
         */

        // Main story ("Das Schlaflied"): story NPCs + story steps on Hollis / Deed claim the click.
        if (de.aetherion.quests.story.StoryFlow.handle(player, npc, questManager, dialogManager)) {
            return;
        }

        // Surveyor before generic QUEST turn-in — never consume blueprints on talk.
        if ("surveyor".equalsIgnoreCase(npc.getId())) {
            handleSurveyorVisit(player, npc);
            return;
        }

        // Eldervale blueprint forge — upgrade stones on tools.
        if ("eldervale_upgrade".equalsIgnoreCase(npc.getId())) {
            handleEldervaleUpgradeVisit(player, npc);
            return;
        }

        // Farm Isle pantry / mill — Forgehand-style service (no quest).
        if ("root_cellar".equalsIgnoreCase(npc.getId())) {
            handleRootCellarVisit(player, npc);
            return;
        }

        // Lucky Vince — one punch line, then casino lobby (slots / roulette pick).
        if ("vince".equalsIgnoreCase(npc.getId())) {
            handleVinceVisit(player, npc);
            return;
        }

        // Items service desks (Crystal Liquidator, Trader, Gear Trader, Silas, Bazaar, Auctioneer): the shop opens at once.
        if (handleServiceDesk(player, npc)) {
            return;
        }

        // Crystal Guide — Amethyst Mine entrance on Mining Eldervale.
        if ("amethyst_mines_guide".equalsIgnoreCase(npc.getId())) {
            handleAmethystGuideVisit(player, npc);
            return;
        }

        if (npc.getType() == NPCType.QUEST) {

            handleQuestNPC(
                    player,
                    npc
            );

            return;

        }

        // Craftsman: recipe unlock + Mining Pickaxe gift (no quest).
        if ("craftsman".equalsIgnoreCase(npc.getId())) {
            handleCraftsmanVisit(player, npc);
            return;
        }

        // Gossip / lore NPCs — dialog only.
        if (npc.getType() == NPCType.FLAVOR) {
            // Dock shop — no quest marker; open shop directly (with a hello).
            if ("fishmonger".equalsIgnoreCase(npc.getId())) {
                greetShop(player, npc);
                openFishShop(player);
                return;
            }
            dialogManager.clearPendingChoice(player);
            // Skill-road guides: TalkUx desk (bubble + chips); classic chat falls back to the dialog.
            if ("farm_isle_guide".equalsIgnoreCase(npc.getId())) {
                handleHarlowVisit(player, npc);
                return;
            }
            if ("eldervale_welcome".equalsIgnoreCase(npc.getId()) && openEldervaleDesk(player, npc)) {
                return;
            }
            // The Farmer keeps the Clucksworth stable: horseshoes in, the first horse out.
            if ("farmer".equalsIgnoreCase(npc.getId()) && MountChain.stable(player, npc)) {
                return;
            }
            // Cinder ties the first Grappling Hook from Borderlands silk, a raider's barb and iron.
            if ("ash_scout".equalsIgnoreCase(npc.getId()) && HookChain.cinder(player, npc)) {
                return;
            }
            // Farmer (wheat errand retired 2026-11-29): after orientation he points at Harlow and the Farming Isle.
            if ("farmer".equalsIgnoreCase(npc.getId())
                    && de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
                pointToHarlow(player);
            }
            boolean twigDesk = "forage_pad_guide".equalsIgnoreCase(npc.getId()) && openTwigDesk(player, npc);
            if (!twigDesk && npc.getDialogId() != null && !npc.getDialogId().isEmpty()) {
                dialogManager.startDialog(player, npc);
            }
            if ("forage_pad_guide".equalsIgnoreCase(npc.getId())) {
                // Pad first (same world) — Canopy Clerk waits on the isle after the bounce.
                pointForagePad(player);
                de.aetherion.quests.ui.SkillRoads.markForagePointed(player);
            }
            return;
        }



        /*
         * =========================================================
         * SERVICE NPC
         * =========================================================
         */

        if (npc.getType() == NPCType.SERVICE) {

            handleServiceNPC(
                    player,
                    npc
            );

        }

    }


    private QuestNPC resolveNpc(Entity clicked) {
        if (clicked == null) {
            return null;
        }

        QuestNPC npc = QuestNPCRegistry.getNPCByEntityId(clicked.getUniqueId().toString());
        if (npc != null) {
            return npc;
        }

        String taggedId = QuestNpcAppearance.npcId(clicked);
        if (taggedId != null) {
            npc = QuestNPCRegistry.getNPC(taggedId);
            if (npc != null) {
                return npc;
            }
        }

        Entity vehicle = clicked.getVehicle();
        if (vehicle != null) {
            taggedId = QuestNpcAppearance.npcId(vehicle);
            if (taggedId != null) {
                npc = QuestNPCRegistry.getNPC(taggedId);
                if (npc != null) {
                    return npc;
                }
            }
        }

        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getMarkerManager() != null) {
            String markerNpcId = plugin.getMarkerManager().getNpcId(clicked);
            if (markerNpcId != null) {
                return QuestNPCRegistry.getNPC(markerNpcId);
            }
        }

        return null;
    }



    /*
     * =========================================================
     * QUEST NPC
     * =========================================================
     */

    private void handleQuestNPC(
            Player player,
            QuestNPC npc
    ) {

        // First fifteen minutes (2026-11-29): Miss Ledger welcomes once and points along the thread; Egon says his
        // harbour line once; Temper shoes the first horse from six iron of your own (the Craftsman's part included).
        if ("ledger".equalsIgnoreCase(npc.getId()) && FirstSteps.ledger(player, npc, questManager)) {
            return;
        }
        if ("egon".equalsIgnoreCase(npc.getId()) && FirstSteps.egon(player, npc, questManager)) {
            return;
        }
        if ("booster_tutor".equalsIgnoreCase(npc.getId()) && MountChain.temper(player, npc)) {
            return;
        }
        // the Shaft Foreman wants a Mining talent in a slot before he hands out the first shift (2026-12-05)
        if ("foreman".equalsIgnoreCase(npc.getId()) && Strands.foremanTalent(player, npc, questManager)) {
            return;
        }

        // Active TALK objectives (e.g. welcome_aboard → lumberjack) win over the NPC's own quest.
        Quest talkQuest = findActiveTalkQuest(player, npc);
        if (talkQuest != null) {
            // Forager is a waypoint, not a real turn-in — no QUEST COMPLETE fanfare.
            boolean silentWaypoint = "welcome_aboard".equalsIgnoreCase(talkQuest.getId())
                    && "lumberjack".equalsIgnoreCase(npc.getId());
            questManager.completeQuest(player, talkQuest, !silentWaypoint);
            if (silentWaypoint) {
                handoffForagerOnboarding(player, npc);
            }
            return;
        }

        // Fishmonger: always a shop — no dialog gate.
        if ("fishmonger".equalsIgnoreCase(npc.getId())) {
            greetShop(player, npc);
            openFishShop(player);
            return;
        }

        // Dock Pass handoff removed — shop is open from the start.
        if ("fisher".equalsIgnoreCase(npc.getId())) {
            Quest dock = questManager.getQuest("dock_pass");
            if (dock != null) {
                QuestState dockState = questManager.getQuestState(player, dock);
                if (dockState == QuestState.ACTIVE || dockState == QuestState.READY) {
                    // Legacy: clear stuck dock_pass players quietly so Tackle can teach fishing.
                    questManager.completeQuest(player, dock, false);
                }
            }
        }

        // Egon receives gather_wood deliveries even though the Forager starts that quest.
        if ("egon".equalsIgnoreCase(npc.getId())) {
            Quest timber = questManager.getQuest("gather_wood");
            if (timber != null) {
                QuestState timberState = questManager.getQuestState(player, timber);
                if (timberState == QuestState.ACTIVE || timberState == QuestState.READY) {
                    tryTurnIn(player, npc, timber);
                    return;
                }
            }
        }

        // Re-play chop demo if they left mid-lesson (quest active, still locked).
        if ("lumberjack".equalsIgnoreCase(npc.getId())) {
            Quest timber = questManager.getQuest("gather_wood");
            AetherionQuests aq = AetherionQuests.getInstance();
            boolean locked = aq == null || aq.getPlayerQuestStorage() == null
                    || !aq.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), "forager_chop_unlocked");
            if (timber != null
                    && questManager.getQuestState(player, timber) == QuestState.ACTIVE
                    && locked) {
                org.bukkit.Location at = resolveNpcLocation(npc);
                npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "lumberjack.replay", "Still watching, {player}? One more time. Count the hits."));
                if (at != null) {
                    playForagerDemo(player, at);
                } else {
                    de.aetherion.quests.bridge.QuestProgressBridge.unlockForagerChop(player);
                }
                return;
            }
        }


        String questId =
                npc.getQuestId();


        Quest quest =
                questManager.getQuestForNpc(
                        player,
                        npc
                );


        if (quest == null) {

            // Flavor / gossip NPCs: dialog only, no quest error.
            if (questId == null || questId.isEmpty()) {
                if (npc.getDialogId() != null && !npc.getDialogId().isEmpty()) {
                    dialogManager.clearPendingChoice(player);
                    dialogManager.startDialog(player, npc);
                }
                return;
            }

            player.sendMessage(
                    "§cQuest not found: §f" + questId
            );

            return;

        }


        QuestState state =
                questManager.getQuestState(
                        player,
                        quest
                );



        /*
         * =====================================================
         * QUEST AVAILABLE
         * =====================================================
         */

        if (state == QuestState.AVAILABLE) {

            // Fields done → Miss Ledger stamps first. Vex is a road *after* the stamp, not a bypass.
            if ("lesson_steel".equalsIgnoreCase(quest.getId())
                    && de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)
                    && !de.aetherion.quests.util.QuestStoryGate.graduated(player, questManager)) {
                npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "vex.ledger_first",
                        "Hold up, {player}. §dMiss Ledger§f stamps orientation shut first. Then we talk steel."));
                de.aetherion.quests.ui.QuestHint.show(player, "ledger", "Miss Ledger");
                ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                        de.aetherion.quests.lang.LangPack.ui(player, "tip.to_ledger", "→ Miss Ledger · or /capital"),
                        net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE));
                return;
            }

            // Sergeant Vex: one gear check before the first "go fight" (soft — once, skippable).
            if ("lesson_steel".equalsIgnoreCase(quest.getId()) && vexGearCheck(player, npc)) {
                return;
            }

            // Timber run is unlocked by Egon's pier handshake first.
            if ("gather_wood".equalsIgnoreCase(quest.getId())) {
                Quest welcome = questManager.getQuest("welcome_aboard");
                if (welcome != null
                        && questManager.getQuestState(player, welcome) != QuestState.COMPLETED) {
                    npcSay(player, npc,
                            de.aetherion.quests.lang.LangPack.say(player, "lumberjack.egon_first", "Egon first, {player}. He's got the paperwork. Then we chop."));
                    return;
                }
            }

            // Orientation act cards: Act II opens at Miss Ledger, Act III at Sergeant Vex (once each).
            if ("lesson_manager".equalsIgnoreCase(quest.getId())
                    && de.aetherion.quests.util.QuestStoryGate.ledgerUnlocked(player, questManager)) {
                de.aetherion.quests.tutorial.OrientationWatch.actCard(player, 2);
            } else if (de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(quest.getId())
                    && de.aetherion.quests.util.QuestStoryGate.spineGateFail(player, questManager, quest.getId()) == null) {
                de.aetherion.quests.tutorial.OrientationWatch.actCard(player, 3);
            }

            // Skill 20 at a skill desk: its signature quest, offered in one line instead of the delivery intro (E3)
            if (quest.getId().startsWith("signature_")) {
                npcSay(player, npc, signatureOfferLine(player, quest.getId()));
                dialogManager.reshowQuestOptions(player, npc);
                return;
            }

            dialogManager.startDialog(
                    player,
                    npc
            );

            return;

        }



        /*
         * =====================================================
         * QUEST ACTIVE
         * =====================================================
         *
         * Aktive DELIVER-Objectives werden direkt
         * beim Quest-NPC abgegeben.
         *
         * Beispiel Egon:
         *
         * Welcome Aboard
         * 10 Oak Logs
         *
         * =====================================================
         */

        if (state == QuestState.ACTIVE
                || state == QuestState.READY) {

            // The Rite Warden while his job runs: he re-tunes a vial held out to him, else says where the catcher stands
            if (state == QuestState.ACTIVE && "border_rites".equalsIgnoreCase(quest.getId())
                    && "rite_keeper".equalsIgnoreCase(npc.getId())
                    && (RiteTuning.warden(player, npc) || FightRoad.wardenWaits(player, npc))) {
                return;
            }

            if ("lark".equalsIgnoreCase(npc.getId())
                    && "pocket_zoo".equalsIgnoreCase(quest.getId())
                    && state == QuestState.ACTIVE) {
                int catchProgress = questManager.getProgress(player, quest.getId(), "ANY");
                int equipProgress = questManager.getProgress(player, quest.getId(), "AETHER_PET");
                if (catchProgress >= 1 && equipProgress < 1) {
                    AetherionQuests plugin = AetherionQuests.getInstance();
                    String lessonKey = "lark_equip_lesson";
                    boolean taught = plugin != null
                            && plugin.getPlayerQuestStorage() != null
                            && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), lessonKey);
                    if (!taught && plugin != null && plugin.getPlayerQuestStorage() != null) {
                        plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), lessonKey);
                    }
                    // Part 2 — one line at a time; never dump the equip speech in one breath.
                    npcSay(player, npc,
                            de.aetherion.quests.lang.LangPack.say(player, "lark.nice_catch", "Nice catch, {player}. Pocket's squealing."));
                    de.aetherion.quests.ui.QuestProgressDisplay.showProgress(player, questManager);
                    if (plugin != null) {
                        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                            if (!player.isOnline()) {
                                return;
                            }
                            npcSay(player, npc,
                                    de.aetherion.quests.lang.LangPack.say(player, "lark.equip_now", "Now equip it: §eJournal › Character › Pets§f — it blinks. Pick your catch."));
                            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                                    de.aetherion.quests.lang.LangPack.ui(player, "tip.lark_equip", "→ Journal › Character › Pets → Equip your catch"),
                                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE
                            ));
                            de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
                            if (progress != null) {
                                progress.refreshManager(player);
                            }
                            de.aetherion.quests.ui.QuestProgressDisplay.showProgress(player, questManager);
                        }, 45L);
                    }
                    return;
                }
            }

            if (state == QuestState.ACTIVE
                    && de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(quest.getId())) {
                for (String line : de.aetherion.quests.tutorial.CombatTeach.visitLines(player)) {
                    npcSay(player, npc, line);
                }
                de.aetherion.quests.ui.QuestProgressDisplay.showProgress(player, questManager);
                return;
            }

            // READY under the gear-check stub, before the drill objectives existed: addProgress ignores READY
            // quests, so the old pass still hands in instead of waiting on moves it can never count.
            if (state == QuestState.READY
                    && de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(quest.getId())
                    && !questManager.areAllObjectivesComplete(player, quest)) {
                completeQuestNPCQuest(player, npc, quest);
                return;
            }

            if (quest.hasTurnInNpc()
                    && !quest.getTurnInNpcId().equalsIgnoreCase(npc.getId())) {
                questManager.syncDeliverProgress(player);
                if (questManager.areAllObjectivesComplete(player, quest)) {
                    String turnIn = quest.hasTurnInNpc() ? quest.getTurnInNpcId() : "Egon";
                    QuestNPC turnNpc = de.aetherion.quests.npc.QuestNPCRegistry.getNPC(turnIn);
                    String turnName = turnNpc != null ? turnNpc.getName() : turnIn;
                    npcSay(player, npc,
                            de.aetherion.quests.lang.LangPack.say(player, "any.not_me", "Nice haul, {player}. That goes to §e{0}§f — not me.").replace("{0}", turnName));
                } else {
                    showQuestProgress(player, quest);
                }
                return;
            }

            tryTurnIn(
                    player,
                    npc,
                    quest
            );

            return;

        }



        /*
         * =====================================================
         * QUEST COMPLETED
         * =====================================================
         */

        if (state == QuestState.COMPLETED) {

            // Miss Ledger stamps tutorial shut and keeps the help desk.
            if ("ledger".equalsIgnoreCase(npc.getId())
                    && de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
                openLedgerHelpDesk(player, npc);
                return;
            }

            // The Rite Warden re-tunes a spirit vial held out to him (the combat road's four rites).
            if ("rite_keeper".equalsIgnoreCase(npc.getId()) && RiteTuning.warden(player, npc)) {
                return;
            }

            // Tackle after his lesson: Fishing Eldervale desk + arrow to the hub pad.
            if ("fisher".equalsIgnoreCase(npc.getId()) && "a_good_catch".equalsIgnoreCase(quest.getId())) {
                handleTackleDesk(player, npc);
                return;
            }

            // Farmer after orientation: the Farm Isle starts with Harlow, back of the barn.
            if ("farmer".equalsIgnoreCase(npc.getId())
                    && de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
                pointToHarlow(player);
            }

            dialogManager.startCompletedDialog(player, npc);
            return;

        }

    }


    /**
     * After Egon's TALK step: Forager teaches chop, grants axe quest, points back to the pier.
     */
    private void handoffForagerOnboarding(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();

        // One line, the axe, and the trees are open at once: people go straight for a trunk, so the demo beside
        // him is there to watch, never a wait.
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "lumberjack.axe_now",
                "The axe is yours. Hit an §eoak trunk§f until it falls. Gold counts double."));
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                de.aetherion.quests.lang.LangPack.ui(player, "tip.chop_now", "→ Hit an oak trunk · gold spot counts double · 10 oak for Egon"),
                net.kyori.adventure.text.format.NamedTextColor.GOLD
        ));
        Quest timber = questManager.getQuest("gather_wood");
        if (timber != null
                && questManager.getQuestState(player, timber) == QuestState.AVAILABLE) {
            questManager.startQuest(player, timber);
        }
        de.aetherion.quests.bridge.QuestProgressBridge.unlockForagerChop(player);

        org.bukkit.Location at = resolveNpcLocation(npc);
        if (plugin == null || at == null) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                playForagerDemo(player, at);
            }
        }, 30L);
    }


    private static org.bukkit.Location resolveNpcLocation(QuestNPC npc) {
        if (npc.getEntityId() != null) {
            org.bukkit.entity.Entity entity = org.bukkit.Bukkit.getEntity(npc.getEntityId());
            if (entity != null) {
                return entity.getLocation();
            }
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getNpcDataStorage() != null) {
            return plugin.getNpcDataStorage().getSavedLocation(npc.getId());
        }
        return null;
    }


    private static void playForagerDemo(Player player, org.bukkit.Location near) {
        de.aetherion.core.api.ForageAccess foraging = de.aetherion.core.api.AetherServices.foraging();
        if (foraging != null) {
            foraging.playChopDemo(player, near);
            return;
        }
        LivingNpcProfile.say(player, "lumberjack", "Forager",
                de.aetherion.quests.lang.LangPack.say(player, "lumberjack.demo_chop", "Hit the trunk until the notch is through. The gold spot counts double."));
        LivingNpcProfile.say(player, "lumberjack", "Forager",
                de.aetherion.quests.lang.LangPack.say(player, "lumberjack.demo_egon", "Ten oak logs to Egon on the pier."));
    }



    /*
     * =========================================================
     * QUEST NPC QUEST ABSCHLIESSEN
     * =========================================================
     *
     * Der QuestManager übernimmt:
     *
     * - COMPLETED-State
     * - Rewards
     * - Tracking
     * - Bossbar entfernen
     *
     * =========================================================
     */

    private void tryTurnIn(
            Player player,
            QuestNPC npc,
            Quest quest
    ) {

        questManager.syncDeliverProgress(player);

        Quest talkQuest =
                findActiveTalkQuest(
                        player,
                        npc
                );

        if (talkQuest != null) {
            questManager.completeQuest(player, talkQuest);
            return;
        }

        if (!questManager.areAllObjectivesComplete(player, quest)) {
            showQuestProgress(player, quest);
            return;
        }

        if (!questManager.consumeDeliverItems(player, quest)) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.items_first", "Hands look empty, {player}. Items first."));
            showQuestProgress(player, quest);
            return;
        }

        completeQuestNPCQuest(player, npc, quest);

    }


    private void handoffTackleDockPass(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            return;
        }

        if (de.aetherion.quests.item.DockShopPass.count(player, plugin) >= 1) {
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "fisher.pass_have", "You already have the pass. Give it to the Fishmonger — one slip only."));
            return;
        }

        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "fisher.pass_give", "Fishmonger sent you. Here's one dock pass."));
        player.getInventory().addItem(de.aetherion.quests.item.DockShopPass.create(plugin));
        questManager.syncDeliverProgress(player);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "fisher.pass_next", "Hand him the paper. Buy a rod there if you need one, then come back for the reel lesson."));
        }, 45L);
    }


    private void handleVinceVisit(Player player, QuestNPC npc) {
        if (dialogManager.isSpeakingWith(player, npc)) {
            return;
        }
        String[] lines = de.aetherion.quests.lang.LangPack.sayLines(player, "vince.visit", new String[] {
                "Casino's behind me. Pick a machine. Don't cry on the felt.",
                "Slots. Roulette. Coins in. Dignity stays in your pocket.",
                "I don't deal. I commentate. Machines do the dirty work.",
                "Slots don't care how lucky you feel, {player}. Feed them anyway.",
                "{player}! Lucky face. I can tell. I can always tell."
        });
        int pick = Math.floorMod(org.bukkit.Bukkit.getCurrentTick() / 40, lines.length);
        LivingNpcProfile.say(player, npc, lines[pick]);
        AetherionQuests vinceHost = AetherionQuests.getInstance();
        if (vinceHost != null) {
            vinceHost.getServer().getScheduler().runTaskLater(vinceHost, () -> {
                if (player.isOnline()) {
                    dialogManager.offerTopics(player, npc);
                }
            }, de.aetherion.quests.dialog.DialogPace.untilReplies(player));
        }
    }

    private void handleAmethystGuideVisit(Player player, QuestNPC npc) {
        if (dialogManager.isSpeakingWith(player, npc)) {
            return;
        }
        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "amethyst_guide.hello",
                        "Crystal Guide. The Amethyst Mine is through me — geodes, Resonance, Heartstones."));
        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "amethyst_guide.send",
                        "Ready? I'll drop you at the violet hub. §e/amethyst§f works the same."));
        AetherionQuests plugin = AetherionQuests.getInstance();
        Runnable send = () -> {
            if (!player.isOnline()) {
                return;
            }
            de.aetherion.core.api.MiningAccess mining = de.aetherion.core.api.AetherServices.mining();
            if (mining == null || !mining.enterAmethystMine(player)) {
                player.sendMessage("§cAmethyst Mine is offline right now.");
            }
        };
        if (plugin == null) {
            send.run();
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, send, 55L);
    }

    /**
     * Items service desks are living NPCs whose click opens an AetherionItems shop (reflection: no compile link).
     * A shop opens immediately; the desk says at most one short line in its bubble.
     *
     * @return false when {@code npc} is no service desk
     */
    private boolean handleServiceDesk(Player player, QuestNPC npc) {
        String getter;
        String open;
        String line;
        String id = npc.getId() == null ? "" : npc.getId().toLowerCase(java.util.Locale.ROOT);
        switch (id) {
            case "liquidator" -> {
                getter = "getLiquidator";
                open = "open";
                line = de.aetherion.quests.lang.LangPack.say(player, "liquidator.desk",
                        "Crystal desk, {player}. Buy, sell, or melt mats into Aether Crystals.");
            }
            case "trader" -> {
                getter = "getTrader";
                open = "open";
                line = de.aetherion.quests.lang.LangPack.say(player, "trader.desk", "Resources in, coins out, {player}.");
            }
            case "gear_trader" -> {
                getter = "getGearTrader";
                open = "open";
                line = de.aetherion.quests.lang.LangPack.say(player, "gear_trader.desk", "Fresh steel, {player}. Take your pick.");
            }
            case "fence" -> {
                getter = "getFence";
                open = "open";
                line = de.aetherion.quests.lang.LangPack.say(player, "fence.desk", "Receipts, {player}? Then it gets expensive.");
            }
            case "bazaar" -> {
                getter = "getMarket";
                open = "openBazaar";
                line = de.aetherion.quests.lang.LangPack.say(player, "bazaar.desk", "Bazaar's open, {player}. Resources in, resources out.");
            }
            case "auction_house" -> {
                getter = "getMarket";
                open = "openAuction";
                line = de.aetherion.quests.lang.LangPack.say(player, "auction_house.desk", "Auction House, {player}. Gear and tools, buyout only.");
            }
            default -> {
                return false;
            }
        }
        if (dialogManager.isSpeakingWith(player, npc)) {
            return true;
        }
        String filled = de.aetherion.quests.talk.TalkText.fill(player, line);
        de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
        if (talk != null && talk.enabledFor(player)) {
            // Ambient bubble, not a paged line: the next click opens the shop again instead of paging.
            talk.bark(npc.getId(), npc.getName(), filled, java.util.List.of(player), 50);
        } else {
            de.aetherion.core.api.Spoken.line(player, npc.getName(), filled);
        }
        de.aetherion.quests.npc.NpcPresence.cue(player, npc.getId());
        openItemsGui(player, getter, open);
        return true;
    }

    private static void openItemsGui(Player player, String getter, String open) {
        try {
            Object items = Class.forName("de.aetherion.items.AetherionItems")
                    .getMethod("getInstance")
                    .invoke(null);
            if (items == null) {
                return;
            }
            Object service = items.getClass().getMethod(getter).invoke(items);
            if (service != null) {
                service.getClass().getMethod(open, Player.class).invoke(service, player);
            }
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
        }
    }


    private void handleCraftsmanVisit(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        String giftKey = "craftsman_mining_pick_gift";

        boolean hasPick = de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, "mining_pickaxe");
        boolean gifted = plugin != null
                && plugin.getPlayerQuestStorage() != null
                && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), giftKey);

        // Unlock crafting on first real visit.
        de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
        if (progress != null) {
            progress.unlock(player, "WORKBENCH", "Workbench + Recipes", "Journal › Workshop › Recipes");
        }
        if (plugin != null && plugin.getPlayerQuestStorage() != null) {
            plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), "craftsman_spoken");
        }

        // Iron chain (2026-11-29): the Foreman pays the first shift in iron; the Mining Pickaxe 2 opens iron ore.
        String ironKey = "craftsman_iron_pick_gift";
        boolean ironShown = plugin != null
                && plugin.getPlayerQuestStorage() != null
                && plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), ironKey);
        if (!ironShown && de.aetherion.quests.dialog.DialogManager.playerHasItemId(player, "mining_pickaxe_2")) {
            boolean firstGift = !gifted;
            if (plugin != null && plugin.getPlayerQuestStorage() != null) {
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), ironKey);
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), giftKey);
            }
            questManager.runRewardBlock(player, () -> {
                Quest legacy = questManager.getQuest("a_simple_craft");
                if (legacy != null) {
                    QuestState st = questManager.getQuestState(player, legacy);
                    if (st == QuestState.ACTIVE || st == QuestState.READY || st == QuestState.AVAILABLE) {
                        questManager.completeQuest(player, legacy, false);
                    }
                }
                questManager.giftCoins(player, firstGift ? 1250 : 250);
            });
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "craftsman.iron_ok",
                    "Iron-grade. Now the iron in that mountain is yours, {player}."));
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "craftsman.shoes",
                    "Next door, §eTemper§f forges horseshoes from sixteen iron of your own. Your first horse waits at the Clucksworth stable."));
            de.aetherion.quests.ui.QuestHint.clearPending(player);
            de.aetherion.quests.ui.QuestHint.show(player, "booster_tutor",
                    de.aetherion.quests.lang.LangPack.ui(player, "hint_label.temper_shoes", "Temper · horseshoes"));
            return;
        }

        if (hasPick && !gifted) {
            if (plugin != null && plugin.getPlayerQuestStorage() != null) {
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), giftKey);
            }
            // One contiguous reward block: quest rewards + craftsman bonus, then blank / level-ups.
            questManager.runRewardBlock(player, () -> {
                Quest legacy = questManager.getQuest("a_simple_craft");
                if (legacy != null) {
                    QuestState st = questManager.getQuestState(player, legacy);
                    if (st == QuestState.ACTIVE || st == QuestState.READY || st == QuestState.AVAILABLE) {
                        questManager.completeQuest(player, legacy, false);
                    }
                }
                questManager.giftCoins(player, 1000);
            });
            LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "craftsman.pick_ok", "There it is — Mining Pickaxe. Good work, {player}. Honestly."));
            de.aetherion.quests.ui.QuestHint.clearPending(player);
            de.aetherion.quests.ui.QuestHint.show(player, "foreman", "Shaft Foreman");
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.to_foreman", "→ Shaft Foreman · Mines"),
                    net.kyori.adventure.text.format.NamedTextColor.AQUA
            ));
            return;
        }

        if (gifted) {
            dialogManager.startCompletedDialog(player, npc);
            return;
        }

        if (dialogManager.isSpeakingWith(player, npc)) {
            return;
        }
        dialogManager.startDialog(player, npc);
    }


    private void handleSurveyorVisit(Player player, QuestNPC npc) {
        // Surveyor + hunt are post-tutorial — never enable trolls mid-orientation.
        if (de.aetherion.quests.util.QuestStoryGate.blockedByTutorial(player, questManager, npc.getId())) {
            if (dialogManager.isSpeakingWith(player, npc)) {
                return;
            }
            dialogManager.startDialog(player, npc);
            return;
        }

        if (!hasStampedAnyBlueprint(player) && !playerHasSurveyorBlueprint(player) && !blueprintHuntOpen(player)
                && !de.aetherion.quests.listener.Strands.trollsReady(player)) {
            // 2026-12-03 (Robb): trolls and pages only for a kitted miner; before that he says what is missing
            LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "surveyor.kit_first_1",
                    "No pages for you yet. Ore trolls only crawl out for a kitted miner."));
            LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "surveyor.kit_first_2",
                    "Mining Pickaxe 2, copper armour, a booster in the pick. Then dig, and bring me the page."));
            return;
        }

        // Hunt unlocks on first talk. Desk stays quiet until the first blueprint is stamped.
        enableBlueprintHunt(player);

        // Robb 2026-12-04 (again): "surveyor öffnet direkt das menü ... dialog, dann menü öffnen. nich beides
        // gleichzeitig". He speaks first; the desk is one chip under his line.
        String deskChip = de.aetherion.quests.lang.LangPack.ui(player, "chip.surveyor_desk", "Stamping desk");
        if (hasStampedAnyBlueprint(player)) {
            LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player,
                    playerHasSurveyorBlueprint(player) ? "surveyor.back_page" : "surveyor.back",
                    playerHasSurveyorBlueprint(player) ? "Another page! Lay it on the desk, {player}."
                            : "No new page today? The desk is yours all the same."));
            thenOpen(player, npc, deskChip, () -> openSurveyorDesk(player));
            return;
        }

        if (playerHasSurveyorBlueprint(player)) {
            markSurveyorDeskReady(player);
            LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "surveyor.got_page", "A blueprint! Oh, that's a good one. Desk's yours — stamp it into a tool."));
            thenOpen(player, npc, deskChip, () -> openSurveyorDesk(player));
            return;
        }

        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "surveyor.trolls_short", "Ore trolls crawl out of the veins now. Knock one down for a page."));
        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "surveyor.bring_page_pad", "Bring the page, I stamp it into a tool. That opens the §6Mining pad§f."));
    }

    /**
     * A menu after a line, never with it: the menu is one chip under what the NPC just said (the bubble model), and
     * for a chat reader it opens after a beat long enough to read the line.
     */
    private void thenOpen(Player player, QuestNPC npc, String chip, Runnable open) {
        Runnable guarded = () -> {
            if (player.isOnline()) {
                open.run();
            }
        };
        de.aetherion.quests.talk.TalkUx paged = de.aetherion.quests.talk.TalkUx.get();
        if (paged != null && paged.choices(player, npc.getId(), npc.getName(), java.util.List.of(
                de.aetherion.quests.talk.TalkUx.Choice.of(chip, net.kyori.adventure.text.format.NamedTextColor.GOLD, guarded)))) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(AetherionQuests.getInstance(), guarded, 60L);
    }

    private void handleEldervaleUpgradeVisit(Player player, QuestNPC npc) {
        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "eldervale_upgrade.open", "Forge is hot, {player}. Blueprinted tool + Upgrade Stone. I'll open the desk."));
        thenOpen(player, npc, de.aetherion.quests.lang.LangPack.ui(player, "chip.forge_desk", "Forge desk"),
                () -> openBlueprintForge(player));
    }

    private void handleRootCellarVisit(Player player, QuestNPC npc) {
        // First visit: one plain line. Later: open hub only.
        AetherionQuests plugin = AetherionQuests.getInstance();
        String spokenKey = "root_cellar_spoken";
        boolean first = plugin != null
                && plugin.getPlayerQuestStorage() != null
                && !plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), spokenKey);

        if (first && plugin != null && plugin.getPlayerQuestStorage() != null) {
            plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), spokenKey);
            LivingNpcProfile.say(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "root_cellar.first", "Millstone Pantry, love. Compacted crops go in. Refined pantry goods come out."));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    openRootCellarHub(player);
                }
            }, 40L);
            return;
        }

        openRootCellarHub(player);
    }

    private static void openRootCellarHub(Player player) {
        try {
            Class.forName("de.aetherion.items.farm.RootCellarHubGUI")
                    .getMethod("open", Player.class)
                    .invoke(null, player);
        } catch (Throwable ignored) {
            player.sendMessage("§cRoot Cellar shelves unavailable.");
        }
    }

    private static void openBlueprintForge(Player player) {
        try {
            Object plugin = Class.forName("de.aetherion.items.AetherionItems")
                    .getMethod("getInstance")
                    .invoke(null);
            if (plugin == null) {
                return;
            }
            Object itemManager = plugin.getClass().getMethod("getItemManager").invoke(plugin);
            Class.forName("de.aetherion.items.blueprint.BlueprintForgeGUI")
                    .getMethod("open", org.bukkit.entity.Player.class,
                            Class.forName("de.aetherion.items.manager.ItemManager"))
                    .invoke(null, player, itemManager);
        } catch (Throwable ignored) {
            player.sendMessage("§cForge unavailable. Brann on the Mining Isle raises blueprint tools.");
        }
    }


    /** @return true if hunt was newly enabled this click. */
    /** The hunt was opened for this player before (an earlier talk with the Surveyor). */
    private static boolean blueprintHuntOpen(Player player) {
        try {
            Object result = Class.forName("de.aetherion.items.mining.BlueprintHunt")
                    .getMethod("unlocked", org.bukkit.entity.Player.class)
                    .invoke(null, player);
            return result instanceof Boolean && (Boolean) result;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }

    private static boolean enableBlueprintHunt(Player player) {
        try {
            Object result = Class.forName("de.aetherion.items.mining.BlueprintHunt")
                    .getMethod("enable", org.bukkit.entity.Player.class)
                    .invoke(null, player);
            return result instanceof Boolean && (Boolean) result;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }


    private static boolean isSurveyorDeskReady(Player player) {
        try {
            Object unlocks = Class.forName("de.aetherion.items.AetherionItems")
                    .getMethod("getInstance").invoke(null);
            if (unlocks == null) {
                return false;
            }
            Object service = unlocks.getClass().getMethod("blueprintUnlocks").invoke(unlocks);
            if (service == null) {
                return false;
            }
            Object ready = service.getClass().getMethod("isDeskReady", Player.class).invoke(service, player);
            return ready instanceof Boolean && (Boolean) ready;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }


    private static boolean markSurveyorDeskReady(Player player) {
        try {
            Object unlocks = Class.forName("de.aetherion.items.AetherionItems")
                    .getMethod("getInstance").invoke(null);
            if (unlocks == null) {
                return false;
            }
            Object service = unlocks.getClass().getMethod("blueprintUnlocks").invoke(unlocks);
            if (service == null) {
                return false;
            }
            Object first = service.getClass().getMethod("markDeskReady", Player.class).invoke(service, player);
            return first instanceof Boolean && (Boolean) first;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }


    private static boolean hasStampedAnyBlueprint(Player player) {
        try {
            Object unlocks = Class.forName("de.aetherion.items.AetherionItems")
                    .getMethod("getInstance").invoke(null);
            if (unlocks == null) {
                return false;
            }
            Object service = unlocks.getClass().getMethod("blueprintUnlocks").invoke(unlocks);
            if (service == null) {
                return false;
            }
            Object stamped = service.getClass().getMethod("hasStampedAny", Player.class).invoke(service, player);
            return stamped instanceof Boolean && (Boolean) stamped;
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return false;
        }
    }


    private static boolean playerHasSurveyorBlueprint(Player player) {
        if (player == null) {
            return false;
        }
        try {
            Class<?> kindClass = Class.forName("de.aetherion.items.blueprint.BlueprintKind");
            Object[] kinds = (Object[]) kindClass.getMethod("values").invoke(null);
            for (Object kind : kinds) {
                String itemId = (String) kindClass.getMethod("itemId").invoke(kind);
                if (itemId != null && de.aetherion.quests.util.PlayerItems.count(player, itemId) > 0) {
                    return true;
                }
            }
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
            return de.aetherion.quests.util.PlayerItems.count(player, "blueprint_vein_siphon") > 0;
        }
        return false;
    }


    private static void openSurveyorDesk(Player player) {
        try {
            Class.forName("de.aetherion.items.blueprint.SurveyorGui")
                    .getMethod("openFor", org.bukkit.entity.Player.class)
                    .invoke(null, player);
        } catch (ReflectiveOperationException | NoClassDefFoundError e) {
            player.sendMessage("§cSurveyor desk is offline.");
        }
    }


    private static void openFishShop(Player player) {
        try {
            Class.forName("de.aetherion.items.economy.FishShopService")
                    .getMethod("openFor", org.bukkit.entity.Player.class)
                    .invoke(null, player);
        } catch (ReflectiveOperationException | NoClassDefFoundError e) {
            player.sendMessage("§cFish shop is offline.");
        }
    }


    private void briefQuartermasterSpawns(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();

        LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "quartermaster.coal_logged", "Coal logged. Thank you, {player}. Genuinely."));
        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "quartermaster.mines_tp", "The Mines teleport is open — Journal › Atlas › Teleports, or type §e/mines§f."));
        player.sendMessage("");
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                de.aetherion.quests.lang.LangPack.ui(player, "tip.mines_tp", "→ Mines teleport · Manager or /mines"),
                net.kyori.adventure.text.format.NamedTextColor.AQUA
        ));
        de.aetherion.quests.ui.QuestHint.show(player, "foreman", "Shaft Foreman", "also /mines");
        LivingNpcProfile.say(player, npc,
                de.aetherion.quests.lang.LangPack.say(player, "quartermaster.next_foreman", "Next: §eShaft Foreman§f at the Mines. Yellow arrow tracks him. I track the arrow."));

        if (plugin != null) {
            de.aetherion.core.api.ProgressAccess progress = de.aetherion.core.api.AetherServices.progress();
            if (progress != null) {
                progress.refreshManager(player);
            }
        }
    }


    private static void blinkHomesteadMarker(Player player) {
        de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
        if (hub != null) {
            hub.blinkUnlockItem(player, 10);
        }
    }


    /** Shift done after orientation: the mining road goes on to the Surveyor's first blueprint, then the pad. */
    /** First shift after orientation: the pay is iron, and the Craftsman turns it into a pick that mines iron. */
    private void briefIronPay(Player player, QuestNPC npc) {
        // 2026-12-05 (Robb): armour first, then the loadouts, then the better pick and its booster
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "foreman.pay_armour",
                "Good shift. Keep the bars. First the copper back there: Mining Armour and a Survey Token, both in the Recipe Book."));
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "foreman.pay_then",
                "Then the bars make your Mining Pickaxe 2, and a booster goes into it. Kitted like that, the ore trolls come out for you."));
        // the thread's own arrow takes over (the horse first if it is still open, then the Mining Pickaxe 2)
        de.aetherion.quests.ui.QuestHint.clearPending(player);
    }

    private void briefSurveyorNext(Player player, QuestNPC npc) {
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "foreman.shift_done_surveyor",
                "Good shift, {player}. Deeper in sits the §bSurveyor§f."));
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "foreman.troll_pages",
                "Ore trolls drop his pages. Your first blueprint tool opens the §6Mining pad§f."));
        de.aetherion.quests.ui.QuestHint.clearPending(player);
        de.aetherion.quests.ui.QuestHint.show(player, "surveyor",
                de.aetherion.quests.lang.LangPack.ui(player, "hint_label.surveyor", "Surveyor · blueprints"));
    }

    private void escortToCapital(Player player, QuestNPC npc) {
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "foreman.shift_done", "That's a shift, {player}. Proper dust on you."));
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "foreman.road_capital", "Road to Capital next — stop at §eTemper§f on the way. Booster Tutor."));
        pinTemper(player);
        // Re-assert after other completion noise (mines tip / manager refresh) can steal the pin.
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    pinTemper(player);
                }
            }, 40L);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    pinTemper(player);
                }
            }, 100L);
        }
    }

    private static void pinTemper(Player player) {
        de.aetherion.quests.ui.QuestHint.clearPending(player);
        de.aetherion.quests.ui.QuestHint.show(player, "booster_tutor",
                de.aetherion.quests.lang.LangPack.ui(player, "hint_label.temper", "Temper"),
                de.aetherion.quests.lang.LangPack.ui(player, "hint_note.temper", "Booster Tutor"));
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                de.aetherion.quests.lang.LangPack.ui(player, "tip.temper", "→ Temper · Booster Tutor · on the road to Capital"),
                net.kyori.adventure.text.format.NamedTextColor.GOLD
        ));
    }


    private void briefLedgerNext(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        String name = npc.getName();

        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "ledger.loadout_ok", "Talent in, Codex open. Good. Filed."));
        int level = de.aetherion.quests.util.QuestSkillGate.accountLevel(player);
        if (level >= 0 && level < de.aetherion.quests.util.QuestStoryGate.AUTO_PICKUP_LEVEL) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "ledger.autopickup_soon",
                    "Watch the bar at the bottom: Level §e5§f and drops fly to you. You're Level §e{0}§f.")
                    .replace("{0}", String.valueOf(level)));
        }
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "ledger.next_temper",
                "Next: §eTemper§f, south road toward the Mines. Boosters — the other half of your build."));
        afterSpeech(player, () -> de.aetherion.quests.util.QuestStoryGate.point(player,
                de.aetherion.quests.util.QuestStoryGate.nextStop(player, questManager)));
    }

    private static String signatureOfferLine(Player player, String questId) {
        return switch (questId) {
            case "signature_heartwood" -> de.aetherion.quests.lang.LangPack.say(player, "strand.signature_timber",
                    "Foraging twenty, {player}. Bring me one Elderbark Heartwood; only the oaks on the Foraging Isle drop it.");
            case "signature_prize" -> de.aetherion.quests.lang.LangPack.say(player, "strand.signature_larder",
                    "Farming twenty, {player}. One Prize Crop for my shelf, and I pay better than the market.");
            case "signature_trophy" -> de.aetherion.quests.lang.LangPack.say(player, "strand.signature_scaler",
                    "Fishing twenty, {player}. One Trophy Fish on my scale, and I pay better than Odile.");
            default -> de.aetherion.quests.lang.LangPack.say(player, "strand.signature_assayer",
                    "Mining twenty, {player}. Now I want one Crystal Find, cracked by your own hand.");
        };
    }

    private void briefVexNext(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        String name = npc.getName();

        de.aetherion.quests.ui.QuestHint.clearPending(player);
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "vex.ten_down", "Ten down, {player}. Steel filed. You're less of a liability."));
        // Borderlands teleport unlocks by walking into the waste (Hub discover popup) — not here.

        // The combat road (2026-12-09): rubble off the wall for the Combat Sword and armour, and the strand's own
        // arrow (the kit, then Cinder, then the Warden) instead of the old tips.
        if (plugin != null) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    FightRoad.rubble(player, npc);
                }
            }, 40L);
            if (Strands.active(player, questManager) && Strands.pick(player) == Strands.Pick.COMBAT) {
                return;
            }
        }

        if (plugin == null) {
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "vex.tip_fallback", "§7Soft tip — upgrade your combat set / boosters before the harder waste."));
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "vex.rite_fallback", "Soft thread — §cRite Warden§f in the waste for bosses. Or don't. Map's yours."));
            de.aetherion.quests.ui.QuestHint.show(player, "rite_keeper", "Rite Warden");
            return;
        }

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (HookChain.cinderNext(player)) {
                npcSay(player, npc,
                        de.aetherion.quests.lang.LangPack.say(player, "vex.cinder_tip", "§eCinder§f, our scout, climbs where my squad can't. Ask her about her hook. She ties you one from what the waste drops."));
            }
        }, 100L);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (HookChain.cinderNext(player)) {
                // the hook first (Cinder, a few steps from here), the bosses after
                de.aetherion.quests.ui.QuestHint.show(player, "ash_scout",
                        de.aetherion.quests.lang.LangPack.ui(player, "hint_label.cinder", "Talk to Cinder · Borderlands"));
                return;
            }
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "vex.rite_hint", "Optional next — §cRite Warden§f. Borderlands bosses, powder altar. No paperwork from me."));
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.vex_next", "Soft hint · gear up · then Rite Warden"),
                    net.kyori.adventure.text.format.NamedTextColor.RED
            ));
            de.aetherion.quests.ui.QuestHint.show(player, "rite_keeper", "Rite Warden");
        }, 140L);
    }


    private void briefTemperNext(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        String name = npc.getName();

        de.aetherion.quests.ui.QuestHint.clearPending(player);

        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "booster_tutor.fused_short",
                "Socketed. It stays in, upgrades too. More boosters drop as you play."));
        if (de.aetherion.quests.util.QuestStoryGate.questCompleted(player, questManager, "pocket_zoo")) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "booster_tutor.next_vex",
                    "Next: §cSergeant Vex§f, Borderlands gate, east of here. Mines teleport's yours too."));
        } else {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "booster_tutor.next_lark",
                    "Next: §dLark§f at the Fields fence. He hands you Catch Spheres, you bring back a pet."));
        }
        afterSpeech(player, () -> de.aetherion.quests.util.QuestStoryGate.point(player,
                de.aetherion.quests.util.QuestStoryGate.nextStop(player, questManager)));
    }

    private void briefFarmerNext(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        String name = npc.getName();

        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "farmer.wheat_done", "Wheat's done. Birds are furious. Perfect."));

        // Both Fields stops done → Miss Ledger closes tutorial (not Farmer).
        if (de.aetherion.quests.util.QuestStoryGate.questCompleted(player, questManager, "pocket_zoo")) {
            briefBackToLedger(player, npc);
            return;
        }

        if (plugin == null) {
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "farmer.isle_fallback", "Far end of the barn — Harlow. He knows the way down to the Farming Isle."));
            de.aetherion.quests.ui.QuestHint.show(player, "lark", "Lark");
            return;
        }

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "farmer.isle_peek", "Far end of the barn — that's §eHarlow§f. He knows the way down to the Farming Isle. Later."));
            // The arrow and the tip name the same next stop (Lark); Harlow stays a spoken "later".
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.to_lark", "→ Lark · Fields fence · one pet catch"),
                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE
            ));
            de.aetherion.quests.ui.QuestHint.show(player, "lark", "Lark");
        }, 45L);
    }

    private void briefPocketZooNext(Player player, QuestNPC npc) {
        String name = npc.getName();
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "lark.catch_done", "Catch done. Your pet likes you. Probably."));
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "lark.pets_explained",
                "It follows you, fights with you and levels with you. More spheres from the Shop, rarer ones from me."));

        // Orientation spine: the pet is Act II's last stop, Sergeant Vex's drill is next (or the stamp).
        if (!de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "lark.next_vex",
                    "Next: §cSergeant Vex§f at the Borderlands gate. Bring the pet, it likes a fight."));
            afterSpeech(player, () -> de.aetherion.quests.util.QuestStoryGate.point(player,
                    de.aetherion.quests.util.QuestStoryGate.nextStop(player, questManager)));
            return;
        }
        if (!de.aetherion.quests.util.QuestStoryGate.graduated(player, questManager)) {
            briefBackToLedger(player, npc);
            return;
        }

        // Graduated: the wheat errand is retired (2026-11-29). Point at the wild, not at the Farmer.
        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "lark.grad_more",
                "More wild ones live in the Whisperwood and on the meadows. Journal › Character › Pets says who lives where."));
    }

    /** Soft graduation pointer — only Miss Ledger opens the briefing desk. */
    private void briefBackToLedger(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();

        de.aetherion.quests.ui.QuestHint.clearPending(player);

        if (plugin == null) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "fields.back_ledger", "Back to §dMiss Ledger§f — she closes orientation. Or §e/capital§f."));
            de.aetherion.quests.ui.QuestHint.show(player, "ledger", "Miss Ledger", "or /capital");
            return;
        }

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "fields.done_ledger", "§aFields done. §f§dMiss Ledger§f stamps the tutorial shut. Questions go to her."));
            HudStage.title(player, net.kyori.adventure.title.Title.title(
                    net.kyori.adventure.text.Component.text(
                            de.aetherion.quests.lang.LangPack.ui(player, "fields_to_ledger_title", "ORIENTATION"),
                            net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
                            net.kyori.adventure.text.format.TextDecoration.BOLD),
                    net.kyori.adventure.text.Component.text(
                            de.aetherion.quests.lang.LangPack.ui(player, "fields_to_ledger_sub", "Miss Ledger · Capital · stamp & roads"),
                            net.kyori.adventure.text.format.NamedTextColor.GRAY),
                    net.kyori.adventure.title.Title.Times.times(
                            java.time.Duration.ofMillis(300),
                            java.time.Duration.ofMillis(2200),
                            java.time.Duration.ofMillis(500))));
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, "tip.to_ledger", "→ Miss Ledger · or /capital"),
                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE
            ));
            de.aetherion.quests.ui.QuestHint.show(player, "ledger", "Miss Ledger", "or /capital");
        }, 30L);
    }

    private void openLedgerHelpDesk(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();

        boolean firstStamp = false;
        if (plugin != null && plugin.getPlayerQuestStorage() != null) {
            String key = "tutorial_graduation";
            if (!plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), key)) {
                plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), key);
                firstStamp = true;
            }
        }

        if (!firstStamp) {
            // Return visit — in-world help desk (topics as reply chips); the chest desk
            // stays behind "More topics…" and for classic mode.
            if (plugin != null && offerLedgerDesk(player, npc)) {
                return;
            }
            LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "ledger.refresher_desk", "Need a refresher? Here's the desk."));
            if (plugin != null) {
                dialogManager.afterDialog(player, () ->
                        de.aetherion.quests.ui.EgonBriefingGUI.open(player, "Miss Ledger"));
            } else {
                de.aetherion.quests.ui.EgonBriefingGUI.open(player, "Miss Ledger");
            }
            return;
        }

        // The stamp comes down on an orientation slip at her desk (GraduationStamp, ~3.5 s, listener only);
        // QUEST COMPLETE + the coins land on the hit — or at once if the scene can't play. Nothing is lost.
        Runnable file = () -> {
            if (plugin != null && plugin.getQuestFeedback() != null) {
                plugin.getQuestFeedback().playComplete(
                        player,
                        de.aetherion.quests.lang.LangPack.ui(player, "tutorial_name", "Tutorial")
                );
            }
            questManager.giftTutorialGraduation(player);
        };
        boolean staged = plugin != null && de.aetherion.quests.ui.GraduationStamp.play(player, file);
        if (!staged) {
            file.run();
        }
        LivingNpcProfile.say(player, npc, de.aetherion.quests.lang.LangPack.say(player, "ledger.graduated", "Well done, {player}. Orientation's filed — map's yours."));

        if (plugin == null) {
            LivingNpcProfile.say(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "ledger.arrow_habit", "One habit: always watch the §eyellow arrow up top§f. It points to your current job."));
            return;
        }

        // Red thread: the stamp opens the roads — Forage / Farm / Fishing / Steel. Player picks
        // one (reply chips) or wanders; one soft compass target either way. The arrow habit line
        // rides along with the roads (one door, one beat) instead of a lecture before them.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                de.aetherion.quests.ui.SkillRoads.graduation(player, npc);
            }
        }, staged ? 76L : 40L);
    }


    private void completeQuestNPCQuest(
            Player player,
            QuestNPC npc,
            Quest quest
    ) {

        questManager.completeQuest(
                player,
                quest
        );
        de.aetherion.quests.npc.LivingNpcLife life = de.aetherion.quests.npc.LivingNpcLife.get();
        if (life != null && LivingNpcProfile.isLiving(npc.getId())) {
            life.celebrate(player, npc.getId());
        }

        // General rule: Complete + rewards first, then NPC dialog with a short beat.
        AetherionQuests plugin = AetherionQuests.getInstance();
        Runnable followUp = () -> {
            if (player.isOnline()) {
                runPostCompleteDialog(player, npc, quest);
            }
        };
        if (plugin == null) {
            followUp.run();
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, followUp, 40L);
    }

    private void runPostCompleteDialog(Player player, QuestNPC npc, Quest quest) {
        if ("dock_pass".equalsIgnoreCase(quest.getId())) {
            AetherionQuests plugin = AetherionQuests.getInstance();
            String name = npc.getName();
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "fishmonger.pass_ok", "Pass checks out."));
            if (plugin != null) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    npcSay(player, npc,
                            de.aetherion.quests.lang.LangPack.say(player, "fishmonger.shop_open", "Shop's open for T1 gear now — rod and armor. Talk to me when you want to browse."));
                }, 45L);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    npcSay(player, npc,
                            de.aetherion.quests.lang.LangPack.say(player, "fishmonger.lesson", "Want Tackle's fishing lesson? Buy a rod here, then go back to him."));
                }, 90L);
            }
            return;
        }

        if ("forge_coal".equalsIgnoreCase(quest.getId())) {
            briefQuartermasterSpawns(player, npc);
            return;
        }

        if ("first_shift".equalsIgnoreCase(quest.getId())) {
            if (de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
                briefIronPay(player, npc);
            } else {
                escortToCapital(player, npc);
            }
            return;
        }

        if ("lesson_manager".equalsIgnoreCase(quest.getId())) {
            briefLedgerNext(player, npc);
            return;
        }

        if ("lesson_steel".equalsIgnoreCase(quest.getId())) {
            briefVexNext(player, npc);
            return;
        }

        if (de.aetherion.quests.tutorial.CombatTeach.QUEST_ID.equalsIgnoreCase(quest.getId())) {
            de.aetherion.quests.ui.QuestHint.clearPending(player);
            de.aetherion.quests.tutorial.CombatTeach.passed(player);
            for (String line : de.aetherion.quests.tutorial.CombatTeach.passLines(player)) {
                npcSay(player, npc, line);
            }
            afterSpeech(player, () -> de.aetherion.quests.util.QuestStoryGate.point(player,
                    de.aetherion.quests.util.QuestStoryGate.nextStop(player, questManager)));
            return;
        }

        if ("lesson_boost".equalsIgnoreCase(quest.getId())) {
            briefTemperNext(player, npc);
            return;
        }

        if ("border_rites".equalsIgnoreCase(quest.getId())) {
            de.aetherion.quests.ui.QuestHint.clearPending(player);
            // What comes after the first rite boss: the Crypt's stronger vials, and armour first (playtest 3, R-51).
            String[] next = {
                    de.aetherion.quests.lang.LangPack.say(player, "rite_keeper.done",
                            "That's the rite, {player}. With a new vial you can call any of the four bosses again."),
                    de.aetherion.quests.lang.LangPack.say(player, "rite_keeper.done_crypt",
                            "Stronger ones wait in the §5Crypt§f, the caves under the Borderlands. Monsters down there drop"
                                    + " Crypt vials. The §6Proctor§f at the Colosseum shows you what to do with one."),
                    de.aetherion.quests.lang.LangPack.say(player, "rite_keeper.done_gear",
                            "Not in this gear, though. Get better armour first. The Crypt hits a lot harder.")
            };
            if (Strands.active(player, questManager) && Strands.pick(player) == Strands.Pick.COMBAT) {
                // the combat road after its first rite: three more wait, and he re-tunes vials
                next = new String[] {
                        de.aetherion.quests.lang.LangPack.say(player, "rite_keeper.done_first",
                                "One rite won, {player}. Three more wait out there, and each one fights its own way."),
                        de.aetherion.quests.lang.LangPack.say(player, "rite_keeper.done_tune",
                                "Your catcher fills the next vial for one you have not beaten. Want another? Hold the vial out to me: forty coins."),
                        de.aetherion.quests.lang.LangPack.say(player, "rite_keeper.done_iron",
                                "And get into iron before you go past the altar. The patrol that never came back left plenty lying about.")
                };
            }
            npcSay(player, npc, next[0]);
            AetherionQuests plugin = AetherionQuests.getInstance();
            for (int i = 1; i < next.length; i++) {
                String line = next[i];
                if (plugin == null) {
                    npcSay(player, npc, line);
                    continue;
                }
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) {
                        npcSay(player, npc, line);
                    }
                }, 50L * i);
            }
            return;
        }

        if ("farm_hand".equalsIgnoreCase(quest.getId())) {
            briefFarmerNext(player, npc);
            return;
        }

        if ("pocket_zoo".equalsIgnoreCase(quest.getId())) {
            briefPocketZooNext(player, npc);
            return;
        }

        if ("a_good_catch".equalsIgnoreCase(quest.getId())) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "fisher.catch_done", "Catch counted. Line's clear. Sea's still full."));
            npcSay(player, npc,
                    de.aetherion.quests.lang.LangPack.say(player, "fisher.rod_tip", "Peek at your rod sometime — certain tools level up around here."));
            if (de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
                npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "fisher.eldervale_pitch",
                        "Want bigger fish? §bFishing Isle§f, out west. Arrow's on the pad."));
                afterSpeech(player, () -> pointFishPad(player));
            } else {
                // Mid-orientation: name the place, keep the tutorial arrow where it is.
                npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "fisher.eldervale_later",
                        "Bigger water out west — §bFishing Isle§f. Finish your rounds with Ledger first."));
            }
            return;
        }

        if ("gather_wood".equalsIgnoreCase(quest.getId())
                || "egon".equalsIgnoreCase(npc.getId())) {
            AetherionQuests plugin = AetherionQuests.getInstance();
            // The kit handoff scene (StarterKitCeremony) is already in the air —
            // Egon talks over it, one DialogPace beat per line (say queue).
            String[] lines = de.aetherion.quests.lang.LangPack.dialogs(player, "egon_kit_capital", new String[] {
                    "Ten logs, counted. Your kit: pickaxe, sword, hoe, armour. Hover an item to see its numbers.",
                    "Everything else is in the §eNether Star§f, slot 9: your Manager. §eTeleports§f → Capital, §dMiss Ledger§f waits there."
            });
            for (String line : lines) {
                npcSay(player, npc, line);
            }
            if (plugin != null) {
                long afterLast = de.aetherion.quests.dialog.DialogPace.untilFree(player) + 4L;
                de.aetherion.quests.dialog.DialogPace.whenFree(plugin, player, afterLast, () -> {
                    if (player.isOnline()) {
                        de.aetherion.quests.ui.QuestHint.show(player, "ledger", "Miss Ledger", "/capital");
                        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                                de.aetherion.quests.lang.LangPack.ui(player, "tip.kit_to_capital",
                                        "Kit on · Journal › Atlas › Teleports › Capital · or /capital"),
                                net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE));
                    }
                });
            } else {
                de.aetherion.quests.ui.QuestHint.show(player, "ledger", "Miss Ledger", "/capital");
            }
            return;
        }

        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.excellent", "Excellent work!"));
    }



    /*
     * =========================================================
     * SERVICE NPC
     * =========================================================
     */

    private void handleServiceNPC(
            Player player,
            QuestNPC npc
    ) {


        /*
         * =====================================================
         * AKTIVE TALK-QUESTS
         * =====================================================
         */

        Quest talkQuest =
                findActiveTalkQuest(
                        player,
                        npc
                );


        if (talkQuest != null) {

            questManager.completeQuest(
                    player,
                    talkQuest
            );


            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.first_equipment", "Your first equipment is ready."));


            return;

        }



        /*
         * =====================================================
         * SERVICE-ID PRÜFEN
         * =====================================================
         */

        String serviceId =
                npc.getServiceId();


        if (serviceId == null
                || serviceId.isEmpty()) {

            player.sendMessage(
                    "§cNo service configured for this NPC."
            );

            return;

        }



        /*
         * =====================================================
         * PASSENDE SERVICE-QUEST SUCHEN
         * =====================================================
         */

        Quest quest =
                findServiceQuest(
                        player,
                        serviceId
                );


        if (quest == null) {

            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.nothing_here", "There is nothing for you here right now."));

            return;

        }



        /*
         * =====================================================
         * QUEST STATE
         * =====================================================
         */

        QuestState state =
                questManager.getQuestState(
                        player,
                        quest
                );



        /*
         * =====================================================
         * QUEST AVAILABLE
         * =====================================================
         */

        if (state == QuestState.AVAILABLE) {

            dialogManager.startDialog(
                    player,
                    npc
            );

            return;

        }



        /*
         * =====================================================
         * QUEST ACTIVE
         * =====================================================
         */

        if (state == QuestState.ACTIVE) {

            boolean delivered =
                    handleDeliverObjectives(
                            player,
                            quest
                    );


            if (delivered) {

                state =
                        questManager.getQuestState(
                                player,
                                quest
                        );

            }


            if (
                    delivered
                            && areAllObjectivesComplete(
                            player,
                            quest
                    )
            ) {

                completeServiceQuest(
                        player,
                        npc,
                        quest
                );

                return;

            }


            if (state == QuestState.READY) {

                completeServiceQuest(
                        player,
                        npc,
                        quest
                );

                return;

            }


            showQuestProgress(
                    player,
                    quest
            );


            return;

        }



        /*
         * =====================================================
         * QUEST READY
         * =====================================================
         */

        if (state == QuestState.READY) {

            completeServiceQuest(
                    player,
                    npc,
                    quest
            );

            return;

        }



        /*
         * =====================================================
         * QUEST COMPLETED
         * =====================================================
         */

        if (state == QuestState.COMPLETED) {

            if ("ledger".equalsIgnoreCase(npc.getId())
                    && de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)) {
                openLedgerHelpDesk(player, npc);
                return;
            }

            dialogManager.startCompletedDialog(player, npc);
            return;

        }



        /*
         * =====================================================
         * FALLBACK
         * =====================================================
         */

        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.nothing_here", "There is nothing for you here right now."));

    }



    /*
     * =========================================================
     * ACTIVE TALK QUEST SUCHEN
     * =========================================================
     */

    private Quest findActiveTalkQuest(
            Player player,
            QuestNPC npc
    ) {


        for (Quest quest :
                questManager.getQuests()) {


            QuestState state =
                    questManager.getQuestState(
                            player,
                            quest
                    );


            if (state != QuestState.ACTIVE) {

                continue;

            }


            for (Objective objective :
                    quest.getObjectives()) {


                if (objective == null) {

                    continue;

                }


                if (objective.getType()
                        != ObjectiveType.TALK) {

                    continue;

                }


                String target =
                        objective.getTarget();


                if (target == null
                        || target.isEmpty()) {

                    continue;

                }


                if (target.equalsIgnoreCase(
                        npc.getId()
                )
                        || target.equalsIgnoreCase(
                        npc.getName()
                )) {

                    return quest;

                }

            }

        }


        return null;

    }



    /*
     * =========================================================
     * SERVICE QUEST SUCHEN
     * =========================================================
     */

    private Quest findServiceQuest(
            Player player,
            String serviceId
    ) {


        for (Quest quest :
                questManager.getQuests()) {


            if (quest == null) {

                continue;

            }


            if (quest.getServiceId() == null) {

                continue;

            }


            if (!quest.getServiceId()
                    .equalsIgnoreCase(
                            serviceId
                    )) {

                continue;

            }


            QuestState state =
                    questManager.getQuestState(
                            player,
                            quest
                    );


            if (state == QuestState.COMPLETED) {

                continue;

            }


            return quest;

        }


        return null;

    }



    /*
     * =========================================================
     * DELIVER OBJECTIVES
     * =========================================================
     *
     * Prüft alle DELIVER-Objectives der Quest.
     *
     * Das Target wird als Bukkit-Materialname erwartet.
     *
     * Beispiel:
     *
     * ObjectiveType.DELIVER
     * Target: OAK_LOG
     * Amount: 10
     *
     * Beim NPC werden die benötigten Items aus dem
     * Inventar entfernt und der Quest-Progress erhöht.
     *
     * =========================================================
     */

    private boolean handleDeliverObjectives(
            Player player,
            Quest quest
    ) {


        boolean deliveredAny =
                false;


        for (Objective objective :
                quest.getObjectives()) {


            if (objective == null) {

                continue;

            }


            if (objective.getType()
                    != ObjectiveType.DELIVER) {

                continue;

            }


            String target =
                    objective.getTarget();


            if (target == null
                    || target.isEmpty()) {

                continue;

            }


            int currentProgress =
                    questManager.getProgress(
                            player,
                            quest.getId(),
                            objective.getTarget()
                    );


            int requiredAmount =
                    objective.getAmount();


            int remaining =
                    requiredAmount
                            - currentProgress;


            if (remaining <= 0) {

                continue;

            }


            int available =
                    de.aetherion.quests.util.PlayerItems.count(
                            player,
                            target
                    );


            if (available <= 0) {

                continue;

            }


            int amountToDeliver =
                    Math.min(
                            available,
                            remaining
                    );


            de.aetherion.quests.util.PlayerItems.remove(
                    player,
                    target,
                    amountToDeliver
            );


            questManager.addProgress(
                    player,
                    quest.getId(),
                    objective.getTarget(),
                    amountToDeliver
            );


            deliveredAny = true;


            // over the hotbar, not in the chat
            ActionBarLane.show(player,
                    "§aDelivered §f"
                            + amountToDeliver
                            + "x "
                            + formatObjectiveName(
                            objective.getTarget()
                    )
                            + "§a."
            );

        }


        return deliveredAny;

    }



    /*
     * =========================================================
     * ALLE OBJECTIVES ERFÜLLT?
     * =========================================================
     */

    private boolean areAllObjectivesComplete(
            Player player,
            Quest quest
    ) {


        if (
                quest.getObjectives() == null
                        || quest.getObjectives().isEmpty()
        ) {

            return true;

        }


        for (Objective objective :
                quest.getObjectives()) {


            if (objective == null) {

                continue;

            }


            int required =
                    objective.getAmount();


            if (required <= 0) {

                continue;

            }


            int progress =
                    questManager.getProgress(
                            player,
                            quest.getId(),
                            objective.getTarget()
                    );


            if (progress < required) {

                return false;

            }

        }


        return true;

    }



    /*
     * =========================================================
     * ITEMS ZÄHLEN
     * =========================================================
     */

    private int countItems(
            Player player,
            Material material
    ) {


        int amount =
                0;


        for (ItemStack item :
                player.getInventory().getContents()) {


            if (item == null) {

                continue;

            }


            if (item.getType() != material) {

                continue;

            }


            amount +=
                    item.getAmount();

        }


        return amount;

    }



    /*
     * =========================================================
     * ITEMS ENTFERNEN
     * =========================================================
     */

    private void removeItems(
            Player player,
            Material material,
            int amount
    ) {


        int remaining =
                amount;


        ItemStack[] contents =
                player.getInventory().getContents();


        for (int slot = 0;
             slot < contents.length;
             slot++) {


            if (remaining <= 0) {

                break;

            }


            ItemStack item =
                    contents[slot];


            if (item == null) {

                continue;

            }


            if (item.getType() != material) {

                continue;

            }


            int remove =
                    Math.min(
                            item.getAmount(),
                            remaining
                    );


            int newAmount =
                    item.getAmount()
                            - remove;


            if (newAmount <= 0) {

                player.getInventory().setItem(
                        slot,
                        null
                );

            } else {

                item.setAmount(
                        newAmount
                );

            }


            remaining -=
                    remove;

        }

    }



    /*
     * =========================================================
     * SERVICE QUEST STARTEN
     * =========================================================
     */

    private void startServiceQuest(
            Player player,
            QuestNPC npc,
            Quest quest
    ) {


        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.to_work", "Let's get to work."));


        if (!questManager.startQuest(
                player,
                quest
        )) {
            return;
        }


        showQuestProgress(
                player,
                quest
        );

    }



    /*
     * =========================================================
     * QUEST PROGRESS ANZEIGEN
     * =========================================================
     */

    /**
     * Where a running quest stands, asked of its NPC. 2026-12-05 (Robb: "wenn man foremans quest angenommen hat,
     * und mit ihm spricht, sagt er den stand der quest im chat"): it was a block of chat lines. Now it is a small
     * card (the quest, one row per objective), and without cards one line over the hotbar. Never the chat.
     */
    private void showQuestProgress(
            Player player,
            Quest quest
    ) {

        String title = de.aetherion.quests.lang.LangPack.questTitle(player, quest.getId(), quest.getTitle());
        java.util.List<String> rows = new java.util.ArrayList<>();
        StringBuilder bar = new StringBuilder();

        for (Objective objective :
                quest.getObjectives()) {

            int progress =
                    Math.min(
                            objective.getAmount(),
                            questManager.getProgress(
                                    player,
                                    quest.getId(),
                                    objective.getTarget()
                            )
                    );
            boolean done = progress >= objective.getAmount();
            String name = objective.getDisplayName() != null && !objective.getDisplayName().isBlank()
                    ? objective.getDisplayName()
                    : formatObjectiveName(objective.getTarget());

            rows.add((done ? "§a✔ §7" : "§7") + name + " §f" + progress + "§8/§f" + objective.getAmount());
            if (bar.length() > 0) {
                bar.append(" §8· ");
            }
            bar.append("§7").append(name).append(" §f").append(progress).append("§8/§f").append(objective.getAmount());

        }

        if (rows.size() > 4) {
            rows = new java.util.ArrayList<>(rows.subList(0, 4));
        }
        if (!de.aetherion.quests.api.Cards.note(player, "➤", title, rows, null)) {
            ActionBarLane.show(player, "§6" + title + " §8· " + bar, 100);
        }

    }



    /*
     * =========================================================
     * SERVICE QUEST ABSCHLIESSEN
     * =========================================================
     */

    private void completeServiceQuest(
            Player player,
            QuestNPC npc,
            Quest quest
    ) {


        questManager.completeQuest(
                player,
                quest
        );


        npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "any.excellent", "Excellent work!"));

    }



    /*
     * =========================================================
     * OBJECTIVE NAME FORMATIEREN
     * =========================================================
     */

    private String formatObjectiveName(
            String value
    ) {


        if (value == null
                || value.isEmpty()) {

            return "Unknown";

        }


        String[] parts =
                value.toLowerCase()
                        .split("_");


        StringBuilder result =
                new StringBuilder();


        for (String part :
                parts) {


            if (part.isEmpty()) {

                continue;

            }


            if (result.length() > 0) {

                result.append(" ");

            }


            result.append(
                    Character.toUpperCase(
                            part.charAt(0)
                    )
            );


            if (part.length() > 1) {

                result.append(
                        part.substring(1)
                );

            }

        }


        return result.toString();

    }


    private static void npcSay(Player player, QuestNPC npc, String line) {
        LivingNpcProfile.say(player, npc, line);
    }

    /** Run {@code task} once everything queued for this player has typed out. */
    private static void afterSpeech(Player player, Runnable task) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null) {
            task.run();
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                task.run();
            }
        }, Math.max(1L, de.aetherion.quests.dialog.DialogPace.untilReplies(player)));
    }

    /* ------------------------------------------------------------------ skill-road guides */

    /** Soft arrow to Harlow — only for players who haven't met him and aren't following another road. */
    private static void pointToHarlow(Player player) {
        de.aetherion.quests.npc.NpcMemory memory = de.aetherion.quests.npc.NpcMemory.get();
        if (memory != null && memory.talks(player.getUniqueId(), "farm_isle_guide") > 0) {
            return;
        }
        if (de.aetherion.quests.ui.QuestHint.pendingNpc(player) != null) {
            return;
        }
        de.aetherion.quests.ui.QuestHint.show(player, "farm_isle_guide",
                de.aetherion.quests.lang.LangPack.ui(player, "hint_label.harlow", "Harlow · Farming Isle"));
    }

    private static void pointFarmPad(Player player) {
        de.aetherion.quests.ui.QuestHint.clearPending(player);
        de.aetherion.quests.ui.QuestHint.showSpot(player, "farm_pad",
                de.aetherion.quests.lang.LangPack.ui(player, "hint_label.farm_pad", "Take the jump pad to the Farming Isle"));
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                de.aetherion.quests.lang.LangPack.ui(player, "tip.farm_pad", "→ Farming Isle pad · down the road from the barn"),
                net.kyori.adventure.text.format.NamedTextColor.YELLOW));
    }

    private static void pointForagePad(Player player) {
        de.aetherion.quests.ui.QuestHint.clearPending(player);
        de.aetherion.quests.ui.QuestHint.showSpot(player, "forage_pad",
                de.aetherion.quests.lang.LangPack.ui(player, "hint_label.forage_pad", "Take the jump pad to the Foraging Isle"));
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                de.aetherion.quests.lang.LangPack.ui(player, "tip.forage_pad", "→ Foraging Isle pad · jump · Miss Canopy teaches the isle"),
                net.kyori.adventure.text.format.NamedTextColor.GREEN));
    }

    private static void pointFishPad(Player player) {
        de.aetherion.quests.ui.QuestHint.clearPending(player);
        de.aetherion.quests.ui.QuestHint.showSpot(player, "fish_pad",
                de.aetherion.quests.lang.LangPack.ui(player, "hint_label.fish_pad", "Take the jump pad to the Fishing Isle"));
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                de.aetherion.quests.lang.LangPack.ui(player, "tip.fish_pad", "→ Fishing Isle pad · out west"),
                net.kyori.adventure.text.format.NamedTextColor.AQUA));
    }

    /**
     * Harlow, far end of the barn: pitches the Farm Isle, puts the arrow on the pad down the
     * road, then keeps a small desk (bubble + chips). The isle teaches itself (Elsie's lesson),
     * so Harlow only sells the trip. Classic chat gets his intro + the arrow.
     */
    private void handleHarlowVisit(Player player, QuestNPC npc) {
        if (de.aetherion.quests.talk.NpcDesk.busy(player, npc.getId())) {
            return;
        }
        pointFarmPad(player);
        String opener = de.aetherion.quests.lang.LangPack.say(player, "farm_isle_guide.open_isle",
                "The Farming Isle is down the road, {player}. Pad at the bottom — Elsie teaches the rest. Arrow's on it.");
        de.aetherion.quests.talk.NpcDesk desk = de.aetherion.quests.talk.NpcDesk.of(npc)
                .topic(de.aetherion.quests.lang.LangPack.say(player, "farm_isle_guide.desk.isle.label", "What's out there?"),
                        net.kyori.adventure.text.format.NamedTextColor.GREEN,
                        de.aetherion.quests.lang.LangPack.say(player, "farm_isle_guide.desk.isle.echo", "What's on the isle?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "farm_isle_guide.desk.isle.lesson", new String[] {
                                "Rows that replant themselves, an Oven House that never cools.",
                                "§aElsie§f at the Harvest Hall shows you the shining crops. Catch them and the field pays more."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "farm_isle_guide.desk.back.label", "Coming back?"),
                        net.kyori.adventure.text.format.NamedTextColor.AQUA,
                        de.aetherion.quests.lang.LangPack.say(player, "farm_isle_guide.desk.back.echo", "How do I get back?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "farm_isle_guide.desk.back.lines", new String[] {
                                "§e/capital§f puts you back in town.",
                                "Or ask the Warden. She has opinions about leaving early."
                        }));
        if (!desk.open(player, opener)) {
            dialogManager.startDialog(player, npc);
        }
    }

    /**
     * Maren behind the gate of the Mining Isle: the isle's guide. Old Wick greets and runs the first shift; Maren says
     * where things are and puts arrows on the ground (Robb 2026-12-04: after Wick one stood there without a plan).
     * Classic chat falls back to her intro dialog.
     */
    private boolean openEldervaleDesk(Player player, QuestNPC npc) {
        if (de.aetherion.quests.talk.NpcDesk.busy(player, npc.getId())) {
            return true;
        }
        net.kyori.adventure.text.format.NamedTextColor gold = net.kyori.adventure.text.format.NamedTextColor.GOLD;
        return de.aetherion.quests.talk.NpcDesk.of(npc)
                .action(de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.otto.label", "Where first?"),
                        net.kyori.adventure.text.format.NamedTextColor.AQUA,
                        de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.otto.echo", "Where do I start?"),
                        () -> marenLeads(player, npc, "mine_otto", "otto", new String[] {
                                "§eOtto§f at the Contract Board. He pays for ore, and his orders tell you what to dig.",
                                "Follow the arrows along the ring street. You mine on the Terraces, one walk down."
                        }))
                .action(de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.down.label", "The way down?"),
                        net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                        de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.down.echo", "How do I get down?"),
                        () -> marenLeads(player, npc, "haul_road", "down", new String[] {
                                "The §eHaul Road§f. It winds down the pit, three hundred blocks, past every station.",
                                "I put arrows down for you. Deeper rock, better ore, more Fortune."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.lift.label", "The lift?"),
                        net.kyori.adventure.text.format.NamedTextColor.GREEN,
                        de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.lift.echo", "What about the lift?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "eldervale_welcome.desk.lift.lines", new String[] {
                                "The cage stops where you have rung the §estation bell§f. So you walk each stretch once.",
                                "After that it is a ride of seconds, up or down. Four bells, and the floor is yours."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.forge.label", "The forge?"),
                        gold,
                        de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.forge.echo", "Tell me about the forge."),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "eldervale_welcome.desk.forge.lines", new String[] {
                                "§6Brann§f runs the forge up here. One anvil for everything.",
                                "He raises blueprint tools with an Upgrade Stone, and his Forge Marks stay on you for keeps."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.warn.label", "Anything bite?"),
                        net.kyori.adventure.text.format.NamedTextColor.RED,
                        de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.warn.echo", "What should I watch for?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "eldervale_welcome.desk.warn.lines", new String[] {
                                "Strain the rock and it caves in. You'll hear it first — move.",
                                "Stonejaws guard the rich seams. And down deep, the packs don't knock."
                        }))
                .open(player, de.aetherion.quests.lang.LangPack.say(player, "eldervale_welcome.desk.open_guide",
                        "Lost, {player}? Nobody is, for long. Ask me where, and I show you the way."));
    }

    /** Maren answers and lays arrows to a place on the isle ({@code MiningAccess.isleSpot}). */
    private void marenLeads(Player player, QuestNPC npc, String spot, String key, String[] english) {
        for (String line : de.aetherion.quests.lang.LangPack.sayLines(player, "eldervale_welcome.desk." + key + ".lines", english)) {
            if (line != null && !line.isBlank()) {
                de.aetherion.quests.npc.LivingNpcProfile.say(player, npc, line);
            }
        }
        try {
            de.aetherion.core.api.MiningAccess mining = de.aetherion.core.api.AetherServices.mining();
            org.bukkit.Location at = mining == null ? null : mining.isleSpot(spot);
            if (at != null) {
                de.aetherion.quests.ui.HintTrail.pin(player, at, "maren_" + key, 120);
            }
        } catch (LinkageError | RuntimeException older) {
            // an older Mining names no spot: her words stand alone
        }
    }

    /** Twig at the harbour pad: Forage Isle in three questions. Classic chat keeps his intro dialog. */
    private boolean openTwigDesk(Player player, QuestNPC npc) {
        if (de.aetherion.quests.talk.NpcDesk.busy(player, npc.getId())) {
            return true;
        }
        return de.aetherion.quests.talk.NpcDesk.of(npc)
                .topic(de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.isle.label", "What's out there?"),
                        net.kyori.adventure.text.format.NamedTextColor.GREEN,
                        de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.isle.echo", "What's on the isle?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "forage_pad_guide.desk.isle.lesson", new String[] {
                                "Seven forests, same felling — except isle trees keep score.",
                                "Three clean in a row and something falls out of a crown. Catch it."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.who.label", "Who do I find?"),
                        net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                        de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.who.echo", "Who's waiting over there?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "forage_pad_guide.desk.who.lesson", new String[] {
                                "§aMiss Canopy§f at the Landing teaches the isle. Five minutes, tops.",
                                "§ePell§f buys wood by order after that. Good system."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.safe.label", "Is the pad safe?"),
                        net.kyori.adventure.text.format.NamedTextColor.AQUA,
                        de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.safe.echo", "Is that thing safe?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "forage_pad_guide.desk.safe.lines", new String[] {
                                "Totally.",
                                "Ninety percent totally."
                        }))
                .open(player, de.aetherion.quests.lang.LangPack.say(player, "forage_pad_guide.desk.open",
                        "Slime pad → Foraging Isle, {player}. Jump. Don't overthink it."));
    }

    /**
     * Tackle after the lesson: the harbour was practice — Fishing Eldervale is the real water.
     * Arrow on the hub pad, then a small desk. Classic chat: his completed lines + the arrow.
     */
    private void handleTackleDesk(Player player, QuestNPC npc) {
        if (de.aetherion.quests.talk.NpcDesk.busy(player, npc.getId())) {
            return;
        }
        pointFishPad(player);
        de.aetherion.quests.talk.NpcDesk desk = de.aetherion.quests.talk.NpcDesk.of(npc)
                .topic(de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.isle.label", "What's out there?"),
                        net.kyori.adventure.text.format.NamedTextColor.AQUA,
                        de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.isle.echo", "What's on Eldervale?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "fisher.desk.isle.lines", new String[] {
                                "One big lake, a dozen named waters. Each keeps its own fish.",
                                "§bMaren§f runs the Harbourmaster's Hall. Start at her board."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.way.label", "Which way?"),
                        net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                        de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.way.echo", "How do I get there?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "fisher.desk.way.lines", new String[] {
                                "West. Far west. The pad throws you over the water.",
                                "Follow the arrow. Don't stop to fish puddles."
                        }))
                .topic(de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.tips.label", "Any tips?"),
                        net.kyori.adventure.text.format.NamedTextColor.GREEN,
                        de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.tips.echo", "Any advice?"),
                        de.aetherion.quests.lang.LangPack.sayLines(player, "fisher.desk.tips.lines", new String[] {
                                "Water boiling out on the lake? That's the Shoal. Cast inside it.",
                                "Bells across the lake mean a run. Drop everything."
                        }));
        String opener = de.aetherion.quests.lang.LangPack.say(player, "fisher.desk.open",
                "Harbour's for practice, {player}. Real water's on the §bFishing Isle§f — arrow's on the pad.");
        if (!desk.open(player, opener)) {
            dialogManager.startCompletedDialog(player, npc);
        }
    }

    /** Shopkeeper hello before the shop opens (bubble stays up behind the GUI). */
    private static void greetShop(Player player, QuestNPC npc) {
        String line = de.aetherion.quests.npc.CastBook.greeting(npc.getId(), player);
        if (line != null) {
            LivingNpcProfile.say(player, npc, line);
        }
    }

    /**
     * Sergeant Vex's gear check — the readiness beat before his first "go fight".
     * Soft gate: plays once per player, only when they look under-geared, and always
     * lets them through ("Ready anyway." chip, or simply clicking Vex again).
     *
     * @return true when the check played (caller skips the offer this click)
     */
    private boolean vexGearCheck(Player player, QuestNPC npc) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getPlayerQuestStorage() == null) {
            return false;
        }
        String flag = "vex_gear_check";
        if (plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), flag)) {
            return false;
        }
        // In-world talk only. Classic mode + QA bots (chest runners) get the offer straight away;
        // Vex's intro already carries the checklist line for them.
        de.aetherion.quests.talk.TalkUx talkUx = de.aetherion.quests.talk.TalkUx.get();
        if (talkUx == null || !talkUx.enabledFor(player)) {
            return false;
        }
        de.aetherion.quests.util.QuestStoryGate.CombatReadiness ready =
                de.aetherion.quests.util.QuestStoryGate.combatReadiness(player, questManager);
        if (ready == de.aetherion.quests.util.QuestStoryGate.CombatReadiness.READY) {
            return false;
        }
        plugin.getPlayerQuestStorage().markStarterKit(player.getUniqueId(), flag);
        dialogManager.clearPendingChoice(player);

        boolean armour = ready == de.aetherion.quests.util.QuestStoryGate.CombatReadiness.NO_ARMOUR;
        String[] lines = armour
                ? new String[] {
                        de.aetherion.quests.lang.LangPack.say(player, "vex.check_armour", "Gear check, {player}. …No armour. Bold. Also stupid."),
                        de.aetherion.quests.lang.LangPack.say(player, "vex.check_armour_fix", "Egon's kit — armour goes in the armour slots. Then come back.")
                }
                : new String[] {
                        de.aetherion.quests.lang.LangPack.say(player, "vex.check_boost", "Gear check. Armour: fine. Blade: plain."),
                        de.aetherion.quests.lang.LangPack.say(player, "vex.check_boost_fix", "§eTemper§f teaches boosters at his forge on the Mines road. The ten go faster.")
                };
        for (String line : lines) {
            npcSay(player, npc, line);
        }
        String tipKey = armour ? "tip.vex_armour" : "tip.vex_temper";
        String tipEn = armour ? "Tip · Inventory → armour slots · Egon's kit" : "Tip · Temper · one booster first";

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    de.aetherion.quests.lang.LangPack.ui(player, tipKey, tipEn),
                    net.kyori.adventure.text.format.NamedTextColor.RED
            ));
            java.util.List<de.aetherion.quests.talk.TalkUx.Choice> choices = java.util.List.of(
                    new de.aetherion.quests.talk.TalkUx.Choice(
                            de.aetherion.quests.lang.LangPack.say(player, "vex.chip_gear", "I'll gear up."),
                            net.kyori.adventure.text.format.NamedTextColor.GREEN,
                            () -> {
                                npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "vex.gear_ok", "Smart. I'll be here. Shouting."));
                                if (!armour) {
                                    de.aetherion.quests.ui.QuestHint.show(player, "booster_tutor", "Temper");
                                }
                            },
                            false,
                            de.aetherion.quests.lang.LangPack.say(player, "vex.chip_gear", "I'll gear up.")
                    ),
                    new de.aetherion.quests.talk.TalkUx.Choice(
                            de.aetherion.quests.lang.LangPack.say(player, "vex.chip_ready", "Ready anyway."),
                            net.kyori.adventure.text.format.NamedTextColor.RED,
                            () -> dialogManager.startDialog(player, npc),
                            false,
                            de.aetherion.quests.lang.LangPack.say(player, "vex.chip_ready", "Ready anyway.")
                    )
            );
            de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
            if (talk == null || !talk.choices(player, npc.getId(), npc.getName(), choices)) {
                npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "vex.check_again",
                        "Talk to me when you're set. Or if you're feeling brave."));
            }
        }, de.aetherion.quests.dialog.DialogPace.untilReplies(player));
        return true;
    }

    /**
     * Miss Ledger's help desk in-world: four briefing topics + "More topics…" (chest desk)
     * as reply chips. Returns false when the in-world path can't run.
     */
    private boolean offerLedgerDesk(Player player, QuestNPC npc) {
        de.aetherion.quests.talk.TalkUx talk = de.aetherion.quests.talk.TalkUx.get();
        if (talk == null || !talk.enabledFor(player)) {
            return false;
        }
        java.util.Map<String, String[]> topics = de.aetherion.quests.ui.EgonBriefingGUI.talkTopics();
        java.util.List<de.aetherion.quests.talk.TalkUx.Choice> choices = new java.util.ArrayList<>();
        // Red thread: always one tap from "where do I go now?". TalkUx shows 5 chips max, so
        // Boosters moved behind "More topics…" (chest desk still has it; Temper teaches it).
        choices.add(new de.aetherion.quests.talk.TalkUx.Choice(
                de.aetherion.quests.lang.LangPack.say(player, "ledger.desk.where_next.label", "Where next?"),
                net.kyori.adventure.text.format.NamedTextColor.GOLD,
                () -> {
                    // once the skill strands run, "Where next?" is her status line and the four roads (2026-12-03)
                    if (!Strands.deskPrompt(player, npc, questManager)) {
                        de.aetherion.quests.ui.SkillRoads.deskPrompt(player, npc);
                    }
                },
                false,
                de.aetherion.quests.lang.LangPack.say(player, "ledger.desk.where_next.echo", "Where to now?")
        ));
        // Pets moved behind "More topics…" (Lark teaches them): strangers ask "how do I get anywhere?" far more.
        for (String key : java.util.List.of("Aetherion Manager", "Skills")) {
            String[] english = topics.get(key);
            if (english == null) {
                continue;
            }
            String slug = key.toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
            String[] lines = de.aetherion.quests.lang.LangPack.sayLines(player, "ledger.desk." + slug + ".lines", english);
            String label = de.aetherion.quests.lang.LangPack.say(player, "ledger.desk." + slug + ".label", key);
            choices.add(new de.aetherion.quests.talk.TalkUx.Choice(
                    label,
                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
                    () -> {
                        for (String line : lines) {
                            npcSay(player, npc, line);
                        }
                        AetherionQuests host = AetherionQuests.getInstance();
                        if (host != null) {
                            host.getServer().getScheduler().runTaskLater(host, () -> {
                                de.aetherion.quests.talk.TalkUx t = de.aetherion.quests.talk.TalkUx.get();
                                if (player.isOnline() && t != null && t.isTalkingWith(player, npc.getId())
                                        && !t.hasChips(player)) {
                                    offerLedgerDesk(player, npc);
                                }
                            }, de.aetherion.quests.dialog.DialogPace.untilReplies(player));
                        }
                    },
                    false,
                    de.aetherion.quests.lang.LangPack.say(player, "ledger.desk." + slug + ".echo",
                            "Tell me about " + de.aetherion.core.api.JournalText.t(key).toLowerCase(java.util.Locale.ROOT) + ".")
            ));
        }
        String[] travel = de.aetherion.quests.lang.LangPack.sayLines(player, "ledger.desk.travel.lines", new String[] {
                "Journal › Atlas › §eTeleports§f. Every camp you've walked into is one click.",
                "Every isle has a pad: §aTwig§f's slime pad to the Foraging Isle, §eHarlow§f's road to the Farming Isle, the west pad to the Fishing Isle.",
                "Lost? §e/capital§f puts you back at my desk. I'll pretend not to notice."
        });
        choices.add(new de.aetherion.quests.talk.TalkUx.Choice(
                de.aetherion.quests.lang.LangPack.say(player, "ledger.desk.travel.label", "Getting around"),
                net.kyori.adventure.text.format.NamedTextColor.AQUA,
                () -> {
                    for (String line : travel) {
                        npcSay(player, npc, line);
                    }
                    AetherionQuests host = AetherionQuests.getInstance();
                    if (host != null) {
                        host.getServer().getScheduler().runTaskLater(host, () -> {
                            de.aetherion.quests.talk.TalkUx t = de.aetherion.quests.talk.TalkUx.get();
                            if (player.isOnline() && t != null && t.isTalkingWith(player, npc.getId())
                                    && !t.hasChips(player)) {
                                offerLedgerDesk(player, npc);
                            }
                        }, de.aetherion.quests.dialog.DialogPace.untilReplies(player));
                    }
                },
                false,
                de.aetherion.quests.lang.LangPack.say(player, "ledger.desk.travel.echo", "How do I get anywhere?")
        ));
        choices.add(new de.aetherion.quests.talk.TalkUx.Choice(
                de.aetherion.quests.lang.LangPack.say(player, "ledger.desk.more", "More topics…"),
                net.kyori.adventure.text.format.NamedTextColor.GRAY,
                () -> de.aetherion.quests.ui.EgonBriefingGUI.open(player, "Miss Ledger"),
                false,
                null
        ));
        if (!talk.isTalkingWith(player, npc.getId())) {
            npcSay(player, npc, de.aetherion.quests.lang.LangPack.say(player, "ledger.desk_prompt", "Need a refresher, {player}? Pick a topic."));
            AetherionQuests host = AetherionQuests.getInstance();
            if (host != null) {
                host.getServer().getScheduler().runTaskLater(host, () -> {
                    de.aetherion.quests.talk.TalkUx t = de.aetherion.quests.talk.TalkUx.get();
                    if (player.isOnline() && t != null && !t.choices(player, npc.getId(), npc.getName(), choices)) {
                        de.aetherion.quests.ui.EgonBriefingGUI.open(player, "Miss Ledger");
                    }
                }, 25L);
            }
            return true;
        }
        return talk.choices(player, npc.getId(), npc.getName(), choices);
    }

}