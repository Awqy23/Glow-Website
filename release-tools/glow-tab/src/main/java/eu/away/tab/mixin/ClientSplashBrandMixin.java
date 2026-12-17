package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.GlowBrand;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "eu.away.client.TransitionUi", remap = false)
abstract class ClientSplashBrandMixin {
    @WrapOperation(method = "splash", at = @At(value = "INVOKE",
        target = "Leu/away/client/TransitionUi;logo(Lnet/minecraft/class_332;IIIZ)V", remap = false),
        require = 1, remap = false)
    private static void glow$splashMark(DrawContext context, int x, int y, int radius, boolean large, Operation<Void> original) {
        GlowBrand.drawSplashMark(context, x, y, radius);
    }
}
