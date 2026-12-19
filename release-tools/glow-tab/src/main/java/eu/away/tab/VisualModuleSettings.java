package eu.away.tab;

import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.text.Text;

final class VisualModuleSettings extends Screen {
    private final Screen parent;
    private final GlowVisualModules.Feature feature;
    private int x, y, w;

    VisualModuleSettings(Screen parent, GlowVisualModules.Feature feature) {
        super(Text.literal(feature.label));
        this.parent = parent;
        this.feature = feature;
    }

    @Override protected void init() {
        w = Math.min(290, width - 18);
        x = (width - w) / 2;
        y = Math.max(6, (height - 135) / 2);
        addDrawableChild(new BadgeButton(x + w - 52, y + 8, 43, 18, "Back", false, this::close));
        if (feature == GlowVisualModules.Feature.STAFF_LIST && !HubAccount.premium()) {
            row("Glow Premium", y + 59, true,
                () -> client.setScreen(new GlowHubSection(this, GlowHubSection.Page.PREMIUM)));
            return;
        }
        row(feature.enabled() ? "Enabled" : "Disabled", y + 59, true, () -> {
            feature.toggle();
            clearAndInit();
        });
        switch (feature) {
            case FREELOOK -> row("Key: " + GlowVisualModules.keyLabel(), y + 84, false,
                () -> client.setScreen(new KeybindsScreen(this, client.options)));
            case TIME -> choice("Time", GlowVisualModules.TIMES);
            case GLINT -> choice("Color", GlowVisualModules.GLINTS);
            case RELICS -> choice("Color", GlowVisualModules.RELICS);
            case MOTION_BLUR -> choice("Strength", GlowVisualModules.BLUR);
            case COLOR_GRADE -> choice("Preset", GlowVisualModules.COLOR_PRESETS);
            case PREVIEW_STATS -> choice("Preview", GlowVisualModules.STAT_PRESETS);
            case REGION_MAP -> {
                row("Open Region Map", y + 84, false, () -> client.setScreen(new RegionMapScreen(this)));
                row("Key: " + GlowNavigation.mapKeyLabel(), y + 106, false,
                    () -> client.setScreen(new KeybindsScreen(this, client.options)));
            }
            case HOTKEYS -> row("Open controls", y + 84, false,
                () -> client.setScreen(new KeybindsScreen(this, client.options)));
            case STAFF_LIST -> {
                row("Move HUD", y + 84, false, () -> client.setScreen(new StaffHudEditor(this)));
                row(StaffRosterHud.notices() ? "Join / leave alerts: On" : "Join / leave alerts: Off",
                    y + 106, false, () -> {
                        StaffRosterHud.toggleNotices();
                        clearAndInit();
                    });
            }
            case RADAR, WEATHER -> {}
        }
    }

    private void choice(String label, List<String> options) {
        row(label + ": " + options.get(feature.option(options.size())), y + 84, false, () -> {
            feature.next(options.size());
            clearAndInit();
        });
    }

    private void row(String title, int y, boolean on, Runnable click) {
        addDrawableChild(new BadgeButton(x + 10, y, w - 20, 19, title, on, click));
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        int accent = theme.color(0xFFC695FF, 0xFFE9B853);
        context.fill(0, 0, width, height, 0xAE0D0A16);
        context.fillGradient(x, y, x + w, y + 135, theme.color(0xF6241A36, 0xF62B2113), 0xF7120E1A);
        context.fill(x, y, x + 2, y + 135, accent);
        context.drawTextWithShadow(textRenderer, getTitle(), x + 10, y + 13, 0xFFF9F2FF);
        var lines = textRenderer.wrapLines(Text.literal(feature.detail), w - 20);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            context.drawTextWithShadow(textRenderer, lines.get(i), x + 10, y + 33 + i * 10, accent);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }
}
