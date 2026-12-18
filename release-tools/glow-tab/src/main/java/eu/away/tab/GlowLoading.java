package eu.away.tab;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.util.Identifier;

public final class GlowLoading {
    private static final Identifier RING = Identifier.of("glow_tab", "textures/gui/loading-ring.png");
    private static final Identifier ARC = Identifier.of("glow_tab", "textures/gui/loading-arc.png");
    private static final int TEXTURE_SIZE = 192;

    private GlowLoading() {}

    public static boolean enabled() {
        return WorkspacePalette.customTransitions();
    }

    public static int statusY(int height) {
        return centerY(height) + radius(height) + 10;
    }

    public static void transitionMark(DrawContext draw, int x, int y, int radius, boolean animate) {
        var screen = MinecraftClient.getInstance().currentScreen;
        if (screen instanceof LevelLoadingScreen || screen instanceof ConnectScreen) {
            y = centerY(screen.height);
            radius = radius(screen.height);
        }
        mark(draw, x, y, radius, animate);
    }

    public static void mark(DrawContext draw, int x, int y, int radius, boolean animate) {
        int accent = WorkspacePalette.current().color(0xDBADFF, 0xFFD87E);
        int size = radius * 2;
        GlowBrand.logo(draw, x, y, Math.max(12, size - 13));
        texture(draw, RING, x, y, size, 0x34000000 | accent);
        if (!animate) return;

        double phase = (System.nanoTime() % 1_280_000_000L) / 1_280_000_000d;
        var matrices = draw.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x, y).rotate((float)(phase * Math.TAU));
            texture(draw, ARC, 0, 0, size, 0xFF000000 | accent);
        } finally {
            matrices.popMatrix();
        }
    }

    private static void texture(DrawContext draw, Identifier texture, int x, int y, int size, int color) {
        draw.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x - size / 2, y - size / 2,
            0, 0, size, size, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, color);
    }

    private static int centerY(int height) {
        return height / 2 - 20;
    }

    private static int radius(int height) {
        return Math.clamp((height - 50) / 5, 14, 33);
    }
}
