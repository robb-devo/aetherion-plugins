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
 * The wild pets that belong to the island: rabbits on the Downs, squirrels in Burr's wood, a frog at the stream,
 * a fox at the wood's edge, an owl at the Old Watch. They are not left to the random wild spawner (which is
 * switched off for this world): each spot the world's builder named keeps {@code isle.wild-pets-per-spot} of its
 * kind near it (two since 2026-11-29, Robb: "with several players there are far too few"), and a caught one is
 * back after {@code isle.wild-pet-return-seconds} (20). Whoever has learnt to make a Catch Sphere may catch them;
 * the catching lesson itself puts out its own rabbit for each player.
 *
 * <p>The spots are the marks whose name begins with {@code wild_}: {@code wild_<species>} or
 * {@code wild_<species>_<number>}; the mark's radius is how far the pets stray.
 *
 * <p>Areas (Robb, 2026-12-01: "Burr's whole first forest one area with a fixed count") are the marks whose name
 * begins with {@code wilds_}: the mark's radius is the area, its {@code count} how many pets live in it and its
 * {@code kinds} which ones (comma separated, in turn). Each one appears somewhere on open ground in the area and
 * wanders a good part of it, so a wood feels inhabited, not a few pets standing on two spots.
 */
final class Wildlife {

    private static final String PREFIX = "wild_";
    private static final String AREA = "wilds_";
    /** Ground a pet of an area may appear on (never a log, a leaf, a roof or water). */
    private static final java.util.Set<org.bukkit.Material> GROUND = java.util.EnumSet.of(
            org.bukkit.Material.GRASS_BLOCK, org.bukkit.Material.DIRT, org.bukkit.Material.COARSE_DIRT,
            org.bukkit.Material.PODZOL, org.bukkit.Material.MOSS_BLOCK, org.bukkit.Material.ROOTED_DIRT,
            org.bukkit.Material.DIRT_PATH, org.bukkit.Material.SAND, org.bukkit.Material.GRAVEL);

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
                // on the island a sphere that catches nothing rolls back (Robb: nobody should be stuck after a miss)
                pets.returnMisses(isle.world().getName());
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Could not quiet the wild pet spawner on the island: " + ex);
            }
            quiet = true;
        }
        if (isle.world().getPlayers().isEmpty()) {
            return;
        }
        long now = Bukkit.getCurrentTick();
        long back = 20L * Math.max(5, plugin.getConfig().getInt("isle.wild-pet-return-seconds", 20));
        int perSpot = Math.max(1, Math.min(4, plugin.getConfig().getInt("isle.wild-pets-per-spot", 2)));
        for (String key : isle.marks().keys()) {
            if (key.startsWith(AREA)) {
                int count = Math.max(1, Math.min(16, isle.marks().number(key, "count", 6)));
                for (int i = 0; i < count; i++) {
                    tendArea(pets, key, i, now, back);
                }
                continue;
            }
            if (!key.startsWith(PREFIX)) {
                continue;
            }
            for (int i = 0; i < perSpot; i++) {
                tend(pets, key, i, now, back);
            }
        }
    }

    /** One pet of an area: still out, or due back somewhere on open ground in it. */
    private void tendArea(PetAccess pets, String key, int index, long now, long back) {
        String slot = key + "#" + index;
        Object handle = out.get(slot);
        try {
            if (handle != null && pets.wildAlive(handle)) {
                return;
            }
            if (handle != null) {
                out.remove(slot);
                goneAt.put(slot, now);
                return;
            }
            Long gone = goneAt.get(slot);
            if (gone != null && now - gone < back) {
                return;
            }
            Location centre = isle.marks().at(isle.world(), key);
            double reach = Math.max(6.0, isle.marks().radius(key, 16.0));
            if (centre == null || !centre.isChunkLoaded() || !somebodyNear(centre, 56.0 + reach)) {
                return;
            }
            Location at = openGround(centre, reach);
            if (at == null) {
                return;
            }
            String[] kinds = kinds(key);
            Object pet = pets.spawnWild(at, kinds[index % kinds.length], "COMMON", null, false, Math.max(5.0, reach * 0.4));
            if (pet != null) {
                out.put(slot, pet);
                goneAt.remove(slot);
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Wild pet at '" + slot + "' could not be tended: " + ex);
            out.remove(slot);
            goneAt.put(slot, now);
        }
    }

    /** A random spot of open natural ground in the area, about the height of its middle; null after a few tries. */
    private static Location openGround(Location centre, double reach) {
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = random.nextDouble(Math.PI * 2.0);
            double distance = reach * Math.sqrt(random.nextDouble());
            Location near = centre.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
            if (!near.isChunkLoaded()) {
                continue;
            }
            org.bukkit.block.Block top = near.getWorld().getHighestBlockAt(near.getBlockX(), near.getBlockZ(),
                    org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (!GROUND.contains(top.getType()) || Math.abs(top.getY() + 1 - centre.getY()) > 10.0
                    || !top.getRelative(0, 1, 0).isPassable() || !top.getRelative(0, 2, 0).isPassable()
                    || top.getRelative(0, 1, 0).isLiquid()) {
                continue;
            }
            return top.getLocation().add(0.5, 1.0, 0.5);
        }
        return null;
    }

    /** The kinds of an area, in turn ({@code "squirrel,deer,fox"}); a rabbit when the mark names none. */
    private String[] kinds(String key) {
        String text = isle.marks().text(key, "kinds");
        if (text == null || text.isBlank()) {
            return new String[] {"rabbit"};
        }
        String[] kinds = java.util.Arrays.stream(text.split(","))
                .map(String::trim).filter(k -> !k.isEmpty()).toArray(String[]::new);
        return kinds.length == 0 ? new String[] {"rabbit"} : kinds;
    }

    private void tend(PetAccess pets, String key, int index, long now, long back) {
        String slot = key + "#" + index;
        Object handle = out.get(slot);
        try {
            if (handle != null && pets.wildAlive(handle)) {
                return;
            }
            if (handle != null) {
                // caught, or its chunk went to sleep: it returns after a while
                out.remove(slot);
                goneAt.put(slot, now);
                return;
            }
            Long gone = goneAt.get(slot);
            if (gone != null && now - gone < back) {
                return;
            }
            Location at = isle.marks().at(isle.world(), key);
            if (at == null || !at.isChunkLoaded() || !somebodyNear(at, 56.0)) {
                return;
            }
            double roam = Math.max(2.0, isle.marks().radius(key, 4.0));
            if (index > 0) {
                // the second of a spot starts a little off the first, on the same ground
                double angle = index * 2.4;
                Location near = at.clone().add(Math.cos(angle) * roam * 0.5, 0, Math.sin(angle) * roam * 0.5);
                Location ground = near.getWorld().getHighestBlockAt(near).getLocation().add(0.5, 1.0, 0.5);
                if (Math.abs(ground.getY() - at.getY()) <= 2.0 && near.isChunkLoaded()) {
                    at = ground;
                }
            }
            Object pet = pets.spawnWild(at, species(key), "COMMON", null, false, roam);
            if (pet != null) {
                out.put(slot, pet);
                goneAt.remove(slot);
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Wild pet at '" + slot + "' could not be tended: " + ex);
            out.remove(slot);
            goneAt.put(slot, now);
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
