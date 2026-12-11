package de.aetherion.bossengine.api;

import de.aetherion.bossengine.BossEngine;
import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.model.LeashAction;
import de.aetherion.bossengine.model.SpawnCondition;
import de.aetherion.core.api.BossSpawnAccess;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

/**
 * Registers BossEngine on {@link de.aetherion.core.api.AetherServices} for soft dependents.
 */
public final class BossSpawnAccessImpl implements BossSpawnAccess {

    private final BossEngine plugin;

    public BossSpawnAccessImpl(BossEngine plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean spawn(String templateId, Location location, Player initiator) {
        BossEngineAPI api = BossEngine.getAPI();
        if (api == null || location == null) {
            return false;
        }
        String id = templateId == null || templateId.isBlank() ? "dungeon_sentinel" : templateId;
        Optional<BossInstance> result = api.spawn(id, location, SpawnCause.API, initiator);
        return result.isPresent();
    }

    @Override
    public boolean spawnSandbox(String templateId, Location location, Player initiator) {
        if (plugin.getBossManager() == null || location == null || location.getWorld() == null) {
            return false;
        }
        String id = templateId == null || templateId.isBlank() ? "dungeon_sentinel" : templateId;
        // High instance cap so live world bosses don't block arena testing.
        SpawnCondition override = new SpawnCondition(64, 80.0, LeashAction.TELEPORT);
        return plugin.getBossManager()
                .spawn(id, location, SpawnCause.API, initiator, null, override)
                .isPresent();
    }

    @Override
    public void despawnInWorld(World world) {
        BossEngineAPI api = BossEngine.getAPI();
        if (api == null || world == null) {
            return;
        }
        // Active fights plus encounters that still hold their spawn slot without a body (body removed or
        // unloaded): a dungeon recycle used to miss those, so the next run's boss hit max-instances.
        java.util.Set<BossInstance> all = new java.util.LinkedHashSet<>(api.getActiveBosses());
        if (plugin.getBossManager() != null) {
            all.addAll(plugin.getBossManager().getOccupying());
        }
        for (BossInstance instance : new ArrayList<>(all)) {
            if (instance == null) {
                continue;
            }
            boolean here = false;
            Entity entity = instance.getEntity();
            if (entity != null && world.equals(entity.getWorld())) {
                here = true;
            }
            if (!here) {
                Location spawn = instance.getSpawnLocation();
                if (spawn != null && world.equals(spawn.getWorld())) {
                    here = true;
                }
            }
            if (!here) {
                continue;
            }
            UUID id = instance.getInstanceId();
            if (id != null) {
                api.despawn(id);
            }
        }
    }

    /**
     * Doors from the exile island into bosses that keep their own world. Helios runs its normal party entry
     * ({@code /helios enter}); the Last Seed takes the player to the site's arrival point. Nothing is created
     * here: a missing world answers {@code not-built} so staff see it.
     */
    @Override
    public Runnable prelude(String templateId, Location at, int ticks) {
        return de.aetherion.bossengine.instance.rite.RitePrelude.start(plugin, templateId, at, ticks);
    }

    @Override
    public org.bukkit.inventory.ItemStack piece(String key) {
        return de.aetherion.bossengine.body.BossBlocks.has(key) ? de.aetherion.bossengine.body.BossBlocks.item(key) : null;
    }

    @Override
    public boolean dress(org.bukkit.entity.LivingEntity mob, String bodyId) {
        return de.aetherion.bossengine.body.Wardrobe.dress(plugin, mob, bodyId);
    }

    @Override
    public boolean hasBody(String bodyId) {
        return de.aetherion.bossengine.body.BossBodies.has(bodyId);
    }

    @Override
    public org.bukkit.inventory.ItemStack bodyPart(String bodyId, String part) {
        return de.aetherion.bossengine.body.BossBodies.part(bodyId, part);
    }

    @Override
    public boolean wearsBody(org.bukkit.entity.Entity mob) {
        return de.aetherion.bossengine.body.BossBody.unseen(mob);
    }

    @Override
    public void burst(org.bukkit.entity.LivingEntity mob) {
        de.aetherion.bossengine.body.Wardrobe.burst(mob);
    }

    @Override
    public void undress(org.bukkit.entity.LivingEntity mob) {
        de.aetherion.bossengine.body.Wardrobe.undress(mob);
    }

    @Override
    public String wardrobe() {
        return de.aetherion.bossengine.body.Wardrobe.stats();
    }

    @Override
    public String enterArena(Player player, String arena) {
        if (player == null || arena == null) {
            return "unsupported";
        }
        switch (arena.toLowerCase(java.util.Locale.ROOT)) {
            case "helios", "helios_requiem" -> {
                de.aetherion.bossengine.helios.HeliosModule helios = plugin.helios();
                return helios == null ? "disabled" : helios.enter(player);
            }
            case "world_eater", "nihil", "unbroken", "last_seed" -> {
                de.aetherion.bossengine.instance.worldeater.WorldEaterSite site =
                        de.aetherion.bossengine.instance.worldeater.WorldEaterSite.get();
                if (site == null) {
                    return "disabled";
                }
                if (site.world() == null || !site.built()) {
                    return "not-built";
                }
                Location arrival = site.arrival();
                if (arrival == null) {
                    return "not-built";
                }
                player.teleport(arrival);
                return "ok";
            }
            default -> {
                return "unsupported";
            }
        }
    }

    /**
     * A latecomer at a site whose fight already runs. Seraphine: her stage hangs over the theatre and only the
     * people near the music box were hauled up when it rose; now whoever winds the box later is hauled up too, by
     * the same golden threads, onto the ring of seats round her stage. The Hollow Sun's crater and the Last Seed
     * need no help (walk in); Helios keeps its own instances.
     */
    @Override
    public String join(Player player, String templateId) {
        if (player == null || templateId == null || plugin.getBossManager() == null) {
            return "unsupported";
        }
        if (!"hanging_saint".equalsIgnoreCase(templateId)) {
            return "unsupported";
        }
        for (BossInstance instance : plugin.getBossManager().getByTemplate(templateId)) {
            if (instance.isCinematicDying()) {
                continue;
            }
            Location centre = instance.getSaintStageCenter();
            if (centre == null || centre.getWorld() == null) {
                return "wait";
            }
            if (player.getWorld() != centre.getWorld()) {
                return "none";
            }
            double angle = Math.PI + java.util.concurrent.ThreadLocalRandom.current().nextDouble(-1.4, 1.4);
            Location to = centre.clone().add(Math.sin(angle) * 10, 0.1, Math.cos(angle) * 10);
            to.setDirection(centre.toVector().subtract(to.toVector()).setY(0));
            player.teleport(to);
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING,
                    40, 0, false, false, false));
            player.playSound(to, org.bukkit.Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 0.6f);
            player.playSound(to, org.bukkit.Sound.BLOCK_TRIPWIRE_ATTACH, 1f, 0.5f);
            return "ok";
        }
        return "none";
    }

    /**
     * Same test as the spawn cap: an encounter holds its slot while it is ALIVE, also in the seconds its body is
     * gone (chunk unload, a removal the manager is still replacing). Asking only for a living body said "not awake"
     * while {@link #spawn} refused for the held slot, and the exile ritual told the player to ask staff.
     */
    @Override
    public boolean alive(String templateId) {
        if (plugin.getBossManager() == null || templateId == null) {
            return false;
        }
        return !plugin.getBossManager().getByTemplate(templateId).isEmpty();
    }

    @Override
    public void tagCompactHearths(Entity entity) {
        if (entity == null || plugin.getKeys() == null) {
            return;
        }
        plugin.getKeys().tagCompactHearths(entity);
    }
}
