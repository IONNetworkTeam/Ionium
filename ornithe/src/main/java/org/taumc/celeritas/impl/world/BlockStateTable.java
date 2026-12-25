package org.taumc.celeritas.impl.world;

//? if >=1.8 {
/*import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.state.BlockState;
import org.embeddedt.embeddium.impl.model.light.data.LightDataAccess;

/^*
 * What chunk meshing wants to know about a block state, by the number a chunk section stores for it: the state
 * itself and the facts about its shape that the light pipeline reads (full cube, hides what is behind it, material
 * lets light through, brightness in ambient occlusion, light it gives off), packed the way
 * {@link LightDataAccess} packs them.
 *
 * In 1.8 all of these belong to the block, not to the place it is in, so they are asked once per state instead of
 * once per block of every section. Whether leaves are full cubes depends on the graphics setting; a table belongs
 * to the slice of one worker and goes with it when the renderer reloads, which a change of that setting causes.
 ^/
public final class BlockStateTable {
    /^* The light of this block is not simply the light stored for its place; see {@link WorldSlice}. ^/
    public static final byte SPECIAL_LIGHT = 1;

    // Filled as the numbers come up
    public final BlockState[] states = new BlockState[65536];
    public final int[] shapes = new int[65536];
    public final byte[] special = new byte[65536];

    /^* Fills in the entry of a number and returns its state. A number without a state stands for air. ^/
    public BlockState resolve(int id) {
        BlockState state = id == 0 ? null : Block.STATE_REGISTRY.get(id);
        if (state == null) {
            state = Blocks.AIR.defaultState();
        }
        Block block = state.getBlock();
        this.special[id] = hasSpecialLight(block) ? SPECIAL_LIGHT : 0;
        this.shapes[id] = shapeOf(block);
        this.states[id] = state;
        return state;
    }

    // Slabs take the light below them when they are dark, blocks with neighbour light the brightest around them
    static boolean hasSpecialLight(Block block) {
        return block.usesNeighborLight() || block instanceof SlabBlock;
    }

    static int shapeOf(Block block) {
        return LightDataAccess.packFC(block.isFullCube()) | LightDataAccess.packFO(block.isOpaqueCube())
                | LightDataAccess.packOP(!block.isTranslucent()) | LightDataAccess.packAO(block.getAmbientOcclusionLight())
                | LightDataAccess.packLU(block.getLightLevel());
    }
}
*///?}
