package eu.away.tab;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/** Only client-side, already loaded surface columns are inspected. */
public final class BaseCover {
    private static final int ROOF_LAYERS = 3;
    private static final int ROOF_SAMPLE = 16;

    private BaseCover() {}

    public static boolean underground(ClientWorld world, BlockPos evidence) {
        if (world == null) return false;
        WorldChunk chunk = world.getChunkManager().getChunk(evidence.getX() >> 4, evidence.getZ() >> 4,
            ChunkStatus.FULL, false);
        return chunk != null && underground(chunk, evidence, world.getDimension().hasCeiling());
    }

    public static boolean underground(WorldChunk chunk, BlockPos evidence, boolean roofedDimension) {
        int surface = chunk.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
            evidence.getX() & 15, evidence.getZ() & 15);
        int start = evidence.getY() + 1;
        if (surface - evidence.getY() < ROOF_LAYERS) return false;
        int high = roofedDimension ? Math.min(surface, evidence.getY() + ROOF_SAMPLE) : surface;
        int low = Math.max(start, high - ROOF_SAMPLE + 1);
        BlockPos.Mutable probe = new BlockPos.Mutable(evidence.getX(), high, evidence.getZ());
        int layers = 0;
        for (int y = high; y >= low; y--) {
            probe.setY(y);
            layers = terrain(chunk.getBlockState(probe)) ? layers + 1 : 0;
            if (layers >= ROOF_LAYERS) return true;
        }
        return false;
    }

    private static boolean terrain(BlockState block) {
        return block.isOpaqueFullCube()
            && (block.isIn(BlockTags.BASE_STONE_OVERWORLD) || block.isIn(BlockTags.BASE_STONE_NETHER)
                || block.isIn(BlockTags.DIRT) || block.isIn(BlockTags.SAND) || block.isIn(BlockTags.TERRACOTTA)
                || block.isOf(Blocks.GRAVEL) || block.isOf(Blocks.CLAY) || block.isOf(Blocks.SNOW_BLOCK)
                || block.isOf(Blocks.END_STONE) || block.isOf(Blocks.SANDSTONE) || block.isOf(Blocks.RED_SANDSTONE));
    }
}
