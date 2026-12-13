package com.lullvane.client;

import com.lullvane.client.mixin.AbstractContainerScreenAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.inventory.ClickType;

import java.util.ArrayList;
import java.util.List;

/**
 * Hot spots a Lullvane server marks on a menu it opens: areas of the window (also left of it, where vanilla only knows
 * "clicked outside") that answer the mouse like one of the menu's slots, and glow while the mouse is on them. The
 * Journal's bookmarks use it (2026-12-13, Robb): the whole coloured bookmark and its name are clickable, and the one
 * under the mouse lights up. Without this mod the server sends nothing and the menu works as before: only the slot
 * itself is clickable, and nothing glows (the server sees no hover, and vanilla's slot highlight lies under the page).
 *
 * <p>The server only sends to clients that listen on {@code lullvane:hotspots} (this mod registers it). The message
 * (version 1): a version byte, a count byte, then per spot eleven shorts: the slot a click goes to, the hit area
 * (x, y, width, height) and the glow (x, y, width, height), all in GUI px from the window's top left corner, and two
 * spare shorts (0). It belongs to the window that was open when it came, or to the next one opened within a second.
 * When the server sends the same window again (same container id: the Journal's page motion does that a few ticks
 * after every page, and a retitle does it too), the client builds a new screen for it; the spots go over to it.
 */
public final class LvHotspots {
    private static final int VERSION = 1;
    private static final int MAX_SPOTS = 32;
    private static final long PENDING_MS = 1000;
    private static final int GLOW = 0x4CFFF4DC;
    private static final int GLOW_EDGE = 0xB4D9AE52;

    private static Screen target;
    private static List<Spot> spots = List.of();
    private static List<Spot> pending;
    private static long pendingAt;
    /** The spots of the window that was just removed, for the screen that comes for the same window. */
    private static int carryId = -1;
    private static List<Spot> carry = List.of();
    private static boolean swallowRelease;
    private static boolean logged;

    private LvHotspots() {
    }

    public record Spot(int slot, int x, int y, int w, int h, int gx, int gy, int gw, int gh) {
        boolean hit(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public record Payload(List<Spot> spots) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(LullvaneClient.id("hotspots"));
        public static final StreamCodec<FriendlyByteBuf, Payload> CODEC = CustomPacketPayload.codec(Payload::write, Payload::read);

        /** Only the server writes this message; writing exists because a codec has two directions. */
        private void write(FriendlyByteBuf buf) {
            buf.writeByte(VERSION);
            buf.writeByte(spots.size());
            for (Spot s : spots) {
                for (int v : new int[] {s.slot(), s.x(), s.y(), s.w(), s.h(), s.gx(), s.gy(), s.gw(), s.gh(), 0, 0}) {
                    buf.writeShort(v);
                }
            }
        }

        private static Payload read(FriendlyByteBuf buf) {
            int version = buf.readByte();
            int n = buf.readUnsignedByte();
            List<Spot> out = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int[] v = new int[11];
                for (int k = 0; k < v.length; k++) {
                    v[k] = buf.readShort();
                }
                if (version == VERSION && out.size() < MAX_SPOTS && v[3] > 0 && v[4] > 0 && v[0] >= 0) {
                    out.add(new Spot(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8]));
                }
            }
            return new Payload(List.copyOf(out));
        }

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) -> context.client().execute(() -> take(payload.spots())));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?>)) {
                return;
            }
            if (pending != null && screen != target && Util.getMillis() - pendingAt <= PENDING_MS) {
                target = screen;
                spots = pending;
            } else if (screen != target && !carry.isEmpty() && screen instanceof AbstractContainerScreen<?> window
                && window.getMenu().containerId == carryId) {
                // the same window sent again (page motion settles, a retitle): a new screen, the same spots
                target = screen;
                spots = carry;
            }
            pending = null;
            carryId = -1;
            carry = List.of();
            // Fabric makes a screen's own events anew on every init (a resize too): hook them each time
            ScreenEvents.afterRender(screen).register((s, graphics, mouseX, mouseY, delta) -> glow(s, graphics, mouseX, mouseY));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> !click(s, mouseX, mouseY, button));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, mouseX, mouseY, button) -> {
                if (swallowRelease && button == 0) {
                    swallowRelease = false;
                    return false;
                }
                return true;
            });
            ScreenEvents.remove(screen).register(s -> {
                if (s == target) {
                    if (s instanceof AbstractContainerScreen<?> window && !spots.isEmpty()) {
                        carryId = window.getMenu().containerId;
                        carry = spots;
                    }
                    target = null;
                    spots = List.of();
                }
            });
        });
    }

    private static void take(List<Spot> list) {
        Minecraft mc = Minecraft.getInstance();
        if (!logged) {
            logged = true;
            LullvaneClient.LOG.info("Lullvane hot spots: the server sends them ({} on this window)", list.size());
        }
        if (mc.screen instanceof AbstractContainerScreen<?> screen) {
            target = screen;
            spots = list;
            pending = null;
        } else {
            pending = list;
            pendingAt = Util.getMillis();
        }
    }

    /** The spot under the mouse on {@code screen}, or null. Coordinates: GUI px of the screen. */
    private static Spot under(Screen screen, double mouseX, double mouseY) {
        if (screen != target || spots.isEmpty() || !(screen instanceof AbstractContainerScreenAccessor window)) {
            return null;
        }
        double x = mouseX - window.lullvane$leftPos();
        double y = mouseY - window.lullvane$topPos();
        for (Spot spot : spots) {
            if (spot.hit(x, y)) {
                return spot;
            }
        }
        return null;
    }

    private static void glow(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        Spot spot = under(screen, mouseX, mouseY);
        if (spot == null || spot.gw() <= 0 || spot.gh() <= 0) {
            return;
        }
        AbstractContainerScreenAccessor window = (AbstractContainerScreenAccessor) screen;
        int x0 = window.lullvane$leftPos() + spot.gx();
        int y0 = window.lullvane$topPos() + spot.gy();
        int x1 = x0 + spot.gw();
        int y1 = y0 + spot.gh();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 450);
        graphics.fill(x0, y0, x1, y1, GLOW);
        graphics.fill(x0, y0, x1, y0 + 1, GLOW_EDGE);
        graphics.fill(x0, y1 - 1, x1, y1, GLOW_EDGE);
        graphics.pose().popPose();
    }

    /** True when the click went to a spot (the menu then does not see it). */
    private static boolean click(Screen screen, double mouseX, double mouseY, int button) {
        Spot spot = under(screen, mouseX, mouseY);
        Minecraft mc = Minecraft.getInstance();
        if (spot == null || button != 0 || mc.gameMode == null || mc.player == null
            || !(screen instanceof AbstractContainerScreen<?> container)) {
            return false;
        }
        if (spot.slot() >= container.getMenu().slots.size()) {
            return false;
        }
        mc.gameMode.handleInventoryMouseClick(container.getMenu().containerId, spot.slot(), 0, ClickType.PICKUP, mc.player);
        swallowRelease = true;
        return true;
    }
}
