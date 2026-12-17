package eu.away.tab.mixin;

import eu.away.tab.HubAccount;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"eu.away.client.GlowClipsScreen", "eu.away.cosmetics.GlowClipsScreen"}, remap = false)
abstract class PremiumClipMixin {
    @Shadow private String note;

    @ModifyConstant(method = "method_25426", constant = @Constant(stringValue = "Upload clip"),
        require = 0, remap = false)
    private String glow$uploadLabel(String label) {
        return HubAccount.premium() ? label : "Premium upload";
    }

    @Inject(method = "upload", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void glow$requirePremium(CallbackInfo callback) {
        if (HubAccount.premium()) return;
        note = "Watching is free. Uploads require Glow Premium.";
        callback.cancel();
    }
}
