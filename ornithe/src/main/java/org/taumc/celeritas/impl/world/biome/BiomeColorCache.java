package org.taumc.celeritas.impl.world.biome;

//? if >=1.8 {
/*
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.taumc.celeritas.impl.world.WorldSlice;

/^*
 * Blends biome colours for one slice, so a tinted block costs an array read instead of nine biome lookups through
 * the world. The blend radius of 1 matches the 3x3 average vanilla 1.8.9 computes.
 ^/
public class BiomeColorCache extends org.embeddedt.embeddium.impl.biome.BiomeColorCache<Biome, BiomeTint> {
    public static final int VANILLA_BLEND_RADIUS = 1;

    private final BlockPos.Mutable cursor = new BlockPos.Mutable();

    public BiomeColorCache(WorldSlice slice) {
        super(slice::getBiome, VANILLA_BLEND_RADIUS);
    }

    @Override
    protected int resolveColor(BiomeTint tint, Biome biome, int x, int y, int z) {
        return tint.resolve(biome, this.cursor.set(x, y, z));
    }
}
*///?}
