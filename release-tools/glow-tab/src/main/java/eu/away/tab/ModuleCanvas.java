package eu.away.tab;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

final class ModuleCanvas extends Screen {
    private static final int PANEL_TOP = 35;
    private static final int PANEL_BOTTOM = 33;
    private static final int TITLE_HEIGHT = 19;
    private static final int ROW = 15;

    private final Screen parent;
    private final boolean hud;
    private final Map<String, List<WorkspaceNative.Module>> groups = new LinkedHashMap<>();
    private final Map<String, List<WorkspaceNative.Module>> matches = new HashMap<>();
    private final Map<String, Integer> scroll = new HashMap<>();
    private final List<String> order = new ArrayList<>();
    private boolean editing;
    private String dragging;
    private Rect origin;
    private boolean resize;
    private double startX;
    private double startY;
    private String status = "";
    private String query = "";

    ModuleCanvas(Screen parent, boolean editing, boolean hud) {
        super(Text.literal(hud ? "HUD Editor" : "Modules"));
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
            groups.values().forEach(list -> list.sort(java.util.Comparator.comparing(WorkspaceNative.Module::name)));
        }
        if (!hud) WorkspaceData.current.panelOrder.stream().filter(groups::containsKey).distinct().forEach(order::add);
        for (String group : groups.keySet()) if (!order.contains(group)) order.add(group);
    }

    @Override
    protected void init() {
        button("Back", 34, 7, 39, false, this::close);
        button(editing ? "Done" : "Layout", width - 98, 7, 45, editing, () -> {
            if (hud) { close(); return; }
            editing = !editing;
            save();
            clearAndInit();
        });
        button("Reset", width - 49, 7, 42, false, () -> {
            presets().clear();
            if (!hud) WorkspaceData.current.foldedPanels.clear();
            order.clear();
            order.addAll(groups.keySet());
            scroll.clear();
            save();
        });

        if (!hud) {
            int searchWidth = Math.min(196, width - 186);
            var search = new TextFieldWidget(textRenderer, 80, 7, searchWidth, 18, Text.literal("Search modules"));
            search.setMaxLength(48);
            search.setText(query);
            search.setPlaceholder(Text.literal("Search modules…"));
            search.setChangedListener(this::filter);
            addDrawableChild(search);

            int center = width / 2;
            button("Glow", center - 124, height - 23, 45, false,
                () -> client.setScreen(new GlowHub(this)));
            button("HUD", center - 75, height - 23, 44, false,
                () -> client.setScreen(WorkspaceData.CLIENT ? WorkspaceNative.nativeScreen("HudEditor", this)
                    : new ModuleCanvas(this, true, true)));
            button("Friends", center - 27, height - 23, 49, false,
                () -> client.setScreen(WorkspaceNative.nativeScreen("FriendsScreen", this)));
            button("Theme", center + 26, height - 23, 54, false,
                () -> client.setScreen(WorkspaceNative.nativeScreen("PremiumColorsScreen", this)));
            button("Config", center + 84, height - 23, 44, false,
                () -> client.setScreen(new WorkspaceScreen(this, WorkspaceScreen.Page.HOME)));
        }
    }

    private void button(String label, int x, int y, int w, boolean primary, Runnable click) {
        addDrawableChild(new BadgeButton(x, y, w, 18, label, primary, click));
    }

    private void filter(String value) {
        query = value;
        matches.clear();
        scroll.clear();
        String normalized = query.strip().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) return;
        String[] parts = normalized.split("\\s+");
        groups.forEach((name, modules) -> {
            var found = modules.stream().filter(module -> WorkspaceNative.matches(module, parts)).toList();
            if (!found.isEmpty()) matches.put(name, found);
        });
    }

    private boolean searching() {
        return !query.isBlank();
    }

    private List<WorkspaceNative.Module> modules(String group) {
        return searching() ? matches.getOrDefault(group, List.of()) : groups.get(group);
    }

    private boolean visible(String group) {
        return !searching() || matches.containsKey(group);
    }

    private boolean folded(String group) {
        return !hud && !searching() && WorkspaceData.current.foldedPanels.contains(group);
    }

    private Map<String, WorkspaceData.Window> presets() {
        return hud ? WorkspaceData.current.hud : WorkspaceData.current.windows;
    }

    private WorkspaceData.Window defaultWindow(String group) {
        if (hud) {
            return group.equals("Info HUD") ? new WorkspaceData.Window(.023f, .08f, .32f, .25f)
                : new WorkspaceData.Window(.34f, .60f, .32f, .14f);
        }
        List<String> shown = searching() ? groups.keySet().stream().filter(this::visible).toList() : List.copyOf(groups.keySet());
        int index = Math.max(0, shown.indexOf(group));
        int columns = Math.max(1, Math.min(6, (width - 10) / 111));
        int rows = Math.max(1, (shown.size() + columns - 1) / columns);
        float maxHeight = 1f / rows - .021f;
        float contentHeight = (TITLE_HEIGHT + modules(group).size() * ROW + 3f) / screenAreaHeight();
        return new WorkspaceData.Window((index % columns) / (float)columns, (index / columns) / (float)rows,
            1f / columns - .016f, Math.min(maxHeight, contentHeight));
    }

    private int screenAreaHeight() {
        return Math.max(1, height - PANEL_TOP - PANEL_BOTTOM);
    }

    private Rect expandedPanel(String group) {
        var window = searching() ? defaultWindow(group) : presets().getOrDefault(group, defaultWindow(group));
        int availableWidth = Math.max(1, width - 14);
        int availableHeight = screenAreaHeight();
        int w = Math.clamp(Math.round(window.width() * availableWidth), Math.min(83, availableWidth), availableWidth);
        int h = Math.clamp(Math.round(window.height() * availableHeight), Math.min(38, availableHeight), availableHeight);
        int x = 7 + Math.clamp(Math.round(window.x() * availableWidth), 0, availableWidth - w);
        int y = PANEL_TOP + Math.clamp(Math.round(window.y() * availableHeight), 0, availableHeight - h);
        return new Rect(x, y, w, h);
    }

    private Rect panel(String group) {
        Rect rect = expandedPanel(group);
        return folded(group) ? new Rect(rect.x, rect.y, rect.w, TITLE_HEIGHT) : rect;
    }

    private record Rect(int x, int y, int w, int h) {
        boolean has(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    private String hit(double x, double y) {
        for (int i = order.size() - 1; i >= 0; i--) {
            String name = order.get(i);
            if (visible(name) && panel(name).has(x, y)) return name;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        String group = hit(click.x(), click.y());
        if (group == null) return false;
        Rect bounds = panel(group);
        boolean header = click.y() < bounds.y + TITLE_HEIGHT;
        if (click.button() == 0 && !searching()) {
            if (!hud && header && (click.x() >= bounds.x + bounds.w - 17 || doubled)) {
                if (!WorkspaceData.current.foldedPanels.remove(group)) WorkspaceData.current.foldedPanels.add(group);
                save();
                return true;
            }
            boolean handle = editing && !folded(group) && click.x() >= bounds.x + bounds.w - 10
                && click.y() >= bounds.y + bounds.h - 10;
            if (header || handle || (hud && editing)) {
                dragging = group;
                origin = expandedPanel(group);
                startX = click.x();
                startY = click.y();
                resize = handle;
                order.remove(group);
                order.add(group);
                setDragging(true);
                return true;
            }
        }
        if (hud || header || editing && !searching()) return false;
        int local = ((int) click.y() - bounds.y - TITLE_HEIGHT) / ROW;
        if (local >= rows(bounds)) return false;
        var list = modules(group);
        int index = local + firstRow(group, bounds, list.size());
        if (index >= list.size()) return false;
        if (click.button() == 0) WorkspaceNative.toggle(client, list.get(index));
        else if (click.button() == 1) WorkspaceNative.openModuleSettings(client, this, list.get(index));
        else return false;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(click, dx, dy);
        int maxX = width - 7;
        int maxY = height - PANEL_BOTTOM;
        int mx = (int)Math.round(click.x() - startX);
        int my = (int)Math.round(click.y() - startY);
        int w = resize ? Math.clamp(origin.w + mx, Math.min(83, maxX - origin.x), maxX - origin.x) : origin.w;
        int h = resize ? Math.clamp(origin.h + my, Math.min(38, maxY - origin.y), maxY - origin.y) : origin.h;
        int x = resize ? origin.x : Math.clamp(origin.x + mx, 7, maxX - w);
        int y = resize ? origin.y : Math.clamp(origin.y + my, PANEL_TOP, maxY - h);
        float aw = Math.max(1, width - 14);
        float ah = screenAreaHeight();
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
        if (group == null || hud || folded(group) || v == 0) return false;
        Rect area = panel(group);
        int size = modules(group).size();
        int maximum = Math.max(0, size - rows(area));
        scroll.put(group, Math.clamp(firstRow(group, area, size) - (int)Math.signum(v), 0, maximum));
        return true;
    }

    private static int rows(Rect p) {
        return Math.max(0, (p.h - TITLE_HEIGHT) / ROW);
    }

    private int firstRow(String group, Rect panel, int size) {
        return Math.clamp(scroll.getOrDefault(group, 0), 0, Math.max(0, size - rows(panel)));
    }

    private void save() {
        if (!hud) WorkspaceData.current.panelOrder = new ArrayList<>(order);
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
        context.fillGradient(0, 0, width, height, theme.color(0xB3100B1C, 0xB3171109),
            theme.color(0xE40A0812, 0xE40C0906));
        context.fill(0, 29, width, 30, theme.color(0xB272508F, 0xB28A6736));
        GlowBrand.logo(context, 16, 16, 26);
        for (String group : order) if (visible(group)) renderPanel(context, group, mouseX, mouseY, theme);
        if (searching() && matches.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "No matching modules", width / 2, height / 2,
                theme.color(0xFFD8BFEA, 0xFFE5C897));
        }
        if (!status.isEmpty() || editing) {
            String hint = !status.isEmpty() ? status : "Drag panels or pull their lower-right corners.";
            context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(hint, width - 20),
                width / 2, hud ? height - 14 : height - 31, theme.color(0xFFD8BFEA, 0xFFE5C897));
        }
        super.render(context, mouseX, mouseY, delta);
        if (!hud && !editing) renderModuleTooltip(context, mouseX, mouseY);
    }

    private void renderModuleTooltip(DrawContext context, int mouseX, int mouseY) {
        String group = hit(mouseX, mouseY);
        if (group == null || folded(group)) return;
        Rect bounds = panel(group);
        int relativeY = mouseY - bounds.y - TITLE_HEIGHT;
        if (relativeY < 0 || relativeY / ROW >= rows(bounds)) return;
        var entries = modules(group);
        int index = firstRow(group, bounds, entries.size()) + relativeY / ROW;
        if (index >= entries.size()) return;
        String name = entries.get(index).name();
        if (textRenderer.getWidth(name) > bounds.w - 20) {
            context.drawTooltip(textRenderer, Text.literal(name), mouseX, mouseY);
        }
    }

    private void renderPanel(DrawContext d, String group, int mx, int my, WorkspacePalette theme) {
        Rect p = panel(group);
        int edge = p.has(mx, my) ? theme.color(0xFFB88AEC, 0xFFF0C671) : theme.color(0xFF594175, 0xFF725329);
        GlowBrand.surface(d, p.x, p.y, p.w, p.h, 4, theme.color(0xF4191425, 0xF420180E));
        GlowBrand.surface(d, p.x, p.y, p.w, TITLE_HEIGHT, 4, theme.color(0xF42B2039, 0xF4312415));
        d.fill(p.x, p.y + 4, p.x + 2, p.y + p.h - 4, edge);
        d.fill(p.x + 2, p.y + TITLE_HEIGHT - 2, p.x + p.w, p.y + TITLE_HEIGHT - 1, edge);
        d.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(group, p.w - 26), p.x + 7, p.y + 5,
            theme.color(0xFFF9F2FF, 0xFFFFF3D9));
        if (!hud && !searching()) d.drawTextWithShadow(textRenderer, folded(group) ? "+" : "−", p.x + p.w - 11, p.y + 5, edge);
        if (folded(group)) return;
        d.enableScissor(p.x, p.y + TITLE_HEIGHT, p.x + p.w, p.y + p.h);
        if (hud) {
            d.drawTextWithShadow(textRenderer, group.equals("Info HUD") ? "120 FPS  ·  100 / 64 / 80" : "Player  ·  20 HP",
                p.x + 6, p.y + TITLE_HEIGHT + 3, theme.color(0xFFDBC9EF, 0xFFE5C897));
        } else {
            renderRows(d, group, p, mx, my, theme);
        }
        d.disableScissor();
        if (editing && !searching()) {
            int grip = theme.color(0xFFBA8FFF, 0xFFE9B853);
            d.fill(p.x + p.w - 8, p.y + p.h - 2, p.x + p.w - 2, p.y + p.h, grip);
            d.fill(p.x + p.w - 2, p.y + p.h - 8, p.x + p.w, p.y + p.h, grip);
        }
    }

    private void renderRows(DrawContext d, String group, Rect p, int mx, int my, WorkspacePalette theme) {
        var modules = modules(group);
        int start = firstRow(group, p, modules.size());
        int visible = rows(p);
        for (int i = start; i < Math.min(modules.size(), start + visible); i++) {
            int y = p.y + TITLE_HEIGHT + (i - start) * ROW;
            var module = modules.get(i);
            boolean on = WorkspaceNative.enabled(module);
            boolean hovered = p.has(mx, my) && my >= y && my < y + ROW && !editing;
            if (on || hovered) d.fill(p.x + 4, y, p.x + p.w - 4, y + ROW - 1,
                theme.color(on ? 0xFF3B2A55 : 0xFF2A2139, on ? 0xFF483315 : 0xFF302518));
            int accent = theme.color(on ? 0xFFC59AFF : 0xFF544763, on ? 0xFFE9B853 : 0xFF6D5738);
            d.fill(p.x + 7, y + 5, p.x + 10, y + 8, accent);
            d.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(module.name(), p.w - 20),
                p.x + 14, y + 3, theme.color(on ? 0xFFF3E6FF : 0xFFD0C3DE, on ? 0xFFFFE7B3 : 0xFFD5C5A8));
        }
        if (visible > 0 && modules.size() > visible) {
            int height = visible * ROW;
            int thumb = Math.max(5, height * visible / modules.size());
            int top = p.y + TITLE_HEIGHT + (height - thumb) * start / (modules.size() - visible);
            d.fill(p.x + p.w - 2, top, p.x + p.w - 1, top + thumb, theme.color(0xFFC59AFF, 0xFFE9B853));
        }
    }
}
