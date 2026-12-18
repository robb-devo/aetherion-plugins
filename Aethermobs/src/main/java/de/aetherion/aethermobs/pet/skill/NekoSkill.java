package de.aetherion.aethermobs.pet.skill;

import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.pet.ActivePetManager;
import de.aetherion.aethermobs.pet.NekoBond;
import de.aetherion.aethermobs.pet.PetEntity;
import de.aetherion.aethermobs.pet.PetInstance;
import de.aetherion.core.AetherEntities;
import de.aetherion.core.AetherKeys;
import de.aetherion.core.api.Vfx;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What Neko does besides her aura (2026-12-18, Robb: "dass Neko auch irgendwie angreifen kann, jetzt nicht super
 * stark ... und vielleicht noch irgendwie einen coolen Skill").
 *
 * <ul>
 *   <li><b>Pounce</b>: every 15 seconds she leaps at what her owner is fighting (the foe they last hit, or a foe
 *   close by that has them as its target) and swipes it: a small hit, 2 plus 0.03 per pet level.</li>
 *   <li><b>Nine Lives</b>: once every ten minutes a hit from a foe that would kill her owner leaves them at 30 % of
 *   their health instead. Like Second Chance, never against a fall, the void or a kill command (falls stay
 *   vanilla), and not where saves are switched off ({@code NO_SET_SAVE}). Second Chance goes first when it is
 *   ready (AetherionItems registers its listener before ours).</li>
 * </ul>
 * Effects are our own (Vfx), sounds are recorded game sounds.
 */
public final class NekoSkill implements Listener {

    private static final long POUNCE_EVERY = 300L; // once every 15 s (Robb 2026-12-18: every 2 s was too much)
    private static final long FIGHT_MEMORY = 200L;
    private static final double REACH = 8.0;
    private static final double NEAR = 5.0;
    private static final long NINE_LIVES_MS = 10L * 60L * 1000L;
    private static final double NINE_LIVES_HEALTH = 0.30d;

    private static final Color GREEN = Color.fromRGB(198, 220, 74);
    private static final Color MOON = Color.fromRGB(185, 245, 143);
    private static final Color VIOLET = Color.fromRGB(122, 86, 210);
    private static final TextColor NOTE = TextColor.color(0xC6DC4A);

    private record Fight(UUID target, long at) {
    }

    private final AetherMobs plugin;
    private final org.bukkit.NamespacedKey livesKey;
    private final Map<UUID, Fight> fights = new ConcurrentHashMap<>();
    private final Map<UUID, Long> pounceReady = new ConcurrentHashMap<>();
    private BukkitTask task;

    public NekoSkill(AetherMobs plugin) {
        this.plugin = plugin;
        this.livesKey = new org.bukkit.NamespacedKey(plugin, "neko_nine_lives");
    }

    public void start() {
        stop();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        fights.clear();
        pounceReady.clear();
    }

    private long now() {
        return plugin.getServer().getCurrentTick();
    }

    /** Her owner's active Neko, spawned, or null. */
    private PetEntity neko(Player player) {
        ActivePetManager active = plugin.getActivePetManager();
        if (active == null || player == null) {
            return null;
        }
        PetEntity pet = active.getActivePet(player);
        if (pet == null || !pet.isSpawned() || !NekoBond.is(pet.getPetInstance())) {
            return null;
        }
        return pet;
    }

    /* ---------------------------------------------------------------- pounce */

    /** Remember what the owner fights. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOwnerHit(EntityDamageByEntityEvent event) {
        if (de.aetherion.items.combat.ScriptedHits.isActive()) {
            return;
        }
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (!(damager instanceof Player player) || !(event.getEntity() instanceof LivingEntity victim)
                || !foe(victim) || neko(player) == null) {
            return;
        }
        fights.put(player.getUniqueId(), new Fight(victim.getUniqueId(), now()));
    }

    private void tick() {
        long now = now();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.isDead()) {
                continue;
            }
            PetEntity pet = neko(player);
            if (pet == null || now < pounceReady.getOrDefault(player.getUniqueId(), 0L)) {
                continue;
            }
            LivingEntity target = target(player, pet, now);
            if (target == null) {
                continue;
            }
            pounceReady.put(player.getUniqueId(), now + POUNCE_EVERY);
            pounce(player, pet, target);
        }
    }

    private LivingEntity target(Player player, PetEntity pet, long now) {
        Location origin = pet.getEntity().getLocation();
        Fight fight = fights.get(player.getUniqueId());
        if (fight != null && now - fight.at() <= FIGHT_MEMORY) {
            Entity entity = plugin.getServer().getEntity(fight.target());
            if (entity instanceof LivingEntity living && living.isValid() && !living.isDead()
                    && living.getWorld().equals(origin.getWorld())
                    && living.getLocation().distanceSquared(origin) <= REACH * REACH) {
                return living;
            }
            fights.remove(player.getUniqueId());
        }
        LivingEntity best = null;
        double bestDist = NEAR * NEAR;
        for (Entity nearby : player.getNearbyEntities(NEAR, 3.0, NEAR)) {
            if (!(nearby instanceof Mob mob) || !mob.isValid() || mob.isDead() || mob.getTarget() != player
                    || !foe(mob)) {
                continue;
            }
            double d = mob.getLocation().distanceSquared(player.getLocation());
            if (d < bestDist) {
                bestDist = d;
                best = mob;
            }
        }
        return best;
    }

    private void pounce(Player player, PetEntity pet, LivingEntity target) {
        PetInstance instance = pet.getPetInstance();
        Location from = pet.getEntity().getLocation();
        Location at = target.getLocation();
        Vector back = from.toVector().subtract(at.toVector()).setY(0.0);
        if (back.lengthSquared() < 0.01) {
            back = new Vector(0.0, 0.0, 1.0);
        }
        back.normalize().multiply(Math.min(1.1, Math.max(0.6, target.getWidth() * 0.5 + 0.5)));
        Location landing = at.clone().add(back);
        landing.setY(at.getY());
        landing.setDirection(at.toVector().subtract(landing.toVector()));
        pet.nudge(landing);
        pet.cheer();

        Location eye = target.getLocation().add(0.0, Math.min(1.2, target.getHeight() * 0.6), 0.0);
        eye.setDirection(back.clone().multiply(-1.0));
        Vfx.slash(eye, GREEN, 0.9, 35f);
        Vfx.motes(eye, MOON, 3, 0.25, new Vector(0.0, 0.03, 0.0), 12);
        target.getWorld().playSound(eye, Sound.ENTITY_CAT_HISS, SoundCategory.NEUTRAL, 0.35f, 1.5f);
        target.getWorld().playSound(eye, Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.35f, 1.7f);

        double damage = 2.0 + 0.03 * Math.max(1, instance.getLevel());
        de.aetherion.items.combat.ScriptedHits.run(() -> target.damage(damage, player));
    }

    private static boolean foe(LivingEntity living) {
        if (living instanceof Player || living instanceof ArmorStand || living instanceof Villager
                || living.isDead() || !living.isValid()) {
            return false;
        }
        if (living instanceof Enemy || living instanceof Boss || AetherEntities.isBoss(living)
                || AetherEntities.isBossMinion(living) || AetherEntities.isDungeonMob(living)) {
            return true;
        }
        return living instanceof Mob mob && mob.getTarget() instanceof Player;
    }

    /* ---------------------------------------------------------------- nine lives */

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethalHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player) || de.aetherion.items.combat.ScriptedHits.isActive()) {
            return;
        }
        if (player.getHealth() - event.getFinalDamage() > 0.05d) {
            return;
        }
        PetEntity pet = neko(player);
        if (pet == null) {
            return;
        }
        Byte blocked = player.getPersistentDataContainer().get(AetherKeys.NO_SET_SAVE, PersistentDataType.BYTE);
        if (blocked != null && blocked == (byte) 1) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        Long last = player.getPersistentDataContainer().get(livesKey, PersistentDataType.LONG);
        if (last != null && nowMs - last < NINE_LIVES_MS) {
            return;
        }
        player.getPersistentDataContainer().set(livesKey, PersistentDataType.LONG, nowMs);

        event.setCancelled(true);
        event.setDamage(0.0d);
        double keep = Math.max(1.0d, maxHealth(player) * NINE_LIVES_HEALTH);
        var items = de.aetherion.items.AetherionItems.getInstance();
        if (items != null && items.getHealthListener() != null) {
            items.getHealthListener().setHealthTo(player, keep);
        } else {
            player.setHealth(Math.min(keep, player.getHealth() + keep));
        }

        Location centre = player.getLocation().add(0.0, 0.1, 0.0);
        Vfx.ring(centre, MOON, 1.6, 18);
        Vfx.burst(player.getLocation().add(0.0, 1.0, 0.0), VIOLET, 1.2, 14);
        Vfx.motes(player.getLocation().add(0.0, 1.0, 0.0), MOON, 9, 0.6, new Vector(0.0, 0.06, 0.0), 26);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_CAT_PURREOW, SoundCategory.NEUTRAL, 0.8f, 1.1f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS,
                0.7f, 1.4f);
        pet.cheer();

        boolean german = de.aetherion.core.api.AetherServices.german(player);
        Component title = Component.text("Nine Lives", NOTE);
        List<Component> rows = List.of(Component.text(
                german ? "Neko hat dich aufgefangen. Wieder bereit in 10 min."
                        : "Neko caught you. Ready again in 10 min.",
                NamedTextColor.GRAY));
        if (!de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.PAW, title, NOTE,
                rows, 70)) {
            de.aetherion.core.api.ActionBarLane.show(player, title, 50);
        }
    }

    private static double maxHealth(Player player) {
        var items = de.aetherion.items.AetherionItems.getInstance();
        if (items != null && items.getHealthListener() != null) {
            return items.getHealthListener().maxHealth(player);
        }
        var attribute = player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
        return attribute == null ? 20.0d : attribute.getValue();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        fights.remove(event.getPlayer().getUniqueId());
        pounceReady.remove(event.getPlayer().getUniqueId());
    }
}
