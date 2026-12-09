package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Seats a client-only rider (a FancyNpcs person) in a real vehicle and turns a boat's oars, in one viewer's client.
 *
 * <p>Robb 2026-12-09 (last mining polish, R7): on mmo-r the harbour's boatmen "stand and walk" in their skiffs. They
 * were FancyNpcs people moved to the stern every tick, and a moved player body plays its walk. A rider never walks: the
 * client sits it in the boat (legs forward) and carries it along, every frame, with no glide. The server never learns
 * of the seat (the person is not a server entity), so the caller says it again now and then for every viewer, and a
 * boat's own paddle flags (never set by the server for a boat without a player in it) make its vanilla oars row.
 *
 * <p>Needs ProtocolLib; without it every call is false and the caller keeps its old way.
 */
public final class ClientSeat {

    private static int paddleLeft = -1;
    private static int paddleRight = -1;

    private ClientSeat() {
    }

    public static boolean available() {
        return Bukkit.getPluginManager().isPluginEnabled("ProtocolLib");
    }

    /**
     * Tells {@code viewer}'s client that the entities {@code riderIds} ride {@code vehicle} (after its real passengers).
     * A rider the client does not know yet is skipped by the client, so say it again a little later.
     */
    public static boolean mount(Player viewer, Entity vehicle, int... riderIds) {
        if (viewer == null || vehicle == null || riderIds == null || riderIds.length == 0 || !viewer.isOnline()
                || !available()) {
            return false;
        }
        try {
            int real = vehicle.getPassengers().size();
            int[] ids = new int[real + riderIds.length];
            int i = 0;
            for (Entity passenger : vehicle.getPassengers()) {
                ids[i++] = passenger.getEntityId();
            }
            for (int rider : riderIds) {
                ids[i++] = rider;
            }
            Wire.mount(viewer, vehicle.getEntityId(), ids);
            return true;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Turns (or stops) the oars of {@code boat} in {@code viewer}'s client. */
    public static boolean paddles(Player viewer, Entity boat, boolean left, boolean right) {
        if (viewer == null || boat == null || !viewer.isOnline() || !available()) {
            return false;
        }
        try {
            resolvePaddles(boat);
            Wire.flags(viewer, boat.getEntityId(), paddleLeft, left, paddleRight, right);
            return true;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * The boat's paddle flags' data slots, read from the server's own boat class; 12 and 13 (1.21.1: after the boat's
     * hurt time, hurt direction, damage and wood type) when the class can't be read.
     */
    private static void resolvePaddles(Entity boat) {
        if (paddleLeft >= 0) {
            return;
        }
        int left = 12;
        int right = 13;
        try {
            Object handle = boat.getClass().getMethod("getHandle").invoke(boat);
            for (Class<?> type = handle.getClass(); type != null; type = type.getSuperclass()) {
                Integer l = slot(type, "DATA_ID_PADDLE_LEFT");
                Integer r = slot(type, "DATA_ID_PADDLE_RIGHT");
                if (l != null && r != null) {
                    left = l;
                    right = r;
                    break;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // the 1.21.1 slots below
        }
        paddleLeft = left;
        paddleRight = right;
    }

    private static Integer slot(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            Object accessor = field.get(null);
            Method id = accessor.getClass().getMethod("id");
            return (Integer) id.invoke(accessor);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    /** The only code here that touches ProtocolLib: loaded on the first call, so Core runs without it. */
    private static final class Wire {
        static void mount(Player viewer, int vehicle, int[] ids) {
            com.comphenix.protocol.events.PacketContainer packet = com.comphenix.protocol.ProtocolLibrary
                    .getProtocolManager().createPacket(com.comphenix.protocol.PacketType.Play.Server.MOUNT);
            packet.getIntegers().write(0, vehicle);
            packet.getIntegerArrays().write(0, ids);
            com.comphenix.protocol.ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        }

        static void flags(Player viewer, int entity, int slotA, boolean a, int slotB, boolean b) {
            com.comphenix.protocol.events.PacketContainer packet = com.comphenix.protocol.ProtocolLibrary
                    .getProtocolManager().createPacket(com.comphenix.protocol.PacketType.Play.Server.ENTITY_METADATA);
            packet.getIntegers().write(0, entity);
            com.comphenix.protocol.wrappers.WrappedDataWatcher.Serializer bool =
                    com.comphenix.protocol.wrappers.WrappedDataWatcher.Registry.get(Boolean.class);
            packet.getDataValueCollectionModifier().write(0, java.util.List.of(
                    new com.comphenix.protocol.wrappers.WrappedDataValue(slotA, bool, a),
                    new com.comphenix.protocol.wrappers.WrappedDataValue(slotB, bool, b)));
            com.comphenix.protocol.ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        }
    }
}
