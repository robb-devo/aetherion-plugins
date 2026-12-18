package de.aetherion.dungeons.ui;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Text in the world that each player reads in their own language and for their own state: one text display per
 * wording, shown only to the players it is for. A display never mixes languages.
 */
public final class Plates {

    /** One plate: where it stands and what it says to a player (null or blank: nothing). */
    public final class Plate {
        private final Location at;
        private final float scale;
        private final float view;
        private final int lineWidth;
        private final boolean fixed;
        private final boolean bright;
        private final Function<Player, String> text;
        private final Map<String, TextDisplay> shown = new HashMap<>();
        private final Map<UUID, String> reads = new HashMap<>();

        private Plate(Location at, float scale, float view, int lineWidth, boolean fixed, boolean bright,
                      Function<Player, String> text) {
            this.at = at;
            this.scale = scale;
            this.view = view;
            this.lineWidth = lineWidth;
            this.fixed = fixed;
            this.bright = bright;
            this.text = text;
        }

        private void refresh(Player player) {
            String wanted = player.getWorld() == at.getWorld() ? text.apply(player) : null;
            if (wanted != null && wanted.isBlank()) {
                wanted = null;
            }
            String before = reads.get(player.getUniqueId());
            if (java.util.Objects.equals(before, wanted)) {
                return;
            }
            TextDisplay old = before == null ? null : shown.get(before);
            if (old != null && old.isValid()) {
                player.hideEntity(plugin, old);
            }
            if (wanted == null) {
                reads.remove(player.getUniqueId());
                return;
            }
            reads.put(player.getUniqueId(), wanted);
            TextDisplay display = shown.get(wanted);
            if (display == null || !display.isValid()) {
                display = spawn(wanted);
                shown.put(wanted, display);
            }
            player.showEntity(plugin, display);
        }

        private TextDisplay spawn(String wording) {
            return at.getWorld().spawn(at, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setBillboard(fixed ? Display.Billboard.FIXED : Display.Billboard.CENTER);
                d.setShadowed(true);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setLineWidth(lineWidth);
                d.setViewRange(view);
                if (bright) {
                    d.setBrightness(new Display.Brightness(15, 15));
                }
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                        new Vector3f(scale, scale, scale), new Quaternionf()));
                d.text(Notes.text(wording));
            });
        }

        private void prune() {
            Set<String> read = new HashSet<>(reads.values());
            shown.entrySet().removeIf(entry -> {
                if (read.contains(entry.getKey())) {
                    return false;
                }
                entry.getValue().remove();
                return true;
            });
        }

        private void remove() {
            shown.values().forEach(TextDisplay::remove);
            shown.clear();
            reads.clear();
        }
    }

    private final Plugin plugin;
    private final List<Plate> plates = new ArrayList<>();

    public Plates(Plugin plugin) {
        this.plugin = plugin;
    }

    /** A plate that turns to its reader. */
    public Plate add(Location at, float scale, float view, int lineWidth, Function<Player, String> text) {
        Plate plate = new Plate(at, scale, view, lineWidth, false, false, text);
        plates.add(plate);
        return plate;
    }

    /** A plate that hangs on a wall, facing the way {@code at} looks. */
    public Plate wall(Location at, float scale, float view, int lineWidth, Function<Player, String> text) {
        Plate plate = new Plate(at, scale, view, lineWidth, true, false, text);
        plates.add(plate);
        return plate;
    }

    /** A title on a wall, facing the way {@code at} looks, in its own light (a gate's name over its arch). */
    public Plate title(Location at, float scale, float view, int lineWidth, Function<Player, String> text) {
        Plate plate = new Plate(at, scale, view, lineWidth, true, true, text);
        plates.add(plate);
        return plate;
    }

    public void refresh(Player player) {
        for (Plate plate : plates) {
            plate.refresh(player);
        }
    }

    public void refreshAll(Iterable<? extends Player> players) {
        for (Player player : players) {
            refresh(player);
        }
        plates.forEach(Plate::prune);
    }

    public void forget(Player player) {
        for (Plate plate : plates) {
            plate.reads.remove(player.getUniqueId());
        }
    }

    public void clear() {
        plates.forEach(Plate::remove);
        plates.clear();
    }
}
