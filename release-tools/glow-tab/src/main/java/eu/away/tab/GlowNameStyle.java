package eu.away.tab;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

public final class GlowNameStyle {
    static final int LIMIT = 3;
    private static volatile Map<UUID, List<Effect>> shared = Map.of();
    private static final Map<String,Pattern> PATTERNS = new HashMap<>();

    enum Effect {
        AURORA("Aurora"), RAINBOW("Rainbow"), GOLD("Gold"), EMBER("Ember"),
        SHIMMER("Shimmer"), PULSE("Pulse"), BOLD("Bold"), SLANTED("Slanted");

        final String label;
        Effect(String label) { this.label = label; }
    }

    private GlowNameStyle() {}

    static List<Effect> selected() {
        UUID id = localId();
        if (id == null) return List.of();
        var values = WorkspaceData.current.nameStyles.get(id.toString());
        if (values == null) return List.of();
        return parse(values);
    }

    static boolean toggle(Effect effect) {
        UUID id = localId();
        if (id == null || !HubAccount.premium()) return false;
        var styles = new ArrayList<>(selected());
        if (!styles.remove(effect)) {
            if (styles.size() >= LIMIT) return false;
            styles.add(effect);
        }
        WorkspaceData.current.nameStyles.put(id.toString(), styles.stream().map(Enum::name).toList());
        if (!WorkspaceData.save()) return false;
        GlowTab.refreshStyles();
        return true;
    }

    private static UUID localId() {
        return MinecraftClient.getInstance().getSession().getUuidOrNull();
    }

    static JsonArray settingsPayload() {
        UUID id = localId();
        if (id == null || !HubAccount.premium() || !WorkspaceData.current.nameStyles.containsKey(id.toString())) return null;
        var values = new JsonArray();
        selected().forEach(e -> values.add(e.name()));
        return values;
    }

    static void updateShared(Map<UUID, List<String>> styles) {
        var parsed = new HashMap<UUID, List<Effect>>();
        styles.forEach((id, names) -> parsed.put(id, parse(names)));
        shared = Map.copyOf(parsed);
    }

    static List<String> fromJson(JsonElement data) {
        if (data == null || !data.isJsonArray()) return List.of();
        var values = new ArrayList<String>();
        for (JsonElement element : data.getAsJsonArray()) {
            if (values.size() == LIMIT) break;
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) values.add(element.getAsString());
        }
        return values;
    }

    private static List<Effect> parse(List<String> values) {
        var effects = new LinkedHashSet<Effect>();
        for (String value : values) {
            if (value == null) continue;
            try {
                effects.add(Effect.valueOf(value));
            } catch (IllegalArgumentException ignored) {}
            if (effects.size() >= LIMIT) break;
        }
        return List.copyOf(effects);
    }

    static Text preview(String display) {
        return paint(display, Style.EMPTY, selected(), System.nanoTime() / 1e9);
    }

    public static Text apply(Text display, UUID id, String username) {
        if (display == null || id == null || username == null || username.isEmpty()) return display;
        boolean self = id.equals(localId());
        List<Effect> effects = self
            ? HubAccount.premium() ? selected() : List.of()
            : GlowTab.badge(id) == null ? List.of() : shared.getOrDefault(id, List.of());
        if (effects.isEmpty()) return display;

        Pattern matcher = PATTERNS.computeIfAbsent(username.toLowerCase(java.util.Locale.ROOT),
            name -> Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])",
                Pattern.CASE_INSENSITIVE));
        if (PATTERNS.size() > 256) PATTERNS.clear();
        var hit = matcher.matcher(display.getString());
        if (!hit.find()) return display;
        int from = hit.start(), to = hit.end();
        int[] cursor = {0};
        double seconds = System.nanoTime() / 1e9;
        var styled = Text.empty();
        display.visit((style, part) -> {
            int start = cursor[0];
            cursor[0] += part.length();
            int left = Math.max(start, from) - start;
            int right = Math.min(cursor[0], to) - start;
            if (left >= right) {
                styled.append(Text.literal(part).setStyle(style));
                return Optional.empty();
            }
            if (left > 0) styled.append(Text.literal(part.substring(0,left)).setStyle(style));
            styled.append(paint(part.substring(left,right), style, effects, seconds));
            if (right < part.length()) styled.append(Text.literal(part.substring(right)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return styled;
    }

    private static MutableText paint(String value, Style base, List<Effect> effects, double seconds) {
        var text = Text.empty();
        boolean changesColor = effects.stream().anyMatch(e -> e != Effect.BOLD && e != Effect.SLANTED);
        for (int i = 0; i < value.length(); i++) {
            Style style = base;
            int rgb = base.getColor() == null ? 0xEDE3FF : base.getColor().getRgb();
            int colors = 0;
            double wave = (Math.sin(seconds * 3.2 + i * .55) + 1) / 2;
            for (var effect : effects) {
                switch (effect) {
                    case BOLD -> style = style.withBold(true);
                    case SLANTED -> style = style.withItalic(true);
                    case SHIMMER, PULSE -> {}
                    default -> {
                        int tint = switch (effect) {
                            case AURORA -> mix(0x9DEBFC, 0xC484FF, wave);
                            case RAINBOW -> Color.HSBtoRGB((float) ((seconds * .15 + i * .092) % 1), .65f, 1) & 0xFFFFFF;
                            case GOLD -> mix(0xCF8735, 0xFFF0B4, wave);
                            case EMBER -> mix(0xF27232, 0xFFD87B, wave);
                            default -> rgb;
                        };
                        rgb = colors++ == 0 ? tint : mix(rgb, tint, .5);
                    }
                }
            }
            if (effects.contains(Effect.SHIMMER)) rgb = mix(rgb, 0xFFFFFF, wave * .78);
            if (effects.contains(Effect.PULSE)) rgb = mix(rgb, 0x362742, (1 - wave) * .55);
            if (changesColor) style = style.withColor(rgb);
            text.append(Text.literal(value.substring(i, i + 1)).setStyle(style));
        }
        return text;
    }

    private static int mix(int a, int b, double amount) {
        int red = (int) Math.round((a >> 16 & 255) * (1 - amount) + (b >> 16 & 255) * amount);
        int green = (int) Math.round((a >> 8 & 255) * (1 - amount) + (b >> 8 & 255) * amount);
        int blue = (int) Math.round((a & 255) * (1 - amount) + (b & 255) * amount);
        return red << 16 | green << 8 | blue;
    }
}
