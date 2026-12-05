package de.aetherion.pit.hub;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.npc.HubNpcService;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * What a player reads on the hub: the scrolls and name plaques, the join title and chat card, the Discord and
 * modpack books.
 *
 * <p>Round 5 (2026-11-28): three scrolls only, each with a fixed direction and a short text in a larger hand
 * (Aetherion at the bridge, the duck, the Sky Path's best times; the welcome scroll at the spawn was taken out the
 * same night); the owl, the chest and the outfitter get a small plaque. Where they stand comes from the config:
 * <pre>
 * scrolls:
 *   aetherion: {world: world, x: -3.5, y: 65.0, z: -5.4, yaw: -66.0}     # yaw = where the front looks
 *   duck: {...}
 * plaques:
 *   discord: {...}
 *   modpack: {...}
 *   shop: {...}
 * </pre>
 */
public final class HubGuide {

    private static final TextColor PURPLE = TextColor.color(0xB06CFF);
    private static final TextColor PINK = TextColor.color(0xF08CFF);
    private static final TextColor GREEN = TextColor.color(0x7EE07E);
    private static final TextColor BLUE = TextColor.color(0x8C9BFF);
    private static final TextColor GOLD = TextColor.color(0xFFC857);
    private static final TextColor TEAL = TextColor.color(0x4DD0E1);
    private static final TextColor SOFT = TextColor.color(0xC9C2D6);
    private static final int PLATE_BG = 0x50100A1C;
    private static final int BOARD_BG = 0x60100A1C;

    // ink on parchment
    private static final TextColor INK = TextColor.color(0x3A2715);
    private static final TextColor INK_SOFT = TextColor.color(0x5E4628);
    private static final TextColor INK_AETHER = TextColor.color(0x5E2B97);
    private static final TextColor INK_TEAL = TextColor.color(0x006A75);
    private static final TextColor INK_DUCK = TextColor.color(0xB06400);

    private final AetherionPit plugin;
    private final HubHolograms holograms;
    private final HubScrolls scrolls;

    public HubGuide(AetherionPit plugin) {
        this.plugin = plugin;
        this.holograms = new HubHolograms(plugin);
        this.scrolls = new HubScrolls(plugin);
    }

    public void start() {
        if (gates()) {
            // 2026-11-28 (Robb): no welcome scroll at the spawn any more. It said the same as the Aetherion scroll
            // at the bridge and the duck's own scroll, and confused right where people land.
            for (String id : new String[]{"aetherion", "duck"}) {
                Location at = location("scrolls." + id);
                if (at != null) {
                    scrolls.put(id, at, scroll(id, false), scroll(id, true));
                }
            }
            Location board = plugin.parkour() == null ? null : plugin.parkour().board();
            if (board != null) {
                scrolls.put("parkour", board, scroll("parkour", false), scroll("parkour", true));
            }
            plaque("discord", TextColor.color(0xC5CBFF), "Discord", "Discord", "Click the owl", "Klick die Eule");
            plaque("modpack", TextColor.color(0xB6F2B6), "Modpack & Shader", "Modpack & Shader", "Click the chest", "Klick die Truhe");
            plaque("shop", TextColor.color(0xFFE08A), "Outfitter", "Ausstatter", "Trails for feathers", "Spuren für Federn");
        } else {
            Location board = location("welcome-board");
            if (board != null) {
                holograms.put("welcome", board, 1.15f, 280, BOARD_BG, welcomeBoard(false), welcomeBoard(true));
            }
        }
    }

    private void plaque(String id, TextColor color, String nameEn, String nameDe, String hintEn, String hintDe) {
        Location at = location("plaques." + id);
        if (at == null) {
            return;
        }
        TextColor hint = TextColor.color(0xF2E6CF);
        scrolls.plaque(id, at, Component.text(nameEn, color, TextDecoration.BOLD), Component.text(nameDe, color, TextDecoration.BOLD),
                Component.text(hintEn, hint), Component.text(hintDe, hint));
    }

    public void stop() {
        holograms.removeAll();
        scrolls.removeAll();
    }

    public HubScrolls scrolls() {
        return scrolls;
    }

    /** The player chose another language: the hub's signs and scrolls show that copy now, not after a rejoin. */
    public void languageChanged(Player player) {
        if (player != null && player.isOnline()) {
            holograms.refresh(player);
            scrolls.refresh(player);
        }
    }

    // ------------------------------------------------------------------ what the scrolls say

    private static Component line(String text, TextColor color) {
        return Component.text(text, color);
    }

    private static Component key(String name, TextColor color, String rest) {
        return Component.text(name, color, TextDecoration.BOLD).append(Component.text(rest, INK_SOFT).decoration(TextDecoration.BOLD, false));
    }

    /** Everything written on the hub's scrolls, per id and language. Short: a scroll is read in passing. */
    public HubScrolls.Text scroll(String id, boolean de) {
        switch (id) {
            case "aetherion" -> {
                int online = plugin.hubNpcs().aetherionOnline();
                List<Component> l = new ArrayList<>();
                l.add(line(de ? "MMO: Inseln, Quests, Bosse" : "MMO: isles, quests, bosses", INK));
                if (online > 0) {
                    l.add(line(online + (de ? " Abenteurer unterwegs" : (online == 1 ? " adventurer out there" : " adventurers out there")),
                            INK_SOFT));
                }
                l.add(line(de ? "▸ Geh durch das Mondtor" : "▸ Walk into the moon gate", INK_AETHER));
                return new HubScrolls.Text(Component.text("Lullvane", INK_AETHER, TextDecoration.BOLD), l);
            }
            case "duck" -> {
                long n = plugin.portals() == null ? 0 : plugin.portals().quacks();
                return new HubScrolls.Text(Component.text(de ? "Die Ente" : "The Duck", INK_DUCK, TextDecoration.BOLD),
                        List.of(line(String.format(java.util.Locale.ROOT, de ? "%,d-mal gedrückt" : "squeezed %,d times", n), INK),
                                line(de ? "Wo sind meine Küken?" : "Where are my ducklings?", INK_SOFT),
                                line(de ? "▸ Drück sie" : "▸ Squeeze it", INK_DUCK)));
            }
            case "parkour" -> {
                List<Component> l = new ArrayList<>();
                l.add(line(de ? "Über Steine zur Windglocke" : "Over stones to the wind bell", INK));
                l.add(line(de ? "Start: die goldene Platte" : "Start: the golden plate", INK_SOFT));
                List<HubParkour.Best> best = plugin.parkour() == null ? List.of() : plugin.parkour().top(5);
                if (best.isEmpty()) {
                    l.add(line(de ? "Noch keine Bestzeit. Los!" : "No best time yet. Take it!", INK_TEAL));
                }
                for (int i = 0; i < best.size(); i++) {
                    HubParkour.Best b = best.get(i);
                    l.add(line((i + 1) + ". " + b.name() + "  " + HubParkour.format(b.millis()), i == 0 ? INK_TEAL : INK));
                }
                return new HubScrolls.Text(Component.text(de ? "Himmelspfad" : "Sky Path", INK_TEAL, TextDecoration.BOLD), l);
            }
            default -> {
                return new HubScrolls.Text(Component.text(de ? "Willkommen" : "Welcome", INK_AETHER, TextDecoration.BOLD),
                        List.of(key("Lullvane", INK_AETHER, de ? ": durch das Mondtor" : ": through the moon gate"),
                                line(de ? "geradeaus, über die Brücke" : "straight on, across the bridge", INK_SOFT),
                                line(de ? "Sieben Küken haben sich verlaufen ..." : "Seven ducklings got lost ...", INK_DUCK)));
            }
        }
    }

    public void refreshParkour() {
        scrolls.text("parkour", scroll("parkour", false), scroll("parkour", true));
    }

    public void refreshDuck() {
        if (gates()) {
            scrolls.text("duck", scroll("duck", false), scroll("duck", true));
        }
    }

    public void refreshAetherionPlate() {
        if (gates()) {
            scrolls.text("aetherion", scroll("aetherion", false), scroll("aetherion", true));
            return;
        }
        holograms.text("plate_aetherion", plate("aetherion", false), plate("aetherion", true));
    }

    // ------------------------------------------------------------------ the old lobby with station NPCs (npcs-enabled)

    private Component welcomeBoard(boolean de) {
        return Component.text()
                .append(HubGlyphs.glyph(HubGlyphs.EMBLEM_BIG)).append(Component.text("\n\n\n\n"))
                .append(gradient("LULLVANE", PURPLE, PINK).decorate(TextDecoration.BOLD)).append(nl())
                .append(Component.text(de ? "Der Hub - das Tor zum Netzwerk" : "The Hub - gate to the network",
                        NamedTextColor.WHITE)).append(nl())
                .append(Component.text("- - - - - - -", NamedTextColor.DARK_GRAY)).append(nl())
                .append(HubGlyphs.glyph(HubGlyphs.ISLAND)).append(Component.text(" Lullvane", PURPLE))
                .append(Component.text(de ? ": das MMO, lila NPC geradeaus" : ": the MMO, purple NPC ahead", SOFT))
                .build();
    }

    /** One plate per station NPC, just above the body (FancyNpcs shows no name tag). Nothing to do with gates. */
    public void placePlates() {
        if (gates()) {
            return;
        }
        for (HubNpcService.Station station : HubNpcService.STATIONS) {
            Location at = plugin.hubNpcs().locationOf(station.key());
            if (at == null) {
                continue;
            }
            at = at.clone().add(0, 2.2, 0);
            holograms.put("plate_" + station.key(), at, 0.85f, 220, PLATE_BG,
                    plate(station.key(), false), plate(station.key(), true));
        }
    }

    private boolean gates() {
        return plugin.portals() != null && plugin.portals().enabled();
    }

    private Component plate(String key, boolean de) {
        return switch (key) {
            case "aetherion" -> {
                int online = plugin.hubNpcs().aetherionOnline();
                String sub = online >= 0
                        ? (de ? "Das MMO - " : "The MMO - ") + online + " online"
                        : (de ? "Das MMO - Inseln, Quests, Bosse" : "The MMO - isles, quests, bosses");
                yield plate(HubGlyphs.ISLAND, gradient("LULLVANE", PURPLE, PINK), sub,
                        de ? "Klicken zum Reisen" : "Click to travel", PURPLE);
            }
            case "modpack" -> plate(HubGlyphs.CRAFT, Component.text("Modpack & Shader", GREEN),
                    de ? "In Arbeit, komplett optional" : "In the works, completely optional",
                    de ? "Klicken für die Links" : "Click for the links", GREEN);
            case "pit" -> plate(HubGlyphs.SWORD, Component.text(de ? "Himmelspfad" : "Sky Path", TEAL),
                    de ? "Jump and Run über den Wolken" : "Jump and run above the clouds",
                    de ? "Klicken zum Start" : "Click to go there", TEAL);
            case "discord" -> plate(HubGlyphs.DISCORD, Component.text("Discord", BLUE),
                    de ? "News, Hilfe & Bug-Reports" : "News, help & bug reports",
                    de ? "Klicken für die Einladung" : "Click for the invite", BLUE);
            default -> plate(HubGlyphs.SHOP, Component.text(de ? "Ausstatter" : "Outfitter", GOLD),
                    de ? "Spuren für Federn" : "Trails for feathers",
                    de ? "Am Stand beim Elfenhaus" : "At the stall by the elven house", GOLD);
        };
    }

    private static Component plate(String glyph, Component title, String sub, String action, TextColor accent) {
        return Component.text()
                .append(HubGlyphs.glyph(glyph)).append(Component.space())
                .append(title.decorate(TextDecoration.BOLD)).append(nl())
                .append(Component.text(sub, SOFT)).append(nl())
                .append(Component.text("> ", NamedTextColor.DARK_GRAY)).append(Component.text(action, accent))
                .build();
    }

    // ------------------------------------------------------------------ books (the owl's letter, the chest)

    public void discordBook(Player player) {
        boolean de = HubHolograms.german(player);
        String url = plugin.hubNpcs().resolveDiscordInvite();
        TextColor c = TextColor.color(0x3949AB);
        Component link = url == null || url.isBlank()
                ? Component.text(de ? "Die Einladung kommt bald." : "The invite is coming soon.", NamedTextColor.DARK_GRAY)
                : Component.text(de ? "▸ Beitreten" : "▸ Join now", c, TextDecoration.BOLD, TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.openUrl(url))
                        .hoverEvent(HoverEvent.showText(Component.text(url, NamedTextColor.GRAY)));
        Component page = Component.text()
                .append(Component.text("   ✦ DISCORD ✦", c, TextDecoration.BOLD)).append(nl())
                .append(Component.text("  ─────────", NamedTextColor.GRAY))
                .append(nl()).append(nl())
                .append(Component.text(de
                        ? "Neuigkeiten, Hilfe,\nBug-Reports und\nLeute zum Zocken:\nalles in unserem\nDiscord.\n\n"
                        : "News, help, bug\nreports and people\nto play with: it is\nall in our Discord.\n\n", NamedTextColor.BLACK))
                .append(Component.text("    ")).append(link).append(nl()).append(nl())
                .append(Component.text(de ? "Die Eule bringt dir\nden Brief jederzeit\nwieder." : "The owl brings you\nthe letter again\nany time.",
                        NamedTextColor.DARK_GRAY, TextDecoration.ITALIC))
                .build();
        player.openBook(net.kyori.adventure.inventory.Book.book(Component.text("Discord"), Component.text("Lullvane"), page));
    }

    public void modpackBook(Player player) {
        boolean de = HubHolograms.german(player);
        ConfigurationSection links = plugin.getConfig().getConfigurationSection("modpack");
        TextColor c = TextColor.color(0x2E7D32);
        TextComponent.Builder b = Component.text()
                .append(Component.text(de ? " ✦ TÜFTLERTRUHE ✦" : " ✦ TINKER'S CHEST ✦", c, TextDecoration.BOLD)).append(nl())
                .append(Component.text("  ─────────", NamedTextColor.GRAY))
                .append(nl()).append(nl())
                .append(Component.text(modpackOut(links)
                        ? (de ? "Das Lullvane-Modpack,\nkomplett optional:\nLullvane läuft auch mit\nnormalem Minecraft\n1.21.1.\n\n"
                              : "The Lullvane modpack,\ncompletely optional:\nLullvane runs on plain\nMinecraft 1.21.1 too.\n\n")
                        : (de ? "Das Lullvane-Modpack\nist noch in Arbeit.\n\nEs ist komplett\noptional: Lullvane\nläuft mit normalem\nMinecraft 1.21.1.\n\n"
                              : "The Lullvane modpack\nis still in the works.\n\nIt is completely\noptional: Lullvane\nruns on plain\nMinecraft 1.21.1.\n\n"),
                        NamedTextColor.BLACK));
        // no launcher any more (2026-11-29, as on the website): the pack's own pages once it is published
        String[][] keys = {{"modrinth", "Modrinth"}, {"curseforge", "CurseForge"},
                {"shader", de ? "Shader AetherionLight" : "AetherionLight shader"}};
        for (String[] k : keys) {
            String url = links == null ? "" : links.getString(k[0], "");
            if (url == null || url.isBlank()) {
                continue;
            }
            b.append(Component.text(" ▸ ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(k[1], c, TextDecoration.UNDERLINED).clickEvent(ClickEvent.openUrl(url))
                            .hoverEvent(HoverEvent.showText(Component.text(url, NamedTextColor.GRAY))))
                    .append(nl());
        }
        player.openBook(net.kyori.adventure.inventory.Book.book(Component.text("Modpack"), Component.text("Lullvane"), b.build()));
    }

    // ------------------------------------------------------------------ join + chat

    /**
     * Title, a swirl of petals and a short card of clickable destinations; somebody new also reads where to go
     * ({@link HubArrival} decides when: once the resource pack is in and the language is chosen, and it starts the
     * arrows to the moon gate and the dragon's greeting for them).
     */
    public void welcome(Player player, boolean newcomer) {
        boolean de = HubHolograms.german(player);
        HudStage.title(player, Title.title(
                gradient("LULLVANE", PURPLE, PINK).decorate(TextDecoration.BOLD),
                Component.text(de ? "Willkommen im Hub" : "Welcome to the Hub", NamedTextColor.WHITE),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2600), Duration.ofMillis(800))));
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.8f, 1.1f);
        if (gates()) {
            Location at = player.getLocation();
            Vfx.ring(at.clone().add(0, 0.1, 0), HubFx.AETHER_PINK, 1.7, 18);
            HubFx.petals(at.clone().add(0, 2.4, 0), 12, 1.3);
            HubFx.twinkle(at.clone().add(0, 1.2, 0), HubFx.PALE, 3, 0.8);
        }
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text(" ").append(HubGlyphs.glyph(HubGlyphs.EMBLEM)).append(Component.space())
                .append(gradient("Lullvane Hub", PURPLE, PINK).decorate(TextDecoration.BOLD))
                .append(Component.text(de ? "  das Tor zum Netzwerk" : "  gate to the network", NamedTextColor.GRAY)));
        player.sendMessage(Component.text(" ")
                .append(button(de ? "Lullvane spielen" : "Play Lullvane", PURPLE, "/aetherion",
                        de ? "Zum MMO: Inseln, Quests, Bosse" : "To the MMO: isles, quests, bosses"))
                .append(Component.space())
                .append(button(de ? "Himmelspfad" : "Sky Path", TEAL, "/pit path",
                        de ? "Jump and Run über den Wolken" : "Jump and run above the clouds"))
                .append(Component.space())
                .append(button("Modpack & Shader", GREEN, "/modpack",
                        de ? "Modpack: noch in Arbeit, komplett optional" : "Modpack: in the works, completely optional"))
                .append(Component.space())
                .append(button("Discord", BLUE, "/pit discord",
                        de ? "News, Hilfe und Bug-Reports" : "News, help and bug reports")));
        if (newcomer) {
            player.sendMessage(Component.text(de
                    ? (gates() ? " Neu hier? Folge den Pfeilen am Boden: Das Mondtor am Ende der Brücke bringt dich nach Lullvane."
                            : " Neu hier? Geh zum lila NPC geradeaus, dort beginnt dein Abenteuer.")
                    : (gates() ? " New here? Follow the arrows on the ground: the moon gate at the end of the bridge takes you to Lullvane."
                            : " New here? Walk to the purple NPC straight ahead, your adventure starts there."), SOFT));
        }
        player.sendMessage(Component.empty());
    }

    public void modpackCard(Player player) {
        boolean de = HubHolograms.german(player);
        ConfigurationSection links = plugin.getConfig().getConfigurationSection("modpack");
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text(" ").append(HubGlyphs.glyph(HubGlyphs.CRAFT)).append(Component.space())
                .append(Component.text("Modpack & Shader", GREEN, TextDecoration.BOLD)));
        boolean out = modpackOut(links);
        player.sendMessage(Component.text(out
                ? (de ? " Das Lullvane-Modpack, komplett optional: Lullvane läuft auch mit normalem Minecraft 1.21.1."
                      : " The Lullvane modpack, completely optional: Lullvane runs on plain Minecraft 1.21.1 too.")
                : (de ? " Das Lullvane-Modpack ist noch in Arbeit. Es ist komplett optional: Lullvane läuft mit normalem Minecraft 1.21.1."
                      : " The Lullvane modpack is still in the works. It is completely optional: Lullvane runs on plain Minecraft 1.21.1."),
                SOFT));
        if (out) {
            player.sendMessage(Component.text(" ")
                    .append(link("Modrinth", links, "modrinth", de)).append(Component.space())
                    .append(link("CurseForge", links, "curseforge", de)));
        }
        if (hasLink(links, "shader")) {
            player.sendMessage(Component.text(" Shader ", NamedTextColor.GRAY)
                    .append(Component.text("AetherionLight ", GOLD))
                    .append(link("Download", links, "shader", de)));
        }
        player.sendMessage(Component.empty());
    }

    /** {@code /pit path}: to the blossom arch where the Sky Path starts. */
    public void toSkyPath(Player player) {
        Location at = plugin.parkour() == null ? null : plugin.parkour().startSpot();
        boolean de = HubHolograms.german(player);
        if (at == null) {
            player.sendMessage(Component.text(de ? "Der Himmelspfad ist gerade geschlossen." : "The Sky Path is closed right now.", SOFT));
            return;
        }
        player.teleport(at);
        player.playSound(at, Sound.ENTITY_BREEZE_WIND_BURST, 0.6f, 1.3f);
        HudStage.title(player, Title.title(Component.text(de ? "Himmelspfad" : "Sky Path", TEAL, TextDecoration.BOLD),
                Component.text(de ? "Tritt auf die goldene Platte" : "Step on the golden plate", SOFT),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(500))));
    }

    public void outfitterHint(Player player) {
        boolean de = HubHolograms.german(player);
        player.sendMessage(Component.text(" ✦ ", GOLD).append(Component.text(de
                ? "Der Ausstatter hat seinen Stand am Elfenhaus: Schau eine Ware an und klick sie an."
                : "The outfitter's stall is by the elven house: look at a ware and click it.", SOFT)));
    }

    public void topCard(Player player) {
        boolean de = HubHolograms.german(player);
        List<HubParkour.Best> best = plugin.parkour() == null ? List.of() : plugin.parkour().top(5);
        player.sendMessage(Component.text(de ? "Bestzeiten auf dem Himmelspfad" : "Best times on the Sky Path", TEAL, TextDecoration.BOLD));
        if (best.isEmpty()) {
            player.sendMessage(Component.text(de ? " Noch niemand." : " Nobody yet.", NamedTextColor.GRAY));
        }
        for (int i = 0; i < best.size(); i++) {
            HubParkour.Best r = best.get(i);
            player.sendMessage(Component.text(" " + (i + 1) + ". ", NamedTextColor.GRAY)
                    .append(Component.text(r.name(), NamedTextColor.WHITE))
                    .append(Component.text("  " + HubParkour.format(r.millis()), TEAL)));
        }
    }

    // ------------------------------------------------------------------ helpers

    /** The modpack is out once one of its pages is in the config ({@code modpack.modrinth} / {@code curseforge}). */
    private static boolean modpackOut(ConfigurationSection links) {
        return hasLink(links, "modrinth") || hasLink(links, "curseforge");
    }

    private static boolean hasLink(ConfigurationSection links, String key) {
        String url = links == null ? "" : links.getString(key, "").trim();
        return url.startsWith("http");
    }

    private Component link(String label, ConfigurationSection links, String key, boolean de) {
        String url = links == null ? "" : links.getString(key, "").trim();
        if (url.isEmpty() || !url.startsWith("http")) {
            return Component.text("[" + label + (de ? ": bald]" : ": soon]"), NamedTextColor.DARK_GRAY)
                    .hoverEvent(HoverEvent.showText(Component.text(de ? "Kommt bald" : "Coming soon",
                            NamedTextColor.GRAY)));
        }
        return Component.text("[" + label + "]", GREEN, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(url))
                .hoverEvent(HoverEvent.showText(Component.text(url, NamedTextColor.GRAY)));
    }

    private static Component button(String label, TextColor color, String command, String hover) {
        return Component.text("[" + label + "]", color, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text(hover, NamedTextColor.GRAY)));
    }

    private static Component nl() {
        return Component.newline();
    }

    private static Component gradient(String text, TextColor from, TextColor to) {
        TextComponent.Builder b = Component.text();
        int n = Math.max(1, text.length() - 1);
        for (int i = 0; i < text.length(); i++) {
            b.append(Component.text(text.charAt(i), TextColor.lerp(i / (float) n, from, to)));
        }
        return b.build();
    }

    private Location location(String path) {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection(path);
        if (sec == null) {
            return null;
        }
        World world = Bukkit.getWorld(sec.getString("world", "world"));
        if (world == null) {
            return null;
        }
        return new Location(world, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"),
                (float) sec.getDouble("yaw", 0), (float) sec.getDouble("pitch", 0));
    }
}
