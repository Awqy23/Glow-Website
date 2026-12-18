package eu.away.tab;

import net.minecraft.block.MapColor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;

final class RegionMapScreen extends Screen {
    private static final int CELLS = 33;
    private static final int MIDDLE = CELLS / 2;
    private static final int[] BLOCKS_PER_CELL = {2, 4, 8};
    private final Screen parent;
    private final int[][] terrain = new int[CELLS][CELLS];
    private int scale = 1;
    private int delay;

    RegionMapScreen(Screen parent) {
        super(Text.literal("Region Map"));
        this.parent = parent;
    }

    @Override protected void init() {
        addDrawableChild(new BadgeButton(7, 7, 41, 18, "Back", false, this::close));
        addDrawableChild(new BadgeButton(width-50, 7, 43, 18, "Zoom +", false, () -> zoom(-1)));
        addDrawableChild(new BadgeButton(width-96, 7, 43, 18, "Zoom −", false, () -> zoom(1)));
        refresh();
    }

    @Override public void tick() {
        if (++delay >= 16) refresh();
    }

    private void zoom(int step) {
        scale = Math.clamp(scale + step, 0, BLOCKS_PER_CELL.length - 1);
        refresh();
    }

    private void refresh() {
        delay = 0;
        if (client.world == null || client.player == null) return;
        ClientWorld world = client.world;
        int span = BLOCKS_PER_CELL[scale];
        int x0 = client.player.getBlockX(), z0 = client.player.getBlockZ();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int column = 0; column < CELLS; column++) {
            for (int row = 0; row < CELLS; row++) {
                int x = x0 + (column-MIDDLE)*span, z = z0 + (row-MIDDLE)*span;
                var chunk = world.getChunkManager().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
                if (chunk == null) {
                    terrain[column][row] = 0xFF1E1929;
                    continue;
                }
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x & 15, z & 15);
                pos.set(x, top, z);
                MapColor color = chunk.getBlockState(pos).getMapColor(world, pos);
                if (color == MapColor.CLEAR) color = MapColor.STONE_GRAY;
                float shade = Math.clamp(.79f + (top - world.getSeaLevel()) / 410f, .52f, 1f);
                int rgb = color.color;
                terrain[column][row] = 0xFF000000 | Math.round((rgb >> 16 & 255)*shade) << 16
                    | Math.round((rgb >> 8 & 255)*shade) << 8 | Math.round((rgb & 255)*shade);
            }
        }
    }

    @Override public void render(DrawContext draw, int mouseX, int mouseY, float delta) {
        var theme = WorkspacePalette.current();
        int accent = theme.color(0xFFE0BCFF, 0xFFFFDC91);
        draw.fillGradient(0, 0, width, height, 0xE21C1427, 0xF40C0913);
        draw.drawCenteredTextWithShadow(textRenderer, getTitle(), width/2, 12, accent);
        if (client.world == null || client.player == null) {
            draw.drawCenteredTextWithShadow(textRenderer, "Join a world to see the region map.", width/2, height/2, accent);
        } else {
            int cell = Math.clamp((Math.min(width - 28, height - 61)) / CELLS, 1, 9);
            int size = CELLS * cell, x = (width-size)/2, y = (height-size+14)/2;
            draw.fill(x-1,y-1,x+size+1,y+size+1,accent);
            for (int col=0; col<CELLS; col++) {
                for (int row=0; row<CELLS; row++) {
                    int cx=x+col*cell, cy=y+row*cell;
                    draw.fill(cx,cy,cx+cell,cy+cell,terrain[col][row]);
                }
            }
            int cx=width/2, cy=y+size/2;
            draw.fill(cx-3,cy-3,cx+4,cy+4,0xFF251737);
            draw.fill(cx-1,cy-1,cx+2,cy+2,accent);
            draw.drawCenteredTextWithShadow(textRenderer,
                "North up   •   " + client.player.getBlockX() + " / " + client.player.getBlockZ()
                    + "   •   " + BLOCKS_PER_CELL[scale] + " blocks/cell",
                width/2,y+size+9,accent);
        }
        super.render(draw, mouseX, mouseY, delta);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void close() { client.setScreen(parent); }
}
