package eu.away.tab;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

final class BadgeButton extends ClickableWidget {
    private final Runnable action;
    private final boolean primary;
    private Boolean checked;
    private Text icon;

    BadgeButton(int x, int y, int width, int height, String label, boolean primary, Runnable action) {
        super(x, y, width, height, Text.literal(label));
        this.primary = primary;
        this.action = action;
    }

    void setIcon(Text value) {
        icon = value;
    }

    void setChecked(Boolean value) {
        checked = value;
    }

    @Override
    public void onClick(Click click, boolean doubled) {
        action.run();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!active || !visible || !input.isEnterOrSpace()) return false;
        playDownSound(MinecraftClient.getInstance().getSoundManager());
        action.run();
        return true;
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        appendDefaultNarrations(builder);
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean highlight = active && isSelected();
        int edge = highlight ? 0xFFD8B8FF : primary ? 0xFF8557BD : 0xFF59456F;
        int top = highlight ? 0xFF683BAC : primary ? 0xFF58358E : 0xFF322641;
        int bottom = primary ? 0xFF3B215B : 0xFF261C35;
        context.fill(x + 1, y, x + w - 1, y + h, edge);
        context.fill(x, y + 1, x + w, y + h - 1, edge);
        context.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, top, bottom);
        var text = MinecraftClient.getInstance().textRenderer;
        int textY = y + (h - 8) / 2;
        int textColor = active ? 0xFFF9F2FF : 0xFFAE9DBC;
        if (checked == null) {
            context.drawCenteredTextWithShadow(text, icon == null ? getMessage() : icon, x + w / 2, textY, textColor);
            return;
        }

        context.drawTextWithShadow(text, "Show my badge", x + 8, textY, textColor);
        int right = x + w - 9;
        int switchTop = y + (h - 10) / 2;
        int track = checked ? 0xFFC89BFF : 0xFF675476;
        context.fill(right - 23, switchTop + 1, right, switchTop + 9, track);
        context.fill(right - 22, switchTop, right - 1, switchTop + 10, track);
        int thumb = checked ? right - 8 : right - 21;
        context.fill(thumb, switchTop + 2, thumb + 6, switchTop + 8, 0xFFF9F2FF);
    }
}
