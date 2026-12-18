package de.aetherion.quests.ui;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BarSync;
import de.aetherion.core.api.HudTop;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.data.NPCDataStorage;
import de.aetherion.quests.manager.QuestManager;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Soft exploration hint (not a quest) — bossbar + compass arrow only.
 * <p>
 * Targets are NPC ids, or fixed waypoints ({@code spot:<key>}, e.g. an isle jump pad) whose
 * spot comes from config {@code road-spots.<key>} with a code default. Road targets (isle
 * guides, Tackle, pads) end their trail once the player reaches them.
 */
public final class QuestHint {

    private static final double ARRIVED = 5.0;
    private static final String[] ARROWS = {
            "↑", "↗", "→", "↘", "↓", "↙", "←", "↖"
    };

    private static final Map<UUID, Hint> HINTS = new ConcurrentHashMap<>();
    /** Soft trail remembered across side-quests; restored when idle. */
    private static final Map<UUID, Hint> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, BossBar> BARS = new ConcurrentHashMap<>();
    /** Road hints (isle guides) that the player has walked up to — dropped on the next tick. */
    private static final Map<UUID, String> ARRIVED_AT = new ConcurrentHashMap<>();
    /** Since when each player holds no quest (and no errand leads): the hint settles in after {@link #SETTLE_MS}. */
    private static final Map<UUID, Long> IDLE_SINCE = new ConcurrentHashMap<>();
    private static final long SETTLE_MS = 6000L;

    /** Waypoint ids: {@code spot:<key>} (see {@link #showSpot}). */
    public static final String SPOT_PREFIX = "spot:";

    /** Live hub pad spots (MMO-R scout 2026-10-03), used when config has no {@code road-spots.<key>}. */
    private static final Map<String, double[]> SPOT_DEFAULTS = Map.ofEntries(
            // origin_to_farming: hub footprint -296..-291, 54, 339..341
            Map.entry("farm_pad", new double[] {-298.5, 73.0, 268.5}),
            // origin_to_fishing: hub footprint -368..-363, 62, -489..-488
            Map.entry("fish_pad", new double[] {-203.5, 77.0, -479.5}),
            // origin_to_forage: hub footprint 435..441, 54..56, -237..-231
            Map.entry("forage_pad", new double[] {356.5, 83.0, -210.5}),
            // origin_to_mining: hub footprint 20..24, 54, 304..306
            Map.entry("mine_pad", new double[] {40.5, 81.0, 274.5}),
            // the Shabby Mine (2026-11-30, region files): the tunnel's mouth, and the hall floor in front of the ore
            Map.entry("mine_mouth", new double[] {61.5, 81.0, 112.5}),
            Map.entry("ore_hall", new double[] {89.5, 77.0, 118.5}),
            // the combat road (2026-12-09): the T1 field past Vex's yard toward the altar (40 blocks from him, so
            // outside the yard's 28), the waste past the altar line where the Sturdy and Brute walk, and the
            // Sinkhole's rim, the way down into the Crypt. All three checked against the survey: open ground at
            // y 57 and 58, far from the wall.
            Map.entry("steel_field", new double[] {183.5, 69.0, 104.5}),
            Map.entry("waste_far", new double[] {190.5, 64.0, 198.5}),
            Map.entry("sinkhole", new double[] {276.5, 67.0, 187.5}),
            Map.entry("mine_isle_otto", new double[] {-53.5, 99.0, 519.5}),
            // Kalle's Chain Shaft on Lantern Row's square, Mining Isle (2026-12-04, /lullveins admin shaft moves it)
            Map.entry("chain_shaft", new double[] {18.5, 90.0, 590.5})
    );

    private QuestHint() {
    }

    /** Point the soft arrow at a fixed waypoint (a pad, a landing) instead of an NPC. */
    public static void showSpot(Player player, String spotKey, String label) {
        if (spotKey == null || spotKey.isBlank()) {
            return;
        }
        show(player, SPOT_PREFIX + spotKey.toLowerCase(Locale.ROOT), label);
    }

    /** Exile island doors (Runde 7, world {@code aetherion_exile}): where the soft arrow points on mmo-c. */
    private static final Map<String, double[]> EXILE_SPOTS = Map.of(
            // the King's Lift is called from its arch on the quay (the cage behind it is walled in)
            "exile_lift", new double[] {140.5, 73.0, 26.5},
            "exile_crater", new double[] {73.5, 117.0, -69.5},
            "exile_observatory", new double[] {-91.5, 157.0, -165.5},
            "exile_ring", new double[] {-125.5, 157.0, -165.5},
            "exile_theater", new double[] {13.5, 143.0, 69.5},
            "exile_garden", new double[] {-54.5, 135.0, 120.5},
            "exile_maw", new double[] {-127.5, 135.0, 84.5},
            "exile_doors", new double[] {13.5, 143.0, 0.5},
            // the bosses' sites inside (ExileDoors' rituals): where the vial is held up
            "exile_sword", new double[] {96.5, 99.0, -111.5},
            "exile_music_box", new double[] {-35.5, 146.0, 69.5}
    );

    /** The Chain Coast (the exile quay): east of the quay wall and below the court, which starts at the lift's top. */
    private static final double COAST_WEST_X = 126.0;
    private static final double COAST_LOW_Y = 60.0;
    private static final double COAST_TOP_Y = 95.0;

    /** On the Chain Coast: the exile quay and the strip below the court (the lift's way up leaves it). */
    public static boolean onCoast(Location at) {
        return at != null && at.getX() >= COAST_WEST_X && at.getY() >= COAST_LOW_Y && at.getY() < COAST_TOP_Y;
    }

    /**
     * On the exile island the quay is walled off from everything above it and the King's Lift is the only way up.
     * A target up in the court, asked for from the quay, is reached through the lift: the arrow points at its arch.
     */
    public static Location viaLift(Player player, Location target) {
        if (player == null || target == null || target.getWorld() == null || player.getWorld() == null
                || !player.getWorld().equals(target.getWorld())
                || !player.getWorld().getName().equalsIgnoreCase(de.aetherion.core.api.ExilePlaces.EXILE_WORLD)) {
            return target;
        }
        boolean onCoast = onCoast(player.getLocation());
        if (!onCoast || target.getY() < COAST_TOP_Y) {
            return target;
        }
        Location lift = spotLocation("exile_lift");
        return lift == null ? target : lift;
    }

    /**
     * On the Mining Isle a target on the mainland is reached over the landing's slime pad. Until 2026-12-06 the arrow
     * pointed straight at it, over the rim and 300 blocks of air.
     */
    private static Location viaPad(Player player, Location target) {
        if (player == null || target == null || target.getWorld() == null || !target.getWorld().equals(player.getWorld())
                || !onMineIsle(player.getLocation()) || onMineIsle(target)) {
            return target;
        }
        try {
            de.aetherion.core.api.MiningAccess mining = de.aetherion.core.api.AetherServices.mining();
            Location pad = mining == null ? null : mining.isleSpot("landing");
            return pad == null || !target.getWorld().equals(pad.getWorld()) ? target : pad;
        } catch (LinkageError | RuntimeException older) {
            return target;
        }
    }

    private static boolean onMineIsle(Location at) {
        try {
            de.aetherion.core.api.MiningAccess mining = de.aetherion.core.api.AetherServices.mining();
            return mining != null && mining.onMineIsle(at);
        } catch (LinkageError | RuntimeException older) {
            return false;
        }
    }

    /** True when {@link #viaLift} sends this player's arrow to the lift instead of {@code target}. */
    public static boolean routedViaLift(Player player, Location target) {
        Location via = viaLift(player, target);
        return via != null && via != target;
    }

    /** Spot for {@code road-spots.<key>} ({@code world, x, y, z}), else the code default, else null. */
    public static Location spotLocation(String key) {
        if (key == null) {
            return null;
        }
        if (key.equals("veil_quay")) {
            return de.aetherion.core.api.ExilePlaces.quayBoard();
        }
        if (key.startsWith("exile_circle_")) {
            // the boss's vial circle, where its shades rise (Items ExileRifts)
            try {
                Location circle = de.aetherion.items.world.ExileRifts.circleOf(key.substring("exile_circle_".length()));
                if (circle != null) {
                    return circle;
                }
            } catch (LinkageError | RuntimeException older) {
                // an older Items jar
            }
        }
        double[] exile = EXILE_SPOTS.get(key);
        if (exile != null) {
            org.bukkit.World w = Bukkit.getWorld(de.aetherion.core.api.ExilePlaces.EXILE_WORLD);
            return w == null ? null : new Location(w, exile[0], exile[1], exile[2]);
        }
        // Spots on the Farming Isle (Brightwater Steps, 2026-12-12) come from Farming: farm_isle_sluice_goldacre,
        // farm_isle_npc_baker, farm_isle_mark_landing, ...
        if (key.startsWith("farm_isle_")) {
            try {
                de.aetherion.core.api.FarmAccess farm = de.aetherion.core.api.AetherServices.farming();
                Location live = farm == null ? null : farm.farmIsleSpot(key.substring("farm_isle_".length()));
                if (live != null && live.getWorld() != null) {
                    return live;
                }
            } catch (LinkageError | RuntimeException older) {
                // an older Core or Farming
            }
            return null;
        }
        // Spots on the Fishing Isle (Skywater, 2026-12-12) come from Fishing: fish_isle_gate_reedwater,
        // fish_isle_water_sky_eye, fish_isle_npc_smoker, fish_isle_mark_return_pad, ...
        if (key.startsWith("fish_isle_")) {
            try {
                de.aetherion.core.api.FishAccess fish = de.aetherion.core.api.AetherServices.fishing();
                Location live = fish == null ? null : fish.fishIsleSpot(key.substring("fish_isle_".length()));
                if (live != null && live.getWorld() != null) {
                    return live;
                }
            } catch (LinkageError | RuntimeException older) {
                // an older Core or Fishing
            }
            return null;
        }
        // Spots on the Foraging Isle (The Old Heart, 2026-12-17) come from Foraging: forage_isle_gate_rangers_gate,
        // forage_isle_npc_archivist, forage_isle_mark_landing, ...
        if (key.startsWith("forage_isle_")) {
            try {
                de.aetherion.core.api.ForageAccess forage = de.aetherion.core.api.AetherServices.foraging();
                Location live = forage == null ? null : forage.forageIsleSpot(key.substring("forage_isle_".length()));
                if (live != null && live.getWorld() != null) {
                    return live;
                }
            } catch (LinkageError | RuntimeException older) {
                // an older Core or Foraging
            }
            return null;
        }
        // Spots on the Mining Isle come from the isle itself: it was rebuilt on 2026-12-04 and the coordinates kept
        // here still led to Otto's old desk and the old shaft (Robb: "sobald wick fertig is, wird man zur ottos alten
        // position geschickt?").
        String isleKey = key.equals("mine_isle_otto") ? "mine_otto" : key.equals("chain_shaft") ? "chain_shaft"
                // the lift stations' bells on the way down (skill strand 1, 2026-12-09): mine_bell_s2 -> bell_s2
                : key.startsWith("mine_bell_") ? key.substring(5) : null;
        if (isleKey != null) {
            try {
                de.aetherion.core.api.MiningAccess mining = de.aetherion.core.api.AetherServices.mining();
                Location live = mining == null ? null : mining.isleSpot(isleKey);
                if (live != null && live.getWorld() != null) {
                    return live;
                }
            } catch (LinkageError | RuntimeException older) {
                // an older Core or Mining: the configured spot below
            }
        }
        AetherionQuests plugin = AetherionQuests.getInstance();
        String world = "world";
        double[] xyz = SPOT_DEFAULTS.get(key);
        if (plugin != null) {
            var section = plugin.getConfig().getConfigurationSection("road-spots." + key);
            if (section != null) {
                world = section.getString("world", world);
                xyz = new double[] {section.getDouble("x"), section.getDouble("y"), section.getDouble("z")};
            }
        }
        org.bukkit.World w = xyz == null ? null : Bukkit.getWorld(world);
        return w == null ? null : new Location(w, xyz[0], xyz[1], xyz[2]);
    }

    public static void show(Player player, String npcId, String label) {
        show(player, npcId, label, null);
    }

    /** Optional note appears only on the bossbar (e.g. {@code also /mines}). */
    public static void show(Player player, String npcId, String label, String note) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return;
        }
        String name = label == null || label.isBlank() ? pretty(npcId) : de.aetherion.core.api.JournalText.t(label);
        Hint hint = new Hint(npcId.toLowerCase(Locale.ROOT), name, de.aetherion.core.api.JournalText.t(note));
        ARRIVED_AT.remove(player.getUniqueId());
        HINTS.put(player.getUniqueId(), hint);
        PENDING.put(player.getUniqueId(), hint);
        tickPlayer(player);
    }

    /** NPC id of the remembered soft trail (visible or waiting), or null. */
    public static String pendingNpc(Player player) {
        if (player == null) {
            return null;
        }
        Hint hint = PENDING.get(player.getUniqueId());
        if (hint == null) {
            hint = HINTS.get(player.getUniqueId());
        }
        return hint == null ? null : hint.npcId();
    }

    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        HINTS.remove(player.getUniqueId());
        BossBar bar = BARS.remove(player.getUniqueId());
        if (bar != null) {
            HudTop.hideAll(bar);
            bar.removeAll();
        }
    }

    /** Drop both visible hint and remembered trail (quest accepted / done). */
    public static void clearPending(Player player) {
        clear(player);
        if (player != null) {
            PENDING.remove(player.getUniqueId());
            ARRIVED_AT.remove(player.getUniqueId());
        }
    }

    /** The visible soft hint's target (null while no hint card shows): the radar draws it like a quest's. */
    public static Location shownTarget(Player player) {
        Hint hint = player == null ? null : HINTS.get(player.getUniqueId());
        if (hint == null || hiddenFor(player)) {
            return null;
        }
        Location target = viaPad(player, viaLift(player, locate(player, hint.npcId())));
        return elsewhere(player, hint, target) ? null : target;
    }

    /**
     * Where a hint id points for this player: an NPC, a fixed spot, or the way into the mine (the mouth from
     * outside, the ore under the rock; {@link de.aetherion.quests.listener.MineWay}).
     */
    public static Location locate(Player player, String id) {
        if (id != null && id.equals(SPOT_PREFIX + de.aetherion.quests.listener.MineWay.ORE)) {
            return de.aetherion.quests.listener.MineWay.target(player);
        }
        if (id != null && id.equals(SPOT_PREFIX + "altar")) {
            return altarLocation();
        }
        if (id != null && id.equals(de.aetherion.quests.listener.Strands.TROLL)) {
            return trollLocation(player);
        }
        return npcLocation(id);
    }

    /** The ore troll that crawled out for this player (Items {@code OreTrollListener}), or null. */
    private static Location trollLocation(Player player) {
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            return items == null || items.getOreTrollListener() == null ? null
                    : items.getOreTrollListener().trollOf(player);
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
    }

    /** The Borderlands powder altar (Items {@code BorderlandsRiteService}), or null. */
    private static Location altarLocation() {
        try {
            org.bukkit.World world = Bukkit.getWorld(de.aetherion.items.world.BorderlandsRiteService.ALTAR_WORLD);
            return world == null ? null : new Location(world, de.aetherion.items.world.BorderlandsRiteService.ALTAR_X,
                    de.aetherion.items.world.BorderlandsRiteService.ALTAR_Y + 1.0,
                    de.aetherion.items.world.BorderlandsRiteService.ALTAR_Z);
        } catch (LinkageError ex) {
            return null;
        }
    }

    /** The ore step while the player is in the mine: the card stays, the arrow and the trail end at the door. */
    private static boolean oreHere(Player player, String id) {
        return (SPOT_PREFIX + de.aetherion.quests.listener.MineWay.ORE).equals(id)
                && de.aetherion.quests.listener.MineWay.inMine(player);
    }

    /** Hint ids without a place: done wherever the player stands (the Recipe Book, a skill level). */
    private static boolean placeless(String id) {
        return (SPOT_PREFIX + "recipe_book").equals(id) || (SPOT_PREFIX + "anywhere").equals(id);
    }

    public static void tickAll(QuestManager questManager) {
        if (questManager == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                de.aetherion.quests.listener.Strands.tick(player, questManager);
            } catch (RuntimeException | LinkageError ignored) {
                // the strand's moments are extras
            }
            if (hiddenFor(player)) {
                BossBar bar = BARS.get(player.getUniqueId());
                if (bar != null) {
                    HudTop.hide(player, bar);
                }
                continue;
            }
            boolean busy = questManager.getTrackedQuest(player) != null
                    || questManager.findActiveOrReadyQuest(player) != null;
            try {
                // an island errand leads: it is the mission, the soft hint waits (2026-12-18)
                busy = busy || de.aetherion.quests.isle.IsleErrands.leads(player);
            } catch (LinkageError | RuntimeException ignored) {
                // no errands
            }
            if (busy) {
                IDLE_SINCE.remove(player.getUniqueId());
                if (HINTS.containsKey(player.getUniqueId())) {
                    clear(player);
                }
                continue;
            }
            // A quest just handed in: the scroll says so, and the next step comes a few seconds later instead of a
            // card slapped up at once (Robb 2026-12-18: "klatscht mir direkt nen hässlichen hint da oben hin").
            long idle = IDLE_SINCE.computeIfAbsent(player.getUniqueId(), k -> System.currentTimeMillis());
            if (System.currentTimeMillis() - idle < SETTLE_MS) {
                BossBar waiting = BARS.get(player.getUniqueId());
                if (waiting != null) {
                    HudTop.hide(player, waiting);
                }
                continue;
            }
            followThread(questManager, player);
            Hint pending = PENDING.get(player.getUniqueId());
            if (pending != null && shouldKeepPending(questManager, player, pending)) {
                if (!HINTS.containsKey(player.getUniqueId())) {
                    HINTS.put(player.getUniqueId(), pending);
                }
                tickPlayer(player);
            } else if (pending != null) {
                PENDING.remove(player.getUniqueId());
                clear(player);
            } else if (HINTS.containsKey(player.getUniqueId())) {
                tickPlayer(player);
            }
        }
    }

    /**
     * The first horse's thread keeps its own arrow on the step the player is at (2026-11-30): the Foreman, the Recipe
     * Book, the ore in the mine, Temper. It only replaces its own arrows, so a side trail an NPC set stays until it
     * is done, and then the thread's arrow comes back.
     */
    private static void followThread(QuestManager questManager, Player player) {
        de.aetherion.quests.listener.MountChain.ThreadHint thread;
        boolean strand = false;
        try {
            thread = de.aetherion.quests.listener.MountChain.horseHint(player, questManager);
            if (thread == null) {
                // after the horse: the skill strand the player follows (2026-12-03), or Ledger's closing before it
                thread = de.aetherion.quests.listener.Strands.hint(player, questManager);
                strand = true;
            }
        } catch (RuntimeException | LinkageError ex) {
            return;
        }
        UUID id = player.getUniqueId();
        Hint pending = PENDING.get(id);
        if (thread == null) {
            // the strand is silent (an isle's lesson leads, or no arrow picked): its own leftover arrow goes too
            if (pending != null && de.aetherion.quests.listener.Strands.active(player, questManager)
                    && de.aetherion.quests.listener.Strands.owns(player, pending.npcId())) {
                PENDING.remove(id);
                clear(player);
            }
            return;
        }
        boolean owned = strand
                ? de.aetherion.quests.listener.Strands.owns(player, pending == null ? null : pending.npcId())
                : de.aetherion.quests.listener.MountChain.ownsHint(pending == null ? null : pending.npcId());
        if (pending != null && !owned) {
            return;
        }
        String label = de.aetherion.core.api.JournalText.t(thread.label());
        if (pending != null && pending.npcId().equals(thread.target()) && label.equals(pending.label())) {
            return;
        }
        Hint hint = new Hint(thread.target(), label, null);
        ARRIVED_AT.remove(id);
        PENDING.put(id, hint);
        HINTS.put(id, hint);
        TargetDebug.note(player, "thread", thread.target() + " '" + label + "'", locate(player, thread.target()));
    }

    private static boolean shouldKeepPending(QuestManager questManager, Player player, Hint pending) {
        if (pending == null || pending.npcId() == null) {
            return false;
        }
        String npc = pending.npcId().toLowerCase(Locale.ROOT);
        try {
            if (de.aetherion.quests.listener.Strands.isCurrent(player, questManager, npc)) {
                // the skill strand points here right now (its pins hold until the strand moves on)
                return true;
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        if (npc.equals(SPOT_PREFIX + "anywhere")) {
            // a strand step without a place (a skill level): only while the strand stands on it
            return false;
        }
        if (de.aetherion.quests.listener.MountChain.ownsHint(npc) && npc.startsWith(SPOT_PREFIX)) {
            // the first horse's steps (the Recipe Book, the ore): as long as the thread stands there
            return de.aetherion.quests.listener.MountChain.horseHint(player, questManager) != null;
        }
        if (npc.startsWith(SPOT_PREFIX)) {
            // Waypoints (isle pads): the trail ends once you stand on it.
            return !npc.equals(ARRIVED_AT.get(player.getUniqueId()));
        }
        // Orientation trail drops after stamp — except Miss Ledger (graduation visit).
        if (de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)
                && isTutorialTrailNpc(npc)
                && !"ledger".equals(npc)) {
            return false;
        }
        return switch (npc) {
            case "quartermaster" -> stillNeeds(questManager, player, "forge_coal");
            case "foreman" -> stillNeeds(questManager, player, "first_shift");
            // Craftsman: the Mining Pickaxe, then (after the Foreman's iron pay) the Mining Pickaxe 2.
            case "craftsman" -> stillNeeds(questManager, player, "first_shift") || !ironPickShown(player);
            // Temper: his booster lesson, then (after the iron pick) the horseshoes for the first horse.
            case "booster_tutor" -> stillNeeds(questManager, player, "lesson_boost")
                    || de.aetherion.quests.listener.MountChain.temperNext(player);
            // Ledger: her skills lesson, then the graduation visit — the pin retires once she has stamped; and the
            // way back to her with the first horse (2026-11-30)
            case "ledger" -> stillNeeds(questManager, player, "lesson_manager")
                    || (de.aetherion.quests.util.QuestStoryGate.tutorialDone(player, questManager)
                    && !de.aetherion.quests.util.QuestStoryGate.graduated(player, questManager))
                    || de.aetherion.quests.listener.FirstSteps.step(player) == de.aetherion.quests.listener.FirstSteps.Step.LEDGER
                    || de.aetherion.quests.listener.FirstSteps.step(player) == de.aetherion.quests.listener.FirstSteps.Step.MEET;
            // The Farmer keeps the stable: his arrow holds while the horseshoes wait to become the first horse.
            case "farmer" -> de.aetherion.quests.listener.MountChain.stableNext(player);
            // Cinder: her arrow holds until she has tied the first Grappling Hook.
            case "ash_scout" -> de.aetherion.quests.listener.HookChain.cinderNext(player);
            case "lark" -> stillNeeds(questManager, player, "pocket_zoo");
            case "vex" -> stillNeeds(questManager, player, "lesson_steel");
            case "rite_keeper" -> stillNeeds(questManager, player, "border_rites");
            // Isle roads (Ledger's picker / harbour crumbs): the trail ends once you reach the guide.
            case "forage_pad_guide", "farm_isle_guide" -> !npc.equals(ARRIVED_AT.get(player.getUniqueId()));
            // Tackle: quest bar owns the pin while his lesson runs; otherwise until you reach him.
            case "fisher" -> !npc.equals(ARRIVED_AT.get(player.getUniqueId()))
                    && !running(questManager, player, "a_good_catch");
            default -> true;
        };
    }

    private static boolean running(QuestManager questManager, Player player, String questId) {
        var quest = questManager.getQuest(questId);
        if (quest == null) {
            return false;
        }
        var state = questManager.getQuestState(player, quest);
        return state == de.aetherion.quests.model.QuestState.ACTIVE
                || state == de.aetherion.quests.model.QuestState.READY;
    }

    private static boolean isRoadNpc(String npcId) {
        if (de.aetherion.quests.listener.MountChain.ownsHint(npcId)) {
            // the thread's own spots stay until the thread moves on, not until somebody stands on them
            return false;
        }
        return "forage_pad_guide".equals(npcId) || "farm_isle_guide".equals(npcId) || "fisher".equals(npcId)
                || (npcId != null && npcId.startsWith(SPOT_PREFIX));
    }

    /** Quest not yet finished — drop pending once ACTIVE/READY/COMPLETED (quest bar owns the pin). */
    private static boolean stillNeeds(QuestManager questManager, Player player, String questId) {
        var quest = questManager.getQuest(questId);
        if (quest == null) {
            return true;
        }
        var state = questManager.getQuestState(player, quest);
        return state != de.aetherion.quests.model.QuestState.ACTIVE
                && state != de.aetherion.quests.model.QuestState.READY
                && state != de.aetherion.quests.model.QuestState.COMPLETED;
    }

    private static boolean ironPickShown(Player player) {
        de.aetherion.quests.AetherionQuests plugin = de.aetherion.quests.AetherionQuests.getInstance();
        return plugin == null || plugin.getPlayerQuestStorage() == null
                || plugin.getPlayerQuestStorage().hasStarterKit(player.getUniqueId(), "craftsman_iron_pick_gift");
    }

    private static boolean isTutorialTrailNpc(String npcId) {
        if (npcId == null) {
            return false;
        }
        return switch (npcId.toLowerCase(Locale.ROOT)) {
            // Craftsman and Foreman are the first mainland goals of Morningbell graduates: their arrow stays.
            case "quartermaster", "ledger", "lark" -> true;
            default -> false;
        };
    }

    private static void tickPlayer(Player player) {
        Hint hint = HINTS.get(player.getUniqueId());
        if (hint == null) {
            return;
        }
        if (hiddenFor(player)) {
            BossBar bar = BARS.get(player.getUniqueId());
            if (bar != null) {
                HudTop.hide(player, bar);
            }
            return;
        }
        Long idle = IDLE_SINCE.get(player.getUniqueId());
        if (idle == null || System.currentTimeMillis() - idle < SETTLE_MS) {
            BossBar waiting = BARS.get(player.getUniqueId());
            if (waiting != null) {
                HudTop.hide(player, waiting);
            }
            return;
        }
        Location real = locate(player, hint.npcId());
        Location target = viaLift(player, real);
        boolean viaLift = target != real;
        Location isle = viaPad(player, target);
        boolean viaPad = isle != target;
        target = isle;
        if (elsewhere(player, hint, target)) {
            // 2026-12-03 (Robb, the Temper hint down in the Lullveins: "hat in den Veins nichts zu suchen ... das
            // Feld oben rechts soll nicht zugemüllt werden"): a hint whose place is in another world waits there
            BossBar away = BARS.get(player.getUniqueId());
            if (away != null) {
                HudTop.hide(player, away);
            }
            return;
        }
        BossBar bar = BARS.computeIfAbsent(player.getUniqueId(), id -> {
            BossBar created = Bukkit.createBossBar("", BarColor.PINK, BarStyle.SOLID);
            created.setProgress(1.0);
            return created;
        });
        // The next step when no quest runs: the mission card like a quest's (quest frame and mark), no "Hint"
        // word and no pink (2026-12-18, Robb: "hässlicher hint"). A card under the compass, never the top middle.
        BarSync.visible(bar, true);
        BarSync.color(bar, BarColor.PINK);
        HudTop.show(player, bar, HudTop.Tier.HINT);

        String note = hint.note() == null || hint.note().isBlank() ? "" : " §8· §7" + hint.note();
        if (viaLift) {
            note += " §8· §7" + de.aetherion.quests.lang.LangPack.ui(player, "via_lift", "via the King's Lift");
        }

        if (viaPad) {
            note += " §8· §7" + (de.aetherion.quests.lang.LangPack.german(player)
                    ? "erst mit dem Sprungpad zurück" : "first back over the jump pad");
        }
        if (target != null && onMineIsle(target) && target.getY() - player.getLocation().getY() > 25.0) {
            note += " §8· §7" + (de.aetherion.quests.lang.LangPack.german(player) ? "oben, nimm den Lift" : "up top, take the lift");
        }

        if (target == null && (placeless(hint.npcId()) || oreHere(player, hint.npcId()))) {
            // a step without a place (craft it in the Journal's Recipe Book): done wherever you stand
            BarSync.title(bar, BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.QUEST,
                    "§f" + hint.label() + note));
            return;
        }
        if (target == null) {
            return;
        }

        player.setCompassTarget(target);

        double dx = target.getX() - player.getLocation().getX();
        double dz = target.getZ() - player.getLocation().getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist <= ARRIVED) {
            if (isRoadNpc(hint.npcId()) && !viaLift && !viaPad) {
                ARRIVED_AT.put(player.getUniqueId(), hint.npcId());
            }
            BarSync.title(bar, BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.QUEST,
                    "§a" + hint.label() + note));
            return;
        }

        HintTrail.lead(player, target, hint.npcId());
        String arrow = arrowToward(player.getLocation().getYaw(), dx, dz);
        String distText = dist >= 1000
                ? String.format(Locale.US, "%.1fkm", dist / 1000.0)
                : Math.round(dist) + "m";
        BarSync.title(bar, BarChrome.legacy(BarChrome.Family.QUEST, BarChrome.Icon.QUEST,
                "§f" + hint.label() + note + " §8• §e" + arrow + " §7" + distText));
    }

    /**
     * True when this hint has a place and that place is not in the world the player stands in (the Lullveins, a
     * dungeon, another backend's world): the card stays away until they are back where it points.
     */
    private static boolean elsewhere(Player player, Hint hint, Location target) {
        if (target == null) {
            return !placeless(hint.npcId()) && !oreHere(player, hint.npcId());
        }
        return target.getWorld() == null || player.getWorld() == null || !player.getWorld().equals(target.getWorld());
    }

    private static String arrowToward(float yaw, double dx, double dz) {
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double diff = targetYaw - yaw;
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
        return ARROWS[index];
    }

    private static Location npcLocation(String npcId) {
        if (npcId != null && npcId.startsWith(SPOT_PREFIX)) {
            return spotLocation(npcId.substring(SPOT_PREFIX.length()));
        }
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        if (npc == null) {
            return null;
        }
        // a living NPC is where its day has it now (at work, on a bench, asleep in its bed), not at its npcs.yml spot
        if (de.aetherion.quests.npc.LivingNpcService.isLiving(npcId)) {
            Location live = de.aetherion.quests.npc.NpcPresence.locate(npcId);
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
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getNpcDataStorage() == null) {
            return null;
        }
        NPCDataStorage storage = plugin.getNpcDataStorage();
        return storage.getSavedLocation(npcId);
    }

    private static String pretty(String npcId) {
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        if (npc != null && npc.getName() != null && !npc.getName().isBlank()) {
            return npc.getName();
        }
        String[] parts = npcId.split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    /**
     * The hint bar steps aside on the farm isle and wherever a place owns the whole top bar (Core
     * {@link de.aetherion.core.api.QuestBars#suppressAll}: a player's own / guild island).
     */
    private static boolean hiddenFor(Player player) {
        return isFarmIsland(player.getWorld()) || de.aetherion.core.api.QuestBars.hintsHidden(player.getUniqueId());
    }

    private static boolean isFarmIsland(org.bukkit.World world) {
        if (world == null) {
            return false;
        }
        String name = world.getName().toLowerCase(Locale.ROOT);
        return name.equals("aether_farm_island") || name.startsWith("aether_farm_");
    }

    private record Hint(String npcId, String label, String note) {
    }
}
