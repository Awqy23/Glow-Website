package eu.away.tab;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class FreecamTerrain {
    private static final MethodHandle ACTIVE = activeMethod();

    private FreecamTerrain() {}

    public static boolean active() {
        try {
            return ACTIVE != null && (boolean) ACTIVE.invokeExact();
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("Could not check the active camera", failure);
        }
    }

    private static MethodHandle activeMethod() {
        try {
            String name = WorkspaceData.CLIENT ? "eu.away.client.Freecam" : "eu.away.cosmetics.FreeCamera";
            return MethodHandles.publicLookup().findStatic(Class.forName(name, false, FreecamTerrain.class.getClassLoader()),
                "active", MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException error) {
            return null;
        }
    }
}
