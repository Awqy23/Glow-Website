package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.GlowVisualModules;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mouse.class)
abstract class FreelookMouseMixin {
    @WrapOperation(method = "updateMouse", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), require = 1)
    private void glow$orbit(ClientPlayerEntity player, double dx, double dy, Operation<Void> original) {
        if (!GlowVisualModules.moveOrbit(player, dx, dy)) original.call(player, dx, dy);
    }
}
