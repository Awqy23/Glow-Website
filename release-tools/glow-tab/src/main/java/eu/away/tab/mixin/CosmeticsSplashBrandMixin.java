package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.GlowBrand;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "eu.away.cosmetics.TransitionUi", remap = false)
abstract class CosmeticsSplashBrandMixin {
    @WrapOperation(method = "splash", at = @At(value = "INVOKE",
        target = "Leu/away/cosmetics/MenuTheme;logo(Lnet/minecraft/class_332;III)V", remap = false),
        require = 1, remap = false)
    private static void glow$splashMark(DrawContext context, int x, int y, int radius, Operation<Void> original) {
        GlowBrand.drawSplashMark(context, x, y, radius);
    }
}
