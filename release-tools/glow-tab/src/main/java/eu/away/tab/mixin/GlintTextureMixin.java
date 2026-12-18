package eu.away.tab.mixin;

import eu.away.tab.GlowVisualModules;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextureManager.class)
abstract class GlintTextureMixin {
    @ModifyVariable(method = "getTexture", at = @At("HEAD"), argsOnly = true, require = 1)
    private Identifier glow$useTint(Identifier texture) {
        return GlowVisualModules.glintTexture(texture);
    }
}
