package eu.away.tab;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class HubAccount {
    private static final String EDITION = WorkspaceData.CLIENT ? "eu.away.client." : "eu.away.cosmetics.";
    private static final Method PREMIUM = method("GlowAccount", "premium");
    private static final Method LINKED = method("GlowAccount", "linked");
    private static final Class<?> ACTION = nativeType("FriendSocial$Action");
    private static final Constructor<?> ACTION_CONSTRUCTOR = constructor(ACTION);
    private static final Method QUEUE = ACTION == null ? null : method("FriendSocial", "queue", ACTION);
    private static final Field STATUS = statusField();

    private HubAccount() {}

    public static boolean premium() {
        return call(PREMIUM);
    }

    static boolean linked() {
        return call(LINKED);
    }

    public static boolean sendByName(String name) {
        if (!linked()) {
            status("Link your Minecraft account to add friends by name.");
            return false;
        }
        if (QUEUE == null || ACTION_CONSTRUCTOR == null) return false;
        try {
            return Boolean.TRUE.equals(QUEUE.invoke(null, ACTION_CONSTRUCTOR.newInstance("request_name", name)));
        } catch (ReflectiveOperationException error) {
            status("Could not send this request.");
            return false;
        }
    }

    private static void status(String message) {
        if (STATUS == null) return;
        try {
            STATUS.set(null, message);
        } catch (ReflectiveOperationException ignored) {}
    }

    private static boolean call(Method method) {
        if (method == null) return false;
        try {
            return Boolean.TRUE.equals(method.invoke(null));
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private static Method method(String type, String name, Class<?>... params) {
        Class<?> klass = nativeType(type);
        if (klass == null) return null;
        try {
            Method method = klass.getDeclaredMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static Class<?> nativeType(String name) {
        try {
            return Class.forName(EDITION + name, false, HubAccount.class.getClassLoader());
        } catch (ClassNotFoundException ignored) {
            return null;
        }
    }

    private static Constructor<?> constructor(Class<?> klass) {
        if (klass == null) return null;
        try {
            var c = klass.getDeclaredConstructor(String.class, String.class);
            c.setAccessible(true);
            return c;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static Field statusField() {
        Class<?> type = nativeType("FriendSocial");
        if (type == null) return null;
        try {
            Field field = type.getDeclaredField("status");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }
}
