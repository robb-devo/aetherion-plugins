package com.lullvane.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

/**
 * Lullvane weather the server switches per player: mist, rain or snow at a strength, faded in and out, and whether the
 * sky bodies (LvSky) show. It works through the game's own weather, so an unmodified shader pack draws it in its own way:
 *
 * <ul>
 *   <li><b>mist</b>: the client's rain level rises, but no rain falls (the biome counts as dry for the client's
 *   rendering). Complementary turns "rain in a dry biome" into its dense ground fog; without a shader the game's own fog
 *   closes in (FogRendererMixin).</li>
 *   <li><b>rain</b>: rain at that strength, also in dry biomes (drizzle is rain at a low strength).</li>
 *   <li><b>snow</b>: snowfall at that strength, in any biome; Complementary thickens its fog in snow as well.</li>
 * </ul>
 *
 * <p>The server sends {@code lullvane:sky} (byte kind 0 clear, 1 mist, 2 rain, 3 snow; float strength 0..1; float fade
 * seconds; float planets 0..1). Every join (also a server switch) starts clear. {@code /lvsky} sets the same locally, for
 * trying it out.
 */
public final class LvWeather {
    public enum Kind {
        CLEAR, MIST, RAIN, SNOW;

        static Kind of(int i) {
            Kind[] all = values();
            return i >= 0 && i < all.length ? all[i] : CLEAR;
        }
    }

    public record SkyPayload(byte kind, float strength, float fade, float planets) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SkyPayload> TYPE = new CustomPacketPayload.Type<>(LullvaneClient.id("sky"));
        public static final StreamCodec<ByteBuf, SkyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, SkyPayload::kind,
            ByteBufCodecs.FLOAT, SkyPayload::strength,
            ByteBufCodecs.FLOAT, SkyPayload::fade,
            ByteBufCodecs.FLOAT, SkyPayload::planets,
            SkyPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What is on screen now (switches only once the old weather has faded out). */
    private static Kind shown = Kind.CLEAR;
    private static Kind wanted = Kind.CLEAR;
    private static float strength;
    private static float level;
    private static float step = 1f / 100f;
    private static float planets = 1f;
    private static float planetsWanted = 1f;
    private static boolean shaderInUse;

    private LvWeather() {
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(SkyPayload.TYPE, SkyPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(SkyPayload.TYPE, (payload, context) -> {
            set(Kind.of(payload.kind()), payload.strength(), payload.fade());
            planetsWanted = clamp01(payload.planets());
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
            ClientCommandManager.literal("lvsky")
                .then(kind("clear", Kind.CLEAR))
                .then(kind("mist", Kind.MIST))
                .then(kind("rain", Kind.RAIN))
                .then(kind("snow", Kind.SNOW))
                .then(ClientCommandManager.literal("planets")
                    .then(ClientCommandManager.literal("on").executes(c -> planets(c, 1f)))
                    .then(ClientCommandManager.literal("off").executes(c -> planets(c, 0f))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> kind(String name, Kind k) {
        return ClientCommandManager.literal(name)
            .executes(c -> command(c, k, k == Kind.CLEAR ? 0f : 0.8f))
            .then(ClientCommandManager.argument("strength", FloatArgumentType.floatArg(0f, 1f))
                .executes(c -> command(c, k, FloatArgumentType.getFloat(c, "strength"))));
    }

    private static int command(CommandContext<FabricClientCommandSource> c, Kind k, float s) {
        set(k, s, 3f);
        c.getSource().sendFeedback(Component.literal("Lullvane sky: " + k.name().toLowerCase(Locale.ROOT)
            + (k == Kind.CLEAR ? "" : String.format(Locale.ROOT, " %.2f", s))));
        return 1;
    }

    private static int planets(CommandContext<FabricClientCommandSource> c, float v) {
        planetsWanted = v;
        c.getSource().sendFeedback(Component.literal("Lullvane sky: planets " + (v > 0 ? "on" : "off")));
        return 1;
    }

    /** Switches to {@code kind} at {@code strength} (0..1), fading over {@code fadeSeconds}. */
    public static void set(Kind kind, float strength, float fadeSeconds) {
        wanted = strength <= 0.001f ? Kind.CLEAR : kind;
        LvWeather.strength = wanted == Kind.CLEAR ? 0f : clamp01(strength);
        step = 1f / Math.max(1f, fadeSeconds * 20f);
    }

    public static void reset() {
        shown = wanted = Kind.CLEAR;
        strength = level = 0f;
        planets = planetsWanted = 1f;
    }

    public static void tick(Minecraft mc) {
        shaderInUse = LvShaders.packInUse();
        // another kind fades the old one out first, then the new one in
        float target = wanted == shown ? strength : 0f;
        level = approach(level, target, step);
        if (wanted != shown && level <= 0f) {
            shown = wanted;
        }
        planets = approach(planets, planetsWanted, 1f / 60f);
    }

    private static float approach(float v, float target, float step) {
        return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    /** The rain level Lullvane wants on the client now (0 when clear). */
    public static float rainLevel() {
        return shown == Kind.CLEAR ? 0f : level;
    }

    /** How much mist the game's own fog should add (only without a shader pack, which draws its own). */
    public static float vanillaMist() {
        return shown == Kind.MIST && !shaderInUse ? level : 0f;
    }

    /** What every biome should count as for the client's rendering now, or null to leave the biome's own. */
    @Nullable
    public static Biome.Precipitation precipitation() {
        if (level <= 0f) {
            return null;
        }
        return switch (shown) {
            case MIST -> Biome.Precipitation.NONE;
            case RAIN -> Biome.Precipitation.RAIN;
            case SNOW -> Biome.Precipitation.SNOW;
            case CLEAR -> null;
        };
    }

    /** 0..1: how much of the sky bodies the server wants shown. */
    public static float planets() {
        return planets;
    }

    public static Kind shown() {
        return shown;
    }
}
