package de.aetherion.items.skill;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CoinService;
import de.aetherion.items.listener.HealthListener;
import de.aetherion.items.manager.ActiveEquipmentStats;
import de.aetherion.items.manager.StatProvider;
import de.aetherion.items.mining.HarvestRules;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.model.Rarity;
import de.aetherion.items.skill.tree.AirLane;
import de.aetherion.items.skill.tree.SkillTrees;
import de.aetherion.items.skill.tree.TreeHooks;
import de.aetherion.items.skill.tree.TreeNode;
import de.aetherion.items.util.WorldLight;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Skill levels, the Aetherion Level and the skill trees.
 *
 * <p>Skills level by doing (Skyrim core, Robb 2026-12-10); every level brings a small level bonus and every third a
 * point for the skill's tree ({@link SkillTrees}). The trees replaced the talent slots on 2026-12-11; old talent
 * data is not carried over (pre-beta: no migrations) and drops out of {@code skills.yml} at the next save.
 */
public final class SkillService implements StatProvider, Listener {

    private final AetherionItems plugin;
    private final CoinService coins;
    private final File file;
    private final ConcurrentHashMap<UUID, PlayerSkills> data = new ConcurrentHashMap<>();
    /** Nested depth while quest reward lines are printing — defer Aetherion level chat. */
    private final ConcurrentHashMap<UUID, Integer> rewardBatchDepth = new ConcurrentHashMap<>();
    /** Earliest pre-batch account level to announce when the batch closes. */
    private final ConcurrentHashMap<UUID, Integer> deferredAccountFrom = new ConcurrentHashMap<>();
    /** Skill level-ups collected this tick — flushed as one line so seven skills don't spam seven. */
    private final ConcurrentHashMap<UUID, List<LevelBeat>> pendingBeats = new ConcurrentHashMap<>();
    private final Set<UUID> beatFlushQueued = ConcurrentHashMap.newKeySet();
    /** Context of a player's context-bound stats at the last look (dark, Lullveins, isle, dungeon, air lane). */
    private final ConcurrentHashMap<UUID, Integer> lastContext = new ConcurrentHashMap<>();
    private volatile boolean dirty;
    private HealthListener health;

    public SkillService(AetherionItems plugin, CoinService coins) {
        this.plugin = plugin;
        this.coins = coins;
        this.file = new File(plugin.getDataFolder(), "skills.yml");
        load();
        applyPendingWipes();
        ActiveEquipmentStats.registerProvider(this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::saveIfDirty,
                de.aetherion.items.core.SaveSlot.SKILLS.firstRunTicks(), de.aetherion.items.core.SaveSlot.PERIOD_TICKS);
    }

    public void setHealthListener(HealthListener health) {
        this.health = health;
    }

    public PlayerSkills of(Player player) {
        if (player == null) {
            return new PlayerSkills();
        }
        return data.computeIfAbsent(player.getUniqueId(), ignored -> new PlayerSkills());
    }

    /** The tab list's skill lines: the six skills (best first), two per line. */
    public String tabExtraLine(Player player, int lineIndex) {
        if (lineIndex < 0) {
            return "";
        }
        List<AetherSkill.Category> extras = new ArrayList<>();
        for (AetherSkill.Category category : AetherSkill.Category.LEVELED) {
            if (skillLevel(player, category) <= 1 && skillXp(player, category) <= 0) {
                continue;
            }
            extras.add(category);
        }
        extras.sort(Comparator
                .comparingInt((AetherSkill.Category category) -> skillLevel(player, category))
                .reversed()
                .thenComparing(AetherSkill.Category::ordinal));
        int start = lineIndex * 2;
        if (start >= extras.size()) {
            return "";
        }
        String first = extraName(player, extras.get(start));
        if (start + 1 >= extras.size()) {
            return first;
        }
        return first + " §8· " + extraName(player, extras.get(start + 1));
    }

    /**
     * {@code %aetherion_skill_<n>%}: the n-th skill of the skills page (Mining, Foraging, Farming, Fishing, Combat,
     * Dungeon) with its level and the points waiting in its tree. Until 2026-12-11 this was the n-th talent slot.
     */
    public String tabSkillLine(Player player, int index) {
        if (index < 0 || index >= SkillTrees.ORDER.size()) {
            return "";
        }
        AetherSkill.Category skill = SkillTrees.ORDER.get(index);
        String line = "§7" + skill.plain() + " §f" + skillLevel(player, skill);
        int free = treeFree(player, skill);
        return free > 0 && treeOpen(player, skill) ? line + " §6+" + free : line;
    }

    private String extraName(Player player, AetherSkill.Category category) {
        return "§7" + category.plain() + " §f" + skillLevel(player, category);
    }

    /** Level of a skill (Mining, Farming …), 1–150. */
    public int skillLevel(Player player, AetherSkill.Category category) {
        return of(player).skillLevel(category);
    }

    /** XP into the current level of a skill. */
    public int skillXp(Player player, AetherSkill.Category category) {
        return of(player).skillXp(category);
    }

    public int accountLevel(Player player) {
        return AetherionLevel.of(accountXp(player));
    }

    public String accountTag(Player player) {
        return AetherionLevel.tag(accountLevel(player));
    }

    /**
     * Level-system v2: every skill XP a player earns feeds the Aetherion Level once ({@code pool}). {@code legacyPool}
     * is what the old talent levels were worth on the day of the switch to v2 (2026-11-27), so no level is lost.
     * Bonus XP (pets, quests, Codex …) stays 1:1.
     */
    public long accountXp(Player player) {
        PlayerSkills data = of(player);
        return data.bonusXp + AetherionLevel.fromSkillXp(Math.max(0L, data.legacyPool) + data.pool);
    }

    public void addBonusXp(Player player, long amount) {
        if (player == null || amount <= 0L) {
            return;
        }
        int before = accountLevel(player);
        int gained = scaleXp(player, (int) Math.min(Integer.MAX_VALUE, amount));
        of(player).bonusXp += gained;
        dirty = true;
        // told in one fixed place, beside the EXP bar top left (callers no longer write their own "+N EXP" line)
        de.aetherion.items.hud.StatusPanel.gained(player, gained);
        announceAccountLevel(player, before);
    }

    /**
     * Open a reward print batch. Level-up chat is deferred until {@link #endRewardBatch}.
     * @return true when this call opened the outermost batch (caller should end it)
     */
    public boolean beginRewardBatch(Player player) {
        if (player == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        int depth = rewardBatchDepth.merge(id, 1, Integer::sum);
        return depth == 1;
    }

    /** Close one reward-batch level; outermost close flushes deferred Aetherion level messages. */
    public void endRewardBatch(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        Integer depth = rewardBatchDepth.get(id);
        if (depth == null) {
            return;
        }
        if (depth <= 1) {
            rewardBatchDepth.remove(id);
            Integer from = deferredAccountFrom.remove(id);
            if (from != null && player.isOnline()) {
                announceAccountLevelNow(player, from);
            }
        } else {
            rewardBatchDepth.put(id, depth - 1);
        }
    }

    private boolean inRewardBatch(Player player) {
        return player != null && rewardBatchDepth.getOrDefault(player.getUniqueId(), 0) > 0;
    }

    // ================================================================================================ the trees

    /** Ranks learned in a node (0..3). */
    public int treeRank(Player player, TreeNode node) {
        return player == null || node == null ? 0 : SkillTrees.rank(of(player).ranks, node);
    }

    /** Ranks learned in a node by its stored id ({@code "mining_contract_pay"}); 0 for an unknown id. */
    public int treeRank(Player player, String nodeId) {
        return treeRank(player, TreeNode.byId(nodeId));
    }

    /**
     * A node's whole effect for this player (0 when not learned), whatever the place: the code that applies a node
     * already runs in that node's own loop. Values are as the node shows them: 20 for "20%", 8 for "+8".
     */
    public double treeValue(Player player, TreeNode node) {
        return node == null ? 0.0d : node.value(treeRank(player, node));
    }

    /** {@link #treeValue(Player, TreeNode)} by stored id, for the other plugins. */
    public double treeValue(Player player, String nodeId) {
        return treeValue(player, TreeNode.byId(nodeId));
    }

    /** A percent node as a fraction (20% → 0.20). */
    public double treeFraction(Player player, TreeNode node) {
        return treeValue(player, node) / 100.0d;
    }

    /** {@link #treeFraction(Player, TreeNode)} by stored id. */
    public double treeFraction(Player player, String nodeId) {
        return treeFraction(player, TreeNode.byId(nodeId));
    }

    /**
     * Is a skill's tree open? Every tree is, except Dungeon before the player's first fight on a floor (the skills
     * page shows only when it opens, plan v3).
     */
    public boolean treeOpen(Player player, AetherSkill.Category skill) {
        if (skill == null || !skill.leveled()) {
            return false;
        }
        if (skill != AetherSkill.Category.DUNGEON) {
            return true;
        }
        PlayerSkills skills = of(player);
        return skills.skillLevel(skill) > 1 || skills.skillXp(skill) > 0 || SkillTrees.spent(skill, skills.ranks) > 0;
    }

    /** Points the skill's level gives. */
    public int treePoints(Player player, AetherSkill.Category skill) {
        return SkillTrees.pointsAt(skillLevel(player, skill));
    }

    /** Points spent in a tree. */
    public int treeSpent(Player player, AetherSkill.Category skill) {
        return SkillTrees.spent(skill, of(player).ranks);
    }

    /** Points still free in a tree. */
    public int treeFree(Player player, AetherSkill.Category skill) {
        return SkillTrees.free(skill, skillLevel(player, skill), of(player).ranks);
    }

    /** Free points over every open tree (for "points to spend" hints). */
    public int treeFreeTotal(Player player) {
        int total = 0;
        for (AetherSkill.Category skill : SkillTrees.ORDER) {
            if (treeOpen(player, skill)) {
                total += treeFree(player, skill);
            }
        }
        return total;
    }

    /** Can this node take one more rank now, and if not, why. */
    public SkillTrees.Check treeCheck(Player player, TreeNode node) {
        if (node == null) {
            return SkillTrees.Check.TREE_CLOSED;
        }
        return SkillTrees.check(node, skillLevel(player, node.skill()), of(player).ranks, treeOpen(player, node.skill()));
    }

    /** Learns one rank of {@code node} when the rules allow it. Returns what the rules said. */
    public SkillTrees.Check learn(Player player, TreeNode node) {
        SkillTrees.Check check = treeCheck(player, node);
        if (check != SkillTrees.Check.OK) {
            return check;
        }
        PlayerSkills skills = of(player);
        skills.ranks.merge(node, 1, Integer::sum);
        dirty = true;
        refresh(player);
        // Miss Ledger's lesson and Hilde's Morningbell step wait for the first learned rank
        de.aetherion.items.util.QuestProgressHook.noteUsed(player, "AETHER_SKILL");
        return check;
    }

    /** Resets so far of a tree. */
    public int treeResets(Player player, AetherSkill.Category skill) {
        return of(player).resets.getOrDefault(skill, 0);
    }

    /** Coins the next reset of this tree costs (the first is free). */
    public long treeResetCost(Player player, AetherSkill.Category skill) {
        return SkillTrees.resetCost(treeSpent(player, skill), treeResets(player, skill));
    }

    public enum ResetResult { DONE, NOTHING_SPENT, NOT_ENOUGH_COINS }

    /** Gives every point of a tree back, for its price ({@link #treeResetCost}). */
    public ResetResult resetTree(Player player, AetherSkill.Category skill) {
        if (player == null || skill == null) {
            return ResetResult.NOTHING_SPENT;
        }
        int spent = treeSpent(player, skill);
        if (spent <= 0) {
            return ResetResult.NOTHING_SPENT;
        }
        long cost = treeResetCost(player, skill);
        if (cost > 0L && (coins == null || !coins.take(player, cost))) {
            return ResetResult.NOT_ENOUGH_COINS;
        }
        PlayerSkills skills = of(player);
        for (TreeNode node : TreeNode.of(skill)) {
            skills.ranks.remove(node);
        }
        skills.resets.merge(skill, 1, Integer::sum);
        dirty = true;
        refresh(player);
        return ResetResult.DONE;
    }

    /** DEV: every node of a tree at all three ranks, whatever the level (dev pages, stress bots). */
    public void maxTree(Player player, AetherSkill.Category skill) {
        if (player == null || skill == null) {
            return;
        }
        PlayerSkills skills = of(player);
        for (TreeNode node : TreeNode.of(skill)) {
            skills.ranks.put(node, TreeNode.RANKS);
        }
        dirty = true;
        refresh(player);
    }

    /** DEV: a tree back to nothing, resets not counted. */
    public void clearTree(Player player, AetherSkill.Category skill) {
        if (player == null || skill == null) {
            return;
        }
        PlayerSkills skills = of(player);
        for (TreeNode node : TreeNode.of(skill)) {
            skills.ranks.remove(node);
        }
        skills.resets.remove(skill);
        dirty = true;
        refresh(player);
    }

    /**
     * Learns nodes for a player in a plain order until the points run out (stress bots): the emblem first, then
     * tier by tier from the top lane. Returns the ranks learned.
     */
    public int learnGreedy(Player player, AetherSkill.Category skill) {
        int learned = 0;
        boolean progress = true;
        while (progress) {
            progress = false;
            for (int tier = 1; tier <= 5; tier++) {
                for (TreeNode node : TreeNode.of(skill)) {
                    if (node.tier() == tier && learn(player, node) == SkillTrees.Check.OK) {
                        learned++;
                        progress = true;
                    }
                }
            }
        }
        return learned;
    }

    // ================================================================================================ effects

    /** Weapon-ability cooldowns are multiplied by this: Combat and Dungeon Recharge together, at most 40% off. */
    public double rechargeFactor(Player player) {
        double cut = treeFraction(player, TreeNode.COMBAT_RECHARGE);
        if (de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            cut += treeFraction(player, TreeNode.DUNGEON_RECHARGE);
        }
        return 1.0d - Math.min(SkillTrees.RECHARGE_CAP, cut);
    }

    /** True on a lucky use: No Cooldown (Combat tree) makes the weapon ability ready again at once. */
    public boolean rollNoCooldown(Player player) {
        double chance = treeFraction(player, TreeNode.COMBAT_NO_COOLDOWN);
        return chance > 0.0d && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** True on a lucky melee hit: Double Strike (Combat tree) makes it count twice. */
    public boolean rollDoubleStrike(Player player) {
        double chance = treeFraction(player, TreeNode.COMBAT_DOUBLE_STRIKE);
        return chance > 0.0d && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** Extra damage share against a foe under 20% health (Finisher, Dungeon tree, on a floor); 0 elsewhere. */
    public double finisherBonus(Player player) {
        if (!de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            return 0.0d;
        }
        return treeFraction(player, TreeNode.DUNGEON_FINISHER);
    }

    private final Map<UUID, Long> secondChanceReadyAt = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Second Chance (Combat tree): true when the save is learned and ready, and then it starts its wait (5/4/3 min by
     * rank). Kept in memory only: a restart makes it ready again.
     */
    public boolean useSecondChance(Player player) {
        double minutes = treeValue(player, TreeNode.COMBAT_SECOND_CHANCE);
        if (minutes <= 0.0d) {
            return false;
        }
        long now = System.currentTimeMillis();
        Long ready = secondChanceReadyAt.get(player.getUniqueId());
        if (ready != null && now < ready) {
            return false;
        }
        secondChanceReadyAt.put(player.getUniqueId(), now + Math.round(minutes * 60_000.0d));
        return true;
    }

    /** True on a lucky kill: Double Loot (Combat tree) gives a monster's drops twice. */
    public boolean rollDoubleLoot(Player player) {
        double chance = treeFraction(player, TreeNode.COMBAT_DOUBLE_LOOT);
        return chance > 0.0d && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** Dash and roll carry this much further (Longer Dodge, the Combat emblem). */
    public double dodgeReach(Player player) {
        return 1.0d + treeFraction(player, TreeNode.COMBAT_LONGER_DODGE);
    }

    /** The dash's cooldown and the roll's recovery are multiplied by this (Dodge Recharge). */
    public double dodgeRecharge(Player player) {
        return 1.0d - treeFraction(player, TreeNode.COMBAT_DODGE_RECHARGE);
    }

    /** Share of dealt damage healed back: Combat and Dungeon Lifesteal together, at most 10%. */
    public double lifestealFraction(Player player) {
        double share = treeFraction(player, TreeNode.COMBAT_LIFESTEAL);
        if (de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            share += treeFraction(player, TreeNode.DUNGEON_LIFESTEAL);
        }
        return Math.min(SkillTrees.LIFESTEAL_CAP, share);
    }

    /** Spirit essence a kill puts into the vial catcher is multiplied by this (Spirit Essence, Combat tree). */
    public double essenceFactor(Player player) {
        return 1.0d + treeFraction(player, TreeNode.COMBAT_SPIRIT_ESSENCE);
    }

    /** Share of melee damage taken that hits the attacker back (Dungeon Thorns, on a floor). */
    public double reflectPercent(Player player) {
        if (!de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            return 0.0d;
        }
        return treeFraction(player, TreeNode.DUNGEON_THORNS);
    }

    /** Damage to a boss is multiplied by this (Combat Boss Damage, plus Dungeon Boss Slayer for floor bosses). */
    public double bossBonus(Player player) {
        double bonus = 1.0d + treeFraction(player, TreeNode.COMBAT_BOSS_DAMAGE);
        if (de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            bonus += treeFraction(player, TreeNode.DUNGEON_BOSS_SLAYER);
        }
        return bonus;
    }

    /** Dungeon gear XP is multiplied by this (Dungeon Gear XP, on a floor). */
    public double dungeonGearXpFactor(Player player) {
        if (!de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            return 1.0d;
        }
        return 1.0d + treeFraction(player, TreeNode.DUNGEON_GEAR_XP);
    }

    /** Natural health regen is multiplied by this (Health Regen, plus Dungeon Regen on a floor). */
    public double regenFactor(Player player) {
        double bonus = treeFraction(player, TreeNode.COMBAT_REGEN);
        if (de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            bonus += treeFraction(player, TreeNode.DUNGEON_REGEN);
        }
        return 1.0d + bonus;
    }

    // ------------------------------------------------------------------------------------------- bursts

    /**
     * The four burst nodes (Mining, Chop, Harvest, Fishing Burst): every so many ores, trees, crops or catches the
     * node fires for its seconds. Counted and kept in memory only.
     */
    private final Map<UUID, EnumMap<AetherSkill.Category, int[]>> burstCount = new ConcurrentHashMap<>();
    private final Map<UUID, EnumMap<AetherSkill.Category, Long>> burstUntil = new ConcurrentHashMap<>();

    /**
     * One more ore, tree, crop or catch for {@code node}'s burst; true when this one fired it (then it runs for the
     * node's seconds). Nothing counts without the node, and nothing counts while the burst runs.
     */
    public boolean burstStep(Player player, TreeNode node, int every) {
        double seconds = treeValue(player, node);
        if (player == null || seconds <= 0.0d || every <= 0) {
            return false;
        }
        AetherSkill.Category skill = node.skill();
        if (burstActive(player, skill)) {
            return false;
        }
        int[] count = burstCount.computeIfAbsent(player.getUniqueId(), id -> new EnumMap<>(AetherSkill.Category.class))
                .computeIfAbsent(skill, key -> new int[1]);
        if (++count[0] < every) {
            return false;
        }
        count[0] = 0;
        burstUntil.computeIfAbsent(player.getUniqueId(), id -> new EnumMap<>(AetherSkill.Category.class))
                .put(skill, System.currentTimeMillis() + Math.round(seconds * 1000.0d));
        return true;
    }

    /** True while this skill's burst runs for the player. */
    public boolean burstActive(Player player, AetherSkill.Category skill) {
        EnumMap<AetherSkill.Category, Long> until = player == null ? null : burstUntil.get(player.getUniqueId());
        Long end = until == null ? null : until.get(skill);
        return end != null && System.currentTimeMillis() < end;
    }

    /** A note under the compass for a node that just fired (a burst, Second Chance…), with a soft chime. */
    public void noteNode(Player player, TreeNode node, String rowEn, String rowDe) {
        if (player == null || !player.isOnline() || node == null) {
            return;
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.25f);
        boolean german = de.aetherion.core.exile.Say.german(player);
        net.kyori.adventure.text.format.TextColor gold = net.kyori.adventure.text.format.TextColor.color(0xE8C15A);
        net.kyori.adventure.text.Component title = net.kyori.adventure.text.Component.text(node.title(), gold);
        List<net.kyori.adventure.text.Component> rows = List.of(net.kyori.adventure.text.Component.text(
                german && rowDe != null ? rowDe : rowEn, net.kyori.adventure.text.format.NamedTextColor.GRAY));
        if (!de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.STAR, title, gold, rows,
                70)) {
            de.aetherion.core.api.ActionBarLane.show(player, title, 50);
        }
    }

    /** A burst just fired: says what it does and for how long. */
    public void noteBurst(Player player, TreeNode node, String whatEn, String whatDe) {
        boolean german = de.aetherion.core.exile.Say.german(player);
        String time = node.format(treeValue(player, node), german);
        noteNode(player, node, whatEn + " for " + time, whatDe + " für " + time);
    }

    // ------------------------------------------------------------------------------------------- Mining

    /** Ores toward Mining Burst. */
    public static final int MINING_BURST_EVERY = 50;

    /**
     * How much faster this block breaks with a pickaxe in hand: Faster Mining, Stone Breaker on plain rock, and the
     * running Mining Burst (+50%). 1.0 without a pickaxe or nodes.
     */
    public double miningSpeed(Player player, Material material) {
        if (!TreeHooks.holdsTool(player, AetherSkill.Category.MINING)) {
            return 1.0d;
        }
        double speed = 1.0d + treeFraction(player, TreeNode.MINING_FASTER);
        if (plainRock(material)) {
            speed += treeFraction(player, TreeNode.MINING_STONE_BREAKER);
        }
        if (burstActive(player, AetherSkill.Category.MINING)) {
            speed += 0.5d;
        }
        return speed;
    }

    /** Stone and the other plain rock Stone Breaker speeds up. */
    public static boolean plainRock(Material material) {
        if (material == null) {
            return false;
        }
        return switch (material) {
            case STONE, COBBLESTONE, DEEPSLATE, COBBLED_DEEPSLATE, ANDESITE, DIORITE, GRANITE, TUFF, CALCITE,
                 SANDSTONE, RED_SANDSTONE, NETHERRACK, BLACKSTONE, BASALT, SMOOTH_BASALT, END_STONE,
                 MOSSY_COBBLESTONE, DRIPSTONE_BLOCK -> true;
            default -> false;
        };
    }

    /** An ore was mined with a pickaxe: one step toward Mining Burst (says so when it fires). */
    public void noteOreMined(Player player) {
        if (burstStep(player, TreeNode.MINING_BURST, MINING_BURST_EVERY)) {
            noteBurst(player, TreeNode.MINING_BURST, "Mining 50% faster", "50 % schneller abbauen");
        }
    }

    /** True on a lucky ore: Double Ore drops it twice. */
    public boolean rollDoubleOre(Player player) {
        double chance = treeFraction(player, TreeNode.MINING_DOUBLE_ORE);
        return chance > 0.0d && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** Touching ores of the same kind an ore takes along (Vein Mining: 1/2/3). */
    public int veinExtra(Player player) {
        return (int) Math.round(treeValue(player, TreeNode.MINING_VEIN));
    }

    // ------------------------------------------------------------------------------------------- Farming

    /** Crops toward Harvest Burst. */
    public static final int HARVEST_BURST_EVERY = 150;

    /**
     * How many times a ripe crop's main yield pays out with a hoe in hand: three times on a Triple Crops roll, else
     * twice on a Double Crops roll, else once; a running Harvest Burst doubles it.
     */
    public int cropTimes(Player player) {
        if (!TreeHooks.holdsTool(player, AetherSkill.Category.FARMING)) {
            return 1;
        }
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        int times = 1;
        double triple = treeFraction(player, TreeNode.FARMING_TRIPLE_CROPS);
        double twice = treeFraction(player, TreeNode.FARMING_DOUBLE_CROPS);
        if (triple > 0.0d && random.nextDouble() < triple) {
            times = 3;
        } else if (twice > 0.0d && random.nextDouble() < twice) {
            times = 2;
        }
        if (burstActive(player, AetherSkill.Category.FARMING)) {
            times *= 2;
        }
        return times;
    }

    /** A ripe crop was harvested with a hoe: one step toward Harvest Burst (says so when it fires). */
    public void noteCropHarvested(Player player) {
        if (TreeHooks.holdsTool(player, AetherSkill.Category.FARMING)
                && burstStep(player, TreeNode.FARMING_HARVEST_BURST, HARVEST_BURST_EVERY)) {
            noteBurst(player, TreeNode.FARMING_HARVEST_BURST, "Every crop drops double", "Jede Ernte droppt doppelt");
        }
    }

    // ------------------------------------------------------------------------------------------- Fishing

    /** Catches toward Fishing Burst. */
    public static final int FISHING_BURST_EVERY = 20;

    /** True on a lucky catch: Double Catch lands a second fish. */
    public boolean rollDoubleCatch(Player player) {
        double chance = treeFraction(player, TreeNode.FISHING_DOUBLE_CATCH);
        return chance > 0.0d && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** A fish was landed: one step toward Fishing Burst (says so when it fires). */
    public void noteFishCaught(Player player) {
        if (burstStep(player, TreeNode.FISHING_BURST, FISHING_BURST_EVERY)) {
            noteBurst(player, TreeNode.FISHING_BURST, "Fish bite at once", "Fische beißen sofort");
        }
    }

    /**
     * Chance a drop of this gathering kind comes compacted (Compact Drops, Wood, Crops, Fish: 1/2/3%), only with the
     * kind's own loop.
     */
    public double compactBonus(Player player, boolean mining, boolean oak, boolean wheat, boolean fish) {
        double bonus = 0.0d;
        if (mining) {
            bonus += treeFraction(player, TreeNode.MINING_COMPACT);
        }
        if (oak) {
            bonus += treeFraction(player, TreeNode.FORAGING_COMPACT);
        }
        if (wheat) {
            bonus += treeFraction(player, TreeNode.FARMING_COMPACT);
        }
        if (fish) {
            bonus += treeFraction(player, TreeNode.FISHING_COMPACT);
        }
        return bonus;
    }

    /** A compact proc from a tree node: a soft bundle click, nothing written (the chat is for people). */
    public void noteCompactProc(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_INSERT, 0.55f, 1.1f);
    }

    public void refresh(Player player) {
        if (player != null && health != null) {
            health.refreshHealth(player);
        }
    }

    /**
     * Skill stats: the level bonus (plan v3) and the stat nodes of the trees, each where it counts. Stats of a
     * gathering skill count with that skill's tool in the main hand; Combat always; Dungeon in a dungeon; Foraging's
     * Air lane everywhere it is not blocked ({@link AirLane#open}).
     */
    @Override
    public double getStat(Player player, ItemCapability capability) {
        if (player == null || capability == null) {
            return 0.0d;
        }
        double total = 0.0d;
        if (capability == ItemCapability.DAMAGE || capability == ItemCapability.HEALTH) {
            total += AetherionLevel.milestoneStatBonus(accountLevel(player));
        }
        PlayerSkills skills = of(player);
        AetherSkill.Category held = TreeHooks.toolSkill(player.getInventory().getItemInMainHand());
        boolean dungeon = de.aetherion.items.dungeon.DungeonArmor.inDungeon(player);
        for (AetherSkill.Category skill : SkillTrees.ORDER) {
            if (SkillTrees.levelBonusStat(skill) != capability) {
                continue;
            }
            boolean counts = switch (skill) {
                case MINING, FORAGING, FARMING, FISHING -> held == skill;
                case DUNGEON -> dungeon;
                default -> true;
            };
            if (counts) {
                total += SkillTrees.levelBonus(skill, skills.skillLevel(skill));
            }
        }
        if (skills.ranks.isEmpty()) {
            return total;
        }
        Context context = null;
        for (Map.Entry<TreeNode, Integer> entry : skills.ranks.entrySet()) {
            TreeNode node = entry.getKey();
            if (!givesStat(node, capability)) {
                continue;
            }
            if (context == null) {
                context = new Context(player, held, dungeon);
            }
            if (context.counts(node)) {
                total += node.value(entry.getValue());
            }
        }
        return total;
    }

    /** Isle Harvest gives Fortune and Harvest; every other stat node gives its one stat. */
    private static boolean givesStat(TreeNode node, ItemCapability capability) {
        if (node.stat() == capability) {
            return true;
        }
        return node == TreeNode.FARMING_ISLE_HARVEST && capability == ItemCapability.HARVEST_SPREAD;
    }

    /** Where a player stands, looked up once per stat read. */
    private static final class Context {
        private final Player player;
        private final AetherSkill.Category held;
        private final boolean dungeon;

        Context(Player player, AetherSkill.Category held, boolean dungeon) {
            this.player = player;
            this.held = held;
            this.dungeon = dungeon;
        }

        boolean counts(TreeNode node) {
            boolean tool = held == node.skill();
            return switch (node.where()) {
                case ANYWHERE -> true;
                case TOOL -> tool;
                case DARK -> tool && WorldLight.isDark(player);
                case LULLVEINS -> tool && TreeHooks.inLullveins(player);
                case FARM_ISLE -> tool && de.aetherion.items.farming.FarmIsleHook.onIsle(player);
                case FISH_ISLE -> tool && de.aetherion.items.fishing.FishIsleHook.onIsle(player);
                case DUNGEON -> dungeon;
                case AIR -> AirLane.open(player);
            };
        }
    }

    // ================================================================================================ levels

    /** Clears every skill level/xp back to 1/0 and every tree. */
    public void wipeProgress(Player player) {
        if (player == null) {
            return;
        }
        of(player).wipe();
        dirty = true;
        refresh(player);
    }

    /** DEV: sets one skill to a level; the Aetherion pool moves by what that is worth. */
    public void setSkillLevel(Player player, AetherSkill.Category category, int level) {
        if (player == null || category == null || !category.leveled()) {
            return;
        }
        int before = accountLevel(player);
        PlayerSkills data = of(player);
        int from = data.skillLevel(category);
        int to = SkillProgression.clampLevel(level);
        long delta = SkillProgression.spentXp(to) - (SkillProgression.spentXp(from) + data.skillXp(category));
        data.pool = Math.max(0L, data.pool + delta);
        data.skillLevels.put(category, to);
        data.skillXp.put(category, 0);
        // a lower level gives fewer points: drop the tree when it holds more than the new level pays for
        if (SkillTrees.spent(category, data.ranks) > SkillTrees.pointsAt(to)) {
            for (TreeNode node : TreeNode.of(category)) {
                data.ranks.remove(node);
            }
        }
        dirty = true;
        refresh(player);
        announceAccountLevel(player, before);
    }

    /**
     * Admin/test grant straight into a skill. Runs the normal level-up path, so every moment (card, rarity, points,
     * Mastered) fires exactly as in play.
     */
    public void grantXpDirect(Player player, AetherSkill.Category skill, int amount) {
        if (player == null || skill == null || !skill.leveled() || amount <= 0) {
            return;
        }
        addSkillXp(player, skill, scaleXp(player, amount), true);
    }

    /** Level of a skill. Kept under its old name: Mining, Farming, Foraging, Fishing and Quests call it. */
    public int highestLevel(Player player, AetherSkill.Category category) {
        if (player == null || category == null) {
            return 1;
        }
        return skillLevel(player, category);
    }

    public int miningLevel(Player player) {
        return highestLevel(player, AetherSkill.Category.MINING);
    }

    public int fishingLevel(Player player) {
        return highestLevel(player, AetherSkill.Category.FISHING);
    }

    public void setLevelAll(Player player, int level) {
        if (player == null) {
            return;
        }
        for (AetherSkill.Category category : AetherSkill.Category.LEVELED) {
            setSkillLevel(player, category, level);
        }
    }

    public void grantFromBlock(Player player, Material material) {
        if (!canEarnXp(player) || material == null) {
            return;
        }
        if (isCrop(material)) {
            grant(player, AetherSkill.Category.FARMING, 4);
            return;
        }
        if (isWood(material)) {
            sharePetGather(player, 4);
            grant(player, AetherSkill.Category.FORAGING, 4);
            return;
        }
        int amount = miningXp(material);
        if (amount > 0) {
            sharePetGather(player, amount);
            grant(player, AetherSkill.Category.MINING, amount);
        }
    }

    public void grantFromFarm(Player player, int amount) {
        if (!canEarnXp(player) || amount <= 0) {
            return;
        }
        sharePetGather(player, amount);
        grant(player, AetherSkill.Category.FARMING, amount);
    }

    public void grantFromKill(LivingEntity victim, boolean boss) {
        grantFromKill(resolveKiller(victim), victim, boss);
    }

    public void grantFromKill(Player player, LivingEntity victim, boolean boss) {
        if (!canEarnXp(player) || victim == null) {
            return;
        }
        int amount = 6 + (int) Math.max(0, victim.getMaxHealth() / 8.0);
        if (de.aetherion.items.world.WildlifeLooks.isSturdy(victim)) {
            amount = Math.max(amount + 4, (int) Math.round(amount * 1.4));
        }
        if (boss) {
            amount += 25;
        }
        grant(player, AetherSkill.Category.COMBAT, amount);
        // Dungeon skill: kills on a floor teach it too. The Aetherion pool already counted this kill once through
        // Combat.
        if (de.aetherion.items.dungeon.DungeonArmor.inDungeon(player)) {
            addSkillXp(player, AetherSkill.Category.DUNGEON,
                    withXpNode(player, AetherSkill.Category.DUNGEON, scaleXp(player, amount)), false);
        }
    }

    public void grantFromFish(Player player, int amount) {
        if (!canEarnXp(player) || amount <= 0) {
            return;
        }
        sharePetGather(player, amount);
        grant(player, AetherSkill.Category.FISHING, Math.max(1, amount));
    }

    /**
     * Minigame bonus XP (perfect timing, streaks, cleared events) for a skill. No pet share — the base grant already
     * fed pets once for this action.
     */
    public void grantGatherBonus(Player player, AetherSkill.Category category, int amount) {
        if (!canEarnXp(player) || category == null || amount <= 0) {
            return;
        }
        grant(player, category, amount);
    }

    /**
     * Action-bar read of a skill: {@code Foraging 34 ▮▮▮▮▯▯▯▯▯▯}. Gathering loops append it to their success beat.
     * Never {@code null} for a skill.
     */
    public String loopCredit(Player player, AetherSkill.Category category) {
        if (player == null || category == null || !category.leveled()) {
            return null;
        }
        int level = skillLevel(player, category);
        String name = SkillProgression.rarity(level).getChatColor() + category.plain();
        if (SkillProgression.isMax(level)) {
            return name + " §dMAX";
        }
        return name + " §f" + level + " "
                + SkillProgression.miniBar(SkillProgression.levelFill(level, skillXp(player, category)), "§a");
    }

    public void save() {
        // Merge into disk so shared network YAMLs keep offline players from the other JVM.
        YamlConfiguration config = file.exists()
                ? YamlConfiguration.loadConfiguration(file)
                : new YamlConfiguration();
        data.forEach((id, skills) -> {
            String path = "players." + id;
            // the whole section is written fresh: the old talent keys (slots, presets, progress, kept …) drop out
            config.set(path, null);
            config.set(path + ".bonusXp", skills.bonusXp);
            config.set(path + ".claimedShardLevel", skills.claimedShardLevel);
            String v2 = path + ".v2";
            for (AetherSkill.Category category : AetherSkill.Category.LEVELED) {
                config.set(v2 + ".skills." + category.key() + ".level", skills.skillLevel(category));
                config.set(v2 + ".skills." + category.key() + ".xp", skills.skillXp(category));
            }
            config.set(v2 + ".pool", skills.pool);
            config.set(v2 + ".legacyPool", Math.max(0L, skills.legacyPool));
            for (Map.Entry<TreeNode, Integer> rank : skills.ranks.entrySet()) {
                if (rank.getValue() != null && rank.getValue() > 0) {
                    config.set(v2 + ".tree." + rank.getKey().id(), Math.min(TreeNode.RANKS, rank.getValue()));
                }
            }
            for (Map.Entry<AetherSkill.Category, Integer> reset : skills.resets.entrySet()) {
                if (reset.getValue() != null && reset.getValue() > 0) {
                    config.set(v2 + ".treeResets." + reset.getKey().key(), reset.getValue());
                }
            }
        });
        try {
            AtomicYaml.save(config, file, plugin.getLogger());
            dirty = false;
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not save skills.yml: " + exception.getMessage());
        }
    }

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    /** The skill of the activity gets the XP (more with its XP node), and the Aetherion Level gets it once. */
    private void grant(Player player, AetherSkill.Category category, int amount) {
        if (player == null || category == null || amount <= 0 || !category.leveled()) {
            return;
        }
        addSkillXp(player, category, withXpNode(player, category, scaleXp(player, amount)), true);
    }

    /** Skill XP with the tree's XP node (Mining XP, Foraging XP … +5/10/15%). */
    private int withXpNode(Player player, AetherSkill.Category category, int amount) {
        TreeNode node = switch (category) {
            case MINING -> TreeNode.MINING_XP;
            case FORAGING -> TreeNode.FORAGING_XP;
            case FARMING -> TreeNode.FARMING_XP;
            case FISHING -> TreeNode.FISHING_XP;
            case DUNGEON -> TreeNode.DUNGEON_XP;
            default -> null;
        };
        double bonus = node == null ? 0.0d : treeFraction(player, node);
        if (bonus <= 0.0d) {
            return amount;
        }
        double raised = amount * (1.0d + bonus);
        int whole = (int) raised;
        // fractions are paid by chance, so small grants (3 XP a stone) still get their share on average
        if (java.util.concurrent.ThreadLocalRandom.current().nextDouble() < raised - whole) {
            whole++;
        }
        return whole;
    }

    private boolean canEarnXp(Player player) {
        return player != null && player.getGameMode() != GameMode.SPECTATOR;
    }

    private void sharePetGather(Player player, int amount) {
        if (player == null || amount <= 0) {
            return;
        }
        org.bukkit.plugin.Plugin mobs = Bukkit.getPluginManager().getPlugin("AetherMobs");
        if (mobs == null || !mobs.isEnabled()) {
            return;
        }
        try {
            mobs.getClass()
                    .getMethod("shareGatherExperience", Player.class, int.class)
                    .invoke(mobs, player, amount);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static Player resolveKiller(LivingEntity victim) {
        if (victim == null) {
            return null;
        }
        Player killer = victim.getKiller();
        if (killer != null) {
            return killer;
        }
        EntityDamageEvent cause = victim.getLastDamageCause();
        if (!(cause instanceof EntityDamageByEntityEvent damage)) {
            return null;
        }
        Entity damager = damage.getDamager();
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }
        return null;
    }

    /**
     * EXP a skill level pays outright. 20 until 2026-12-06: Robb's fourth run reached Level 14 on a Morningbell
     * speedrun ("viel zu schnell"; 10 to 15 is for those who do everything there). Fourteen early skill levels were
     * 280 EXP of that; at 12 they are 168.
     */
    public static final int SKILL_LEVEL_EXP = 12;
    /** Our own sounds (pack: sounds_ui.json; they point at stand-ins until the recorded ones are in). */
    private static final String SOUND_LEVEL_UP = "aetherion:ui.level_up";
    private static final String SOUND_LEVEL_UP_BIG = "aetherion:ui.level_up_big";
    private static final String SOUND_SKILL_UP = "aetherion:ui.skill_up";

    private int scaleXp(Player player, int amount) {
        if (plugin.xpBoost() == null) {
            return amount;
        }
        return plugin.xpBoost().scale(player, amount);
    }

    /**
     * One skill gains XP: levels, the level-up beat and (when {@code feedPool}) the Aetherion pool. XP past the top
     * level still feeds the Aetherion Level, so every action keeps counting.
     */
    private void addSkillXp(Player player, AetherSkill.Category category, int amount, boolean feedPool) {
        if (player == null || category == null || !category.leveled() || amount <= 0) {
            return;
        }
        PlayerSkills data = of(player);
        int accountBefore = accountLevel(player);
        if (feedPool) {
            data.pool += amount;
        }
        int level = data.skillLevel(category);
        int startLevel = level;
        if (!SkillProgression.isMax(level)) {
            int xp = data.skillXp(category) + amount;
            int needed = SkillProgression.xpToNext(level);
            while (xp >= needed && needed > 0 && level < SkillProgression.MAX_LEVEL) {
                xp -= needed;
                level++;
                needed = SkillProgression.xpToNext(level);
            }
            if (SkillProgression.isMax(level)) {
                xp = 0;
            }
            data.skillLevels.put(category, level);
            data.skillXp.put(category, xp);
        }
        SkillSession.note(player, category, amount, level - startLevel);
        dirty = true;
        if (level > startLevel) {
            // 2026-12-05 (Robb: "die skills zu leveln, bringt immer exp. wir zeigen an, man levelt skills, aber man
            // selbst levelt gar nich"): every skill level pays Aetherion EXP outright, on top of the slow share the
            // skill's own XP feeds into the pool. The level card says how much.
            data.bonusXp += (long) SKILL_LEVEL_EXP * (level - startLevel);
            de.aetherion.items.hud.StatusPanel.gained(player, (long) SKILL_LEVEL_EXP * (level - startLevel));
            queueLevelBeat(player, category, startLevel, level);
        }
        announceAccountLevel(player, accountBefore);
        if (level > startLevel) {
            refresh(player);
        }
    }

    /**
     * Level-ups land next tick as one beat per skill: a small card for a plain level, a big card for a new rarity
     * or Mastered. A new point says so on either. Several skills in one tick share the beat instead of stacking
     * cards.
     */
    private void queueLevelBeat(Player player, AetherSkill.Category skill, int from, int to) {
        if (player == null || skill == null || to <= from) {
            return;
        }
        UUID id = player.getUniqueId();
        List<LevelBeat> beats = pendingBeats.computeIfAbsent(id, ignored -> new ArrayList<>());
        LevelBeat existing = null;
        for (LevelBeat beat : beats) {
            if (beat.skill == skill) {
                existing = beat;
                break;
            }
        }
        if (existing != null) {
            existing.from = Math.min(existing.from, from);
            existing.to = Math.max(existing.to, to);
        } else {
            beats.add(new LevelBeat(skill, from, to));
        }
        if (beatFlushQueued.add(id)) {
            plugin.getServer().getScheduler().runTask(plugin, () -> flushLevelBeats(id));
        }
    }

    private void flushLevelBeats(UUID id) {
        beatFlushQueued.remove(id);
        List<LevelBeat> beats = pendingBeats.remove(id);
        Player player = Bukkit.getPlayer(id);
        if (beats == null || beats.isEmpty() || player == null || !player.isOnline()) {
            return;
        }
        // The loudest beat leads; level-ups of other skills ride along as rows.
        beats.sort(Comparator.comparingInt(LevelBeat::rank).reversed());
        LevelBeat lead = beats.get(0);
        List<String> extra = new ArrayList<>();
        for (int i = 1; i < beats.size(); i++) {
            LevelBeat other = beats.get(i);
            String row = levelColor(other.to) + other.skill.plain() + " §f" + other.to;
            int points = pointsGained(player, other);
            if (points > 0) {
                row += " §8· " + pointsRow(player, other.skill, points);
            }
            extra.add(row);
        }
        // the EXP these levels pay is told beside the EXP bar (StatusPanel.gained), not as one more row here
        playBeat(player, lead, extra);
    }

    private int pointsGained(Player player, LevelBeat beat) {
        if (!treeOpen(player, beat.skill)) {
            return 0;
        }
        return SkillTrees.pointsBetween(beat.from, beat.to);
    }

    /** "+1 Mining point" in the card's ink. */
    private static String pointsRow(Player player, AetherSkill.Category skill, int points) {
        String en = "§6+" + points + " " + skill.plain() + (points == 1 ? " point" : " points");
        String de = "§6+" + points + " " + skill.plain() + (points == 1 ? "-Punkt" : "-Punkte");
        return t(player, en, de);
    }

    private static String levelColor(int level) {
        return SkillProgression.rarity(level).getChatColor().toString();
    }

    private void playBeat(Player player, LevelBeat beat, List<String> extra) {
        AetherSkill.Category skill = beat.skill;
        Rarity rarity = SkillProgression.rarity(beat.to);
        String name = rarity.getChatColor() + skill.plain();
        int rank = beat.rank();
        int points = pointsGained(player, beat);
        List<String> rows = new ArrayList<>();
        String header;
        String title;
        String accent;
        switch (rank) {
            case LevelBeat.RANK_MASTERED -> {
                header = t(player, "Skill mastered", "Skill gemeistert");
                title = name + " " + SkillProgression.MAX_LEVEL;
                accent = "§d";
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.0f);
                player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.6f, 1.2f);
                rarityRing(player, rarity);
            }
            case LevelBeat.RANK_RARITY -> {
                header = t(player, "New rarity", "Neue Seltenheit");
                title = name + " " + beat.to + " §8· " + rarity.getChatColor() + SkillProgression.rarityName(rarity);
                accent = rarity.getChatColor().toString();
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.65f, 1.3f);
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.2f);
                rarityRing(player, rarity);
            }
            default -> {
                header = null;
                title = name + " §f" + beat.to;
                accent = "§a";
                player.playSound(player.getLocation(), SOUND_SKILL_UP, org.bukkit.SoundCategory.MASTER, 0.6f,
                        points > 0 ? 1.12f : 1.0f);
            }
        }
        if (points > 0) {
            rows.add(pointsRow(player, skill, points));
        }
        // Rarity seals pay out right away (coins + Shards); no claim line in chat.
        if (rank == LevelBeat.RANK_RARITY || rank == LevelBeat.RANK_MASTERED) {
            SkillSeals.claimQuiet(player, skill, rows);
        }
        rows.addAll(extra);
        String next = points > 0 || treeFreeTotal(player) > 0
                ? t(player, "§8Journal › Character › Skills", "§8Journal › Charakter › Skills")
                : nextPointLine(player, skill, beat.to);
        boolean big = rank != LevelBeat.RANK_NONE;
        boolean shown = big
                ? de.aetherion.items.util.CardsBridge.big(player, header, title, rows, null, next, accent, null)
                : de.aetherion.items.util.CardsBridge.note(player, "▲", title, rows, next);
        if (!shown) {
            // No cards for this player: one short action-bar line, the rows only in chat when they matter.
            ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize("§d▲ " + title));
            if (big) {
                for (String row : rows) {
                    player.sendMessage(row);
                }
            }
        }
    }

    /** "Next point at Mining 57" for the small level card; nothing at the top. */
    private String nextPointLine(Player player, AetherSkill.Category skill, int level) {
        if (!treeOpen(player, skill)) {
            return null;
        }
        int next = SkillTrees.nextPointLevel(level);
        if (next < 0) {
            return null;
        }
        return t(player, "§8Next point at " + skill.plain() + " " + next,
                "§8Nächster Punkt bei " + skill.plain() + " " + next);
    }

    private static String t(Player player, String en, String german) {
        return de.aetherion.core.exile.Say.t(player, en, german);
    }

    private static void showTitle(Player player, String title, String subtitle) {
        var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
        HudStage.title(player, net.kyori.adventure.title.Title.title(
                legacy.deserialize(title),
                legacy.deserialize(subtitle),
                net.kyori.adventure.title.Title.Times.times(
                        java.time.Duration.ofMillis(120),
                        java.time.Duration.ofMillis(1700),
                        java.time.Duration.ofMillis(400)
                )
        ));
    }

    /** A ring in the rarity's colour round the player's feet: a display effect only they see (no particles). */
    private static void rarityRing(Player player, Rarity rarity) {
        org.bukkit.Location base = player.getLocation().add(0, 0.15, 0);
        org.bukkit.Color color = rarity.getArmorColor();
        try {
            de.aetherion.core.api.Vfx.only(player, () -> {
                de.aetherion.core.api.Vfx.ring(base, color, 1.8, 16);
                de.aetherion.core.api.Vfx.pillar(base, color, 0.5, 2.2, 14);
            });
        } catch (LinkageError | RuntimeException ignored) {
            // no display effects on this server: the card and the sound carry the moment
        }
    }

    private static final class LevelBeat {
        static final int RANK_NONE = 0;
        static final int RANK_RARITY = 2;
        static final int RANK_MASTERED = 3;

        final AetherSkill.Category skill;
        int from;
        int to;

        LevelBeat(AetherSkill.Category skill, int from, int to) {
            this.skill = skill;
            this.from = from;
            this.to = to;
        }

        int rank() {
            if (SkillProgression.isMax(to) && !SkillProgression.isMax(from)) {
                return RANK_MASTERED;
            }
            if (SkillProgression.rarityTier(to) > SkillProgression.rarityTier(from)) {
                return RANK_RARITY;
            }
            return RANK_NONE;
        }
    }

    /**
     * The small popup under the compass for the world pace (Robb: "mit kleinem Pop-up rechts oben, so im Sinne von,
     * ey, hast du jetzt Speedboost"); one chat line where the pack-drawn HUD is off.
     */
    private void worldPaceNote(Player player) {
        String title = t(player, "World pace", "Weltschritt");
        String row = t(player, "You walk faster from now on. For good.", "Du läufst ab jetzt schneller. Dauerhaft.");
        boolean shown = false;
        try {
            var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
            shown = de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.ARROW,
                    legacy.deserialize(title), net.kyori.adventure.text.format.NamedTextColor.AQUA,
                    List.of(legacy.deserialize("§7" + row)), 160);
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core without the notes: the chat line below says it
        }
        if (!shown) {
            player.sendMessage("§b✦ " + title + " §8· §7" + row);
        }
    }

    private void announceAccountLevel(Player player, int previous) {
        int current = accountLevel(player);
        if (current <= previous) {
            return;
        }
        // Keep reward lines contiguous — flush level-up after the reward block.
        if (inRewardBatch(player)) {
            deferredAccountFrom.merge(player.getUniqueId(), previous, Math::min);
            return;
        }
        announceAccountLevelNow(player, previous);
    }

    /**
     * Aetherion Level up: a small card for a plain level, a big card when a gate opens (auto pickup, the island,
     * the Exile) or a new rank. Nothing in chat when cards are on.
     */
    private void announceAccountLevelNow(Player player, int previous) {
        int current = accountLevel(player);
        if (current <= previous) {
            return;
        }
        List<String> rows = new ArrayList<>();
        boolean big = false;
        if (AetherionLevel.titleTier(current) > AetherionLevel.titleTier(previous)) {
            rows.add(t(player, "§eNew rank: ", "§eNeuer Rang: ") + AetherionLevel.coloredTitle(current));
            big = true;
        }
        for (String gate : gatesBetween(player, previous, current)) {
            rows.add(gate);
            big = true;
        }
        if (plugin.ranks() != null) {
            plugin.ranks().syncProgression(player, current);
        }
        int statBefore = AetherionLevel.milestoneStatBonus(previous);
        int statAfter = AetherionLevel.milestoneStatBonus(current);
        if (statAfter > statBefore) {
            int gain = statAfter - statBefore;
            rows.add(t(player, "§a+" + gain + " Damage §8· §c+" + gain + " Health",
                    "§a+" + gain + " Schaden §8· §c+" + gain + " Leben"));
            refresh(player);
        }
        // World pace (faster walk, a slightly higher jump) kicks in at Lv.3. It used to arrive without a word
        // (2026-12-03, David's playtest: "manchmal bekommt man irgendwie einfach moving speed, das ist ominös"):
        // the card now says so.
        if (previous < 3 && current >= 3) {
            refresh(player);
            worldPaceNote(player);
        }
        claimLevelShards(player, rows);
        String title = "§6Level " + AetherionLevel.coloredLevel(current);
        String next = nextGateLine(player, current);
        // 2026-12-06 (Robb's fourth run: "ein Level-Up ... sollte auch so ein kleiner MMORPG-Moment sein mit Sound"):
        // every level raises the banner top middle ("Level 5", drawn by the pack, fixed on the screen), plays the
        // level-up sound and sends a gold ring up round the player (display effects, no particles). What the level
        // opened follows as before: a note under the compass, or the big card when a gate opened.
        boolean moment = false;
        try {
            if (de.aetherion.core.api.HudCanvas.draws(player)) {
                try {
                    de.aetherion.core.api.HudStage.burst(player, "Level " + current, t(player, "Level up", "Level-Up"));
                } catch (LinkageError older) {
                    de.aetherion.core.api.HudStage.banner(player, "Level " + current, t(player, "Level up", "Level-Up"));
                }
                moment = true;
            }
            org.bukkit.Location feet = player.getLocation().add(0, 0.1, 0);
            org.bukkit.Color gold = org.bukkit.Color.fromRGB(0xFFC64A);
            de.aetherion.core.api.Vfx.ring(feet, gold, 1.6, 14);
            de.aetherion.core.api.Vfx.pillar(feet, gold, 0.55, big ? 3.2 : 2.4, big ? 22 : 16);
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: the card below says it alone
        }
        boolean shown;
        if (big) {
            shown = de.aetherion.items.util.CardsBridge.big(player, t(player, "Level up", "Level-Up"), title, rows, null, next, "§6", null);
        } else if (moment && rows.isEmpty()) {
            // the banner is the whole moment: no second popup for a plain level
            shown = true;
        } else {
            shown = de.aetherion.items.util.CardsBridge.note(player, "✦", title, rows, next);
        }
        player.playSound(player.getLocation(), big || current % 10 == 0 ? SOUND_LEVEL_UP_BIG : SOUND_LEVEL_UP,
                org.bukkit.SoundCategory.MASTER, 0.9f, 1.0f);
        if (!shown) {
            player.sendMessage("§6Level §f" + previous + " §7→ " + AetherionLevel.coloredLevel(current));
            for (String row : rows) {
                player.sendMessage("§8   " + row);
            }
            int autoPickup = de.aetherion.items.listener.AutoPickupListener.UNLOCK_LEVEL;
            if (previous < autoPickup && current >= autoPickup) {
                showTitle(player, "§bAUTO PICKUP", t(player, "§7Drops find you now", "§7Drops fliegen jetzt zu dir"));
            }
        }
        AetherionItems items = AetherionItems.getInstance();
        if (items != null && items.xpBarSync() != null) {
            items.xpBarSync().sync(player);
        }
    }

    /** What opens between two Aetherion Levels, one card row each. Only gates that exist in code. */
    private List<String> gatesBetween(Player player, int from, int to) {
        List<String> rows = new ArrayList<>();
        int autoPickup = de.aetherion.items.listener.AutoPickupListener.UNLOCK_LEVEL;
        if (from < autoPickup && to >= autoPickup) {
            rows.add(t(player, "§b✚ Auto pickup: drops fly to you", "§b✚ Auto-Pickup: Drops fliegen zu dir"));
        }
        int island = de.aetherion.items.progress.ProgressionService.ISLAND_LEVEL;
        if (from < island && to >= island) {
            rows.add(t(player, "§6✚ Your own island, guilds and Compacting", "§6✚ Eigene Insel, Gilden und Verdichten"));
        }
        int guild = de.aetherion.items.progress.ProgressionService.GUILD_LEVEL;
        if (from < guild && to >= guild) {
            rows.add(t(player, "§5✚ The Exile (after the Pathwarden) and founding a guild",
                    "§5✚ Das Exil (nach dem Pathwarden) und eine Gilde gründen"));
        }
        return rows;
    }

    /** The next gate above {@code level}, as the muted last line of a level card. */
    private String nextGateLine(Player player, int level) {
        int next = Integer.MAX_VALUE;
        String what = null;
        int autoPickup = de.aetherion.items.listener.AutoPickupListener.UNLOCK_LEVEL;
        if (autoPickup > level) {
            next = autoPickup;
            what = t(player, "auto pickup", "Auto-Pickup");
        }
        int island = de.aetherion.items.progress.ProgressionService.ISLAND_LEVEL;
        if (island > level && island <= next) {
            next = island;
            what = t(player, "your own island", "eigene Insel");
        }
        int guild = de.aetherion.items.progress.ProgressionService.GUILD_LEVEL;
        if (guild > level && guild <= next) {
            next = guild;
            what = t(player, "the Exile", "das Exil");
        }
        if (what == null) {
            return null;
        }
        return t(player, "§8Next at " + next + ": §7" + what, "§8Als Nächstes bei " + next + ": §7" + what);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        claimLevelShards(player);
        refresh(player);
        if (plugin.ranks() != null) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    plugin.ranks().syncProgression(player, accountLevel(player));
                }
            }, 40L);
        }
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        pendingBeats.remove(id);
        beatFlushQueued.remove(id);
        lastContext.remove(id);
        SkillSession.forget(id);
        saveIfDirty();
    }

    public void claimLevelShards(Player player) {
        claimLevelShards(player, null);
    }

    /**
     * Pays the Aether Shards for every 25th Aetherion Level not yet paid. With {@code rows} the lines go into the
     * level card; without (login) they go to chat once.
     */
    public void claimLevelShards(Player player, List<String> rows) {
        if (player == null || plugin.getShards() == null) {
            return;
        }
        PlayerSkills skills = of(player);
        int current = accountLevel(player);
        int claimed = skills.claimedShardLevel;
        int milestones = 0;
        long totalShards = 0L;
        int lastMilestone = claimed;
        for (int milestone = AetherionLevel.TITLE_EVERY; milestone <= current; milestone += AetherionLevel.TITLE_EVERY) {
            if (milestone <= claimed) {
                continue;
            }
            totalShards += AetherionLevel.SHARD_MILESTONE;
            milestones++;
            lastMilestone = milestone;
        }
        if (milestones <= 0) {
            return;
        }
        plugin.getShards().add(player, totalShards);
        skills.claimedShardLevel = lastMilestone;
        dirty = true;
        String line = t(player, "§b+" + totalShards + " Aether Shards §8· §7every 25 levels",
                "§b+" + totalShards + " Aether-Splitter §8· §7alle 25 Level");
        if (rows != null) {
            rows.add(line);
            return;
        }
        player.sendMessage(line);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.7f);
    }

    /**
     * Once a second: when the place a player's context-bound stats depend on changes (dark, Lullveins, the isles, a
     * dungeon, the Air lane), health and speed are measured again so the new numbers apply at once.
     */
    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerSkills skills = data.get(player.getUniqueId());
            if (skills == null || skills.ranks.isEmpty()) {
                continue;
            }
            int context = (WorldLight.isDark(player) ? 1 : 0)
                    | (TreeHooks.inLullveins(player) ? 2 : 0)
                    | (de.aetherion.items.dungeon.DungeonArmor.inDungeon(player) ? 4 : 0)
                    | (AirLane.open(player) ? 8 : 0);
            Integer before = lastContext.put(player.getUniqueId(), context);
            if (before != null && before != context) {
                refresh(player);
            }
        }
    }

    public void reloadFromDisk() {
        load();
    }

    public void overlayPlayerFromDisk(UUID playerId) {
        if (playerId == null || !file.isFile()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = config.getConfigurationSection("players");
        if (section == null || !section.contains(playerId.toString())) {
            return;
        }
        loadPlayer(section, playerId.toString());
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = config.getConfigurationSection("players");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            loadPlayer(section, key);
        }
    }

    private void loadPlayer(ConfigurationSection section, String key) {
        try {
            UUID id = UUID.fromString(key);
            PlayerSkills skills = new PlayerSkills();
            skills.bonusXp = section.getLong(key + ".bonusXp");
            skills.claimedShardLevel = section.getInt(key + ".claimedShardLevel");
            ConfigurationSection v2 = section.getConfigurationSection(key + ".v2");
            if (v2 != null) {
                for (AetherSkill.Category category : AetherSkill.Category.LEVELED) {
                    skills.skillLevels.put(category,
                            SkillProgression.clampLevel(v2.getInt("skills." + category.key() + ".level", 1)));
                    skills.skillXp.put(category, Math.max(0, v2.getInt("skills." + category.key() + ".xp", 0)));
                }
                skills.pool = Math.max(0L, v2.getLong("pool"));
                skills.legacyPool = Math.max(0L, v2.getLong("legacyPool"));
                ConfigurationSection tree = v2.getConfigurationSection("tree");
                if (tree != null) {
                    for (String nodeId : tree.getKeys(false)) {
                        TreeNode node = TreeNode.byId(nodeId);
                        int rank = Math.max(0, Math.min(TreeNode.RANKS, tree.getInt(nodeId)));
                        if (node != null && rank > 0) {
                            skills.ranks.put(node, rank);
                        }
                    }
                }
                ConfigurationSection resets = v2.getConfigurationSection("treeResets");
                if (resets != null) {
                    for (String skillKey : resets.getKeys(false)) {
                        AetherSkill.Category skill = AetherSkill.Category.byKey(skillKey);
                        if (skill != null) {
                            skills.resets.put(skill, Math.max(0, resets.getInt(skillKey)));
                        }
                    }
                }
            }
            data.put(id, skills);
        } catch (IllegalArgumentException ignored) {
        }
    }

    /**
     * One-shot offline wipe: drop UUIDs into {@code wipe-skills-on-boot.yml} under {@code players:},
     * then restart. Survives an in-memory {@code onDisable} save that would otherwise restore levels.
     */
    private void applyPendingWipes() {
        File pending = new File(plugin.getDataFolder(), "wipe-skills-on-boot.yml");
        if (!pending.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(pending);
        List<String> raw = config.getStringList("players");
        if (raw.isEmpty()) {
            // allow bare UUID lines under root key "uuids" too
            raw = config.getStringList("uuids");
        }
        int wiped = 0;
        for (String entry : raw) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            try {
                UUID id = UUID.fromString(entry.trim());
                PlayerSkills skills = data.computeIfAbsent(id, ignored -> new PlayerSkills());
                skills.wipe();
                wiped++;
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (wiped > 0) {
            dirty = true;
            save();
            plugin.getLogger().info("Wiped skill progress for " + wiped + " player(s) from wipe-skills-on-boot.yml");
        }
        if (!pending.delete()) {
            plugin.getLogger().warning("Could not delete wipe-skills-on-boot.yml — remove it manually.");
        }
    }

    private static boolean isWood(Material material) {
        return Tag.LOGS.isTagged(material) || Tag.PLANKS.isTagged(material);
    }

    private static boolean isCrop(Material material) {
        return de.aetherion.items.farming.Crops.isCrop(material);
    }

    private static int miningXp(Material material) {
        String name = material.name();
        if (material == Material.ANCIENT_DEBRIS
                || material == Material.DIAMOND_ORE
                || material == Material.DEEPSLATE_DIAMOND_ORE
                || material == Material.EMERALD_ORE
                || material == Material.DEEPSLATE_EMERALD_ORE
                || material == Material.DIAMOND_BLOCK
                || material == Material.EMERALD_BLOCK
                || material == Material.NETHERITE_BLOCK) {
            return 18;
        }
        if (material == Material.AMETHYST_CLUSTER) {
            return 12;
        }
        if (HarvestRules.fullMineralBlock(material)) {
            return 14;
        }
        if (name.contains("_ORE") || material == Material.NETHER_QUARTZ_ORE) {
            return 8;
        }
        if (material == Material.COBBLESTONE
                || material == Material.STONE
                || material == Material.DEEPSLATE
                || material == Material.COBBLED_DEEPSLATE
                || material == Material.GRANITE
                || material == Material.DIORITE
                || material == Material.ANDESITE
                || material == Material.TUFF
                || material == Material.NETHERRACK
                || material == Material.END_STONE
                || material == Material.BLACKSTONE
                || material == Material.BASALT
                || material == Material.SMOOTH_BASALT
                || material == Material.GRAVEL
                || material == Material.SANDSTONE
                || material == Material.OBSIDIAN
                || material == Material.CALCITE
                || material == Material.DRIPSTONE_BLOCK) {
            return 3;
        }
        return 0;
    }

    public static final class PlayerSkills {
        /** One level per skill. */
        private final EnumMap<AetherSkill.Category, Integer> skillLevels = new EnumMap<>(AetherSkill.Category.class);
        private final EnumMap<AetherSkill.Category, Integer> skillXp = new EnumMap<>(AetherSkill.Category.class);
        /** Skill XP earned since v2, raw; feeds the Aetherion Level. */
        private long pool;
        /** Raw talent XP before v2 (carried over once on 2026-11-27). New players start at 0. */
        private long legacyPool;
        private long bonusXp;
        private int claimedShardLevel;
        /** Ranks learned per tree node (1..3; absent = 0). */
        private final EnumMap<TreeNode, Integer> ranks = new EnumMap<>(TreeNode.class);
        /** Resets done per tree (the first is free). */
        private final EnumMap<AetherSkill.Category, Integer> resets = new EnumMap<>(AetherSkill.Category.class);

        PlayerSkills() {
        }

        int skillLevel(AetherSkill.Category category) {
            if (category == null || !category.leveled()) {
                return 1;
            }
            return SkillProgression.clampLevel(skillLevels.getOrDefault(category, 1));
        }

        int skillXp(AetherSkill.Category category) {
            if (category == null || !category.leveled()) {
                return 0;
            }
            return Math.max(0, skillXp.getOrDefault(category, 0));
        }

        /** Ranks per node, read-only. */
        public Map<TreeNode, Integer> ranks() {
            return java.util.Collections.unmodifiableMap(ranks);
        }

        long carried() {
            return legacyPool;
        }

        /** Back to a fresh start: levels, pool, trees. */
        void wipe() {
            skillLevels.clear();
            skillXp.clear();
            pool = 0L;
            legacyPool = 0L;
            ranks.clear();
            resets.clear();
        }

        /** Test hook: set a level straight. */
        void level(AetherSkill.Category category, int level) {
            skillLevels.put(category, SkillProgression.clampLevel(level));
        }

        /** Test hook: set a rank straight. */
        void rank(TreeNode node, int rank) {
            if (rank <= 0) {
                ranks.remove(node);
            } else {
                ranks.put(node, Math.min(TreeNode.RANKS, rank));
            }
        }
    }

    /** Full skill wipe for online or offline — RAM + skills.yml key removed. */
    public void wipePlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        Player online = org.bukkit.Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            wipeProgress(online);
            data.remove(playerId);
        } else {
            data.remove(playerId);
        }
        YamlConfiguration config = file.exists()
                ? YamlConfiguration.loadConfiguration(file)
                : new YamlConfiguration();
        config.set("players." + playerId, null);
        try {
            AtomicYaml.save(config, file, plugin.getLogger());
            dirty = false;
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not wipe skills for " + playerId + ": " + exception.getMessage());
            dirty = true;
        }
    }

    /** The main-hand item's skill for the tool rule, for callers outside the trees. */
    public static AetherSkill.Category toolSkill(ItemStack item) {
        return TreeHooks.toolSkill(item);
    }
}
