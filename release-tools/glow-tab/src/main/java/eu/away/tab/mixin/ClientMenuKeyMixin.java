package eu.away.tab.mixin;

import eu.away.tab.GlowHub;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "eu.away.client.AwayClient", remap = false)
abstract class ClientMenuKeyMixin {
    @ModifyArg(method = "lambda$onInitializeClient$0", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/class_310;method_1507(Lnet/minecraft/class_437;)V", remap = false),
        require = 1, remap = false)
    private Screen glow$openHub(Screen oldMenu) {
        return new GlowHub();
    }
}
