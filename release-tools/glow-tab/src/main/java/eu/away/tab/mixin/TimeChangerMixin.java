package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import eu.away.tab.GlowVisualModules;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(World.class)
abstract class TimeChangerMixin {
    @ModifyReturnValue(method = "getTimeOfDay", at = @At("RETURN"), require = 1)
    private long glow$visualClock(long vanilla) {
        if ((Object) this instanceof ClientWorld world && world.getRegistryKey().equals(World.OVERWORLD)) {
            return GlowVisualModules.skyTime(vanilla);
        }
        return vanilla;
    }
}
