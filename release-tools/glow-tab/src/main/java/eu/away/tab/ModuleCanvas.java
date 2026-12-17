package eu.away.tab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

final class ModuleCanvas extends Screen {
    private static final int PANEL_TOP = 37;
    private static final int PANEL_BOTTOM = 22;
    private static final int TITLE_HEIGHT = 18;
    private static final int ROW = 14;

    private final Screen parent;
    private final boolean hud;
    private final Map<String, List<WorkspaceNative.Module>> groups = new LinkedHashMap<>();
    private final Map<String, Integer> scroll = new HashMap<>();
    private final List<String> order = new ArrayList<>();
    private boolean editing;
    private String dragging;
    private Rect origin;
    private boolean resize;
    private double startX;
    private double startY;
    private String status = "";

    ModuleCanvas(Screen parent, boolean editing, boolean hud) {
        super(Text.literal(hud ? "HUD Editor" : "Custom modules"));
        this.parent = parent;
        this.editing = editing;
        this.hud = hud;
        if (hud) {
            groups.put("Info HUD", List.of());
            groups.put("Target HUD", List.of());
        } else {
            for (var module : WorkspaceNative.modules()) {
                groups.computeIfAbsent(module.group(), group -> new ArrayList<>()).add(module);
            }
        }
        order.addAll(groups.keySet());
    }

    @Override
    protected void init() {
        addDrawableChild(new BadgeButton(7, 7, 42, 18, "Back", false, this::close));
        addDrawableChild(new BadgeButton(55, 7, 47, 18, "Glow", true,
            () -> client.setScreen(new WorkspaceScreen(this, WorkspaceScreen.Page.HOME))));
        addDrawableChild(new BadgeButton(width - 104, 7, 47, 18, editing ? "Done" : "Edit", true, () -> {
            if (hud) { close(); return; }
            editing = !editing;
            save();
            clearChildren();
            init();
        }));
        addDrawableChild(new BadgeButton(width - 52, 7, 45, 18, "Reset", false, () -> {
            presets().clear();
            scroll.clear();
            save();
        }));
    }

    private Map<String, WorkspaceData.Window> presets() {
        return hud ? WorkspaceData.current.hud : WorkspaceData.current.windows;
    }

    private WorkspaceData.Window defaultWindow(String group) {
        if (hud) {
            return group.equals("Info HUD") ? new WorkspaceData.Window(.023f, .08f, .32f, .25f)
                : new WorkspaceData.Window(.34f, .60f, .32f, .14f);
        }
        int index = groups.keySet().stream().toList().indexOf(group);
        int columns = Math.max(1, Math.min(3, (width - 12) / 84));
        int rows = (groups.size() + columns - 1) / columns;
        return new WorkspaceData.Window((index % columns) / (float)columns, (index / columns) / (float)rows,
            1f / columns - .016f, 1f / rows - .021f);
    }

    private Rect panel(String group) {
        var window = presets().getOrDefault(group, defaultWindow(group));
        int availableWidth = Math.max(1, width - 14);
        int availableHeight = Math.max(1, height - PANEL_TOP - PANEL_BOTTOM);
        int w = Math.clamp(Math.round(window.width() * availableWidth), Math.min(75, availableWidth), availableWidth);
        int h = Math.clamp(Math.round(window.height() * availableHeight), Math.min(37, availableHeight), availableHeight);
        int x = 7 + Math.clamp(Math.round(window.x() * availableWidth), 0, availableWidth - w);
        int y = PANEL_TOP + Math.clamp(Math.round(window.y() * availableHeight), 0, availableHeight - h);
        return new Rect(x, y, w, h);
    }

    private record Rect(int x, int y, int w, int h) {
        boolean has(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private String hit(double x, double y) {
        for (int i = order.size() - 1; i >= 0; i--) {
            String name = order.get(i);
            if (panel(name).has(x, y)) return name;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        String group = hit(click.x(), click.y());
        if (group == null) return false;
        Rect panel = panel(group);
        if (editing && click.button() == 0) {
            dragging = group;
            origin = panel;
            startX = click.x();
            startY = click.y();
            resize = click.x() >= panel.x + panel.w - 10 && click.y() >= panel.y + panel.h - 10;
            order.remove(group);
            order.add(group);
            setDragging(true);
            return true;
        }
        if (!editing && click.y() >= panel.y + TITLE_HEIGHT) {
            int index = ((int)click.y() - panel.y - TITLE_HEIGHT) / ROW + scroll.getOrDefault(group, 0);
            var modules = groups.get(group);
            if (index >= modules.size()) return false;
            if (click.button() == 0) WorkspaceNative.toggle(client, modules.get(index));
            else if (click.button() == 1) WorkspaceNative.openModuleSettings(client, this, modules.get(index));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(click, dx, dy);
        int maxX = width - 7;
        int maxY = height - PANEL_BOTTOM;
        int mx = (int)Math.round(click.x() - startX);
        int my = (int)Math.round(click.y() - startY);
        int w = resize ? Math.clamp(origin.w + mx, Math.min(75, maxX - origin.x), maxX - origin.x) : origin.w;
        int h = resize ? Math.clamp(origin.h + my, Math.min(37, maxY - origin.y), maxY - origin.y) : origin.h;
        int x = resize ? origin.x : Math.clamp(origin.x + mx, 7, maxX - w);
        int y = resize ? origin.y : Math.clamp(origin.y + my, PANEL_TOP, maxY - h);
        float aw = Math.max(1, width - 14);
        float ah = Math.max(1, height - PANEL_TOP - PANEL_BOTTOM);
        presets().put(dragging, new WorkspaceData.Window((x - 7) / aw, (y - PANEL_TOP) / ah, w / aw, h / ah));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging == null) return super.mouseReleased(click);
        dragging = null;
        setDragging(false);
        save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        String group = hit(x, y);
        if (group == null || editing || v == 0) return false;
        int visible = Math.max(1, (panel(group).h - TITLE_HEIGHT) / ROW);
        int maximum = Math.max(0, groups.get(group).size() - visible);
        scroll.put(group, Math.clamp(scroll.getOrDefault(group, 0) - (int)Math.signum(v), 0, maximum));
        return true;
    }

    private void save() {
        if (!WorkspaceData.save()) status = "Could not save your layout.";
    }

    @Override
    public void close() {
        save();
        if (parent == null || WorkspaceNative.isRoot(parent)) client.setScreen(null);
        else client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        context.fillGradient(0, 0, width, height, theme.color(0xD9140E21, 0xD91B140C),
            theme.color(0xED090711, 0xED0C0906));
        for (String group : order) renderPanel(context, group, mouseX, mouseY, theme);
        String hint = !status.isEmpty() ? status : editing
            ? "Drag a panel to move it. Drag its lower-right corner to resize."
            : "Left click: toggle  ·  Right click: settings  ·  Scroll: more modules";
        context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(hint, width - 20),
            width / 2, height - 14, theme.color(0xFFD8BFEA, 0xFFE5C897));
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderPanel(DrawContext d, String group, int mx, int my, WorkspacePalette theme) {
        Rect p = panel(group);
        d.fillGradient(p.x, p.y, p.x + p.w, p.y + p.h, theme.color(0xFF2D2043, 0xFF392A17),
            theme.color(0xFF1A1328, 0xFF1E160D));
        int edge = p.has(mx, my) ? theme.color(0xFFC59AFF, 0xFFFFDB86) : theme.color(0xFF845FB3, 0xFFAE8139);
        d.fill(p.x, p.y, p.x + p.w, p.y + 2, edge);
        d.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(group, p.w - 10), p.x + 5, p.y + 6,
            theme.color(0xFFF9F2FF, 0xFFFFF3D9));
        d.enableScissor(p.x, p.y + TITLE_HEIGHT, p.x + p.w, p.y + p.h);
        if (hud) {
            d.drawTextWithShadow(textRenderer, group.equals("Info HUD") ? "120 FPS  ·  100 / 64 / 80" : "Player  ·  20 HP",
                p.x + 5, p.y + TITLE_HEIGHT + 3, theme.color(0xFFDBC9EF, 0xFFE5C897));
        } else {
            var modules = groups.get(group);
            int start = Math.min(scroll.getOrDefault(group, 0), Math.max(0, modules.size() - 1));
            int drawRows = Math.max(0, (p.h - TITLE_HEIGHT) / ROW);
            for (int i = start; i < Math.min(modules.size(), start + drawRows); i++) {
                int rowY = p.y + TITLE_HEIGHT + (i - start) * ROW;
                var module = modules.get(i);
                boolean on = WorkspaceNative.enabled(module);
                int row = on ? theme.color(0xFF382951, 0xFF4A3518) : theme.color(0xFF211830, 0xFF291E12);
                d.fill(p.x + 3, rowY, p.x + p.w - 3, rowY + ROW - 1, row);
                d.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(module.name(), p.w - 16),
                    p.x + 6, rowY + 3, on ? theme.color(0xFFF0DFFF, 0xFFFFE7B3) : theme.color(0xFFBAABC9, 0xFFCAB79A));
                d.fill(p.x + p.w - 7, rowY + 4, p.x + p.w - 4, rowY + 8,
                    on ? 0xFF8EE6AB : theme.color(0xFF5C4E6C, 0xFF6D5738));
            }
        }
        d.disableScissor();
        if (editing) {
            int grip = theme.color(0xFFBA8FFF, 0xFFE9B853);
            d.fill(p.x + p.w - 8, p.y + p.h - 2, p.x + p.w - 2, p.y + p.h, grip);
            d.fill(p.x + p.w - 2, p.y + p.h - 8, p.x + p.w, p.y + p.h, grip);
        }
    }
}
