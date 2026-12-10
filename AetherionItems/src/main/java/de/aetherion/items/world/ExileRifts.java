package de.aetherion.items.world;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.LightPillar;
import de.aetherion.core.api.Stash;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.exile.ExileVials;
import de.aetherion.items.core.ItemKeys;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * How the Exile's vials are earned (summoning concept, 2026-12-10; Robb: "Man muss irgendwie diese Fiolen bekommen
 * können ... Das muss alles geil sein"). The island froze one evening a thousand years ago; where each of its four
 * bosses fell, that evening still bleeds through. Now and then a <b>rift</b> opens in the boss's own district (the
 * crater, the Little Theatre, the observatory, the Root-Ground), marked by a column of light that can be seen from
 * across the island. Whoever walks up to it breaks it open: <b>shades</b> of that evening step out (the Sun Guard's
 * ash, the theatre's extras, the star-glass, the root brood), then their core. Who fought them takes the boss's
 * <b>resonance</b> (Nachhall) with them; when it is full the boss's vial forms in their bag, ready for the site.
 * Each closed rift tells one line of what happened there (the caption plate), so grinding is also reading the
 * island. The Keeper of The Last Bell still brews a vial from isle finds for those who would rather not fight.
 *
 * <p>Rules: a district has one rift at a time and none while its boss is awake; a rift opens only while someone is
 * in the district; it waits a few minutes and closes if nobody comes; a breached rift that everyone walks away from
 * closes without paying. Shades never leave their rift, never take aim at anything but players, never burn, and
 * leave no vanilla drop, puff or particle: they go in the boss's colour. The rifts find their ground themselves
 * (the district's surveyed floors, {@code exile-rift-ground.json}; the floor of its height band where there is no survey). Counts top right, notes under the
 * compass, nothing in the chat.
 *
 * <p>Numbers live under {@code exile-rifts.*} in the Items config (code defaults when the live file has none).
 */
public final class ExileRifts implements Listener, Runnable {

    public static final String WORLD = "aetherion_exile";
    public static final String TAG = "aetherion_exile_shade";

    /** One of the four boss districts: where its rifts may open and what comes out of them. */
    enum District {
        CRATER("hollow_sun", "The Knight's Fall", "Der Sturz des Ritters", 0xFFAA28,
                96, -112, 44, 0, 95, 132, new double[] {96.5, -111.5, 14}),
        THEATRE("hanging_saint", "The Little Theatre", "Das Kleine Theater", 0xE678DC,
                -23, 69, 30, 24, 142, 160, new double[] {-35.5, 69.5, 6}),
        OBSERVATORY("helios", "The Observatory", "Das Observatorium", 0xFFF078,
                -114, -166, 22, 0, 150, 178, new double[] {-126.5, -165.5, 7}),
        GARDEN("world_eater", "The Root-Ground", "Der Wurzelgrund", 0x46A046,
                -124, 44, 34, 0, 128, 150, null);

        final String boss;
        final String nameEn;
        final String nameDe;
        final int rgb;
        final double cx;
        final double cz;
        /** Radius of a round district, or the half width in x of a box (then {@link #halfZ} is its half depth). */
        final double rx;
        final double halfZ;
        final int y0;
        final int y1;
        /** x, z and a keep-out radius round the boss site (null: none in the district). */
        final double[] site;

        District(String boss, String nameEn, String nameDe, int rgb, double cx, double cz, double rx, double halfZ,
                 int y0, int y1, double[] site) {
            this.boss = boss;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
            this.rgb = rgb;
            this.cx = cx;
            this.cz = cz;
            this.rx = rx;
            this.halfZ = halfZ;
            this.y0 = y0;
            this.y1 = y1;
            this.site = site;
        }

        boolean contains(Location at) {
            if (at == null) {
                return false;
            }
            double y = at.getY();
            if (y < y0 - 4 || y > y1 + 8) {
                return false;
            }
            double dx = at.getX() - cx;
            double dz = at.getZ() - cz;
            return halfZ > 0 ? Math.abs(dx) <= rx && Math.abs(dz) <= halfZ : dx * dx + dz * dz <= rx * rx;
        }

        boolean clearOfSite(double x, double z) {
            if (site == null) {
                return true;
            }
            double dx = x - site[0];
            double dz = z - site[1];
            return dx * dx + dz * dz > site[2] * site[2];
        }

        Color color() {
            return Color.fromRGB(rgb);
        }

        TextColor text() {
            return TextColor.color(rgb);
        }

        String name(boolean german) {
            return german ? nameDe : nameEn;
        }
    }

    /** One kind of shade: its body, name and what it carries. */
    private record Shade(EntityType type, String body, String nameEn, String nameDe, double scale, Material hand,
                         Material head, int leather) {
    }

    private static final Map<District, List<Shade>> SHADES = new EnumMap<>(District.class);
    private static final Map<District, Shade> CORES = new EnumMap<>(District.class);

    static {
        // The body is the shade's own modelled one (BossEngine boss forge, shades.py); the mob under it only walks
        // and hits. None of them shoots: what holds a bow in its body fights with it as a staff.
        SHADES.put(District.CRATER, List.of(
                new Shade(EntityType.ZOMBIE, "shade_sunguard", "Ash of the Sun Guard", "Asche der Sonnengarde", 1.0,
                        Material.GOLDEN_SWORD, Material.GOLDEN_HELMET, -1),
                new Shade(EntityType.ZOMBIE, "shade_guardsman", "Scorched Guardsman", "Versengter Gardist", 1.05,
                        Material.GOLDEN_AXE, Material.GOLDEN_HELMET, -1)));
        CORES.put(District.CRATER, new Shade(EntityType.PIGLIN_BRUTE, "shade_caedmon", "Caedmon's Shadow", "Caedmons Schatten", 1.35,
                Material.GOLDEN_AXE, null, -1));
        SHADES.put(District.THEATRE, List.of(
                new Shade(EntityType.ZOMBIE, "shade_extra", "Faded Extra", "Verblasster Statist", 1.0, null, Material.LEATHER_HELMET, 0x8A4C9A),
                new Shade(EntityType.VEX, "shade_prompter", "Prompter", "Souffleur", 1.0, null, null, -1)));
        CORES.put(District.THEATRE, new Shade(EntityType.ZOMBIE, "shade_lead", "The Lead Who Never Bowed", "Die Hauptrolle ohne Verbeugung",
                1.4, null, Material.LEATHER_HELMET, 0xE678DC));
        SHADES.put(District.OBSERVATORY, List.of(
                new Shade(EntityType.ZOMBIE, "shade_watcher", "Star-Glass Watcher", "Sternglas-Wächter", 1.0, Material.IRON_SWORD, Material.IRON_HELMET, -1),
                new Shade(EntityType.ZOMBIE, "shade_novice", "Blinded Novice", "Geblendeter Novize", 1.0, null, Material.GOLDEN_HELMET, -1)));
        CORES.put(District.OBSERVATORY, new Shade(EntityType.ZOMBIE, "shade_astronomer", "The Last Astronomer", "Der letzte Sterndeuter",
                1.35, Material.BLAZE_ROD, Material.IRON_HELMET, -1));
        SHADES.put(District.GARDEN, List.of(
                new Shade(EntityType.ZOMBIE, "shade_gardener", "Root-Bound Gardener", "Wurzelgebundener Gärtner", 1.0, Material.IRON_HOE,
                        Material.LEATHER_HELMET, 0x4B6B2F),
                new Shade(EntityType.SPIDER, "shade_brood", "Root Brood", "Wurzelbrut", 0.8, null, null, -1)));
        CORES.put(District.GARDEN, new Shade(EntityType.RAVAGER, "shade_seedling", "What Grew Under the Seed", "Was unter dem Samen wuchs",
                0.85, null, null, -1));
    }

    /**
     * What each closed rift tells (one line on the caption plate, in turn). Hooks for the storytelling pass: more
     * lines can be added here without touching the rules.
     */
    private static final Map<District, String[][]> LINES = new EnumMap<>(District.class);

    static {
        LINES.put(District.CRATER, new String[][] {
                {"The Sun Guard held the crater's rim until the sky came down on them.", "Die Sonnengarde hielt den Kraterrand, bis der Himmel auf sie fiel."},
                {"Caedmon told his men to kneel. He alone stayed standing.", "Caedmon befahl seinen Männern zu knien. Nur er blieb stehen."},
                {"The star did not fall. It was called down, and it answered.", "Der Stern fiel nicht. Er wurde gerufen, und er antwortete."},
                {"The sword still points at the place in the sky it came from.", "Das Schwert zeigt noch immer auf die Stelle am Himmel, von der es kam."}});
        LINES.put(District.THEATRE, new String[][] {
                {"Every seat was sold that night. Every seat is still taken.", "Jeder Platz war an dem Abend verkauft. Jeder ist noch besetzt."},
                {"Seraphine sang the lullaby for the king's child. The child never woke.", "Seraphine sang das Wiegenlied für das Kind des Königs. Es wachte nie auf."},
                {"The extras were told to hold their places until the curtain. Nobody called it.", "Den Statisten wurde gesagt, sie sollen bis zum Vorhang stehen. Niemand rief ihn."},
                {"Elin wound the music box one last time and hid the key.", "Elin zog die Spieluhr ein letztes Mal auf und versteckte den Schlüssel."}});
        LINES.put(District.OBSERVATORY, new String[][] {
                {"They measured the sun every evening. That evening it measured them.", "Sie vermaßen jeden Abend die Sonne. An dem Abend vermaß sie sie."},
                {"The star ring was built to hold a heart, not to look at one.", "Der Sternenring wurde gebaut, um ein Herz zu halten, nicht um es anzusehen."},
                {"Orrin wrote: something under everything is still beating. Then he stopped writing.", "Orrin schrieb: unter allem schlägt noch etwas. Dann schrieb er nicht mehr."},
                {"The glass remembers the light that broke it.", "Das Glas erinnert sich an das Licht, das es zerbrach."}});
        LINES.put(District.GARDEN, new String[][] {
                {"The gardener kept the roots back for a thousand years. Nobody thanked him.", "Der Gärtner hielt die Wurzeln tausend Jahre zurück. Niemand dankte ihm."},
                {"The Unbroken knelt at the gate so the seed would not wake.", "Der Unbroken kniete am Tor, damit der Same nicht erwacht."},
                {"Whatever ate the world was planted here, on purpose.", "Was die Welt fraß, wurde hier gepflanzt. Mit Absicht."},
                {"Roots do not grow toward the light here. They grow toward the Maw.", "Wurzeln wachsen hier nicht zum Licht. Sie wachsen zum Schlund."}});
    }

    private enum Phase { WAITING, FIRST, CORE }

    private final class Rift {
        final District district;
        final Location foot;
        final LightPillar pillar;
        final long openedAt = System.currentTimeMillis();
        final Set<UUID> shades = new HashSet<>();
        final Set<UUID> fought = new HashSet<>();
        Phase phase = Phase.WAITING;
        long lastWatched = System.currentTimeMillis();
        int beat;

        Rift(District district, Location foot, LightPillar pillar) {
            this.district = district;
            this.foot = foot;
            this.pillar = pillar;
        }
    }

    private static volatile ExileRifts instance;

    private final JavaPlugin plugin;
    private final NamespacedKey shadeKey;
    private final NamespacedKey coreKey;
    private final Map<District, Rift> open = new EnumMap<>(District.class);
    private final Map<District, Long> nextAt = new EnumMap<>(District.class);
    private final Map<District, Integer> lineTurn = new EnumMap<>(District.class);
    private final Map<UUID, Long> openNoteAt = new HashMap<>();
    private boolean announced;

    public ExileRifts(JavaPlugin plugin) {
        this.plugin = plugin;
        this.shadeKey = new NamespacedKey(plugin, "exile_shade");
        this.coreKey = new NamespacedKey(plugin, "exile_shade_core");
        instance = this;
        readSurvey(plugin);
        long now = System.currentTimeMillis();
        for (District d : District.values()) {
            nextAt.put(d, now + 20_000L + ThreadLocalRandom.current().nextLong(40_000L));
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this, 100L, 10L);
    }

    // ------------------------------------------------------------------ config

    private ConfigurationSection cfg() {
        return plugin.getConfig().getConfigurationSection("exile-rifts");
    }

    private int num(String key, int fallback) {
        ConfigurationSection c = cfg();
        return c == null ? fallback : c.getInt(key, fallback);
    }

    private double dbl(String key, double fallback) {
        ConfigurationSection c = cfg();
        return c == null ? fallback : c.getDouble(key, fallback);
    }

    private boolean enabled() {
        ConfigurationSection c = cfg();
        return c == null || c.getBoolean("enabled", true);
    }

    /** Resonance a vial takes. */
    int vialAt() {
        return Math.max(4, num("vial", 24));
    }

    // ------------------------------------------------------------------ what others ask

    /** A shade of a rift (kept by the spawn guards, never culled as a stray hostile). */
    public static boolean isShade(Entity entity) {
        ExileRifts rifts = instance;
        return entity != null && rifts != null
                && entity.getPersistentDataContainer().has(rifts.shadeKey, PersistentDataType.STRING);
    }

    /** A player's resonance for one Exile boss (its vial id), 0 to vial - 1. */
    public static int resonance(Player player, String boss) {
        ExileRifts rifts = instance;
        return rifts == null || player == null ? 0 : rifts.read(player, boss);
    }

    /**
     * Resonance that does not come from a rift: a memory of the Faded read on the island ({@link StorySites}). The
     * {@code slot} picks the boss (0..3, wrapped), so the memories pay all four in turn. False when the rifts do
     * not run on this server.
     */
    public static boolean remember(Player player, int slot, int gain) {
        ExileRifts rifts = instance;
        if (rifts == null || player == null || gain <= 0) {
            return false;
        }
        District[] all = District.values();
        rifts.add(player, all[Math.floorMod(slot, all.length)], gain);
        return true;
    }

    private NamespacedKey resonanceKey(String boss) {
        return new NamespacedKey(plugin, "exile_resonance_" + boss);
    }

    private int read(Player player, String boss) {
        Integer value = player.getPersistentDataContainer().get(resonanceKey(boss), PersistentDataType.INTEGER);
        return value == null ? 0 : Math.max(0, value);
    }

    // ------------------------------------------------------------------ the beat

    @Override
    public void run() {
        World world = Bukkit.getWorld(WORLD);
        if (world == null) {
            return;
        }
        if (!announced) {
            announced = true;
            plugin.getLogger().info("[Proof] Exile rifts: " + District.values().length + " districts on " + WORLD
                    + (enabled() ? "" : " (switched off in exile-rifts.enabled)") + ", a vial takes " + vialAt()
                    + " resonance; surveyed floors: " + surveyed());
        }
        if (!enabled()) {
            for (District d : District.values()) {
                Rift rift = open.get(d);
                if (rift != null) {
                    close(rift, false);
                }
            }
            return;
        }
        long now = System.currentTimeMillis();
        for (District d : District.values()) {
            Rift rift = open.get(d);
            if (rift == null) {
                if (now >= nextAt.get(d) && !bossAwake(d)) {
                    List<Player> in = playersIn(world, d);
                    if (!in.isEmpty()) {
                        tryOpen(world, d, in);
                    }
                }
                continue;
            }
            tick(world, rift, now);
        }
    }

    private static boolean vulnerable(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    private List<Player> playersIn(World world, District d) {
        List<Player> in = new ArrayList<>();
        for (Player p : world.getPlayers()) {
            if (vulnerable(p) && d.contains(p.getLocation())) {
                in.add(p);
            }
        }
        return in;
    }

    private static boolean bossAwake(District d) {
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses == null) {
            return false;
        }
        try {
            return switch (d) {
                case CRATER -> bosses.alive("hollow_sun");
                case THEATRE -> bosses.alive("hanging_saint");
                // Helios and the Last Seed fight in worlds of their own: their districts stay open
                default -> false;
            };
        } catch (RuntimeException ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ opening

    private void tryOpen(World world, District d, List<Player> in) {
        Player near = in.get(ThreadLocalRandom.current().nextInt(in.size()));
        Location foot = null;
        for (int attempt = 0; attempt < 14 && foot == null; attempt++) {
            foot = ground(world, d, near.getLocation(), attempt < 8);
        }
        if (foot == null) {
            // no floor found this time: try again a little later
            nextAt.put(d, System.currentTimeMillis() + 15_000L);
            return;
        }
        LightPillar pillar = LightPillar.at(plugin, foot, 2.6, 22);
        Rift rift = new Rift(d, foot, pillar);
        open.put(d, rift);
        world.playSound(foot, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.AMBIENT, 1.4f, 0.6f);
        world.playSound(foot, Sound.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.AMBIENT, 1.0f, 0.5f);
        Vfx.wave(foot.clone().add(0, 0.1, 0), d.color(), 4.0, 20);
        plugin.getLogger().info("Exile rift opened in " + d.name() + " at " + foot.getBlockX() + " " + foot.getBlockY()
                + " " + foot.getBlockZ());
        for (Player p : in) {
            noteOpened(p, d);
        }
    }

    /**
     * A floor in the district. Where the island was surveyed (2026-12-10, {@code exile-rift-ground.json}: every
     * floor cell of the district a walker reaches, with free floor round it) the spot is drawn from that list and
     * checked against the world as it is now; a district the survey does not know keeps the old search.
     */
    private static Location ground(World world, District d, Location near, boolean close) {
        int[][] cells = SURVEYED.get(d);
        if (cells == null || cells.length == 0) {
            return scanned(world, d, near, close);
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 12; attempt++) {
            int[] c = cells[random.nextInt(cells.length)];
            if (close) {
                double dx = c[0] + 0.5 - near.getX();
                double dz = c[2] + 0.5 - near.getZ();
                double far = dx * dx + dz * dz;
                if (far < 10 * 10 || far > 30 * 30) {
                    continue;
                }
            }
            if (!world.isChunkLoaded(c[0] >> 4, c[2] >> 4)) {
                continue;
            }
            Block floor = world.getBlockAt(c[0], c[1] - 1, c[2]);
            Block one = floor.getRelative(0, 1, 0);
            Block two = floor.getRelative(0, 2, 0);
            Block three = floor.getRelative(0, 3, 0);
            if (floor.getType().isSolid() && one.isPassable() && !one.isLiquid() && two.isPassable() && !two.isLiquid()
                    && three.isPassable()) {
                return new Location(world, c[0] + 0.5, c[1], c[2] + 0.5);
            }
        }
        return null;
    }

    /** The surveyed floors by district, read once from the jar. */
    private static final Map<District, int[][]> SURVEYED = new java.util.EnumMap<>(District.class);

    private static void readSurvey(JavaPlugin plugin) {
        SURVEYED.clear();
        try (java.io.InputStream in = plugin.getResource("exile-rift-ground.json")) {
            if (in == null) {
                return;
            }
            com.google.gson.JsonObject root = com.google.gson.JsonParser.parseReader(
                    new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            com.google.gson.JsonObject districts = root.getAsJsonObject("districts");
            for (District d : District.values()) {
                if (!districts.has(d.name())) {
                    continue;
                }
                com.google.gson.JsonArray list = districts.getAsJsonArray(d.name());
                int[][] cells = new int[list.size()][];
                for (int i = 0; i < cells.length; i++) {
                    com.google.gson.JsonArray c = list.get(i).getAsJsonArray();
                    cells[i] = new int[] {c.get(0).getAsInt(), c.get(1).getAsInt(), c.get(2).getAsInt()};
                }
                SURVEYED.put(d, cells);
            }
        } catch (java.io.IOException | RuntimeException ex) {
            SURVEYED.clear();
            plugin.getLogger().warning("Exile rifts: the surveyed floors could not be read (" + ex.getMessage()
                    + "), the rifts search their ground themselves.");
        }
    }

    /** How many surveyed floor cells each district has (0 = it searches itself), for the start-up line. */
    static String surveyed() {
        StringBuilder out = new StringBuilder();
        for (District d : District.values()) {
            int[][] cells = SURVEYED.get(d);
            out.append(out.length() == 0 ? "" : ", ").append(d.name().toLowerCase(java.util.Locale.ROOT)).append(' ')
                    .append(cells == null ? 0 : cells.length);
        }
        return out.toString();
    }

    /**
     * The search the rifts used before the survey: a random spot (near {@code near} when {@code close}), the first
     * solid block from the bottom of the height band up with free blocks over it, not too close to the boss site.
     */
    private static Location scanned(World world, District d, Location near, boolean close) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double x;
        double z;
        if (close) {
            double a = random.nextDouble(Math.PI * 2);
            double r = random.nextDouble(12, 26);
            x = near.getX() + Math.cos(a) * r;
            z = near.getZ() + Math.sin(a) * r;
        } else if (d.halfZ > 0) {
            x = d.cx + random.nextDouble(-d.rx, d.rx);
            z = d.cz + random.nextDouble(-d.halfZ, d.halfZ);
        } else {
            double a = random.nextDouble(Math.PI * 2);
            double r = Math.sqrt(random.nextDouble()) * d.rx;
            x = d.cx + Math.cos(a) * r;
            z = d.cz + Math.sin(a) * r;
        }
        Location probe = new Location(world, x, d.y0, z);
        if (!d.contains(probe.clone().add(0, 1, 0)) || !d.clearOfSite(x, z)
                || !world.isChunkLoaded(probe.getBlockX() >> 4, probe.getBlockZ() >> 4)) {
            return null;
        }
        int bx = probe.getBlockX();
        int bz = probe.getBlockZ();
        for (int y = d.y0 - 2; y <= d.y1; y++) {
            Block floor = world.getBlockAt(bx, y, bz);
            if (!floor.getType().isSolid() || floor.isLiquid()) {
                continue;
            }
            Block one = floor.getRelative(0, 1, 0);
            Block two = floor.getRelative(0, 2, 0);
            Block three = floor.getRelative(0, 3, 0);
            if (one.isPassable() && !one.isLiquid() && two.isPassable() && !two.isLiquid() && three.isPassable()) {
                return new Location(world, bx + 0.5, y + 1.0, bz + 0.5);
            }
        }
        return null;
    }

    private void noteOpened(Player p, District d) {
        long now = System.currentTimeMillis();
        Long last = openNoteAt.get(p.getUniqueId());
        if (last != null && now - last < 60_000L) {
            return;
        }
        openNoteAt.put(p.getUniqueId(), now);
        boolean de = AetherServices.german(p);
        Component title = Component.text(de ? "Ein Riss öffnet sich" : "A rift opens", d.text());
        Component row = Component.text(de ? d.nameDe + " · folge der Lichtsäule" : d.nameEn + " · follow the column of light",
                NamedTextColor.GRAY);
        if (!HudNotes.show(p, BarChrome.Icon.SIGIL, title, d.text(), List.of(row), 120)) {
            ActionBarLane.show(p, title, 60);
        }
    }

    // ------------------------------------------------------------------ an open rift

    private void tick(World world, Rift rift, long now) {
        District d = rift.district;
        if (rift.foot.getWorld() != world) {
            close(rift, false);
            return;
        }
        // the column is seen from across the island
        if (rift.pillar != null) {
            rift.pillar.tick();
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(rift.foot) < 160 * 160) {
                    rift.pillar.show(p);
                } else {
                    rift.pillar.hide(p);
                }
            }
        }
        if (++rift.beat % 4 == 0) {
            Vfx.ring(rift.foot.clone().add(0, 0.08, 0), d.color(), 1.8 + (rift.beat % 8 == 0 ? 0.6 : 0.0), 18);
            Vfx.motes(rift.foot.clone().add(0, 0.6, 0), d.color(), 3, 0.9, new Vector(0, 0.06, 0), 24);
        }
        boolean watched = false;
        Player closest = null;
        double best = Double.MAX_VALUE;
        for (Player p : world.getPlayers()) {
            if (!vulnerable(p)) {
                continue;
            }
            double dist = p.getLocation().distanceSquared(rift.foot);
            if (dist < 48 * 48) {
                watched = true;
            }
            if (dist < best) {
                best = dist;
                closest = p;
            }
        }
        if (watched) {
            rift.lastWatched = now;
        }
        double engage = dbl("engage-radius", 9.0);
        switch (rift.phase) {
            case WAITING -> {
                if (closest != null && best <= engage * engage) {
                    breach(rift, false);
                } else if (now - rift.openedAt > num("wait-seconds", 240) * 1000L || bossAwake(d)) {
                    close(rift, false);
                }
            }
            case FIRST, CORE -> {
                if (now - rift.lastWatched > num("abandon-seconds", 60) * 1000L || bossAwake(d)) {
                    close(rift, false);
                    return;
                }
                leash(world, rift);
                if (rift.shades.isEmpty()) {
                    if (rift.phase == Phase.FIRST) {
                        breach(rift, true);
                    } else {
                        close(rift, true);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Keeps every shade at its rift: one that strays too far is set back beside it. */
    private void leash(World world, Rift rift) {
        double reach = dbl("leash", 26.0);
        for (UUID id : new ArrayList<>(rift.shades)) {
            Entity e = Bukkit.getEntity(id);
            if (!(e instanceof LivingEntity living) || !living.isValid() || living.isDead()) {
                rift.shades.remove(id);
                continue;
            }
            if (living.getWorld() != world || living.getLocation().distanceSquared(rift.foot) > reach * reach) {
                Location back = rift.foot.clone().add(ThreadLocalRandom.current().nextDouble(-2, 2), 0.2,
                        ThreadLocalRandom.current().nextDouble(-2, 2));
                Vfx.burst(living.getLocation().add(0, 1, 0), rift.district.color(), 0.8, 10);
                living.teleport(back);
                Vfx.burst(back.clone().add(0, 1, 0), rift.district.color(), 0.8, 10);
            }
        }
    }

    /** The rift breaks open: a first wave, or (after it) the core with two more. */
    private void breach(Rift rift, boolean core) {
        World world = rift.foot.getWorld();
        District d = rift.district;
        int near = 0;
        for (Player p : world.getPlayers()) {
            if (vulnerable(p) && p.getLocation().distanceSquared(rift.foot) < 24 * 24) {
                near++;
            }
        }
        int extra = Math.min(3, Math.max(0, near - 1));
        List<Shade> kinds = SHADES.get(d);
        int count = core ? 2 + extra : 3 + extra * 2;
        rift.phase = core ? Phase.CORE : Phase.FIRST;
        world.playSound(rift.foot, Sound.ENTITY_WARDEN_EMERGE, SoundCategory.HOSTILE, 0.9f, core ? 0.7f : 1.2f);
        world.playSound(rift.foot, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, SoundCategory.HOSTILE, 1.0f, core ? 0.5f : 0.8f);
        Vfx.wave(rift.foot.clone().add(0, 0.1, 0), d.color(), core ? 7.0 : 5.0, 16);
        Vfx.pillar(rift.foot, d.color(), 0.7, 5.0, 16);
        for (int i = 0; i < count; i++) {
            double a = (Math.PI * 2 * i) / count + ThreadLocalRandom.current().nextDouble(-0.3, 0.3);
            double r = ThreadLocalRandom.current().nextDouble(2.5, 5.0);
            Location at = standable(rift.foot.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), rift.foot);
            raise(rift, kinds.get(i % kinds.size()), at, false);
        }
        if (core) {
            raise(rift, CORES.get(d), rift.foot.clone(), true);
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(rift.foot) < 32 * 32) {
                    boolean de = AetherServices.german(p);
                    Shade c = CORES.get(d);
                    ActionBarLane.show(p, Component.text((de ? "Der Kern: " : "The core: ") + (de ? c.nameDe() : c.nameEn()),
                            d.text()), 60, 4);
                }
            }
        }
    }

    private static Location standable(Location at, Location fallback) {
        World w = at.getWorld();
        for (int dy = 2; dy >= -3; dy--) {
            Block floor = w.getBlockAt(at.getBlockX(), at.getBlockY() + dy - 1, at.getBlockZ());
            Block one = floor.getRelative(0, 1, 0);
            Block two = floor.getRelative(0, 2, 0);
            if (floor.getType().isSolid() && one.isPassable() && two.isPassable() && !one.isLiquid()) {
                return new Location(w, at.getBlockX() + 0.5, floor.getY() + 1.0, at.getBlockZ() + 0.5);
            }
        }
        return fallback.clone();
    }

    private void raise(Rift rift, Shade kind, Location at, boolean core) {
        World world = at.getWorld();
        District d = rift.district;
        Class<? extends Entity> type = kind.type().getEntityClass();
        if (type == null) {
            return;
        }
        // no random gear, no babies, no jockeys: the shade is exactly what is listed here
        Entity spawned = world.spawn(at, type, false, e -> {
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.getPersistentDataContainer().set(shadeKey, PersistentDataType.STRING, d.name());
            if (core) {
                e.getPersistentDataContainer().set(coreKey, PersistentDataType.BYTE, (byte) 1);
            }
            if (e instanceof LivingEntity living) {
                String title = (core ? "§l" : "") + legacy(d) + kind.nameEn();
                living.getPersistentDataContainer().set(ItemKeys.wildlifeTitle(), PersistentDataType.STRING, title);
                living.setRemoveWhenFarAway(false);
                living.setCanPickupItems(false);
                dress(living, kind);
            }
        });
        if (!(spawned instanceof LivingEntity living)) {
            return;
        }
        double health = core ? dbl("core-health", 2200) : dbl("shade-health", 480);
        double attack = core ? dbl("core-attack", 72) : dbl("shade-attack", 46);
        if (living instanceof Vex) {
            // the flying ones are quick and slight
            health *= 0.55;
            attack *= 0.7;
        }
        health *= 0.9 + ThreadLocalRandom.current().nextDouble(0.2);
        set(living, Attribute.GENERIC_MAX_HEALTH, health);
        living.setHealth(health);
        set(living, Attribute.GENERIC_ATTACK_DAMAGE, attack);
        set(living, Attribute.GENERIC_ARMOR, core ? 10 : 6);
        set(living, Attribute.GENERIC_FOLLOW_RANGE, 32);
        set(living, Attribute.GENERIC_SCALE, kind.scale());
        if (core) {
            set(living, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 0.8);
        }
        WildlifeLooks.disableSunBurn(living);
        if (living instanceof PiglinAbstract piglin) {
            piglin.setImmuneToZombification(true);
        }
        if (living instanceof Zombie zombie) {
            zombie.setShouldBurnInDay(false);
            zombie.setAdult();
            // a shade never calls plain zombies to its side
            set(living, Attribute.ZOMBIE_SPAWN_REINFORCEMENTS, 0);
        }
        if (living instanceof Vex vex) {
            vex.setLimitedLifetime(false);
        }
        rift.shades.add(living.getUniqueId());
        wear(living, kind);
        Vfx.burst(at.clone().add(0, 1, 0), d.color(), core ? 1.6 : 1.0, 14);
        world.playSound(at, core ? Sound.ENTITY_WITHER_SPAWN : Sound.ENTITY_ZOMBIE_VILLAGER_CURE, SoundCategory.HOSTILE,
                core ? 0.35f : 0.25f, core ? 1.2f : 1.6f);
        // they wake facing whoever is closest, and go for them
        if (living instanceof Mob mob) {
            Player target = null;
            double best = 30 * 30;
            for (Player p : world.getPlayers()) {
                double dist = p.getLocation().distanceSquared(at);
                if (vulnerable(p) && dist < best) {
                    best = dist;
                    target = p;
                }
            }
            if (target != null) {
                mob.setTarget(target);
            }
        }
    }

    private static String legacy(District d) {
        return switch (d) {
            case CRATER -> "§6";
            case THEATRE -> "§d";
            case OBSERVATORY -> "§e";
            case GARDEN -> "§2";
        };
    }

    private static void dress(LivingEntity living, Shade kind) {
        EntityEquipment gear = living.getEquipment();
        if (gear == null) {
            return;
        }
        gear.clear();
        if (kind.hand() != null) {
            gear.setItemInMainHand(new ItemStack(kind.hand()));
        }
        if (kind.head() != null) {
            ItemStack head = new ItemStack(kind.head());
            if (kind.leather() >= 0 && head.getItemMeta() instanceof LeatherArmorMeta meta) {
                meta.setColor(Color.fromRGB(kind.leather()));
                head.setItemMeta(meta);
            }
            gear.setHelmet(head);
        }
        gear.setItemInMainHandDropChance(0f);
        gear.setHelmetDropChance(0f);
        gear.setChestplateDropChance(0f);
        gear.setLeggingsDropChance(0f);
        gear.setBootsDropChance(0f);
        gear.setItemInOffHandDropChance(0f);
    }

    /**
     * The shade's own modelled body (BossEngine, through Core): from here on the mob under it is not seen and not
     * heard, carries nothing, and speaks with its district's voice ({@link #voice}). Without BossEngine on this
     * backend, or without that body in its catalog, the shade keeps the look {@link #dress} gave it.
     */
    private static void wear(LivingEntity living, Shade kind) {
        de.aetherion.core.api.BossSpawnAccess bosses = de.aetherion.core.api.AetherServices.bosses();
        if (bosses == null || kind.body() == null) {
            return;
        }
        boolean worn;
        try {
            worn = bosses.dress(living, kind.body());
        } catch (RuntimeException | LinkageError ex) {
            worn = false;
        }
        if (!worn) {
            return;
        }
        EntityEquipment gear = living.getEquipment();
        if (gear != null) {
            gear.clear();
        }
        living.setSilent(true);
    }

    /**
     * What a shade in its own body sounds like when it is hit or falls: recorded sounds of the game, chosen for
     * what the district's shades are made of (ash and iron, cloth and thread, glass, root).
     */
    private static void voice(LivingEntity shade, String district, boolean death) {
        if (!shade.isSilent()) {
            return;     // no body of its own: the mob still has its own voice
        }
        Location at = shade.getLocation().add(0, 1, 0);
        World world = at.getWorld();
        District d;
        try {
            d = District.valueOf(district);
        } catch (RuntimeException ex) {
            return;
        }
        switch (d) {
            case CRATER -> {
                world.playSound(at, death ? Sound.ENTITY_BLAZE_DEATH : Sound.ENTITY_BLAZE_HURT, SoundCategory.HOSTILE, death ? 0.7f : 0.5f, 0.7f);
                if (death) {
                    world.playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, SoundCategory.HOSTILE, 0.5f, 0.8f);
                }
            }
            case THEATRE -> {
                world.playSound(at, death ? Sound.ENTITY_ALLAY_DEATH : Sound.ENTITY_VEX_HURT, SoundCategory.HOSTILE, death ? 0.8f : 0.5f, 0.7f);
                if (death) {
                    world.playSound(at, Sound.BLOCK_WOOL_BREAK, SoundCategory.HOSTILE, 0.8f, 0.7f);
                }
            }
            case OBSERVATORY -> {
                world.playSound(at, death ? Sound.BLOCK_GLASS_BREAK : Sound.BLOCK_AMETHYST_BLOCK_HIT, SoundCategory.HOSTILE, death ? 0.8f : 0.9f, death ? 0.7f : 0.8f);
                if (death) {
                    world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.HOSTILE, 0.8f, 0.6f);
                }
            }
            case GARDEN -> {
                world.playSound(at, death ? Sound.BLOCK_WOOD_BREAK : Sound.BLOCK_ROOTS_HIT, SoundCategory.HOSTILE, death ? 0.9f : 0.9f, death ? 0.6f : 0.7f);
                if (death) {
                    world.playSound(at, Sound.BLOCK_AZALEA_LEAVES_BREAK, SoundCategory.HOSTILE, 0.8f, 0.7f);
                }
            }
        }
    }

    private static void set(LivingEntity living, Attribute attribute, double value) {
        AttributeInstance a = living.getAttribute(attribute);
        if (a != null) {
            a.setBaseValue(value);
        }
    }

    // ------------------------------------------------------------------ closing

    private void close(Rift rift, boolean won) {
        open.remove(rift.district);
        long cool = (num("cooldown-min-seconds", 40)
                + ThreadLocalRandom.current().nextInt(Math.max(1, num("cooldown-spread-seconds", 50)))) * 1000L;
        nextAt.put(rift.district, System.currentTimeMillis() + (won ? cool : cool / 2));
        for (UUID id : rift.shades) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) {
                Vfx.burst(e.getLocation().add(0, 1, 0), rift.district.color(), 0.8, 10);
                if (e instanceof LivingEntity l) {
                    WildlifeLooks.discard(l);
                }
                e.remove();
            }
        }
        rift.shades.clear();
        if (rift.pillar != null) {
            rift.pillar.remove();
        }
        World world = rift.foot.getWorld();
        if (world == null) {
            return;
        }
        if (!won) {
            world.playSound(rift.foot, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, SoundCategory.AMBIENT, 0.7f, 1.4f);
            return;
        }
        world.playSound(rift.foot, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.AMBIENT, 1.0f, 0.7f);
        world.playSound(rift.foot, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 1.0f, 0.6f);
        Vfx.wave(rift.foot.clone().add(0, 0.1, 0), rift.district.color(), 6.0, 20);
        String[][] lines = LINES.get(rift.district);
        int turn = lineTurn.merge(rift.district, 1, Integer::sum) - 1;
        String[] line = lines[Math.floorMod(turn, lines.length)];
        int gain = num("close-gain", 6);
        for (UUID id : rift.fought) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.getWorld() != world) {
                continue;
            }
            boolean de = AetherServices.german(p);
            HudStage.caption(p, de ? line[1] : line[0], 110);
            add(p, rift.district, gain);
        }
    }

    // ------------------------------------------------------------------ resonance

    private void add(Player p, District d, int gain) {
        ExileVials.Vial vial = ExileVials.byBoss(d.boss);
        if (vial == null || gain <= 0) {
            return;
        }
        int of = vialAt();
        int now = read(p, d.boss) + gain;
        boolean de = AetherServices.german(p);
        String name = de ? vial.nameDe() : vial.nameEn();
        if (now >= of) {
            p.getPersistentDataContainer().set(resonanceKey(d.boss), PersistentDataType.INTEGER, Math.min(of - 1, now - of));
            ItemStack item = ExileVials.create(vial, 1, de);
            Stash.overflow(p, p.getInventory().addItem(item).values());
            Component title = Component.text((de ? "Phiole · " : "Vial · ") + name, d.text());
            Component row = Component.text((de ? "Abgeben: " : "Hand in at ") + (de ? vial.placeDe() : vial.placeEn()),
                    NamedTextColor.GRAY);
            if (!HudNotes.show(p, BarChrome.Icon.SIGIL, title, d.text(), List.of(row), 160)) {
                ActionBarLane.show(p, title, 80, 5);
            }
            p.playSound(p.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, SoundCategory.PLAYERS, 0.8f, 0.9f);
            p.playSound(p.getLocation(), Sound.ITEM_BOTTLE_FILL_DRAGONBREATH, SoundCategory.PLAYERS, 0.8f, 0.8f);
            return;
        }
        p.getPersistentDataContainer().set(resonanceKey(d.boss), PersistentDataType.INTEGER, now);
        Component title = Component.text((de ? "Nachhall · " : "Resonance · ") + name + " " + now + "/" + of, d.text());
        List<Component> rows = gain > 1 ? List.of(Component.text("+" + gain, NamedTextColor.GRAY)) : List.of();
        if (!HudNotes.tally(p, "exile_resonance_" + d.boss, BarChrome.Icon.SIGIL, title, d.text(), rows, 70)) {
            ActionBarLane.show(p, title, 40);
        }
    }

    // ------------------------------------------------------------------ the shades' rules

    private Rift riftOf(Entity entity) {
        String district = entity == null ? null
                : entity.getPersistentDataContainer().get(shadeKey, PersistentDataType.STRING);
        if (district == null) {
            return null;
        }
        try {
            Rift rift = open.get(District.valueOf(district));
            return rift != null && rift.shades.contains(entity.getUniqueId()) ? rift : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Player playerBehind(Entity damager) {
        if (damager instanceof Player p) {
            return p;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            return source instanceof Player p ? p : null;
        }
        if (damager instanceof Tameable tame && tame.getOwner() instanceof Player p) {
            return p;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!isShade(event.getEntity())) {
            return;
        }
        Rift rift = riftOf(event.getEntity());
        Player p = playerBehind(event.getDamager());
        if (rift != null && p != null) {
            rift.fought.add(p.getUniqueId());
        }
        if (event.getEntity() instanceof LivingEntity hurt && event.getFinalDamage() < hurt.getHealth()) {
            voice(hurt, hurt.getPersistentDataContainer().get(shadeKey, PersistentDataType.STRING), false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!isShade(dead)) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        Rift rift = riftOf(dead);
        String district = dead.getPersistentDataContainer().get(shadeKey, PersistentDataType.STRING);
        Color colour;
        try {
            colour = District.valueOf(district).color();
        } catch (RuntimeException ex) {
            colour = Vfx.PALE;
        }
        Location at = dead.getLocation().add(0, 1, 0);
        voice(dead, district, true);
        Vfx.burst(at, colour, 1.0, 12);
        Vfx.motes(at, colour, 6, 0.6, new Vector(0, 0.08, 0), 26);
        if (rift != null) {
            rift.shades.remove(dead.getUniqueId());
            Player killer = dead.getKiller();
            if (killer != null) {
                rift.fought.add(killer.getUniqueId());
                boolean core = dead.getPersistentDataContainer().has(coreKey, PersistentDataType.BYTE);
                add(killer, rift.district, core ? num("core-gain", 3) : num("kill-gain", 1));
            }
        }
        // gone before the vanilla death puff (the same trick as the ore troll's body)
        Bukkit.getScheduler().runTask(plugin, () -> {
            WildlifeLooks.discard(dead);
            dead.remove();
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (isShade(event.getEntity()) && event.getTarget() != null && !(event.getTarget() instanceof Player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(EntityCombustEvent event) {
        if (isShade(event.getEntity())) {
            event.setCancelled(true);
            event.getEntity().setFireTicks(0);
        }
    }

    /** Plugin disable: every shade and column goes. */
    public void shutdown() {
        for (Rift rift : new ArrayList<>(open.values())) {
            close(rift, false);
        }
        open.clear();
    }

    /** A staff look at the four districts: what is open, and where. */
    public List<String> status() {
        List<String> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (District d : District.values()) {
            Rift rift = open.get(d);
            if (rift == null) {
                long wait = Math.max(0, nextAt.get(d) - now) / 1000L;
                out.add(d.name() + ": closed, next in " + wait + " s" + (bossAwake(d) ? " (boss awake)" : ""));
            } else {
                out.add(d.name() + ": " + rift.phase + " at " + rift.foot.getBlockX() + " " + rift.foot.getBlockY() + " "
                        + rift.foot.getBlockZ() + ", " + rift.shades.size() + " shades, " + rift.fought.size() + " fighting");
            }
        }
        return out;
    }

    public static ExileRifts get() {
        return instance;
    }
}
