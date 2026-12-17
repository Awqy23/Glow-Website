package eu.away.tab.mixin;

import eu.away.tab.HubAccount;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"eu.away.client.FriendSocial", "eu.away.cosmetics.FriendSocial"}, remap = false)
abstract class FriendNameMixin {
    @Inject(method = "sendRequest", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void glow$requestByName(String value, CallbackInfoReturnable<Boolean> callback) {
        String name = value.strip();
        if (name.matches("[A-Za-z0-9_]{3,16}")) callback.setReturnValue(HubAccount.sendByName(name));
    }

    @ModifyConstant(method = "finish", constant = @Constant(stringValue = "Glow code not found or belongs to you"),
        require = 0, remap = false)
    private static String glow$missingFriend(String label) {
        return "No other Glow player matches that name or code.";
    }

    @ModifyConstant(method = "finish", constant = @Constant(stringValue = "Removed from your list"),
        require = 0, remap = false)
    private static String glow$requestFinished(String label) {
        return "Friend list updated";
    }
}
