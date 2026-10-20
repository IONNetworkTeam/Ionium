package org.taumc.celeritas.impl.world.biome;

//? if >=1.8 {
/*
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.taumc.celeritas.impl.compat.ForgeCompat;

/^*
 * The three biome colours vanilla 1.8.9 blends over neighbouring biomes. They stand in for the private colour
 * provider objects of {@code BiomeColors}, which this module cannot name.
 ^/
public enum BiomeTint {
    GRASS {
        @Override
        public int resolve(Biome biome, BlockPos pos) {
            return biome.getGrassColor(pos);
        }
    },
    FOLIAGE {
        @Override
        public int resolve(Biome biome, BlockPos pos) {
            return biome.getFoliageColor(pos);
        }
    },
    WATER {
        @Override
        public int resolve(Biome biome, BlockPos pos) {
            return ForgeCompat.getWaterColor(biome);
        }
    };

    /^* The unblended colour of one biome at a position, as the matching vanilla provider returns it. ^/
    public abstract int resolve(Biome biome, BlockPos pos);
}
*///?}
