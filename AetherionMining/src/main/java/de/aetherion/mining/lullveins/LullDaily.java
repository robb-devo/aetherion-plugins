package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The Lullveins as the daily vein (2026-12-09, Robb: "die Lullveins teils abbaubar ... nach 24h erneuert", the plan's
 * recommendation: refill, do not rebuild). Ore mined down here is gone for the day: the cell turns to the rock it
 * lies in and stays rock. Every morning at 06:00 German time the ore layer is painted anew, with other veins than
 * the day before ({@link LullShape#paintVeins}); the world itself is never rebuilt, so the refill runs while the
 * server is up, with a minute's warning to whoever is inside.
 *
 * <p>A vein day runs from 06:00 to 06:00 ({@code daily.hour}); its number is the epoch day of that morning. The day
 * the world was last painted for is kept in {@code lullveins-day.yml} in the world's folder; a server that was down at six paints on its
 * next start. Only cells of reachable rock are touched, and only where the world holds one of the district's rocks
 * or ores (or bedrock left by an older seal): nothing a build or another plugin put there is overwritten.
 */
final class LullDaily {

    static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final int CHUNKS_PER_TICK = 3;
    private static final int WARN_SECONDS = 60;

    /** One chunk's layer: packed cells (local x, y, local z, code). */
    private record Layer(int chunkX, int chunkZ, int[] cells) {
    }

    private final Lullveins lv;
    private File file;
    private final LullGenerator blocks = new LullGenerator();
    private long painted = Long.MIN_VALUE;
    private long warnedFor = Long.MIN_VALUE;
    private long startAt;
    private long running = Long.MIN_VALUE;                       // the day a job paints, MIN_VALUE: none
    private final ConcurrentLinkedQueue<Layer> ready = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean computing = new AtomicBoolean();
    private volatile boolean cancel;
    private int changed;
    private Set<Material> heavenFamily;
    private Set<Material> hellFamily;

    LullDaily(Lullveins lv) {
        this.lv = lv;
    }

    /** The day file lies in the world's folder: a world that is generated anew (a new shape) has none and is painted. */
    private void state(World world) {
        if (file != null) {
            return;
        }
        file = new File(world.getWorldFolder(), "lullveins-day.yml");
        YamlConfiguration state = YamlConfiguration.loadConfiguration(file);
        if (state.contains("day")) {
            painted = state.getLong("day");
        }
    }

    boolean enabled() {
        return lv.cfg().getBoolean("daily.enabled", true);
    }

    /** The vein day of a moment: the epoch day of the morning (at {@code hour}) it belongs to. */
    static long veinDay(ZonedDateTime now, int hour) {
        return now.withZoneSameInstant(ZONE).minusHours(hour).toLocalDate().toEpochDay();
    }

    long today() {
        return veinDay(ZonedDateTime.now(ZONE), Math.max(0, Math.min(23, lv.cfg().getInt("daily.hour", 6))));
    }

    /** The day the world's ore lies as right now (the hunt hides its nest by it). */
    long paintedDay() {
        return painted == Long.MIN_VALUE ? 0L : painted;
    }

    boolean refilling() {
        return running != Long.MIN_VALUE;
    }

    // ------------------------------------------------------------------ mined out

    /** What a mined ore of the Lullveins turns into until the next refill: the rock it lay in. Null: not ours. */
    BlockData minedOut(Block block) {
        if (!enabled() || !lv.isLull(block.getWorld())) {
            return null;
        }
        short rock = LullShape.rockAt(block.getX(), block.getY(), block.getZ());
        if (rock < 0) {
            return null;            // ore that is part of a structure (the vault's prize): it grows back by the clock
        }
        return blocks.block(block.getY() >= LullShape.CY, rock);
    }

    // ------------------------------------------------------------------ the refill

    /** Once a second. */
    void tick() {
        World world = lv.world();
        if (world == null || !enabled()) {
            return;
        }
        state(world);
        if (running != Long.MIN_VALUE) {
            return;                 // work() paints, a few chunks every tick
        }
        long today = today();
        if (painted == today) {
            return;
        }
        long now = System.currentTimeMillis();
        if (world.getPlayers().isEmpty()) {
            begin(today);
            return;
        }
        if (warnedFor != today) {
            warnedFor = today;
            startAt = now + WARN_SECONDS * 1000L;
            for (Player player : world.getPlayers()) {
                note(player, LullText.t(player, "§dThe veins grow anew", "§dDie Adern wachsen neu"),
                        LullText.t(player, "§7In one minute the ore of the Lullveins lies in new places.",
                                "§7In einer Minute liegt das Erz der Lullveins an neuen Stellen."), 200);
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 0.8f, 0.7f);
            }
            return;
        }
        if (now >= startAt) {
            begin(today);
        }
    }

    /** Every tick: while a refill runs, a few chunks of it (never a second's worth in one tick). */
    void work() {
        if (running == Long.MIN_VALUE) {
            return;
        }
        World world = lv.world();
        if (world != null) {
            apply(world);
        }
    }

    /** Paints the layer of {@code day} now (the admin's {@code refill}); false while a refill runs. */
    boolean begin(long day) {
        if (running != Long.MIN_VALUE || !computing.compareAndSet(false, true)) {
            return false;
        }
        running = day;
        changed = 0;
        cancel = false;
        ready.clear();
        List<int[]> chunks = new ArrayList<>();
        int r = (LullShape.R_OUT >> 4) + 1;
        int cx0 = (int) Math.floor(LullShape.CX) >> 4;
        int cz0 = (int) Math.floor(LullShape.CZ) >> 4;
        for (int cx = cx0 - r; cx <= cx0 + r; cx++) {
            for (int cz = cz0 - r; cz <= cz0 + r; cz++) {
                if (LullShape.chunkInside(cx, cz)) {
                    chunks.add(new int[] {cx, cz});
                }
            }
        }
        Bukkit.getScheduler().runTaskAsynchronously(lv.plugin(), () -> {
            try {
                for (int[] c : chunks) {
                    while (ready.size() > 12 && !cancel) {
                        Thread.sleep(20L);
                    }
                    if (cancel) {
                        return;
                    }
                    ready.add(layer(c[0], c[1], day));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                computing.set(false);
            }
        });
        return true;
    }

    /** The layer of one chunk on a day, packed: bits 0-3 local x, 4-7 local z, 8-19 y + 2048, 20-27 the code. */
    static Layer layer(int chunkX, int chunkZ, long day) {
        int[] buf = new int[1024];
        int[] n = {0};
        int[][] hold = {buf};
        LullShape.paintVeins(chunkX, chunkZ, day, (lx, y, lz, code) -> {
            if (n[0] == hold[0].length) {
                hold[0] = java.util.Arrays.copyOf(hold[0], n[0] * 2);
            }
            hold[0][n[0]++] = (lx & 15) | (lz & 15) << 4 | ((y + 2048) & 0xfff) << 8 | (code & 0xff) << 20;
        });
        return new Layer(chunkX, chunkZ, java.util.Arrays.copyOf(hold[0], n[0]));
    }

    private void families() {
        if (heavenFamily != null) {
            return;
        }
        heavenFamily = family(true);
        hellFamily = family(false);
    }

    private Set<Material> family(boolean heaven) {
        Set<Material> out = EnumSet.of(Material.BEDROCK);
        for (short code : new short[] {LullShape.Code.ROCK, LullShape.Code.ROCK2, LullShape.Code.TOPSOIL,
                LullShape.Code.ZONE0, LullShape.Code.ZONE1, LullShape.Code.ZONE2, LullShape.Code.ORE_COMMON,
                LullShape.Code.ORE_MID, LullShape.Code.ORE_RARE, LullShape.Code.ORE_PRIZE}) {
            BlockData data = blocks.block(heaven, code);
            if (data != null) {
                out.add(data.getMaterial());
            }
        }
        return out;
    }

    private void apply(World world) {
        families();
        for (int k = 0; k < CHUNKS_PER_TICK; k++) {
            Layer layer = ready.poll();
            if (layer == null) {
                break;
            }
            int x0 = layer.chunkX() << 4;
            int z0 = layer.chunkZ() << 4;
            world.getChunkAt(layer.chunkX(), layer.chunkZ());
            for (int cell : layer.cells()) {
                int y = ((cell >>> 8) & 0xfff) - 2048;
                short code = (short) ((cell >>> 20) & 0xff);
                boolean heaven = y >= LullShape.CY;
                BlockData want = blocks.block(heaven, code);
                if (want == null) {
                    continue;
                }
                Block block = world.getBlockAt(x0 + (cell & 15), y, z0 + ((cell >>> 4) & 15));
                Material now = block.getType();
                if (now == want.getMaterial() || !(heaven ? heavenFamily : hellFamily).contains(now)) {
                    continue;
                }
                block.setBlockData(want, false);
                changed++;
            }
        }
        if (ready.isEmpty() && !computing.get()) {
            painted = running;
            running = Long.MIN_VALUE;
            save();
            lv.plugin().getLogger().info("Lullveins: the veins of day " + painted + " are painted (" + changed + " cells changed).");
            for (Player player : world.getPlayers()) {
                note(player, LullText.t(player, "§dNew veins", "§dNeue Adern"),
                        LullText.t(player, "§7The ore of the Lullveins has grown back, in new places.",
                                "§7Das Erz der Lullveins ist nachgewachsen, an neuen Stellen."), 160);
                player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.AMBIENT, 0.9f, 0.9f);
            }
            LullHunt hunt = lv.hunt();
            if (hunt != null) {
                hunt.newDay();
            }
        }
    }

    private void save() {
        if (file == null) {
            return;
        }
        YamlConfiguration state = new YamlConfiguration();
        state.set("day", painted);
        try {
            state.save(file);
        } catch (IOException e) {
            lv.plugin().getLogger().warning("Lullveins: lullveins-day.yml not written: " + e.getMessage());
        }
    }

    void shutdown() {
        cancel = true;
        ready.clear();
        running = Long.MIN_VALUE;
    }

    String status() {
        return "§7Daily veins: " + (enabled() ? "§aon" : "§coff") + "§7, painted day §f" + (painted == Long.MIN_VALUE ? "never" : painted)
                + "§7, today §f" + today() + (running != Long.MIN_VALUE ? " §e(refilling, " + changed + " cells so far)" : "");
    }

    static void note(Player player, String title, String row, int ticks) {
        boolean shown = false;
        try {
            List<Component> lines = new ArrayList<>();
            lines.add(LullText.c(row));
            shown = HudNotes.show(player, BarChrome.Icon.CRYSTAL, LullText.c(title), NamedTextColor.LIGHT_PURPLE, lines, ticks);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Core: the lane
        }
        if (!shown) {
            ActionBarLane.show(player, LullText.c(title), 80);
        }
    }
}
