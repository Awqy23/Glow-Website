package eu.away.tab.mixin;

import eu.away.tab.GlowEmote;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
abstract class PlayerEmoteMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V",
        at = @At("RETURN"), require = 1)
    private void glow$tPose(BipedEntityRenderState state, CallbackInfo callback) {
        if (!(state instanceof PlayerEntityRenderState player) || !GlowEmote.posing(player.id)) return;
        BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
        model.leftArm.pitch = 0;
        model.leftArm.yaw = 0;
        model.leftArm.roll = (float) Math.PI / 2;
        model.rightArm.pitch = 0;
        model.rightArm.yaw = 0;
        model.rightArm.roll = -(float) Math.PI / 2;
    }
}
