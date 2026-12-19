package eu.away.tab.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import eu.away.tab.FreecamTerrain;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.world.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldRenderer.class)
abstract class FreecamTerrainMixin {
    @Unique private boolean glow$cameraInsideTerrain;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/WorldRenderer;updateCamera(Lnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/Frustum;Z)V"),
        require = 1)
    private void glow$prepareFreecamTerrain(WorldRenderer renderer, Camera camera, Frustum frustum, boolean spectator,
                                            Operation<Void> original) {
        var world = MinecraftClient.getInstance().world;
        boolean inside = false;
        if (world != null && FreecamTerrain.active()) {
            var pos = camera.getBlockPos();
            var chunk = world.getChunkManager().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
            inside = chunk != null && chunk.getBlockState(pos).isOpaqueFullCube();
        }
        if (inside != glow$cameraInsideTerrain) {
            glow$cameraInsideTerrain = inside;
            renderer.scheduleTerrainUpdate();
        }
        // Reuse vanilla's in-solid-block camera path while retaining normal loaded chunks and frustum.
        original.call(renderer, camera, frustum, spectator || inside);
    }
}
