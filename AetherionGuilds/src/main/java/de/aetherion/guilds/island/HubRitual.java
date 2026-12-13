package de.aetherion.guilds.island;

import de.aetherion.core.api.HudStage;

import de.aetherion.guilds.structure.PlacedStructure;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The moment the first Workshop stands: the factory has a heart. A bell tolls three times, a beam of light
 * climbs out of the roof, sparks ring the yard, and the player is told — once, plainly — what the Hub does
 * from now on (a big screen card when Quests has them on, else a title and a few chat lines). About four
 * seconds, then the board over the Workshop lights up.
 */
public final class HubRitual {

    private final JavaPlugin plugin;

    public HubRitual(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void play(Player player, PlacedStructure hub) {
        World world = Bukkit.getWorld(hub.world());
        if (world == null) {
            return;
        }
        Location base = new Location(world, hub.centerX(), hub.y() + 1.0, hub.centerZ());
        Location top = new Location(world, hub.centerX(), hub.maxY() + 1.0, hub.centerZ());
        for (int i = 0; i < 3; i++) {
            int toll = i;
            later(i * 16L, () -> {
                world.playSound(top, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1.2f, 0.7f + toll * 0.1f);
                world.playSound(top, Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.6f, 0.8f);
            });
        }
        // the beam climbs for three seconds
        for (int t = 0; t < 60; t += 2) {
            int step = t;
            later(t, () -> {
                double height = Math.min(24.0, step * 0.45);
                for (double y = 0; y < height; y += 0.6) {
                    de.aetherion.core.api.Vfx.particle(world, Particle.END_ROD, top.getX(), top.getY() + y, top.getZ(), 1, 0.04, 0.0, 0.04, 0.0);
                }
                if (step % 10 == 0) {
                    ring(world, base, 3.5 + step / 20.0);
                }
            });
        }
        later(30L, () -> world.playSound(base, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1f, 1.2f));
        later(48L, () -> {
            de.aetherion.core.api.Vfx.puff(top, Particle.FIREWORK, 60, Math.max(1.5, 1.5), null);
            de.aetherion.core.api.Vfx.puff(top, Particle.TOTEM_OF_UNDYING, 40, Math.max(1.2, 1.2), null);
            world.playSound(top, Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.9f, 1.1f);
            if (!player.isOnline()) {
                return;
            }
            boolean german = de.aetherion.core.exile.Say.german(player);
            if (IslandUi.big(player, german ? "Insel-Meilenstein" : "Island milestone",
                    german ? "Dein Hub steht" : "Your Hub stands",
                    german ? java.util.List.of(
                            "§7An seinem §fLesepult§7:",
                            "§fNeue Teile §7freischalten, bezahlt mit Waren",
                            "§fProduktion §7— jede Maschine auf einen Blick",
                            "§fDein Bauwerkzeug§7, wenn du es weggelegt hast")
                            : java.util.List.of(
                            "§7At its §flectern§7:",
                            "§fNew parts §7to unlock, paid in goods",
                            "§fProduction §7— every machine at a glance",
                            "§fYour Build Tool§7, whenever you put it away"),
                    java.util.Arrays.asList(new org.bukkit.inventory.ItemStack(org.bukkit.Material.LECTERN),
                            new org.bukkit.inventory.ItemStack(org.bukkit.Material.SMITHING_TABLE),
                            new org.bukkit.inventory.ItemStack(org.bukkit.Material.BLAST_FURNACE),
                            new org.bukkit.inventory.ItemStack(org.bukkit.Material.NETHERITE_PICKAXE)),
                    german ? "§7Der Halter daneben hält es auch bereit." : "§7The rack outside holds your Build Tool too.",
                    "§6",
                    german ? "§6✦ §eDein Hub steht §8· §7neue Teile, Produktion und dein Bauwerkzeug am Lesepult"
                            : "§6✦ §eYour Hub stands §8· §7new parts, Production and your Build Tool at its lectern")) {
                return;
            }
            de.aetherion.core.api.HudStage.place(player, "§6§l✦ HUB FOUNDED", "§7new machines unlock at its lectern");
            player.sendMessage("");
            player.sendMessage("§6§l  ✦ Your Hub stands.");
            player.sendMessage("  §7At its §flectern§7:");
            player.sendMessage("  §f· Unlock §7— Mill, Depot, Splitter and more");
            player.sendMessage("  §f· Hub tier §7— bigger Hub, more to unlock");
            player.sendMessage("  §f· §6Coin Shortcuts §7— quarries and parts for coins");
            player.sendMessage("  §7Build everything with the §fBuild Tool§7, anywhere on your island.");
            player.sendMessage("");
        });
    }

    private static void ring(World world, Location center, double radius) {
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2 / 28;
            de.aetherion.core.api.Vfx.particle(world, Particle.WAX_OFF, center.getX() + Math.cos(a) * radius, center.getY() + 0.2,
                    center.getZ() + Math.sin(a) * radius, 1, 0, 0.05, 0, 0.0);
        }
    }

    private void later(long ticks, Runnable task) {
        Bukkit.getScheduler().runTaskLater(plugin, task, Math.max(1L, ticks));
    }
}
