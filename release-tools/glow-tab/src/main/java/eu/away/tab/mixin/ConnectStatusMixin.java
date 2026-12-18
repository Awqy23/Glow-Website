package eu.away.tab.mixin;

import eu.away.tab.GlowLoading;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ConnectScreen.class)
abstract class ConnectStatusMixin extends Screen {
    protected ConnectStatusMixin(Text title) {
        super(title);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawCenteredTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"),
        index = 3, require = 1)
    private int glow$placeStatusBelowRing(int vanillaY) {
        return GlowLoading.enabled() ? GlowLoading.statusY(height) : vanillaY;
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/widget/ButtonWidget$Builder;dimensions(IIII)Lnet/minecraft/client/gui/widget/ButtonWidget$Builder;"),
        index = 1, require = 1)
    private int glow$placeCancelBelowStatus(int vanillaY) {
        return GlowLoading.enabled() ? Math.min(height - 26, GlowLoading.statusY(height) + 25) : vanillaY;
    }
}
