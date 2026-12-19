package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import eu.away.tab.BaseCover;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "eu.away.client.BaseBlockMarkers", remap = false)
abstract class BaseMarkerCoverMixin {
    @WrapOperation(method = "collect", at = @At(value = "INVOKE",
        target = "Ljava/util/List;add(Ljava/lang/Object;)Z", remap = false), require = 1, remap = false)
    private static boolean glow$onlyBuriedBaseMarkers(List<?> markers, Object mark, Operation<Boolean> original,
                                                       @Local(argsOnly = true) WorldChunk chunk,
                                                       @Local(argsOnly = true) boolean geode) {
        var world = MinecraftClient.getInstance().world;
        boolean render = geode || world != null && BaseCover.underground(chunk,
            ((BaseMarkerAccess) mark).glow$position(), world.getDimension().hasCeiling());
        return render && original.call(markers, mark);
    }
}
