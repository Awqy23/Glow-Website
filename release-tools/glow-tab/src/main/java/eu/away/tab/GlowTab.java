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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;

public final class GlowTab implements ClientModInitializer {
    public enum Badge {
        STANDARD, PREMIUM, OG, PREMIUM_OG, OWNER;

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
    private static String settingsAccount = "";
    private static Visibility visibility = Visibility.LOADING;
    private static boolean needsInitialSync;
    private static boolean needsSettings = true;
    private static boolean savingSettings;

    enum Visibility { LOADING, UNLINKED, HIDDEN, SHARED, ERROR }
    private static List<PlayerListEntry> tabEntries = List.of();

    @Override
    public void onInitializeClient() {
        GlowHome.install();
        GlowVisualModules.register();
        BadgeMenu.register();
        GlowWorkspace.register();
        ClientTickEvents.END_CLIENT_TICK.register(GlowTab::tick);
    }

    public static Badge badge(UUID player) {
        return !player.equals(hiddenSelf) && System.nanoTime() - badgesExpireAt < 0 ? badges.get(player) : null;
    }

    public static void setTabEntries(List<PlayerListEntry> entries) {
        tabEntries = entries;
    }

    public static boolean isFriend(PlayerListEntry entry) {
        return FriendsAccess.isFriend(entry.getProfile().name());
    }

    static Visibility visibility() {
        return visibility;
    }

    static boolean saving() {
        return savingSettings || requestedSharing != null;
    }

    static void refreshSettings() {
        needsSettings = true;
        visibility = FriendsAccess.session().isEmpty() ? Visibility.UNLINKED : Visibility.LOADING;
    }

    static void refreshStyles() {
        needsInitialSync = true;
        nextHeartbeat = System.nanoTime();
        nextQuery = nextHeartbeat;
    }

    static void setSharing(boolean show) {
        if (visibility != Visibility.HIDDEN && visibility != Visibility.SHARED) return;
        requestedSharing = show;
        if (!show) hiddenSelf = MinecraftClient.getInstance().getSession().getUuidOrNull();
    }

    private static void tick(MinecraftClient client) {
        long now = System.nanoTime();
        var server = client.getNetworkHandler();
        GlowEmote.tick(client);
        FriendsAccess.refresh();
        if (currentServer != server) {
            currentServer = server;
            badges = Map.of();
            GlowNameStyle.updateShared(Map.of());
            tabEntries = List.of();
            nextQuery = now;
            nextHeartbeat = now;
        }
        String token = FriendsAccess.session();
        if (!settingsAccount.equals(token)) {
            settingsAccount = token;
            needsInitialSync = !token.isEmpty();
            nextHeartbeat = now;
            requestedSharing = null;
            refreshSettings();
        }
        if (inFlight) return;

        Boolean toggle = requestedSharing;
        boolean showList = server != null && client.options.playerListKey.isPressed();
        boolean query = server != null && client.world != null
            && (showList || client.world.getPlayers().size() > 1) && now - nextQuery >= 0;
        boolean heartbeat = (server != null || needsInitialSync) && !token.isEmpty() && now - nextHeartbeat >= 0;
        boolean settings = client.currentScreen instanceof BadgeSettingsScreen && needsSettings && !token.isEmpty();
        if (toggle == null && !query && !heartbeat && !settings) return;
        if (settings) needsSettings = false;

        JsonObject payload = new JsonObject();
        List<UUID> visible = List.of();
        if (query) {
            var displayed = showList && !tabEntries.isEmpty() ? tabEntries.stream()
                .map(entry -> entry.getProfile().id()) : client.world.getPlayers().stream()
                .map(player -> player.getUuid());
            visible = java.util.stream.Stream.concat(displayed, server.getListedPlayerListEntries().stream()
                .map(entry -> entry.getProfile().id())).distinct().limit(80).toList();
        }
        JsonArray players = new JsonArray();
        visible.forEach(id -> players.add(id.toString()));
        payload.add("players", players);
        if (toggle != null) {
            savingSettings = true;
            payload.addProperty("sharing", toggle);
            requestedSharing = null;
        }
        payload.addProperty("playing", server != null);
        if (!token.isEmpty()) {
            payload.addProperty("default_on", true);
            if (heartbeat) {
                var nameStyles = GlowNameStyle.settingsPayload();
                if (nameStyles != null) payload.add("name_styles", nameStyles);
            }
        }
        payload.addProperty("want_styles", true);

        HttpRequest.Builder request = HttpRequest.newBuilder(ENDPOINT)
            .timeout(Duration.ofSeconds(7))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString()));
        if (!token.isEmpty()) request.header("Authorization", "Bearer " + token);

        if (query) nextQuery = now + QUERY_INTERVAL;
        if (heartbeat || toggle != null) nextHeartbeat = now + HEARTBEAT_INTERVAL;
        inFlight = true;
        List<UUID> queriedPlayers = visible;
        HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString())
            .whenComplete((response, failure) -> client.execute(() -> {
                inFlight = false;
                boolean sameServer = currentServer == server && client.getNetworkHandler() == server;
                boolean sameAccount = token.equals(FriendsAccess.session());
                finish(response, failure, toggle, sameServer && query, queriedPlayers,
                    sameAccount, settings || toggle != null);
            }));
    }

    private static void finish(HttpResponse<String> response, Throwable failure,
                               Boolean toggle, boolean query, List<UUID> players,
                               boolean sameAccount, boolean changedSettings) {
        if (toggle != null) savingSettings = false;
        try {
            if (failure != null || response.statusCode() != 200) throw new IllegalStateException();
            JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
            if (query) updateBadges(result, players);
            if (!sameAccount || settingsAccount.isEmpty() || requestedSharing != null) return;
            needsInitialSync = false;
            boolean shared = result.get("sharing").getAsBoolean();
            visibility = !result.get("linked").getAsBoolean() ? Visibility.UNLINKED
                : shared ? Visibility.SHARED : Visibility.HIDDEN;
            if (shared) hiddenSelf = null;
            if (toggle != null) nextQuery = System.nanoTime();
        } catch (RuntimeException error) {
            if (sameAccount && changedSettings && requestedSharing == null) {
                visibility = Visibility.ERROR;
            }
        }
    }

    private static void updateBadges(JsonObject response, List<UUID> players) {
        JsonObject data = response.getAsJsonObject("badges");
        JsonObject nameStyles = response.get("name_styles") instanceof JsonObject values ? values : new JsonObject();
        var owners = new HashSet<String>();
        if (response.get("owners") instanceof JsonArray values) {
            for (JsonElement value : values) {
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    owners.add(value.getAsString());
                }
            }
        }
        Map<UUID, Badge> found = new HashMap<>();
        Map<UUID, List<String>> styles = new HashMap<>();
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
            if (badge != null) {
                found.put(player, owners.contains(player.toString()) ? Badge.OWNER : badge);
                var effects = GlowNameStyle.fromJson(nameStyles.get(player.toString()));
                if (!effects.isEmpty()) styles.put(player, effects);
            }
        }
        badges = Map.copyOf(found);
        badgesExpireAt = System.nanoTime() + BADGE_LIFETIME;
        GlowNameStyle.updateShared(styles);
    }
}
