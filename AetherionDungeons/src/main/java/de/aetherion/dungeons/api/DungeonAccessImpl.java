package de.aetherion.dungeons.api;

import de.aetherion.core.api.DungeonAccess;
import de.aetherion.dungeons.AetherionDungeons;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.RunManager;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the gear side and the bosses ask the Deep (CONTRACTS.md section 2). */
public final class DungeonAccessImpl implements DungeonAccess {

    private final AetherionDungeons plugin;

    public DungeonAccessImpl(AetherionDungeons plugin) {
        this.plugin = plugin;
    }

    private Run run(Player player) {
        RunManager runs = plugin.runs();
        return runs == null || player == null ? null : runs.of(player);
    }

    private Run run(World world) {
        RunManager runs = plugin.runs();
        return runs == null ? null : runs.of(world);
    }

    /** The old Keeper was an item-placed NPC; the Keeper of the Undercroft stands where the hub puts him. */
    @Override
    public ItemStack dungeonKeeperAnchor() {
        return null;
    }

    /** The Dev Menu's floor buttons: a staff start of that floor ({@code bossOnly} has no meaning any more). */
    @Override
    public boolean startTest(Player player, boolean bossOnly, int floor) {
        return player != null && plugin.staffStart(player, floor);
    }

    @Override
    public boolean despawnKeeper(Entity entity) {
        return false;
    }

    @Override
    public void leaveInstance(Player player) {
        RunManager runs = plugin.runs();
        if (runs != null && player != null) {
            runs.leave(player, false);
        }
    }

    @Override
    public boolean inRun(Player player) {
        return run(player) != null;
    }

    @Override
    public int floor(Player player) {
        Run run = run(player);
        return run == null ? 0 : run.floor();
    }

    @Override
    public boolean shade(Player player) {
        Run run = run(player);
        return run != null && run.shade(player);
    }

    @Override
    public List<Player> runParty(Player player) {
        Run run = run(player);
        return run == null ? List.of() : List.copyOf(run.members());
    }

    @Override
    public boolean cleared(UUID player, int floor) {
        return plugin.deepRuns() != null && player != null && plugin.deepRuns().cleared(player, floor);
    }

    @Override
    public Map<String, List<Location>> arenaMarks(World world) {
        Run run = run(world);
        return run == null ? Map.of() : run.arena.marksInWorld();
    }

    @Override
    public Location arenaAct(World world, String act, int index) {
        Run run = run(world);
        return run == null || act == null ? null : run.arena.act(act, index);
    }

    @Override
    public Location safeFloor(Player player) {
        Run run = run(player);
        if (run == null) {
            return null;
        }
        Location at = run.safeFloor(player);
        player.setFallDistance(0f);
        player.teleport(at);
        return at;
    }
}
