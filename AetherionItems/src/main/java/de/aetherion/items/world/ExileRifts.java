package de.aetherion.items.world;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.HudStage;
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
 * How the Exile's vials are earned. Each of the four bosses has its <b>circle</b> before its door: the Hollow Sun's
 * on the crater's floor round Caedmon's sword, Seraphine's in the Little Theatre's hall, Helios' in the observatory,
 * Nihil's and the Unbroken's in the round garden of the Root-Ground (Robb 2026-12-10: "mach mal schon so, das die da
 * in diesem kreis die ganze zeit spawnen können. ähnlich wie in den borderlands, haben die dort ne chance, phiolen zu
 * droppen. aber auch nich übertreiben. und nur, in diesem kleinen garten kreis").
 *
 * <p>While somebody stands in or near a circle, <b>shades</b> of that evening keep rising in it, a few at a time
 * (the Sun Guard's ash, the theatre's extras, the star-glass, the root brood); now and then one of their cores. Every
 * shade has a small chance to leave the boss's vial, a core a good one, and nobody fights forever: after enough
 * kills without luck the next one leaves it for sure. The vial goes straight into the bag, with a note under the
 * compass. A core that falls tells one line of what happened there (the caption plate).
 *
 * <p>Rules: no shade rises while the circle's boss is awake, none within a few blocks of a player, none for nobody
 * near. They never leave their circle, never take aim at anything but players, never burn, and leave no vanilla
 * drop, puff or particle. They appear in their own modelled body from the first tick (the mob under it is hidden
 * before it is ever sent to a client) and move at a walking pace: heavy, not hectic.
 *
 * <p>Numbers live under {@code exile-rifts.*} in the Items config (code defaults when the live file has none). The
 * class keeps its old name: the spawn guards, the story sites and the tests know it by it.
 */
public final class ExileRifts implements Listener, Runnable {

    public static final String WORLD = "aetherion_exile";
    public static final String TAG = "aetherion_exile_shade";

    /** One of the four boss circles: where it lies and what rises in it. */
    public enum District {
        CRATER("hollow_sun", "The Knight's Fall", "Der Sturz des Ritters", "the crater round Caedmon's sword",
                "den Krater um Caedmons Schwert", 0xFFAA28, 96.5, -111.5, 30, 14, 99),
        THEATRE("hanging_saint", "The Little Theatre", "Das Kleine Theater", "the Little Theatre's hall",
                "den Saal des Kleinen Theaters", 0xE678DC, -23.0, 69.0, 18, 0, 143),
        OBSERVATORY("helios", "The Observatory", "Das Observatorium", "the observatory round the star ring",
                "das Observatorium um den Sternenring", 0xFFF078, -114.0, -166.0, 18, 7, 157),
        GARDEN("world_eater", "The Root-Ground", "Der Wurzelgrund", "the round garden of the Root-Ground",
                "den runden Garten im Wurzelgrund", 0x46A046, -124.0, 44.0, 20, 0, 135);

        final String boss;
        final String nameEn;
        final String nameDe;
        final String whereEn;
        final String whereDe;
        final int rgb;
        /** The circle's middle (the ground's height there is {@link #floor}). */
        final double cx;
        final double cz;
        final double radius;
        /** Keep-out round the boss site in the middle (0: none). */
        final double hole;
        final int floor;

        District(String boss, String nameEn, String nameDe, String whereEn, String whereDe, int rgb, double cx,
                 double cz, double radius, double hole, int floor) {
            this.boss = boss;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
            this.whereEn = whereEn;
            this.whereDe = whereDe;
            this.rgb = rgb;
            this.cx = cx;
            this.cz = cz;
            this.radius = radius;
            this.hole = hole;
            this.floor = floor;
        }

        boolean inCircle(double x, double z) {
            double dx = x - cx;
            double dz = z - cz;
            double d2 = dx * dx + dz * dz;
            return d2 <= radius * radius && d2 > hole * hole;
        }

        /** Somebody is close enough for the circle to wake (its own radius and a margin, the height band). */
        boolean near(Location at, double margin) {
            if (at == null || Math.abs(at.getY() - floor) > 14) {
                return false;
            }
            double dx = at.getX() - cx;
            double dz = at.getZ() - cz;
            double r = radius + margin;
            return dx * dx + dz * dz <= r * r;
        }

        Location middle(World world) {
            return new Location(world, cx, floor, cz);
        }

        Color color() {
            return Color.fromRGB(rgb);
        }

        TextColor text() {
            return TextColor.color(rgb);
        }

        public String boss() {
            return boss;
        }

        public String where(boolean german) {
            return german ? whereDe : whereEn;
        }

        public String name(boolean german) {
            return german ? nameDe : nameEn;
        }

        /** The circle of an Exile boss (its vial id or one of its names), or null. */
        public static District of(String boss) {
            ExileVials.Vial vial = ExileVials.byBoss(boss);
            if (vial == null) {
                return null;
            }
            for (District d : values()) {
                if (d.boss.equals(vial.boss())) {
                    return d;
                }
            }
            return null;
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
                new Shade(EntityType.ZOMBIE, "shade_prompter", "Prompter", "Souffleur", 0.95, null, null, -1)));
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


    /** What runs in one circle: its shades, who fought there, when the next one rises. */
    private static final class Circle {
        final Set<UUID> shades = new HashSet<>();
        long nextRise;
        long lastWatched;
        int killsSinceCore;
        int lineTurn;
    }

    private static volatile ExileRifts instance;

    private final JavaPlugin plugin;
    private final NamespacedKey shadeKey;
    private final NamespacedKey coreKey;
    private final Map<District, Circle> circles = new EnumMap<>(District.class);
    private final Map<UUID, Long> firstNoteAt = new HashMap<>();
    private boolean announced;

    public ExileRifts(JavaPlugin plugin) {
        this.plugin = plugin;
        this.shadeKey = new NamespacedKey(plugin, "exile_shade");
        this.coreKey = new NamespacedKey(plugin, "exile_shade_core");
        instance = this;
        readSurvey(plugin);
        for (District d : District.values()) {
            circles.put(d, new Circle());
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

    /** Kills without luck after which the next one leaves the vial for sure (memories count toward it too). */
    int vialAt() {
        return Math.max(4, num("pity", 30));
    }

    // ------------------------------------------------------------------ what others ask

    /** A shade of a circle (kept by the spawn guards, never culled as a stray hostile). */
    public static boolean isShade(Entity entity) {
        ExileRifts rifts = instance;
        return entity != null && rifts != null
                && entity.getPersistentDataContainer().has(rifts.shadeKey, PersistentDataType.STRING);
    }

    /** Kills without luck after which the next one leaves the vial for sure (the quest bar shows the tally). */
    public static int pity() {
        ExileRifts rifts = instance;
        return rifts == null ? 30 : rifts.vialAt();
    }

    /** A player's tally toward one Exile boss's sure vial (its vial id), 0 to pity - 1. */
    public static int resonance(Player player, String boss) {
        ExileRifts rifts = instance;
        return rifts == null || player == null ? 0 : rifts.read(player, boss);
    }

    /**
     * Resonance that does not come from a circle: a memory of the Faded read on the island ({@link StorySites}). The
     * {@code slot} picks the boss (0..3, wrapped), so the memories pay all four in turn. False when the circles do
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

    /** The middle of a boss's vial circle on the Exile (its vial id or a name), for hints and the compass; or null. */
    public static Location circleOf(String boss) {
        District d = District.of(boss);
        World world = Bukkit.getWorld(WORLD);
        return d == null || world == null ? null : d.middle(world);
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
            plugin.getLogger().info("[Proof] Exile vial circles: " + District.values().length + " on " + WORLD
                    + (enabled() ? "" : " (switched off in exile-rifts.enabled)") + ", shade chance "
                    + dbl("shade-chance", 0.04) + ", core chance " + dbl("core-chance", 0.25) + ", sure after "
                    + vialAt() + "; surveyed floors: " + surveyed());
        }
        long now = System.currentTimeMillis();
        for (District d : District.values()) {
            Circle circle = circles.get(d);
            prune(circle);
            if (!enabled() || bossAwake(d)) {
                clear(d, circle);
                continue;
            }
            List<Player> near = playersNear(world, d);
            if (!near.isEmpty()) {
                circle.lastWatched = now;
                for (Player p : near) {
                    if (d.near(p.getLocation(), 0)) {
                        noteFirst(p, d);
                    }
                }
            } else if (!circle.shades.isEmpty() && now - circle.lastWatched > num("abandon-seconds", 30) * 1000L) {
                clear(d, circle);
                continue;
            }
            leash(world, d, circle);
            if (near.isEmpty()) {
                continue;
            }
            int cap = Math.min(num("max-shades", 6), num("shades", 3) + (near.size() - 1));
            if (circle.shades.size() >= cap) {
                // full: the next one rises a moment after one falls, not on the same beat
                circle.nextRise = Math.max(circle.nextRise, now + 2_500L);
                continue;
            }
            if (now < circle.nextRise) {
                continue;
            }
            boolean core = circle.killsSinceCore >= num("core-every", 12) && !hasCore(circle);
            Location at = ground(world, d, near);
            if (at == null) {
                circle.nextRise = now + 2_000L;
                continue;
            }
            List<Shade> kinds = SHADES.get(d);
            raise(d, circle, core ? CORES.get(d) : kinds.get(ThreadLocalRandom.current().nextInt(kinds.size())), at, core);
            if (core) {
                circle.killsSinceCore = 0;
            }
            int min = num("rise-min-ms", 3500);
            circle.nextRise = now + min + ThreadLocalRandom.current().nextInt(Math.max(1, num("rise-spread-ms", 2500)));
        }
    }

    private static boolean vulnerable(Player p) {
        return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE;
    }

    private List<Player> playersNear(World world, District d) {
        List<Player> in = new ArrayList<>();
        double margin = dbl("wake-margin", 10.0);
        for (Player p : world.getPlayers()) {
            if (vulnerable(p) && !p.isDead() && d.near(p.getLocation(), margin)) {
                in.add(p);
            }
        }
        return in;
    }

    private void prune(Circle circle) {
        circle.shades.removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return !(e instanceof LivingEntity l) || !l.isValid() || l.isDead();
        });
    }

    private boolean hasCore(Circle circle) {
        for (UUID id : circle.shades) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.getPersistentDataContainer().has(coreKey, PersistentDataType.BYTE)) {
                return true;
            }
        }
        return false;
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
                // Helios and the Last Seed fight in worlds of their own: their circles stay awake
                default -> false;
            };
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** The first time a player steps into a circle (once a while): what it is, under the compass. */
    private void noteFirst(Player p, District d) {
        long now = System.currentTimeMillis();
        Long last = firstNoteAt.get(p.getUniqueId());
        if (last != null && now - last < 5 * 60_000L) {
            return;
        }
        firstNoteAt.put(p.getUniqueId(), now);
        ExileVials.Vial vial = ExileVials.byBoss(d.boss);
        boolean de = AetherServices.german(p);
        Component title = Component.text(d.name(de), d.text());
        String vialName = vial == null ? "" : (de ? vial.nameDe() : vial.nameEn());
        Component row = Component.text(de ? "Besiege die Schatten. Einer lässt die " + vialName + " fallen."
                : "Fell the shades. One of them leaves the " + vialName + ".", NamedTextColor.GRAY);
        if (!HudNotes.show(p, BarChrome.Icon.SIGIL, title, d.text(), List.of(row), 120)) {
            ActionBarLane.show(p, title, 60);
        }
    }

    // ------------------------------------------------------------------ where they rise

    /**
     * A floor in the circle, from the surveyed cells (2026-12-10, {@code exile-rift-ground.json}: every floor cell a
     * walker reaches, with free floor round it), checked against the world as it is now, a few blocks from every
     * player and not in the boss site's keep-out.
     */
    private Location ground(World world, District d, List<Player> near) {
        int[][] cells = SURVEYED.get(d);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double keep = dbl("keep-away", 6.0);
        for (int attempt = 0; attempt < 16; attempt++) {
            int[] c;
            if (cells != null && cells.length > 0) {
                c = cells[random.nextInt(cells.length)];
            } else {
                double a = random.nextDouble(Math.PI * 2);
                double r = d.hole + Math.sqrt(random.nextDouble()) * (d.radius - d.hole);
                c = new int[] {(int) Math.floor(d.cx + Math.cos(a) * r), d.floor, (int) Math.floor(d.cz + Math.sin(a) * r)};
            }
            if (!d.inCircle(c[0] + 0.5, c[2] + 0.5) || !world.isChunkLoaded(c[0] >> 4, c[2] >> 4)) {
                continue;
            }
            boolean crowded = false;
            for (Player p : near) {
                Location l = p.getLocation();
                double dx = c[0] + 0.5 - l.getX();
                double dz = c[2] + 0.5 - l.getZ();
                if (dx * dx + dz * dz < keep * keep) {
                    crowded = true;
                    break;
                }
            }
            if (crowded) {
                continue;
            }
            Location at = standable(new Location(world, c[0] + 0.5, c[1], c[2] + 0.5), null);
            if (at != null) {
                return at;
            }
        }
        return null;
    }

    /** The surveyed floors by circle (the old district lists, cut to each circle), read once from the jar. */
    private static final Map<District, int[][]> SURVEYED = new EnumMap<>(District.class);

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
                List<int[]> cells = new ArrayList<>();
                for (int i = 0; i < list.size(); i++) {
                    com.google.gson.JsonArray c = list.get(i).getAsJsonArray();
                    int[] cell = {c.get(0).getAsInt(), c.get(1).getAsInt(), c.get(2).getAsInt()};
                    if (d.inCircle(cell[0] + 0.5, cell[2] + 0.5) && Math.abs(cell[1] - d.floor) <= 8) {
                        cells.add(cell);
                    }
                }
                SURVEYED.put(d, cells.toArray(new int[0][]));
            }
        } catch (java.io.IOException | RuntimeException ex) {
            SURVEYED.clear();
            plugin.getLogger().warning("Exile circles: the surveyed floors could not be read (" + ex.getMessage()
                    + "), the circles search their ground themselves.");
        }
    }

    /** How many surveyed floor cells each circle has (0 = it searches itself), for the start-up line. */
    static String surveyed() {
        StringBuilder out = new StringBuilder();
        for (District d : District.values()) {
            int[][] cells = SURVEYED.get(d);
            out.append(out.length() == 0 ? "" : ", ").append(d.name().toLowerCase(java.util.Locale.ROOT)).append(' ')
                    .append(cells == null ? 0 : cells.length);
        }
        return out.toString();
    }

    private static Location standable(Location at, Location fallback) {
        World w = at.getWorld();
        for (int dy = 2; dy >= -3; dy--) {
            Block floor = w.getBlockAt(at.getBlockX(), at.getBlockY() + dy - 1, at.getBlockZ());
            Block one = floor.getRelative(0, 1, 0);
            Block two = floor.getRelative(0, 2, 0);
            Block three = floor.getRelative(0, 3, 0);
            if (floor.getType().isSolid() && one.isPassable() && !one.isLiquid() && two.isPassable() && !two.isLiquid()
                    && three.isPassable()) {
                return new Location(w, at.getBlockX() + 0.5, floor.getY() + 1.0, at.getBlockZ() + 0.5);
            }
        }
        return fallback == null ? null : fallback.clone();
    }

    /** Keeps every shade in its circle: one that strays out is set back on a floor inside it. */
    private void leash(World world, District d, Circle circle) {
        double slack = dbl("leash-slack", 6.0);
        for (UUID id : new ArrayList<>(circle.shades)) {
            Entity e = Bukkit.getEntity(id);
            if (!(e instanceof LivingEntity living)) {
                continue;
            }
            Location l = living.getLocation();
            if (living.getWorld() == world && d.near(l, slack)) {
                continue;
            }
            Location back = ground(world, d, List.of());
            if (back == null) {
                continue;
            }
            Vfx.burst(l.clone().add(0, 1, 0), d.color(), 0.8, 10);
            living.teleport(back);
            Vfx.burst(back.clone().add(0, 1, 0), d.color(), 0.8, 10);
        }
    }

    /** Takes every shade of a circle away (nobody near any more, the boss woke, the circles were switched off). */
    private void clear(District d, Circle circle) {
        for (UUID id : circle.shades) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) {
                Vfx.burst(e.getLocation().add(0, 1, 0), d.color(), 0.8, 10);
                if (e instanceof LivingEntity l) {
                    WildlifeLooks.discard(l);
                }
                e.remove();
            }
        }
        circle.shades.clear();
    }

    // ------------------------------------------------------------------ a shade rises

    private void raise(District d, Circle circle, Shade kind, Location at, boolean core) {
        World world = at.getWorld();
        Class<? extends Entity> type = kind.type().getEntityClass();
        if (type == null) {
            return;
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        boolean bodied = bosses != null && kind.body() != null;
        // no random gear, no babies, no jockeys: the shade is exactly what is listed here. A shade with a body of its
        // own is hidden before it is ever sent to a client, so nobody sees the plain mob for a tick.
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
                if (bodied) {
                    living.setInvisible(true);
                    living.setSilent(true);
                    EntityEquipment gear = living.getEquipment();
                    if (gear != null) {
                        gear.clear();
                    }
                } else {
                    dress(living, kind);
                }
            }
        });
        if (!(spawned instanceof LivingEntity living)) {
            return;
        }
        double health = core ? dbl("core-health", 2200) : dbl("shade-health", 480);
        double attack = core ? dbl("core-attack", 72) : dbl("shade-attack", 46);
        health = capHealth(health * (0.9 + ThreadLocalRandom.current().nextDouble(0.2)));
        set(living, Attribute.GENERIC_MAX_HEALTH, health);
        living.setHealth(health);
        set(living, Attribute.GENERIC_ATTACK_DAMAGE, attack);
        set(living, Attribute.GENERIC_ARMOR, core ? 10 : 6);
        set(living, Attribute.GENERIC_FOLLOW_RANGE, 28);
        set(living, Attribute.GENERIC_SCALE, kind.scale());
        // heavy, not hectic: a walking pace for all of them (Robb 2026-12-10)
        set(living, Attribute.GENERIC_MOVEMENT_SPEED, pace(kind.type(), core));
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
        circle.shades.add(living.getUniqueId());
        if (bodied && !wear(living, kind)) {
            // the body is not in this backend's catalog: the shade shows its listed look after all
            living.setInvisible(false);
            living.setSilent(false);
            dress(living, kind);
        }
        Vfx.burst(at.clone().add(0, 1, 0), d.color(), core ? 1.6 : 1.0, 14);
        Vfx.wave(at.clone().add(0, 0.1, 0), d.color(), core ? 3.0 : 1.6, 12);
        world.playSound(at, core ? Sound.ENTITY_WARDEN_EMERGE : Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, SoundCategory.HOSTILE,
                core ? 0.6f : 0.35f, core ? 0.8f : 1.3f);
        if (core) {
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(at) < 32 * 32) {
                    boolean de = AetherServices.german(p);
                    ActionBarLane.show(p, Component.text((de ? "Der Kern: " : "The core: ") + (de ? kind.nameDe() : kind.nameEn()),
                            d.text()), 60, 4);
                }
            }
        }
        // they wake facing whoever is closest, and go for them
        if (living instanceof Mob mob) {
            Player target = null;
            double best = 24 * 24;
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

    /** Movement speed by kind (vanilla: zombie 0.23, spider 0.3, ravager 0.3, brute 0.35). */
    private double pace(EntityType type, boolean core) {
        double walk = dbl("pace", 0.17);
        double factor = switch (type) {
            case SPIDER -> 1.05;
            case RAVAGER -> 0.95;
            case PIGLIN_BRUTE -> 1.0;
            default -> 1.0;
        };
        return walk * factor * (core ? 0.9 : 1.0);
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
    private static boolean wear(LivingEntity living, Shade kind) {
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses == null || kind.body() == null) {
            return false;
        }
        boolean worn;
        try {
            worn = bosses.dress(living, kind.body());
        } catch (RuntimeException | LinkageError ex) {
            worn = false;
        }
        if (!worn) {
            return false;
        }
        EntityEquipment gear = living.getEquipment();
        if (gear != null) {
            gear.clear();
        }
        living.setSilent(true);
        return true;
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

    /** The game takes no health above 2048: a core (2200 and a roll up to +10%) went over it and never formed. */
    static double capHealth(double health) {
        return Math.min(health, 2040.0);
    }

    private static void set(LivingEntity living, Attribute attribute, double value) {
        AttributeInstance a = living.getAttribute(attribute);
        if (a != null) {
            a.setBaseValue(value);
        }
    }

    // ------------------------------------------------------------------ the vial

    /**
     * A shade fell to {@code p}: its chance at the vial (a core a good one); without luck the tally toward the sure
     * vial grows by {@code gain}.
     */
    private void killed(Player p, District d, boolean core) {
        double chance = core ? dbl("core-chance", 0.25) : dbl("shade-chance", 0.04);
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            give(p, d);
            return;
        }
        add(p, d, core ? num("core-gain", 3) : num("kill-gain", 1));
    }

    private void add(Player p, District d, int gain) {
        ExileVials.Vial vial = ExileVials.byBoss(d.boss);
        if (vial == null || gain <= 0) {
            return;
        }
        int of = vialAt();
        int now = read(p, d.boss) + gain;
        if (now >= of) {
            give(p, d);
            return;
        }
        p.getPersistentDataContainer().set(resonanceKey(d.boss), PersistentDataType.INTEGER, now);
        boolean de = AetherServices.german(p);
        String name = de ? vial.nameDe() : vial.nameEn();
        Component title = Component.text((de ? "Nachhall · " : "Resonance · ") + name + " " + now + "/" + of, d.text());
        if (!HudNotes.tally(p, "exile_resonance_" + d.boss, BarChrome.Icon.SIGIL, title, d.text(), List.of(), 50)) {
            ActionBarLane.show(p, title, 30);
        }
    }

    /** The vial into the bag (the tally starts again), with a note under the compass. */
    private void give(Player p, District d) {
        ExileVials.Vial vial = ExileVials.byBoss(d.boss);
        if (vial == null) {
            return;
        }
        p.getPersistentDataContainer().set(resonanceKey(d.boss), PersistentDataType.INTEGER, 0);
        boolean de = AetherServices.german(p);
        String name = de ? vial.nameDe() : vial.nameEn();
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
    }

    // ------------------------------------------------------------------ the shades' rules

    private District districtOf(Entity entity) {
        String district = entity == null ? null
                : entity.getPersistentDataContainer().get(shadeKey, PersistentDataType.STRING);
        if (district == null) {
            return null;
        }
        try {
            return District.valueOf(district);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!isShade(event.getEntity())) {
            return;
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
        District d = districtOf(dead);
        String district = dead.getPersistentDataContainer().get(shadeKey, PersistentDataType.STRING);
        Color colour = d == null ? Vfx.PALE : d.color();
        Location at = dead.getLocation().add(0, 1, 0);
        voice(dead, district, true);
        Vfx.burst(at, colour, 1.0, 12);
        Vfx.motes(at, colour, 6, 0.6, new Vector(0, 0.08, 0), 26);
        if (d != null) {
            Circle circle = circles.get(d);
            boolean ours = circle.shades.remove(dead.getUniqueId());
            boolean core = dead.getPersistentDataContainer().has(coreKey, PersistentDataType.BYTE);
            if (ours && !core) {
                circle.killsSinceCore++;
            }
            Player killer = dead.getKiller();
            if (killer != null && ours) {
                killed(killer, d, core);
                if (core) {
                    String[][] lines = LINES.get(d);
                    String[] line = lines[Math.floorMod(circle.lineTurn++, lines.length)];
                    for (Player p : dead.getWorld().getPlayers()) {
                        if (p.getLocation().distanceSquared(at) < 40 * 40) {
                            HudStage.caption(p, AetherServices.german(p) ? line[1] : line[0], 110);
                        }
                    }
                    dead.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 1.0f, 0.6f);
                }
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

    /** Plugin disable: every shade goes. */
    public void shutdown() {
        for (District d : District.values()) {
            clear(d, circles.get(d));
        }
    }

    /** A staff look at the four circles. */
    public List<String> status() {
        List<String> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (District d : District.values()) {
            Circle c = circles.get(d);
            out.add(d.name() + ": " + c.shades.size() + " shades, core in " + Math.max(0, num("core-every", 12) - c.killsSinceCore)
                    + " kills, next rise " + Math.max(0, c.nextRise - now) / 1000L + " s" + (bossAwake(d) ? " (boss awake)" : ""));
        }
        return out;
    }

    public static ExileRifts get() {
        return instance;
    }
}
