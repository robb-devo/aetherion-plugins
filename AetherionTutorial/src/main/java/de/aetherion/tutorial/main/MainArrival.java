package de.aetherion.tutorial.main;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CharacterTransport;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.HubAccess;
import de.aetherion.core.api.ProgressAccess;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.TutorialStore;
import de.aetherion.tutorial.Txt;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The main world's side of the ferry.
 * <ul>
 *     <li>Whoever steps off it (store says {@code graduating}) sees the cog sail into Anker Harbour and lands in the
 *     capital ({@link FerryArrival}): a purse and one clear next step. The harbour's own orientation counts as done
 *     and stamped (the isle filed it before casting off); Quests' Miss Ledger, a few steps ahead, sends them on.</li>
 *     <li>Whoever turns up here while still in the middle of the island is taken back to it.</li>
 *     <li>{@code /tutorial}: the ferry back to the island, as one is. The character comes along and no lesson
 *     runs: the island is simply open (a free visit).</li>
 *     <li>{@code /tutorial replay}: the lessons once more, from the first bell. The character stays here,
 *     untouched; on the island one starts with empty pockets.</li>
 * </ul>
 */
public final class MainArrival implements Listener {

    private final TutorialPlugin plugin;
    private final Map<UUID, Long> asked = new ConcurrentHashMap<>();
    /** Tries to send a newcomer back to the island that did not take them off this server: {count, time of the last}. */
    private final Map<UUID, long[]> missed = new ConcurrentHashMap<>();

    public MainArrival(TutorialPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, "BungeeCord");
    }

    /**
     * A graduate comes down where the ferry film begins, over the bay (2026-12-02, Robb: "man spawnt kurz auf der
     * Capital, dann kommt die Cutscene, dann spawnt man erneut ... zuerst die Cutscene, dann ein einziger Spawn").
     * The capital is where the film ends, the one landing.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSpawnLocation(org.spigotmc.event.player.PlayerSpawnLocationEvent event) {
        FerryArrival ferry = plugin.ferry();
        if (ferry == null || !ferry.enabled()) {
            return;
        }
        try {
            if (plugin.store().load(event.getPlayer().getUniqueId()).state != TutorialStore.State.GRADUATING) {
                return;
            }
            Location shot = ferry.openingShot(event.getSpawnLocation().getWorld());
            if (shot != null) {
                event.setSpawnLocation(shot);
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("[Ferry] could not put " + event.getPlayer().getName() + " down at the bay: " + ex);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.store().load(player.getUniqueId()).state == TutorialStore.State.GRADUATING) {
            // before the Hub's own first-join hint ("FIND EGON") goes out: Egon's welcome is behind this player
            quietHarbourHint(player);
            FerryArrival ferry = plugin.ferry();
            if (ferry != null && ferry.enabled()) {
                // the film starts at once, inside its white, so the first picture is the bay and not the capital;
                // it holds the white until the character from the isle is here, and ends on the capital spawn
                arrive(player, ferry);
                return;
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> look(player, 0), 30L);
    }

    /** The ferry film from the join on; the welcome once it has landed the player on the capital spawn. */
    private void arrive(Player player, FerryArrival ferry) {
        UUID id = player.getUniqueId();
        ferry.play(player, () -> {
            CharacterTransport transport = transport();
            return transport == null || !(transport.isArriving(id) || transport.isHeld(id));
        }, () -> {
            if (!player.isOnline()) {
                return;
            }
            plugin.store().forget(id);
            TutorialStore.Entry entry = plugin.store().load(id);
            if (entry.state == TutorialStore.State.GRADUATING) {
                welcome(player, entry);
            }
            plugin.store().forget(id);
        });
    }

    /**
     * AetherionHub greets whoever joins the main world for the first time with "FIND EGON". A graduate of the isle
     * has that lesson filed already; the hint is marked as shown (reflection: Hub is not a dependency of this
     * plugin, and without it nothing is lost).
     */
    private void quietHarbourHint(Player player) {
        try {
            org.bukkit.plugin.Plugin hub = Bukkit.getPluginManager().getPlugin("AetherionHub");
            if (hub == null || !hub.isEnabled()) {
                return;
            }
            Object service = hub.getClass().getMethod("getHub").invoke(hub);
            if (service != null) {
                service.getClass().getMethod("markHintShown", UUID.class).invoke(service, player.getUniqueId());
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            plugin.getLogger().fine("Could not quiet the harbour hint: " + ex);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        asked.remove(event.getPlayer().getUniqueId());
    }

    private void look(Player player, int tries) {
        if (!player.isOnline()) {
            return;
        }
        UUID id = player.getUniqueId();
        CharacterTransport transport = transport();
        if (transport != null && (transport.isArriving(id) || transport.isHeld(id)) && tries < 40) {
            // the character is still on its way in (or already on its way out): wait for it
            Bukkit.getScheduler().runTaskLater(plugin, () -> look(player, tries + 1), 10L);
            return;
        }
        TutorialStore.Entry entry = plugin.store().load(id);
        switch (entry.state) {
            case GRADUATING -> {
                // the ferry sails in first (the same cog that left Morningbell), then the welcome card
                FerryArrival ferry = plugin.ferry();
                if (ferry != null) {
                    ferry.play(player, () -> welcome(player, entry));
                } else {
                    welcome(player, entry);
                }
            }
            case IN_PROGRESS -> {
                if (entry.guest) {
                    // a visit that was dropped half-way: it simply ends
                    entry.state = TutorialStore.State.DONE;
                    entry.guest = false;
                    plugin.store().save(id, entry);
                } else if (player.isOp() || player.hasPermission(de.aetherion.tutorial.TutorialPlugin.ADMIN)) {
                    // 2026-12-03 (Robb, wiped, testing Lullveins: "wenn ICH einen command eingebe, dann soll der mich
                    // machen lassen"): staff are never sent back to the island; their lesson waits until they go
                    Spoken.line(player, Txt.t(player, "§8✦ §7Your Morningbell is unfinished, but staff are never sent back. §f/morningbell done §7files it.",
                            "§8✦ §7Dein Morningbell ist offen, aber Staff wird nie zurückgeschickt. §f/morningbell done §7trägt es als erledigt ein."));
                } else if (!givenUp(id)) {
                    // every time, as long as the island takes them: only a crossing that did not happen counts
                    Spoken.line(player, Txt.t(player, "§e✦ §7Your first morning on §fMorningbell §7is not over yet. Taking you back to the island…",
                            "§e✦ §7Dein erster Morgen auf §fMorningbell §7ist noch nicht vorbei. Es geht zurück auf die Insel…"));
                    plugin.toIsle(player, "");
                    // still here a while later: the island is closed. They may look around; the lobby takes
                    // them back to it another day
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (player.isOnline() && plugin.store().load(id).state == TutorialStore.State.IN_PROGRESS) {
                            long now = System.currentTimeMillis();
                            missed.compute(id, (k, old) -> old == null || now - old[1] > 600_000L
                                    ? new long[] {1L, now} : new long[] {old[0] + 1L, now});
                            Spoken.line(player, Txt.t(player, "§e✦ §7The island is closed for the moment. Look around here if you like: §fPlay §7in the lobby takes you back to finish your first morning once it is open again.",
                                    "§e✦ §7Die Insel ist gerade geschlossen. Schau dich hier ruhig um: §fSpielen §7in der Lobby bringt dich zurück zu deinem ersten Morgen, sobald sie wieder offen ist."));
                            plugin.store().forget(id);
                        }
                    }, 320L);
                }
            }
            default -> {
            }
        }
        plugin.store().forget(id);
    }

    /** Two crossings back to the island failed within ten minutes: it is closed, the newcomer may stay a while. */
    private boolean givenUp(UUID id) {
        long[] seen = missed.get(id);
        return seen != null && seen[0] >= 2L && System.currentTimeMillis() - seen[1] < 600_000L;
    }

    private static CharacterTransport transport() {
        AetherionCore core = AetherionCore.get();
        return core == null || core.router() == null ? null : core.router().transport();
    }

    // ------------------------------------------------------------------ off the ferry

    /**
     * Staff ({@code /morningbell done} on the main world): this player arrives as a graduate right where they stand,
     * without the film: purse, teleports and the welcome card, as off the ferry.
     */
    public void graduateHere(Player player) {
        UUID id = player.getUniqueId();
        plugin.store().forget(id);
        welcome(player, plugin.store().load(id));
        plugin.store().forget(id);
    }

    private void welcome(Player player, TutorialStore.Entry entry) {
        UUID id = player.getUniqueId();
        // first the paperwork, so a hiccup below can never pay twice
        entry.state = TutorialStore.State.DONE;
        entry.completedOnce = true;
        entry.guest = false;
        if (entry.finished <= 0L) {
            entry.finished = System.currentTimeMillis();
        }
        plugin.store().save(id, entry);
        missed.remove(id);

        List<String> opened = new ArrayList<>();
        HubAccess hub = AetherServices.hub();
        if (hub != null) {
            for (String spawn : plugin.getConfig().getStringList("main.spawns")) {
                if (spawn == null || spawn.isBlank()) {
                    continue;
                }
                try {
                    if (hub.unlock(player, spawn.trim().toLowerCase(java.util.Locale.ROOT))) {
                        opened.add(pretty(spawn));
                    }
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("Could not open the teleport '" + spawn + "' for " + player.getName() + ": " + ex);
                }
            }
        }
        ProgressAccess progress = AetherServices.progress();
        if (progress != null) {
            if (!opened.isEmpty()) {
                progress.unlockSilent(player, "SPAWN_UNLOCKER");
            }
            progress.refreshManager(player);
        }
        int purse = Math.max(0, plugin.getConfig().getInt("main.purse", 300));
        CoinAccess coins = AetherServices.coins();
        if (coins != null && purse > 0) {
            coins.add(player, purse);
        }

        List<String> lines = new ArrayList<>();
        List<ItemStack> icons = new ArrayList<>();
        if (purse > 0 && coins != null) {
            lines.add("§6+" + purse + " Coins");
            icons.add(new ItemStack(Material.GOLD_NUGGET));
        }
        if (!opened.isEmpty()) {
            lines.add(Txt.t(player, "§dTeleports: §f", "§dTeleports: §f") + String.join("§7, §f", opened));
            icons.add(new ItemStack(Material.ENDER_PEARL));
        }
        islandLevels(player, lines);
        lines.add(Txt.t(player, "§7Everything you learnt on the island works here too.",
                "§7Alles, was du auf der Insel gelernt hast, gilt auch hier."));
        icons.add(new ItemStack(Material.WRITABLE_BOOK));
        // first fifteen minutes (2026-11-29): the film ends in the capital, Miss Ledger stands a few steps ahead
        String next = Txt.t(player, "Next: Miss Ledger, right in front of you",
                "Als Nächstes: Miss Ledger, gleich vor dir");
        String summary = "§6✦ §fLullvane§8: §7"
                + (purse > 0 && coins != null ? "+" + purse + " Coins" : "")
                + (opened.isEmpty() ? "" : Txt.t(player, ", teleports: ", ", Teleports: ") + String.join(", ", opened));
        boolean shown = false;
        try {
            shown = de.aetherion.quests.api.Cards.big(player, Txt.t(player, "YOU MADE IT ACROSS", "DU BIST DRÜBEN"),
                    Txt.t(player, "Lullvane · the capital", "Lullvane · die Hauptstadt"), lines, icons, next, "§6", summary);
        } catch (LinkageError | RuntimeException ignored) {
            // Quests is not here: the title below says it
        }
        if (!shown) {
            HudStage.title(player, Title.title(Component.text("LULLVANE", NamedTextColor.GOLD, TextDecoration.BOLD),
                    Txt.legacy(Txt.t(player, "§7the mainland", "§7das Festland")),
                    Title.Times.times(Duration.ofMillis(600), Duration.ofMillis(2600), Duration.ofMillis(700))));
            Spoken.line(player, summary);
            Spoken.line(player, "§7" + next);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, SoundCategory.PLAYERS, 0.6f, 1.1f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.35f, 1.2f);
        plugin.getLogger().info("[Morningbell] " + player.getName() + " arrived from the island (" + (entry.seconds / 60L)
                + " min, " + (entry.skipped ? "short way" : "all lessons") + ").");
    }

    /**
     * What the island's levels opened, said once here (Morningbell v2, 2026-12-13): on the island a level is only its
     * banner and sound, no card (see SkillService.quiet), so the welcome names the level and what came with it.
     */
    private static void islandLevels(Player player, List<String> lines) {
        try {
            de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
            if (items == null || items.getSkills() == null) {
                return;
            }
            int level = items.getSkills().accountLevel(player);
            if (level <= 1) {
                return;
            }
            lines.add(Txt.t(player, "§6Level " + level + " §7from the island", "§6Level " + level + " §7von der Insel"));
            if (level >= 3) {
                lines.add(Txt.t(player, "§b✚ World pace: you walk faster", "§b✚ Weltschritt: Du läufst schneller"));
            }
            if (level >= de.aetherion.items.listener.AutoPickupListener.UNLOCK_LEVEL) {
                lines.add(Txt.t(player, "§b✚ Auto pickup: drops fly to you", "§b✚ Auto-Pickup: Drops fliegen zu dir"));
            }
            int bonus = de.aetherion.items.skill.AetherionLevel.milestoneStatBonus(level);
            if (bonus > 0) {
                lines.add(Txt.t(player, "§a+" + bonus + " Damage §8· §c+" + bonus + " Health",
                        "§a+" + bonus + " Schaden §8· §c+" + bonus + " Leben"));
            }
        } catch (LinkageError | RuntimeException ignored) {
            // Items is not here: the card says the rest
        }
    }

    private static String pretty(String id) {
        String text = id.trim().replace('_', ' ');
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    // ------------------------------------------------------------------ back to the island

    /**
     * {@code /tutorial} on the main world: the ferry back to Morningbell, as one is. The character crosses with
     * the player; on the island no lesson runs for them, it is simply open (the isle decides that from the ledger).
     */
    public void visit(Player player) {
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = asked.get(id);
        if (last != null && now - last < 8000L) {
            return;
        }
        asked.put(id, now);
        CharacterTransport transport = transport();
        if (transport != null && (transport.isHeld(id) || transport.isArriving(id))) {
            return;
        }
        TutorialStore.Entry entry = plugin.store().load(id);
        if (entry.state == TutorialStore.State.IN_PROGRESS && entry.guest) {
            // a replay that was never finished: it ends here, this crossing is a plain visit
            entry.state = TutorialStore.State.DONE;
            entry.guest = false;
            plugin.store().save(id, entry);
        }
        plugin.store().forget(id);
        if (!plugin.toIsle(player, Txt.t(player, "§e✦ §7The ferry to §fMorningbell§7…", "§e✦ §7Die Fähre nach §fMorningbell§7…"))) {
            Spoken.line(player, Txt.t(player, "§7The ferry to Morningbell is not sailing right now. Try again later.",
                    "§7Die Fähre nach Morningbell fährt gerade nicht. Versuch es später noch mal."));
            return;
        }
        Spoken.line(player, Txt.t(player, "§8The lessons once more, with empty pockets: §7/tutorial replay",
                "§8Die Lektionen noch einmal, mit leeren Taschen: §7/tutorial replay"));
    }

    /** {@code /tutorial replay} on the main world: walk the lessons again, without the character. */
    public void replay(Player player) {
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long last = asked.get(id);
        if (last != null && now - last < 8000L) {
            return;
        }
        asked.put(id, now);
        CharacterTransport transport = transport();
        if (transport != null && (transport.isHeld(id) || transport.isArriving(id))) {
            return;
        }
        TutorialStore.Entry entry = plugin.store().load(id);
        if (entry.state == TutorialStore.State.IN_PROGRESS && !entry.guest) {
            plugin.toIsle(player, "");
            return;
        }
        entry.state = TutorialStore.State.IN_PROGRESS;
        entry.guest = true;
        entry.step = "";
        entry.name = player.getName();
        entry.started = now;
        entry.seconds = 0L;
        entry.flags.clear();
        plugin.store().save(id, entry);
        Spoken.line(player, Txt.t(player, "§e✦ §7The lessons of §fMorningbell§7, once more. Your character stays here, untouched: on the island you start with empty pockets.",
                "§e✦ §7Die Lektionen von §fMorningbell§7, noch einmal. Dein Charakter bleibt unangetastet hier: Auf der Insel startest du mit leeren Taschen."));
        if (!connect(player, plugin.isleServer())) {
            revoke(player, id);
            return;
        }
        // still here after a while: the island is closed, the ticket is void
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                revoke(player, id);
            }
        }, 200L);
    }

    private void revoke(Player player, UUID id) {
        TutorialStore.Entry entry = plugin.store().load(id);
        if (entry.state == TutorialStore.State.IN_PROGRESS && entry.guest) {
            entry.state = TutorialStore.State.DONE;
            entry.guest = false;
            plugin.store().save(id, entry);
            Spoken.line(player, Txt.t(player, "§7The ferry to Morningbell is not sailing right now. Try again later.",
                    "§7Die Fähre nach Morningbell fährt gerade nicht. Versuch es später noch mal."));
        }
        plugin.store().forget(id);
    }

    /** A plain proxy connect: the character is packed by the normal quit and waits here. */
    private boolean connect(Player player, String server) {
        try {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            java.io.DataOutputStream out = new java.io.DataOutputStream(bytes);
            out.writeUTF("Connect");
            out.writeUTF(server);
            player.sendPluginMessage(plugin, "BungeeCord", bytes.toByteArray());
            return true;
        } catch (java.io.IOException | RuntimeException ex) {
            plugin.getLogger().warning("Could not walk " + player.getName() + " to " + server + ": " + ex);
            return false;
        }
    }
}
