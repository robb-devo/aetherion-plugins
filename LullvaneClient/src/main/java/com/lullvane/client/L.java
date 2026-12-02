package com.lullvane.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The client's own texts, English and German (the network's two languages). Kept in code rather than in lang files
 * because the loading screen needs them before Minecraft has loaded any language. German when the game language is
 * German (de_de, de_at, de_ch), English otherwise.
 */
public final class L {
    private static final Map<String, String[]> T = new HashMap<>();
    /** A language shown before it is applied (the welcome screen's preview), or null. */
    private static String forced;

    private L() {
    }

    private static void put(String key, String en, String de) {
        T.put(key, new String[]{en, de});
    }

    public static boolean german() {
        String code = forced;
        if (code == null) {
            Minecraft mc = Minecraft.getInstance();
            code = mc != null && mc.options != null ? mc.options.languageCode : null;
        }
        return code != null && code.toLowerCase(Locale.ROOT).startsWith("de");
    }

    /** Shows our texts in {@code code} until it is cleared with null (Minecraft's own language is not touched). */
    public static void force(String code) {
        forced = code;
    }

    public static String t(String key) {
        String[] v = T.get(key);
        return v == null ? key : v[german() ? 1 : 0];
    }

    public static String f(String key, Object... args) {
        return String.format(Locale.ROOT, t(key), args);
    }

    public static Component c(String key) {
        return Component.literal(t(key));
    }

    /** A vanilla translation (Singleplayer, Options, ...), so those keep every language Minecraft has. */
    public static String mc(String key) {
        return I18n.get(key);
    }

    public static List<String> tips() {
        return german() ? TIPS_DE : TIPS_EN;
    }

    // Only facts from the Lullvane modpack page and the network itself.
    private static final List<String> TIPS_EN = List.of(
        "“Join Lullvane” in the main menu takes you straight to play.lullvane.com.",
        "The Lullvane Shader is the network's own: coloured light from lamps and stained glass, planets in the night sky.",
        "Press O in game for the shader menu. K turns shaders on and off.",
        "Low FPS? Pick “Performance” or “Max FPS” in Lullvane Settings.",
        "You don't need any mods to play Lullvane. This pack adds FPS and the network's look.",
        "The server's resource pack is accepted for you when you join.",
        "F1 hides the HUD, F2 takes a screenshot.",
        "Website and Discord: lullvane.com",
        "Lullvane runs on Minecraft Java 1.21.1."
    );
    private static final List<String> TIPS_DE = List.of(
        "„Lullvane beitreten“ im Hauptmenü bringt dich direkt auf play.lullvane.com.",
        "Der Lullvane Shader ist der eigene Shader des Netzwerks: farbiges Licht von Lampen und Buntglas, Planeten am Nachthimmel.",
        "Im Spiel öffnet O das Shader-Menü. K schaltet Shader an und aus.",
        "Zu wenig FPS? Wähle „Leistung“ oder „Max FPS“ in den Lullvane-Einstellungen.",
        "Für Lullvane brauchst du keine Mods. Dieses Pack bringt mehr FPS und den Look des Netzwerks.",
        "Das Ressourcenpaket des Servers wird beim Beitreten für dich angenommen.",
        "F1 blendet das HUD aus, F2 macht einen Screenshot.",
        "Webseite und Discord: lullvane.com",
        "Lullvane läuft auf Minecraft Java 1.21.1."
    );

    static {
        // main menu
        put("title.join", "Join Lullvane", "Lullvane beitreten");
        put("title.status.pinging", "Checking the server …", "Server wird geprüft …");
        put("title.status.online", "%s online", "%s online");
        put("title.status.online.max", "%s / %s online", "%s / %s online");
        put("title.status.offline", "Server not reachable right now", "Server gerade nicht erreichbar");
        put("title.settings", "Lullvane Settings", "Lullvane-Einstellungen");
        put("title.mods", "Mods", "Mods");
        put("title.discord", "Discord", "Discord");
        put("title.website", "lullvane.com", "lullvane.com");
        put("title.version", "Lullvane Client %s · Minecraft %s", "Lullvane Client %s · Minecraft %s");
        put("title.language", "Language", "Sprache");

        // welcome
        put("welcome.title", "Welcome to Lullvane", "Willkommen bei Lullvane");
        put("welcome.sub", "Two quick choices and you are ready. You can change both any time in Lullvane Settings.",
            "Zwei kurze Fragen, dann geht's los. Beides kannst du jederzeit in den Lullvane-Einstellungen ändern.");
        put("welcome.language", "Language", "Sprache");
        put("welcome.profile", "Graphics", "Grafik");
        put("welcome.go", "Let's go", "Los geht's");

        // profiles
        put("profile.maxfps.name", "Max FPS", "Max FPS");
        put("profile.maxfps.desc", "For older PCs and laptops. No shaders, short view distance.",
            "Für ältere PCs und Laptops. Ohne Shader, kurze Sichtweite.");
        put("profile.performance.name", "Performance", "Leistung");
        put("profile.performance.desc", "Lullvane Shader in its light setting. Smooth on most PCs.",
            "Lullvane Shader in der leichten Stufe. Läuft auf den meisten PCs flüssig.");
        put("profile.balanced.name", "Balanced", "Ausgewogen");
        put("profile.balanced.desc", "The Lullvane look as intended: coloured light, fog and water.",
            "Der Lullvane-Look wie gedacht: farbiges Licht, Nebel und Wasser.");
        put("profile.cinematic.name", "Cinematic", "Kino");
        put("profile.cinematic.desc", "Everything on and a far view. For strong graphics cards.",
            "Alles an und weite Sicht. Für starke Grafikkarten.");
        put("profile.spec.view", "View distance %s chunks", "Sichtweite %s Chunks");
        put("profile.spec.shader.off", "Shaders off", "Shader aus");
        put("profile.spec.shader.al", "Lullvane Shader · %s", "Lullvane Shader · %s");
        put("profile.spec.shader.keep", "Shader stays as it is", "Shader bleibt, wie er ist");
        put("profile.spec.clouds.off", "No clouds", "Keine Wolken");
        put("profile.spec.clouds.fast", "Simple clouds", "Einfache Wolken");
        put("profile.spec.clouds.fancy", "Detailed clouds", "Detaillierte Wolken");
        put("profile.spec.shadows.on", "Entity shadows", "Schatten unter Figuren");
        put("profile.spec.shadows.off", "No entity shadows", "Keine Schatten unter Figuren");
        put("profile.active", "Active", "Aktiv");
        put("profile.recommended", "Recommended", "Empfohlen");
        put("profile.recommended.long", "Recommended for your PC", "Empfohlen für deinen PC");
        put("profile.custom", "You are using your own settings.", "Du nutzt gerade eigene Einstellungen.");
        put("profile.note", "A profile sets view distance, graphics, clouds, shadows, smooth lighting, entity distance and the shader. Fine-tune single values under Display or in the Minecraft options.",
            "Ein Profil stellt Sichtweite, Grafik, Wolken, Schatten, weiche Beleuchtung, Objektentfernung und den Shader ein. Einzelne Werte stellst du unter Anzeige oder in den Minecraft-Optionen fein ein.");

        // settings
        put("settings.title", "Lullvane Settings", "Lullvane-Einstellungen");
        put("settings.sub", "The basics in one place. Everything else is in the Minecraft options.",
            "Das Wichtigste an einem Ort. Alles Weitere findest du in den Minecraft-Optionen.");
        put("settings.tab.profile", "Graphics profile", "Grafik-Profil");
        put("settings.tab.shader", "Shaders", "Shader");
        put("settings.tab.display", "Display", "Anzeige");
        put("settings.tab.menu", "Menu & language", "Menü & Sprache");
        put("settings.mcoptions", "Minecraft options …", "Minecraft-Optionen …");
        put("settings.done", "Done", "Fertig");

        put("shader.off.name", "Off", "Aus");
        put("shader.off.desc", "Plain Minecraft look and the most FPS.", "Normale Minecraft-Optik und die meisten FPS.");
        put("shader.al.name", "Lullvane Shader", "Lullvane Shader");
        put("shader.al.desc", "Lullvane's own shader: coloured light from lamps and stained glass, reflections, planets and shooting stars at night.",
            "Lullvanes eigener Shader: farbiges Licht von Lampen und Buntglas, Spiegelungen, Planeten und Sternschnuppen bei Nacht.");
        put("shader.compl.name", "Complementary Reimagined", "Complementary Reimagined");
        put("shader.compl.desc", "A popular shader, as an alternative.", "Ein beliebter Shader als Alternative.");
        put("shader.missing", "Not installed", "Nicht installiert");
        put("shader.noiris", "Shaders need Iris, which comes with the Lullvane modpack.",
            "Shader brauchen Iris, das im Lullvane-Modpack enthalten ist.");
        put("shader.alprofile", "Lullvane Shader quality", "Qualität des Lullvane Shaders");
        put("shader.alprofile.perf", "Light", "Leicht");
        put("shader.alprofile.balanced", "Balanced", "Ausgewogen");
        put("shader.alprofile.cinematic", "Cinematic", "Kino");
        put("shader.alprofile.boss", "Boss", "Boss");
        put("shader.failed", "Iris could not switch the shader. Try the shader menu.",
            "Iris konnte den Shader nicht umschalten. Versuch es über das Shader-Menü.");
        put("shader.openmenu", "Shader menu", "Shader-Menü");
        put("shader.keys", "In game: O opens the shader menu, K turns shaders on and off.",
            "Im Spiel: O öffnet das Shader-Menü, K schaltet Shader an und aus.");

        put("display.view", "View distance", "Sichtweite");
        put("display.view.value", "%s chunks", "%s Chunks");
        put("display.fov", "Field of view", "Sichtfeld");
        put("display.brightness", "Brightness", "Helligkeit");
        put("display.fps", "Max FPS", "Max FPS");
        put("display.fps.unlimited", "Unlimited", "Unbegrenzt");
        put("display.graphics", "Graphics", "Grafik");
        put("display.graphics.fast", "Fast", "Schnell");
        put("display.graphics.fancy", "Fancy", "Schön");
        put("display.clouds", "Clouds", "Wolken");
        put("display.clouds.off", "Off", "Aus");
        put("display.clouds.fast", "Fast", "Schnell");
        put("display.clouds.fancy", "Fancy", "Schön");
        put("display.fullscreen", "Fullscreen", "Vollbild");
        put("display.vsync", "VSync", "VSync");
        put("display.guiscale", "GUI scale", "GUI-Größe");
        put("display.guiscale.auto", "Auto", "Auto");

        put("menu.language", "Language", "Sprache");
        put("menu.morelangs", "More languages …", "Weitere Sprachen …");
        put("menu.title", "Lullvane main menu", "Lullvane-Hauptmenü");
        put("menu.title.desc", "Off brings back the Minecraft title screen.", "Aus bringt den Minecraft-Titelbildschirm zurück.");
        put("menu.panorama", "Hub panorama", "Hub-Panorama");
        put("menu.panorama.desc", "The Lullvane hub behind every menu.", "Der Lullvane-Hub hinter jedem Menü.");
        put("menu.loading", "Lullvane loading screen", "Lullvane-Ladebildschirm");
        put("menu.loading.desc", "Loading and connecting screens in Lullvane style.", "Lade- und Verbindungsbildschirme im Lullvane-Stil.");
        put("menu.tips", "Tips while loading", "Tipps beim Laden");
        put("menu.spin", "Panorama rotation", "Panorama-Drehung");

        put("toggle.on", "On", "An");
        put("toggle.off", "Off", "Aus");

        put("loading.tip", "Tip", "Tipp");
    }
}
