package de.aetherion.mining.lullveins;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.HudTop;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Resonance Run (Resonanzlauf), Lullveins' one repeatable loop. Start it with Ysolde at the Heart's console.
 * While it runs, ore in Heaven drops Sky Voices and ore in Hell drops Ember Voices (tuning crystals, counted, not
 * items). Each of the six pillars takes a handful of its district's voices and sends a beam into the Heart (only the
 * runner sees their beams). With all six singing, Ysolde lets the Heart ring: it races, cracks, and its shards fly to
 * the player as Lull Splinters, sometimes with a drill module. Progress lives on the player (PDC), so a run survives
 * a logout.
 */
final class LullRun implements Listener {

    static final int PILLARS = 6;
    private static final int ALL = (1 << PILLARS) - 1;

    private final Lullveins lv;
    private final NamespacedKey active;
    private final NamespacedKey sky;
    private final NamespacedKey ember;
    private final NamespacedKey tuned;
    private final NamespacedKey runs;
    private final Map<UUID, BossBar> bars = new ConcurrentHashMap<>();
    private final Map<UUID, Beam[]> beams = new ConcurrentHashMap<>();
    private final Set<UUID> ringing = ConcurrentHashMap.newKeySet();
    private long ticks;

    LullRun(Lullveins lv) {
        this.lv = lv;
        this.active = new NamespacedKey(lv.plugin(), "lull_run_active");
        this.sky = new NamespacedKey(lv.plugin(), "lull_run_sky");
        this.ember = new NamespacedKey(lv.plugin(), "lull_run_ember");
        this.tuned = new NamespacedKey(lv.plugin(), "lull_run_pillars");
        this.runs = new NamespacedKey(lv.plugin(), "lull_runs_done");
    }

    // ── State ────────────────────────────────────────────────────────────────────────────────────────────────

    int perPillar() {
        return Math.max(1, lv.cfg().getInt("run.voices-per-pillar", 4));
    }

    boolean active(Player player) {
        return player.getPersistentDataContainer().getOrDefault(active, PersistentDataType.BYTE, (byte) 0) == 1;
    }

    int voices(Player player, boolean heaven) {
        return player.getPersistentDataContainer().getOrDefault(heaven ? sky : ember, PersistentDataType.INTEGER, 0);
    }

    int pillars(Player player) {
        return player.getPersistentDataContainer().getOrDefault(tuned, PersistentDataType.INTEGER, 0);
    }

    int done(Player player) {
        return player.getPersistentDataContainer().getOrDefault(runs, PersistentDataType.INTEGER, 0);
    }

    boolean complete(Player player) {
        return active(player) && (pillars(player) & ALL) == ALL;
    }

    boolean ringing(Player player) {
        return ringing.contains(player.getUniqueId());
    }

    void start(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        pdc.set(active, PersistentDataType.BYTE, (byte) 1);
        pdc.set(sky, PersistentDataType.INTEGER, 0);
        pdc.set(ember, PersistentDataType.INTEGER, 0);
        pdc.set(tuned, PersistentDataType.INTEGER, 0);
        clearBeams(player);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.8f, 1.3f);
        hud(player);
    }

    void reset(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        pdc.remove(active);
        pdc.remove(sky);
        pdc.remove(ember);
        pdc.remove(tuned);
        clearBeams(player);
        hideBar(player);
    }

    /** Admin test: every pillar sings at once. */
    void fill(Player player) {
        if (!active(player)) {
            start(player);
        }
        player.getPersistentDataContainer().set(tuned, PersistentDataType.INTEGER, ALL);
        clearBeams(player);
        showBeams(player, -1);
        hud(player);
    }

    private void addVoice(Player player, boolean heaven) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        NamespacedKey k = heaven ? sky : ember;
        pdc.set(k, PersistentDataType.INTEGER, pdc.getOrDefault(k, PersistentDataType.INTEGER, 0) + 1);
    }

    // ── Voices from ore ──────────────────────────────────────────────────────────────────────────────────────

    /**
     * After the Mining Power check (Items' harvest handler is HIGHEST too and registered first, so a refused break is
     * already cancelled here) and before the regen seal (MONITOR).
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        if (!lv.isLull(block.getWorld()) || !active(player) || ringing(player)) {
            return;
        }
        sing(player, block, block.getType());
    }

    /**
     * Ore taken without a break event (the Vein Siphon's vacuum): it sings like ore mined by hand (Robb
     * 2026-12-04: "vein syphon soll auch die voices geben können").
     */
    public void harvested(Player player, Block block, Material was) {
        if (player == null || block == null || was == null || !lv.isLull(block.getWorld()) || !active(player)
                || ringing(player)) {
            return;
        }
        sing(player, block, was);
    }

    private void sing(Player player, Block block, Material ore) {
        int tier = tier(ore);
        if (tier <= 0) {
            return;
        }
        boolean heaven = block.getY() >= LullShape.CY;
        double chance = chance(tier);
        LullDrill drill = lv.drill();
        if (drill != null && drill.hasModule(player, LullItems.Module.HIMMELSLINSE)) {
            chance *= 1.5;
        }
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }
        addVoice(player, heaven);
        int have = voices(player, heaven);
        pop(player, block.getLocation().add(0.5, 0.5, 0.5), heaven);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f,
                (float) Math.min(2.0, 0.8 + 0.1 * have));
        String name = heaven ? LullText.t(player, "§bSky Voice", "§bHimmelsstimme") : LullText.t(player, "§6Ember Voice", "§6Glutstimme");
        // a voice is a count, not an item: the line says what it is for (Robb 2026-12-04: a new player gets "ein
        // weirdes item ... was nich im inventar zu sehen is")
        int need = perPillar();
        String what = have >= need
                ? LullText.t(player, " §8· §aenough for a pillar: right-click one", " §8· §agenug für eine Säule: Rechtsklick auf eine")
                : " §8· §7" + have + "/" + need + LullText.t(player, " for the next pillar", " für die nächste Säule");
        ActionBarLane.show(player, LullText.c("§d♪ " + name + LullText.t(player, " §7caught", " §7eingefangen") + what), 50);
        hud(player);
    }

    /** 1 common, 2 mid, 3 rare, 4 prize; 0 = not a Lullveins ore. */
    static int tier(Material material) {
        return switch (material) {
            case LAPIS_ORE, NETHER_GOLD_ORE -> 1;
            case DIAMOND_ORE, NETHER_QUARTZ_ORE -> 2;
            case EMERALD_ORE, ANCIENT_DEBRIS -> 3;
            case DIAMOND_BLOCK, NETHERITE_BLOCK -> 4;
            default -> 0;
        };
    }

    private double chance(int tier) {
        ConfigurationSection c = lv.cfg().getConfigurationSection("run.voice-chance");
        String k = switch (tier) {
            case 1 -> "common";
            case 2 -> "mid";
            case 3 -> "rare";
            default -> "prize";
        };
        double fallback = switch (tier) {
            case 1 -> 0.10;
            case 2 -> 0.22;
            case 3 -> 0.5;
            default -> 1.0;
        };
        return c == null ? fallback : c.getDouble(k, fallback);
    }

    /** A little tuning crystal hops out of the ore into the player's hands (only they see it). */
    private void pop(Player player, Location from, boolean heaven) {
        World world = from.getWorld();
        ItemDisplay crystal = world.spawn(from, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setItemStack(new ItemStack(heaven ? Material.PRISMARINE_CRYSTALS : Material.GLOWSTONE_DUST));
            d.setBillboard(Display.Billboard.CENTER);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setGlowing(true);
            d.setGlowColorOverride(heaven ? Color.fromRGB(0x8FE8FF) : Color.fromRGB(0xFFA040));
            d.setTeleportDuration(9);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.7f), new Quaternionf()));
        });
        player.showEntity(lv.plugin(), crystal);
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
            if (crystal.isValid() && player.isOnline()) {
                crystal.teleport(player.getEyeLocation().add(0, -0.4, 0));
            }
        }, 3L);
        Bukkit.getScheduler().runTaskLater(lv.plugin(), crystal::remove, 14L);
    }

    // ── Pillars ──────────────────────────────────────────────────────────────────────────────────────────────

    /** The player clicked pillar {@code p} (0..2 Heaven, 3..5 Hell). */
    void tune(Player player, int p) {
        boolean heaven = p < 3;
        if (!active(player)) {
            LullText.say(player, "§dResonance Pillar §8· §7Start a Resonance Run with §dYsolde §7at the Heart's console (Core Ring, east).",
                    "§dResonanzsäule §8· §7Starte zuerst einen Resonanzlauf bei §dYsolde §7am Herz-Pult (Kernring, Osten).");
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.8f, 0.6f);
            return;
        }
        int mask = pillars(player);
        if ((mask & (1 << p)) != 0) {
            LullText.say(player, "§7This pillar already sings for you.", "§7Diese Säule singt schon für dich.");
            return;
        }
        int need = perPillar();
        int have = voices(player, heaven);
        if (have < need) {
            String voice = heaven ? LullText.t(player, "Sky Voices", "Himmelsstimmen") : LullText.t(player, "Ember Voices", "Glutstimmen");
            String where = heaven ? LullText.t(player, "Heaven", "im Himmel") : LullText.t(player, "Hell", "in der Hölle");
            LullText.say(player, "§dResonance Pillar §8· §7Needs §f" + need + " " + voice + "§7. You have §f" + have
                            + "§7. Mine ore in " + where + ".",
                    "§dResonanzsäule §8· §7Braucht §f" + need + " " + voice + "§7. Du hast §f" + have
                            + "§7. Bau Erz " + where + " ab.");
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.8f, 0.6f);
            return;
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        pdc.set(heaven ? sky : ember, PersistentDataType.INTEGER, have - need);
        mask |= 1 << p;
        pdc.set(tuned, PersistentDataType.INTEGER, mask);
        showBeams(player, p);
        Location crystal = LullHeart.pillarCrystal(player.getWorld(), p);
        player.playSound(crystal, Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1.6f, heaven ? 1.4f : 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.0f, 1.2f);
        int count = Integer.bitCount(mask & ALL);
        if (count >= PILLARS) {
            boolean de = LullText.de(player);
            HudStage.title(player, Title.title(LullText.c(de ? "§d§lAlle sechs singen" : "§d§lAll six sing"),
                    LullText.c(de ? "§7Geh zu §dYsolde §7ans Herz-Pult" : "§7Go to §dYsolde §7at the Heart's console"),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(700))));
        } else {
            ActionBarLane.show(player, LullText.c(LullText.t(player,
                    "§dThe pillar sings §8· §f" + count + "/6", "§dDie Säule singt §8· §f" + count + "/6")), 60);
        }
        hud(player);
    }

    // ── Beams ────────────────────────────────────────────────────────────────────────────────────────────────

    /** Rest width of a beam's glass sheath and of the bright core inside it. */
    private static final float SHEATH = 0.3f;
    private static final float CORE = 0.13f;
    /** A beam's breath: this many ticks from one swell to the next, each pillar a little after the one before. */
    private static final int BREATH = 60;
    private static final int STAGGER = 10;

    /**
     * One pillar's beam for one player (package 2, 2026-12-04): a bright core in a sheath of coloured glass, and a
     * bead of light that runs along it into the Heart. No glow outline anywhere (the client draws that through
     * rock); the core at full brightness is what keeps the beam strong without it.
     */
    private static final class Beam {
        BlockDisplay sheath;
        BlockDisplay core;
        BlockDisplay bead;
        Quaternionf q;
        float length;
        /** Tick this beam was lit: its breath keeps time from here. */
        long born;

        boolean valid() {
            return sheath != null && sheath.isValid() && core != null && core.isValid() && bead != null && bead.isValid();
        }

        void remove() {
            for (BlockDisplay d : new BlockDisplay[]{sheath, core, bead}) {
                if (d != null) {
                    d.remove();
                }
            }
        }
    }

    /**
     * Shows the beams of every pillar this player has tuned; {@code grow} is the one that just lit (animated). When
     * several come up at once (a return to the sphere, the admin fill) they light one after another.
     */
    void showBeams(Player player, int grow) {
        World world = lv.world();
        if (world == null || !lv.isLull(player.getWorld())) {
            return;
        }
        Beam[] mine = beams.computeIfAbsent(player.getUniqueId(), id -> new Beam[PILLARS]);
        int mask = pillars(player);
        int order = 0;
        for (int p = 0; p < PILLARS; p++) {
            if ((mask & (1 << p)) == 0 || (mine[p] != null && mine[p].valid())) {
                continue;
            }
            if (mine[p] != null) {
                mine[p].remove();
                mine[p] = null;
            }
            Location crystal = LullHeart.pillarCrystal(world, p);
            if (!world.isChunkLoaded(crystal.getBlockX() >> 4, crystal.getBlockZ() >> 4)) {
                // Never load a chunk for a beam: it comes back once the pillar's chunk is loaded.
                continue;
            }
            mine[p] = beam(world, player, p, 2 + (p == grow ? 0 : order++ * 8));
        }
    }

    private Transformation shaft(Quaternionf q, float width, float length) {
        Vector3f t = q.transform(new Vector3f(-width / 2f, -width / 2f, 0f));
        return new Transformation(t, q, new Vector3f(width, width, length), new Quaternionf());
    }

    private Transformation bead(Quaternionf q, float size, float along) {
        Vector3f t = q.transform(new Vector3f(-size / 2f, -size / 2f, along));
        return new Transformation(t, q, new Vector3f(size), new Quaternionf());
    }

    private BlockDisplay beamPart(World world, Player player, Location at, Material material, Transformation start) {
        BlockDisplay part = world.spawn(at, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setBlock(material.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(5.0f);
            d.setShadowRadius(0f);
            d.setTransformation(start);
        });
        player.showEntity(lv.plugin(), part);
        return part;
    }

    /** Spawns a beam at no length and lets it shoot into the Heart after {@code delay} ticks. */
    private Beam beam(World world, Player player, int p, int delay) {
        boolean heaven = p < 3;
        Location from = LullHeart.pillarCrystal(world, p);
        Vector3f dir = new Vector3f((float) (LullHeart.HX - from.getX()), (float) (LullHeart.HY - from.getY()),
                (float) (LullHeart.HZ - from.getZ()));
        Beam beam = new Beam();
        beam.length = Math.max(1f, dir.length() - 5.5f);
        dir.normalize();
        beam.q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), dir);
        beam.born = ticks + delay;
        Location at = from.clone();
        at.setYaw(0f);
        at.setPitch(0f);
        beam.sheath = beamPart(world, player, at, heaven ? Material.LIGHT_BLUE_STAINED_GLASS : Material.ORANGE_STAINED_GLASS,
                shaft(beam.q, SHEATH, 0.01f));
        beam.core = beamPart(world, player, at, heaven ? Material.SEA_LANTERN : Material.SHROOMLIGHT,
                shaft(beam.q, CORE, 0.01f));
        beam.bead = beamPart(world, player, at, heaven ? Material.PEARLESCENT_FROGLIGHT : Material.OCHRE_FROGLIGHT,
                bead(beam.q, 0.01f, 0f));
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
            if (!beam.valid()) {
                return;
            }
            for (BlockDisplay d : new BlockDisplay[]{beam.sheath, beam.core}) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(16);
            }
            beam.sheath.setTransformation(shaft(beam.q, SHEATH, beam.length));
            beam.core.setTransformation(shaft(beam.q, CORE, beam.length));
            player.playSound(from, Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.7f, heaven ? 1.5f : 1.0f);
        }, Math.max(1, delay));
        return beam;
    }

    /**
     * The beams breathe: every few seconds the sheath swells and a bead of light runs down the beam into the Heart,
     * one pillar after the other. Called every five ticks.
     */
    private void breathe(Player player, Beam[] mine) {
        boolean finale = ringing(player);
        for (int p = 0; p < PILLARS; p++) {
            Beam beam = mine[p];
            if (beam == null || !beam.valid() || ticks < beam.born + 20) {
                continue;
            }
            int period = finale ? 20 : BREATH;
            long phase = Math.floorMod(ticks - (long) p * (finale ? 5 : STAGGER), period);
            float rest = finale ? 0.6f : SHEATH;
            float core = finale ? 0.3f : CORE;
            if (phase == 0) {
                // The bead leaves the pillar and the sheath swells.
                beam.bead.setInterpolationDelay(0);
                beam.bead.setInterpolationDuration(0);
                beam.bead.setTransformation(bead(beam.q, finale ? 0.9f : 0.6f, 0f));
                width(beam.sheath, beam, rest * 1.5f, 10);
                width(beam.core, beam, core * 1.5f, 10);
            } else if (phase == 5) {
                int run = finale ? 12 : 30;
                beam.bead.setInterpolationDelay(0);
                beam.bead.setInterpolationDuration(run);
                beam.bead.setTransformation(bead(beam.q, finale ? 0.7f : 0.45f, beam.length));
            } else if (phase == 10) {
                width(beam.sheath, beam, rest, finale ? 8 : 30);
                width(beam.core, beam, core, finale ? 8 : 30);
            } else if (phase == (finale ? 15 : 35)) {
                // In the Heart: the bead is gone until its next run.
                beam.bead.setInterpolationDelay(0);
                beam.bead.setInterpolationDuration(3);
                beam.bead.setTransformation(bead(beam.q, 0.01f, beam.length));
            }
        }
    }

    private void width(BlockDisplay part, Beam beam, float width, int over) {
        part.setInterpolationDelay(0);
        part.setInterpolationDuration(over);
        part.setTransformation(shaft(beam.q, width, beam.length));
    }

    void clearBeams(Player player) {
        Beam[] mine = beams.remove(player.getUniqueId());
        if (mine == null) {
            return;
        }
        for (Beam beam : mine) {
            if (beam != null) {
                beam.remove();
            }
        }
    }

    // ── The finale ───────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Ysolde lets the Heart ring. False when the run isn't complete.
     *
     * <p>The finale (package 2, 2026-12-04; Robb: "wenn man den run beendet, gern etwas heftiger animieren"): the
     * beams race and the Heart winds up with a rising chime, then it flashes, a wave of light runs out over the
     * Kernring, and one shard for every splinter of the reward breaks off, hangs in the air and flies to the player,
     * counted as it lands. After the last one the rest of the reward is shown line by line.
     */
    boolean ring(Player player) {
        if (!complete(player) || !ringing.add(player.getUniqueId())) {
            return false;
        }
        LullHeart heart = lv.heart();
        int min = Math.max(1, lv.cfg().getInt("run.splinters-min", 8));
        int max = Math.max(min, lv.cfg().getInt("run.splinters-max", 12));
        int splinters = ThreadLocalRandom.current().nextInt(min, max + 1);
        int shards = Math.min(splinters, 16);
        int landing = LullHeart.SHED_FIRST + (shards - 1) * LullHeart.SHED_STEP + LullHeart.SHED_FLIGHT;
        heart.surge(FLASH_AT + landing + 20);
        World world = player.getWorld();
        Location centre = heart.centre(world);
        player.playSound(centre, Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 2.0f, 0.6f);
        player.playSound(player.getLocation(), Sound.BLOCK_CONDUIT_ACTIVATE, SoundCategory.PLAYERS, 1.0f, 0.8f);
        for (Player other : world.getPlayers()) {
            if (other != player && other.getLocation().distanceSquared(centre) < 90 * 90) {
                LullText.say(other, "§dThe Lullheart rings §8· §7" + player.getName() + " finished a Resonance Run.",
                        "§dDas Lullherz klingt §8· §7" + player.getName() + " hat einen Resonanzlauf beendet.");
            }
        }
        // isConnected, not isOnline: after a quick relog this Player is a stale copy. A quit cancels the finale and
        // the run, still complete, can be rung again.
        for (int step = 1; step <= 5; step++) {
            float pitch = 0.6f + step * 0.2f;
            later(player, step * 11L, () -> player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE,
                    SoundCategory.PLAYERS, 1.0f, pitch));
        }
        later(player, FLASH_AT, () -> {
            heart.flash();
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.PLAYERS, 1.6f, 0.5f);
            player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 0.35f, 1.7f);
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.9f, 1.4f);
            boolean german = LullText.de(player);
            heart.shed(player, shards, n -> {
                if (!player.isConnected()) {
                    return;
                }
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.6f,
                        Math.min(2.0f, 0.9f + n * 0.08f));
                int shown = n == shards ? splinters : n;
                ActionBarLane.show(player, LullText.c("§d+" + shown + (german ? " Lullsplitter" : " Lull Splinters")), 40);
            });
        });
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
            ringing.remove(player.getUniqueId());
            if (player.isConnected()) {
                payout(player, splinters);
            }
        }, FLASH_AT + landing + 12L);
        return true;
    }

    /** The Heart flashes this many ticks after Ysolde rings it. */
    private static final int FLASH_AT = 64;

    private void later(Player player, long delay, Runnable what) {
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
            if (player.isConnected() && lv.isLull(player.getWorld())) {
                what.run();
            }
        }, delay);
    }

    private void payout(Player player, int splinters) {
        boolean german = LullText.de(player);
        give(player, lv.items().splinters(splinters, german));
        // Only what was really paid is announced.
        long coins = Math.max(0, lv.cfg().getLong("run.coins", 2500));
        if (coins > 0) {
            try {
                CoinAccess access = AetherServices.coins();
                if (access != null) {
                    access.add(player, coins);
                } else {
                    coins = 0;
                }
            } catch (RuntimeException | LinkageError ignored) {
                coins = 0;
            }
        }
        String moduleLine = null;
        if (ThreadLocalRandom.current().nextDouble() < lv.cfg().getDouble("run.module-chance", 0.12)) {
            LullItems.Module[] all = LullItems.Module.values();
            LullItems.Module module = all[ThreadLocalRandom.current().nextInt(all.length)];
            give(player, lv.items().module(module, german));
            moduleLine = module.color + "§l" + module.name(german);
        }
        int xp = Math.max(0, lv.cfg().getInt("run.mining-xp", 1500));
        if (xp > 0) {
            try {
                var items = de.aetherion.items.AetherionItems.getInstance();
                if (items != null && items.getSkills() != null) {
                    items.getSkills().grantGatherBonus(player, de.aetherion.items.skill.AetherSkill.Category.MINING, xp);
                } else {
                    xp = 0;
                }
            } catch (RuntimeException | LinkageError ignored) {
                // Items missing: the splinters are the reward then
                xp = 0;
            }
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        pdc.set(runs, PersistentDataType.INTEGER, done(player) + 1);
        reset(player);
        // The reward, one line at a time under the title; nothing goes to the chat.
        List<String> lines = new ArrayList<>();
        lines.add("§d+" + splinters + (german ? " Lullsplitter" : " Lull Splinters"));
        if (coins > 0) {
            lines.add("§6+" + coins + (german ? " Münzen" : " coins"));
        }
        if (xp > 0) {
            lines.add("§b+" + xp + (german ? " Bergbau-EXP" : " Mining EXP"));
        }
        if (moduleLine != null) {
            lines.add((german ? "§fModul: " : "§fModule: ") + moduleLine);
        }
        String title = german ? "§d§lDas Herz singt" : "§d§lThe Heart sings";
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            boolean first = i == 0;
            boolean last = i == lines.size() - 1;
            boolean prize = moduleLine != null && last;
            float pitch = 1.0f + i * 0.2f;
            Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
                if (!player.isConnected()) {
                    return;
                }
                HudStage.title(player, Title.title(LullText.c(title), LullText.c(line),
                        Title.Times.times(Duration.ofMillis(first ? 200 : 0), Duration.ofMillis(last ? 2400 : 1500),
                                Duration.ofMillis(last ? 800 : 0))));
                player.playSound(player.getLocation(), prize ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_NOTE_BLOCK_CHIME,
                        SoundCategory.PLAYERS, prize ? 0.7f : 0.9f, prize ? 1.2f : pitch);
            }, i * 24L);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 0.8f);
    }

    private static void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> left = new HashMap<>(player.getInventory().addItem(item));
        de.aetherion.core.api.Stash.overflow(player, left.values());
    }

    // ── HUD ──────────────────────────────────────────────────────────────────────────────────────────────────

    void tick() {
        ticks++;
        if (ticks % 5 == 0 && !beams.isEmpty()) {
            for (Map.Entry<UUID, Beam[]> e : beams.entrySet()) {
                Player player = Bukkit.getPlayer(e.getKey());
                if (player != null) {
                    breathe(player, e.getValue());
                }
            }
        }
        if (ticks % 20 != 0) {
            return;
        }
        World world = lv.world();
        if (world == null) {
            return;
        }
        for (Player player : world.getPlayers()) {
            if (active(player)) {
                showBeams(player, -1);
            }
            hud(player);
        }
    }

    void hud(Player player) {
        if (!lv.isLull(player.getWorld())) {
            hideBar(player);
            return;
        }
        boolean de = LullText.de(player);
        Component text;
        float progress;
        BossBar.Color color = BossBar.Color.PURPLE;
        HudTop.Tier tier = HudTop.Tier.PROGRESS;
        if (!active(player)) {
            if (done(player) > 0 && lv.drillMade(player)) {
                // Veterans know the way: no standing hint.
                hideBar(player);
                return;
            }
            if (done(player) > 0) {
                // The first loop ends at Gorm's anvil, not at the first ring (2026-12-09, Robb: "angenehm nach unten
                // und dann auch durch die Lullveins geführt"): until he forged the drill, the card names what the
                // first head still wants and who makes it.
                LullForge.Cost head = LullForge.HEAD[1];
                int splinters = lv.splinters(player);
                int diamonds = LullItems.count(player, LullItems.plain(head.m1()));
                String drill = de ? "§7Dein Bohrer §8· " : "§7Your drill §8· ";
                if (splinters >= head.splinters() && diamonds >= head.n1()) {
                    text = LullText.c(drill + (de ? "§6Meister Gorm §7schmiedet ihn (Kernring, Süden)"
                            : "§6Master Gorm §7forges it (Core Ring, south)"));
                } else if (splinters < head.splinters()) {
                    text = LullText.c(drill + (de ? "§dLullsplitter §f" : "§dLull Splinters §f") + splinters + "/" + head.splinters()
                            + (de ? " §8· §7noch ein Lauf bei §dYsolde" : " §8· §7another run with §dYsolde")
                            + (diamonds < head.n1() ? (de ? " §8· §bDiamanten §f" : " §8· §bDiamonds §f") + diamonds + "/" + head.n1() : ""));
                } else {
                    text = LullText.c(drill + (de ? "§bDiamanten §f" : "§bDiamonds §f") + diamonds + "/" + head.n1()
                            + (de ? " §8· §7oben im §bHimmel" : " §8· §7up in §bHeaven"));
                }
                progress = Math.min(1f, (Math.min(1f, splinters / (float) head.splinters())
                        + Math.min(1f, diamonds / (float) head.n1())) / 2f);
                BossBar bar = bars.computeIfAbsent(player.getUniqueId(),
                        id -> BossBar.bossBar(Component.empty(), 0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS));
                bar.name(BarChrome.component(BarChrome.Family.HINT, BarChrome.Icon.HINT, text));
                bar.progress(Math.max(0f, Math.min(1f, progress)));
                bar.color(color);
                HudTop.show(player, bar, HudTop.Tier.HINT);
                return;
            }
            text = LullText.c(de ? "§7Lullveins §8· §dYsolde §7wartet am Herz-Pult (Kernring, Osten)"
                    : "§7Lullveins §8· §dYsolde §7waits at the Heart's console (Core Ring, east)");
            progress = 0f;
            tier = HudTop.Tier.HINT;
        } else if (complete(player)) {
            text = LullText.c(de ? "§d§lAlle sechs Säulen singen §8· §7Zu Ysolde ans Herz-Pult"
                    : "§d§lAll six pillars sing §8· §7Go to Ysolde at the Heart's console");
            progress = 1f;
        } else {
            // The bar says the next thing to do where the player stands (Robb 2026-12-04: "0/3, aber so eine note mit
            // ner zahl dahinter" explained nothing): mine ore here until the voices are enough, then carry them to a
            // pillar of this half, then the other half. The bar itself fills with the six pillars.
            int mask = pillars(player);
            int count = Integer.bitCount(mask & ALL);
            boolean heaven = player.getLocation().getY() >= LullShape.CY;
            int here = Integer.bitCount(mask & (heaven ? 0b000111 : 0b111000));
            int have = voices(player, heaven);
            int need = perPillar();
            String half = heaven ? (de ? "§bHimmel" : "§bHeaven") : (de ? "§6Hölle" : "§6Hell");
            String voice = heaven ? (de ? "Himmelsstimmen" : "Sky Voices") : (de ? "Glutstimmen" : "Ember Voices");
            String todo;
            if (here >= 3) {
                todo = half + (de ? " §asingt §8· §7Kalles Lift bringt dich " : " §asings §8· §7Kalle's lift takes you ")
                        + (heaven ? (de ? "hinunter in die §6Hölle" : "down to §6Hell") : (de ? "hinauf in den §bHimmel" : "up to §bHeaven"));
            } else if (have < need) {
                todo = half + " §f" + here + "/3 §8· §7" + (de ? "Bau hier Erz ab: §f" : "Mine ore here: §f") + voice + " " + have + "/" + need;
            } else {
                todo = half + " §f" + here + "/3 §8· §a" + voice + (de ? " bereit §8· §7Rechtsklick auf eine Säule" : " ready §8· §7right-click a pillar");
            }
            text = LullText.c((de ? "§dSäulen §f" : "§dPillars §f") + count + "/6 §8· " + todo);
            progress = Math.min(1f, count / 6f);
        }
        BossBar bar = bars.computeIfAbsent(player.getUniqueId(), id -> BossBar.bossBar(Component.empty(), 0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS));
        bar.name(BarChrome.component(BarChrome.Family.RITUAL, BarChrome.Icon.CRYSTAL, text));
        bar.progress(Math.max(0f, Math.min(1f, progress)));
        bar.color(color);
        HudTop.show(player, bar, tier);
    }

    void hideBar(Player player) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar != null) {
            HudTop.hide(player, bar);
        }
    }

    /** The player left Lullveins (or the server): their beams and bar go. */
    void left(Player player) {
        clearBeams(player);
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) {
            HudTop.hide(player.getUniqueId(), bar);
        }
    }

    void shutdown() {
        for (UUID id : Set.copyOf(beams.keySet())) {
            Beam[] mine = beams.remove(id);
            if (mine != null) {
                for (Beam beam : mine) {
                    if (beam != null) {
                        beam.remove();
                    }
                }
            }
        }
        for (Map.Entry<UUID, BossBar> e : bars.entrySet()) {
            HudTop.hide(e.getKey(), e.getValue());
        }
        bars.clear();
    }
}
