package de.aetherion.quests.ui;


import de.aetherion.bossengine.BossEngine;
import de.aetherion.bossengine.api.BossEngineAPI;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.data.NPCDataStorage;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.model.Objective;
import de.aetherion.quests.model.ObjectiveType;
import de.aetherion.quests.model.Quest;
import de.aetherion.quests.model.QuestState;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;


public class QuestCompass {


    private static final String[] ARROWS = {
            "↑", "↗", "→", "↘", "↓", "↙", "←", "↖"
    };

    private static final double ARRIVED_DISTANCE = 4.0;

    private final AetherionQuests plugin;
    private final QuestManager questManager;
    private BukkitTask task;


    public QuestCompass(AetherionQuests plugin, QuestManager questManager) {
        this.plugin = plugin;
        this.questManager = questManager;
    }


    public void start() {
        if (task != null) {
            task.cancel();
        }

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }


    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }


    public String arrow(Player player) {
        CompassData data = data(player);
        return data == null ? "" : data.arrow();
    }


    public String distance(Player player) {
        CompassData data = data(player);
        return data == null ? "" : data.distanceText();
    }


    public String line(Player player) {
        CompassData data = data(player);
        if (data == null) {
            return "";
        }
        if (data.arrived()) {
            return "§a" + data.arrow();
        }
        if (data.otherWorld()) {
            return "§7" + data.arrow();
        }
        return "§e" + data.arrow() + " §f" + data.distanceText();
    }


    public String targetName(Player player) {
        Quest quest = tracked(player);
        if (quest == null) {
            return "";
        }
        if (QuestHint.routedViaLift(player, questTarget(player))) {
            return de.aetherion.quests.lang.LangPack.say(player, "exile.door.lift", "The King's Lift");
        }

        QuestState state = questManager.getQuestState(player, quest);
        if (state == QuestState.ACTIVE) {
            String bossId = incompleteBossId(player, quest);
            if (bossId != null) {
                BossEngineAPI api = bosses();
                if (api != null) {
                    String name = api.displayName(bossId);
                    if (name != null && !name.isBlank()) {
                        return name;
                    }
                }
                return bossId;
            }
            if (needsMerchantChest(player, quest)) {
                return "Sample Chest";
            }
            if ("forge_coal".equalsIgnoreCase(quest.getId())) {
                return "Shabby Mine · coal";
            }
            if ("dock_pass".equalsIgnoreCase(quest.getId())) {
                return "Tackle";
            }
            if ("first_shift".equalsIgnoreCase(quest.getId())) {
                return shiftMining(player, quest) ? "Shabby Mine · ore" : "Shaft Foreman · Mine";
            }
            if ("pocket_zoo".equalsIgnoreCase(quest.getId())) {
                int catchProgress = questManager.getProgress(player, quest.getId(), "ANY");
                if (catchProgress >= 1) {
                    return "Lark";
                }
            }
            if ("border_rites".equalsIgnoreCase(quest.getId())
                    && QuestProgressDisplay.hasBorderlandsSpiritVial(player)) {
                return "Altar";
            }
            if ("lesson_steel".equalsIgnoreCase(quest.getId())) {
                return de.aetherion.quests.lang.LangPack.ui(player, "strand.place.steel_field", "Borderlands · near Vex's gate");
            }
            MountChainHint strand = strandHint(player);
            if (strand != null && strand.at() != null) {
                return de.aetherion.core.api.JournalText.t(strand.label());
            }
            return "";
        }

        if (state == QuestState.READY) {
            if (quest.hasTurnInNpc()) {
                QuestNPC turnIn = QuestNPCRegistry.getNPC(quest.getTurnInNpcId());
                if (turnIn != null && turnIn.getName() != null && !turnIn.getName().isBlank()) {
                    return turnIn.getName();
                }
            }
            QuestNPC npc = QuestNPCRegistry.findForQuest(quest);
            if (npc != null && npc.getName() != null && !npc.getName().isBlank()) {
                return npc.getName();
            }
        }

        return quest.getTitle();
    }


    public String questTitle(Player player) {
        Quest quest = tracked(player);
        return quest == null ? "" : quest.getTitle();
    }


    /** Where the arrow points: the quest's target, or the lift's arch while that target is above the exile quay. */
    public Location targetLocation(Player player) {
        return QuestHint.viaLift(player, questTarget(player));
    }

    private Location questTarget(Player player) {
        if (player == null) {
            return null;
        }

        Quest quest = tracked(player);
        if (quest == null) {
            return null;
        }

        QuestState state = questManager.getQuestState(player, quest);

        // Turn-in: point at turn-in NPC when set, else quest giver.
        if (state == QuestState.READY) {
            if (quest.hasTurnInNpc()) {
                Location turnIn = npcLocation(QuestNPCRegistry.getNPC(quest.getTurnInNpcId()));
                if (turnIn != null) {
                    return turnIn;
                }
            }
            return npcLocation(QuestNPCRegistry.findForQuest(quest));
        }

        if (state != QuestState.ACTIVE) {
            return null;
        }

        // The Exile's bosses: keeper, door, circle, site (ExileRoad), before the quest's own waypoint.
        try {
            Location exile = de.aetherion.quests.story.ExileRoad.target(player, questManager, quest);
            if (exile != null) {
                return exile;
            }
        } catch (LinkageError | RuntimeException ignored) {
            // an older Items or Core jar: the waypoint below
        }

        // TALK objectives → point at the target NPC.
        Location talkTarget = talkTargetLocation(quest);
        if (talkTarget != null) {
            return talkTarget;
        }

        // Explicit quest waypoint (optional).
        if (quest.hasWaypoint()) {
            org.bukkit.World world = Bukkit.getWorld(quest.getTargetWorld());
            if (world != null) {
                return new Location(world, quest.getTargetX(), quest.getTargetY(), quest.getTargetZ());
            }
        }

        // Boss hunts → live boss position.
        Location hunt = huntLocation(player, quest);
        if (hunt != null) {
            return hunt;
        }

        // Merchant sample chest → actual chest block.
        Location chest = merchantChestLocation(player, quest);
        if (chest != null) {
            return chest;
        }

        // Activity quests (fish, forage, mine, craft, cows, …) have no pin —
        // except coal run: the way into the mine, like First Shift's.
        if ("forge_coal".equalsIgnoreCase(quest.getId())) {
            Location ore = de.aetherion.quests.listener.MineWay.target(player);
            if (ore != null) {
                return ore;
            }
        }

        // Dock Pass: get the slip from Tackle first (READY already pins Fishmonger).
        if ("dock_pass".equalsIgnoreCase(quest.getId())) {
            Location tackle = npcLocation(QuestNPCRegistry.getNPC("fisher"));
            if (tackle != null) {
                return tackle;
            }
        }

        // First Shift: while ore is still missing the way into the mine (its mouth, then the ore hall under the
        // rock; 2026-11-30, Robb: the arrow pointed at an NPC while you were supposed to mine), else the Foreman.
        if ("first_shift".equalsIgnoreCase(quest.getId())) {
            if (shiftMining(player, quest)) {
                Location ore = de.aetherion.quests.listener.MineWay.target(player);
                if (ore != null) {
                    return ore;
                }
                if (de.aetherion.quests.listener.MineWay.inMine(player)) {
                    // in the mine the ore is theirs to find: no arrow at all (Robb 2026-12-05)
                    return null;
                }
            }
            Location foreman = npcLocation(QuestNPCRegistry.getNPC("foreman"));
            if (foreman != null) {
                return foreman;
            }
            Location mines = hubSpawnLocation("mines");
            if (mines != null) {
                return mines;
            }
        }

        // Pocket Zoo: after the catch (and while equipping), pin Lark so the bar arrow finds him.
        if ("pocket_zoo".equalsIgnoreCase(quest.getId())) {
            int catchProgress = questManager.getProgress(player, quest.getId(), "ANY");
            if (catchProgress >= 1) {
                Location lark = npcLocation(QuestNPCRegistry.getNPC("lark"));
                if (lark != null) {
                    return lark;
                }
            }
        }

        // Border Rites: only after the spirit vial — pin the powder altar (boss spawn).
        if ("border_rites".equalsIgnoreCase(quest.getId())
                && QuestProgressDisplay.hasBorderlandsSpiritVial(player)) {
            Location altar = borderlandsAltarLocation();
            if (altar != null) {
                return altar;
            }
        }

        // Vex's steel lesson: the T1 field a few steps past his gate, where the ten kills are (skill strands, B1).
        if ("lesson_steel".equalsIgnoreCase(quest.getId())) {
            Location field = QuestHint.spotLocation("steel_field");
            if (field != null) {
                return field;
            }
        }

        // A held quest without a target of its own lends the arrow to the skill strand (design 3.3, layer 2):
        // border_rites without a spirit points at the field where spirits drop, coal_audit at the coal, ...
        MountChainHint strand = strandHint(player);
        return strand == null ? null : strand.at();
    }

    private record MountChainHint(String label, Location at) {
    }

    private MountChainHint strandHint(Player player) {
        try {
            de.aetherion.quests.listener.MountChain.ThreadHint hint =
                    de.aetherion.quests.listener.Strands.hint(player, questManager);
            if (hint == null) {
                return null;
            }
            return new MountChainHint(hint.label(), QuestHint.locate(player, hint.target()));
        } catch (RuntimeException | LinkageError ex) {
            return null;
        }
    }

    /** The first shift still wants ore (its MINE objective is not full yet). */
    private boolean shiftMining(Player player, Quest quest) {
        for (Objective objective : quest.getObjectives()) {
            if (objective == null || objective.getType() != ObjectiveType.MINE) {
                continue;
            }
            int required = Math.max(1, objective.getAmount());
            if (questManager.getProgress(player, quest.getId(), objective.getTarget()) < required) {
                return true;
            }
        }
        return false;
    }

    private static Location borderlandsAltarLocation() {
        try {
            org.bukkit.World world = Bukkit.getWorld(
                    de.aetherion.items.world.BorderlandsRiteService.ALTAR_WORLD);
            if (world == null) {
                return null;
            }
            return new Location(
                    world,
                    de.aetherion.items.world.BorderlandsRiteService.ALTAR_X,
                    de.aetherion.items.world.BorderlandsRiteService.ALTAR_Y,
                    de.aetherion.items.world.BorderlandsRiteService.ALTAR_Z
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Location hubSpawnLocation(String id) {
        de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
        return hub == null ? null : hub.location(id);
    }


    private Location talkTargetLocation(Quest quest) {
        if (quest == null) {
            return null;
        }
        for (Objective objective : quest.getObjectives()) {
            if (objective == null || objective.getType() != ObjectiveType.TALK) {
                continue;
            }
            String target = objective.getTarget();
            if (target == null || target.isBlank()) {
                continue;
            }
            Location at = npcLocation(QuestNPCRegistry.getNPC(target));
            if (at != null) {
                return at;
            }
        }
        return null;
    }

    /**
     * The quest the arrow follows: the one the HUD card shows ({@link QuestPlace#shown}), so a quest of another world
     * (the main island's while the player is down in the Lullveins or the Deep) leads nowhere here.
     */
    private Quest tracked(Player player) {
        return QuestPlace.shown(player, questManager);
    }

    /** The quest the arrow and the HUD card follow here, or null. */
    public Quest shownQuest(Player player) {
        return tracked(player);
    }


    private void tick() {
        boolean debug = plugin.getConfig().getBoolean("debug.targets", false);
        HintTrail.begin();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location target = targetLocation(player);

            if (target != null) {
                player.setCompassTarget(target);
                HintTrail.lead(player, target, "quest");
            }
            if (debug) {
                // staging: what the radar would draw, logged when it changes (TargetDebug)
                de.aetherion.core.api.QuestProgressAccess access = de.aetherion.core.api.AetherServices.quests();
                if (access != null) {
                    access.questTarget(player);
                }
            }
            // Bossbar is independent of a map pin (collect/kill quests have no target).
            QuestProgressDisplay.showProgress(player, questManager);
        }

        QuestHint.tickAll(questManager);
        // An island errand taken up after the quest leads (round islelife: errands behave like quests): the compass and
        // the ground arrows go to its next spot; the quest's own card keeps its own arrow. Asked last, so it wins.
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location errand = de.aetherion.quests.isle.IsleErrands.leadTarget(player);
            if (errand != null) {
                player.setCompassTarget(errand);
                HintTrail.lead(player, errand, "errand");
            }
        }
        HintTrail.end();
    }


    private CompassData data(Player player) {
        Location target = targetLocation(player);
        if (player == null || target == null || player.getLocation().getWorld() == null) {
            return null;
        }

        Location from = player.getLocation();

        if (target.getWorld() == null || !from.getWorld().equals(target.getWorld())) {
            return new CompassData("◆", "", true, false);
        }

        double dx = target.getX() - from.getX();
        double dz = target.getZ() - from.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);

        if (distance <= ARRIVED_DISTANCE) {
            return new CompassData("●", "0m", false, true);
        }

        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double diff = targetYaw - from.getYaw();

        while (diff < -180.0) {
            diff += 360.0;
        }
        while (diff > 180.0) {
            diff -= 360.0;
        }

        int index = (int) Math.round(diff / 45.0);
        if (index < 0) {
            index += 8;
        }
        if (index >= 8) {
            index = 0;
        }

        return new CompassData(ARROWS[index], formatDistance(distance), false, false);
    }


    private Location huntLocation(Player player, Quest quest) {
        String bossId = incompleteBossId(player, quest);
        if (bossId == null) {
            return null;
        }
        BossEngineAPI api = bosses();
        if (api == null) {
            return null;
        }
        // A live boss first; then where it is summoned now (Pathwarden: the Colosseum, T1: the Borderlands altar).
        // The template's old spawner home pointed the Closed Road hunt at the hub.
        Location live = liveBoss(api, bossId, player.getLocation());
        if (live != null) {
            return live;
        }
        Location summon = summonSpot(bossId);
        if (summon != null) {
            return summon;
        }
        return api.locate(bossId, player.getLocation());
    }

    private static Location liveBoss(BossEngineAPI api, String bossId, Location from) {
        Location best = null;
        double bestDistance = Double.MAX_VALUE;
        for (de.aetherion.bossengine.instance.BossInstance instance : api.getActiveBosses()) {
            if (instance == null || instance.getTemplate() == null
                    || !bossId.equalsIgnoreCase(instance.getTemplate().getId())) {
                continue;
            }
            org.bukkit.entity.LivingEntity body = instance.getEntity();
            if (body == null || !body.isValid() || body.isDead()) {
                continue;
            }
            Location at = body.getLocation();
            double distance = from != null && from.getWorld() != null && from.getWorld().equals(at.getWorld())
                    ? from.distanceSquared(at)
                    : Double.MAX_VALUE / 2.0d;
            if (best == null || distance < bestDistance) {
                best = at;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static Location summonSpot(String bossId) {
        try {
            if (de.aetherion.items.world.BorderlandsRiteService.isCryptBoss(bossId)) {
                org.bukkit.World world = Bukkit.getWorld(de.aetherion.items.world.ColosseumArena.WORLD);
                return world == null ? null : de.aetherion.items.world.ColosseumArena.pad(world);
            }
            if (de.aetherion.items.world.BorderlandsRiteService.isRiteBoss(bossId)) {
                return borderlandsAltarLocation();
            }
        } catch (Throwable ignored) {
            // Items missing or older: fall back to BossEngine's own idea of home.
        }
        return null;
    }


    private String incompleteBossId(Player player, Quest quest) {
        BossEngineAPI api = bosses();
        if (api == null || quest == null) {
            return null;
        }
        for (Objective objective : quest.getObjectives()) {
            if (objective == null || objective.getType() != ObjectiveType.KILL) {
                continue;
            }
            String target = objective.getTarget();
            if (target == null || !api.isKnownBoss(target)) {
                continue;
            }
            int required = Math.max(1, objective.getAmount());
            int progress = questManager.getProgress(player, quest.getId(), target);
            if (progress < required) {
                return target;
            }
        }
        return null;
    }


    private Location merchantChestLocation(Player player, Quest quest) {
        if (!needsMerchantChest(player, quest)) {
            return null;
        }
        de.aetherion.quests.chest.MerchantChestService chests = plugin.getMerchantChests();
        if (chests == null) {
            return null;
        }
        return chests.nearestLocation(player.getLocation());
    }

    private boolean needsMerchantChest(Player player, Quest quest) {
        if (player == null || quest == null) {
            return false;
        }
        for (Objective objective : quest.getObjectives()) {
            if (objective == null || objective.getType() != ObjectiveType.USE) {
                continue;
            }
            String target = objective.getTarget();
            if (target == null || !target.equalsIgnoreCase("MERCHANT_CHEST")) {
                continue;
            }
            int required = Math.max(1, objective.getAmount());
            int progress = questManager.getProgress(player, quest.getId(), target);
            if (progress < required) {
                return true;
            }
        }
        return false;
    }


    private static BossEngineAPI bosses() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("BossEngine");
        if (plugin == null || !plugin.isEnabled()) {
            return null;
        }
        return BossEngine.getAPI();
    }


    /** Live entity spot, else the saved spot (HUD radar). */
    public Location locationOf(QuestNPC npc) {
        return npcLocation(npc);
    }

    private Location npcLocation(QuestNPC npc) {
        if (npc == null) {
            return null;
        }

        // A living NPC (FancyNpcs, a packet NPC: no Bukkit entity behind its id) walks its day, sits and sleeps: the
        // arrow follows where it is now, not where npcs.yml has it (round islelife: led to Temper's bed at night).
        if (de.aetherion.quests.npc.LivingNpcService.isLiving(npc.getId())) {
            Location live = de.aetherion.quests.npc.NpcPresence.locate(npc.getId());
            if (live != null && live.getWorld() != null) {
                return live;
            }
        }

        if (npc.getEntityId() != null) {
            Entity entity = Bukkit.getEntity(npc.getEntityId());
            if (entity != null && entity.isValid() && !entity.isDead()) {
                return entity.getLocation();
            }
        }

        NPCDataStorage storage = plugin.getNpcDataStorage();
        if (storage == null) {
            return null;
        }

        return storage.getSavedLocation(npc.getId());
    }


    private static String formatDistance(double distance) {
        if (distance >= 1000) {
            return String.format(Locale.US, "%.1fkm", distance / 1000.0);
        }
        return Math.round(distance) + "m";
    }


    private record CompassData(
            String arrow,
            String distanceText,
            boolean otherWorld,
            boolean arrived
    ) {
    }

}
