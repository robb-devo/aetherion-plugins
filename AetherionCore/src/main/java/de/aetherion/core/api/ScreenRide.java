package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * Seats display entities on a player in that player's own client only, so that what they show stands still on the
 * screen however the player moves.
 *
 * <p>Robb 2026-12-06 (fourth run): the cards in the middle "ziehen sich immer so hinterher, wenn man läuft". They
 * are display entities the server moved to the player's eye every tick; the client always saw them a ping late and
 * gliding after. A rider is placed by the client itself, every frame, at the top of its vehicle's body: no ping, no
 * glide. The server never learns of the seat (a player with real passengers cannot be teleported), only the one
 * client is told; real passengers stay on the list, and the caller says it again now and then, because the server's
 * own passenger list replaces it whenever it changes.
 *
 * <p>The seat is at the top of the body, a little above the eye ({@link #above}): the caller shifts its pictures
 * down by that. Needs ProtocolLib; without it {@link #seat} is false and the caller moves its displays as before.
 */
public final class ScreenRide {

    private ScreenRide() {
    }

    /** Tells {@code viewer}'s client that {@code riders} ride the viewer. False when it could not be said. */
    public static boolean seat(Player viewer, Collection<? extends Entity> riders) {
        if (viewer == null || riders == null || riders.isEmpty() || !viewer.isOnline()
                || !Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            return false;
        }
        try {
            int real = viewer.getPassengers().size();
            int[] ids = new int[real + riders.size()];
            int i = 0;
            for (Entity passenger : viewer.getPassengers()) {
                ids[i++] = passenger.getEntityId();
            }
            for (Entity rider : riders) {
                ids[i++] = rider.getEntityId();
            }
            Wire.send(viewer, ids);
            return true;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** How far above the eye a rider of this player sits, blocks (the body's top over the eye; changes with the pose). */
    public static double above(Player player) {
        return player == null ? 0.0 : Math.max(0.0, player.getHeight() - player.getEyeHeight());
    }

    /** The only code here that touches ProtocolLib: loaded on the first seat, so Core runs without it. */
    private static final class Wire {
        static void send(Player viewer, int[] ids) {
            com.comphenix.protocol.events.PacketContainer packet = com.comphenix.protocol.ProtocolLibrary
                    .getProtocolManager().createPacket(com.comphenix.protocol.PacketType.Play.Server.MOUNT);
            packet.getIntegers().write(0, viewer.getEntityId());
            packet.getIntegerArrays().write(0, ids);
            com.comphenix.protocol.ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        }
    }
}
