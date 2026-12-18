package eu.away.tab;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class GlowHub extends Screen {
    private final Screen parent;
    private int centerY;
    private int brandScale;

    public GlowHub() {
        this(null);
    }

    GlowHub(Screen parent) {
        super(Text.literal(WorkspaceData.CLIENT ? "Glow Client" : "Glow Cosmetics"));
        this.parent = parent;
    }

    @Override protected void init() {
        int mainWidth = Math.min(234, width - 18);
        int shortcutWidth = Math.min(42, (mainWidth - 16) / 5);
        int spacing = 4;
        int stripWidth = shortcutWidth * 5 + spacing * 4;
        brandScale = height >= 190 ? 3 : 2;
        centerY = height / 2;
        addDrawableChild(new HubButton((width - mainWidth) / 2, centerY + 1, mainWidth, 20,
            WorkspaceData.CLIENT ? "Cheat Menu" : "Modules", null,
            () -> client.setScreen(WorkspaceNative.moduleMenu(this))));

        int left = (width - stripWidth) / 2;
        shortcut(left, shortcutWidth, Icon.CLIPS, "Clips", () -> nativeScreen("GlowClipsScreen"));
        left += shortcutWidth + spacing;
        shortcut(left, shortcutWidth, Icon.COSMETICS, "Cosmetics",
            () -> client.setScreen(new WorkspaceScreen(this, WorkspaceScreen.Page.LOCKER)));
        left += shortcutWidth + spacing;
        shortcut(left, shortcutWidth, Icon.PREMIUM, "Premium",
            () -> client.setScreen(new GlowHubSection(this, GlowHubSection.Page.PREMIUM)));
        left += shortcutWidth + spacing;
        shortcut(left, shortcutWidth, Icon.EMOTES, "Emotes",
            () -> client.setScreen(new GlowHubSection(this, GlowHubSection.Page.EMOTES)));
        left += shortcutWidth + spacing;
        shortcut(left, shortcutWidth, Icon.FRIENDS, "Friends", () -> nativeScreen("FriendsScreen"));
    }

    private void shortcut(int x, int w, Icon icon, String name, Runnable onClick) {
        addDrawableChild(new HubButton(x, centerY + 26, w, 33, name, icon, onClick));
    }

    private void nativeScreen(String name) {
        client.setScreen(WorkspaceNative.nativeScreen(name, this));
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        boolean gold = theme == WorkspacePalette.GOLD;
        int center = width / 2;
        context.fillGradient(0, 0, width, height, theme.color(0x44160C2A, 0x441F140A),
            theme.color(0xA60D0718, 0xA6110A07));
        GlowBrand.emblem(context, center, centerY - 5 - brandScale * 6, brandScale, gold,
            (System.nanoTime() % 80_000_000_000L) / 1e9);
        int lineY = centerY - 5 - brandScale * 6;
        int gap = brandScale * 6 + 8;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            float scale = Math.min(1.58f, (width - 16f - gap * 2) / 144);
            matrices.translate(center, lineY - 5 * scale);
            matrices.scale(scale, scale);
            Text glow = Text.literal("GLOW").formatted(Formatting.BOLD);
            Text edition = Text.literal(WorkspaceData.CLIENT ? "CLIENT" : "COSMETICS").formatted(Formatting.BOLD);
            context.drawTextWithShadow(textRenderer, glow, -Math.round(gap / scale) - textRenderer.getWidth(glow),
                0, theme.color(0xFFF9F2FF, 0xFFFFF3D9));
            context.drawTextWithShadow(textRenderer, edition, Math.round(gap / scale),
                0, theme.color(0xFFDAC1FB, 0xFFEAC987));
        } finally {
            matrices.popMatrix();
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override public boolean shouldPause() {
        return false;
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    private enum Icon {
        CLIPS {
            @Override void draw(DrawContext draw, int x, int y, int color) {
                stroke(draw,x,y,color,-7,-4,-7,4,0,4,0,2,6,5,6,-5,0,-2,0,-4,-7,-4);
            }
        },
        COSMETICS {
            @Override void draw(DrawContext draw, int x, int y, int color) {
                stroke(draw,x,y,color,-3,-6,-8,-3,-6,1,-4,0,-4,6,4,6,4,0,6,1,8,-3,3,-6,1,-4,-1,-4,-3,-6);
            }
        },
        PREMIUM {
            @Override void draw(DrawContext draw, int x, int y, int color) {
                GlowBrand.mark(draw, x, y, 2, true);
            }
        },
        EMOTES {
            @Override void draw(DrawContext draw, int x, int y, int color) {
                stroke(draw,x,y,color,-1,-7,2,-7,3,-5,1,-3,-1,-4,-1,-7);
                stroke(draw,x,y,color,-7,-4,-4,0,0,-1,4,0,7,-4);
                stroke(draw,x,y,color,0,-1,0,2,-3,6,-5,6);
                stroke(draw,x,y,color,0,2,3,3,5,7);
            }
        },
        FRIENDS {
            @Override void draw(DrawContext draw, int x, int y, int color) {
                stroke(draw,x,y,color,-5,-6,-2,-6,-1,-4,-2,-2,-5,-2,-6,-4,-5,-6);
                stroke(draw,x,y,color,3,-5,5,-5,6,-3,5,-1,3,-1,2,-3,3,-5);
                stroke(draw,x,y,color,-8,6,-8,3,-6,1,-1,1,1,3,1,6);
                stroke(draw,x,y,color,2,1,5,1,8,3,8,6);
            }
        };

        abstract void draw(DrawContext draw, int x, int y, int color);

        private static void stroke(DrawContext draw,int x,int y,int color,int... coords) {
            for (int i = 2; i < coords.length; i += 2) {
                int fromX = coords[i - 2], fromY = coords[i - 1];
                int dx = coords[i] - fromX, dy = coords[i + 1] - fromY;
                int steps = Math.max(Math.abs(dx), Math.abs(dy));
                for (int step = 0; step <= steps; step++) {
                    int px = x + fromX + Math.round(dx * step / (float) steps);
                    int py = y + fromY + Math.round(dy * step / (float) steps);
                    draw.fill(px, py, px + 1, py + 1, color);
                }
            }
        }
    }

    private static final class HubButton extends ClickableWidget {
        private final Runnable action;
        private final Icon icon;
        private float highlight;

        private HubButton(int x, int y, int w, int h, String label, Icon icon, Runnable action) {
            super(x, y, w, h, Text.literal(label));
            this.icon = icon;
            this.action = action;
        }

        @Override public void onClick(Click click, boolean doubled) {
            action.run();
        }

        @Override public boolean keyPressed(KeyInput input) {
            if (!active || !visible || !input.isEnterOrSpace()) return false;
            playDownSound(MinecraftClient.getInstance().getSoundManager());
            action.run();
            return true;
        }

        @Override protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }

        @Override protected void renderWidget(DrawContext draw, int mx, int my, float delta) {
            var theme = WorkspacePalette.current();
            highlight += ((isSelected() ? 1f : 0f) - highlight) * Math.clamp(delta * .62f, .07f, .6f);
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int accent = theme.color(0xFFD8B6FF, 0xFFFFD988);
            int border = theme.color(0xB8805DAB, 0xB897713D);
            int glow = Math.round(highlight * 76) << 24 | accent & 0xFFFFFF;
            if (highlight > .02f) GlowBrand.surface(draw, x - 1, y - 1, w + 2, h + 2, 5, glow);
            GlowBrand.surface(draw, x, y, w, h, 4, highlight > .22f ? accent : border);
            int surface = icon == null ? theme.color(0xED3B2858, 0xEE4A331A)
                : theme.color(0xDE211730, 0xDE2C2118);
            GlowBrand.surface(draw, x + 1, y + 1, w - 2, h - 2, 3, surface);
            if (highlight > .02f) GlowBrand.surface(draw, x + 1, y + 1, w - 2, h - 2, 3, glow);
            int textColor = theme.color(0xFFFAF1FF, 0xFFFFF4D9);
            var font = MinecraftClient.getInstance().textRenderer;
            int center = x + w / 2;
            if (icon == null) {
                draw.drawCenteredTextWithShadow(font, getMessage(), center, y + (h - 8) / 2, textColor);
                return;
            }
            icon.draw(draw, center, y + 11, textColor);
            var matrices = draw.getMatrices();
            matrices.pushMatrix();
            try {
                String label = getMessage().getString();
                float scale = Math.min(.82f, (w - 4f) / font.getWidth(label));
                matrices.translate(center, y + 23);
                matrices.scale(scale, scale);
                draw.drawCenteredTextWithShadow(font, label, 0, 0, textColor);
            } finally {
                matrices.popMatrix();
            }
        }
    }
}
