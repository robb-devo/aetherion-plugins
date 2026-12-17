package de.aetherion.bossengine.instance.deep;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.DungeonAccess;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What a boss of the Deep knows of its arena: the marks the room's template carries and the acts the run plays on
 * them (docs/dungeons/CONTRACTS.md, section 5). The run owns the arena's blocks, props and barriers; a director
 * only asks. Outside a run (a staff spawn somewhere else) there are no marks and every act does nothing, so a
 * director has to work without them.
 */
final class DeepArena {

    /** Health a dungeon boss gains per further player of the party, and what its blows gain. */
    static final double PARTY_HEALTH = 0.67;
    static final double PARTY_DAMAGE = 0.10;

    private final World world;
    private final Map<String, List<Location>> marks;

    private DeepArena(World world, Map<String, List<Location>> marks) {
        this.world = world;
        this.marks = marks;
    }

    static DeepArena of(World world) {
        Map<String, List<Location>> marks = Map.of();
        DungeonAccess runs = AetherServices.dungeons();
        if (runs != null && world != null) {
            try {
                Map<String, List<Location>> found = runs.arenaMarks(world);
                if (found != null) {
                    marks = found;
                }
            } catch (RuntimeException | LinkageError ignored) {
                // an older Dungeons plugin: no marks, the fight goes on without its arena
            }
        }
        return new DeepArena(world, marks);
    }

    /** True inside a run whose arena carries the boss's mark. */
    boolean real() {
        return !marks("boss").isEmpty();
    }

    List<Location> marks(String name) {
        List<Location> list = marks.get(name);
        return list == null ? List.of() : list;
    }

    Location mark(String name) {
        List<Location> list = marks(name);
        return list.isEmpty() ? null : list.get(0).clone();
    }

    /** Plays an act of the arena; the place it happened at, or null when it did not happen. */
    Location act(String act, int index) {
        DungeonAccess runs = AetherServices.dungeons();
        if (runs == null || world == null || !real()) {
            return null;
        }
        try {
            return runs.arenaAct(world, act, index);
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    /** Everybody the boss fights: in this world, alive, playing, not a shade. */
    List<Player> fighters() {
        List<Player> out = new ArrayList<>();
        if (world == null) {
            return out;
        }
        DungeonAccess runs = AetherServices.dungeons();
        for (Player player : world.getPlayers()) {
            if (player.isDead() || !player.isValid()
                    || (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE)) {
                continue;
            }
            try {
                if (runs != null && runs.shade(player)) {
                    continue;
                }
            } catch (RuntimeException | LinkageError ignored) {
                // no shades without the run
            }
            out.add(player);
        }
        return out;
    }

    /** The party's size the boss is sized for: the run's party, or who is here. */
    int partySize(Player caller) {
        DungeonAccess runs = AetherServices.dungeons();
        if (runs != null && caller != null) {
            try {
                int party = runs.runParty(caller).size();
                if (party > 0) {
                    return party;
                }
            } catch (RuntimeException | LinkageError ignored) {
                // counted below
            }
        }
        return Math.max(1, fighters().size());
    }
}
