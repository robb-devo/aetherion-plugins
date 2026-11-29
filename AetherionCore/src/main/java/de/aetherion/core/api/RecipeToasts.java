package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;

import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Level;

/**
 * No "New Recipes Unlocked!" toast: it slid in over the compass whenever a recipe was learnt (ours from
 * AetherionItems, vanilla ones from picking things up). Robb 2026-11-29: hide it.
 *
 * <p>A learnt recipe reaches the client as a recipe packet in state ADD, which adds it to the recipe book, marks it
 * new and raises the toast. This rewrites it to state INIT with the same recipes as its highlights: the client adds
 * them and marks them new exactly as before, it only skips the toast. Nothing else changes (the recipe book, its
 * green "new" marks, crafting). Needs ProtocolLib; the only class besides {@link ParticleDiet} that touches it.
 */
public final class RecipeToasts {

    private RecipeToasts() {
    }

    /** Registers the rewrite. Call once ProtocolLib is enabled. */
    public static void install(JavaPlugin plugin) {
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(plugin, ListenerPriority.NORMAL,
                PacketType.Play.Server.RECIPES) {
            private boolean broken;

            @Override
            public void onPacketSending(PacketEvent event) {
                if (broken) {
                    return;
                }
                try {
                    quiet(event.getPacket().getHandle());
                } catch (ReflectiveOperationException | RuntimeException ex) {
                    // a client or server update moved the packet's fields: leave every packet as it is
                    broken = true;
                    plugin.getLogger().log(Level.WARNING, "Recipe toasts: could not read the recipe packet, toasts stay", ex);
                }
            }
        });
        plugin.getLogger().info("Recipe toasts quiet: learnt recipes go into the book without the toast.");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void quiet(Object packet) throws ReflectiveOperationException {
        Field state = null;
        List<Field> lists = new ArrayList<>(2);
        for (Field field : packet.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (field.getType().isEnum()) {
                state = field;
            } else if (Collection.class.isAssignableFrom(field.getType())) {
                lists.add(field);
            }
        }
        if (state == null || lists.size() != 2) {
            throw new NoSuchFieldException("state + recipes + highlights");
        }
        state.setAccessible(true);
        Enum<?> now = (Enum<?>) state.get(packet);
        if (now == null || !"ADD".equals(now.name())) {
            return;
        }
        // declared order: recipes, then the ones to highlight (Mojang names "recipes" / "toHighlight")
        Field recipes = lists.get(0);
        Field highlight = lists.get(1);
        for (Field field : lists) {
            if ("recipes".equals(field.getName())) {
                recipes = field;
            } else if ("toHighlight".equals(field.getName())) {
                highlight = field;
            }
        }
        recipes.setAccessible(true);
        highlight.setAccessible(true);
        List<?> learnt = new ArrayList<>((Collection<?>) recipes.get(packet));
        Enum init = Enum.valueOf((Class<? extends Enum>) state.getType(), "INIT");
        state.set(packet, init);
        highlight.set(packet, learnt);
    }
}
