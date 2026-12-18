package eu.away.tab;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class WorkspaceData {
    static final boolean CLIENT = FabricLoader.getInstance().isModLoaded("away");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
        .resolve(CLIENT ? "glow-client-workspace.json" : "glow-cosmetics-workspace.json");

    static WorkspaceData current = load();

    boolean customLayout = true;
    boolean moduleDashboard;
    Look restoreOnStart;
    Map<String, Look> outfits = new LinkedHashMap<>();
    Map<String, Look> profiles = new LinkedHashMap<>();
    Map<String, Window> windows = new LinkedHashMap<>();
    Map<String, Window> hud = new LinkedHashMap<>();
    Set<String> foldedPanels = new LinkedHashSet<>();
    List<String> panelOrder = new ArrayList<>();
    Map<String, Integer> moduleOptions = new LinkedHashMap<>();
    Map<String, List<String>> nameStyles = new LinkedHashMap<>();

    record Look(Map<String, String> appearance, Map<String, String> keys, Map<String, Window> hud) {}
    public record Window(float x, float y, float width, float height) {}

    private static WorkspaceData load() {
        try {
            if (Files.isRegularFile(FILE)) {
                WorkspaceData data = GSON.fromJson(Files.readString(FILE), WorkspaceData.class);
                if (data != null && data.outfits != null && data.profiles != null
                    && data.windows != null && data.hud != null) {
                    if (data.nameStyles == null) data.nameStyles = new LinkedHashMap<>();
                    if (data.foldedPanels == null) data.foldedPanels = new LinkedHashSet<>();
                    if (data.panelOrder == null) data.panelOrder = new ArrayList<>();
                    if (data.moduleOptions == null) data.moduleOptions = new LinkedHashMap<>();
                    if (!data.moduleDashboard) data.customLayout = true;
                    data.moduleDashboard = true;
                    return data;
                }
            }
        } catch (IOException | RuntimeException error) {
            LoggerFactory.getLogger("Glow Workspace").warn("Could not read the workspace file", error);
        }
        var defaults = new WorkspaceData();
        defaults.moduleDashboard = true;
        return defaults;
    }

    static boolean save() {
        Path pending = null;
        try {
            Files.createDirectories(FILE.getParent());
            pending = Files.createTempFile(FILE.getParent(), "glow-workspace-", ".tmp");
            Files.writeString(pending, GSON.toJson(current));
            Files.move(pending, FILE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException error) {
            LoggerFactory.getLogger("Glow Workspace").error("Could not save the workspace file", error);
            return false;
        } finally {
            if (pending != null) {
                try { Files.deleteIfExists(pending); } catch (IOException ignored) {}
            }
        }
    }

    public static Window hudPosition(String panel) {
        return current.hud.get(panel);
    }
}
