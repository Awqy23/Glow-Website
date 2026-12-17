package eu.away.tab.mixin;

import eu.away.tab.GlowTab;
import java.util.UUID;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "gg.norisk.compat.tablist.TabListIconEvent", remap = false)
abstract class NoRiskTabIconMixin {
    @Shadow
    @Final
    private UUID uuid;

    @Inject(method = "getIconTexture", at = @At("HEAD"), cancellable = true, require = 0)
    private void glowTabSuppressOtherIcon(CallbackInfoReturnable<Object> callback) {
        if (GlowTab.badge(uuid) != null) {
            callback.setReturnValue(null);
        }
    }

    @Inject(method = "getExtraWidth", at = @At("HEAD"), cancellable = true, require = 0)
    private void glowTabSuppressOtherIconSpacing(CallbackInfoReturnable<Integer> callback) {
        if (GlowTab.badge(uuid) != null) {
            callback.setReturnValue(0);
        }
    }
}
