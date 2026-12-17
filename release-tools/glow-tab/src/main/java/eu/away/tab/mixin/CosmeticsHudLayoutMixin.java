package eu.away.tab.mixin;

import eu.away.tab.WorkspaceData;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "eu.away.cosmetics.VisualHud", remap = false)
abstract class CosmeticsHudLayoutMixin {
    @Inject(method = "panel", at = @At("HEAD"), require = 0)
    private static void glowPositionPanel(DrawContext context, MinecraftClient client, List<String> lines, CallbackInfo info) {
        glowPosition(context, "Info HUD", 7, 7);
    }

    @Inject(method = "panel", at = @At("RETURN"), require = 0)
    private static void glowFinishPanel(DrawContext context, MinecraftClient client, List<String> lines, CallbackInfo info) {
        if (WorkspaceData.hudPosition("Info HUD") != null) context.getMatrices().popMatrix();
    }

    @Inject(method = "target", at = @At("HEAD"), require = 0)
    private static void glowPositionTarget(DrawContext context, MinecraftClient client, CallbackInfo info) {
        int baseWidth = Math.min(126, context.getScaledWindowWidth() - 22);
        glowPosition(context, "Target HUD", (context.getScaledWindowWidth() - baseWidth) / 2,
            Math.max(6, context.getScaledWindowHeight() / 2 + 30));
    }

    @Inject(method = "target", at = @At("RETURN"), require = 0)
    private static void glowFinishTarget(DrawContext context, MinecraftClient client, CallbackInfo info) {
        if (WorkspaceData.hudPosition("Target HUD") != null) context.getMatrices().popMatrix();
    }

    @Unique
    private static void glowPosition(DrawContext context, String name, int originX, int originY) {
        var position = WorkspaceData.hudPosition(name);
        if (position == null) return;
        float x = 7 + position.x() * Math.max(1, context.getScaledWindowWidth() - 14);
        float y = 37 + position.y() * Math.max(1, context.getScaledWindowHeight() - 59);
        float scale = Math.clamp(position.width() / .32f, .5f, 2f);
        context.getMatrices().pushMatrix().translate(x, y).scale(scale, scale).translate(-originX, -originY);
    }
}
