package eu.away.tab.mixin;

import eu.away.tab.GlowNameStyle;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
abstract class PlayerNameEffectsMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
        at = @At("RETURN"), require = 1)
    private void glow$styleLabel(PlayerLikeEntity entity, PlayerEntityRenderState state, float delta, CallbackInfo callback) {
        if (entity instanceof AbstractClientPlayerEntity player) {
            var profile = player.getGameProfile();
            state.displayName = GlowNameStyle.apply(state.displayName, profile.id(), profile.name());
            state.playerName = GlowNameStyle.apply(state.playerName, profile.id(), profile.name());
        }
    }
}
