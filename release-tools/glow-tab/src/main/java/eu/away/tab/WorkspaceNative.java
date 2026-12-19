package eu.away.tab;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

final class WorkspaceNative {
    private static final boolean CLIENT = WorkspaceData.CLIENT;
    private static final String PKG = CLIENT ? "eu.away.client." : "eu.away.cosmetics.";
    private static final List<String> CLIENT_LOOK_MODULES = List.of("CHARACTER_MODELS", "WEAPON_COSMETICS",
        "TOTEM_TEXTURE", "ELYTRA_TEXTURE", "ITEM_GLOW", "PLAYER_TRAILS");
    private static final List<String> COSMETICS_LOOK_MODULES = List.of("PLAYER_TRAILS", "JUMP_CIRCLES", "AURA_HAT");
    private static final String SETTINGS = CLIENT ? "ModuleOptions" : "CosmeticSettings";

    record Module(Object value, String name, String group) {}
    private record Option(String type, String field, int min, int max) {}

    private static final List<Option> APPEARANCE = CLIENT
        ? List.of(
            new Option(SETTINGS, "characterStyle", 0, 9), new Option(SETTINGS, "weaponStyle", 0, 4),
            new Option(SETTINGS, "colorIndex", 0, 4), new Option(SETTINGS, "glowRgb", -1, 0xFFFFFF), new Option(SETTINGS, "handGlow", 0, 1),
            new Option(SETTINGS, "weaponInspect", 0, 1), new Option(SETTINGS, "butterflyTrail", 0, 1),
            new Option(SETTINGS, "uiTheme", 0, 11), new Option(SETTINGS, "totemStyle", 0, 4),
            new Option(SETTINGS, "elytraStyle", 0, 4))
        : List.of(
            new Option(SETTINGS, "skinStyle", 0, 10), new Option(SETTINGS, "weaponStyle", 0, 4),
            new Option(SETTINGS, "glowColor", 0, 8), new Option(SETTINGS, "itemGlow", 0, 1),
            new Option(SETTINGS, "weaponInspect", 0, 1), new Option(SETTINGS, "studioColor", 0, 11));
    private static final List<Option> CAMERA = CLIENT
        ? List.of(new Option(SETTINGS, "customFov", 30, 150), new Option(SETTINGS, "handFov", 30, 150),
            new Option(SETTINGS, "linkHandFov", 0, 1))
        : List.of(new Option("VisualSettings", "customFov", 0, 1), new Option("VisualSettings", "worldFov", 30, 150),
            new Option("VisualSettings", "handFov", 30, 150));

    private WorkspaceNative() {}

    static boolean isRoot(Screen screen) {
        return switch (screen.getClass().getName()) {
            case "eu.away.client.AwayScreen", "eu.away.client.ModuleStudioScreen",
                "eu.away.cosmetics.CosmeticsScreen", "eu.away.cosmetics.CosmeticsStudioScreen" -> true;
            default -> false;
        };
    }

    static Screen nativeScreen(String name, Screen parent) {
        try {
            Constructor<?> constructor = type(name).getDeclaredConstructor(Screen.class);
            constructor.setAccessible(true);
            return (Screen) constructor.newInstance(parent);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Glow screen unavailable: " + name, error);
        }
    }

    static Screen appearanceScreen(Screen parent) {
        if (!CLIENT) return nativeScreen("VisualEffectsScreen", parent);
        try {
            Constructor<?> constructor = type("CosmeticScreen").getDeclaredConstructor(Screen.class, boolean.class);
            constructor.setAccessible(true);
            return (Screen) constructor.newInstance(parent, true);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not open glow cosmetic control", error);
        }
    }

    static void selectLayout(String name) {
        try {
            if (CLIENT) {
                Field f = field("LocalConfig", "layout");
                for (Object value : f.getType().getEnumConstants()) {
                    if (((Enum<?>) value).name().equals(name)) f.set(null, value);
                }
            } else {
                field(SETTINGS, "studioLayout").setBoolean(null, name.equals("STUDIO"));
            }
            saveNative();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not select the Glow layout", error);
        }
    }

    static Screen root(Screen parent) {
        return CLIENT ? (Screen) call("AwayScreen", "open", new Class<?>[0], null)
            : (Screen) call("CosmeticsScreen", "open", new Class<?>[]{Screen.class}, null, parent);
    }

    static Screen moduleMenu(Screen parent) {
        return WorkspaceData.current.customLayout ? new ModuleCanvas(parent, false, false) : root(parent);
    }

    static List<Module> modules() {
        var modules = new ArrayList<Module>();
        String name = CLIENT ? "State$Module" : "VisualSettings$Effect";
        try {
            Field label = field(name, "label");
            Field group = field(name, CLIENT ? "category" : "group");
            for (Object value : type(name).getEnumConstants()) {
                if (CLIENT && (boolean)call("State", "hidden", new Class<?>[]{type(name)}, null, value)) continue;
                modules.add(new Module(value, (String) label.get(value), group.get(value).toString()));
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not read Glow modules", error);
        }
        for (var feature : GlowVisualModules.Feature.values()) {
            if (feature.cosmeticsOnly && CLIENT) continue;
            modules.add(new Module(feature, feature.label, feature.group));
        }
        return modules;
    }

    static boolean matches(Module module, String[] parts) {
        String id = ((Enum<?>) module.value).name();
        String aliases = switch (id) {
            case "BRIGHT" -> "fullbright";
            case "COPY_COORDS" -> "coord snapper";
            case "COLOR_SATURATION" -> "color grading";
            case "BLOCK_HIGHLIGHT" -> "block overlay";
            case "TARGET_RENDER" -> "target esp";
            case "JUMP_CIRCLES" -> "jump circles rings";
            case "FPS_BOOSTER" -> "performance";
            case "MUSIC_TEXT" -> "spotify hud";
            case "VIEWMODEL" -> "hand pose";
            case "WAYPOINT" -> "waypoints";
            case "PREVIEW_STATS" -> "fake stats";
            case "HAND_GLINT" -> "hand aura";
            case "SLOW_SWING" -> "swing animation";
            case "AMBIENT_SPARKS" -> "ambient particles";
            case "CHARACTER_MODELS" -> "3d character";
            case "WEAPON_COSMETICS", "KARAMBIT", "BUTTERFLY" -> "cs knife";
            default -> "";
        };
        String searchable = (module.name + " " + module.group + " " + id.replace('_', ' ') + " " + aliases)
            .toLowerCase(java.util.Locale.ROOT);
        for (String part : parts) if (!searchable.contains(part)) return false;
        return true;
    }

    static boolean enabled(Module module) {
        if (module.value instanceof GlowVisualModules.Feature feature) return feature.enabled();
        try {
            return CLIENT ? field("State$Module", "enabled").getBoolean(module.value)
                : (boolean)call("VisualSettings$Effect", "enabled", new Class<?>[0], module.value);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not read the module state", error);
        }
    }

    static void toggle(MinecraftClient client, Module module) {
        if (module.value instanceof GlowVisualModules.Feature feature) {
            if (feature == GlowVisualModules.Feature.STAFF_LIST && !HubAccount.premium()) {
                client.setScreen(new VisualModuleSettings(client.currentScreen, feature));
                return;
            }
            feature.toggle();
            return;
        }
        if (CLIENT) call("ModuleKeys", "toggle", new Class<?>[]{MinecraftClient.class, module.value.getClass()}, null, client, module.value);
        else {
            call("VisualSettings$Effect", "toggle", new Class<?>[0], module.value);
            saveNative();
        }
    }

    static void openModuleSettings(MinecraftClient client, Screen parent, Module module) {
        if (module.value instanceof GlowVisualModules.Feature feature) {
            client.setScreen(new VisualModuleSettings(parent, feature));
            return;
        }
        if (!CLIENT) {
            client.setScreen(nativeScreen("VisualEffectsScreen", parent));
            return;
        }
        try {
            Constructor<?> constructor = type("ModuleSettingsScreen").getDeclaredConstructor(Screen.class, module.value.getClass());
            constructor.setAccessible(true);
            client.setScreen((Screen) constructor.newInstance(parent, module.value));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not open the module settings", error);
        }
    }

    static WorkspaceData.Look capture(MinecraftClient client, boolean profile) {
        var values = new LinkedHashMap<String, String>();
        for (Option option : APPEARANCE) capture(values, option);
        for (Module module : modules()) {
            String id = ((Enum<?>)module.value).name();
            if ((CLIENT ? CLIENT_LOOK_MODULES : COSMETICS_LOOK_MODULES).contains(id)
                || profile && module.group.equalsIgnoreCase("hud")) {
                values.put("visual.enabled." + id, Boolean.toString(enabled(module)));
            }
        }
        var keys = new LinkedHashMap<String, String>();
        if (profile) {
            for (Option option : CAMERA) capture(values, option);
            values.put("minecraft.fov", client.options.getFov().getValue().toString());
            for (KeyBinding binding : client.options.allKeys) {
                if (isGlowKey(binding)) keys.put(binding.getId(), binding.getBoundKeyTranslationKey());
            }
            if (CLIENT) {
                var layout = new Properties();
                call("HudLayout", "save", new Class<?>[]{Properties.class}, null, layout);
                for (String key : layout.stringPropertyNames()) values.put(key, layout.getProperty(key));

            }
        }
        return new WorkspaceData.Look(values, keys, profile ? new LinkedHashMap<>(WorkspaceData.current.hud) : Map.of());
    }

    static void apply(MinecraftClient client, WorkspaceData.Look look, boolean profile) {
        if (look == null || look.appearance() == null) return;
        for (Option option : APPEARANCE) apply(look.appearance(), option);
        for (Module module : modules()) {
            String id = ((Enum<?>)module.value).name();
            if (!(CLIENT ? CLIENT_LOOK_MODULES : COSMETICS_LOOK_MODULES).contains(id)
                && !(profile && module.group.equalsIgnoreCase("hud"))) continue;
            String value = look.appearance().get("visual.enabled." + id);
            if (value != null) setVisual(module, Boolean.parseBoolean(value));
        }
        if (profile) {
            for (Option option : CAMERA) apply(look.appearance(), option);
            int fov = number(look.appearance().get("minecraft.fov"), client.options.getFov().getValue());
            client.options.getFov().setValue(Math.clamp(fov, 30, 110));
            if (look.keys() != null) {
                for (KeyBinding binding : client.options.allKeys) {
                    var value = look.keys().get(binding.getId());
                    if (value != null && isGlowKey(binding)) {
                        try { binding.setBoundKey(InputUtil.fromTranslationKey(value)); }
                        catch (IllegalArgumentException ignored) {}
                    }
                }
            }
            KeyBinding.updateKeysByCode();
            client.options.write();
            if (CLIENT) {
                var layout = new Properties();
                look.appearance().forEach((key, value) -> {
                    if (key.startsWith("hud.")) layout.setProperty(key, value);
                });
                call("HudLayout", "clearPositions", new Class<?>[0], null);
                call("HudLayout", "load", new Class<?>[]{Properties.class}, null, layout);

            }
            if (look.hud() != null) WorkspaceData.current.hud = new LinkedHashMap<>(look.hud());
        }
        saveNative();
    }

    static boolean isGlowKey(KeyBinding binding) {
        return binding.getId().startsWith("key.away") || binding.getId().startsWith("key.glow");
    }

    static String currentChoice(boolean skin) {
        String list = CLIENT ? (skin ? "CHARACTER_NAMES" : "WEAPON_NAMES") : (skin ? "SKINS" : "WEAPONS");
        try {
            String[] labels = (String[])field(SETTINGS, list).get(null);
            return labels[Math.clamp(field(SETTINGS, currentField(skin)).getInt(null), 0, labels.length - 1)];
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Glow cosmetic names unavailable", error);
        }
    }

    static void cycleChoice(boolean skin) {
        try {
            Field f = field(SETTINGS, currentField(skin));
            if (!skin || !CLIENT) {
                int count = skin ? (int)call(SETTINGS, "availableSkins", new Class<?>[0], null) : 5;
                f.setInt(null, (f.getInt(null) + 1) % count);
            } else {
                int[] standard = {0, 1, 2, 3, 5, 6, 7, 8};
                int selected = f.getInt(null);
                int index = 0;
                for (int i = 0; i < standard.length; i++) {
                    if (standard[i] == selected) index = (i + 1) % standard.length;
                }
                f.setInt(null, standard[index]);
            }
            if (CLIENT) {
                String moduleName = skin ? "CHARACTER_MODELS" : "WEAPON_COSMETICS";
                for (Module module : modules()) {
                    if (((Enum<?>)module.value).name().equals(moduleName)) {
                        setVisual(module, skin || f.getInt(null) != 0);
                        break;
                    }
                }
            }
            saveNative();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not change the selected cosmetic", error);
        }
    }

    private static void setVisual(Module module, boolean value) {
        if (enabled(module) == value) return;
        if (module.value instanceof GlowVisualModules.Feature feature) {
            feature.toggle();
            return;
        }
        try {
            if (CLIENT) field("State$Module", "enabled").setBoolean(module.value, value);
            else call("VisualSettings$Effect", "toggle", new Class<?>[0], module.value);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not apply visual module settings", error);
        }
    }

    private static String currentField(boolean skin) {
        return !skin ? "weaponStyle" : CLIENT ? "characterStyle" : "skinStyle";
    }

    static void saveNative() {
        call(CLIENT ? "LocalConfig" : SETTINGS, "save", new Class<?>[0], null);
    }

    private static void capture(Map<String, String> into, Option option) {
        try {
            into.put(option.type + "." + option.field, field(option.type, option.field).get(null).toString());
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not read " + option.field, error);
        }
    }

    private static void apply(Map<String, String> from, Option option) {
        String value = from.get(option.type + "." + option.field);
        if (value == null) return;
        try {
            Field f = field(option.type, option.field);
            if (f.getType() == boolean.class) f.setBoolean(null, Boolean.parseBoolean(value));
            else f.setInt(null, Math.clamp(number(value, f.getInt(null)), option.min, option.max));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not apply " + option.field, error);
        }
    }

    private static int number(String value, int fallback) {
        try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return fallback; }
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(PKG + name);
    }

    private static Field field(String owner, String name) throws ReflectiveOperationException {
        Field field = type(owner).getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object call(String owner, String name, Class<?>[] params, Object target, Object... args) {
        try {
            Method method = type(owner).getDeclaredMethod(name, params);
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Glow method unavailable: " + owner + "." + name, error);
        }
    }
}
