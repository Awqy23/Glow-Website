package eu.away.tab;

import eu.away.tab.protocol.StaffRosterWire;
import eu.away.tab.protocol.StaffRosterWire.Change;
import eu.away.tab.protocol.StaffRosterWire.Member;
import eu.away.tab.protocol.StaffRosterWire.Snapshot;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static eu.away.tab.GlowVisualModules.Feature.STAFF_LIST;

final class StaffRosterHud {
    static final String POSITION = "Staff List";
    private static final String NOTICES = "staffList.notices";
    private static final long FEED_TIMEOUT = TimeUnit.SECONDS.toNanos(7);
    private static final int PANEL_WIDTH = 126;
    private static final int DISPLAY_LIMIT = 7;
    private static final SystemToast.Type TOAST = new SystemToast.Type(3100L);
    private static final Snapshot PREVIEW = new Snapshot(true, List.of(
        new Member("ExampleAdmin", StaffRosterWire.Role.ADMIN),
        new Member("ExampleMod", StaffRosterWire.Role.MODERATOR)), List.of());

    private static Snapshot snapshot = StaffRosterWire.UNAVAILABLE;
    private static long receivedAt;
    private static long lastToast;

    private record Packet(byte[] body) implements CustomPayload {
        private static final Id<Packet> ID = new Id<>(Identifier.of(StaffRosterWire.CHANNEL));
        private static final PacketCodec<RegistryByteBuf, Packet> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeBytes(value.body()),
            buf -> {
                int size = buf.readableBytes();
                if (size > StaffRosterWire.MAX_BYTES) {
                    buf.skipBytes(size);
                    return new Packet(new byte[0]);
                }
                byte[] body = new byte[size];
                buf.readBytes(body);
                return new Packet(body);
            });

        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    record Bounds(int x, int y, int width, int height) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private StaffRosterHud() {}

    static void register() {
        PayloadTypeRegistry.playS2C().register(Packet.ID, Packet.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Packet.ID, (packet, context) -> receive(packet.body(), context.client()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getNetworkHandler() == null || !STAFF_LIST.enabled() || expired()) clear();
        });
        HudElementRegistry.addLast(Identifier.of("glow_tab", "staff_roster"), (draw, tick) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null || client.options.hudHidden
                    || client.currentScreen != null || !STAFF_LIST.enabled()) return;
            render(draw, client, draw.getScaledWindowWidth(), draw.getScaledWindowHeight(), false);
        });
    }

    private static void receive(byte[] payload, MinecraftClient client) {
        if (!STAFF_LIST.enabled()) return;
        try {
            Snapshot current = StaffRosterWire.decode(payload);
            if (!current.available()) {
                clear();
                return;
            }
            long now = System.nanoTime();
            boolean eligible = snapshot.available() && !expired() && notices();
            snapshot = current;
            receivedAt = now;
            if (eligible && now - lastToast >= TimeUnit.MILLISECONDS.toNanos(600) && !current.events().isEmpty()) {
                showNotices(client, current, now);
            }
        } catch (IOException ignored) {
            // Invalid or incompatible packets have no effect.
        }
    }

    private static void showNotices(MinecraftClient client, Snapshot current, long now) {
        var event = current.events().getFirst();
        if (current.events().size() == 1) {
            boolean joined = event.change() == Change.JOINED;
            Text title = Text.translatable(joined ? "text.glow.staff.joined" : "text.glow.staff.left");
            Text member = Text.literal(event.member().name() + "  ·  " + event.member().role().label);
            SystemToast.add(client.getToastManager(), TOAST, title, member);
        } else {
            long joined = current.events().stream().filter(e -> e.change() == Change.JOINED).count();
            SystemToast.add(client.getToastManager(), TOAST, Text.translatable("text.glow.staff.changed"),
                Text.translatable("text.glow.staff.multiple", joined, current.events().size() - joined));
        }
        lastToast = now;
    }

    private static boolean expired() {
        return snapshot.available() && System.nanoTime() - receivedAt >= FEED_TIMEOUT;
    }

    private static void clear() {
        snapshot = StaffRosterWire.UNAVAILABLE;
        receivedAt = 0;
        lastToast = 0;
    }

    static boolean notices() {
        return WorkspaceData.current.moduleOptions.getOrDefault(NOTICES, 1) != 0;
    }

    static void toggleNotices() {
        WorkspaceData.current.moduleOptions.put(NOTICES, notices() ? 0 : 1);
        WorkspaceData.save();
    }

    static Bounds bounds(int width, int height, boolean editing) {
        var panel = activeSnapshot(editing);
        int w = Math.min(PANEL_WIDTH, Math.max(50, width - 18));
        int maxRows = Math.clamp((height - 42) / 11, 1, DISPLAY_LIMIT);
        int rows = Math.max(1, Math.min(maxRows, panel.roster().size()));
        int h = 20 + rows * 11 + (panel.roster().size() > rows ? 10 : 0);
        int freeX = Math.max(0, width - 16 - w), freeY = Math.max(0, height - 16 - h);
        var position = WorkspaceData.current.hud.get(POSITION);
        float x = position == null ? 0.02f : position.x(), y = position == null ? 0.22f : position.y();
        return new Bounds(8 + Math.round(freeX * Math.clamp(x, 0f, 1f)),
            8 + Math.round(freeY * Math.clamp(y, 0f, 1f)), w, h);
    }

    static void move(int x, int y, int width, int height) {
        var bounds = bounds(width, height, true);
        float fx = Math.clamp((x - 8f) / Math.max(1, width - 16 - bounds.width()), 0f, 1f);
        float fy = Math.clamp((y - 8f) / Math.max(1, height - 16 - bounds.height()), 0f, 1f);
        WorkspaceData.current.hud.put(POSITION, new WorkspaceData.Window(fx, fy, 0, 0));
    }

    static void render(DrawContext draw, MinecraftClient client, int width, int height, boolean editing) {
        var panel = activeSnapshot(editing);
        var b = bounds(width, height, editing);
        int x = b.x(), y = b.y(), w = b.width(), h = b.height();
        int accent = 0xFFFFDB93;
        GlowBrand.surface(draw, x, y, w, h, 4, 0xEC241B10);
        draw.fill(x+4, y, x+w-4, y+1, 0xC5C59750);
        String heading = editing && panel == PREVIEW ? "Staff List · Preview" : "Staff List";
        draw.drawTextWithShadow(client.textRenderer, heading, x+7, y+6, accent);
        if (panel.roster().isEmpty()) {
            String state = panel.available() ? "No published staff online" : "No authorized staff feed";
            draw.drawTextWithShadow(client.textRenderer, client.textRenderer.trimToWidth(state, w - 14),
                x+7, y+20, 0xFFCEC2AF);
            return;
        }

        int rows = Math.min(panel.roster().size(), Math.clamp((height - 42) / 11, 1, DISPLAY_LIMIT));
        for (int i = 0; i < rows; i++) {
            Member staff = panel.roster().get(i);
            String role = staff.role().label;
            int by = y + 20 + 11 * i;
            int roleWidth = client.textRenderer.getWidth(role);
            draw.fill(x+7, by+2, x+10, by+5, 0xFF75D795);
            draw.drawTextWithShadow(client.textRenderer, client.textRenderer.trimToWidth(staff.name(), w - 24 - roleWidth),
                x+14, by, 0xFFF9ECDD);
            draw.drawTextWithShadow(client.textRenderer, role, x + w - 7 - roleWidth, by, accent);
        }
        if (panel.roster().size() > rows) {
            draw.drawTextWithShadow(client.textRenderer, "+" + (panel.roster().size() - rows),
                x + 7, y + 20 + rows * 11, accent);
        }
    }

    private static Snapshot activeSnapshot(boolean editing) {
        if (editing && (!snapshot.available() || snapshot.roster().isEmpty())) return PREVIEW;
        return snapshot;
    }
}
