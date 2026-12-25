package org.taumc.celeritas.impl.render.terrain.compile.pipeline;

//? if >=1.8 {
/*import net.minecraft.block.Block;
import net.minecraft.block.SlabBlock;
import net.minecraft.util.math.BlockPos;
import org.embeddedt.embeddium.impl.model.light.data.LightDataAccess;
import org.taumc.celeritas.impl.world.WorldSlice;

/^*
 * The light and shape facts of every block of a section and its two block margin, worked out once per block and
 * section and packed into one int, for the light pipeline. Vanilla asks the world for them again for every corner of
 * every face.
 ^/
public final class SliceLightCache extends LightDataAccess {
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private WorldSlice slice;

    public void reset(WorldSlice slice, int minX, int minY, int minZ) {
        this.slice = slice;
        this.reset(minX, minY, minZ);
    }

    @Override
    protected int compute(int x, int y, int z) {
        WorldSlice slice = this.slice;
        Block block = slice.getBlockState(x, y, z).getBlock();

        boolean fullOpaque = block.isOpaqueCube();
        int emitted = block.getLightLevel();

        int blockLight = 0;
        int skyLight = 0;
        // No light is stored inside a block that lets none through
        if (!fullOpaque || emitted != 0) {
            // The same steps as the light lookup of the block class: a slab that is dark takes the light below it
            int packed = slice.getLightColor(this.pos.set(x, y, z), 0);
            if (packed == 0 && emitted == 0 && block instanceof SlabBlock) {
                Block below = slice.getBlockState(x, y - 1, z).getBlock();
                packed = slice.getLightColor(this.pos.set(x, y - 1, z), below.getLightLevel());
            }
            blockLight = packed >> 4 & 15;
            skyLight = packed >> 20 & 15;
        }

        return packFC(block.isFullCube()) | packFO(fullOpaque) | packOP(!block.isTranslucent())
                | packAO(block.getAmbientOcclusionLight()) | packLU(emitted) | packSL(skyLight) | packBL(blockLight);
    }
}
*///?}
