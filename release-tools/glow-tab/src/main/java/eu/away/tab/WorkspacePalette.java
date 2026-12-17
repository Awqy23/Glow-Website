package eu.away.tab;

import java.lang.reflect.Method;
import org.slf4j.LoggerFactory;

enum WorkspacePalette {
    STANDARD, GOLD;

    private static final Method GOLD_THEME = findGoldTheme();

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
