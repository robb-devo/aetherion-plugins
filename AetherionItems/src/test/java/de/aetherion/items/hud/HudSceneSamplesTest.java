package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudCanvas;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.HudTop;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.combat.PlayerHud;
import de.aetherion.items.combat.StaminaHud;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Paints whole HUD pictures with the real painter ({@link StatusPanel}) for a stand-in player, so the HUD can be
 * looked at without a game client: with {@code -Dhud.scenes=<file>} the titles are written for
 * {@code tools/hud_preview.py}, which draws them the way the pack's text shader does. Without the property it
 * still paints them and checks the minimap is in the title where a place has a map.
 */
class HudSceneSamplesTest {

    private static long tick = 1000L;

    /** A stand-in server: Bukkit.setServer wants Paper's build info, so the field is set directly. */
    private static void server() throws ReflectiveOperationException {
        if (Bukkit.getServer() != null) {
            return;
        }
        Server server = mock(Server.class);
        lenient().when(server.getLogger()).thenReturn(Logger.getLogger("hud-scenes"));
        lenient().when(server.getCurrentTick()).thenAnswer(call -> (int) tick);
        lenient().when(server.getScheduler()).thenReturn(mock(BukkitScheduler.class));
        lenient().when(server.isPrimaryThread()).thenReturn(true);
        lenient().when(server.getName()).thenReturn("scenes");
        lenient().when(server.getVersion()).thenReturn("scenes");
        lenient().when(server.getBukkitVersion()).thenReturn("1.21.1");
        java.lang.reflect.Field field = Bukkit.class.getDeclaredField("server");
        field.setAccessible(true);
        field.set(null, server);
    }

    private static World world(String name, Material everywhere) {
        World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        lenient().when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        Block block = mock(Block.class);
        lenient().when(block.getType()).thenReturn(everywhere);
        lenient().when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(block);
        return world;
    }

    private static Player player(World world, double x, double y, double z, float yaw) {
        Player player = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenAnswer(call -> new Location(world, x, y, z, yaw, 0f));
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.isOnline()).thenReturn(true);
        when(player.getActivePotionEffects()).thenReturn(List.of());
        when(player.getNearbyEntities(org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(),
                org.mockito.ArgumentMatchers.anyDouble())).thenReturn(List.of());
        return player;
    }

    private record Scene(String name, Component title) {
    }

    private static Scene paint(String name, StatusPanel panel, HudCarrier carrier, Player player) {
        PlayerHud.Snapshot snapshot = new PlayerHud.Snapshot(86, 100, 0, PlayerHud.Tone.values()[0], 0, 34,
                List.of(), new StaminaHud.Bar(1.0, StaminaHud.State.NORMAL, ""));
        // twice, a second apart: what glides in (the notes) has arrived in the second picture
        panel.paint(player, snapshot, tick);
        tick += 20;
        panel.paint(player, snapshot, tick);
        ArgumentCaptor<Component> title = ArgumentCaptor.forClass(Component.class);
        verify(carrier, atLeastOnce()).show(org.mockito.ArgumentMatchers.eq(player), title.capture());
        return new Scene(name, title.getValue());
    }

    @Test
    void scenes() throws Exception {
        server();
        AetherionItems plugin = mock(AetherionItems.class);
        YamlConfiguration config = new YamlConfiguration();
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            config.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        when(plugin.getConfig()).thenReturn(config);
        de.aetherion.items.world.AreaService areas = mock(de.aetherion.items.world.AreaService.class);
        when(plugin.getAreas()).thenReturn(areas);
        MiniMap map;
        try (InputStream in = getClass().getResourceAsStream("/minimaps.json")) {
            map = MiniMap.load(in, null);
        }
        assertTrue(map.sheetCount() > 0, "minimaps.json has sheets");
        HudCarrier carrier = mock(HudCarrier.class);
        StatusPanel panel = new StatusPanel(plugin, new RadarHud(map), carrier);
        HudCanvas.Painter painter = mock(HudCanvas.Painter.class);
        lenient().when(painter.draws(any())).thenReturn(true);
        HudCanvas.register(painter);
        List<Scene> scenes = new ArrayList<>();
        try {
            World isle = world("world", Material.SLIME_BLOCK);

            // 1: in the rim town, a mission with its way, two notes on the left
            Player town = player(isle, 46.5, 90.0, 520.5, 205f);
            when(areas.nameAt(any())).thenReturn("Lullvane Mine");
            BossBar mission = BossBar.bossBar(Component.text("Bring Otto 12 Kupfererz ", NamedTextColor.WHITE)
                    .append(Component.text("7/12", NamedTextColor.GOLD))
                    .append(Component.text(" ↗ 42m", NamedTextColor.GRAY)), 7f / 12f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
            HudTop.show(town, mission, HudTop.Tier.PROGRESS);
            BossBar order = BossBar.bossBar(Component.text("Ottos Aufträge: 2 von 3 fertig", NamedTextColor.WHITE), 0.66f,
                    BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
            HudTop.show(town, order, HudTop.Tier.STATUS);
            HudNotes.show(town, BarChrome.Icon.PICK, Component.text("Bergbau 12"), NamedTextColor.GOLD,
                    List.of(Component.text("Neue Stufe erreicht")), 100);
            HudNotes.show(town, BarChrome.Icon.CRYSTAL, Component.text("+3 Kupfererz"), NamedTextColor.AQUA, List.of(), 100);
            tick += 30;
            scenes.add(paint("isle_town", panel, carrier, town));

            // 2: the same place, looking north: the map has turned
            Player north = player(isle, 46.5, 90.0, 520.5, 180f);
            HudTop.show(north, mission, HudTop.Tier.PROGRESS);
            scenes.add(paint("isle_town_north", panel, carrier, north));

            // 3: down at the second station: the floor plan of that level
            Player deep = player(isle, 53.5, -35.0, 548.5, 40f);
            when(areas.nameAt(any())).thenReturn("Station 2");
            scenes.add(paint("isle_station2", panel, carrier, deep));

            // 4: a world without a painted map: the bare compass
            World other = world("lullveins", Material.STONE);
            Player bare = player(other, 10.5, 60.0, 10.5, 90f);
            when(areas.nameAt(any())).thenReturn("Lullveins");
            Scene none = paint("no_map", panel, carrier, bare);
            scenes.add(none);

            // 5, 6: the scroll (a quest done), open with a few seconds left, in both languages
            Player reader = player(other, 10.5, 60.0, 10.5, 90f);
            assertTrue(de.aetherion.core.api.HudStage.scroll(reader, "Quest complete", "Otto's First Order",
                    List.of("+250 Coins  ·  +120 Mining XP", "Next: Brann at the Deep Forge"), "Sneak to close", 160));
            Scene scroll = paint("scroll_en", panel, carrier, reader);
            scenes.add(scroll);
            assertTrue(GsonComponentSerializer.gson().serialize(scroll.title()).contains("Otto's First Order"),
                    "the scroll's title is written on it");
            Player leser = player(other, 10.5, 60.0, 10.5, 90f);
            de.aetherion.core.api.HudStage.scroll(leser, "Quest abgeschlossen", "Ottos erster Auftrag",
                    List.of("+250 Münzen  ·  +120 Bergbau-EXP", "Weiter: Brann in der Tiefenschmiede"),
                    "Schleichen: schließen", 160);
            scenes.add(paint("scroll_de", panel, carrier, leser));

            // 7, 8: the cards that cut off (Robb 2026-12-12): three sentences, "Next:" and the close hint, the way
            // HudCards hands them over (Cinder's grappling hook), in both languages
            Player hook = player(other, 10.5, 60.0, 10.5, 90f);
            assertTrue(de.aetherion.core.api.HudStage.scroll(hook, "GRAPPLING HOOK", "Tied by Cinder",
                    List.of("Right-click a surface: latch and pull.", "Sneak lets go.", "The Recipe Book makes more.",
                            "Next: the Rite Warden at the powder altar"), "Sneak to close", 160));
            tick += 50;      // all its lines have come up, the bar has run down a little
            scenes.add(paint("scroll_hook_en", panel, carrier, hook));
            Player haken = player(other, 10.5, 60.0, 10.5, 90f);
            de.aetherion.core.api.HudStage.scroll(haken, "ENTERHAKEN", "Von Cinder geknüpft",
                    List.of("Rechtsklick auf eine Fläche: einhaken, hinziehen.", "Schleichen lässt los.",
                            "Mehr davon macht das Rezeptbuch.", "Als Nächstes: der Rite Warden am Pulver-Altar"),
                    "Schleichen: schließen", 160);
            tick += 50;      // all its lines have come up, the bar has run down a little
            scenes.add(paint("scroll_hook_de", panel, carrier, haken));

            // 9, 10: the longest line of words a card has (a status sentence of a strand step) and a title that is
            // wider than the paper in bold: five lines, the hint gone, the rest cut, never a word over the edge
            Player wordy = player(other, 10.5, 60.0, 10.5, 90f);
            de.aetherion.core.api.HudStage.scroll(wordy, "Quest complete", "The Diamond Mining Pickaxe, Forged In Full",
                    List.of("+250 Coins  ·  +120 Mining XP  ·  Diamond Mining Pickaxe",
                            "Next: the Diamond Mining Pickaxe in the Recipe Book: your Mining Pickaxe 2, 2 Compressed"
                                    + " Copper and 2 Compressed Iron. Otto's orders are their own jobs; they pay coins on the way."),
                    "Sneak to close", 160);
            tick += 50;      // all its lines have come up, the bar has run down a little
            scenes.add(paint("scroll_wordy_en", panel, carrier, wordy));
            Player wortreich = player(other, 10.5, 60.0, 10.5, 90f);
            de.aetherion.core.api.HudStage.scroll(wortreich, "Quest abgeschlossen", "Die Diamant-Spitzhacke, vollständig geschmiedet",
                    List.of("+250 Münzen  ·  +120 Bergbau-EXP  ·  Diamant-Spitzhacke",
                            "Als Nächstes: die Diamond Mining Pickaxe im Rezeptbuch: deine Mining Pickaxe 2, 2 Compressed"
                                    + " Copper und 2 Compressed Iron. Ottos Aufträge sind eigene Jobs; sie zahlen unterwegs Münzen."),
                    "Schleichen: schließen", 160);
            tick += 50;      // all its lines have come up, the bar has run down a little
            scenes.add(paint("scroll_wordy_de", panel, carrier, wortreich));

            String withMap = GsonComponentSerializer.gson().serialize(scenes.get(0).title());
            assertTrue(withMap.contains("aetherion:map"), "the minimap's tiles are in the title on the isle");
            assertFalse(GsonComponentSerializer.gson().serialize(none.title()).contains("aetherion:map"),
                    "no tiles where no map is");
            // a world called "world" that does not hold the isle (another server): no map either
            World elsewhere = world("world", Material.STONE);
            Player stranger = player(elsewhere, 46.5, 90.0, 520.5, 0f);
            MiniMap theirs;
            try (InputStream in = getClass().getResourceAsStream("/minimaps.json")) {
                theirs = MiniMap.load(in, null);
            }
            StatusPanel theirPanel = new StatusPanel(plugin, new RadarHud(theirs), carrier);
            assertFalse(GsonComponentSerializer.gson().serialize(paint("stranger", theirPanel, carrier, stranger).title())
                    .contains("aetherion:map"), "the proof blocks keep the map off other servers");
        } finally {
            HudCanvas.unregister(painter);
        }
        String out = System.getProperty("hud.scenes");
        if (out != null) {
            List<String> lines = new ArrayList<>();
            for (Scene scene : scenes) {
                lines.add(scene.name() + "\t" + GsonComponentSerializer.gson().serialize(scene.title()));
            }
            Files.write(Path.of(out), lines, StandardCharsets.UTF_8);
        }
    }
}
