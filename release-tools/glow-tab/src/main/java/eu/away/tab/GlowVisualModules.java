package eu.away.tab;

import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

public final class GlowVisualModules {
    enum Feature {
        FREELOOK("Freelook", "Camera", "Hold the bound key to orbit your player with the normal collision camera."),
        TIME("Time Changer", "Visuals", "Pick the time shown in your Overworld sky."),
        GLINT("Custom Glint", "Visuals", "Color the enchantment shimmer on items and armor."),
        RELICS("Floating Relics", "Visuals", "Three points of light orbit your character in third person."),
        MOTION_BLUR("Motion Blur", "Visuals", "Adds a directional blur when you turn. HUD and menus stay sharp."),
        REGION_MAP("Region Map", "HUD", "Open a surface map of loaded terrain with the bound key."),
        RADAR("Radar", "HUD", "Shows nearby players in line of sight within 32 blocks."),
        HOTKEYS("Hotkeys", "HUD", "Displays the current Glow shortcuts while you play."),
        STAFF_LIST("Staff List", "HUD", "Premium HUD for the staff roster published by this server."),
        PREVIEW_STATS("Stats Preview", "HUD", "Displays labeled example FPS and ping for local recordings."),
        WEATHER("Weather Notifier", "Effects", "Shows a message when the weather around you changes.", true),
        COLOR_GRADE("Color Grading", "Visuals", "Applies a color preset to the 3D world.", true);

        final String label;
        final String group;
        final String detail;
        final boolean cosmeticsOnly;

        Feature(String label, String group, String detail) {
            this(label, group, detail, false);
        }

        Feature(String label, String group, String detail, boolean cosmeticsOnly) {
            this.label = label;
            this.group = group;
            this.detail = detail;
            this.cosmeticsOnly = cosmeticsOnly;
        }

        boolean enabled() {
            return (this != STAFF_LIST || HubAccount.premium())
                && WorkspaceData.current.moduleOptions.getOrDefault(name(), 0) > 0;
        }

        void toggle() {
            if (this == STAFF_LIST && !HubAccount.premium()) return;
            WorkspaceData.current.moduleOptions.put(name(), enabled() ? 0 : 1);
            WorkspaceData.save();
        }

        int option(int count) {
            return Math.floorMod(WorkspaceData.current.moduleOptions.getOrDefault(name() + ".option", 0), count);
        }

        void next(int count) {
            WorkspaceData.current.moduleOptions.put(name() + ".option", (option(count) + 1) % count);
            WorkspaceData.save();
        }
    }

    static final List<String> TIMES = List.of("Morning", "Noon", "Sunset", "Midnight");
    static final List<String> GLINTS = List.of("Aurora", "Gold", "Ice");
    static final List<String> RELICS = List.of("Violet", "Golden", "Cyan");
    static final List<String> BLUR = List.of("Subtle", "Medium", "Strong");
    static final List<String> COLOR_PRESETS = List.of("Warm", "Cool", "Vibrant", "Muted");
    static final List<String> STAT_PRESETS = List.of("Performance", "Recording", "Low FPS");
    private static final long[] SKY_TIME = {1_000, 6_000, 12_500, 18_000};
    private static final Identifier[] GLINT_TEXTURES = {
        Identifier.of("glow_tab","textures/gui/glint-aurora.png"),
        Identifier.of("glow_tab","textures/gui/glint-gold.png"),
        Identifier.of("glow_tab","textures/gui/glint-ice.png")
    };
    private static KeyBinding orbitKey;
    private static ClientPlayerEntity orbitPlayer;
    private static Perspective previousCamera;
    private static float orbitYaw, orbitPitch;
    private static int relicTicks;

    private GlowVisualModules() {}

    static void register() {
        var category = KeyBinding.Category.create(Identifier.of("glow_tab","visuals"));
        orbitKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.glow.freelook", GLFW.GLFW_KEY_LEFT_ALT, category));
        GlowNavigation.register(category);
        StaffRosterHud.register();
        ClientTickEvents.END_CLIENT_TICK.register(GlowVisualModules::tick);
    }

    static String keyLabel() {
        return orbitKey == null ? "" : orbitKey.getBoundKeyLocalizedText().getString();
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (wantsOrbit(client, player)) {
            if (orbitPlayer != player) {
                endOrbit(client);
                orbitPlayer = player;
                previousCamera = client.options.getPerspective();
                orbitYaw = player.getYaw();
                orbitPitch = player.getPitch();
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
        } else {
            endOrbit(client);
        }
        if (!Feature.RELICS.enabled() || player == null || client.world == null
            || client.options.getPerspective().isFirstPerson() || client.getCameraEntity() != player) return;

        if (++relicTicks % 2 != 0) return;
        var particle = switch (Feature.RELICS.option(RELICS.size())) {
            case 1 -> ParticleTypes.WAX_ON;
            case 2 -> ParticleTypes.SOUL_FIRE_FLAME;
            default -> ParticleTypes.REVERSE_PORTAL;
        };
        double phase = (client.world.getTime() % 360) * Math.PI / 36;
        for (int i = 0; i < 3; i++) {
            double angle = phase + i * Math.PI * 2 / 3;
            client.world.addParticleClient(particle, player.getX() + .68 * Math.cos(angle),
                player.getY() + player.getHeight() * .66 + .11 * Math.sin(2 * angle),
                player.getZ() + .68 * Math.sin(angle), 0, .008, 0);
        }
    }

    private static boolean wantsOrbit(MinecraftClient client, ClientPlayerEntity player) {
        return Feature.FREELOOK.enabled() && orbitKey != null && orbitKey.isPressed()
            && player != null && client.getCameraEntity() == player && client.currentScreen == null
            && client.isWindowFocused() && client.mouse.isCursorLocked() && !GlowEmote.posing(player.getId());
    }

    private static void endOrbit(MinecraftClient client) {
        if (orbitPlayer != null && client.options.getPerspective() == Perspective.THIRD_PERSON_BACK) {
            client.options.setPerspective(previousCamera);
        }
        orbitPlayer = null;
    }

    public static boolean moveOrbit(ClientPlayerEntity player, double dx, double dy) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (orbitPlayer != player || !wantsOrbit(client, player)) return false;
        orbitYaw = MathHelper.wrapDegrees(orbitYaw + (float)(dx * .15));
        orbitPitch = Math.clamp(orbitPitch + (float)(dy * .15), -90, 90);
        return true;
    }

    public static boolean orbiting(Entity target) {
        return orbitPlayer != null && target == orbitPlayer && wantsOrbit(MinecraftClient.getInstance(), orbitPlayer);
    }

    public static float yaw() { return orbitYaw; }
    public static float pitch() { return orbitPitch; }

    public static long skyTime(long original) {
        return Feature.TIME.enabled() ? SKY_TIME[Feature.TIME.option(SKY_TIME.length)] : original;
    }

    public static Identifier glintTexture(Identifier original) {
        if ((original.equals(ItemRenderer.ITEM_ENCHANTMENT_GLINT) || original.equals(ItemRenderer.ENTITY_ENCHANTMENT_GLINT))
            && Feature.GLINT.enabled()) {
            return GLINT_TEXTURES[Feature.GLINT.option(GLINT_TEXTURES.length)];
        }
        return original;
    }
}
