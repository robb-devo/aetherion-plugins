package de.aetherion.core.command;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;
import de.aetherion.core.api.HudTop;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /aehud}: what the HUD manager holds for a player, and a staff preview of every slot.
 *
 * <ul>
 *   <li>{@code status [player]}: the bar on top, the cards under the compass, the focus element.</li>
 *   <li>{@code demo <boss|event|progress|detail|hint>... [player]}: sample bars of those kinds (the HUD manager
 *       sorts them like real ones).</li>
 *   <li>{@code focus <fell|catch|strike|rite> [player]}: ten seconds of a sample focus element under the
 *       crosshair.</li>
 *   <li>{@code clear [player]}: takes every sample away.</li>
 * </ul>
 */
public final class HudCommand implements TabExecutor {

    private enum Sample {
        BOSS(HudTop.Tier.BOSS, BarChrome.Family.BOSS, BarChrome.Icon.SKULL,
                "§cOld Clanger §8• §f420§8/§f600", 0.7f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_20),
        EVENT(HudTop.Tier.EVENT, BarChrome.Family.EVENT, BarChrome.Icon.WHEAT,
                "§6Golden Harvest §8· §fevery golden crop pays double §8· §72:41", 0.8f, BossBar.Color.YELLOW,
                BossBar.Overlay.PROGRESS),
        PROGRESS(HudTop.Tier.PROGRESS, BarChrome.Family.QUEST, BarChrome.Icon.AXE,
                "§eMorningbell §8· §fFell the marked tree by the pond §8· §e↗ §712m", 0.4f, BossBar.Color.YELLOW,
                BossBar.Overlay.PROGRESS),
        DETAIL(HudTop.Tier.DETAIL, BarChrome.Family.PHASE, null,
                "§6II · Korona §8· §7the sun climbs to its noon", 0.55f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS),
        HINT(HudTop.Tier.HINT, BarChrome.Family.HINT, BarChrome.Icon.HINT,
                "§7Hint §8• §fMiss Ledger §8• §e↗ §732m", 1f, BossBar.Color.PINK, BossBar.Overlay.PROGRESS);

        final HudTop.Tier tier;
        final BarChrome.Family family;
        final BarChrome.Icon icon;
        final String title;
        final float progress;
        final BossBar.Color color;
        final BossBar.Overlay overlay;

        Sample(HudTop.Tier tier, BarChrome.Family family, BarChrome.Icon icon, String title, float progress,
               BossBar.Color color, BossBar.Overlay overlay) {
            this.tier = tier;
            this.family = family;
            this.icon = icon;
            this.title = title;
            this.progress = progress;
            this.color = color;
            this.overlay = overlay;
        }
    }

    private final Plugin plugin;
    private final Map<UUID, Map<Sample, BossBar>> samples = new HashMap<>();
    private final Map<UUID, BukkitTask> focusTasks = new HashMap<>();

    public HudCommand(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "status" -> {
                Player target = target(sender, args, 1);
                if (target != null) {
                    status(sender, target);
                }
            }
            case "demo" -> {
                List<Sample> wanted = new ArrayList<>();
                Player target = null;
                for (int i = 1; i < args.length; i++) {
                    Sample sample = sample(args[i]);
                    if (sample != null) {
                        wanted.add(sample);
                    } else {
                        target = Bukkit.getPlayerExact(args[i]);
                    }
                }
                if (target == null) {
                    target = sender instanceof Player p ? p : null;
                }
                if (target == null || wanted.isEmpty()) {
                    sender.sendMessage("§7/aehud demo <boss|event|progress|detail|hint>... [player]");
                    return true;
                }
                demo(target, wanted);
                sender.sendMessage("§aHUD sample for " + target.getName() + ": " + wanted);
            }
            case "focus" -> {
                Player target = target(sender, args, 2);
                if (target != null && args.length > 1) {
                    focus(target, args[1].toLowerCase(Locale.ROOT));
                    sender.sendMessage("§aFocus sample '" + args[1] + "' for " + target.getName() + " (10 s)");
                }
            }
            case "clear" -> {
                Player target = target(sender, args, 1);
                if (target != null) {
                    clear(target);
                    sender.sendMessage("§aHUD samples cleared for " + target.getName());
                }
            }
            default -> sender.sendMessage("§7/aehud status|demo|focus|clear [player]");
        }
        return true;
    }

    private static Player target(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            Player named = Bukkit.getPlayerExact(args[index]);
            if (named == null) {
                sender.sendMessage("§cNot online: " + args[index]);
            }
            return named;
        }
        if (sender instanceof Player player) {
            return player;
        }
        sender.sendMessage("§cName a player.");
        return null;
    }

    private static Sample sample(String raw) {
        try {
            return Sample.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void status(CommandSender sender, Player target) {
        sender.sendMessage("§6HUD §8· §f" + target.getName() + " §8· §7top: " + (HudTop.busy(target) ? "§ataken" : "§8free"));
        for (HudTop.Card card : HudTop.cards(target, 8)) {
            sender.sendMessage("§8  card §7" + card.tier() + " §8· §f"
                    + LegacyComponentSerializer.legacySection().serialize(card.text()));
        }
        HudFocus.Focus focus = HudFocus.current(target);
        sender.sendMessage("§8  focus §7" + (focus == null ? "-" : focus.owner() + " " + focus.label()));
    }

    private void demo(Player target, List<Sample> wanted) {
        Map<Sample, BossBar> mine = samples.computeIfAbsent(target.getUniqueId(), id -> new EnumMap<>(Sample.class));
        for (Sample sample : wanted) {
            BossBar bar = mine.computeIfAbsent(sample, s -> BossBar.bossBar(
                    LegacyComponentSerializer.legacySection().deserialize(BarChrome.legacy(s.family, s.icon, s.title)),
                    s.progress, s.color, s.overlay));
            HudTop.show(target, bar, sample.tier);
        }
    }

    private void clear(Player target) {
        Map<Sample, BossBar> mine = samples.remove(target.getUniqueId());
        if (mine != null) {
            for (BossBar bar : mine.values()) {
                HudTop.hide(target, bar);
            }
        }
        BukkitTask task = focusTasks.remove(target.getUniqueId());
        if (task != null) {
            task.cancel();
        }
        HudFocus.clear(target, "aehud");
    }

    /** Ten seconds of a sample element, moving like the real one. */
    private void focus(Player target, String kind) {
        BukkitTask old = focusTasks.remove(target.getUniqueId());
        if (old != null) {
            old.cancel();
        }
        int[] t = {0};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int tick = t[0]++;
            if (tick >= 200 || !target.isOnline()) {
                HudFocus.clear(target, "aehud");
                BukkitTask self = focusTasks.remove(target.getUniqueId());
                if (self != null) {
                    self.cancel();
                }
                return;
            }
            HudFocus.show(target, sampleFocus(kind, tick));
        }, 0L, 1L);
        focusTasks.put(target.getUniqueId(), task);
    }

    private static HudFocus.Focus sampleFocus(String kind, int tick) {
        switch (kind) {
            case "catch" -> {
                int span = 20;
                int pos = tick % (2 * span);
                int marker = pos <= span ? pos : 2 * span - pos;
                boolean hot = marker >= 8 && marker < 13;
                return HudFocus.Focus.track("aehud", BarChrome.Icon.PAW, hot ? "§e✦ Now" : "§dHold it", 21, 8, 5,
                                marker, hot ? HudFocus.Tint.HOT : HudFocus.Tint.MAGIC)
                        .time(1.0 - (tick % 36) / 36.0, HudFocus.Tint.MAGIC);
            }
            case "strike" -> {
                int span = 20;
                int pos = tick % (2 * span);
                int marker = pos <= span ? pos : 2 * span - pos;
                boolean hot = marker >= 6 && marker < 12;
                return HudFocus.Focus.track("aehud", BarChrome.Icon.BOBBER,
                                "§bFishing  " + (marker == 9 ? "§6NOW" : hot ? "§eREEL" : "§7hit green") + "  §e✦3",
                                21, 6, 6, marker, hot ? HudFocus.Tint.HOT : HudFocus.Tint.READY)
                        .best(9, 1);
            }
            case "rite" -> {
                double left = 1.0 - (tick % 160) / 160.0;
                return HudFocus.Focus.bar("aehud", BarChrome.Icon.MILL,
                        "§6§lMilling · " + (int) Math.ceil(left * 8) + "s", left, HudFocus.Tint.READY);
            }
            default -> {
                int hits = Math.min(5, (tick / 30) % 6);
                boolean glow = (tick / 15) % 3 == 0;
                return HudFocus.Focus.bar("aehud", BarChrome.Icon.AXE,
                        "§2Fell  §f" + hits + "§8/§75 §8· " + (glow ? "§6✦ hit the glowing spot: counts twice"
                                : "§7keep hitting the trunk"), hits / 5.0,
                        glow ? HudFocus.Tint.READY : HudFocus.Tint.GOOD).notches(5);
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("status", "demo", "focus", "clear");
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("demo")) {
            return List.of("boss", "event", "progress", "detail", "hint");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("focus")) {
            return List.of("fell", "catch", "strike", "rite");
        }
        return null;
    }
}
