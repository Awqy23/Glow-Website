package eu.away.tab;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class GlowHub extends Screen {
    private int panelX;
    private int panelY;
    private int panelWidth;
    private boolean compact;
    private final Screen parent;

    public GlowHub() {
        this(null);
    }

    GlowHub(Screen parent) {
        super(Text.literal(WorkspaceData.CLIENT ? "Glow Client" : "Glow Cosmetics"));
        this.parent = parent;
    }

    @Override protected void init() {
        panelWidth = Math.min(388, width - 18);
        compact = panelWidth < 310;
        int panelHeight = compact ? 158 : 134;
        panelX = (width - panelWidth) / 2;
        panelY = Math.max(4, (height - panelHeight) / 2);
        int right = panelX + panelWidth;
        small("Close", right - 53, panelY + 9, 44, this::close);
        var modules = new BadgeButton(panelX + 10, panelY + 43, panelWidth - 20, 25,
            WorkspaceData.CLIENT ? "Cheat Menu" : "Modules", true,
            () -> client.setScreen(WorkspaceNative.moduleMenu(this)));
        addDrawableChild(modules);
        int columns = compact ? 2 : 3;
        int cell = (panelWidth - 20 - (columns - 1) * 5) / columns;
        card(0, columns, cell, "▶", "Clips", () -> nativeScreen("GlowClipsScreen"));
        card(1, columns, cell, "◇", "Cosmetics", () -> client.setScreen(new WorkspaceScreen(this, WorkspaceScreen.Page.LOCKER)));
        card(2, columns, cell, BadgeIcons.icon(GlowTab.Badge.PREMIUM), "Premium",
            () -> client.setScreen(new GlowHubSection(this, GlowHubSection.Page.PREMIUM)));
        card(3, columns, cell, "♪", "Emotes", () -> client.setScreen(new GlowHubSection(this, GlowHubSection.Page.EMOTES)));
        card(4, columns, cell, "+", "Friends", () -> nativeScreen("FriendsScreen"));
        card(5, columns, cell, "≡", "Settings", () -> client.setScreen(new WorkspaceScreen(this, WorkspaceScreen.Page.HOME)));
    }

    private void nativeScreen(String name) {
        client.setScreen(WorkspaceNative.nativeScreen(name, this));
    }

    private void card(int index, int columns, int cell, String icon, String label, Runnable action) {
        card(index, columns, cell, Text.literal(icon), label, action);
    }

    private void card(int index, int columns, int cell, Text icon, String label, Runnable action) {
        int x = panelX + 10 + index % columns * (cell + 5);
        int y = panelY + 76 + index / columns * 24;
        var button = new BadgeButton(x, y, cell, 20, label, false, action);
        button.setMessage(Text.empty().append(icon).append("  ").append(label));
        addDrawableChild(button);
    }

    private void small(String name, int x, int y, int width, Runnable action) {
        addDrawableChild(new BadgeButton(x, y, width, 18, name, false, action));
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        int bottom = panelY + (compact ? 158 : 134);
        int panelRight = panelX + panelWidth;
        int accent = theme.color(0xFFC695FF, 0xFFE9B853);
        context.fillGradient(0, 0, width, height, theme.color(0x84120B20, 0x841B140A), 0xBB08060D);
        context.fillGradient(panelX, panelY, panelRight, bottom, theme.color(0xF6241A36, 0xF62B2113), 0xF7120E1A);
        context.fill(panelX, panelY, panelX + 2, bottom, accent);
        var mark = BadgeIcons.icon(theme == WorkspacePalette.GOLD ? GlowTab.Badge.PREMIUM : GlowTab.Badge.STANDARD);
        Text brand = Text.literal("GLOW ").formatted(Formatting.BOLD).append(mark)
            .append(WorkspaceData.CLIENT ? " CLIENT" : " COSMETICS");
        context.drawTextWithShadow(textRenderer, brand, panelX + 10,
            panelY + 14, theme.color(0xFFF9F2FF, 0xFFFFF3D9));
        context.fill(panelX + 10, panelY + 33, panelRight - 10, panelY + 34, theme.color(0xFF4F3A69, 0xFF6E542E));
        super.render(context, mouseX, mouseY, delta);
    }

    @Override public boolean shouldPause() {
        return false;
    }

    @Override public void close() {
        client.setScreen(parent);
    }
}
