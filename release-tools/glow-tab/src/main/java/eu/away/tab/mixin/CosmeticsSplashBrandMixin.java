package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.GlowLoading;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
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
        GlowLoading.mark(context, x, context.getScaledWindowHeight() / 2, radius, true);
    }

    @WrapOperation(method = "paint", at = @At(value = "INVOKE",
        target = "Leu/away/cosmetics/MenuTheme;logo(Lnet/minecraft/class_332;III)V", remap = false),
        require = 1, remap = false)
    private static void glow$transitionMark(DrawContext context, int x, int y, int radius, Operation<Void> original) {
        GlowLoading.transitionMark(context, x, y, radius,
            !(MinecraftClient.getInstance().currentScreen instanceof DisconnectedScreen));
    }

    @WrapWithCondition(method = "splash", at = @At(value = "INVOKE",
        target = "Leu/away/cosmetics/MenuTheme;round(Lnet/minecraft/class_332;IIIIII)V", remap = false),
        require = 2, remap = false)
    private static boolean glow$removeBar(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        return false;
    }
}
