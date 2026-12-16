package de.aetherion.dungeons.run.hud;

import de.aetherion.dungeons.run.RunProgress;
import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.plan.RunPlan;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Set;

/**
 * The run map as a strip of tiles: one character per room along the spine, each branch right behind the room it
 * hangs on between the branch marks. The characters come from config.yml {@code map} (plain ones now, pack
 * glyphs later).
 */
public final class RunMap {

    /** The characters of the strip. */
    public record Glyphs(String unknown, String current, String cleared, String warden, String boss, String exit,
                         String branchOpen, String branchClose, String secret) {

        public static Glyphs of(ConfigurationSection section) {
            return new Glyphs(section.getString("unknown", "?"), section.getString("current", "?"),
                    section.getString("cleared", "?"), section.getString("warden", "?"),
                    section.getString("boss", "?"), section.getString("exit", "?"),
                    section.getString("branch-open", ""), section.getString("branch-close", ""),
                    section.getString("secret", ""));
        }
    }

    private RunMap() {
    }

    /**
     * The strip. {@code current} is the room the reader stands in (-1 for a corridor); {@code secrets} names the
     * rooms that still hide a secret, shown only to a reader with the Chest Sight (null for none).
     */
    public static String render(RunPlan plan, RunProgress progress, int current, Set<Integer> secrets, Glyphs glyphs) {
        StringBuilder out = new StringBuilder();
        for (PlacedRoom room : plan.rooms) {
            if (!room.role.spine()) {
                continue;
            }
            out.append(tile(room, progress, current, secrets, glyphs));
            for (Link link : plan.from(room.index)) {
                PlacedRoom branch = plan.rooms.get(link.to());
                if (branch.role == Role.BRANCH) {
                    out.append(glyphs.branchOpen()).append(tile(branch, progress, current, secrets, glyphs))
                            .append(glyphs.branchClose());
                }
            }
        }
        return out.toString();
    }

    private static String tile(PlacedRoom room, RunProgress progress, int current, Set<Integer> secrets,
                               Glyphs glyphs) {
        String tile;
        if (room.index == current) {
            tile = glyphs.current();
        } else if (progress.cleared(room.index)) {
            tile = glyphs.cleared();
        } else {
            tile = switch (room.role) {
                case WARDEN -> glyphs.warden();
                case BOSS -> glyphs.boss();
                case EXIT -> glyphs.exit();
                default -> glyphs.unknown();
            };
        }
        if (secrets != null && secrets.contains(room.index)) {
            tile += glyphs.secret();
        }
        return tile;
    }
}
