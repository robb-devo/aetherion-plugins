package com.lullvane.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Tells a Lullvane server which keys the player really uses, so a hint says "Sneak [C]" to somebody who moved sneak
 * to C instead of the default nobody pressed. Sent once after joining and again when a binding changes, and only to a
 * server that asks for it by registering the {@code lullvane:keys} channel; no other server ever gets it.
 *
 * <p>The message: one version byte (1), a count, then per key its binding ({@code key.sneak}), the bound key
 * ({@code key.keyboard.left.shift}) and that key's name in the player's language ("Left Shift").
 */
public final class LvKeys {
    /** The bindings a server's hints talk about. Nothing else leaves the client. */
    private static final Set<String> REPORTED = Set.of(
        "key.attack", "key.use", "key.pickItem", "key.swapOffhand", "key.drop", "key.inventory",
        "key.sneak", "key.sprint", "key.jump", "key.forward", "key.back", "key.left", "key.right",
        "key.chat", "key.command", "key.playerlist", "key.advancements", "key.togglePerspective",
        "key.hotbar.1", "key.hotbar.2", "key.hotbar.3", "key.hotbar.4", "key.hotbar.5",
        "key.hotbar.6", "key.hotbar.7", "key.hotbar.8", "key.hotbar.9");
    private static final int VERSION = 1;
    private static final int CHECK_EVERY_TICKS = 20;

    private static ClientPacketListener connection;
    private static Payload sent;
    private static int ticks;

    private LvKeys() {
    }

    public record Key(String binding, String key, String label) {
    }

    public record Payload(List<Key> keys) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(LullvaneClient.id("keys"));
        public static final StreamCodec<FriendlyByteBuf, Payload> CODEC = CustomPacketPayload.codec(Payload::write, Payload::read);

        private void write(FriendlyByteBuf buf) {
            buf.writeByte(VERSION);
            buf.writeVarInt(keys.size());
            for (Key k : keys) {
                buf.writeUtf(k.binding(), 64);
                buf.writeUtf(k.key(), 64);
                buf.writeUtf(k.label(), 48);
            }
        }

        /** Only the client writes this message; reading exists because a codec has two directions. */
        private static Payload read(FriendlyByteBuf buf) {
            buf.readByte();
            int n = Math.min(buf.readVarInt(), 64);
            List<Key> keys = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                keys.add(new Key(buf.readUtf(64), buf.readUtf(64), buf.readUtf(48)));
            }
            return new Payload(List.copyOf(keys));
        }

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playC2S().register(Payload.TYPE, Payload.CODEC);
    }

    private static Payload current(Minecraft mc) {
        List<Key> keys = new ArrayList<>();
        for (KeyMapping m : mc.options.keyMappings) {
            if (!REPORTED.contains(m.getName())) {
                continue;
            }
            String label = m.getTranslatedKeyMessage().getString();
            keys.add(new Key(m.getName(), m.saveString(), label.length() > 48 ? label.substring(0, 48) : label));
        }
        return new Payload(List.copyOf(keys));
    }

    /** Once a second while on a server: sends the keys when the server takes them and they are not what it has. */
    static void tick(Minecraft mc) {
        ClientPacketListener now = mc.getConnection();
        if (now != connection) {
            connection = now;
            sent = null;
        }
        if (now == null || mc.player == null || ++ticks % CHECK_EVERY_TICKS != 0) {
            return;
        }
        if (!ClientPlayNetworking.canSend(Payload.TYPE)) {
            return;
        }
        Payload keys = current(mc);
        if (!keys.equals(sent)) {
            ClientPlayNetworking.send(keys);
            sent = keys;
        }
    }
}
