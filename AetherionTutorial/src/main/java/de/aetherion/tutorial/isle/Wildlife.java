package de.aetherion.tutorial.isle;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.PetAccess;
import de.aetherion.tutorial.TutorialPlugin;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * The few wild pets that belong to the island: rabbits on the Downs, squirrels in Burr's wood, a frog at the
 * stream, a fox at the wood's edge, an owl at the Old Watch. They are not left to the random wild spawner (which
 * is switched off for this world): each lives at a spot the world's builder named, keeps near it, and comes back
 * a while after somebody caught it. Whoever has learnt to make a Catch Sphere may catch them.
 *
 * <p>The spots are the marks whose name begins with {@code wild_}: {@code wild_<species>} or
 * {@code wild_<species>_<number>}; the mark's radius is how far the pet strays.
 */
final class Wildlife {

    private static final String PREFIX = "wild_";

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final Map<String, Object> out = new HashMap<>();
    private final Map<String, Long> goneAt = new HashMap<>();
    private boolean quiet;

    Wildlife(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    /** Every ten seconds: whoever is missing and due comes back, as long as somebody is near enough to see it. */
    void tend() {
        PetAccess pets = AetherServices.pets();
        if (pets == null || !plugin.getConfig().getBoolean("isle.wild-pets", true)) {
            return;
        }
        if (!quiet) {
            try {
                pets.quietWorld(isle.world().getName());
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Could not quiet the wild pet spawner on the island: " + ex);
            }
            quiet = true;
        }
        if (isle.world().getPlayers().isEmpty()) {
            return;
        }
        long now = Bukkit.getCurrentTick();
        long back = 20L * Math.max(10, plugin.getConfig().getInt("isle.wild-pet-return-seconds", 45));
        for (String key : isle.marks().keys()) {
            if (!key.startsWith(PREFIX)) {
                continue;
            }
            Object handle = out.get(key);
            try {
                if (handle != null && pets.wildAlive(handle)) {
                    continue;
                }
                if (handle != null) {
                    // caught, or its chunk went to sleep: it returns after a while
                    out.remove(key);
                    goneAt.put(key, now);
                    continue;
                }
                Long gone = goneAt.get(key);
                if (gone != null && now - gone < back) {
                    continue;
                }
                Location at = isle.marks().at(isle.world(), key);
                if (at == null || !at.isChunkLoaded() || !somebodyNear(at, 56.0)) {
                    continue;
                }
                Object pet = pets.spawnWild(at, species(key), "COMMON", null, false,
                        Math.max(2.0, isle.marks().radius(key, 4.0)));
                if (pet != null) {
                    out.put(key, pet);
                    goneAt.remove(key);
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Wild pet at '" + key + "' could not be tended: " + ex);
                out.remove(key);
                goneAt.put(key, now);
            }
        }
    }

    private boolean somebodyNear(Location at, double reach) {
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= reach * reach) {
                return true;
            }
        }
        return false;
    }

    /** {@code wild_farm_rabbit_2} is a farm_rabbit. */
    private static String species(String key) {
        String name = key.substring(PREFIX.length());
        int cut = name.lastIndexOf('_');
        if (cut > 0 && cut < name.length() - 1 && name.substring(cut + 1).chars().allMatch(Character::isDigit)) {
            name = name.substring(0, cut);
        }
        return name;
    }

    void clear() {
        PetAccess pets = AetherServices.pets();
        if (pets != null) {
            for (Object handle : out.values()) {
                try {
                    pets.removeWild(handle);
                } catch (RuntimeException ignored) {
                    // already gone
                }
            }
        }
        out.clear();
        goneAt.clear();
    }
}
