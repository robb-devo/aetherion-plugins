package de.aetherion.mining.lullveins;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.network.NetworkRouter;
import de.aetherion.core.network.RouteBook;
import de.aetherion.core.network.ServerNames;

import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lullveins, the mining endgame: a hollow sphere of its own ({@link LullShape}) on the main server. Heaven above,
 * Hell below, the Lullheart turning in the middle on the Kernring. This class owns the world, the way in and out
 * ({@code /lullveins}), the world's rules (no fall damage, no building, no mobs) and the clock; the parts live in
 * {@link LullHeart}, {@link LullRun}, {@link LullDrill}, {@link LullForge}, {@link LullLift} and {@link LullCast}.
 *
 * <p>Settings are in {@code lullveins.yml} (not config.yml). {@code open: false} keeps it to admins until Robb opens
 * it; open, it wants Mining level {@code min-mining-level}.
 */
public final class Lullveins implements Listener, CommandExecutor, TabCompleter {

    static final String PROP_TAG = "lullveins_prop";
    /** In the world folder: the {@link LullShape#VERSION} the world was generated with. */
    private static final String SHAPE_MARK = "lullveins-shape.txt";
    private static final String ADMIN = "aetherion.mines.admin";

    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration cfg;
    private World world;
    private LullItems items;
    private LullHeart heart;
    private LullRun run;
    private LullDrill drill;
    private LullForge forge;
    private LullLift lift;
    private LullCast cast;
    private LullShaft shaft;
    private LullFinds finds;
    private LullDaily daily;
    private LullHunt hunt;
    private LullLamps lamps;
    private LullGlide glide;
    private LullJournal journal;
    /**
     * Set on a player who has stood in Lullveins: the Journal (AetherionItems) lists the Lullveins page for them, and
     * the strand counts Kalle's shaft as ridden. Read on every server (the mark travels with the character, Core's
     * CarriedTags), so it is made in the constructor and not only on the host.
     */
    private final NamespacedKey seenKey;
    /**
     * Tickets for the way across (2026-12-13, the Lullveins on mmo-m): set right before the hop, they travel in the
     * character (every {@code lull_} mark does) and are spent on arrival. {@code /lullveins landing} on the isle's
     * server only works with an up ticket (no free teleport to the foot of the shaft); the time in it is when it was
     * written.
     */
    private final NamespacedKey upKey;
    private final NamespacedKey downKey;
    private static final long TICKET_MS = 5L * 60L * 1000L;
    /** Set when Master Gorm forged the player's first drill: the first loop of the Lullveins is walked. */
    private final NamespacedKey drillKey;
    private final Map<UUID, Location> exits = new ConcurrentHashMap<>();
    private BukkitTask task;
    private boolean running;
    private long ticks;

    public Lullveins(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "lullveins.yml");
        this.drillKey = new NamespacedKey(plugin, "lull_drill_made");
        this.seenKey = new NamespacedKey(plugin, "lull_seen");
        this.upKey = new NamespacedKey(plugin, "lull_up");
        this.downKey = new NamespacedKey(plugin, "lull_down");
        reload();
    }

    private void reload() {
        if (!file.exists()) {
            plugin.saveResource("lullveins.yml", false);
        }
        cfg = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("lullveins.yml")) {
            if (in != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                cfg.setDefaults(defaults);
                cfg.options().copyDefaults(true);
                cfg.save(file);
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("lullveins.yml could not be saved: " + ex.getMessage());
        }
    }

    private void saveCfg() {
        try {
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("lullveins.yml could not be saved: " + ex.getMessage());
        }
    }

    // ── Accessors for the parts ──────────────────────────────────────────────────────────────────────────────

    JavaPlugin plugin() {
        return plugin;
    }

    YamlConfiguration cfg() {
        return cfg;
    }

    World world() {
        return world;
    }

    LullItems items() {
        return items;
    }

    LullHeart heart() {
        return heart;
    }

    LullRun run() {
        return run;
    }

    LullDrill drill() {
        return drill;
    }

    LullForge forge() {
        return forge;
    }

    LullCast cast() {
        return cast;
    }

    YamlConfiguration config() {
        return cfg;
    }

    void saveConfig() {
        saveCfg();
    }

    LullDaily daily() {
        return daily;
    }

    LullHunt hunt() {
        return hunt;
    }

    /** What an ore mined in the Lullveins turns into until the morning's refill (null: not ours, the seal as ever). */
    public org.bukkit.block.data.BlockData minedOut(org.bukkit.block.Block block) {
        return daily == null ? null : daily.minedOut(block);
    }

    LullFinds finds() {
        return finds;
    }

    /** Marks the player as someone who knows the place (the Journal's Atlas then lists the Lullveins page). */
    private void seen(Player player) {
        player.getPersistentDataContainer().set(seenKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
    }

    private boolean knows(Player player) {
        return player.getPersistentDataContainer().has(seenKey, org.bukkit.persistence.PersistentDataType.BYTE);
    }

    private void ticket(Player player, NamespacedKey key) {
        player.getPersistentDataContainer().set(key, org.bukkit.persistence.PersistentDataType.LONG, System.currentTimeMillis());
    }

    /** Spends the ticket: true when it was there and fresh. */
    private boolean spend(Player player, NamespacedKey key) {
        var pdc = player.getPersistentDataContainer();
        Long at = pdc.get(key, org.bukkit.persistence.PersistentDataType.LONG);
        pdc.remove(key);
        return at != null && System.currentTimeMillis() - at <= TICKET_MS;
    }

    public String worldName() {
        return cfg.getString("world", "lullveins");
    }

    public boolean isLull(World w) {
        return w != null && w.getName().equalsIgnoreCase(worldName());
    }

    /** The Kernring beside the lift bridge, looking at the Heart. */
    static Location spawnPoint(World w) {
        return new Location(w, LullShape.CX + 0.5, LullShape.RING_Y + 1, LullShape.GATE_Z_RING + 3.5, 0f, 0f);
    }

    private boolean open() {
        return cfg.getBoolean("open", false);
    }

    /** Open for everyone, or this player is an admin (no level check: the strand asks for Mining 30 itself). */
    public boolean openFor(Player player) {
        return player.hasPermission(ADMIN) || open();
    }

    /** Where Kalle's chain shaft stands in the world above (the Mining Isle's floor), or null when none is here. */
    /** Ore the Vein Siphon vacuumed in the Lullveins: it sings like ore mined by hand ({@link LullRun#harvested}). */
    public void siphoned(Player player, org.bukkit.block.Block block, org.bukkit.Material was) {
        if (run != null) {
            run.harvested(player, block, was);
        }
    }

    public Location shaftSpot() {
        return shaft == null ? null : shaft.spot();
    }

    /** The player has been down here before. */
    public boolean knowsPlace(Player player) {
        return knows(player);
    }

    /** Master Gorm has forged this player's Lull Drill (marked at the forge; one carried counts too). */
    public boolean drillMade(Player player) {
        if (player.getPersistentDataContainer().has(drillKey, org.bukkit.persistence.PersistentDataType.BYTE)) {
            return true;
        }
        if (items == null) {
            return false;
        }
        for (org.bukkit.inventory.ItemStack item : player.getInventory().getStorageContents()) {
            if (item != null && items.isDrill(item)) {
                return true;
            }
        }
        return false;
    }

    void markDrill(Player player) {
        player.getPersistentDataContainer().set(drillKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
    }

    /** Lull Splinters the player carries. */
    public int splinters(Player player) {
        return items == null ? 0 : LullItems.count(player, items::isSplinter);
    }

    // ── Where it runs ────────────────────────────────────────────────────────────────────────────────────────

    private static NetworkRouter router() {
        try {
            AetherionCore core = AetherionCore.get();
            return core == null ? null : core.router();
        } catch (RuntimeException | LinkageError ex) {
            return null;
        }
    }

    /**
     * {@code host: auto} = the mine server (Core's {@code network.mines-server}, mmo-m; Robb 2026-12-13: "dafür haben
     * wir das velocity Netzwerk", the sphere takes its load off the main world); {@code main} = the main server (where
     * it lived until 2026-12-13); another word = that server's Velocity name or role; {@code here} = this server;
     * {@code off} = nowhere.
     */
    public boolean hostedHere() {
        if (!cfg.getBoolean("enabled", true)) {
            return false;
        }
        String host = hostSetting();
        // An unquoted off (or no) is a YAML boolean and reads back as "false".
        if (host.equals("off") || host.equals("false") || host.equals("no")) {
            return false;
        }
        if (host.equals("here")) {
            return true;
        }
        NetworkRouter router = router();
        return router == null || hostServer().equalsIgnoreCase(router.here());
    }

    private String hostSetting() {
        String host = cfg.getString("host", "auto");
        return host == null || host.isBlank() ? "auto" : host.trim().toLowerCase(Locale.ROOT);
    }

    /** The Velocity name of the server that hosts the sphere ("" when nowhere or no network). */
    String hostServer() {
        NetworkRouter router = router();
        String host = hostSetting();
        if (router == null || !cfg.getBoolean("enabled", true) || host.equals("off") || host.equals("false") || host.equals("no")) {
            return "";
        }
        return switch (host) {
            case "here" -> router.here();
            case "auto", "mines" -> router.serverFor("mines");
            default -> router.serverFor(host);
        };
    }

    /** This server is the main world (the Mining Isle and Kalle's chain shaft are here), or there is no network. */
    boolean mainHere() {
        NetworkRouter router = router();
        return router == null || ServerNames.isMain(router.here());
    }

    /** The sphere is hosted here and this is not the main world: whoever is here is here for the Lullveins. */
    private boolean dedicated() {
        return running && !mainHere();
    }

    /** Called from onEnable. The command always answers; the world only lives on its host. */
    public void start() {
        // The drill is an item and travels: its Head (Mining Power, Fortune) and Motor work on every server.
        // Resonance and the Vein Burst stay in Lullveins (LullDrill checks the world).
        var pm = plugin.getServer().getPluginManager();
        items = new LullItems(plugin);
        drill = new LullDrill(this);
        drill.hookStats();
        pm.registerEvents(drill, plugin);
        // Kalle's chain shaft stands in the world above (the Mining Isle), whether or not the sphere is hosted here.
        shaft = new LullShaft(this);
        pm.registerEvents(shaft, plugin);
        Bukkit.getScheduler().runTask(plugin, shaft::start);
        // what the Journal's Lullveins page reads lives on the player (it travels), so the page opens on every server
        run = new LullRun(this);
        finds = new LullFinds(this);
        journal = new LullJournal(this);
        pm.registerEvents(journal, plugin);
        if (!hostedHere()) {
            String host = hostServer();
            plugin.getLogger().info("Lullveins is hosted on " + (host.isBlank() ? "no server" : host)
                    + "; /lullveins and Kalle's chain shaft send players there.");
            return;
        }
        heart = new LullHeart(this);
        forge = new LullForge(this);
        lift = new LullLift(this);
        cast = new LullCast(this);
        daily = new LullDaily(this);
        hunt = new LullHunt(this);
        pm.registerEvents(hunt, plugin);
        lamps = new LullLamps(this);
        glide = new LullGlide(this);
        pm.registerEvents(this, plugin);
        pm.registerEvents(finds, plugin);
        pm.registerEvents(run, plugin);
        pm.registerEvents(forge, plugin);
        pm.registerEvents(lift, plugin);
        pm.registerEvents(cast, plugin);
        pm.registerEvents(lamps, plugin);
        pm.registerEvents(glide, plugin);
        running = true;
        Bukkit.getScheduler().runTask(plugin, () -> {
            world = loadWorld();
            if (world == null) {
                return;
            }
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
            lamps.start();
            plugin.getLogger().info("Lullveins ready in world '" + world.getName() + "' (" + (open() ? "open" : "admins only") + ").");
        });
    }

    public void shutdown() {
        running = false;
        if (shaft != null) {
            shaft.shutdown();
        }
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (lift != null) {
            lift.shutdown();
        }
        if (run != null) {
            run.shutdown();
        }
        if (heart != null) {
            heart.remove();
        }
        if (cast != null) {
            cast.shutdown();
        }
        if (finds != null) {
            finds.shutdown();
        }
        if (hunt != null) {
            hunt.shutdown();
        }
        if (daily != null) {
            daily.shutdown();
        }
        if (lamps != null) {
            lamps.shutdown();
        }
        if (glide != null) {
            glide.shutdown();
        }
        LullLabels.clear();
        if (drill != null) {
            drill.shutdown();
        }
        if (forge != null) {
            forge.closeAll();
        }
        if (journal != null) {
            journal.closeAll();
        }
        if (world != null) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(PROP_TAG)) {
                    e.remove();
                }
            }
        }
    }

    /**
     * No wild pets down here (Robb 2026-12-09: "hier is ein shroomling, welcher unsichtbar is. name und effekte sind
     * sichtbar, mehr aber nich"). AetherMobs' wild spawner put a Shroomling into the sphere; the world is peaceful, so
     * most likely its body never stood there, only its name and sparkle. Pets that follow a player stay.
     */
    private void quietPets() {
        try {
            de.aetherion.core.api.PetAccess pets = de.aetherion.core.api.AetherServices.pets();
            if (pets != null) {
                pets.quietWorld(worldName());
            }
        } catch (RuntimeException | LinkageError ignored) {
            // AetherMobs not here or older
        }
    }

    private World loadWorld() {
        try {
            // Items puts ambient wildlife around players in every overworld: nothing lives down here.
            de.aetherion.items.world.WildlifeLooks.quietWorld(worldName());
        } catch (LinkageError ignored) {
            // an Items build without the switch
        }
        quietPets();
        try {
            // Items turns the daylight cycle and mob spawning back on in every overworld each minute: not here.
            de.aetherion.items.world.WorldRulesListener.exempt(worldName());
        } catch (LinkageError ignored) {
            // an Items build without the switch
        }
        World existing = Bukkit.getWorld(worldName());
        World w = existing;
        if (w == null) {
            rebuildIfReshaped();
            WorldCreator creator = new WorldCreator(worldName());
            creator.generator(new LullGenerator());
            creator.environment(World.Environment.NORMAL);
            creator.generateStructures(false);
            creator.seed(0x4C756C6C5665696EL);
            w = creator.createWorld();
        }
        if (w == null) {
            plugin.getLogger().warning("Lullveins: the world could not be created.");
            return null;
        }
        if (existing == null) {
            // Only a world this plugin loaded itself is known to match the shape; one another plugin loaded first
            // keeps its old mark, so the next start without it still rebuilds.
            writeShapeMark(w.getWorldFolder());
        } else if (!String.valueOf(LullShape.VERSION).equals(readShapeMark(w.getWorldFolder()))) {
            plugin.getLogger().warning("Lullveins: '" + worldName() + "' was loaded by another plugin before Lullveins; its shape is "
                    + readShapeMark(w.getWorldFolder()) + ", the code is " + LullShape.VERSION + ". Unload it there to rebuild.");
        }
        w.setGameRule(GameRule.SPAWN_CHUNK_RADIUS, 0);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_PATROL_SPAWNING, false);
        w.setGameRule(GameRule.DO_TRADER_SPAWNING, false);
        w.setGameRule(GameRule.DO_WARDEN_SPAWNING, false);
        w.setGameRule(GameRule.DO_FIRE_TICK, false);
        w.setGameRule(GameRule.MOB_GRIEFING, false);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);
        w.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        w.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        w.setGameRule(GameRule.SHOW_DEATH_MESSAGES, false);
        w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        w.setGameRule(GameRule.FALL_DAMAGE, true);
        w.setGameRule(GameRule.DISABLE_RAIDS, true);
        w.setTime(6000L);
        w.setStorm(false);
        w.setThundering(false);
        w.setDifficulty(Difficulty.PEACEFUL);
        w.setPVP(false);
        w.setAutoSave(true);
        w.setSpawnLocation(spawnPoint(w));
        var border = w.getWorldBorder();
        border.setCenter(LullShape.CX + 0.5, LullShape.CZ + 0.5);
        border.setSize(2.0 * LullShape.R_OUT + 8.0);
        border.setWarningDistance(0);
        // Leftovers from a crash (all of ours are non-persistent, but be safe).
        for (Entity e : w.getEntities()) {
            if (e.getScoreboardTags().contains(PROP_TAG)) {
                e.remove();
            }
        }
        return w;
    }

    /**
     * The world is generated once and kept; when the shape changes (1.1 added the Stollen) the old world no longer
     * matches the code. Then its chunks are thrown away before the world loads, so it is generated anew. uid.dat
     * stays, so players who logged out inside come back into the same world (onJoin lifts anyone stuck in rock).
     * {@code rebuild-on-shape-change: false} keeps the old world.
     */
    private void rebuildIfReshaped() {
        File dir = new File(Bukkit.getWorldContainer(), worldName());
        if (!dir.isDirectory() || !cfg.getBoolean("rebuild-on-shape-change", true)) {
            return;
        }
        String had = readShapeMark(dir);
        if (had == null) {
            plugin.getLogger().warning("Lullveins: " + SHAPE_MARK + " unreadable, keeping the world.");
            return;
        }
        if (had.equals(String.valueOf(LullShape.VERSION))) {
            return;
        }
        File[] parts = dir.listFiles();
        int gone = 0;
        if (parts != null) {
            for (File f : parts) {
                if (f.getName().equals("uid.dat")) {
                    continue;
                }
                gone += wipe(f);
            }
        }
        plugin.getLogger().info("Lullveins: the shape changed (" + had + " -> " + LullShape.VERSION + "), the world is generated anew ("
                + gone + " old files removed).");
    }

    private static int wipe(File f) {
        int n = 0;
        File[] kids = f.isDirectory() ? f.listFiles() : null;
        if (kids != null) {
            for (File k : kids) {
                n += wipe(k);
            }
        }
        return f.delete() ? n + 1 : n;
    }

    /** The shape version a world folder was generated with: "1" when there is no mark (1.0 wrote none), null when unreadable. */
    private static String readShapeMark(File dir) {
        File mark = new File(dir, SHAPE_MARK);
        if (!mark.isFile()) {
            return "1";
        }
        try {
            return java.nio.file.Files.readString(mark.toPath(), StandardCharsets.UTF_8).trim();
        } catch (IOException ex) {
            return null;
        }
    }

    private void writeShapeMark(File dir) {
        try {
            java.nio.file.Files.writeString(new File(dir, SHAPE_MARK).toPath(), String.valueOf(LullShape.VERSION), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            plugin.getLogger().warning("Lullveins: " + SHAPE_MARK + " not written: " + ex.getMessage());
        }
    }

    private boolean dailyFault;

    private void tick() {
        if (!running || world == null) {
            return;
        }
        ticks++;
        heart.tick();
        run.tick();
        lift.tick();
        cast.tick();
        finds.tick();
        // the daily vein and the hunt are new (2026-12-09): a step of theirs that throws is logged once and
        // never stops the lift, the lamps or the glide behind it
        try {
            hunt.tick();
            daily.work();
            if (ticks % 20 == 0) {
                daily.tick();
            }
        } catch (RuntimeException | LinkageError ex) {
            if (!dailyFault) {
                dailyFault = true;
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Lullveins: the daily vein or the hunt threw (logged once)", ex);
            }
        }
        lamps.tick(ticks);
        glide.tick();
        if (ticks % 600 == 0) {
            quietPets(); // AetherMobs may come up after us
        }
        if (ticks % 20 == 0) {
            LullLabels.sweep(plugin);
            // The one small line top right: splinters and finds, only down here.
            for (Player player : world.getPlayers()) {
                LullChip.show(this, player);
            }
        }
    }

    // ── In and out ───────────────────────────────────────────────────────────────────────────────────────────

    /** True when the player may be in Lullveins now (admins always; others when it is open and they are ready). */
    boolean mayEnter(Player player, boolean tell) {
        if (player.hasPermission(ADMIN)) {
            if (tell) {
                adminPass(player);
            }
            return true;
        }
        if (!open()) {
            if (tell) {
                // a plain answer instead of a riddle (2026-12-06, Ben at the shaft: "wird noch gestimmt. Noch nicht."),
                // over the hotbar instead of in the chat
                de.aetherion.core.api.ActionBarLane.show(player, LullText.t(player,
                        "§dLullveins §7are closed for now §8· §7they open in a later update",
                        "§dLullveins §7sind vorerst geschlossen §8· §7sie öffnen mit einem späteren Update"), 80);
            }
            return false;
        }
        int need = cfg.getInt("min-mining-level", 30);
        if (need <= 0) {
            return true;
        }
        try {
            var itemsPlugin = de.aetherion.items.AetherionItems.getInstance();
            if (itemsPlugin == null || itemsPlugin.getSkills() == null) {
                return true;
            }
            int level = itemsPlugin.getSkills().highestLevel(player, de.aetherion.items.skill.AetherSkill.Category.MINING);
            if (level >= need) {
                return true;
            }
            if (tell) {
                refuse(player, need, level);
            }
            return false;
        } catch (RuntimeException | LinkageError ex) {
            return true;
        }
    }

    /**
     * Ben 2026-12-17 (Mining 28): the hint went by in a blink. The refusal is a note under the compass that stays a
     * while (our own display, no chat, no title), with the action bar as the fallback for a HUD that cannot draw it.
     */
    private void refuse(Player player, int need, int level) {
        boolean german = LullText.de(player);
        boolean shown = false;
        try {
            shown = de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.PICK,
                    LullText.c(german ? "§dKalles Schacht" : "§dKalle's Shaft"), net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
                    java.util.List.of(LullText.c(german ? "§7Braucht §fBergbau " + need : "§7Needs §fMining " + need),
                            LullText.c(german ? "§7Du bist §e" + level : "§7You are §e" + level)), 160);
        } catch (LinkageError | RuntimeException older) {
            shown = false;
        }
        LullText.say(player, "§dLullveins §7need Mining " + need + " §8· §7you: " + level,
                "§dLullveins §7brauchen Bergbau " + need + " §8· §7du: " + level);
        if (!shown) {
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.7f, 0.6f);
        }
    }

    private final java.util.Set<java.util.UUID> passTold = new java.util.HashSet<>();

    /**
     * Robb 2026-12-06: "kein plan obs daran liegt, das ich admin bin. aber ich konnte auch direkt in die lullveins.
     * gabs da nich ne anforderung?" There is one, and staff walk past it. So staff are told once a session what a
     * player would have met at this door: a small note under the compass, nothing in chat.
     */
    private void adminPass(Player player) {
        int need = cfg.getInt("min-mining-level", 30);
        int level = need;
        try {
            var itemsPlugin = de.aetherion.items.AetherionItems.getInstance();
            if (itemsPlugin != null && itemsPlugin.getSkills() != null) {
                level = itemsPlugin.getSkills().highestLevel(player, de.aetherion.items.skill.AetherSkill.Category.MINING);
            }
        } catch (RuntimeException | LinkageError ex) {
            // no skills here: only the switch is told
        }
        if (open() && level >= need) {
            return;
        }
        if (!passTold.add(player.getUniqueId())) {
            return;
        }
        boolean german = LullText.t(player, "en", "de").equals("de");
        String first = open()
                ? (german ? "§7Spieler brauchen Bergbau " + need + ". Du: " + level + "." : "§7Players need Mining " + need + ". You: " + level + ".")
                : (german ? "§7Für Spieler noch zu (admins only)." : "§7Still shut for players (admins only).");
        String second = open()
                ? (german ? "§7Du gehst als Team durch." : "§7You pass as staff.")
                : (german ? "§7Offen: Bergbau " + need + " nötig." : "§7Once open: Mining " + need + " needed.");
        try {
            de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.ARROW,
                    LullText.c(german ? "§dTeam-Zugang" : "§dStaff pass"), net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
                    java.util.List.of(LullText.c(first), LullText.c(second)), 200);
        } catch (LinkageError | RuntimeException older) {
            // an older Core: staff simply pass
        }
    }

    public void enter(Player player) {
        enter(player, null);
    }

    /** {@code exit}: where {@code /lullveins leave} brings them back to (null = where they stand now). */
    void enter(Player player, Location exit) {
        enter(player, exit, false);
    }

    /**
     * {@code byShaft}: they rode Kalle's chain shaft down from the isle, so they come in the way it looks: in a cage
     * over the Kernring that glides down and lets them out in front of the lift (Robb 2026-12-04).
     */
    void enter(Player player, Location exit, boolean byShaft) {
        if (!running || world == null) {
            if (!hostedHere()) {
                // This server cannot see the host's switch: its own lullveins.yml (open, min-mining-level) decides
                // who is sent over, so nobody is carried across only to be turned away.
                if (!mayEnter(player, true)) {
                    return;
                }
                if (!sendDown(player)) {
                    LullText.say(player, "§7The way down is stuck. Try again in a moment.", "§7Der Weg nach unten klemmt. Versuch es gleich nochmal.");
                }
                return;
            }
            LullText.say(player, "§dLullveins §7isn't here right now.", "§dLullveins §7ist gerade nicht da.");
            return;
        }
        if (isLull(player.getWorld())) {
            // inside, the command is the way back to the middle: Kalle on the Kernring (Robb 2026-12-04:
            // "natürlich kann man hier /lullveins machen! und kommt quasi, zu kalle")
            Location ring = spawnPoint(world);
            player.teleportAsync(ring).thenAccept(ok -> {
                if (ok) {
                    player.setFallDistance(0f);
                    player.playSound(ring, Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.8f, 0.8f);
                    de.aetherion.mining.isle.MineText.bar(player, LullText.de(player)
                            ? "§dZurück bei Kalle §8· §7/lullveins leave bringt dich nach oben"
                            : "§dBack with Kalle §8· §7/lullveins leave takes you up");
                }
            });
            return;
        }
        if (!mayEnter(player, true)) {
            return;
        }
        comeIn(player, exit, byShaft);
    }

    /** Into the sphere (the rules are checked): in the cage over the Kernring, or straight onto the ring. */
    private void comeIn(Player player, Location exit, boolean byShaft) {
        if (exit != null || !isLull(player.getWorld())) {
            exits.put(player.getUniqueId(), exit != null ? exit.clone() : player.getLocation().clone());
        }
        boolean cage = byShaft && lift != null;
        // already in this world (came across the network onto the Kernring): no world change tells the parts
        boolean wasHere = isLull(player.getWorld());
        Location to = cage ? lift.arrivalStart(world) : spawnPoint(world);
        player.teleportAsync(to).thenAccept(ok -> {
            if (!ok) {
                return;
            }
            player.setFallDistance(0f);
            if (cage) {
                lift.arrive(player);
            }
            if (wasHere) {
                greet(player, to);
                return;
            }
            boolean de = LullText.de(player);
            HudStage.title(player, Title.title(LullText.c("§d§lLullveins"),
                    LullText.c(de ? "§7Himmel. Hölle. Das Herz dazwischen." : "§7Heaven. Hell. The Heart between."),
                    Title.Times.times(Duration.ofMillis(600), Duration.ofMillis(3200), Duration.ofMillis(900))));
            player.playSound(to, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.AMBIENT, 1.0f, 0.6f);
            player.playSound(to, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, 1.2f, 0.55f);
        });
    }

    public void leave(Player player) {
        if (!isLull(player.getWorld())) {
            return;
        }
        if (dedicated()) {
            goUp(player);
            return;
        }
        Location back = exits.remove(player.getUniqueId());
        if (back == null || back.getWorld() == null || isLull(back.getWorld())) {
            World main = Bukkit.getWorlds().get(0);
            back = main.getSpawnLocation();
        }
        run.left(player);
        player.teleportAsync(back).thenAccept(ok -> {
            if (ok) {
                player.setFallDistance(0f);
                LullText.say(player, "§7Back up. The Heart keeps beating without you. Slower.",
                        "§7Wieder oben. Das Herz schlägt weiter. Langsamer.");
            }
        });
    }

    // ── Across the network (the sphere on its own server since 2026-12-13) ──────────────────────────────────────

    /**
     * Not hosted here: across to the server that hosts the sphere. It lets them in through the cage over the Kernring
     * ({@code /lullveins arrive} replayed there once the character is in place). No chat line: the ride (or the bar
     * below) says it.
     */
    boolean sendDown(Player player) {
        NetworkRouter router = router();
        String host = hostServer();
        if (router == null || !router.canTravel() || host.isBlank() || host.equalsIgnoreCase(router.here())) {
            return false;
        }
        ticket(player, downKey);
        boolean sent = router.travel(player, host, RouteBook.Kind.COMMAND, "lullveins arrive", "", "lullveins");
        if (!sent) {
            player.getPersistentDataContainer().remove(downKey);
        }
        return sent;
    }

    /** From the sphere's own server back to the main world, to the foot of Kalle's headframe ({@code /lullveins landing}). */
    boolean sendUp(Player player) {
        NetworkRouter router = router();
        if (router == null || !router.canTravel()) {
            return false;
        }
        String main = router.serverFor("main");
        if (main.isBlank() || main.equalsIgnoreCase(router.here())) {
            return false;
        }
        ticket(player, upKey);
        boolean sent = router.travel(player, main, RouteBook.Kind.COMMAND, "lullveins landing", "", "lullveins-up");
        if (!sent) {
            player.getPersistentDataContainer().remove(upKey);
        }
        return sent;
    }

    /** {@code /lullveins leave} (or Kalle's "back up") on the sphere's own server: the chain hauls them up, across. */
    private void goUp(Player player) {
        run.left(player);
        player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS, 60, 0, false, false, false));
        player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 1.0f, 0.6f);
        player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS, 0.8f, 0.8f);
        de.aetherion.core.api.ActionBarLane.show(player, LullText.c("§eKalle §8» §7" + LullText.t(player,
                "Hold on. Up you go.", "Festhalten. Es geht nach oben.")), 60);
        if (!sendUp(player)) {
            player.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
            LullText.say(player, "§7The chain is stuck. Try again in a moment.", "§7Die Kette klemmt. Versuch es gleich nochmal.");
        }
    }

    /**
     * {@code /lullveins arrive} on the host, replayed by the router once the character has come across: through the
     * cage over the Kernring. Whoever is riding it already (the join put them in, see {@link #onSpawnPlace}) only gets
     * the greeting. Turned away here after all (the switch went off meanwhile): back up at once.
     */
    private void arrive(Player player) {
        // The server that sent them checked the door before the ride (Ben 2026-12-17: Mining 28, carried all the
        // way down, bounced back from here twice). Its word stands: whoever comes with a fresh ticket is let in,
        // unless the sphere was closed for players meanwhile. Without a ticket (a typed command) the door here decides.
        boolean ticket = spend(player, downKey);
        if (!running || world == null) {
            whenFree(player, () -> {
                if (!sendUp(player)) {
                    LullText.say(player, "§dLullveins §7isn't here right now.", "§dLullveins §7ist gerade nicht da.");
                }
            });
            return;
        }
        boolean allowed = ticket ? open() || player.hasPermission(ADMIN) : mayEnter(player, true);
        if (!allowed) {
            if (ticket) {
                mayEnter(player, true);                 // says why (closed)
            }
            if (dedicated()) {
                whenFree(player, () -> sendUp(player));
            }
            return;
        }
        if (lift != null && lift.riding(player)) {
            // the dark of the shaft (it came across with the character) lifts as the cage comes into the light
            player.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
            greet(player, player.getLocation());
            return;
        }
        comeIn(player, null, true);
    }

    /** The name card and the Heart's beat on the way in. */
    private void greet(Player player, Location at) {
        boolean de = LullText.de(player);
        HudStage.title(player, Title.title(LullText.c("§d§lLullveins"),
                LullText.c(de ? "§7Himmel. Hölle. Das Herz dazwischen." : "§7Heaven. Hell. The Heart between."),
                Title.Times.times(Duration.ofMillis(600), Duration.ofMillis(3200), Duration.ofMillis(900))));
        player.playSound(at, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.AMBIENT, 1.0f, 0.6f);
        player.playSound(at, Sound.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, 1.2f, 0.55f);
        seen(player);
        run.hud(player);
        LullChip.show(this, player);
        cast.welcome(player);
    }

    /**
     * {@code /lullveins landing} on the main world, replayed by the router after the way up: out of the cage at the
     * foot of Kalle's headframe on the Mining Isle. Only with the ticket the sphere's server wrote before the hop.
     */
    private void landing(Player player) {
        // Without the ticket (it did not come across, or came late) only whoever stands down by the shaft is brought
        // out: nobody is ever left at the bottom (Ben 2026-12-17), and a typed command moves nobody elsewhere.
        if (!spend(player, upKey) && (shaft == null || !shaft.near(player))) {
            return;
        }
        Location to = shaft == null ? null : shaft.landing();
        if (to == null) {
            to = Bukkit.getWorlds().get(0).getSpawnLocation();
        } else {
            shaft.cameUp(player);
        }
        Location at = to;
        player.teleportAsync(at).thenAccept(ok -> {
            if (!ok) {
                return;
            }
            player.setFallDistance(0f);
            player.playSound(at, Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.9f, 0.7f);
            player.playSound(at, Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.8f, 0.7f);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    player.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
                }
            }, 8L);
            LullText.say(player, "§7Back up. The Heart keeps beating without you. Slower.",
                    "§7Wieder oben. Das Herz schlägt weiter. Langsamer.");
        });
    }

    /** Runs {@code then} once the player's character has come across (at most ~15 s), on the main thread. */
    private void afterArrival(Player player, Runnable then) {
        new org.bukkit.scheduler.BukkitRunnable() {
            private int waited;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                waited += 5;
                NetworkRouter router = router();
                var transport = router == null ? null : router.transport();
                if (transport != null && transport.isArriving(player.getUniqueId()) && waited < 300) {
                    return;
                }
                cancel();
                then.run();
            }
        }.runTaskTimer(plugin, 5L, 5L);
    }

    /**
     * Runs {@code then} once the character that just came across is no longer held (arriving or settling, ~2 s at
     * most after the apply; ~10 s cap): a hop asked for while it is held is swallowed by the transport.
     */
    private void whenFree(Player player, Runnable then) {
        new org.bukkit.scheduler.BukkitRunnable() {
            private int waited;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                waited += 5;
                NetworkRouter router = router();
                var transport = router == null ? null : router.transport();
                if (transport != null && transport.isHeld(player.getUniqueId()) && waited < 200) {
                    return;
                }
                cancel();
                then.run();
            }
        }.runTaskTimer(plugin, 5L, 5L);
    }

    /** The router will replay {@code /lullveins …} for this player here (a hop's route is waiting). */
    private static boolean routedHere(Player player, String sub) {
        NetworkRouter router = router();
        if (router == null) {
            return false;
        }
        try {
            RouteBook.Route route = router.routes().pendingFor(player.getUniqueId(), router.here());
            return route != null && route.label().equals("lullveins") && route.args().length > 0
                    && route.args()[0].equalsIgnoreCase(sub);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * On the sphere's own server nobody stands anywhere else: whoever joins comes into the Lullveins. Over the shaft
     * (a route says {@code arrive}) they come in the cage over the Kernring, which picks them up a tick after the join;
     * otherwise where they logged out down here, or on the Kernring.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    @SuppressWarnings("deprecation")
    public void onSpawnPlace(org.spigotmc.event.player.PlayerSpawnLocationEvent event) {
        if (!dedicated() || world == null) {
            return;
        }
        Player player = event.getPlayer();
        if (routedHere(player, "arrive") && lift != null) {
            event.setSpawnLocation(lift.arrivalStart(world));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline() || !isLull(player.getWorld())) {
                    return;
                }
                lift.arrive(player);
                if (!lift.riding(player)) {
                    player.teleport(spawnPoint(world));
                }
            }, 1L);
            return;
        }
        Location at = event.getSpawnLocation();
        if (at == null || !isLull(at.getWorld())) {
            event.setSpawnLocation(spawnPoint(world));
        }
    }

    // ── Rules of the place ───────────────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !isLull(player.getWorld())) {
            return;
        }
        EntityDamageEvent.DamageCause cause = event.getCause();
        // Falls are vanilla here too (Robb 2026-12-06); only a ride on Kalle's lift never hurts.
        if (cause == EntityDamageEvent.DamageCause.FALL) {
            if (lift != null && lift.riding(player)) {
                event.setCancelled(true);
            }
            return;
        }
        // HOT_FLOOR: the magma in Hell's south sector of the Stollen.
        if (cause == EntityDamageEvent.DamageCause.SUFFOCATION
                || cause == EntityDamageEvent.DamageCause.FLY_INTO_WALL || cause == EntityDamageEvent.DamageCause.DROWNING
                || cause == EntityDamageEvent.DamageCause.HOT_FLOOR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (world != null && isLull(player.getWorld())) {
            event.setRespawnLocation(spawnPoint(world));
        }
    }

    /** A Lullveins item on the ground reads in the language of whoever picks it up. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (items == null || !(event.getEntity() instanceof Player player)) {
            return;
        }
        org.bukkit.inventory.ItemStack fresh = items.inLanguage(event.getItem().getItemStack(), LullText.de(player));
        if (fresh != null) {
            event.getItem().setItemStack(fresh);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // a little after the character has arrived: what they carry reads in their language
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && items != null) {
                items.speak(player);
            }
        }, 60L);
        if (world == null || !isLull(player.getWorld())) {
            return;
        }
        if (dedicated()) {
            // On the sphere's own server the character comes across first (skills, language, the Lullveins' marks);
            // over the shaft the router's /lullveins arrive does the rest.
            if (routedHere(player, "arrive") || routedHere(player, "admin")) {
                return;
            }
            afterArrival(player, () -> settle(player, true));
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> settle(player, false), 10L);
    }

    /** Someone who logged in down here: allowed, out of rock and the lift shaft, the HUD and Kalle. */
    private void settle(Player player, boolean acrossNetwork) {
        if (!player.isOnline() || !isLull(player.getWorld())) {
            return;
        }
        if (!mayEnter(player, false)) {
            if (acrossNetwork) {
                // not by the shaft (an old ledger, a closed switch): back to wherever they were in the main world,
                // never to the foot of the shaft they have not reached yet
                whenFree(player, () -> {
                    NetworkRouter router = router();
                    if (router != null && router.canTravel()) {
                        router.travel(player, router.serverFor("main"), RouteBook.Kind.NONE, "", "", "lullveins-closed");
                    }
                });
            } else {
                World main = Bukkit.getWorlds().get(0);
                player.teleportAsync(main.getSpawnLocation());
            }
            return;
        }
        org.bukkit.block.Block feet = player.getLocation().getBlock();
        if (lift == null || !lift.riding(player)) {
            if (LullLift.inShaft(player.getLocation()) || !feet.isPassable() || !feet.getRelative(0, 1, 0).isPassable()) {
                // In the lift shaft, or in rock (the world was generated anew while they were away).
                player.teleportAsync(spawnPoint(world));
            }
        }
        run.hud(player);
        seen(player);
        LullChip.show(this, player);
        cast.welcome(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (run != null) {
            run.left(event.getPlayer());
        }
        LullChip.clear(event.getPlayer());
        if (hunt != null) {
            hunt.forget(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (isLull(event.getFrom())) {
            run.left(player);
            LullChip.clear(player);
            cast.leftWorld(player);
            if (hunt != null) {
                hunt.forget(player.getUniqueId());
            }
            if (finds != null) {
                finds.leftWorld(player);
            }
        } else if (isLull(player.getWorld())) {
            run.hud(player);
            if (items != null) {
                items.speak(player);
            }
            LullChip.show(this, player);
            seen(player);
            // The first time, Kalle (right behind the landing) says what to do here in three sentences.
            cast.welcome(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (isLull(event.getBlock().getWorld()) && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (isLull(event.getBlock().getWorld()) && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }

    /** Only Lullveins ore breaks here. The scenery stays, even where a shared allowlist would let it go. */
    private boolean scenery(Player player, org.bukkit.block.Block block) {
        return isLull(block.getWorld()) && player.getGameMode() != GameMode.CREATIVE && LullRun.tier(block.getType()) <= 0;
    }

    @EventHandler(ignoreCancelled = true)
    public void onSceneryDamage(BlockDamageEvent event) {
        if (scenery(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSceneryBreak(BlockBreakEvent event) {
        if (scenery(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
            event.setDropItems(false);
        }
    }

    /** Bone meal is building too: Hell's fungus would grow into huge fungi on the nylium. */
    @EventHandler(ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        if (isLull(event.getBlock().getWorld()) && (event.getPlayer() == null || event.getPlayer().getGameMode() != GameMode.CREATIVE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGrow(StructureGrowEvent event) {
        if (isLull(event.getWorld()) && (event.getPlayer() == null || event.getPlayer().getGameMode() != GameMode.CREATIVE)) {
            event.setCancelled(true);
        }
    }

    // ── /lullveins ───────────────────────────────────────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("admin")) {
            if (!sender.hasPermission(ADMIN)) {
                sender.sendMessage("§cNo permission.");
                return true;
            }
            admin(sender, args);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only. Admin: /lullveins admin status|open|close");
            return true;
        }
        if (sub.equals("leave") || sub.equals("verlassen") || sub.equals("exit")) {
            leave(player);
            return true;
        }
        // the two ends of a hop across the network (replayed by the router, not for typing; see arrive / landing)
        if (sub.equals("arrive")) {
            if (hostedHere()) {
                arrive(player);
            } else {
                enter(player);
            }
            return true;
        }
        if (sub.equals("landing")) {
            landing(player);
            return true;
        }
        if (sub.equals("journal") || sub.equals("page") || sub.equals("seite")) {
            // The Lullveins page of the Journal (Atlas): for everyone who has been down here, on every server.
            if (journal == null) {
                LullText.say(player, "§dLullveins §7isn't here right now.", "§dLullveins §7ist gerade nicht da.");
            } else if (knows(player) || mayEnter(player, true)) {
                journal.open(player);
            }
            return true;
        }
        enter(player);
        return true;
    }

    private void admin(CommandSender sender, String[] args) {
        String what = args.length < 2 ? "status" : args[1].toLowerCase(Locale.ROOT);
        Player player = sender instanceof Player p ? p : null;
        if (what.equals("shaft") && shaft != null) {
            // Kalle's chain shaft in the world above: works on every server, the sphere need not be hosted here.
            String how = args.length < 3 ? "here" : args[2].toLowerCase(Locale.ROOT);
            if (how.equals("remove") || how.equals("weg")) {
                sender.sendMessage(shaft.remove());
            } else if (how.equals("status")) {
                sender.sendMessage(shaft.describe());
            } else if (player != null) {
                sender.sendMessage(shaft.placeHere(player));
            }
            return;
        }
        if (!running) {
            // Not the host: only this server's own switch (who /lullveins sends over) can be changed here, and tp
            // goes across to the host.
            switch (what) {
                case "tp" -> {
                    NetworkRouter router = router();
                    String host = hostServer();
                    if (player == null || router == null || host.isBlank() || host.equalsIgnoreCase(router.here())
                            || !router.travel(player, host, RouteBook.Kind.COMMAND,
                            "lullveins admin tp " + (args.length < 3 ? "ring" : args[2]), "", "lullveins-admin")) {
                        sender.sendMessage("§dLullveins §7is hosted on §f" + (host.isBlank() ? "no server" : host) + "§7; the hop did not start.");
                    }
                }
                case "open", "close" -> {
                    cfg.set("open", what.equals("open"));
                    saveCfg();
                    sender.sendMessage("§dLullveins §7is hosted elsewhere. This server now sends " + (open() ? "§aeveryone" : "§conly admins") + " §7over.");
                }
                case "reload" -> {
                    reload();
                    if (shaft != null) {
                        shaft.rebuild();
                    }
                    sender.sendMessage("§7lullveins.yml reloaded.");
                }
                default -> sender.sendMessage("§dLullveins §7is hosted on §f" + (hostServer().isBlank() ? "no server" : hostServer())
                        + " §7(host: " + hostSetting() + "). Here only §fopen§7, §fclose§7, §freload §7and §ftp §7work; the switch decides who §f/lullveins §7sends over (now "
                        + (open() ? "§aeveryone" : "§conly admins") + "§7).");
            }
            return;
        }
        switch (what) {
            case "open", "close" -> {
                cfg.set("open", what.equals("open"));
                saveCfg();
                sender.sendMessage("§dLullveins §7is now " + (open() ? "§aopen §7(Mining " + cfg.getInt("min-mining-level", 30) + "+)" : "§cadmins only") + "§7.");
            }
            case "status" -> {
                sender.sendMessage("§dLullveins §7world §f" + worldName() + " §7on §f" + hostServer() + " §7· " + (world == null ? "§cnot loaded" : "§aloaded")
                        + " §7· " + (open() ? "§aopen" : "§cadmins only") + " §7· players §f" + (world == null ? 0 : world.getPlayers().size()));
                if (shaft != null) {
                    sender.sendMessage(shaft.describe());
                }
                if (player != null && run != null) {
                    sender.sendMessage("§7Your run: active §f" + run.active(player) + " §7· pillars §f"
                            + Integer.bitCount(run.pillars(player)) + "/6 §7· sky §f" + run.voices(player, true)
                            + " §7· ember §f" + run.voices(player, false) + " §7· done §f" + run.done(player));
                }
            }
            case "tp" -> {
                if (player == null || world == null) {
                    return;
                }
                String where = args.length < 3 ? "ring" : args[2].toLowerCase(Locale.ROOT);
                Location to = switch (where) {
                    case "heaven", "himmel" -> LullLift.Stop.HEAVEN.landing(world);
                    case "hell", "hoelle", "hölle" -> LullLift.Stop.HELL.landing(world);
                    case "city", "stadt" -> new Location(world, 0.5, LullShape.HEAVEN_TOP + 1, -40.5, 0f, -35f);
                    case "stollen", "mines" -> new Location(world, 0.5, LullShape.HEAVEN_TOP + LullMines.FLOOR[0] + 1, -47.5, -90f, 0f);
                    case "hallen", "halls" -> new Location(world, 0.5, LullShape.HEAVEN_TOP + LullMines.FLOOR[1] + 1, 37.5, 180f, 10f);
                    case "tiefe", "deep" -> new Location(world, 0.5, LullShape.HEAVEN_TOP + LullMines.FLOOR[2] + 1, 40.5, 0f, 0f);
                    default -> spawnPoint(world);
                };
                if (!isLull(player.getWorld())) {
                    exits.put(player.getUniqueId(), player.getLocation().clone());
                }
                player.teleportAsync(to);
            }
            case "drill" -> {
                Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : player;
                if (target == null) {
                    sender.sendMessage("§cWho?");
                    return;
                }
                target.getInventory().addItem(items.newDrill(LullText.de(target)));
                sender.sendMessage("§7Gave a Lull Drill I to §f" + target.getName() + "§7.");
            }
            case "splinters" -> {
                if (player == null) {
                    return;
                }
                int n = args.length >= 3 ? parse(args[2], 64) : 64;
                while (n > 0) {
                    int stack = Math.min(64, n);
                    player.getInventory().addItem(items.splinters(stack, LullText.de(player)));
                    n -= stack;
                }
            }
            case "module" -> {
                if (player == null) {
                    return;
                }
                LullItems.Module m = LullItems.Module.byId(args.length >= 3 ? args[2] : "");
                if (m == null) {
                    sender.sendMessage("§7Modules: glutkern, himmelslinse, kompressor, funkenfaenger");
                    return;
                }
                player.getInventory().addItem(items.module(m, LullText.de(player)));
            }
            case "fill" -> {
                if (player != null) {
                    run.fill(player);
                    sender.sendMessage("§7All six pillars sing for you. Talk to Ysolde.");
                }
            }
            case "reset" -> {
                if (player != null) {
                    run.reset(player);
                    sender.sendMessage("§7Your run is reset.");
                }
            }
            case "intro" -> {
                // Test: Kalle's first-arrival explanation again, right now.
                if (player != null && isLull(player.getWorld())) {
                    cast.greet(player);
                } else {
                    sender.sendMessage("§7Stand in Lullveins for this.");
                }
            }
            case "finds" -> {
                if (player == null) {
                    return;
                }
                if (args.length >= 3 && args[2].equalsIgnoreCase("reset")) {
                    finds.reset(player);
                    sender.sendMessage("§7Your finds are reset.");
                    return;
                }
                int mask = finds.mask(player);
                sender.sendMessage("§7Finds: Heaven §f" + Integer.bitCount(mask & 0xff) + "/8 §7· Hell §f"
                        + Integer.bitCount((mask >>> 8) & 0xff) + "/8 §8(/lullveins admin finds reset)");
            }
            case "refill" -> {
                // paints the ore layer anew right now: today's, or of the day given (a number added to today)
                long day = daily.today();
                if (args.length > 2) {
                    try {
                        day += Long.parseLong(args[2]);
                    } catch (NumberFormatException ignored) {
                        // today then
                    }
                }
                sender.sendMessage(daily.begin(day) ? "§7Painting the veins of day " + day + " (a few seconds)."
                        : "§7A refill is running already.");
            }
            case "daily" -> sender.sendMessage(daily.status() + "\n" + hunt.status());
            case "respawn" -> {
                heart.remove();
                cast.shutdown();
                finds.respawn();
                sender.sendMessage("§7Heart, NPCs and props respawn within two seconds.");
            }
            case "reload" -> {
                reload();
                if (shaft != null) {
                    shaft.rebuild();
                }
                sender.sendMessage("§7lullveins.yml reloaded.");
            }
            default -> sender.sendMessage("§7/lullveins admin status|open|close|tp [ring|heaven|hell|city|stollen|hallen|tiefe]|drill [player]|splinters [n]|module <id>|fill|reset|intro|finds [reset]|respawn|shaft [remove|status]|reload");
        }
    }

    private static int parse(String s, int fallback) {
        try {
            return Math.max(1, Math.min(2304, Integer.parseInt(s)));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("leave");
            out.add("journal");
            if (sender.hasPermission(ADMIN)) {
                out.add("admin");
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("admin") && sender.hasPermission(ADMIN)) {
            out.addAll(List.of("status", "open", "close", "tp", "drill", "splinters", "module", "fill", "reset", "intro", "finds", "respawn", "reload", "daily", "refill"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("tp")) {
            out.addAll(List.of("ring", "heaven", "hell", "city", "stollen", "hallen", "tiefe"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("admin") && args[1].equalsIgnoreCase("module")) {
            for (LullItems.Module m : LullItems.Module.values()) {
                out.add(m.id);
            }
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.startsWith(last));
        return out;
    }
}
