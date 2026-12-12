package de.aetherion.probe;

import de.aetherion.core.api.PageMotion;
import de.aetherion.items.menu.JournalArt;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * CI only: the real wire. Core's {@link PageMotion} (the classes of the built AetherionCore and AetherionItems jars
 * lie in the probe's jar, run.sh) listens to OPEN_WINDOW through ProtocolLib exactly as on a live server and marks
 * the pages named {@code *wire_*}; the numbers are the ones Items configures it with. Apart from UiProbe, so the
 * gallery still runs when these classes or ProtocolLib are missing.
 */
final class Wire {

    private static boolean installed;

    private Wire() {
    }

    static void set(JavaPlugin plugin, boolean on) {
        if (!on) {
            PageMotion.configure(null);
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            throw new IllegalStateException("ProtocolLib is not enabled");
        }
        if (!installed) {
            PageMotion.install(plugin);
            installed = true;
        }
        PageMotion.configure(JournalArt.pageMotion());
        PageMotion.reader(JournalArt::german);
    }
}
