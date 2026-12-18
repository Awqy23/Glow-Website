package eu.away.tab.mixin;

import eu.away.tab.GlowLoading;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingMixin extends Screen {
    protected LevelLoadingMixin(Text title) {
        super(title);
    }

    @Inject(method = "render", at = @At(value = "FIELD", ordinal = 0,
        target = "Lnet/minecraft/client/gui/screen/world/LevelLoadingScreen;chunkLoadProgress:Lnet/minecraft/client/world/ClientChunkLoadProgress;"),
        cancellable = true, require = 1)
    private void glow$replaceProgress(DrawContext context, int x, int y, float delta, CallbackInfo info) {
        if (!GlowLoading.enabled()) return;
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("multiplayer.downloadingTerrain"),
            width / 2, GlowLoading.statusY(height), 0xFFF9F2FF);
        info.cancel();
    }
}
