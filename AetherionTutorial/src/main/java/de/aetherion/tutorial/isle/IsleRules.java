package de.aetherion.tutorial.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.Vfx;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.TutorialStore;
import de.aetherion.tutorial.Txt;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * The house rules of the isle. A lesson island must be a place where nothing can go wrong: nobody starves, nobody
 * dies, nobody loses a tool, nobody digs up the fields, and nobody is swept off to another corner of the network by
 * a command they do not know yet.
 *
 * <p>Who comes ashore is decided here ({@link #plan}): a newcomer gets the lessons, somebody who returns with a
 * character of their own gets the island as it is (a free visit), anybody else is walked to the main world.
 */
final class IsleRules implements Listener {

    /** What a newcomer may type. Everything else belongs to the mainland. */
    private static final Set<String> ALLOWED = Set.of(
            "language", "lang", "sprache", "sprachewahl",
            "npctalk", "talkui", "arrows", "pfeile",
            "handbook", "handbuch",
            "aetherion", "amanager", "aethermanager", "journal",
            "skills", "skill", "aetherskills", "aetherskill",
            "atrecipes", "atrecepies", "aetherionrecipes", "recipebook",
            "pets", "aetherlex",
            "report", "bug", "bugreport", "combat",
            "tutorial", "morningbell", "mbell",
            "msg", "tell", "w", "r", "me", "help");

    /** Ground the quarry is made of: Mining decides what breaks and puts it back. */
    private static final Set<Material> QUARRY = Set.of(
            Material.STONE, Material.COBBLESTONE, Material.DEEPSLATE, Material.COBBLED_DEEPSLATE,
            Material.COAL_ORE, Material.IRON_ORE, Material.COPPER_ORE, Material.GOLD_ORE,
            Material.DEEPSLATE_COAL_ORE, Material.DEEPSLATE_IRON_ORE, Material.DEEPSLATE_COPPER_ORE,
            Material.REDSTONE_ORE, Material.LAPIS_ORE, Material.DIAMOND_ORE, Material.EMERALD_ORE);

    /** What a player who steps onto the island is here for. */
    enum Plan {
        /** A newcomer (or a replay with empty pockets): the lessons. */
        LESSON,
        /** Somebody with a character of their own: the island is simply open to them. */
        VISIT,
        /** Staff without either: left alone. */
        IDLE,
        /** Nobody the island knows: on to the main world. */
        AWAY
    }

    private final TutorialPlugin plugin;
    private final Isle isle;
    private Location centre;
    private double seaLimit;

    IsleRules(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    // ------------------------------------------------------------------ coming and going

    /**
     * Decides what this player is here for. The tutorial files say who is in the middle of the lessons; the
     * character ledger says who has a character of their own.
     */
    Plan plan(UUID id, boolean staff) {
        TutorialStore.Entry entry = plugin.store().load(id);
        if (entry.state == TutorialStore.State.IN_PROGRESS || entry.state == TutorialStore.State.GRADUATING) {
            return Plan.LESSON;
        }
        if (plugin.getConfig().getBoolean("isle.open", false)) {
            return Plan.LESSON;
        }
        if (plugin.getConfig().getBoolean("isle.visits", true) && plugin.hasCharacter(id)) {
            return Plan.VISIT;
        }
        return staff ? Plan.IDLE : Plan.AWAY;
    }

    /** True when the lessons will start from the very first minute for this entry (see Director.join). */
    private static boolean fresh(TutorialStore.Entry entry) {
        if (entry.state == TutorialStore.State.GRADUATING) {
            return false;
        }
        if (entry.state != TutorialStore.State.IN_PROGRESS) {
            return true;
        }
        Step step = Step.parse(entry.step);
        return step == null || step == Step.ARRIVE || step == Step.DONE;
    }

    /**
     * Where somebody appears: a newcomer where the flight in begins (that ground is then the first to reach their
     * client, and the film has nothing to wait for but itself), a visitor on the pier, where the ferry sets
     * everybody down. Whoever is in the middle of the lessons appears where they left.
     */
    @EventHandler
    public void onSpawnLocation(org.spigotmc.event.player.PlayerSpawnLocationEvent event) {
        Player player = event.getPlayer();
        if (event.getSpawnLocation().getWorld() != isle.world() && Bukkit.getWorlds().get(0) != isle.world()) {
            return;
        }
        UUID id = player.getUniqueId();
        Plan plan;
        try {
            plan = plan(id, player.hasPermission(TutorialPlugin.ADMIN));
        } catch (RuntimeException ex) {
            return;
        }
        TutorialStore.Entry entry = plugin.store().get(id);
        if (plan == Plan.LESSON) {
            if (entry.state == TutorialStore.State.GRADUATING) {
                Location pier = pier();
                if (pier != null) {
                    event.setSpawnLocation(pier);
                }
            } else if (fresh(entry)) {
                Location start = plugin.getConfig().getBoolean("isle.flights", true)
                        ? isle.scenes().flightStart() : isle.marks().at(isle.world(), "arrival");
                if (start != null) {
                    event.setSpawnLocation(start);
                }
            } else {
                // in the middle of the lessons: where they left, unless the island was rebuilt under their feet
                Location free = surfaced(event.getSpawnLocation());
                if (free != null) {
                    event.setSpawnLocation(free);
                }
            }
        } else if (plan == Plan.VISIT) {
            Location pier = pier();
            if (pier != null) {
                event.setSpawnLocation(pier);
            }
        }
    }

    /**
     * A spot that is inside the ground (a new island build raised the land there) moves straight up to the first
     * place a player can stand; null when the spot is fine as it is.
     */
    private Location surfaced(Location at) {
        if (at == null || at.getWorld() != isle.world()) {
            return null;
        }
        Block feet = at.getBlock();
        if (feet.isPassable() && feet.getRelative(0, 1, 0).isPassable()) {
            return null;
        }
        int top = Math.min(at.getWorld().getMaxHeight() - 2, feet.getY() + 24);
        for (int y = feet.getY() + 1; y <= top; y++) {
            Block block = at.getWorld().getBlockAt(feet.getX(), y, feet.getZ());
            if (block.isPassable() && block.getRelative(0, 1, 0).isPassable() && !block.getRelative(0, -1, 0).isPassable()) {
                Location up = at.clone();
                up.setY(y);
                return up;
            }
        }
        return isle.marks().at(isle.world(), "arrival");
    }

    /** The head of the pier, looking up the harbour road towards the village. */
    private Location pier() {
        Location pier = isle.marks().at(isle.world(), "pier_head");
        if (pier == null) {
            return null;
        }
        Location village = isle.marks().at(isle.world(), "village_square");
        if (village != null) {
            pier.setYaw(Guide.yaw(pier, village));
        }
        pier.setPitch(-4f);
        return pier;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onJoin(PlayerJoinEvent event) {
        event.joinMessage(null);
        admit(event.getPlayer(), true);
    }

    /** Lets a player in as what {@link #plan} says they are. */
    void admit(Player player, boolean joining) {
        if (isle.director().of(player) != null) {
            return;
        }
        UUID id = player.getUniqueId();
        Plan plan = plan(id, player.hasPermission(TutorialPlugin.ADMIN));
        if (plan == Plan.IDLE) {
            player.sendMessage("§e✦ §7Morningbell: no lesson is running for you here. "
                    + "§f/morningbell free §7lets you walk the island like a visitor.");
            return;
        }
        if (plan == Plan.AWAY) {
            // Not a newcomer, not a visitor: this player belongs on the main world.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline() && isle.director().of(player) == null) {
                    plugin.toMain(player, Txt.t(player, "§e✦ §7The island is for first mornings. Taking you to the mainland…",
                            "§e✦ §7Die Insel ist für den ersten Morgen. Es geht aufs Festland…"));
                }
            }, joining ? 40L : 5L);
            return;
        }
        if (plan == Plan.LESSON) {
            speak(player);
        }
        if (player.getGameMode() != GameMode.CREATIVE || !player.hasPermission(TutorialPlugin.ADMIN)) {
            player.setGameMode(GameMode.SURVIVAL);
        } else {
            creativeNote(player);
        }
        player.setFoodLevel(20);
        player.setSaturation(20f);
        player.setFireTicks(0);
        if (plan == Plan.VISIT) {
            isle.director().visit(player);
            return;
        }
        heal(player);
        isle.director().join(player);
    }

    /** The lessons speak the player's language from the first line: the client's own, until they pick another. */
    private void speak(Player player) {
        UUID id = player.getUniqueId();
        try {
            boolean picked = de.aetherion.quests.lang.PlayerLang.hasChosen(player);
            if (!picked) {
                Locale locale = player.locale();
                boolean german = locale != null && "de".equalsIgnoreCase(locale.getLanguage());
                de.aetherion.quests.lang.PlayerLang.set(player,
                        german ? de.aetherion.quests.lang.LangCode.DE : de.aetherion.quests.lang.LangCode.EN);
                // told once the arrival film is over, on the caption plate (2026-12-05: it ran through the film's
                // chat five seconds after the join)
                languageNote(player, german, 0);
            }
            // The harbour's own welcome (Egon, the orientation desk) must not fire here: the island is the welcome.
            de.aetherion.quests.AetherionQuests quests = de.aetherion.quests.AetherionQuests.getInstance();
            if (quests != null && quests.getPlayerQuestStorage() != null
                    && !quests.getPlayerQuestStorage().hasStarterKit(id, "tutorial_graduation")) {
                quests.getPlayerQuestStorage().markStarterKit(id, "tutorial_graduation");
            }
        } catch (LinkageError | RuntimeException ex) {
            plugin.getLogger().warning("Could not prepare the Quests side for " + player.getName() + ": " + ex);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuitFirst(PlayerQuitEvent event) {
        // before Core packs the character: nobody is saved as a camera or inside a boss fight
        Player player = event.getPlayer();
        Session session = isle.director().of(player);
        if (session == null) {
            return;
        }
        isle.scenes().abort(player, session);
        isle.boss().abort(player);
        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SURVIVAL);
        }
        player.resetPlayerTime();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        event.quitMessage(null);
        isle.director().quit(event.getPlayer());
    }

    /**
     * Staff who switch to creative on the island lose the combat kit with it (Items switches it off in creative by
     * design): parry and roll simply do nothing, which looks like a bug when one came to try the fight.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        if (event.getNewGameMode() == GameMode.CREATIVE && event.getPlayer().getWorld() == isle.world()) {
            creativeNote(event.getPlayer());
        }
    }

    private void languageNote(Player player, boolean german, int tries) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (de.aetherion.core.api.HudStage.filmAge(player) >= 0 && tries < 20) {
                languageNote(player, german, tries + 1);
                return;
            }
            Spoken.line(player, null, german
                    ? "Sprache: Deutsch. Ändern mit /sprache"
                    : "Language: English. Change it with /language");
        }, tries == 0 ? 160L : 60L);
    }

    private void creativeNote(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.getGameMode() == GameMode.CREATIVE) {
                player.sendMessage(Txt.t(player,
                        "§e✦ §7Creative mode: the combat kit (§fparry§7, §froll§7) and the lessons pause while you build. §f/gamemode survival §7to play.",
                        "§e✦ §7Kreativmodus: Das Kampf-Kit (§fParieren§7, §fRollen§7) und die Lektionen pausieren, solange du baust. Zum Spielen: §f/gamemode survival§7."));
            }
        }, 10L);
    }

    // ------------------------------------------------------------------ the sky

    /** Before the bell it is the hour before sunrise for this player; after it, morning for good. */
    void applyTime(Player player, Session session) {
        long dawn = plugin.getConfig().getLong("isle.dawn-time", 22900L);
        long morning = plugin.getConfig().getLong("isle.morning-time", 450L);
        player.setPlayerTime(session.morning ? morning : dawn, false);
        player.setPlayerWeather(org.bukkit.WeatherType.CLEAR);
    }

    @EventHandler
    public void onWeather(WeatherChangeEvent event) {
        if (event.getWorld() == isle.world() && event.toWeatherState()) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ nobody gets hurt for good

    @EventHandler
    public void onFood(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player && player.getWorld() == isle.world()) {
            event.setFoodLevel(20);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.getWorld() != isle.world()) {
            return;
        }
        Session session = isle.director().of(player);
        if (session == null) {
            return;
        }
        if (session.scene) {
            event.setCancelled(true);
            return;
        }
        if (event instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Player) {
            event.setCancelled(true);
            return;
        }
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.VOID) {
            event.setCancelled(true);
            rescue(player, session, false);
            return;
        }
        double left = player.getHealth() - event.getFinalDamage();
        if (left > 0.5) {
            return;
        }
        // It would have been the end. On Morningbell it never is.
        event.setCancelled(true);
        if (isle.boss().fighting(player)) {
            isle.boss().breather(player);
            return;
        }
        if (session.step == Step.FIGHT_RESTLESS) {
            // the dead lie down while the recruit gets up again
            isle.graveyard().breather(player);
        }
        if (cause == EntityDamageEvent.DamageCause.FALL) {
            // a long jump down: sore feet, nothing more
            player.setHealth(Math.min(maxHealth(player), Math.max(2.0, player.getHealth())));
            return;
        }
        rescue(player, session, true);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (event.getEntity().getWorld() != isle.world()) {
            return;
        }
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.deathMessage(null);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Session session = isle.director().of(event.getPlayer());
        if (session == null) {
            return;
        }
        Location back = safe(session);
        if (back != null) {
            event.setRespawnLocation(back);
        }
    }

    /** Back on safe ground with a full heart bar. */
    void rescue(Player player, Session session, boolean count) {
        Location back = safe(session);
        heal(player);
        player.setFireTicks(0);
        player.setFallDistance(0f);
        if (back != null) {
            player.teleport(back);
        }
        if (count) {
            if (!session.free) {
                TutorialStore.Entry entry = plugin.store().get(player.getUniqueId());
                entry.deaths++;
                plugin.store().save(player.getUniqueId(), entry);
            }
            Spoken.line(player, Txt.t(player, "§e✦ §7That was close. §fBack on your feet§7: nothing is lost on Morningbell.",
                    "§e✦ §7Das war knapp. §fWieder auf den Beinen§7: Auf Morningbell geht nichts verloren."));
        }
    }

    private Location safe(Session session) {
        if (session.ground != null) {
            return session.ground.clone();
        }
        if (session.rescue != null) {
            return session.rescue.clone();
        }
        return session.free ? pier() : isle.marks().at(isle.world(), "arrival");
    }

    static void heal(Player player) {
        player.setHealth(maxHealth(player));
    }

    private static double maxHealth(Player player) {
        AttributeInstance max = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return max == null ? 20.0 : Math.max(1.0, max.getValue());
    }

    /**
     * Twice a second, from the director's heartbeat: remembers the last solid ground under the player and turns
     * around whoever swims too far out.
     */
    void patrol(Player player, Session session) {
        Location at = player.getLocation();
        if (at.getY() < isle.world().getMinHeight() - 4) {
            rescue(player, session, false);
            return;
        }
        Block feet = at.getBlock();
        Block below = feet.getRelative(0, -1, 0);
        boolean solid = below.getType().isSolid() && !feet.isLiquid() && player.getFallDistance() < 0.5f;
        if (solid && !isle.boss().fighting(player)) {
            session.ground = at.clone();
        }
        if (centre == null) {
            measure();
        }
        double dx = at.getX() - centre.getX();
        double dz = at.getZ() - centre.getZ();
        if (dx * dx + dz * dz > seaLimit * seaLimit) {
            rescue(player, session, false);
            Spoken.line(player, session.free
                    ? Txt.t(player, "§3Captain Wim§8: §fNot by swimming, {player}! Talk to me at the pier when you want to go back.",
                    "§3Kapitän Wim§8: §fNicht schwimmend, {player}! Sprich mich am Steg an, wenn du zurück willst.")
                    : Txt.t(player, "§3Captain Wim§8: §fNot by swimming, {player}! The ferry leaves from the pier, once you are ready.",
                    "§3Kapitän Wim§8: §fNicht schwimmend, {player}! Die Fähre legt am Steg ab, sobald du so weit bist."));
        }
    }

    /** The island's middle and how far out the sea belongs to it (from the named spots themselves). */
    private void measure() {
        double minX = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (String key : isle.marks().keys()) {
            Location spot = isle.marks().at(isle.world(), key);
            if (spot == null) {
                continue;
            }
            minX = Math.min(minX, spot.getX());
            maxX = Math.max(maxX, spot.getX());
            minZ = Math.min(minZ, spot.getZ());
            maxZ = Math.max(maxZ, spot.getZ());
        }
        if (minX > maxX) {
            centre = isle.world().getSpawnLocation();
            seaLimit = plugin.getConfig().getDouble("isle.sea-limit", 210.0);
            return;
        }
        centre = new Location(isle.world(), (minX + maxX) / 2.0, 64.0, (minZ + maxZ) / 2.0);
        double half = Math.hypot(maxX - minX, maxZ - minZ) / 2.0;
        seaLimit = Math.min(plugin.getConfig().getDouble("isle.sea-limit", 210.0), half + 55.0);
    }

    // ------------------------------------------------------------------ nothing is lost, nothing is dug up

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        Session session = isle.director().of(player);
        if (session == null || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        event.setCancelled(true);
        Txt.actionBar(player, session.free
                ? Txt.t(player, "§7Nothing changes hands on the island. Keep it for the mainland.",
                "§7Auf der Insel wechselt nichts den Besitzer. Heb es fürs Festland auf.")
                : Txt.t(player, "§7You will need that. Nothing is thrown away on the island.",
                "§7Das brauchst du noch. Auf der Insel wird nichts weggeworfen."));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld() != isle.world() || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Block block = event.getBlock();
        Material type = block.getType();
        if (QUARRY.contains(type) || trunk(type)) {
            // Mining and Foraging own these: what breaks, what it pays, when it grows back
            return;
        }
        if (type == Material.WHEAT && lessonField(block)) {
            String no = wheatRefusal(player, block);
            if (no == null) {
                // ripe wheat on Hob's field, a hoe in the hand: Items pays the ears, the field grows it back
                return;
            }
            Txt.actionBar(player, no);
        } else if (Tag.CROPS.isTagged(type) || type == Material.SWEET_BERRY_BUSH || type == Material.MELON
                || type == Material.PUMPKIN) {
            // 2026-12-04 (Robb: "alle anderen crops, außer weizen, gehen auch nich zu brechen ... ominös"): the
            // village gardens are scenery; say so instead of a silent refusal
            Txt.actionBar(player, Txt.t(player,
                    "§7The village gardens are not yours. Only §fHob's wheat §7is cut here; the mainland farms grow the rest.",
                    "§7Die Dorfgärten gehören nicht dir. Hier wird nur §fHobs Weizen §7geschnitten; den Rest bauen die Farmen auf dem Festland an."));
        }
        event.setCancelled(true);
    }

    /** Why this player may not cut this wheat right now (null = they may). */
    private String wheatRefusal(Player player, Block block) {
        if (!isle.director().mayHarvest(player)) {
            return Txt.t(player, "§7Hob shows you this field when the lessons get there.",
                    "§7Dieses Feld zeigt dir Hob, wenn die Lektionen so weit sind.");
        }
        if (block.getBlockData() instanceof Ageable crop && crop.getAge() < crop.getMaximumAge()) {
            return Txt.t(player, "§7Not ripe yet. It grows back in a moment.", "§7Noch nicht reif. Es wächst gleich nach.");
        }
        if (!Tag.ITEMS_HOES.isTagged(player.getInventory().getItemInMainHand().getType())) {
            return Txt.t(player, "§7Take the §fhoe §7in your hand to cut wheat.", "§7Nimm die §fHacke §7in die Hand, um Weizen zu schneiden.");
        }
        return null;
    }

    /** True for a block of Hob's lesson field (the wheat about the mark {@code wheat_field}). */
    private boolean lessonField(Block block) {
        Location field = isle.marks().at(isle.world(), "wheat_field");
        if (field == null) {
            return false;
        }
        double reach = isle.marks().radius("wheat_field", 8.0);
        double dx = block.getX() + 0.5 - field.getX();
        double dz = block.getZ() + 0.5 - field.getZ();
        return dx * dx + dz * dz <= reach * reach && Math.abs(block.getY() - field.getY()) <= 4.0;
    }

    /**
     * Ripe wheat was cut on the lesson field: the lesson counts the ear, and the plant is back as a seedling on
     * the next tick and ripe again a little later (the island's world does not grow anything by itself, and the
     * farm plugin that does this on the mainland is not here).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHarvested(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getWorld() != isle.world() || block.getType() != Material.WHEAT || !lessonField(block)) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.CREATIVE) {
            isle.director().onHarvested(player, 1);
        }
        long ripe = 20L * Math.max(4, plugin.getConfig().getInt("isle.crop-regrow-seconds", 14));
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (block.getType().isAir() && block.getRelative(0, -1, 0).getType() == Material.FARMLAND) {
                block.setType(Material.WHEAT, false);
            }
        });
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (block.getType() != Material.WHEAT || !(block.getBlockData() instanceof Ageable crop)
                    || crop.getAge() >= crop.getMaximumAge()) {
                return;
            }
            crop.setAge(crop.getMaximumAge());
            block.setBlockData(crop, false);
            Location at = block.getLocation().add(0.5, 0.6, 0.5);
            if (Vfx.active()) {
                Vfx.spark(at, Vfx.LIFE, 0.5);
            }
            block.getWorld().playSound(at, Sound.BLOCK_CROP_BREAK, SoundCategory.BLOCKS, 0.25f, 1.6f);
        }, ripe);
    }

    private static boolean trunk(Material type) {
        if (Tag.LOGS.isTagged(type)) {
            return true;
        }
        String name = type.name();
        return name.endsWith("_WOOD") || name.endsWith("_STEM") || name.endsWith("_HYPHAE");
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld() == isle.world() && player.getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (event.getPlayer().getWorld() == isle.world() && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (event.getPlayer().getWorld() == isle.world() && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHarvest(PlayerHarvestBlockEvent event) {
        if (event.getPlayer().getWorld() == isle.world() && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ what the lessons watch for

    @EventHandler(priority = EventPriority.LOW)
    public void onTrample(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.PHYSICAL && player.getWorld() == isle.world() && block != null
                && block.getType() == Material.FARMLAND && player.getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld() != isle.world() || event.getAction() == Action.PHYSICAL) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (block.getType() == Material.BELL && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Location bell = isle.marks().at(isle.world(), "bell");
            if (bell != null && bell.distanceSquared(block.getLocation().add(0.5, 0.0, 0.5)) < 16.0) {
                isle.director().onBell(player);
            }
        } else if (block.getType() == Material.BARRIER && isle.bell().present()) {
            // the bell prop stands in barriers (nobody walks into it): a click that lands on them rings it too
            Location spot = isle.bell().spot();
            Location centre = block.getLocation().add(0.5, 0.0, 0.5);
            if (Math.hypot(centre.getX() - spot.getX(), centre.getZ() - spot.getZ()) < 0.8
                    && centre.getY() >= spot.getY() - 0.5 && centre.getY() < spot.getY() + 3.0) {
                isle.bell().ring(player);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSwing(BlockDamageEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld() != isle.world()) {
            return;
        }
        Material type = event.getBlock().getType();
        if ((type == Material.IRON_ORE || type == Material.DEEPSLATE_IRON_ORE) && event.isCancelled()) {
            // Items cancelled the swing: the Mining Power is short, the lesson's "didn't budge". A swing it lets
            // through only starts the dig; whether the iron gave way is told when it breaks (Director.onBroken).
            // A moment later, so Mining's own "too soft" line is read first.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    isle.director().onIron(player, false);
                }
            }, 12L);
        }
    }

    // ------------------------------------------------------------------ commands

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld() != isle.world() || player.hasPermission(TutorialPlugin.ADMIN)) {
            return;
        }
        if (isle.director().free(player)) {
            // a visitor carries their own character: what they may type is theirs to know
            return;
        }
        String message = event.getMessage();
        if (message.length() < 2) {
            return;
        }
        String label = message.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon >= 0) {
            label = label.substring(colon + 1);
        }
        if (ALLOWED.contains(label)) {
            return;
        }
        event.setCancelled(true);
        Spoken.line(player, Txt.t(player, "§e✦ §7That works on the mainland. §fThe island first§7: the bar at the top shows your next step.",
                "§e✦ §7Das geht auf dem Festland. §fErst die Insel§7: Die Leiste oben zeigt deinen nächsten Schritt."));
    }

    /**
     * The Aetherlex was opened (Wren's last beat). The pet plugin's page is known by its holder; read by name, so the
     * island needs no pet plugin to compile or to run.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMenuOpened(org.bukkit.event.inventory.InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || player.getWorld() != isle.world()) {
            return;
        }
        org.bukkit.inventory.InventoryHolder holder = event.getInventory().getHolder(false);
        if (holder == null || !holder.getClass().getName().endsWith("PetMenu$Holder")) {
            return;
        }
        try {
            Object kind = holder.getClass().getMethod("kind").invoke(holder);
            if (kind != null && "AETHERLEX".equals(kind.toString())) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) {
                        isle.director().onLex(player);
                    }
                });
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // another build of the pet plugin: the lesson's own hint still says where the book is
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMenuClosed(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player && player.getWorld() == isle.world()) {
            isle.director().menuClosed(player);
        }
    }
}
