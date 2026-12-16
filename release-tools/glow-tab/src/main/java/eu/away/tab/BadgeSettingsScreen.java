package eu.away.tab;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

final class BadgeSettingsScreen extends Screen {
    private static final int PANEL_TOP = 0xF71B1429;
    private static final int PANEL_BOTTOM = 0xFA120F1D;
    private static final int MUTED = 0xFFB7AAC8;
    private static final int WHITE = 0xFFF9F2FF;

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
        context.fillGradient(0, 0, width, height, 0xE4100B19, 0xF508060F);
        context.fill(left - 1, top - 1, left + panelWidth + 1, top + 194, 0xFF49365E);
        context.fillGradient(left, top, left + panelWidth, top + 193, PANEL_TOP, PANEL_BOTTOM);
        context.fillGradient(left, top, left + panelWidth, top + 2, 0xFFC992FF, 0xFF8757D7);
        context.drawTextWithShadow(textRenderer, BadgeIcons.icon(GlowTab.Badge.STANDARD), left + 12, top + 13, WHITE);
        context.drawTextWithShadow(textRenderer, getTitle(), left + 26, top + 13, WHITE);
        context.drawTextWithShadow(textRenderer, "Your logo in the player list", left + 12, top + 31, MUTED);
        renderPreview(context);
        context.drawTextWithShadow(textRenderer, "Visibility", left + 12, top + 131, WHITE);
        String status = switch (GlowTab.visibility()) {
            case LOADING -> "Checking your Glow account…";
            case UNLINKED -> "Link your Minecraft account to share your badge.";
            case HIDDEN -> "Hidden from other Glow players.";
            case SHARED -> "Visible to other Glow players.";
            case ERROR -> "Could not reach Glow. Try again.";
        };
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(status, panelWidth - 24),
            left + 12, top + 145, MUTED);
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderPreview(DrawContext context) {
        int start = left + 12;
        int right = left + panelWidth - 12;
        context.fill(start, top + 48, right, top + 121, 0xFF130F20);
        drawRow(context, GlowTab.Badge.STANDARD, "Standard", start + 4, right - 4, top + 52, 0xFF252032);
        drawRow(context, GlowTab.Badge.PREMIUM, "Premium", start + 4, right - 4, top + 69, 0xFF252032);
        drawRow(context, GlowTab.Badge.OG, "OG", start + 4, right - 4, top + 86, 0xFF214631);
        drawRow(context, GlowTab.Badge.OWNER, "Owner", start + 4, right - 4, top + 103, 0xFF38252F);
    }

    private void drawRow(DrawContext context, GlowTab.Badge badge, String name, int start, int end, int y, int color) {
        context.fill(start, y, end, y + 14, color);
        Text label = Text.empty().append(BadgeIcons.icon(badge)).append(" ").append(name);
        context.drawTextWithShadow(textRenderer, label, start + 5, y + 3, WHITE);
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
