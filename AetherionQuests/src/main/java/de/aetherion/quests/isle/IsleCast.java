package de.aetherion.quests.isle;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.data.NPCDataStorage;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.service.QuestNPCSpawnService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The Origin island's wider cast, seeded once.
 * <p>
 * The seats are the stages of the rebuilt island (2026-12-16, {@code AetherionHub/tools/mainisle},
 * {@code out/config/quests-cast.json}): each has the talk field's room and stands twelve blocks from the next NPC.
 * A seat is used only if the NPC has no saved placement yet, and only once — remove an NPC
 * afterwards and it stays removed ({@code island-cast.yml} remembers). Moving one with an anchor wins
 * over the seat, as always.
 * <p>
 * {@code /questnpc seed} (status) · {@code /questnpc seed run} · {@code /questnpc seed undo}
 */
public final class IsleCast {

    public record Seat(String npcId, double x, double y, double z, float yaw, String group) {
    }

    private static Seat seat(String id, double x, double y, double z, float yaw, String group) {
        return new Seat(id, x, y, z, yaw, group);
    }

    /** Curated standing spots (feet block, yaw). Groups are only labels for /questnpc seed. */
    public static final List<Seat> SEATS = List.of(
            // Anker Harbour, Seawatch Head
            seat("town_crier", 42.5, 65, -283.5, 180f, "harbour"),
            seat("harbourmaster", 22.5, 65, -285.5, 180f, "harbour"),
            seat("crane_hand", 93.5, 65, -297.5, -90f, "harbour"),
            seat("lighthouse_keeper", 112.5, 75, -473.5, 0f, "harbour"),
            seat("shanty_busker", 50.5, 65, -295.5, 180f, "harbour"),
            seat("lamp_lighter", 22.5, 65, -275.5, 180f, "harbour"),
            seat("street_sweeper", 70.5, 65, -297.5, 180f, "harbour"),
            seat("dock_scaler", -24.5, 65, -297.5, 180f, "harbour"),
            seat("fry_gossip", -47.5, 65, -289.5, -90f, "harbour"),
            seat("rivet", 114.5, 65, -287.5, 180f, "harbour"),
            seat("dockhand", 10.5, 65, -297.5, 180f, "harbour"),
            // the harbour market's keepers at their stalls (2026-12-17, the island's polish: harbour.py's stage notes)
            seat("stall_crumb", 0.5, 65, -284.5, -90f, "harbour"),
            seat("stall_tack", 6.5, 65, -273.5, 180f, "harbour"),
            seat("stall_brine", 12.5, 65, -284.5, 90f, "harbour"),
            // Lullvane and the Crossways
            seat("bookie", 60.5, 78, -129.5, 0f, "capital"),
            seat("larder", 19.5, 78, -231.5, -90f, "capital"),
            seat("bench_cynic", 17.5, 78, -146.5, -90f, "capital"),
            seat("dust", 27.5, 72, -57.5, 0f, "capital"),
            seat("lost_tourist", 55.5, 78, -217.5, 180f, "capital"),
            seat("painter", 46.5, 78, -256.5, 0f, "capital"),
            seat("rook", 47.5, 78, -145.5, 90f, "capital"),
            // Southridge
            seat("quarry_broker", 26.5, 81, 105.5, -90f, "southridge"),
            seat("ore_ledger", 47.5, 81, 89.5, 90f, "southridge"),
            seat("slag_poet", 53.5, 81, 96.5, 90f, "southridge"),
            // Clucksworth
            seat("pet_scout", -169.5, 71, 93.5, 0f, "clucksworth"),
            seat("chicken_keeper", -174.5, 71, 110.5, 180f, "clucksworth"),
            // Colosseum
            seat("sphere_proctor", 54.5, 85, 208.5, 90f, "colosseum"),
            // Eastwood
            seat("beekeeper", 254.5, 73, -133.5, 90f, "eastwood"),
            seat("timber_clerk", 209.5, 71, -198.5, 0f, "eastwood"),
            seat("mushroom_forager", 305.5, 84, -195.5, -90f, "eastwood"),
            // Borderlands
            seat("ash_scout", 142.5, 67, 65.5, 180f, "borderlands"),
            // Whisperwood
            seat("tollkeeper", -208.5, 110, -224.5, 0f, "whisperwood"),
            seat("hermit", -289.5, 70, -310.5, -90f, "whisperwood")
    );

    /** Three bells of the island (wharf, harbour turret, Ledger Hall): only this map gets seeded, never another world. */
    private static final int[][] FINGERPRINT = {{46, 66, -301}, {25, 67, -294}, {8, 113, -148}};
    private static final Material FINGERPRINT_TYPE = Material.BELL;

    private final AetherionQuests plugin;
    private final File file;
    private final YamlConfiguration state;
    private final Set<String> seeded = new LinkedHashSet<>();
    private boolean running;

    public IsleCast(AetherionQuests plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "island-cast.yml");
        this.state = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        seeded.addAll(state.getStringList("seeded"));
    }

    /** ~13 s after enable: after NPC restore (100) and the uniqueness sweep (200). */
    public void autoSeed() {
        if (!plugin.getConfig().getBoolean("island-cast.auto-place", true)) {
            return;
        }
        String result = seed(false);
        if (result != null && !result.isBlank()) {
            plugin.getLogger().info("Island cast: " + result);
        }
    }

    private World world() {
        return Bukkit.getWorld(plugin.getConfig().getString("island-cast.world", "world"));
    }

    private static boolean dungeonBackend() {
        org.bukkit.plugin.Plugin dungeons = Bukkit.getPluginManager().getPlugin("AetherionDungeons");
        return dungeons != null && dungeons.isEnabled()
                && ("dungeon".equalsIgnoreCase(dungeons.getConfig().getString("role", "hub"))
                || "floor".equalsIgnoreCase(dungeons.getConfig().getString("role", "hub")));
    }

    private boolean originMap(World world) {
        int match = 0;
        for (int i = 0; i < FINGERPRINT.length; i++) {
            int[] p = FINGERPRINT[i];
            if (world.getBlockAt(p[0], p[1], p[2]).getType() == FINGERPRINT_TYPE) {
                match++;
            }
        }
        return match >= 2;
    }

    /**
     * Places every seat whose NPC has no saved spot and was never seeded before. Spawns are spread
     * over ticks (chunks load async first) so a cold start never stalls.
     *
     * @param retrySeeded also re-place NPCs seeded before but missing now (DEV "seed run all")
     */
    public String seed(boolean retrySeeded) {
        if (running) {
            return "§7Seeding already running.";
        }
        World world = world();
        NPCDataStorage storage = plugin.getNpcDataStorage();
        if (world == null || storage == null || dungeonBackend()) {
            return "";
        }
        if (!originMap(world)) {
            return "§7Not the Origin map here — nothing seeded.";
        }
        retire(storage);
        List<Seat> todo = new ArrayList<>();
        for (Seat seat : SEATS) {
            if (QuestNPCRegistry.getNPC(seat.npcId()) == null || storage.hasSavedNPC(seat.npcId())) {
                continue;
            }
            if (seeded.contains(seat.npcId()) && !retrySeeded) {
                continue;
            }
            todo.add(seat);
        }
        if (todo.isEmpty()) {
            return "";
        }
        running = true;
        List<String> placed = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        int[] left = {todo.size()};
        for (int i = 0; i < todo.size(); i++) {
            Seat seat = todo.get(i);
            Bukkit.getScheduler().runTaskLater(plugin, () -> world.getChunkAtAsync(((int) Math.floor(seat.x())) >> 4,
                    ((int) Math.floor(seat.z())) >> 4).thenAccept(chunk -> {
                        try {
                            if (place(world, seat)) {
                                placed.add(seat.npcId());
                            } else {
                                skipped.add(seat.npcId());
                            }
                        } catch (Throwable throwable) {
                            skipped.add(seat.npcId());
                            plugin.getLogger().warning("Island cast: " + seat.npcId() + " failed: " + throwable);
                        }
                        if (--left[0] == 0) {
                            finish(placed, skipped);
                        }
                    }), 6L * i);
        }
        return "§aSeeding §f" + todo.size() + "§a NPC(s) over the next " + Math.max(1, todo.size() * 6 / 20) + "s…";
    }

    /**
     * NPCs from the old map that must not stand on the Origin map: the Gate Warden's "Closed Road" was the first
     * Pathwarden hunt; the Colosseum Proctor owns the Pathwarden now and stays the only one (Robb, 2026-10-25).
     * Whoever still has a placement for one loses it at the next seed.
     */
    private static final String[] RETIRED = {"gate_warden"};

    private void retire(NPCDataStorage storage) {
        for (String id : RETIRED) {
            if (storage.hasSavedNPC(id) && new QuestNPCSpawnService().forget(id)) {
                plugin.getLogger().info("Island cast: " + id + " retired (old map NPC) and removed.");
            }
        }
    }

    private void finish(List<String> placed, List<String> skipped) {
        running = false;
        save();
        plugin.getLogger().info("Island cast: placed " + placed.size() + (placed.isEmpty() ? "" : " " + placed)
                + (skipped.isEmpty() ? "" : " · skipped " + skipped + " (ground changed or occupied)"));
    }

    private boolean place(World world, Seat seat) {
        NPCDataStorage storage = plugin.getNpcDataStorage();
        if (storage == null || storage.hasSavedNPC(seat.npcId())) {
            return false;
        }
        double y = groundNear(world, seat);
        if (Double.isNaN(y) || crowded(seat)) {
            return false;
        }
        Location at = new Location(world, seat.x(), y, seat.z(), seat.yaw(), 0.0f);
        boolean ok = new QuestNPCSpawnService().spawnNPC(seat.npcId(), at) != null;
        if (ok) {
            seeded.add(seat.npcId());
        }
        return ok;
    }

    /** The seat's feet level if the ground is still there (±1 for small edits since the survey), else NaN. */
    private static double groundNear(World world, Seat seat) {
        int bx = (int) Math.floor(seat.x());
        int bz = (int) Math.floor(seat.z());
        int by = (int) Math.floor(seat.y());
        for (int dy : new int[]{0, 1, -1}) {
            Block feet = world.getBlockAt(bx, by + dy, bz);
            Block head = feet.getRelative(0, 1, 0);
            Block floor = feet.getRelative(0, -1, 0);
            if (feet.isPassable() && head.isPassable() && !feet.isLiquid() && floor.getType().isSolid()) {
                return by + dy;
            }
        }
        return Double.NaN;
    }

    /** Another saved NPC within 3 blocks of the seat (someone placed by hand in the meantime). */
    private boolean crowded(Seat seat) {
        NPCDataStorage storage = plugin.getNpcDataStorage();
        for (String id : QuestNPCRegistry.getAll().keySet()) {
            if (id.equalsIgnoreCase(seat.npcId()) || !storage.hasSavedNPC(id)) {
                continue;
            }
            Location other = storage.getSavedLocation(id);
            if (other != null && other.getWorld() != null && other.getWorld().getName().equals(plugin.getConfig().getString("island-cast.world", "world"))
                    && Math.abs(other.getX() - seat.x()) < 3.0d && Math.abs(other.getZ() - seat.z()) < 3.0d
                    && Math.abs(other.getY() - seat.y()) < 4.0d) {
                return true;
            }
        }
        return false;
    }

    /** Forgets every NPC this class placed (entity + saved spot). Seeds stay remembered: auto-seed won't re-add them. */
    public String undo() {
        int n = 0;
        QuestNPCSpawnService spawn = new QuestNPCSpawnService();
        for (String id : new ArrayList<>(seeded)) {
            if (spawn.forget(id)) {
                n++;
            }
        }
        save();
        return "§eRemoved §f" + n + "§e seeded NPC(s). §7They stay off until §f/questnpc seed run all§7.";
    }

    public String status() {
        NPCDataStorage storage = plugin.getNpcDataStorage();
        int standing = 0;
        List<String> waiting = new ArrayList<>();
        for (Seat seat : SEATS) {
            boolean saved = storage != null && storage.hasSavedNPC(seat.npcId());
            if (saved) {
                standing++;
            } else if (!seeded.contains(seat.npcId())) {
                waiting.add(seat.npcId());
            }
        }
        return "§6Island cast §8· §7" + SEATS.size() + " seats · §a" + standing + " standing§7 · " + seeded.size() + " seeded by us"
                + (waiting.isEmpty() ? "" : " · §ewaiting: §f" + String.join(", ", waiting))
                + " §8· §e/questnpc seed <run [all]|undo|list>";
    }

    public String list() {
        StringBuilder out = new StringBuilder("§6Island cast seats:");
        String group = "";
        for (Seat seat : SEATS) {
            if (!seat.group().equals(group)) {
                group = seat.group();
                out.append("\n§e").append(group.toUpperCase(Locale.ROOT)).append(" §8·");
            }
            out.append(" §f").append(seat.npcId()).append("§8@§7").append((int) seat.x()).append(",").append((int) seat.y())
                    .append(",").append((int) seat.z());
        }
        return out.toString();
    }

    private void save() {
        state.set("seeded", new ArrayList<>(seeded));
        try {
            de.aetherion.core.persist.AtomicYaml.save(state, file);
        } catch (IOException exception) {
            plugin.getLogger().warning("island-cast.yml: " + exception.getMessage());
        }
    }
}
