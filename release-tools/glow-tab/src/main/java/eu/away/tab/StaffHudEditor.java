package eu.away.tab;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

final class StaffHudEditor extends Screen {
    private final Screen parent;
    private boolean dragging;
    private double offsetX;
    private double offsetY;

    StaffHudEditor(Screen parent) {
        super(Text.literal("Staff List position"));
        this.parent = parent;
    }

    @Override protected void init() {
        addDrawableChild(new BadgeButton(7, 7, 45, 18, "Done", true, this::close));
        addDrawableChild(new BadgeButton(width-53, 7, 46, 18, "Reset", false, () -> {
            WorkspaceData.current.hud.remove(StaffRosterHud.POSITION);
            WorkspaceData.save();
        }));
    }

    @Override public void render(DrawContext context, int mx, int my, float delta) {
        context.fillGradient(0, 0, width, height, 0xA31A120B, 0xC91C130A);
        StaffRosterHud.render(context, client, width, height, true);
        context.drawCenteredTextWithShadow(textRenderer, "Drag the Staff List to move it", width / 2, height - 15, 0xFFFFDF9D);
        super.render(context, mx, my, delta);
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        var panel = StaffRosterHud.bounds(width, height, true);
        if (click.button() != 0 || !panel.contains(click.x(), click.y())) return false;
        dragging = true;
        offsetX = click.x() - panel.x();
        offsetY = click.y() - panel.y();
        return true;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (!dragging) return super.mouseDragged(click, dx, dy);
        StaffRosterHud.move((int)Math.round(click.x() - offsetX), (int)Math.round(click.y() - offsetY), width, height);
        return true;
    }

    @Override public boolean mouseReleased(Click click) {
        if (!dragging) return super.mouseReleased(click);
        dragging = false;
        WorkspaceData.save();
        return true;
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void close() {
        WorkspaceData.save();
        client.setScreen(parent);
    }
}
