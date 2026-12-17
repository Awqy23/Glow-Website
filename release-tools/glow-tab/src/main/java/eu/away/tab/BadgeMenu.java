package eu.away.tab;

import java.lang.reflect.Constructor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.text.Text;
import org.slf4j.LoggerFactory;

final class BadgeMenu {
    private BadgeMenu() {
    }

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            BadgeButton button = switch (screen.getClass().getName()) {
                case "eu.away.client.AwayScreen" -> shortcut(client, screen, 14, 12, 23, 23);
                case "eu.away.client.ModuleStudioScreen", "eu.away.cosmetics.CosmeticsStudioScreen" -> {
                    int panelWidth = Math.min(660, width - 18);
                    int queryWidth = Math.min(205, panelWidth / 2 - 20);
                    int searchX = (width + panelWidth) / 2 - queryWidth - 27;
                    yield shortcut(client, screen, searchX - 23, 16, 19, 20);
                }
                case "eu.away.cosmetics.CosmeticsScreen" -> {
                    int panelWidth = Math.min(380, width - 18);
                    int step = Math.min(26, Math.max(19, (height - 82) / 5));
                    int top = Math.max(4, (height - (58 + step * 5)) / 2);
                    yield shortcut(client, screen, (width - panelWidth) / 2 + 12, top + 5, 23, 18);
                }
                default -> null;
            };
            if (button != null) {
                Screens.getButtons(screen).add(button);
            }
        });
    }

    private static BadgeButton shortcut(MinecraftClient client, Screen screen, int x, int y, int width, int height) {
        BadgeButton button = new BadgeButton(x, y, width, height, "Tab badge", true,
            () -> client.setScreen(new BadgeSettingsScreen(screen)));
        button.setIcon(BadgeIcons.icon(GlowTab.Badge.STANDARD));
        button.setTooltip(Tooltip.of(Text.literal("Tab badge and visibility")));
        return button;
    }

    static void openAccount(MinecraftClient client, Screen menu, Screen parent) {
        try {
            Class<?> type = Class.forName(WorkspaceData.CLIENT ? "eu.away.client.GlowAccountScreen" : "eu.away.cosmetics.GlowAccountScreen");
            Constructor<?> constructor = type.getDeclaredConstructor(Screen.class);
            constructor.setAccessible(true);
            client.setScreen((Screen) constructor.newInstance(parent));
        } catch (ReflectiveOperationException error) {
            LoggerFactory.getLogger("Glow Tab").error("Could not open Glow Account", error);
        }
    }
}
