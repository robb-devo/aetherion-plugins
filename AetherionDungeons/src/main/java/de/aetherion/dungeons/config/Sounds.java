package de.aetherion.dungeons.config;

import de.aetherion.core.api.Vfx;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Deep's sounds by event name ({@code sounds.<event>: [id, volume, pitch]} in config.yml). Recorded sounds
 * only, through {@link Vfx#own}: until the Deep has its own recordings each event names a stand-in that exists.
 */
public final class Sounds {

    private record Cue(String id, float volume, float pitch) {
    }

    private final Map<String, Cue> cues = new HashMap<>();

    public Sounds(Tune tune) {
        var section = tune.section("sounds");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            List<?> row = section.getList(key);
            if (row == null || row.isEmpty()) {
                continue;
            }
            String id = String.valueOf(row.get(0));
            float volume = row.size() > 1 && row.get(1) instanceof Number n ? n.floatValue() : 1f;
            float pitch = row.size() > 2 && row.get(2) instanceof Number n ? n.floatValue() : 1f;
            if (!id.isBlank()) {
                cues.put(key, new Cue(id, volume, pitch));
            }
        }
    }

    /** Everyone near the spot hears it. */
    public void at(Location at, String event) {
        Cue cue = cues.get(event);
        if (cue != null && at != null && at.getWorld() != null) {
            Vfx.own(at, cue.id(), cue.volume(), cue.pitch());
        }
    }

    /** Only this player hears it. */
    public void to(Player player, String event) {
        Cue cue = cues.get(event);
        if (cue != null && player != null && player.isOnline()) {
            Vfx.own(player, cue.id(), cue.volume(), cue.pitch());
        }
    }

    /** The ids in use, for the check against the pack's list. */
    public Map<String, String> ids() {
        Map<String, String> out = new HashMap<>();
        cues.forEach((event, cue) -> out.put(event, cue.id()));
        return out;
    }
}
