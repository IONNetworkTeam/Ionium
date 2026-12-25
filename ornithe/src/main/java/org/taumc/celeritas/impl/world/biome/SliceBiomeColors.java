package org.taumc.celeritas.impl.world.biome;

//? if >=1.8 {
/*import net.minecraft.util.math.BlockPos;
import org.embeddedt.embeddium.impl.biome.LazyColorBlender;
import org.embeddedt.embeddium.impl.util.position.SectionPos;
import org.taumc.celeritas.impl.world.WorldSlice;

/^*
 * The blended biome colours of the section a slice is built around. Vanilla averages the colour of the nine columns
 * around a tinted block, each of them a biome lookup through the world and a colour computed from noise. The
 * blender works a column out once per height and only when a block asks for it, and so the average.
 ^/
public final class SliceBiomeColors {
    private static final BiomeTint[] TINTS = BiomeTint.values();

    private final BlockPos.Mutable cursor = new BlockPos.Mutable();
    private final LazyColorBlender blender;

    public SliceBiomeColors(WorldSlice slice) {
        this.blender = new LazyColorBlender(TINTS.length,
                (layer, x, y, z) -> TINTS[layer].resolve(slice.getBiome(x, y, z), this.cursor.set(x, y, z)));
    }

    /^* Moves the cache to another section and forgets what it held. ^/
    public void update(SectionPos origin) {
        this.blender.update(origin.minX(), origin.minY(), origin.minZ());
    }

    public int getColor(BiomeTint tint, int x, int y, int z) {
        return this.blender.getColor(tint.ordinal(), x, y, z);
    }
}
*///?}
