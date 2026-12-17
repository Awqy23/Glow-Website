package eu.away.tab.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = {"eu.away.client.FriendsScreen", "eu.away.cosmetics.FriendsScreen"}, remap = false)
abstract class FriendNameHintMixin {
    @ModifyConstant(method = "method_25394", constant = @Constant(stringValue = "Paste a Glow code"),
        require = 0, remap = false)
    private String glow$hint(String original) {
        return "MC name or Glow code";
    }
}
