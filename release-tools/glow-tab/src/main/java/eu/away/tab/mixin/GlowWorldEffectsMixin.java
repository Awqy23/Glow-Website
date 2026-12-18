package eu.away.tab.mixin;

import eu.away.tab.GlowWorldEffects;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GlowWorldEffectsMixin {
    @Shadow public abstract Camera getCamera();

    @Inject(method = "renderWorld", at = @At("RETURN"), require = 1)
    private void glow$renderEffects(RenderTickCounter tick, CallbackInfo info) {
        GlowWorldEffects.render(getCamera());
    }

    @Inject(method = "close", at = @At("HEAD"), require = 1)
    private void glow$closeEffects(CallbackInfo info) {
        GlowWorldEffects.close();
    }
}
