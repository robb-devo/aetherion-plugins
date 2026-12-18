package de.aetherion.quests;


import de.aetherion.quests.chest.ExploreChestService;
import de.aetherion.quests.chest.MerchantChestService;
import de.aetherion.quests.command.QuestCommand;
import de.aetherion.quests.command.QuestNPCCommand;
import de.aetherion.quests.data.NPCDataStorage;
import de.aetherion.quests.data.PlayerQuestStorage;
import de.aetherion.quests.dialog.DialogManager;
import de.aetherion.quests.feedback.QuestFeedback;
import de.aetherion.quests.listener.ExploreChestListener;
import de.aetherion.quests.listener.LivingNpcInteractListener;
import de.aetherion.quests.listener.MerchantChestListener;
import de.aetherion.quests.listener.NpcAnchorListener;
import de.aetherion.quests.listener.NpcGuardListener;
import de.aetherion.quests.listener.NpcListener;
import de.aetherion.quests.listener.PlayerJoinListener;
import de.aetherion.quests.listener.QuestObjectiveListener;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.npc.LivingNpcService;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.placeholder.QuestPlaceholderExpansion;
import de.aetherion.quests.quest.QuestRegistry;
import de.aetherion.quests.service.QuestNPCSpawnService;
import de.aetherion.quests.ui.LedgerBriefingGUI;
import de.aetherion.quests.ui.LumberjackHintParticles;
import de.aetherion.quests.ui.QuestCompass;
import de.aetherion.quests.ui.QuestMarkerManager;
import de.aetherion.quests.ui.QuestProgressDisplay;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;


public final class AetherionQuests extends JavaPlugin {


    private static AetherionQuests instance;


    private QuestManager questManager;

    private NPCDataStorage npcDataStorage;
    private de.aetherion.quests.isle.IsleCast islandCast;

    private PlayerQuestStorage playerQuestStorage;

    private DialogManager dialogManager;

    private QuestFeedback questFeedback;

    private QuestMarkerManager markerManager;

    private QuestCompass questCompass;

    private MerchantChestService merchantChests;

    private ExploreChestService exploreChests;



    private LumberjackHintParticles lumberjackHintParticles;


    private LivingNpcService livingNpcService;

    private de.aetherion.quests.editor.NpcEditor npcEditor;

    private de.aetherion.core.api.QuestProgressAccess questAccess;
    private de.aetherion.core.api.TalkAccess talkAccess;
    private de.aetherion.quests.story.StoryState storyState;
    private de.aetherion.quests.lang.PlayerLangAccess langAccess;



    @Override
    public void onEnable() {


        instance = this;



        /*
         * =========================================================
         * DATA STORAGE
         * =========================================================
         */

        npcDataStorage =
                new NPCDataStorage(
                        getDataFolder()
                );


        playerQuestStorage =
                new PlayerQuestStorage(
                        this,
                        getDataFolder()
                );



        /*
         * =========================================================
         * QUEST MANAGER
         * =========================================================
         */

        questManager =
                new QuestManager(
                        playerQuestStorage
                );


        questFeedback =
                new QuestFeedback(
                        this
                );

        // Starter kit / axe handoff scene (lands items; flushes on quit/disable).
        de.aetherion.quests.reward.StarterKitCeremony.init(this);


        markerManager =
                new QuestMarkerManager(
                        this,
                        questManager
                );


        questCompass =
                new QuestCompass(
                        this,
                        questManager
                );

        questCompass.start();

        lumberjackHintParticles = new LumberjackHintParticles(this);
        lumberjackHintParticles.start();

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new QuestPlaceholderExpansion(this, questCompass).register();
            getLogger().info("PlaceholderAPI compass placeholders registered.");
        } else {
            getLogger().warning(
                    "PlaceholderAPI not found. TAB/DeluxeHub cannot show the quest arrow. "
                            + "The bossbar arrow still works."
            );
        }



        /*
         * =========================================================
         * DIALOG MANAGER
         * =========================================================
         */

        dialogManager =
                new DialogManager(
                        this,
                        questManager
                );

        new LedgerBriefingGUI(this);
        new de.aetherion.quests.ui.IdeaNpcMenu(this);



        /*
         * =========================================================
         * QUEST COMMAND
         * =========================================================
         */

        if (getCommand("aquest") != null) {

            getCommand("aquest").setExecutor(
                    new QuestCommand(
                            questManager
                    )
            );

        }



        /*
         * =========================================================
         * QUEST NPC COMMAND
         * =========================================================
         */

        if (getCommand("questnpc") != null) {

            getCommand("questnpc").setExecutor(
                    new QuestNPCCommand()
            );

        }

        npcEditor = new de.aetherion.quests.editor.NpcEditor(this);
        npcEditor.enable();

        de.aetherion.quests.lang.LangMenu.register(this);
        de.aetherion.quests.ui.GraduationStamp.init(this);
        de.aetherion.quests.lang.LangPack.reload();
        if (getCommand("language") != null) {
            de.aetherion.quests.command.LanguageCommand languageCommand =
                    new de.aetherion.quests.command.LanguageCommand();
            getCommand("language").setExecutor(languageCommand);
            getCommand("language").setTabCompleter(languageCommand);
        }



        /*
         * =========================================================
         * QUESTS REGISTRIEREN
         * =========================================================
         */

        QuestRegistry.registerAll(
                questManager
        );
        // Main story "Das Schlaflied" (Act I–II) — additive, after the existing table.
        de.aetherion.quests.story.LullabyQuests.register(questManager);



        /*
         * =========================================================
         * QUEST NPCs REGISTRIEREN
         * =========================================================
         *
         * Die logischen NPC-Definitionen werden immer zuerst
         * registriert.
         *
         * Entity-UUIDs gehören NICHT zur persistenten Definition.
         */

        QuestNPCRegistry.registerAll();



        /*
         * =========================================================
         * GESPEICHERTE NPC-DATEN LADEN
         * =========================================================
         *
         * Es werden keine alten Entity-UUIDs übernommen.
         *
         * Die gespeicherten Positionsdaten bleiben in der
         * NPCDataStorage erhalten.
         */

        npcDataStorage.loadNPCs();

        /*
         * =========================================================
         * NPC LIFE — memory, anonymous cast skins, talk UX, routines
         * =========================================================
         * Skins before the living service so the first restore already
         * dresses NPCs in their own (signed) skins.
         */
        de.aetherion.quests.npc.NpcMemory.start(this);
        de.aetherion.quests.npc.LivingNpcSkins.start(this);
        de.aetherion.quests.talk.TalkUx.start(this);
        // Screen cards (quest done, island milestones); off unless hud-cards.enabled.
        de.aetherion.quests.talk.HudCards.start(this);



        /*
         * =========================================================
         * NPC LISTENER
         * =========================================================
         */

        livingNpcService = new LivingNpcService(this);
        de.aetherion.quests.npc.LivingNpcSkins skins = de.aetherion.quests.npc.LivingNpcSkins.get();
        if (skins != null) {
            skins.onSigned(id -> {
                if (livingNpcService != null) {
                    livingNpcService.onCastSkinSigned(id);
                }
            });
        }
        de.aetherion.quests.npc.LivingNpcLife.start(this);
        // The island people's days (quests-life.json of AetherionHub/tools/mainisle/life.py): posts, walks, work,
        // the ambient cast, small events. Registers the ambient cast now, places it once the world is there.
        de.aetherion.quests.npc.LifeDirector.start(this);
        de.aetherion.quests.npc.LivingNpcAtmosphere.startSocial(this);
        if (getCommand("arrows") != null) {
            // Robb 2026-12-04: the magenta ground arrows to the hint are on by default, this switches them
            getCommand("arrows").setExecutor((sender, command, label, args) -> {
                if (!(sender instanceof org.bukkit.entity.Player player)) {
                    return true;
                }
                boolean on = de.aetherion.quests.ui.HintTrail.toggle(player);
                boolean german = de.aetherion.quests.lang.LangPack.german(player);
                de.aetherion.core.api.ActionBarLane.show(player, on
                        ? (german ? "§dBodenpfeile §aan §8· §7/arrows schaltet sie aus" : "§dGround arrows §aon §8· §7/arrows turns them off")
                        : (german ? "§dBodenpfeile §caus §8· §7/arrows schaltet sie an" : "§dGround arrows §coff §8· §7/arrows turns them on"), 80);
                return true;
            });
        }
        if (getCommand("npctalk") != null) {
            de.aetherion.quests.command.TalkCommand talkCommand = new de.aetherion.quests.command.TalkCommand(this);
            getCommand("npctalk").setExecutor(talkCommand);
            getCommand("npctalk").setTabCompleter(talkCommand);
        }

        NpcListener npcListener = new NpcListener(
                questManager,
                dialogManager
        );

        Bukkit.getPluginManager().registerEvents(
                npcListener,
                this
        );

        Bukkit.getPluginManager().registerEvents(
                new de.aetherion.quests.listener.CoalHarbourHintListener(this, questManager),
                this
        );


        LivingNpcInteractListener.register(
                this,
                npcListener,
                livingNpcService
        );

        Bukkit.getPluginManager().registerEvents(
                new NpcAnchorListener(),
                this
        );

        new NpcGuardListener(this);



        /*
         * =========================================================
         * QUEST OBJECTIVE LISTENER
         * =========================================================
         */

        QuestObjectiveListener objectiveListener = new QuestObjectiveListener(questManager);
        Bukkit.getPluginManager().registerEvents(objectiveListener, this);
        // Boss hunts finish from BossEngine's death event too (soft dependency).
        if (Bukkit.getPluginManager().getPlugin("BossEngine") != null) {
            Bukkit.getPluginManager().registerEvents(
                    new de.aetherion.quests.listener.BossKillCredit(objectiveListener), this);
        }
        Bukkit.getPluginManager().registerEvents(
                new de.aetherion.quests.listener.VexDeathHintListener(this, questManager),
                this
        );
        de.aetherion.quests.tutorial.OrientationWatch.start(this, questManager);
        Bukkit.getPluginManager().registerEvents(new de.aetherion.quests.tutorial.BoosterPick(), this);
        Bukkit.getPluginManager().registerEvents(new de.aetherion.quests.listener.LoanPick(), this);
        de.aetherion.quests.listener.SurveyorMineHintListener surveyorHint =
                new de.aetherion.quests.listener.SurveyorMineHintListener(this);
        Bukkit.getPluginManager().registerEvents(surveyorHint, this);
        surveyorHint.start();

        de.aetherion.quests.listener.ForageHarbourHintListener forageHarbourHint =
                new de.aetherion.quests.listener.ForageHarbourHintListener(this);
        Bukkit.getPluginManager().registerEvents(forageHarbourHint, this);
        forageHarbourHint.start();

        merchantChests = new MerchantChestService(this);
        Bukkit.getPluginManager().registerEvents(
                new MerchantChestListener(merchantChests),
                this
        );
        exploreChests = new ExploreChestService(this);
        Bukkit.getPluginManager().registerEvents(
                new ExploreChestListener(exploreChests),
                this
        );



        /*
         * =========================================================
         * PLAYER JOIN LISTENER
         * =========================================================
         */

        Bukkit.getPluginManager().registerEvents(
                new PlayerJoinListener(
                        questManager
                ),
                this
        );
        // Mainland side of Morningbell: stamp on arrival, retired errands, the first goal's arrow.
        Bukkit.getPluginManager().registerEvents(
                new de.aetherion.quests.listener.GraduateLanding(this, questManager),
                this
        );



        /*
         * =========================================================
         * NPC RESTORE
         * =========================================================
         *
         * Der Restore wird um 40 Ticks (~2 Sekunden) verzögert.
         *
         * Grund:
         *
         * Mit nur 1 Tick Verzögerung sind Chunks in der Nähe
         * der gespeicherten NPC-Position teilweise noch nicht
         * vollständig geladen.
         *
         * 40 Ticks geben World/Chunk/Entity-Systemen Zeit,
         * vollständig zu laden, bevor vorhandene NPCs gesucht
         * werden.
         */

        // Restore after chunks settle. Decide dungeon-role late — Quests may enable before Dungeons.
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (isDungeonBackend()) {
                getLogger().info("Dungeon backend detected — skipping quest NPC restore.");
                return;
            }
            // one forge on the Mining Isle: the Forgehand's row goes before the cast is restored
            de.aetherion.quests.npc.ForgeMerge.retireForgehand(this);
            de.aetherion.quests.npc.RetiredNpcs.sweep(this);
            de.aetherion.quests.npc.LandingMerge.retireMaren(this);
            restoreQuestNpcs();
            if (npcEditor != null) {
                npcEditor.restore();
            }
        }, 100L);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (isDungeonBackend()) {
                return;
            }
            new QuestNPCSpawnService().ensureAllUnique();
            if (markerManager != null) {
                markerManager.refreshAll();
            }
        }, 200L);
        // again a little later: Mining moves Brann up in its own first seconds
        Bukkit.getScheduler().runTaskLater(this, () -> {
            de.aetherion.quests.npc.ForgeMerge.retireForgehand(this);
            de.aetherion.quests.npc.LandingMerge.retireMaren(this);
        }, 400L);
        // Origin island cast: seed the unplaced registry NPCs once, after restore + uniqueness sweep.
        islandCast = new de.aetherion.quests.isle.IsleCast(this);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!isDungeonBackend()) {
                islandCast.autoSeed();
                new de.aetherion.quests.isle.StraySwordSweep(this).start();
            }
        }, 260L);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (merchantChests != null) {
                merchantChests.restoreAll();
            }
            if (exploreChests != null) {
                exploreChests.restoreAll();
            }
        }, 50L);



        /*
         * =========================================================
         * ENABLED
         * =========================================================
         */

        getLogger().info(
                "AetherionQuests enabled!"
        );
        questAccess = new de.aetherion.quests.api.QuestProgressAccessImpl(this);
        de.aetherion.core.api.AetherServices.registerQuests(questAccess);
        // Talk bubbles for other plugins' NPCs (guest speakers, e.g. the island guide in AetherionGuilds).
        talkAccess = new de.aetherion.quests.api.TalkAccessImpl();
        de.aetherion.core.api.AetherServices.registerTalk(talkAccess);
        // Story stage + flags for other plugins (Hub bells/townsfolk, Items Chronicle).
        storyState = new de.aetherion.quests.story.StoryState(this);
        de.aetherion.core.api.AetherServices.registerStory(storyState);
        // Player language for other plugins (Items tooltips). Missing Quests = everyone English.
        langAccess = new de.aetherion.quests.lang.PlayerLangAccess();
        de.aetherion.core.api.AetherServices.registerLang(langAccess);
        // Act III: the exile cast (placement, desks, arrival pointer) — see story/ExileStory.
        Bukkit.getPluginManager().registerEvents(new de.aetherion.quests.story.ExileStory(this), this);
        // Isle errands: map-smart favours beside the quest log (never cancel a quest).
        de.aetherion.quests.isle.IsleErrands.start(this);
        de.aetherion.core.wipe.PlayerWipes.register("isle-errands", id -> {
            if (de.aetherion.quests.isle.IsleErrands.get() != null) {
                de.aetherion.quests.isle.IsleErrands.get().forget(id);
            }
        });
        // Round islewalk: the notice boards' daily jobs and the hidden chests of the main island's island.json
        // (the generator writes it into the world folder; no file, nothing happens).
        de.aetherion.quests.isle.BoardJobs.start(this);
        de.aetherion.quests.isle.NoticeBoards.start(this);
        de.aetherion.quests.isle.IslandChests.start(this);
        de.aetherion.core.wipe.PlayerWipes.register("notice-board", id -> {
            if (de.aetherion.quests.isle.BoardJobs.get() != null) {
                de.aetherion.quests.isle.BoardJobs.get().forget(id);
            }
        });
        de.aetherion.core.wipe.PlayerWipes.register("island-chests", id -> {
            if (de.aetherion.quests.isle.IslandChests.get() != null) {
                de.aetherion.quests.isle.IslandChests.get().forget(id);
            }
        });
        // The quest log (Journal › Journey › Quest log): every quest by area and strand.
        questLog = new de.aetherion.quests.ui.QuestLog(this);
        Bukkit.getPluginManager().registerEvents(questLog, this);
        // Story finds from boss kills — only when BossEngine is here (soft dependency).
        if (Bukkit.getPluginManager().getPlugin("BossEngine") != null) {
            Bukkit.getPluginManager().registerEvents(new de.aetherion.quests.story.LoreFindListener(), this);
        }

    }



    private boolean isDungeonBackend() {
        org.bukkit.plugin.Plugin dungeons = Bukkit.getPluginManager().getPlugin("AetherionDungeons");
        if (dungeons == null || !dungeons.isEnabled()) {
            return false;
        }
        // the Undercroft's server, and since 2026-12-17 the floors' own servers
        String role = dungeons.getConfig().getString("role", "hub");
        return "dungeon".equalsIgnoreCase(role) || "floor".equalsIgnoreCase(role);
    }
    private void restoreQuestNpcs() {
        new QuestNPCSpawnService().restoreAllNPCs();
        if (markerManager != null) {
            markerManager.refreshAll();
        }
        comfortLumberjackCamp();
        // Props of their own for NPCs at work: the Surveyor's table.
        if (npcProps == null) {
            npcProps = new de.aetherion.quests.npc.NpcProps(this);
            npcProps.start();
        }
        // A market stall of our own behind a trader (config npc-stalls; the gear trader by default).
        if (npcStalls == null) {
            npcStalls = new de.aetherion.quests.npc.NpcStalls(this);
            npcStalls.start();
        }
    }

    private de.aetherion.quests.npc.NpcProps npcProps;
    private de.aetherion.quests.npc.NpcStalls npcStalls;

    /** Lights + keeps hostiles off the forager camp. */
    private void comfortLumberjackCamp() {
        if (npcDataStorage == null) {
            return;
        }
        Location at = npcDataStorage.getSavedLocation("lumberjack");
        if (at == null || at.getWorld() == null) {
            return;
        }
        int placed = de.aetherion.quests.npc.NpcCampComfort.lightCamp(at, 18, 3, 8, 12);
        if (placed > 0) {
            getLogger().info("Lumberjack camp: placed " + placed + " soft lights.");
        }
    }



    @Override
    public void onDisable() {

        if (npcStalls != null) {
            npcStalls.stop();
            npcStalls = null;
        }
        if (npcProps != null) {
            npcProps.stop();
            npcProps = null;
        }

        if (de.aetherion.quests.isle.IsleErrands.get() != null) {
            de.aetherion.quests.isle.IsleErrands.get().stop();
        }
        if (de.aetherion.quests.isle.NoticeBoards.get() != null) {
            de.aetherion.quests.isle.NoticeBoards.get().stop();
        }
        if (de.aetherion.quests.isle.BoardJobs.get() != null) {
            de.aetherion.quests.isle.BoardJobs.get().stop();
        }
        if (de.aetherion.quests.isle.IslandChests.get() != null) {
            de.aetherion.quests.isle.IslandChests.get().stop();
        }
        if (questLog != null) {
            questLog.closeAll();
        }
        // Land any kit still mid-handoff before player data is flushed.
        de.aetherion.quests.reward.StarterKitCeremony.shutdown();
        // A stamp mid-scene files its reward immediately and clears its displays.
        de.aetherion.quests.ui.GraduationStamp.shutdown();

        // Talk bubbles / reply chips / emotes are client-only displays — clear them first.
        de.aetherion.quests.npc.LivingNpcAtmosphere.stopSocial();
        if (de.aetherion.quests.npc.LifeDirector.get() != null) {
            de.aetherion.quests.npc.LifeDirector.get().shutdown();
        }
        if (de.aetherion.quests.npc.LivingNpcLife.get() != null) {
            de.aetherion.quests.npc.LivingNpcLife.get().shutdown();
        }
        if (de.aetherion.quests.talk.HudCards.get() != null) {
            de.aetherion.quests.talk.HudCards.get().shutdown();
        }
        if (de.aetherion.quests.talk.TalkUx.get() != null) {
            de.aetherion.quests.talk.TalkUx.get().shutdown();
        }
        if (de.aetherion.quests.npc.NpcMemory.get() != null) {
            de.aetherion.quests.npc.NpcMemory.get().flush();
        }

        if (markerManager != null) {
            markerManager.shutdown();
        }

        if (questCompass != null) {
            questCompass.shutdown();
        }

        if (lumberjackHintParticles != null) {
            lumberjackHintParticles.shutdown();
        }

        QuestProgressDisplay.removeAll();

        if (merchantChests != null) {
            merchantChests.shutdown();
            merchantChests.save();
        }
        if (exploreChests != null) {
            exploreChests.shutdown();
            exploreChests.save();
        }

        if (playerQuestStorage != null) {
            playerQuestStorage.flush();
        }

        if (npcEditor != null) {
            npcEditor.disable();
        }

        if (questAccess != null) {
            de.aetherion.core.api.AetherServices.clearQuests(questAccess);
            questAccess = null;
        }
        if (talkAccess != null) {
            de.aetherion.core.api.AetherServices.clearTalk(talkAccess);
            talkAccess = null;
        }
        if (langAccess != null) {
            de.aetherion.core.api.AetherServices.clearLang(langAccess);
            langAccess = null;
        }
        if (storyState != null) {
            de.aetherion.core.api.AetherServices.clearStory(storyState);
            de.aetherion.quests.story.StoryState.clear(storyState);
            storyState = null;
        }
        de.aetherion.quests.talk.GuestSpeakers.clear();

        getLogger().info(
                "AetherionQuests disabled!"
        );

    }



    public static AetherionQuests getInstance() {

        return instance;

    }



    public QuestManager getQuestManager() {

        return questManager;

    }



    public de.aetherion.quests.isle.IsleCast getIslandCast() {
        return islandCast;
    }

    public NPCDataStorage getNpcDataStorage() {

        return npcDataStorage;

    }



    public PlayerQuestStorage getPlayerQuestStorage() {

        return playerQuestStorage;

    }



    public DialogManager getDialogManager() {

        return dialogManager;

    }


    public QuestFeedback getQuestFeedback() {

        return questFeedback;

    }


    public QuestMarkerManager getMarkerManager() {

        return markerManager;

    }


    private de.aetherion.quests.ui.QuestLog questLog;

    /** The quest log pages, or null before enable. */
    public de.aetherion.quests.ui.QuestLog getQuestLog() {
        return questLog;
    }


    public QuestCompass getQuestCompass() {

        return questCompass;

    }


    public MerchantChestService getMerchantChests() {
        return merchantChests;
    }

    public ExploreChestService getExploreChests() {
        return exploreChests;
    }


    public LivingNpcService getLivingNpcService() {
        return livingNpcService;
    }

    public de.aetherion.quests.editor.NpcEditor getNpcEditor() {
        return npcEditor;
    }


    public boolean despawnQuestNpc(String npcId) {
        return new QuestNPCSpawnService().unload(npcId);
    }


    public boolean despawnQuestNpcEntity(org.bukkit.entity.Entity entity) {
        return new QuestNPCSpawnService().despawnEntity(entity);
    }

}
