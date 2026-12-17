package eu.away.tab.mixin;

import eu.away.tab.GlowEmote;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"eu.away.client.AwayClient", "eu.away.cosmetics.GlowCosmetics"}, remap = false)
abstract class CharacterEmoteMixin {
    @Inject(method = "characterFor", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void glow$usePoseableModel(PlayerEntity player, CallbackInfoReturnable<String> callback) {
        if (GlowEmote.posing(player.getId())) callback.setReturnValue("");
    }
}
