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
            String name = screen.getClass().getName();
            if (!name.equals("eu.away.client.FriendsScreen") && !name.equals("eu.away.cosmetics.FriendsScreen")) return;
            int panelWidth = Math.min(430, width - 16);
            int right = (width + panelWidth) / 2;
            BadgeButton button = new BadgeButton(right - 86, 33, 75, 14, "Tab badge", false,
                () -> client.setScreen(new BadgeSettingsScreen(screen)));
            button.setTooltip(Tooltip.of(Text.literal("Manage your Glow badge in the player list")));
            Screens.getButtons(screen).add(button);
        });
    }

    static void openAccount(MinecraftClient client, Screen friends, Screen parent) {
        try {
            Class<?> type = Class.forName(friends.getClass().getPackageName() + ".GlowAccountScreen");
            Constructor<?> constructor = type.getDeclaredConstructor(Screen.class);
            constructor.setAccessible(true);
            client.setScreen((Screen) constructor.newInstance(parent));
        } catch (ReflectiveOperationException error) {
            LoggerFactory.getLogger("Glow Tab").error("Could not open Glow Account", error);
            client.setScreen(friends);
        }
    }
}
