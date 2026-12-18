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

    private static final Map<ClickableWidget, Float> hover = new IdentityHashMap<>();
    private static final List<ClickableWidget> primary = new ArrayList<>();
    private static final List<ClickableWidget> secondary = new ArrayList<>();
    private static List<ClickableWidget> lastButtons = List.of();
    private static Screen current;
    private static ClickableWidget credits;
    private static int brandY, brandSize;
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

        int center = width / 2;
        int markCenter = brandY + 6 * brandSize;
        GlowBrand.emblem(context, center, markCenter, brandSize, gold, animation);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(center, markCenter + 7 * brandSize + 4);
            float scale = height < 205 ? 1f : 1.28f;
            matrices.scale(scale, scale);
            var title = Text.literal(EDITION).formatted(Formatting.BOLD);
            context.drawCenteredTextWithShadow(client.textRenderer, title, 0, 0, 0xFFFAF5FF);
        } finally {
            matrices.popMatrix();
        }

        for (var button : primary) drawButton(context, client, button, mx, my, true, ease, accent, gold);
        for (var button : secondary) drawButton(context, client, button, mx, my, false, ease, accent, gold);
        if (credits != null && credits.visible) {
            int color = credits.isFocused() || credits.isMouseOver(mx, my) ? 0xFFF9F2FF : 0xFFB7A8CC;
            drawFitted(context, client, credits.getMessage().getString(), credits.getX(), credits.getY(),
                credits.getWidth(), color);
        }
        String version = EDITION_VERSION.isBlank() ? EDITION : EDITION + " " + EDITION_VERSION;
        context.drawTextWithShadow(client.textRenderer, client.textRenderer.trimToWidth(version, width / 2 - 11),
            8, height - 12, theme.color(0xFFBAA9D0, 0xFFD8BC89));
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
                case "menu.singleplayer", "menu.multiplayer", "menu.online", "menu.options", "menu.quit", "menu.playdemo"
                    -> primary.add(button);
                case "title.credits" -> credits = button;
                default -> secondary.add(button);
            }
        }

        // Keep the game routes in a fixed order even when another mod inserts title buttons.
        var routes = List.of("menu.singleplayer", "menu.playdemo", "menu.multiplayer", "menu.online", "menu.options", "menu.quit");
        primary.sort(java.util.Comparator.comparingInt(button -> routes.indexOf(
            ((TranslatableTextContent) button.getMessage().getContent()).getKey())));
        for (var it = secondary.iterator(); it.hasNext();) {
            var button = it.next();
            if (button.getMessage().getString().equals("Glow menu")) {
                primary.add(button);
                it.remove();
                break;
            }
        }
        int width = screen.width, height = screen.height;
        int panelWidth = Math.min(width - 16, Math.clamp(width / 4, 116, 188));
        int panelX = (width - panelWidth) / 2;
        int columns = Math.min(3, Math.max(1, (width - 16) / 100));
        int utilityRows = (secondary.size() + columns - 1) / columns;
        int utilityHeight = utilityRows == 0 ? 0 : utilityRows * 14 + 2;
        int freeHeight = height - 18 - utilityHeight;
        brandSize = Math.clamp((freeHeight - primary.size() * 13 - 21) / 15, 2, 6);
        int header = 13 * brandSize + 20;
        int step = Math.clamp((freeHeight - header - 16) / Math.max(1, primary.size()), 9, 22);
        int clusterHeight = header + primary.size() * step;
        brandY = Math.max(5, (freeHeight - clusterHeight) / 2);
        int start = brandY + header;
        for (int i = 0; i < primary.size(); i++) {
            position(primary.get(i), panelX, start + i * step, panelWidth, step - 3);
        }

        int cell = Math.min(110, (width - 20 - (columns - 1) * 4) / columns);
        int utilityTop = height - 16 - utilityHeight;
        for (int i = 0; i < secondary.size(); i++) {
            int inRow = Math.min(columns, secondary.size() - i / columns * columns);
            int rowWidth = inRow * cell + (inRow - 1) * 4;
            int x = (width - rowWidth) / 2 + i % columns * (cell + 4);
            position(secondary.get(i), x, utilityTop + i / columns * 14, cell, 12);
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
        draw.fillGradient(0, 0, w, h, 0x22110B1B, 0x80080611);
        if (gold) draw.fillGradient(0, 0, w, h, 0x3A382312, 0x27230F04);

        int motes = Math.min(20, w / 20);
        for (int i = 0; i < motes; i++) {
            double orbit = seconds * (.012 + i % 4 * .002) + i * .193;
            int px = 2 + (int) ((w - 4) * (orbit - Math.floor(orbit)));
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
        int radius = main ? Math.min(5, h / 3) : 2;
        int edge = lerp(gold ? 0xC7745430 : 0xC771538B, accent, .15f + .85f * glow);
        int surface = gold ? 0xE6271C15 : 0xE41E152B;
        if (glow > .03f) {
            for (int pad = 3; pad >= 1; pad--) {
                int light = (int) (glow * 23 / pad) << 24 | accent & 0xFFFFFF;
                GlowBrand.surface(draw, x - pad, y - pad, w + pad * 2, h + pad * 2, radius + pad, light);
            }
        }
        GlowBrand.surface(draw, x, y, w, h, radius, edge);
        GlowBrand.surface(draw, x + 1, y + 1, w - 2, h - 2, Math.max(1, radius - 1),
            lerp(surface, accent, glow * .26f));
        int color = button.active ? lerp(0xFFDCCFE9, 0xFFFFF6FF, .38f + glow * .62f) : 0xFFAB9FB6;
        var font = client.textRenderer;
        String label = button.getMessage().getString();
        int measured = font.getWidth(label);
        float scale = Math.clamp((w - 8f) / Math.max(1, measured), .75f, 1f);
        int fittedWidth = (int) ((w - 8) / scale);
        if (measured > fittedWidth) label = font.trimToWidth(label, fittedWidth - font.getWidth("…")) + "…";
        var matrices = draw.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x + w / 2f, y + (h - 8 * scale) / 2);
            matrices.scale(scale, scale);
            draw.drawCenteredTextWithShadow(font, label, 0, 0, color);
        } finally {
            matrices.popMatrix();
        }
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
