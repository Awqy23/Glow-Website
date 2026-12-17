package eu.away.tab;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

public final class GlowHome {
    private static final Identifier AURORA = Identifier.of("glow_tab", "textures/gui/home-aurora.png");
    private static final int ART_WIDTH = 1280, ART_HEIGHT = 720;
    private static final String EDITION = WorkspaceData.CLIENT ? "Glow Client" : "Glow Cosmetics";
    private static final String EDITION_VERSION = version(WorkspaceData.CLIENT ? "away" : "glow_cosmetics");
    private static final String GAME_VERSION = version("minecraft");

    private static final Map<ClickableWidget, Float> hover = new IdentityHashMap<>();
    private static final List<ClickableWidget> primary = new ArrayList<>();
    private static final List<ClickableWidget> secondary = new ArrayList<>();
    private static List<ClickableWidget> lastButtons = List.of();
    private static Screen current;
    private static ClickableWidget credits;
    private static int panelX, panelWidth, brandY;
    private static int lastWidth, lastHeight;
    private static long lastFrame;

    private GlowHome() {}

    static void install() {
        ClientLifecycleEvents.CLIENT_STARTED.register(GlowBrand::setWindowIcon);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof TitleScreen)) return;
            Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Glow menu"),
                button -> client.setScreen(new GlowHub(screen))).dimensions(8, 8, 80, 18).build());
            if (WorkspacePalette.customHome()) layout(screen, Screens.getButtons(screen));
            ScreenEvents.remove(screen).register(removed -> {
                if (current != removed) return;
                current = null;
                credits = null;
                lastButtons = List.of();
                hover.clear();
                primary.clear();
                secondary.clear();
            });
        });
    }

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod)
            .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    public static void render(DrawContext context, MinecraftClient client, Screen screen, int mx, int my) {
        int width = screen.width, height = screen.height;
        var buttons = Screens.getButtons(screen);
        if (screen != current || width != lastWidth || height != lastHeight || !buttons.equals(lastButtons)) {
            layout(screen, buttons);
        }
        long now = System.nanoTime();
        float ease = lastFrame == 0 ? 1f : (float) (1 - Math.exp(-Math.min((now - lastFrame) / 1e9, .12) * 15));
        double animation = (now % 80_000_000_000L) / 1e9;
        lastFrame = now;
        var theme = WorkspacePalette.current();
        boolean gold = theme == WorkspacePalette.GOLD;
        int accent = WorkspacePalette.titleAccent(theme.color(0xFFC391FF, 0xFFE9B853));
        drawScene(context, width, height, mx, my, animation, gold);

        int brandSize = height < 157 ? 2 : 3;
        int brandCenter = brandY + 4 * brandSize;
        GlowBrand.mark(context, panelX + 5 * brandSize, brandCenter, brandSize, gold);
        int titleX = panelX + 12 * brandSize + 4;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(titleX, brandY + 3);
            float scale = brandSize == 2 ? 1.15f : 1.52f;
            matrices.scale(scale, scale);
            context.drawTextWithShadow(client.textRenderer, Text.literal(EDITION).formatted(Formatting.BOLD), 0, 0,
                0xFFFAF5FF);
        } finally {
            matrices.popMatrix();
        }
        if (brandSize > 2) {
            context.drawTextWithShadow(client.textRenderer, "Minecraft " + GAME_VERSION, titleX, brandY + 19,
                theme.color(0xFFC7B7DD, 0xFFE3CD9C));
        }
        context.fill(panelX, brandY + 8 * brandSize + 5, panelX + panelWidth,
            brandY + 8 * brandSize + 6, 0x58000000 | accent & 0xFFFFFF);

        for (var button : primary) drawButton(context, client, button, mx, my, true, ease, accent, gold);
        for (var button : secondary) drawButton(context, client, button, mx, my, false, ease, accent, gold);
        if (credits != null && credits.visible) {
            int color = credits.isFocused() || credits.isMouseOver(mx, my) ? 0xFFF9F2FF : 0xFFB7A8CC;
            drawFitted(context, client, credits.getMessage().getString(), credits.getX(), credits.getY(),
                credits.getWidth(), color);
        }
        String version = EDITION_VERSION.isBlank() ? EDITION : EDITION + " " + EDITION_VERSION;
        context.drawTextWithShadow(client.textRenderer, client.textRenderer.trimToWidth(version, width / 2 - 11),
            panelX, height - 12, theme.color(0xFFBAA9D0, 0xFFD8BC89));
    }

    private static void layout(Screen screen, List<ClickableWidget> buttons) {
        current = screen;
        lastWidth = screen.width;
        lastHeight = screen.height;
        lastButtons = List.copyOf(buttons);
        lastFrame = 0;
        hover.clear();
        primary.clear();
        secondary.clear();
        credits = null;
        for (var button : buttons) {
            if (!button.visible) continue;
            String key = button.getMessage().getContent() instanceof TranslatableTextContent content
                ? content.getKey() : "";
            switch (key) {
                case "menu.singleplayer", "menu.multiplayer", "menu.playdemo" -> primary.add(button);
                case "title.credits" -> credits = button;
                default -> secondary.add(button);
            }
        }

        int width = screen.width, height = screen.height;
        panelX = width < 285 ? 8 : Math.clamp(width / 14, 14, 42);
        panelWidth = width < 285 ? width - 16 : Math.min(247, Math.max(Math.min(190, width - panelX - 10), width * 44 / 100));
        int rows = primary.size() + (secondary.size() + 1) / 2;
        int available = height - 17;
        int header = height < 157 ? 24 : 34;
        brandY = Math.max(4, Math.min(height / 10, available - header - rows * 11));
        int start = brandY + header;
        int step = Math.clamp((available - start) / Math.max(1, rows), 10, 25);
        int buttonHeight = step - (step < 14 ? 1 : 4);
        int half = (panelWidth - 5) / 2;
        for (int i = 0; i < primary.size(); i++) {
            position(primary.get(i), panelX, start + i * step, panelWidth, buttonHeight);
        }
        int secondaryTop = start + primary.size() * step;
        for (int i = 0; i < secondary.size(); i++) {
            position(secondary.get(i), panelX + i % 2 * (half + 5), secondaryTop + i / 2 * step,
                half, buttonHeight);
        }
        if (credits != null) {
            int length = Math.min(width / 2 - 8, credits.getWidth());
            position(credits, width - length - 8, height - 12, length, 10);
        }
    }

    private static void position(ClickableWidget button, int x, int y, int w, int h) {
        button.setX(x);
        button.setY(y);
        button.setDimensions(w, h);
    }

    private static void drawScene(DrawContext draw, int w, int h, int mx, int my, double seconds, boolean gold) {
        float cover = Math.max((float) w / ART_WIDTH, (float) h / ART_HEIGHT) * 1.045f;
        int dw = (int) Math.ceil(ART_WIDTH * cover), dh = (int) Math.ceil(ART_HEIGHT * cover);
        int x = (w - dw) / 2 + (int) (Math.sin(seconds * .36) * 2 - (mx - w / 2f) / Math.max(1, w) * 5);
        int y = (h - dh) / 2 + (int) (Math.cos(seconds * .31) * 2 - (my - h / 2f) / Math.max(1, h) * 5);
        draw.drawTexture(RenderPipelines.GUI_TEXTURED, AURORA, x, y, 0, 0,
            dw, dh, ART_WIDTH, ART_HEIGHT, ART_WIDTH, ART_HEIGHT, gold ? 0xFFFFCFAB : 0xFFFFFFFF);
        draw.fillGradient(0, 0, w, h, 0x20110B1B, 0x9C080611);
        if (gold) draw.fillGradient(0, 0, w, h, 0x3A382312, 0x27230F04);

        int motes = Math.min(20, w / 20);
        for (int i = 0; i < motes; i++) {
            double orbit = seconds * (.012 + i % 4 * .002) + i * .193;
            int px = w / 2 + (int) ((w / 2 - 2) * (orbit - Math.floor(orbit)));
            int py = (int) ((.22 + (i * 13 % 47) / 100.0) * h + Math.sin(seconds * .66 + i) * 3);
            int alpha = 18 + (int) ((Math.sin(seconds * 1.12 + i * 2) + 1) * 26);
            draw.fill(px, py, px + 1, py + 1, alpha << 24 | (gold ? 0xFFDDA4 : 0xD6B8FF));
        }
    }

    private static void drawButton(DrawContext draw, MinecraftClient client, ClickableWidget button, int mx, int my,
                                   boolean main, float ease, int accent, boolean gold) {
        if (!button.visible) return;
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        boolean focused = button.active && (button.isFocused() || button.isMouseOver(mx, my));
        float old = hover.getOrDefault(button, 0f);
        float glow = old + ((focused ? 1f : 0f) - old) * ease;
        hover.put(button, glow);
        int base = gold ? 0xFF6D4B2B : 0xFF59436F;
        int line = lerp(base, accent, .10f + .9f * glow);
        if (glow > .03f) {
            int intensity = (int) (glow * 56);
            for (int band = 3; band > 0; band--) {
                int color = (intensity / band) << 24 | accent & 0xFFFFFF;
                draw.fill(x - band, y - band, x + w + band, y + h + band, color);
            }
        }
        draw.fill(x, y, x + w, y + h, line);
        int top = gold ? (main ? 0xE545301B : 0xEA291C13) : (main ? 0xE533244A : 0xEA1D172B);
        int bottom = gold ? 0xEC1E160D : 0xEC151020;
        int tint = lerp(top, 0xFF000000 | accent & 0xFFFFFF, glow * .25f);
        draw.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, tint, bottom);
        if (main) {
            draw.fill(x + 1, y + 2, x + 3, y + h - 2, line);
            draw.drawTextWithShadow(client.textRenderer, "›", x + w - 10, y + (h - 8) / 2, line);
        }
        int color = button.active ? lerp(0xFFEDE4F9, 0xFFFFF6FF, glow) : 0xFFAB9FB6;
        int inset = main ? 8 : 5;
        drawFitted(draw, client, button.getMessage().getString(), x + inset, y + (h - 8) / 2,
            w - inset * 2 - (main ? 8 : 0), color);
    }

    private static void drawFitted(DrawContext draw, MinecraftClient client, String label, int x, int y, int width, int color) {
        var font = client.textRenderer;
        if (font.getWidth(label) <= width) {
            draw.drawTextWithShadow(font, label, x, y, color);
            return;
        }
        float scale = Math.max(.78f, (float) width / font.getWidth(label));
        int scaledWidth = (int) (width / scale);
        String fitted = font.getWidth(label) <= scaledWidth ? label
            : font.trimToWidth(label, scaledWidth - font.getWidth("…")) + "…";
        var matrices = draw.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x, y + (1 - scale) * 4);
            matrices.scale(scale, scale);
            draw.drawTextWithShadow(font, fitted, 0, 0, color);
        } finally {
            matrices.popMatrix();
        }
    }

    private static int lerp(int a, int b, float t) {
        return channel(a, b, t, 24) << 24 | channel(a, b, t, 16) << 16
            | channel(a, b, t, 8) << 8 | channel(a, b, t, 0);
    }

    private static int channel(int a, int b, float t, int shift) {
        int from = a >>> shift & 255, to = b >>> shift & 255;
        return Math.round(from + (to - from) * t);
    }
}
