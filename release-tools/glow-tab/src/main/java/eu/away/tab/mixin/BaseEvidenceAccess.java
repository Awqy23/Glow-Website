package eu.away.tab.mixin;

import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "eu.away.client.BaseFinder$Evidence", remap = false)
public interface BaseEvidenceAccess {
    @Accessor(value = "pos", remap = false)
    BlockPos glow$position();
}
