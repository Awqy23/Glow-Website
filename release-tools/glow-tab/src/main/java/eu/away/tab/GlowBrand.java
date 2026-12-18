package eu.away.tab;

import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryStack;
import org.slf4j.LoggerFactory;

public final class GlowBrand {
    private static final Identifier LOGO = Identifier.of("glow_tab", "textures/gui/glow-logo.png");
    private static final Identifier SMALL_LOGO = Identifier.of("glow_tab", "textures/gui/window-32.png");
    private static final Identifier HALO = Identifier.of("glow_tab", "textures/gui/glow-halo.png");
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
        logo(context, cx, cy, Math.clamp(radius * 2, 24, 112));
    }

    static void emblem(DrawContext context, int cx, int cy, int scale, boolean gold, double seconds) {
        int size = 12 * scale;
        int accent = gold ? 0xFFD071 : 0xC68AFD;
        int alpha = 154 + (int)(38 * Math.sin(seconds * 1.55));
        texture(context, HALO, cx, cy, size + 8, 256, alpha << 24 | accent);
        logo(context, cx, cy, size);
    }

    static void logo(DrawContext context, int cx, int cy, int size) {
        if (size <= 32) texture(context, SMALL_LOGO, cx, cy, size, 32, 0xFFFFFFFF);
        else texture(context, LOGO, cx, cy, size, 256, 0xFFFFFFFF);
    }

    private static void texture(DrawContext context, Identifier asset, int cx, int cy, int size,
                                int resolution, int color) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, asset, cx - size / 2, cy - size / 2,
            0, 0, size, size, resolution, resolution, resolution, resolution, color);
    }

    static void surface(DrawContext draw, int x, int y, int w, int h, int corner, int color) {
        for (int row = 0; row < corner; row++) {
            int inset = corner - row;
            draw.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
            draw.fill(x + inset, y + h - row - 1, x + w - inset, y + h - row, color);
        }
        draw.fill(x, y + corner, x + w, y + h - corner, color);
    }
}
