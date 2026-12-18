package eu.away.tab;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import static eu.away.tab.GlowVisualModules.Feature.*;

final class GlowNavigation {
    private static final int RANGE = 32;
    private static final int RADAR_SIZE = 65;
    private static final List<Blip> blips = new ArrayList<>();
    private static KeyBinding mapKey;
    private static ClientWorld lastWeatherWorld;
    private static int weather = -1;
    private static int radarDelay;

    private record Blip(double x, double z) {}

    private GlowNavigation() {}

    static void register(KeyBinding.Category category) {
        mapKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.glow.region_map", GLFW.GLFW_KEY_M, category));
        ClientTickEvents.END_CLIENT_TICK.register(GlowNavigation::tick);
        HudElementRegistry.addLast(Identifier.of("glow_tab", "navigation"), GlowNavigation::renderHud);
    }

    static String mapKeyLabel() {
        return mapKey == null ? "" : mapKey.getBoundKeyLocalizedText().getString();
    }

    private static void tick(MinecraftClient client) {
        while (mapKey.wasPressed()) {
            if (REGION_MAP.enabled() && client.world != null && client.currentScreen == null) {
                client.setScreen(new RegionMapScreen(null));
            }
        }
        var world = client.world;
        var player = client.player;
        if (world == null || player == null) {
            lastWeatherWorld = null;
            blips.clear();
            return;
        }
        if (RADAR.enabled() && ++radarDelay >= 4) {
            radarDelay = 0;
            blips.clear();
            for (var other : world.getPlayers()) {
                if (other == player || other.isSpectator() || other.isInvisibleTo(player)
                    || player.squaredDistanceTo(other) > RANGE * RANGE || !player.canSee(other)) continue;
                blips.add(new Blip(other.getX(), other.getZ()));
            }
        } else if (!RADAR.enabled()) {
            blips.clear();
        }
        if (!WorkspaceData.CLIENT && WEATHER.enabled()) {
            BlockPos position = player.getBlockPos();
            int state = world.isThundering() ? 3 : world.isRaining()
                ? (world.getBiome(position).value().getPrecipitation(position, world.getSeaLevel())
                    == net.minecraft.world.biome.Biome.Precipitation.SNOW ? 2 : 1)
                : 0;
            if (lastWeatherWorld == world && weather != state) {
                player.sendMessage(Text.translatable("text.glow.weather." + state), true);
            }
            weather = state;
            lastWeatherWorld = world;
        } else {
            lastWeatherWorld = null;
        }
    }

    private static void renderHud(DrawContext draw, RenderTickCounter time) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden || client.currentScreen != null) return;
        var theme = WorkspacePalette.current();
        int accent = theme.color(0xFFD8B6FF, 0xFFFFDB91);
        int right = draw.getScaledWindowWidth() - 8;
        int y = 8;
        if (RADAR.enabled()) {
            radar(draw, client, right - RADAR_SIZE, y, accent);
            y += RADAR_SIZE + 5;
        }
        if (HOTKEYS.enabled()) {
            var shortcuts = new ArrayList<String>();
            if (REGION_MAP.enabled()) shortcuts.add("Map   " + mapKeyLabel());
            if (FREELOOK.enabled()) shortcuts.add("Freelook   " + GlowVisualModules.keyLabel());
            String menuId = WorkspaceData.CLIENT ? "key.away.menu" : "key.glow_cosmetics.menu";
            for (var key : client.options.allKeys) {
                if (menuId.equals(key.getId())) {
                    shortcuts.addFirst("Glow menu   " + key.getBoundKeyLocalizedText().getString());
                    break;
                }
            }
            if (shortcuts.isEmpty()) shortcuts.add("Pause menu   Esc");
            int width = Math.max(70, shortcuts.stream().mapToInt(client.textRenderer::getWidth).max().orElse(0) + 12);
            int x = right - width;
            panel(draw, x, y, width, 16 + shortcuts.size() * 10, accent);
            draw.drawTextWithShadow(client.textRenderer, "Hotkeys", x+6, y+5, accent);
            for (int i=0; i<shortcuts.size(); i++) {
                draw.drawTextWithShadow(client.textRenderer, shortcuts.get(i), x+6, y+16+i*10, 0xFFF9F2FF);
            }
            y += 21 + shortcuts.size() * 10;
        }
        if (PREVIEW_STATS.enabled()) {
            int preset = PREVIEW_STATS.option(GlowVisualModules.STAT_PRESETS.size());
            String sample = switch (preset) {
                case 1 -> "120 FPS   28 ms";
                case 2 -> "24 FPS   180 ms";
                default -> "240 FPS   15 ms";
            };
            int width = Math.max(90, client.textRenderer.getWidth(sample) + 12);
            int x = right - width;
            panel(draw, x, y, width, 30, accent);
            draw.drawTextWithShadow(client.textRenderer, "Stats preview", x+6, y+5, accent);
            draw.drawTextWithShadow(client.textRenderer, sample, x+6, y+17, 0xFFF9F2FF);
        }
    }

    private static void radar(DrawContext draw, MinecraftClient client, int x, int y, int accent) {
        panel(draw, x, y, RADAR_SIZE, RADAR_SIZE, accent);
        draw.drawTextWithShadow(client.textRenderer, "Radar", x+5, y+5, accent);
        int cx = x + RADAR_SIZE / 2, cy = y + 38;
        draw.fill(cx - 23, cy, cx + 24, cy + 1, 0x506D6084);
        draw.fill(cx, cy - 22, cx + 1, cy + 23, 0x506D6084);
        draw.fill(cx - 1, cy - 1, cx + 2, cy + 2, accent);
        double yaw = Math.toRadians(client.player.getYaw());
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        for (var blip : blips) {
            double dx = blip.x - client.player.getX(), dz = blip.z - client.player.getZ();
            int bx = cx + (int)Math.round((-dx * cos - dz * sin) * 22 / RANGE);
            int by = cy + (int)Math.round((dx * sin - dz * cos) * 22 / RANGE);
            if (Math.abs(bx - cx) > 22 || Math.abs(by - cy) > 22) continue;
            draw.fill(bx - 1, by - 1, bx + 2, by + 2, 0xFFF7F1FF);
        }
    }

    private static void panel(DrawContext draw, int x, int y, int width, int height, int accent) {
        GlowBrand.surface(draw, x, y, width, height, 3, 0xDF151023);
        draw.fill(x+4, y, x+width-4, y+1, 0x85000000 | accent & 0xFFFFFF);
    }
}
