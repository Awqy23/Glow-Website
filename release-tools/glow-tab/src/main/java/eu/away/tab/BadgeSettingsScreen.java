package eu.away.tab;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

final class BadgeSettingsScreen extends Screen {
    private final Screen parent;
    private BadgeButton toggle;
    private int left;
    private int top;
    private int panelWidth;

    BadgeSettingsScreen(Screen parent) {
        super(Text.literal("Tab badge"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(288, width - 18);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 197) / 2);
        addDrawableChild(new BadgeButton(left + panelWidth - 57, top + 8, 47, 18, "Back", false, this::close));
        toggle = addDrawableChild(new BadgeButton(left + 12, top + 163, panelWidth - 24, 21, "", true,
            this::changeVisibility));
        GlowTab.refreshSettings();
        updateToggle();
    }

    @Override
    public void tick() {
        updateToggle();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    private void updateToggle() {
        if (toggle == null) return;
        GlowTab.Visibility visibility = GlowTab.visibility();
        toggle.active = !GlowTab.saving() && visibility != GlowTab.Visibility.LOADING;
        String label = GlowTab.saving() ? "Saving…" : switch (visibility) {
            case LOADING -> "Checking visibility…";
            case UNLINKED -> "Open Glow Account";
            case HIDDEN -> "Show my badge";
            case SHARED -> "Hide my badge";
            case ERROR -> "Retry";
        };
        toggle.setMessage(Text.literal(label));
        toggle.setChecked(GlowTab.saving() ? null : switch (visibility) {
            case SHARED -> true;
            case HIDDEN -> false;
            default -> null;
        });
    }

    private void changeVisibility() {
        switch (GlowTab.visibility()) {
            case HIDDEN -> GlowTab.setSharing(true);
            case SHARED -> GlowTab.setSharing(false);
            case UNLINKED -> BadgeMenu.openAccount(client, parent, this);
            case ERROR -> GlowTab.refreshSettings();
            case LOADING -> {}
        }
        updateToggle();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        int text = theme.color(0xFFF9F2FF, 0xFFFFF3D9);
        int muted = theme.color(0xFFB7AAC8, 0xFFD8BC89);
        context.fillGradient(0, 0, width, height, theme.color(0xE4100B19, 0xE4120D09),
            theme.color(0xF508060F, 0xF5090705));
        context.fill(left - 1, top - 1, left + panelWidth + 1, top + 194, theme.color(0xFF49365E, 0xFF74562B));
        context.fillGradient(left, top, left + panelWidth, top + 193, theme.color(0xF71B1429, 0xF7282013),
            theme.color(0xFA120F1D, 0xFA17120C));
        context.fillGradient(left, top, left + panelWidth, top + 2, theme.color(0xFFC992FF, 0xFFE9B853),
            theme.color(0xFF8757D7, 0xFFAE8139));
        context.drawTextWithShadow(textRenderer, BadgeIcons.icon(GlowTab.Badge.STANDARD), left + 12, top + 13, text);
        context.drawTextWithShadow(textRenderer, getTitle(), left + 26, top + 13, text);
        context.drawTextWithShadow(textRenderer, "Your logo in the player list", left + 12, top + 31, muted);
        renderPreview(context, theme, text);
        context.drawTextWithShadow(textRenderer, "Visibility", left + 12, top + 131, text);
        String status = switch (GlowTab.visibility()) {
            case LOADING -> "Checking your Glow account…";
            case UNLINKED -> "Link your Minecraft account to share your badge.";
            case HIDDEN -> "Hidden from other Glow players.";
            case SHARED -> "Visible to other Glow players.";
            case ERROR -> "Could not reach Glow. Try again.";
        };
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(status, panelWidth - 24),
            left + 12, top + 145, muted);
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderPreview(DrawContext context, WorkspacePalette theme, int text) {
        int start = left + 12;
        int right = left + panelWidth - 12;
        int row = theme.color(0xFF252032, 0xFF352819);
        context.fill(start, top + 48, right, top + 121, theme.color(0xFF130F20, 0xFF170F09));
        drawRow(context, GlowTab.Badge.STANDARD, "Standard", start + 4, right - 4, top + 52, row, text);
        drawRow(context, GlowTab.Badge.PREMIUM, "Premium", start + 4, right - 4, top + 69, row, text);
        drawRow(context, GlowTab.Badge.OG, "OG", start + 4, right - 4, top + 86, 0xFF214631, text);
        drawRow(context, GlowTab.Badge.OWNER, "Owner", start + 4, right - 4, top + 103, 0xFF38252F, text);
    }

    private void drawRow(DrawContext context, GlowTab.Badge badge, String name, int start, int end, int y, int color, int text) {
        context.fill(start, y, end, y + 14, color);
        Text label = Text.empty().append(BadgeIcons.icon(badge)).append(" ").append(name);
        context.drawTextWithShadow(textRenderer, label, start + 5, y + 3, text);
        if (badge == GlowTab.Badge.OG) {
            String friend = "Friend";
            context.drawTextWithShadow(textRenderer, friend, end - 6 - textRenderer.getWidth(friend), y + 3, 0xFFA8F4B6);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
