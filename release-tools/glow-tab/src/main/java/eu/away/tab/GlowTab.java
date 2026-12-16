package eu.away.tab;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import eu.away.tab.mixin.PlayerListEntriesAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class GlowTab implements ClientModInitializer {
    public enum Badge {
        STANDARD, PREMIUM, OG, PREMIUM_OG;

        public boolean premium() {
            return this == PREMIUM || this == PREMIUM_OG;
        }

        public boolean og() {
            return this == OG || this == PREMIUM_OG;
        }
    }

    private static final URI ENDPOINT = URI.create(
        "https://npramfvuzjkotkcvvcoo.supabase.co/functions/v1/glow-tab-badges");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private static final long QUERY_INTERVAL = TimeUnit.SECONDS.toNanos(8);
    private static final long HEARTBEAT_INTERVAL = TimeUnit.SECONDS.toNanos(18);
    private static final long BADGE_LIFETIME = TimeUnit.SECONDS.toNanos(20);
        private static Map<UUID, Badge> badges = Map.of();
    private static long badgesExpireAt, nextQuery, nextHeartbeat;
    private static ClientPlayNetworkHandler currentServer;
    private static boolean inFlight;
    private static Boolean requestedSharing;
    private static UUID hiddenSelf;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(GlowTab::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            literal("glowtabbadge")
                .executes(context -> {
                    context.getSource().sendFeedback(Text.literal(
                        "Use /glowtabbadge on or /glowtabbadge off. New accounts start hidden."));
                    return 1;
                })
                .then(literal("on").executes(context -> setSharing(context.getSource().getClient(), true)))
                .then(literal("off").executes(context -> setSharing(context.getSource().getClient(), false)))));
    }

    public static Badge badge(UUID player) {
        return !player.equals(hiddenSelf) && System.nanoTime() - badgesExpireAt < 0 ? badges.get(player) : null;
    }

    public static boolean isFriend(PlayerListEntry entry) {
        return FriendsAccess.isFriend(entry.getProfile().name());
    }

    private static int setSharing(MinecraftClient client, boolean show) {
        if (FriendsAccess.session().isEmpty()) {
            message(client, "Open Glow Friends → Account and link your Minecraft account first.");
            return 0;
        }
        requestedSharing = show;
        if (!show) hiddenSelf = client.getSession().getUuidOrNull();
        message(client, show ? "Turning on your Glow badge…" : "Hiding your Glow badge…");
        return 1;
    }

    private static void tick(MinecraftClient client) {
        long now = System.nanoTime();
        var server = client.getNetworkHandler();
        FriendsAccess.refresh();
        if (currentServer != server) {
            currentServer = server;
            badges = Map.of();
            nextQuery = now;
            nextHeartbeat = now;
        }
        if (inFlight) return;

        Boolean toggle = requestedSharing;
        boolean showList = server != null && client.options.playerListKey.isPressed();
        String token = FriendsAccess.session();
        boolean query = showList && now - nextQuery >= 0;
        boolean heartbeat = server != null && !token.isEmpty() && now - nextHeartbeat >= 0;
        if (toggle == null && !query && !heartbeat) return;

        JsonObject payload = new JsonObject();
        var tab = (PlayerListEntriesAccessor) client.inGameHud.getPlayerListHud();
        List<UUID> visible = query ? tab.glowTabEntries().stream()
            .map(entry -> entry.getProfile().id()).distinct().toList() : List.of();
        JsonArray players = new JsonArray();
        visible.forEach(id -> players.add(id.toString()));
        payload.add("players", players);
        if (toggle != null) {
            payload.addProperty("sharing", toggle);
            requestedSharing = null;
        }
        payload.addProperty("playing", server != null);

        HttpRequest.Builder request = HttpRequest.newBuilder(ENDPOINT)
            .timeout(Duration.ofSeconds(7))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString()));
        if (!token.isEmpty()) request.header("Authorization", "Bearer " + token);

        if (query) nextQuery = now + QUERY_INTERVAL;
        if (heartbeat || toggle != null) nextHeartbeat = now + HEARTBEAT_INTERVAL;
        inFlight = true;
        HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString())
            .whenComplete((response, failure) -> client.execute(() -> {
                inFlight = false;
                boolean sameServer = currentServer == server && client.getNetworkHandler() == server;
                finish(client, response, failure, toggle, sameServer && query, visible);
            }));
    }

    private static void finish(MinecraftClient client, HttpResponse<String> response, Throwable failure,
                               Boolean toggle, boolean query, List<UUID> players) {
        try {
            if (failure != null || response.statusCode() != 200) throw new IllegalStateException();
            JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
            if (query) updateBadges(result.getAsJsonObject("badges"), players);
            if (toggle == null || requestedSharing != null) return;
            if (!result.get("linked").getAsBoolean()) {
                message(client, "Open Glow Friends → Account and link your Minecraft account first.");
            } else if (result.get("sharing").getAsBoolean() == toggle) {
                if (toggle) hiddenSelf = null;
                message(client, toggle ? "Your Glow tab badge is visible to Glow players."
                    : "Your Glow tab badge is hidden.");
                nextQuery = System.nanoTime();
            } else {
                message(client, "The badge setting could not be saved.");
            }
        } catch (RuntimeException e) {
            if (toggle != null && requestedSharing == null) {
                message(client, "The badge service could not save your setting. Try the command again.");
            }
        }
    }

    private static void updateBadges(JsonObject data, List<UUID> players) {
        Map<UUID, Badge> found = new HashMap<>();
        for (UUID player : players) {
            JsonElement value = data.get(player.toString());
            if (value == null || !value.isJsonPrimitive()) continue;
            Badge badge = switch (value.getAsString()) {
                case "standard" -> Badge.STANDARD;
                case "premium" -> Badge.PREMIUM;
                case "og" -> Badge.OG;
                case "premium_og" -> Badge.PREMIUM_OG;
                default -> null;
            };
            if (badge != null) found.put(player, badge);
        }
        badges = Map.copyOf(found);
        badgesExpireAt = System.nanoTime() + BADGE_LIFETIME;
    }

    private static void message(MinecraftClient client, String message) {
        if (client.player != null) client.player.sendMessage(Text.literal("[Glow] " + message), false);
    }
}
