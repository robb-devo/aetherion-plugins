package de.aetherion.core.exile;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.ItemFactoryAccess;
import de.aetherion.core.api.Stash;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who paid for an Exile boss that is up now (summoning rules, 2026-12-10): a vial is spent only when its boss really
 * wakes, and a boss that leaves without falling (abandoned: nobody near and no damage for minutes, or sent away by
 * its site) gives the payer the key back. The same rule the Borderlands rite has had since 2026-12-09
 * ({@code BorderlandsRiteService.bossLeft}), here for the Exile's keys: the five vials and the Aetherion Summons.
 *
 * <p>The sites record the payer when the boss is up ({@link #paid}); BossEngine reports the end of every boss
 * ({@link #fell} when it was beaten, {@link #left} when it went without being beaten). A payer who is offline when
 * the boss leaves gets the key at the next join on this server. The ledger lives in memory: a restart in the middle
 * of a fight loses the key, as before.
 */
public final class ExileSummons implements Listener {

    /** What was paid for one boss: by whom, and which key ({@code "summons"} for an Aetherion Summons). */
    public record Paid(UUID payer, String key, long at) {
    }

    /** The key id of an Aetherion Summons (Items id on the stack). */
    public static final String SUMMONS = "summons";

    private static final Map<String, Paid> PAID = new ConcurrentHashMap<>();
    private static final Map<UUID, List<String>> OWED = new ConcurrentHashMap<>();
    /** The plugin this listener runs under, for its one delayed hand-over at join. */
    private static org.bukkit.plugin.Plugin owner;

    /**
     * The boss of this BossEngine template is up and {@code payer} paid {@code key} for it (an {@link ExileVials}
     * boss id or {@link #SUMMONS}). A story wake pays nothing and records nothing.
     */
    public static void paid(String template, Player payer, String key) {
        if (template == null || payer == null || key == null || key.isBlank()) {
            return;
        }
        PAID.put(template.toLowerCase(Locale.ROOT), new Paid(payer.getUniqueId(), key, System.currentTimeMillis()));
    }

    /** Who paid for this boss, or null (nothing recorded, a story wake). */
    public static Paid payment(String template) {
        return template == null ? null : PAID.get(template.toLowerCase(Locale.ROOT));
    }

    /** The boss was beaten: the key is spent for good. */
    public static void fell(String template) {
        if (template != null) {
            PAID.remove(template.toLowerCase(Locale.ROOT));
        }
    }

    /** The boss went without being beaten: the payer gets the key back (now, or at the next join). */
    public static void left(String template) {
        if (template == null) {
            return;
        }
        Paid paid = PAID.remove(template.toLowerCase(Locale.ROOT));
        if (paid == null) {
            return;
        }
        Player payer = Bukkit.getPlayer(paid.payer());
        if (payer != null && payer.isOnline()) {
            giveBack(payer, paid.key());
        } else {
            OWED.computeIfAbsent(paid.payer(), id -> new ArrayList<>()).add(paid.key());
        }
        Bukkit.getLogger().info("[Exile] " + template + " left without falling: its key (" + paid.key() + ") goes back to "
                + (payer != null ? payer.getName() : paid.payer() + " at the next join") + ".");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        List<String> owed = OWED.remove(event.getPlayer().getUniqueId());
        if (owed == null) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(owner, () -> {
            for (String key : owed) {
                giveBack(player, key);
            }
        }, 60L);
    }

    private static void giveBack(Player player, String key) {
        if (player == null || !player.isOnline()) {
            return;
        }
        boolean german = AetherServices.german(player);
        ItemStack item;
        String name;
        TextColor colour;
        if (SUMMONS.equals(key)) {
            ItemFactoryAccess items = AetherServices.items();
            item = items == null ? null : items.create("aetherion_summons");
            name = "Aetherion Summons";
            colour = TextColor.color(0x9646DC);
        } else {
            ExileVials.Vial vial = ExileVials.byBoss(key);
            item = vial == null ? null : ExileVials.create(vial, 1, german);
            name = vial == null ? key : (german ? "Phiole · " + vial.nameDe() : "Vial · " + vial.nameEn());
            colour = vial == null ? NamedTextColor.GRAY : TextColor.color(vial.tint().asRGB());
        }
        if (item == null) {
            Bukkit.getLogger().warning("[Exile] could not hand " + player.getName() + " their " + key + " back");
            return;
        }
        Stash.overflow(player, player.getInventory().addItem(item).values());
        Component title = Component.text(name, colour);
        Component row = Component.text(german ? "Der Boss ist gegangen. Du hast sie zurück." : "The boss left. It is back with you.",
                NamedTextColor.GRAY);
        if (!HudNotes.show(player, BarChrome.Icon.SIGIL, title, colour, List.of(row), 120)) {
            ActionBarLane.show(player, title.append(Component.text(" · ")).append(row), 80, 5);
        }
        player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, SoundCategory.PLAYERS, 0.8f, 0.8f);
    }

    /** Forgets everything (tests, plugin disable). */
    public static void clear() {
        PAID.clear();
        OWED.clear();
    }

    public ExileSummons(org.bukkit.plugin.Plugin owner) {
        ExileSummons.owner = owner;
    }
}
