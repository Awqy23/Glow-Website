package eu.away.tab.mixin;

import eu.away.tab.GlowHome;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "eu.away.client.ConnectionUi", remap = false)
abstract class ClientHomeMixin {
    @Inject(method = "title", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void glow$drawTitle(DrawContext context, MinecraftClient client, Screen screen,
                                       int width, int height, int mx, int my, float delta, CallbackInfo callback) {
        GlowHome.render(context, client, screen, mx, my);
        callback.cancel();
    }
}
