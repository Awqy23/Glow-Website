package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.GlowLoading;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "eu.away.client.TransitionUi", remap = false)
abstract class ClientSplashBrandMixin {
    @WrapOperation(method = "splash", at = @At(value = "INVOKE",
        target = "Leu/away/client/TransitionUi;logo(Lnet/minecraft/class_332;IIIZ)V", remap = false),
        require = 1, remap = false)
    private static void glow$splashMark(DrawContext context, int x, int y, int radius, boolean animate, Operation<Void> original) {
        GlowLoading.mark(context, x, context.getScaledWindowHeight() / 2, radius, animate);
    }

    @WrapOperation(method = "paint", at = @At(value = "INVOKE",
        target = "Leu/away/client/TransitionUi;logo(Lnet/minecraft/class_332;IIIZ)V", remap = false),
        require = 1, remap = false)
    private static void glow$transitionMark(DrawContext context, int x, int y, int radius, boolean animate,
                                            Operation<Void> original) {
        GlowLoading.transitionMark(context, x, y, radius, animate);
    }

    @Inject(method = "bar", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void glow$removeBar(DrawContext context, int x, int y, int width, float progress, CallbackInfo info) {
        info.cancel();
    }
}
