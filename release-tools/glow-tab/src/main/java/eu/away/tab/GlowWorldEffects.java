package eu.away.tab;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Set;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.memory.ObjectPool;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.slf4j.LoggerFactory;
import eu.away.tab.mixin.GlowPostPassAccess;
import eu.away.tab.mixin.GlowPostProcessorAccess;

import static eu.away.tab.GlowVisualModules.Feature.*;

public final class GlowWorldEffects {
    private static final String CONFIG = "GlowEffects";
    private static final Identifier EFFECT = Identifier.of("glow_tab", "world_effects");
    private static final ObjectPool POOL = new ObjectPool(3);
    private static final ByteBuffer PARAMS = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());

    private static ClientWorld world;
    private static Camera previousCamera;
    private static float lastYaw, lastPitch, blurX, blurY;
    private static PostEffectProcessor processor;
    private static GpuBuffer uniforms;
    private static boolean failed;
    private static boolean used;

    private GlowWorldEffects() {}

    public static void render(Camera camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean motion = MOTION_BLUR.enabled();
        boolean grade = !WorkspaceData.CLIENT && COLOR_GRADE.enabled();
        if (client.world == null || !motion && !grade) {
            if (used) POOL.clear();
            used = false;
            failed = false;
            world = null;
            previousCamera = null;
            return;
        }
        if (failed) return;

        if (world != client.world || previousCamera != camera || client.currentScreen != null || !motion) {
            blurX = 0;
            blurY = 0;
        } else {
            float dyaw = MathHelper.wrapDegrees(camera.getYaw() - lastYaw);
            float dpitch = MathHelper.wrapDegrees(camera.getPitch() - lastPitch);
            float range = switch (MOTION_BLUR.option(GlowVisualModules.BLUR.size())) {
                case 1 -> .00125f;
                case 2 -> .00185f;
                default -> .00075f;
            };
            blurX = (blurX * .34f) + Math.clamp(dyaw * range, -.026f, .026f) * .66f;
            blurY = (blurY * .34f) + Math.clamp(-dpitch * range, -.026f, .026f) * .66f;
        }
        world = client.world;
        previousCamera = camera;
        lastYaw = camera.getYaw();
        lastPitch = camera.getPitch();

        if (!grade && Math.abs(blurX) + Math.abs(blurY) < .00024f) {
            if (used) POOL.decrementLifespan();
            return;
        }

        try {
            var next = client.getShaderLoader().loadPostEffect(EFFECT, Set.of(PostEffectProcessor.MAIN));
            if (next == null) throw new IllegalStateException("Glow world effect is missing");
            if (next != processor || uniforms == null || uniforms.isClosed()) {
                var passes = ((GlowPostProcessorAccess)(Object)next).glow$getPasses();
                var buffers = ((GlowPostPassAccess)(Object)passes.getFirst()).glow$getBuffers();
                var fresh = RenderSystem.getDevice().createBuffer(() -> "Glow world effects",
                    GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_UNIFORM, 16);
                var old = buffers.put(CONFIG, fresh);
                if (old != null) old.close();
                uniforms = fresh;
                processor = next;
            }
            float gradeId = grade ? COLOR_GRADE.option(GlowVisualModules.COLOR_PRESETS.size()) + 1 : 0;
            PARAMS.clear();
            PARAMS.putFloat(blurX).putFloat(blurY).putFloat(gradeId).putFloat(0).flip();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniforms.slice(), PARAMS);
            next.render(client.getFramebuffer(), POOL);
            POOL.decrementLifespan();
            used = true;
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            POOL.clear();
            LoggerFactory.getLogger("Glow").warn("Could not render Glow world effects", error);
        }
    }

    public static void close() {
        POOL.clear();
    }
}
