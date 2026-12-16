package de.aetherion.dungeons.run.feature;

import de.aetherion.core.exile.Say;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An oath of the shrine (config.yml {@code shrine.oaths}): a gain and its price for the rest of the run. */
public record Oath(String id, String nameEn, String nameDe, String textEn, String textDe, Map<String, Double> effects) {

    public String name(Player player) {
        return Say.t(player, nameEn, nameDe);
    }

    public String text(Player player) {
        return Say.t(player, textEn, textDe);
    }

    public double effect(String key) {
        return effects.getOrDefault(key, 0.0);
    }

    public static List<Oath> all(ConfigurationSection oaths) {
        List<Oath> out = new ArrayList<>();
        if (oaths == null) {
            return out;
        }
        for (String id : oaths.getKeys(false)) {
            ConfigurationSection row = oaths.getConfigurationSection(id);
            if (row == null) {
                continue;
            }
            Map<String, Double> effects = new HashMap<>();
            ConfigurationSection section = row.getConfigurationSection("effects");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    effects.put(key, section.getDouble(key));
                }
            }
            out.add(new Oath(id, row.getString("name.en", id), row.getString("name.de", row.getString("name.en", id)),
                    row.getString("text.en", ""), row.getString("text.de", row.getString("text.en", "")),
                    Map.copyOf(effects)));
        }
        return out;
    }
}
