package de.aetherion.quests.quest;


import de.aetherion.items.skill.AetherSkill;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.ObjectiveType;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.reward.Reward;


public class QuestRegistry {


    public static void registerAll(
            QuestManager questManager
    ) {


        /*
         * =========================================================
         * QUEST 1
         * WELCOME ABOARD
         * =========================================================
         *
         * Egon on Anker Harbour pier.
         * Sends the player to the Forager (lumberjack) — TALK objective.
         * Wood delivery + starter kit happen on gather_wood / Egon turn-in.
         * =========================================================
         */

        Quest welcomeAboard =
                new Quest(
                        "welcome_aboard",
                        "Welcome Aboard",
                        "Talk to the Forager up the hill from Anker Harbour."
                );


        welcomeAboard.setServiceId(
                "egon"
        );


        welcomeAboard.addObjective(
                new Objective(
                        ObjectiveType.TALK,
                        "lumberjack",
                        1
                )
        );


        // Waypoint only — XP/complete fanfare live on gather_wood / Egon turn-in.


        questManager.registerQuest(
                welcomeAboard
        );



        /*
         * =========================================================
         * QUEST 2
         * Forge Coal
         * =========================================================
         *
         * NPC:
         *
         * Quartermaster
         *
         * Aufgabe:
         *
         * 20 Coal zu ihm bringen.
         *
         * Reward:
         *
         * Emerald Booster + Mines teleport unlock (no Homestead Marker).
         *
         * Ore Ridge teleport unlocks by walking there (Hub discover),
         * not on accept.
         *
         * =========================================================
         */

        Quest forgeCoal =
                new Quest(
                        "forge_coal",
                        "Forge Coal",
                        "Bring the Quartermaster 20 Coal from Ore Ridge."
                );


        /*
         * =========================================================
         * QUEST SERVICE
         * =========================================================
         *
         * Diese Quest gehört zum Quartermaster.
         */

        forgeCoal.setServiceId(
                "quartermaster"
        );


        /*
         * =========================================================
         * OBJECTIVE
         * =========================================================
         */

        forgeCoal.addObjective(
                new Objective(
                        ObjectiveType.DELIVER,
                        "COAL",
                        20
                )
        );


        /*
         * =========================================================
         * REWARD
         * =========================================================
         */

        forgeCoal.addReward(
                new Reward(
                        "Coins",
                        60
                )
        );

        forgeCoal.addReward(
                new Reward(
                        "Emerald Booster",
                        1
                )
        );

        forgeCoal.addReward(
                new Reward(
                        "spawn:mines",
                        1
                )
        );

        forgeCoal.addReward(
                new Reward(
                        "XP",
                        70
                )
        );


        questManager.registerQuest(
                forgeCoal
        );


        /*
         * =========================================================
         * FIRST SHIFT — Shabby Mine intro → Capital hub
         * =========================================================
         */

        Quest firstShift =
                new Quest(
                        "first_shift",
                        "First Shift",
                        "Gather sixteen ore in the Shabby Mine, then report back to the Shaft Foreman."
                );

        firstShift.setServiceId("foreman");
        firstShift.setTurnInNpcId("foreman");

        // 16 since the first-fifteen-minutes round (2026-11-29): one short shift, then the iron pick
        firstShift.addObjective(
                new Objective(
                        ObjectiveType.MINE,
                        "ANY_ORE",
                        16
                )
        );

        firstShift.addReward(new Reward("Coins", 80));
        firstShift.addReward(new Reward("XP", 90));
        // Iron chain (2026-11-29): iron ore needs Mining Power 24, both first picks have 14. The pay is the iron
        // for the Mining Pickaxe 2 (16 above + 16 below).
        firstShift.addReward(new Reward("IRON_INGOT", 32));

        questManager.registerQuest(firstShift);



        /*
         * =========================================================
         * HIDDEN BLUEPRINTS — retired (Surveyor is flavor / desk only)
         * =========================================================
         */

        /*
         * =========================================================
         * QUEST 3
         * FIRST HUNT
         * =========================================================
         *
         * Einfaches KILL-Objective.
         */

        Quest firstHunt =
                new Quest(
                        "first_hunt",
                        "First Hunt",
                        "Help clear the farm of a few animals."
                );


        firstHunt.setServiceId(
                "hunter"
        );


        firstHunt.addObjective(
                new Objective(
                        ObjectiveType.KILL,
                        "COW",
                        5
                )
        );
firstHunt.addReward(
                new Reward(
                        "Coins",
                        75
                )
        );


        firstHunt.addReward(
                new Reward(
                        "XP",
                        60
                )
        );


        questManager.registerQuest(
                firstHunt
        );



        /*
         * =========================================================
         * QUEST 4
         * GATHER WOOD  (harbour onboarding step 2)
         * =========================================================
         *
         * Forager teaches chop + gives Simple Axe on accept.
         * Deliver 10 oak logs back to Egon on the pier.
         * =========================================================
         */

        Quest gatherWood =
                new Quest(
                        "gather_wood",
                        "Egon's Timber Run",
                        "Fell oak with the Forager's axe (hit the trunk until it falls), then bring Egon 10 logs."
                );


        gatherWood.setServiceId(
                "lumberjack"
        );
        gatherWood.setTurnInNpcId(
                "egon"
        );


        gatherWood.addObjective(
                new Objective(
                        ObjectiveType.DELIVER,
                        "OAK_LOG",
                        10
                )
        );

        gatherWood.addReward(
                new Reward(
                        "Starter Gear No Axe",
                        1
                )
        );

        gatherWood.addReward(
                new Reward(
                        "Coins",
                        60
                )
        );


        gatherWood.addReward(
                new Reward(
                        "XP",
                        80
                )
        );

        // Act II starts at the Capital: the Teleports tab and the first camp come with the kit.
        gatherWood.addReward(
                new Reward(
                        "spawn:capital",
                        1
                )
        );


        questManager.registerQuest(
                gatherWood
        );



        /*
         * =========================================================
         * QUEST 5
         * FARM HAND
         * =========================================================
         *
         * Einfaches HARVEST-Objective.
         */

        Quest farmHand =
                new Quest(
                        "farm_hand",
                        "Farm Hand",
                        "Harvest wheat at the fields. Lark keeps his collection nearby."
                );


        farmHand.setServiceId(
                "farmer"
        );


        farmHand.addObjective(
                new Objective(
                        ObjectiveType.HARVEST,
                        "WHEAT",
                        48
                )
        );
        farmHand.addReward(
                new Reward(
                        "Coins",
                        50
                )
        );


        farmHand.addReward(
                new Reward(
                        "XP",
                        50
                )
        );


        questManager.registerQuest(
                farmHand
        );



        /*
         * =========================================================
         * QUEST 6
         * A SIMPLE CRAFT (Second Recipe)
         * =========================================================
         *
         * Egon already hands out the Simple Pickaxe with starter gear.
         * Craftsman teaches the next recipe: Mining Pickaxe (wrap + coal).
         */

        Quest simpleCraft =
                new Quest(
                        "a_simple_craft",
                        "Second Recipe",
                        "Open the §aRecipe Book§7 in your Journal (Recipes) and make a §fMining Pickaxe§7 — Simple Pickaxe in the middle, coal around it."
                );


        simpleCraft.setServiceId(
                "craftsman"
        );


        simpleCraft.addObjective(
                new Objective(
                        ObjectiveType.CRAFT,
                        "mining_pickaxe",
                        1
                )
        );
simpleCraft.addReward(
                new Reward(
                        "Coins",
                        80
                )
        );


        simpleCraft.addReward(
                new Reward(
                        "XP",
                        70
                )
        );


        questManager.registerQuest(
                simpleCraft
        );



        /*
         * =========================================================
         * QUEST 7
         * SHINY THINGS
         * =========================================================
         *
         * Einfaches MINE-Objective (ore break; inventory auto-pay has no pickup).
         */

        Quest shinyThings =
                new Quest(
                        "shiny_things",
                        "Shiny Things",
                        "Mine three diamonds."
                );


        shinyThings.setServiceId(
                "collector"
        );


        shinyThings.addObjective(
                new Objective(
                        ObjectiveType.MINE,
                        "DIAMOND",
                        3
                )
        );
shinyThings.addReward(
                new Reward(
                        "Coins",
                        100
                )
        );


        shinyThings.addReward(
                new Reward(
                        "XP",
                        90
                )
        );


        questManager.registerQuest(
                shinyThings
        );



        /*
         * =========================================================
         * QUEST 8
         * A GOOD CATCH
         * =========================================================
         *
         * Einfaches FISH-Objective.
         */

        Quest goodCatch =
                new Quest(
                        "a_good_catch",
                        "A Good Catch",
                        "Catch five fish."
                );


        goodCatch.setServiceId(
                "fisher"
        );
        goodCatch.setTurnInNpcId("fisher");


        goodCatch.addObjective(
                new Objective(
                        ObjectiveType.FISH,
                        "ANY",
                        5
                )
        );
goodCatch.addReward(
                new Reward(
                        "Coins",
                        70
                )
        );


        goodCatch.addReward(
                new Reward(
                        "XP",
                        65
                )
        );

        goodCatch.addReward(
                new Reward(
                        "RAW_COD",
                        10
                )
        );


        questManager.registerQuest(
                goodCatch
        );


        /*
         * =========================================================
         * DOCK PASS — Fishmonger gate → Tackle lesson
         * =========================================================
         */

        Quest dockPass =
                new Quest(
                        "dock_pass",
                        "Dock Pass",
                        "Get a shop pass from Tackle on the dock, then return to the Fishmonger."
                );

        dockPass.setServiceId("");
        dockPass.setTurnInNpcId("");

        dockPass.addObjective(
                new Objective(
                        ObjectiveType.DELIVER,
                        "dock_shop_pass",
                        1
                )
        );

        dockPass.addReward(new Reward("Coins", 40));
        dockPass.addReward(new Reward("XP", 45));

        questManager.registerQuest(dockPass);


        /*
         * =========================================================
         * QUEST 9
         * OPEN UP
         * =========================================================
         *
         * Einfaches USE-Objective.
         */

        Quest openUp =
                new Quest(
                        "open_up",
                        "Open Up",
                        "Open the merchant's sample chest."
                );


        openUp.setServiceId(
                "merchant"
        );


        openUp.addObjective(
                new Objective(
                        ObjectiveType.USE,
                        "MERCHANT_CHEST",
                        1
                )
        );
openUp.addReward(
                new Reward(
                        "Coins",
                        40
                )
        );


        openUp.addReward(
                new Reward(
                        "XP",
                        45
                )
        );


        questManager.registerQuest(
                openUp
        );


        /*
         * =========================================================
         * QUEST 9b
         * POCKET ZOO
         * =========================================================
         *
         * NPC: Lark
         * Catch any pet, then turn in for rare spheres.
         */

        Quest pocketZoo =
                new Quest(
                        "pocket_zoo",
                        "First Wild Catch",
                        "Catch a wild pet out on the island (Journal › Character › Pets shows who lives where), talk to Lark, then equip it."
                );

        pocketZoo.setServiceId(
                "lark"
        );

        pocketZoo.addObjective(
                new Objective(
                        ObjectiveType.CATCH,
                        "ANY",
                        1
                )
        );
        pocketZoo.addObjective(
                new Objective(
                        ObjectiveType.USE,
                        "AETHERION_PET_MENU",
                        1
                )
        );
        pocketZoo.addObjective(
                new Objective(
                        ObjectiveType.USE,
                        "AETHER_PET",
                        1
                )
        );

        pocketZoo.addReward(
                new Reward(
                        "Rare Catch Sphere",
                        16
                )
        );

        pocketZoo.addReward(
                new Reward(
                        "Coins",
                        80
                )
        );

        pocketZoo.addReward(
                new Reward(
                        "XP",
                        75
                )
        );

        questManager.registerQuest(
                pocketZoo
        );



        /*
         * Old boss-hunt quests (those_sounds, poultry_problem, troll_toll, ink_contract,
         * ash_and_arrows, walking_mountain, the_veil, T2 amt hunts) removed — bosses stay
         * free for the lullaby story line. Kept below: border_rites + closed_road (Pathwarden).
         */

        /*
         * Teaching NPCs — short lessons with dry humor.
         */
        Quest lessonSteel = new Quest(
                "lesson_steel",
                "Lesson: Steel",
                "Sergeant Vex wants ten Borderlands hostiles dealt with. Permanently."
        );
        lessonSteel.setServiceId("vex");
        lessonSteel.addObjective(new Objective(ObjectiveType.KILL, "BORDERLANDS", 10));
        lessonSteel.addReward(new Reward("Coins", 120));
        lessonSteel.addReward(new Reward("XP", 100));
        questManager.registerQuest(lessonSteel);

        Quest lessonBoost = new Quest(
                "lesson_boost",
                "Lesson: Boost",
                "Temper wants one booster socketed into your gear at the Anvil (at his forge or in your Journal)."
        );
        lessonBoost.setServiceId("booster_tutor");
        lessonBoost.addObjective(new Objective(ObjectiveType.USE, "APPLY_BOOSTER", 1));
        lessonBoost.addReward(new Reward("Coins", 100));
        lessonBoost.addReward(new Reward("XP", 80));
        lessonBoost.addReward(new Reward("spawn:mines", 1));
        questManager.registerQuest(lessonBoost);

        Quest borderRites = new Quest(
                "border_rites",
                "Border Rites",
                "The Rite Warden wants you to ignite one Borderlands spirit at the powder altar."
        );
        borderRites.setServiceId("rite_keeper");
        borderRites.addObjective(new Objective(ObjectiveType.USE, "BORDERLANDS_RITE", 1));
        borderRites.addReward(new Reward("Coins", 140));
        borderRites.addReward(new Reward("XP", 100));
        questManager.registerQuest(borderRites);

        Quest lessonManager = new Quest(
                "lesson_manager",
                "Your First Talent",
                "Miss Ledger wants one talent in a talent slot and your Codex opened. Journal › Character › Skills."
        );
        lessonManager.setServiceId("ledger");
        lessonManager.addObjective(new Objective(ObjectiveType.USE, "AETHER_SKILL", 1));
        lessonManager.addObjective(new Objective(ObjectiveType.USE, de.aetherion.quests.tutorial.OrientationWatch.CODEX, 1));
        lessonManager.addReward(new Reward("Coins", 90));
        lessonManager.addReward(new Reward("XP", 80));
        questManager.registerQuest(lessonManager);

        // Orientation Act III — combat beat, reserved for the combat elevate (TODO(combat-sat) in CombatTeach).
        de.aetherion.quests.tutorial.CombatTeach.register(questManager);

        Quest lessonBones = new Quest(
                "lesson_bones",
                "Lesson: Dungeons",
                "Rook wants ten bones. Call it dungeon homework without the dungeon."
        );
        lessonBones.setServiceId("rook");
        lessonBones.addObjective(new Objective(ObjectiveType.DELIVER, "BONE", 10));
        lessonBones.addReward(new Reward("Coins", 110));
        lessonBones.addReward(new Reward("XP", 90));
        questManager.registerQuest(lessonBones);

        /*
         * World NPCs — flavor that fits the map.
         */
        registerBossHunt(
                questManager,
                "closed_road",
                "Closed Road",
                "The Pathwarden is the roadblock. Move him. Or become a new landmark.",
                "gate_warden",
                "pathwarden",
                1800,
                1400,
                ""
        );

        Quest sidewalkSurvey = new Quest(
                "sidewalk_survey",
                "Sidewalk Survey",
                "The Bench Cynic needs eight rotten flesh for 'research'. Don't ask."
        );
        sidewalkSurvey.setServiceId("bench_cynic");
        sidewalkSurvey.addObjective(new Objective(ObjectiveType.DELIVER, "ROTTEN_FLESH", 8));
        sidewalkSurvey.addReward(new Reward("Coins", 80));
        sidewalkSurvey.addReward(new Reward("XP", 70));
        questManager.registerQuest(sidewalkSurvey);

        Quest gravelAmbition = new Quest(
                "gravel_ambition",
                "Gravel Ambition",
                "Dust wants thirty cobblestone. The map can wait. The road cannot."
        );
        gravelAmbition.setServiceId("dust");
        gravelAmbition.addObjective(new Objective(ObjectiveType.DELIVER, "COBBLESTONE", 30));
        gravelAmbition.addReward(new Reward("Coins", 100));
        gravelAmbition.addReward(new Reward("XP", 80));
        questManager.registerQuest(gravelAmbition);

        /*
         * Plugin-tied quests — AetherionItems / Aethermobs.
         */
        Quest pantryRun = new Quest(
                "pantry_run",
                "Pantry Run",
                "Larder wants three Compressed Wheat. Compress farm wheat, then deliver."
        );
        pantryRun.setServiceId("larder");
        pantryRun.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_wheat", 3));
        pantryRun.addReward(new Reward("Random Booster", 1));
        pantryRun.addReward(new Reward("Coins", 120));
        pantryRun.addReward(new Reward("XP", 100));
        questManager.registerQuest(pantryRun);

        Quest pigInAPoke = new Quest(
                "pig_in_a_poke",
                "Pig in a Poke",
                "Pet Scout wants proof you can catch. Bag a wild pig with a Catch Sphere."
        );
        pigInAPoke.setServiceId("pet_scout");
        pigInAPoke.addObjective(new Objective(ObjectiveType.CATCH, "pig", 1));
        pigInAPoke.addReward(new Reward("Rare Catch Sphere", 8));
        pigInAPoke.addReward(new Reward("Coins", 90));
        pigInAPoke.addReward(new Reward("XP", 85));
        questManager.registerQuest(pigInAPoke);

        /*
         * Skill-gated world loops — compress / catch / account progression.
         */
        Quest coalAudit = new Quest(
                "coal_audit",
                "Coal Audit",
                "The Assayer wants three Compressed Coal. Bring receipts, not excuses."
        );
        coalAudit.setServiceId("ore_ledger");
        coalAudit.requireCategory(AetherSkill.Category.MINING, 8);
        coalAudit.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_coal", 3)); // five until the strand round (r5, A3)
        coalAudit.addReward(new Reward("Random Booster", 1));
        coalAudit.addReward(new Reward("Coins", 160));
        coalAudit.addReward(new Reward("XP", 120));
        questManager.registerQuest(coalAudit);

        Quest stumpCensus = new Quest(
                "stump_census",
                "Stump Census",
                "Timber Clerk needs five Compressed Oak Logs. Trees that paid taxes."
        );
        stumpCensus.setServiceId("timber_clerk");
        stumpCensus.requireCategory(AetherSkill.Category.FORAGING, 8);
        stumpCensus.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_oak_log", 5));
        stumpCensus.addReward(new Reward("Random Booster", 1));
        stumpCensus.addReward(new Reward("Coins", 160));
        stumpCensus.addReward(new Reward("XP", 120));
        questManager.registerQuest(stumpCensus);

        Quest canopySample = new Quest(
                "canopy_sample",
                "Canopy Sample",
                "Canopy Clerk wants one Compressed Oak, Birch, and Spruce. Isle wood only counts as proof."
        );
        canopySample.setServiceId("canopy_clerk");
        canopySample.requireCategory(AetherSkill.Category.FORAGING, 5);
        canopySample.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_oak_log", 1));
        canopySample.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_birch_log", 1));
        canopySample.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_spruce_log", 1));
        canopySample.addReward(new Reward("Random Booster", 1));
        canopySample.addReward(new Reward("Coins", 400));
        canopySample.addReward(new Reward("XP", 250));
        questManager.registerQuest(canopySample);

        Quest scaleSample = new Quest(
                "scale_sample",
                "Scale Sample",
                "Dock Scaler wants three Compressed Cod. The clipboard is already wet."
        );
        scaleSample.setServiceId("dock_scaler");
        scaleSample.requireCategory(AetherSkill.Category.FISHING, 10);
        scaleSample.addObjective(new Objective(ObjectiveType.DELIVER, "compressed_cod", 3));
        scaleSample.addReward(new Reward("Random Booster", 1));
        scaleSample.addReward(new Reward("Coins", 180));
        scaleSample.addReward(new Reward("XP", 130));
        questManager.registerQuest(scaleSample);

        Quest bovineBrief = new Quest(
                "bovine_brief",
                "Bovine Brief",
                "Sphere Proctor wants a cow in a sphere. Not milk. Not steak. Custody."
        );
        bovineBrief.setServiceId("sphere_proctor");
        bovineBrief.requireAccountLevel(5);
        bovineBrief.addObjective(new Objective(ObjectiveType.CATCH, "cow", 1));
        bovineBrief.addReward(new Reward("Rare Catch Sphere", 10));
        bovineBrief.addReward(new Reward("Coins", 140));
        bovineBrief.addReward(new Reward("XP", 110));
        questManager.registerQuest(bovineBrief);

        Quest guildBrick = new Quest(
                "guild_brick",
                "Guild Brick",
                "Quarry Broker trades one Compacted Cobblestone for club-adjacent respect."
        );
        guildBrick.setServiceId("quarry_broker");
        guildBrick.requireAccountLevel(20);
        guildBrick.addObjective(new Objective(ObjectiveType.DELIVER, "compacted_cobblestone", 1));
        guildBrick.addReward(new Reward("Random Booster", 2));
        guildBrick.addReward(new Reward("Coins", 280));
        guildBrick.addReward(new Reward("XP", 200));
        questManager.registerQuest(guildBrick);

        /*
         * Progression P6 (design §4.4): one teaching quest per Signature. Mid-game (domain 20+), at the
         * skill-world loop NPC of that domain. Each asks for one hand-earned isle find and says which
         * neighbour ladder takes it at T4/T5. The payout beats the find's NPC price.
         */
        registerSignatureLesson(questManager, "signature_crystal", "Edge Work",
                "The Assayer wants one Crystal Find, cracked by hand. Foragers hone T4 axes on them; farmers grind them into T5 soil.",
                "ore_ledger", AetherSkill.Category.MINING, "crystal_find");
        registerSignatureLesson(questManager, "signature_heartwood", "Grain of Truth",
                "Timber Clerk wants one Elderbark Heartwood. Miners haft T4 picks with it; fighters wrap T4 hilts in its dark cousin.",
                "timber_clerk", AetherSkill.Category.FORAGING, "isle_heartwood_oak");
        registerSignatureLesson(questManager, "signature_prize", "Blue Ribbon",
                "Larder wants one Prize Crop. Anglers bait T4 lines with them; miners eat them at T5.",
                "larder", AetherSkill.Category.FARMING, "prize_crop");
        registerSignatureLesson(questManager, "signature_trophy", "Wall Mount",
                "Dock Scaler wants one Trophy Fish. Farmers feed T4 soil with fish meal; T5 fighters line their plate with scales.",
                "dock_scaler", AetherSkill.Category.FISHING, "fish_trophy");

    }

    private static void registerSignatureLesson(
            QuestManager questManager,
            String id,
            String title,
            String description,
            String serviceId,
            AetherSkill.Category category,
            String signatureId
    ) {
        Quest quest = new Quest(id, title, description);
        quest.setServiceId(serviceId);
        quest.requireCategory(category, 20);
        quest.addObjective(new Objective(ObjectiveType.DELIVER, signatureId, 1));
        quest.addReward(new Reward("Random Booster", 1));
        quest.addReward(new Reward("Coins", 1200));
        quest.addReward(new Reward("XP", 500));
        questManager.registerQuest(quest);
    }


    private static void registerBossHunt(
            QuestManager questManager,
            String id,
            String title,
            String description,
            String serviceId,
            String bossId,
            int xp,
            int coins,
            String spawnId
    ) {
        Quest quest = new Quest(id, title, description);
        quest.setServiceId(serviceId);
        quest.addObjective(new Objective(ObjectiveType.KILL, bossId, 1));
        quest.addReward(new Reward("Random Booster", 2));
        quest.addReward(new Reward("Coins", coins));
        quest.addReward(new Reward("XP", xp));
        if (spawnId != null && !spawnId.isBlank()) {
            quest.addReward(new Reward("Spawn: " + spawnId, 1));
        }
        questManager.registerQuest(quest);
    }

    private static void registerT2BossHunt(
            QuestManager questManager,
            String id,
            String title,
            String description,
            String serviceId,
            String bossId,
            int xp,
            int coins,
            String spawnId
    ) {
        Quest quest = new Quest(id, title, description);
        quest.setServiceId(serviceId);
        quest.addObjective(new Objective(ObjectiveType.KILL, bossId, 1));
        quest.addReward(new Reward("Compacted Diamond Block", 2));
        quest.addReward(new Reward("Coins", coins));
        quest.addReward(new Reward("XP", xp));
        if (spawnId != null && !spawnId.isBlank()) {
            quest.addReward(new Reward("Spawn: " + spawnId, 1));
        }
        questManager.registerQuest(quest);
    }

}