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

    static void emblem(DrawContext context, int cx, int cy, int scale, boolean gold, double seconds) {
        int half = scale * 6;
        int size = half * 2;
        int accent = gold ? 0xFFD071 : 0xCB9CFF;
        int pulse = 21 + (int) (9 * Math.sin(seconds * 1.55));
        for (int halo = 3; halo >= 1; halo--) {
            int padding = halo * 2;
            surface(context, cx - half - padding, cy - half - padding, size + padding * 2, size + padding * 2,
                scale * 3 + padding, (pulse / halo) << 24 | accent);
        }
        surface(context, cx - half, cy - half, size, size, scale * 3, 0xCD000000 | accent);
        surface(context, cx - half + 1, cy - half + 1, size - 2, size - 2, scale * 3 - 1,
            gold ? 0xF32C1E19 : 0xF1231836);
        mark(context, cx, cy, scale, gold);
        int spark = cx + half - scale * 2;
        int top = cy - half + scale;
        context.fill(spark - 1, top, spark + 2, top + 1, 0xFF000000 | accent);
        context.fill(spark, top - 1, spark + 1, top + 2, 0xFFF9EFFF);
    }

    static void surface(DrawContext draw, int x, int y, int w, int h, int corner, int color) {
        for (int row = 0; row < corner; row++) {
            int inset = corner - row;
            draw.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
            draw.fill(x + inset, y + h - row - 1, x + w - inset, y + h - row, color);
        }
        draw.fill(x, y + corner, x + w, y + h - corner, color);
    }

    static void mark(DrawContext context, int cx, int cy, int scale, boolean gold) {
        int x = cx - 9 * scale / 2;
        int y = cy - 4 * scale;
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
