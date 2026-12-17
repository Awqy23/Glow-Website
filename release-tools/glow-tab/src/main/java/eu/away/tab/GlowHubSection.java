package eu.away.tab;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

final class GlowHubSection extends Screen {
    enum Page { PREMIUM, NAME_STYLE, EMOTES }

    private final Page page;
    private final Screen parent;
    private int x, y, w;
    private String note = "";

    GlowHubSection(Screen parent, Page page) {
        super(Text.literal(switch (page) {
            case PREMIUM -> "Glow Premium";
            case NAME_STYLE -> "Name effects";
            case EMOTES -> "Glow Emotes";
        }));
        this.parent = parent;
        this.page = page;
    }

    @Override protected void init() {
        w = Math.min(350, width - 18);
        x = (width - w) / 2;
        y = Math.max(5, (height - 164) / 2);
        button("Back", x + w - 51, y + 9, 41, false, this::close);
        switch (page) {
            case PREMIUM -> {
                button("Name effects", x + 10, y + 55, w - 20, true, () -> open(Page.NAME_STYLE));
                button("Appearance", x + 10, y + 78, w - 20, false,
                    () -> client.setScreen(WorkspaceNative.nativeScreen("PremiumColorsScreen", this)));
                button("Glow Account", x + 10, y + 101, w - 20, false,
                    () -> client.setScreen(WorkspaceNative.nativeScreen("GlowAccountScreen", this)));
            }
            case NAME_STYLE -> {
                var effects = GlowNameStyle.Effect.values();
                var selected = GlowNameStyle.selected();
                int cell = (w - 25) / 2;
                for (int i = 0; i < effects.length; i++) {
                    var effect = effects[i];
                    button(effect.label, x + 10 + i % 2 * (cell + 5), y + 56 + i / 2 * 21, cell,
                        selected.contains(effect), () -> {
                            if (!HubAccount.premium()) {
                                note = "Name effects require Glow Premium.";
                            } else if (!selected.contains(effect) && selected.size() >= GlowNameStyle.LIMIT) {
                                note = "Turn off one effect before adding another.";
                            } else if (GlowNameStyle.toggle(effect)) {
                                note = "";
                                clearAndInit();
                            } else {
                                note = "Could not save your selection.";
                            }
                        });
                }
            }
            case EMOTES -> {
                button("Play T-Pose", x + 10, y + 58, w - 20, true, () -> {
                    if (GlowEmote.play(client)) client.setScreen(null);
                    else note = "Join a world to play T-Pose.";
                });
                button("Stop emote", x + 10, y + 81, w - 20, false, () -> {
                    GlowEmote.stop(client);
                    note = "Emote stopped.";
                });
            }
        }
    }

    private void button(String text,int bx,int by,int width,boolean primary,Runnable action) {
        addDrawableChild(new BadgeButton(bx, by, width, 18, text, primary, action));
    }

    private void open(Page next) {
        client.setScreen(new GlowHubSection(this,next));
    }

    @Override public void close() {
        client.setScreen(parent);
    }

    @Override public boolean shouldPause() {
        return false;
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        int accent = theme.color(0xFFC695FF, 0xFFE9B853);
        context.fillGradient(0, 0, width, height, theme.color(0xA8110D1D, 0xA81D1409), 0xCB08060C);
        context.fillGradient(x, y, x + w, y + 164, theme.color(0xF6241A36, 0xF62B2113), 0xF7120E1A);
        context.fill(x, y, x + 2, y + 164, accent);
        context.drawTextWithShadow(textRenderer, getTitle(), x + 10, y + 13, 0xFFF9F2FF);
        String detail = switch (page) {
            case PREMIUM -> HubAccount.premium() ? "Premium active" : "Link your account to check Premium.";
            case NAME_STYLE -> GlowNameStyle.selected().size() + " / 3 effects";
            case EMOTES -> "T-Pose · Free";
        };
        context.drawTextWithShadow(textRenderer, detail, x + 10, y + 31, accent);
        if (page == Page.NAME_STYLE) {
            context.drawTextWithShadow(textRenderer, GlowNameStyle.preview(client.getSession().getUsername()), x + 72, y + 31, 0xFFF9F2FF);
        }
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(note,w - 20), x + 10, y + 146, accent);
        super.render(context, mouseX, mouseY, delta);
    }
}
