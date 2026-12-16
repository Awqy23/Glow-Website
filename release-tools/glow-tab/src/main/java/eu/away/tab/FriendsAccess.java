package eu.away.tab;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

final class FriendsAccess {
    private static final String EDITION = FabricLoader.getInstance().isModLoaded("away")
        ? "eu.away.client." : "eu.away.cosmetics.";
    private static final Method SESSION = method("FriendSocial", "clipSession");
    private static final Method FRIENDS = method("FriendSocial", "friends");
    private static final Method FRIEND_NAME = method("FriendSocial$Friend", "name");
    private static final Method FRIEND_LINK = method("FriendSocial$Friend", "link");
    private static final Method SAVED = EDITION.equals("eu.away.client.") ? method("Friends", "list") : null;

    private static Set<String> names = Set.of();

    private FriendsAccess() {
    }

    static String session() {
        Object token = invoke(SESSION, null);
        return token instanceof String value && value.matches("[0-9a-f]{64}") ? value : "";
    }

    static boolean isFriend(String name) {
        return names.contains(name.toLowerCase(Locale.ROOT));
    }

    static void refresh() {
        Set<String> updated = new HashSet<>();
        if (invoke(SAVED, null) instanceof List<?> saved) {
            for (Object value : saved) {
                if (value instanceof String name) updated.add(name.toLowerCase(Locale.ROOT));
            }
        }
        if (invoke(FRIENDS, null) instanceof List<?> friends) {
            for (Object friend : friends) {
                if (invoke(FRIEND_LINK, friend) instanceof Enum<?> link && link.name().equals("FRIEND")
                    && invoke(FRIEND_NAME, friend) instanceof String name) {
                    updated.add(name.toLowerCase(Locale.ROOT));
                }
            }
        }
        names = updated;
    }

    private static Method method(String type, String name) {
        try {
            Method method = Class.forName(EDITION + type, false, FriendsAccess.class.getClassLoader())
                .getDeclaredMethod(name);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException e) {
            LoggerFactory.getLogger("Glow Tab").warn("Glow Friends integration unavailable for {}.{}", type, name);
            return null;
        }
    }

    private static Object invoke(Method method, Object target) {
        if (method == null) return null;
        try {
            return method.invoke(target);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
