package eu.away.tab.mixin;

import java.util.Map;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.gl.PostEffectPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PostEffectPass.class)
public interface GlowPostPassAccess {
    @Accessor("uniformBuffers")
    Map<String, GpuBuffer> glow$getBuffers();
}
