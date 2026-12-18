package eu.away.tab;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.slf4j.LoggerFactory;

enum WorkspacePalette {
    STANDARD, GOLD;

    private static final Method GOLD_THEME = findGoldTheme();
    private static final Field CUSTOM_HOME = option("customTitle", "menuTheme");
    private static final Field CUSTOM_TRANSITIONS = option("customTransitions", "menuTheme");
    private static final Object TITLE = findTitleMenu();
    private static final Method TITLE_ACCENT = findAccent();

    static WorkspacePalette current() {
        if (GOLD_THEME == null) return STANDARD;
        try {
            return (boolean) GOLD_THEME.invoke(null) ? GOLD : STANDARD;
        } catch (ReflectiveOperationException error) {
            return STANDARD;
        }
    }

    int color(int standard, int gold) {
        return this == GOLD ? gold : standard;
    }

    static int titleAccent(int fallback) {
        if (TITLE_ACCENT == null) return fallback;
        try {
            return (int) TITLE_ACCENT.invoke(null, TITLE, fallback);
        } catch (ReflectiveOperationException error) {
            return fallback;
        }
    }

    static boolean customHome() {
        if (current() == GOLD) return true;
        try {
            return CUSTOM_HOME == null || CUSTOM_HOME.getBoolean(null);
        } catch (IllegalAccessException error) {
            return true;
        }
    }

    static boolean customTransitions() {
        if (current() == GOLD) return true;
        try {
            return CUSTOM_TRANSITIONS != null && CUSTOM_TRANSITIONS.getBoolean(null);
        } catch (IllegalAccessException error) {
            return false;
        }
    }

    private static Field option(String clientField, String cosmeticsField) {
        String type = WorkspaceData.CLIENT ? "eu.away.client.ModuleOptions" : "eu.away.cosmetics.CosmeticSettings";
        String name = WorkspaceData.CLIENT ? clientField : cosmeticsField;
        try {
            Field field = Class.forName(type).getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            return null;
        }
    }

    private static Object findTitleMenu() {
        if (GOLD_THEME == null) return null;
        try {
            var menuType = Class.forName(GOLD_THEME.getDeclaringClass().getName() + "$Menu");
            var title = menuType.getDeclaredField("TITLE");
            title.setAccessible(true);
            return title.get(null);
        } catch (ReflectiveOperationException error) {
            return null;
        }
    }

    private static Method findAccent() {
        if (TITLE == null) return null;
        try {
            var accent = GOLD_THEME.getDeclaringClass().getDeclaredMethod("accent", TITLE.getClass(), int.class);
            accent.setAccessible(true);
            return accent;
        } catch (ReflectiveOperationException error) {
            return null;
        }
    }

    private static Method findGoldTheme() {
        String type = WorkspaceData.CLIENT ? "eu.away.client.PremiumMenuColors" : "eu.away.cosmetics.PremiumMenuColors";
        try {
            Method method = Class.forName(type).getDeclaredMethod("goldTheme");
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException error) {
            LoggerFactory.getLogger("Glow Tab").warn("Glow Premium theme integration unavailable for {}", type, error);
            return null;
        }
    }
}
