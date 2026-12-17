package eu.away.tab;

import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryStack;
import org.slf4j.LoggerFactory;

public final class GlowBrand {
    private static final String[] MARK = {
        "..HHHHH..", ".HLWWWWS.", "HLWSSSS..", "HWL......",
        "HWL..WWWL", "HWL...HLW", ".HWLLLLWS", "..SSSSSS."
    };
    private static final int[] WINDOW_SIZES = {16, 32, 48};

    private GlowBrand() {}

    static void setWindowIcon(MinecraftClient client) {
        int platform = GLFW.glfwGetPlatform();
        if (platform == GLFW.GLFW_PLATFORM_COCOA || platform == GLFW.GLFW_PLATFORM_WAYLAND) return;
        try (var stack = MemoryStack.stackPush()) {
            var icons = GLFWImage.malloc(WINDOW_SIZES.length, stack);
            for (int i = 0; i < WINDOW_SIZES.length; i++) {
                String path = "/assets/glow_tab/textures/gui/window-" + WINDOW_SIZES[i] + ".png";
                try (InputStream input = GlowBrand.class.getResourceAsStream(path)) {
                    if (input == null) throw new IOException("Missing " + path);
                    try (var image = NativeImage.read(input)) {
                        int width = image.getWidth(), height = image.getHeight();
                        var rgba = stack.malloc(width * height * 4);
                        for (int y = 0; y < height; y++) {
                            for (int x = 0; x < width; x++) {
                                int color = image.getColorArgb(x, y);
                                rgba.put((byte) (color >> 16)).put((byte) (color >> 8))
                                    .put((byte) color).put((byte) (color >>> 24));
                            }
                        }
                        rgba.flip();
                        icons.get(i).set(width, height, rgba);
                    }
                }
            }
            GLFW.glfwSetWindowIcon(client.getWindow().getHandle(), icons);
        } catch (IOException | RuntimeException error) {
            LoggerFactory.getLogger("Glow").warn("Could not set the Glow window icon", error);
        }
    }

    public static void drawSplashMark(DrawContext context, int cx, int cy, int radius) {
        mark(context, cx, cy, Math.clamp(radius / 5, 2, 8), WorkspacePalette.current() == WorkspacePalette.GOLD);
    }

    static void mark(DrawContext context, int cx, int cy, int scale, boolean gold) {
        int x = cx - 9 * scale / 2;
        int y = cy - 4 * scale;
        int edge = gold ? 0xFFEAB755 : 0xFFC59AF9;
        for (int i = 4; i > 0; i--) {
            int pad = i * Math.max(1, scale / 2);
            context.fill(x - pad, y - pad, x + 9 * scale + pad, y + 8 * scale + pad,
                (20 - i * 3) << 24 | edge & 0xFFFFFF);
        }
        for (int row = 0; row < MARK.length; row++) {
            for (int col = 0; col < MARK[row].length(); col++) {
                char tone = MARK[row].charAt(col);
                int color = switch (tone) {
                    case 'H' -> gold ? 0xFFFFE6A1 : 0xFFE9D5FF;
                    case 'W' -> gold ? 0xFFFFC757 : 0xFFDAB3FF;
                    case 'L' -> gold ? 0xFFE19833 : 0xFFAB76E7;
                    case 'S' -> gold ? 0xFF906023 : 0xFF7139B3;
                    default -> 0;
                };
                if (color == 0) continue;
                int left = x + col * scale, top = y + row * scale;
                context.fill(left, top, left + scale, top + scale, color);
            }
        }
    }
}
