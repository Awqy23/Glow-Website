package eu.away.tab;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

public final class GlowEmote {
    private static MinecraftClient activeClient;
    private static int playerId;
    private static int remaining;
    private static Perspective previous;

    private GlowEmote() {}

    static boolean play(MinecraftClient client) {
        if (client.player == null) return false;
        if (remaining == 0) {
            previous = client.options.getPerspective();
            if (previous == Perspective.FIRST_PERSON) client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        activeClient = client;
        playerId = client.player.getId();
        remaining = 120;
        return true;
    }

    static void tick(MinecraftClient client) {
        if (remaining == 0) return;
        if (client.player == null || client.player.getId() != playerId || --remaining == 0) stop(client);
    }

    static void stop(MinecraftClient client) {
        if (activeClient == client && previous == Perspective.FIRST_PERSON
            && client.options.getPerspective() == Perspective.THIRD_PERSON_BACK) {
            client.options.setPerspective(previous);
        }
        activeClient = null;
        remaining = 0;
        previous = null;
    }

    public static boolean posing(int entityId) {
        return remaining > 0 && entityId == playerId;
    }
}
