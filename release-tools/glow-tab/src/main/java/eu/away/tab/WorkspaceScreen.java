package eu.away.tab;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class WorkspaceScreen extends Screen {
    enum Page {
        HOME("Glow"), PROFILES("Server profiles"), LOCKER("Cosmetics Locker"),
        KEYS("Keybind conflicts"), SERVERS("Quick Join"), LAYOUTS("Menu layouts"), CONFIRM_JOIN("Switch server");
        final String label;
        Page(String label) { this.label = label; }
    }

    private final Screen parent;
    private final Page page;
    private int left;
    private int panelWidth;
    private int cursor;
    private int offset;
    private int bottom;
    private int top;
    private int listStart;
    private int listCount;
    private String status = "";
    private TextFieldWidget input;
    private KeyBinding listening;
    private float rotation = 180f;
    private boolean rotating;
    private boolean glowKeysOnly = true;
    private ServerInfo destination;

    WorkspaceScreen(Screen parent, Page page) {
        super(Text.literal(page.label));
        this.parent = parent;
        this.page = page;
    }

    private WorkspaceScreen(WorkspaceScreen parent, ServerInfo destination) {
        this(parent, Page.CONFIRM_JOIN);
        this.destination = destination;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(450, width - 14);
        left = (width - panelWidth) / 2;
        top = 7;
        bottom = height - 9;
        cursor = top + 44;
        input = null;
        small("Back", left + panelWidth - 57, top + 9, 47, this::close);
        switch (page) {
            case HOME -> home();
            case PROFILES -> profiles();
            case LOCKER -> locker();
            case KEYS -> keys();
            case SERVERS -> servers();
            case LAYOUTS -> layouts();
            case CONFIRM_JOIN -> confirmJoin();
        }
    }

    private void home() {
        int col = (panelWidth - 33) / 2;
        tile("Server profiles", left + 12, cursor, col, () -> open(Page.PROFILES));
        tile("Cosmetics Locker", left + 21 + col, cursor, col, () -> open(Page.LOCKER));
        tile("Keybind conflicts", left + 12, cursor + 27, col, () -> open(Page.KEYS));
        tile("HUD Editor", left + 21 + col, cursor + 27, col, () -> client.setScreen(WorkspaceData.CLIENT
            ? WorkspaceNative.nativeScreen("HudEditor", this) : new ModuleCanvas(this, true, true)));
        tile("Menu layouts", left + 12, cursor + 54, col, () -> open(Page.LAYOUTS));
        tile("Quick Join", left + 21 + col, cursor + 54, col, () -> open(Page.SERVERS));
        tile("Tab badge", left + 12, cursor + 81, col, () -> client.setScreen(new BadgeSettingsScreen(this)));
        tile("Modules", left + 21 + col, cursor + 81, col, this::openModules);
    }

    private void openModules() {
        client.setScreen(WorkspaceData.current.customLayout ? new ModuleCanvas(parent, false, false) : WorkspaceNative.root(parent));
    }

    private void layouts() {
        if (WorkspaceData.CLIENT) {
            row("Compact", () -> select("COMPACT"));
            row("Large", () -> select("LARGE"));
        } else {
            row("Classic", () -> select("COMPACT"));
        }
        row("Studio", () -> select("STUDIO"));
        row("Custom panels", () -> {
            WorkspaceData.current.customLayout = true;
            commit("Custom layout selected");
            client.setScreen(new ModuleCanvas(this, true, false));
        });
        if (WorkspaceData.current.customLayout) row("Open custom panels", this::openModules);
        row("Appearance", () -> client.setScreen(WorkspaceNative.nativeScreen("PremiumColorsScreen", this)));
    }

    private void select(String layout) {
        WorkspaceData.current.customLayout = false;
        WorkspaceNative.selectLayout(layout);
        commit("Menu layout saved");
        openModules();
    }

    private void profiles() {
        var current = client.getCurrentServerEntry();
        yInput("Server address", current == null ? "" : current.address, "Save profile", () -> {
            String address = input.getText().trim();
            if (!ServerAddress.isValid(address)) { status = "Enter a valid server address."; return; }
            WorkspaceData.current.profiles.put(GlowWorkspace.serverKey(address), WorkspaceNative.capture(client, true));
            reload("Saved profile for " + address);
        });
        var rows = new ArrayList<Row>();
        WorkspaceData.current.profiles.forEach((name, profile) -> rows.add(new Row(name,
            () -> { WorkspaceNative.apply(client, profile, true); status = "Applied settings for " + name; },
            () -> { WorkspaceData.current.profiles.remove(name); reload("Profile deleted."); })));
        list(rows);
    }

    private void locker() {
        int reserved = client.player == null ? 0 : Math.min(115, panelWidth / 3);
        int controlWidth = panelWidth - reserved - 24;
        small("Skin: " + WorkspaceNative.currentChoice(true), left + 12, cursor, controlWidth,
            () -> { WorkspaceNative.cycleChoice(true); refresh(); });
        cursor += 21;
        small("Weapon: " + WorkspaceNative.currentChoice(false), left + 12, cursor, controlWidth,
            () -> { WorkspaceNative.cycleChoice(false); refresh(); });
        cursor += 21;
        small("Open cosmetic settings", left + 12, cursor, controlWidth, () -> client.setScreen(WorkspaceNative.appearanceScreen(this)));
        cursor += 26;
        yInput("Outfit name", "", "Save look", () -> {
            String name = input.getText().trim();
            if (name.isBlank()) { status = "Name your outfit first."; return; }
            WorkspaceData.current.outfits.put(name, WorkspaceNative.capture(client, false));
            reload("Saved " + name);
        });
        var rows = new ArrayList<Row>();
        WorkspaceData.current.outfits.forEach((name, look) -> rows.add(new Row(name,
            () -> { WorkspaceNative.apply(client, look, false); status = "Equipped " + name; },
            () -> { WorkspaceData.current.outfits.remove(name); reload("Outfit deleted."); })));
        list(rows);
    }

    private void keys() {
        row("Open Minecraft controls", () -> client.setScreen(new KeybindsScreen(this, client.options)));
        row(glowKeysOnly ? "Scope: Glow keys" : "Scope: All keys", () -> {
            glowKeysOnly = !glowKeysOnly;
            offset = 0;
            status = "";
            refresh();
        });
        var grouped = new LinkedHashMap<String, List<KeyBinding>>();
        for (KeyBinding binding : client.options.allKeys) {
            if (!binding.isUnbound()) grouped.computeIfAbsent(binding.getBoundKeyTranslationKey(), ignored -> new ArrayList<>()).add(binding);
        }
        var rows = new ArrayList<Row>();
        for (List<KeyBinding> group : grouped.values()) {
            if (group.size() < 2 || glowKeysOnly && group.stream().noneMatch(WorkspaceNative::isGlowKey)) continue;
            for (KeyBinding binding : group) {
                String action = Text.translatable(binding.getId()).getString();
                String key = binding.getBoundKeyLocalizedText().getString();
                rows.add(new Row(key + "  " + action + "  (" + group.size() + " bindings)",
                    () -> { listening = binding; status = "Press a new key. Backspace clears, Esc cancels."; }, null));
            }
        }
        rows.sort(Comparator.comparing(Row::label, String.CASE_INSENSITIVE_ORDER));
        if (rows.isEmpty()) status = "No keybind conflicts found.";
        list(rows);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (listening == null) return super.keyPressed(input);
        KeyBinding binding = listening;
        listening = null;
        if (input.isEscape()) {
            status = "Rebind cancelled.";
            return true;
        }
        binding.setBoundKey(input.key() == GLFW.GLFW_KEY_BACKSPACE ? InputUtil.UNKNOWN_KEY : InputUtil.fromKeyCode(input));
        KeyBinding.updateKeysByCode();
        client.options.write();
        refresh();
        status = "Saved keybind.";
        return true;
    }

    private void servers() {
        yInput("Server address", "", "Join", () -> {
            String address = input.getText().trim();
            if (!ServerAddress.isValid(address)) { status = "Enter a valid server address."; return; }
            join(new ServerInfo(address, address, ServerInfo.ServerType.OTHER));
        });
        ServerList saved = new ServerList(client);
        saved.loadFile();
        var rows = new ArrayList<Row>();
        for (int i = 0; i < saved.size(); i++) {
            ServerInfo server = saved.get(i);
            rows.add(new Row(server.name + "  ·  " + server.address, () -> join(server), null));
        }
        list(rows);
    }

    private void join(ServerInfo server) {
        if (!ServerAddress.isValid(server.address)) { status = "This server address is invalid."; return; }
        if (client.world != null) client.setScreen(new WorkspaceScreen(this, server));
        else connect(server);
    }

    private void connect(ServerInfo server) {
        ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), client,
            ServerAddress.parse(server.address), server, false, null);
    }

    private void confirmJoin() {
        int col = (panelWidth - 33) / 2;
        tile("Join", left + 12, cursor + 25, col, () -> connect(destination));
        small("Cancel", left + 21 + col, cursor + 27, col, this::close);
    }

    private void open(Page next) {
        client.setScreen(new WorkspaceScreen(this, next));
    }

    private void tile(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(new BadgeButton(x, y, w, 22, label, true, action));
    }

    private void small(String label, int x, int y, int w, Runnable action) {
        String clipped = textRenderer.trimToWidth(label, w - 9);
        addDrawableChild(new BadgeButton(x, y, w, 18, clipped, false, action));
    }

    private void row(String label, Runnable action) {
        small(label, left + 12, cursor, panelWidth - 24, action);
        cursor += 21;
    }

    private void yInput(String placeholder, String value, String action, Runnable handler) {
        int w = panelWidth - 145;
        input = new TextFieldWidget(textRenderer, left + 12, cursor, w, 18, Text.literal(placeholder));
        input.setPlaceholder(Text.literal(placeholder));
        input.setMaxLength(page == Page.LOCKER ? 40 : 255);
        input.setText(value);
        addDrawableChild(input);
        small(action, left + w + 16, cursor, 117, handler);
        cursor += 24;
    }

    private record Row(String label, Runnable action, Runnable delete) {}

    private void list(List<Row> rows) {
        listStart = cursor;
        listCount = rows.size();
        int maxRows = Math.max(1, (bottom - cursor - 35) / 21);
        offset = Math.clamp(offset, 0, Math.max(0, rows.size() - maxRows));
        for (int i = offset; i < Math.min(offset + maxRows, rows.size()); i++) {
            Row row = rows.get(i);
            small(row.label(), left + 12, cursor, panelWidth - (row.delete() == null ? 24 : 47), row.action());
            if (row.delete() != null) small("×", left + panelWidth - 31, cursor, 19, row.delete());
            cursor += 21;
        }
        if (rows.size() > maxRows) {
            small("↑", left + panelWidth - 59, bottom - 23, 21, () -> { offset--; refresh(); });
            small("↓", left + panelWidth - 34, bottom - 23, 21, () -> { offset++; refresh(); });
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        if (page == Page.LOCKER && client.player != null && panelWidth > 240 && click.button() == 0
            && click.x() >= left + panelWidth - 104 && click.x() <= left + panelWidth - 10
            && click.y() >= top + 36 && click.y() < top + 108) {
            rotating = true;
            setDragging(true);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (!rotating) return super.mouseDragged(click, dx, dy);
        rotation = (rotation + (float)dx * 4f) % 360f;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (!rotating) return super.mouseReleased(click);
        rotating = false;
        setDragging(false);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        if (listCount > 0 && y >= listStart && v != 0) {
            offset -= (int)Math.signum(v);
            refresh();
            return true;
        }
        return super.mouseScrolled(x, y, h, v);
    }

    private void refresh() {
        clearChildren();
        listCount = 0;
        init();
    }

    private void commit(String message) {
        status = WorkspaceData.save() ? message : "Glow could not save the workspace.";
    }

    private void reload(String message) {
        commit(message);
        refresh();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        int text = theme.color(0xFFF9F2FF, 0xFFFFF3D9);
        int muted = theme.color(0xFFCAB6DF, 0xFFD8BC89);
        context.fillGradient(0, 0, width, height, theme.color(0xEE100B19, 0xEE120D09),
            theme.color(0xF508060F, 0xF5090705));
        context.fillGradient(left, top, left + panelWidth, bottom, theme.color(0xFF20162E, 0xFF282013),
            theme.color(0xFF100D1C, 0xFF17120C));
        context.fill(left, top, left + panelWidth, top + 2, theme.color(0xFFB88CFA, 0xFFE9B853));
        context.drawTextWithShadow(textRenderer, getTitle(), left + 12, top + 14, text);
        String subtitle = switch (page) {
            case HOME -> "Client settings and quick actions";
            case PROFILES -> "Saved profiles load automatically on join.";
            case LOCKER -> "Save, preview and equip your looks.";
            case KEYS -> "Select a binding to change its key.";
            case SERVERS -> "Pick a saved server or enter an address.";
            case LAYOUTS -> "Choose how your modules are arranged.";
            case CONFIRM_JOIN -> "Your current game session will close.";
        };
        context.drawTextWithShadow(textRenderer, subtitle, left + 12, top + 29, muted);
        if (page == Page.CONFIRM_JOIN) {
            String target = destination.name.equals(destination.address) ? destination.address
                : destination.name + "  ·  " + destination.address;
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(target, panelWidth - 24),
                left + 12, top + 50, text);
        }
        if (page == Page.LOCKER && client.player != null && panelWidth > 240) {
            int right = left + panelWidth - 10;
            renderAvatar(context, right);
        }
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(status, panelWidth - 83),
            left + 12, bottom - 15, muted);
        renderInput(context, theme);
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderInput(DrawContext context, WorkspacePalette theme) {
        if (input == null) return;
        // Keep the text field's own padding and cursor by drawing the gold frame behind its vanilla background.
        input.setEditableColor(theme.color(TextFieldWidget.DEFAULT_EDITABLE_COLOR, 0xFFFFF3D9));
        if (theme == WorkspacePalette.GOLD) {
            int x = input.getX(), y = input.getY();
            int border = input.isFocused() ? 0xFFE9B853 : 0xFF74562B;
            context.fill(x - 1, y - 1, x + input.getWidth() + 1, y + input.getHeight() + 1, border);
        }
    }

    private void renderAvatar(DrawContext context, int right) {
        var avatar = client.player;
        var renderer = client.getEntityRenderDispatcher().getRenderer(avatar);
        if (!(renderer.getAndUpdateRenderState(avatar, 1f) instanceof LivingEntityRenderState state)) return;
        state.light = 15728880;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.bodyYaw = rotation;
        state.relativeHeadYaw = 0;
        state.pitch = 0;
        state.width /= state.baseScale;
        state.height /= state.baseScale;
        state.baseScale = 1;
        var tilt = new Quaternionf().rotateX((float)Math.toRadians(7));
        var orientation = new Quaternionf().rotateZ((float)Math.PI).mul(tilt);
        context.addEntity(state, 30, new Vector3f(0, state.height / 2f, 0), orientation, tilt,
            right - 94, top + 34, right, top + 112);
    }

}
