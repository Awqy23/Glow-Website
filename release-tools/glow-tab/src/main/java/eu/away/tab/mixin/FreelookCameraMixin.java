package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.GlowVisualModules;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class FreelookCameraMixin {
    @Shadow private Entity focusedEntity;

    @WrapOperation(method = "update", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"), require = 2)
    private void glow$orientation(Camera camera, float yaw, float pitch, Operation<Void> original) {
        if (GlowVisualModules.orbiting(focusedEntity)) original.call(camera, GlowVisualModules.yaw(), GlowVisualModules.pitch());
        else original.call(camera, yaw, pitch);
    }
}
