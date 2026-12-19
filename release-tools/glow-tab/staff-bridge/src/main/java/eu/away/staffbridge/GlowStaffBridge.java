package eu.away.staffbridge;

import eu.away.tab.protocol.StaffRosterWire;
import eu.away.tab.protocol.StaffRosterWire.Change;
import eu.away.tab.protocol.StaffRosterWire.Member;
import eu.away.tab.protocol.StaffRosterWire.Role;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class GlowStaffBridge extends JavaPlugin implements Listener {
    private static final String VIEW = "glowstaffbridge.view";
    private static final String HIDDEN = "glowstaffbridge.hidden";
    private final Map<UUID, View> views = new HashMap<>();
    private final Set<UUID> joined = new HashSet<>();

    private record Published(Player player, Member member) {}

    private static final class View {
        Map<UUID, Member> current = Map.of();
        final Map<UUID, Member> left = new LinkedHashMap<>();
    }

    @Override public void onEnable() {
        getServer().getMessenger().registerOutgoingPluginChannel(this, StaffRosterWire.CHANNEL);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::sendSnapshots, 20L, 20L);
    }

    @Override public void onDisable() {
        for (Player viewer : getServer().getOnlinePlayers()) {
            if (views.containsKey(viewer.getUniqueId())) send(viewer, StaffRosterWire.UNAVAILABLE);
        }
        views.clear();
        joined.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        getServer().getScheduler().runTask(this, () -> {
            if (event.getPlayer().isOnline()) joined.add(id);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player departing = event.getPlayer();
        UUID id = departing.getUniqueId();
        joined.remove(id);
        views.remove(id);
        if (member(departing) == null) return;
        for (Player viewer : getServer().getOnlinePlayers()) {
            View view = views.get(viewer.getUniqueId());
            if (view == null || !authorized(viewer) || !viewer.canSee(departing)) continue;
            Member known = view.current.get(id);
            if (known != null && view.left.size() < StaffRosterWire.MAX_EVENTS) view.left.put(id, known);
        }
    }

    private void sendSnapshots() {
        var online = getServer().getOnlinePlayers();
        var published = new ArrayList<Published>();
        for (Player player : online) {
            Member entry = member(player);
            if (entry != null) published.add(new Published(player, entry));
        }
        published.sort(Comparator.comparing((Published p) -> p.member.role())
            .thenComparing(p -> p.member.name(), String.CASE_INSENSITIVE_ORDER));
        for (Player viewer : online) {
            UUID id = viewer.getUniqueId();
            if (!authorized(viewer)) {
                if (views.remove(id) != null) send(viewer, StaffRosterWire.UNAVAILABLE);
                continue;
            }
            var roster = new LinkedHashMap<UUID, Member>();
            for (Published entry : published) {
                if (roster.size() >= StaffRosterWire.MAX_STAFF) break;
                if (viewer.canSee(entry.player())) roster.put(entry.player().getUniqueId(), entry.member());
            }
            var events = new ArrayList<StaffRosterWire.Event>();
            View existing = views.get(id);
            if (existing != null) {
                for (var departed : existing.left.entrySet()) {
                    if (!roster.containsKey(departed.getKey())) {
                        events.add(new StaffRosterWire.Event(departed.getValue(), Change.LEFT));
                    }
                }
                for (var entry : roster.entrySet()) {
                    if (events.size() >= StaffRosterWire.MAX_EVENTS) break;
                    if (joined.contains(entry.getKey()) && !existing.current.containsKey(entry.getKey())
                            && !id.equals(entry.getKey())) {
                        events.add(new StaffRosterWire.Event(entry.getValue(), Change.JOINED));
                    }
                }
            }
            if (send(viewer, new StaffRosterWire.Snapshot(true, List.copyOf(roster.values()), events))) {
                View state = views.computeIfAbsent(id, key -> new View());
                state.current = roster;
                state.left.clear();
            }
        }
        joined.clear();
    }

    private boolean authorized(Player player) {
        return player.hasPermission(VIEW) && listening(player);
    }

    private boolean listening(Player player) {
        return player.getListeningPluginChannels().contains(StaffRosterWire.CHANNEL);
    }

    private Member member(Player player) {
        if (player.hasPermission(HIDDEN) || player.getMetadata("vanished").stream().anyMatch(value -> value.asBoolean())) {
            return null;
        }
        for (Role role : Role.values()) {
            if (player.hasPermission(role.permission)) return new Member(player.getName(), role);
        }
        return null;
    }

    private boolean send(Player viewer, StaffRosterWire.Snapshot snapshot) {
        if (!listening(viewer)) return false;
        try {
            viewer.sendPluginMessage(this, StaffRosterWire.CHANNEL, StaffRosterWire.encode(snapshot));
            return true;
        } catch (IOException | IllegalArgumentException error) {
            getLogger().warning("Could not encode the visible staff roster: " + error.getMessage());
            return false;
        }
    }
}
