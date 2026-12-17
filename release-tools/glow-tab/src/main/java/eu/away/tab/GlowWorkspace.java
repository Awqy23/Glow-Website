package eu.away.tab;

import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;

final class GlowWorkspace {
    private static boolean recovered;

    private GlowWorkspace() {}

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof GameMenuScreen pause && pause.shouldShowMenu() && client.getCurrentServerEntry() != null) {
                Screens.getButtons(screen).add(new BadgeButton(7, 7, 75, 18, "Quick Join", true,
                    () -> client.setScreen(new WorkspaceScreen(screen, WorkspaceScreen.Page.SERVERS))));
                return;
            }
            if (!WorkspaceNative.isRoot(screen)) return;
            if (WorkspaceData.current.customLayout) {
                client.send(() -> {
                    if (client.currentScreen == screen && WorkspaceData.current.customLayout) {
                        client.setScreen(new ModuleCanvas(screen, false, false));
                    }
                });
            }

            var search = screen.children().stream().filter(TextFieldWidget.class::isInstance)
                .map(TextFieldWidget.class::cast).findFirst().orElse(null);
            int x;
            int y;
            if (search != null && search.getWidth() > 68) {
                x = search.getX();
                y = search.getY();
                search.setX(x + 43);
                search.setWidth(search.getWidth() - 43);
            } else if (search != null) {
                x = Math.max(8, width - 49);
                y = Math.max(4, height - 19);
            } else {
                int panel = Math.min(380, width - 18);
                int step = Math.min(26, Math.max(19, (height - 82) / 5));
                x = (width - panel) / 2 + 38;
                y = Math.max(4, (height - (58 + step * 5)) / 2) + 5;
            }
            Screens.getButtons(screen).add(new BadgeButton(x, y, 39, 18, "Glow", true,
                () -> client.setScreen(new WorkspaceScreen(screen, WorkspaceScreen.Page.HOME))));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (recovered) return;
            recovered = true;
            restoreProfile(client);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerInfo server = handler.getServerInfo();
            if (server == null) return;
            WorkspaceData.Look profile = WorkspaceData.current.profiles.get(serverKey(server.address));
            if (profile == null) return;
            WorkspaceData.current.restoreOnStart = WorkspaceNative.capture(client, true);
            if (WorkspaceData.save()) WorkspaceNative.apply(client, profile, true);
            else WorkspaceData.current.restoreOnStart = null;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> restoreProfile(client));
    }

    private static void restoreProfile(MinecraftClient client) {
        var saved = WorkspaceData.current.restoreOnStart;
        if (saved == null) return;
        WorkspaceNative.apply(client, saved, true);
        WorkspaceData.current.restoreOnStart = null;
        WorkspaceData.save();
    }

    static String serverKey(String address) {
        if (!ServerAddress.isValid(address)) return address.trim().toLowerCase(Locale.ROOT);
        ServerAddress parsed = ServerAddress.parse(address);
        return parsed.getAddress().toLowerCase(Locale.ROOT) + ":" + parsed.getPort();
    }
}
