package org.embeddedt.embeddium.impl.world;

/**
 * The lighting rules of the pre-1.9 clients, kept free of Minecraft types so they can be unit tested. They mirror
 * what {@code World.getLightColor} and {@code ChunkCache.getLightFor} did in 1.8.9.
 */
public final class LegacyLightRules {
    public static final int MAX_LIGHT = 15;

    private LegacyLightRules() {
    }

    /** Reads a light level at an absolute block position. */
    @FunctionalInterface
    public interface LightSampler {
        int get(int x, int y, int z);
    }

    /**
     * Packs sky and block light the way the vanilla lightmap coordinate does: sky in bits 20..23, block in bits 4..7.
     * A block that emits light raises only the block component.
     */
    public static int packLightColor(int sky, int block, int ambient) {
        return sky << 20 | Math.max(block, ambient) << 4;
    }

    /**
     * The light of a block that uses neighbour light (stairs, slabs, farmland): the brightest of its six neighbours,
     * never its own value.
     */
    public static int neighbourLight(LightSampler sampler, int x, int y, int z) {
        int light = sampler.get(x - 1, y, z);
        light = Math.max(light, sampler.get(x + 1, y, z));
        light = Math.max(light, sampler.get(x, y - 1, z));
        light = Math.max(light, sampler.get(x, y + 1, z));
        light = Math.max(light, sampler.get(x, y, z - 1));
        light = Math.max(light, sampler.get(x, y, z + 1));
        return light;
    }

    /**
     * Sky light inside a section that has no block storage: full above the heightmap of the column, dark below it,
     * as {@code Chunk.getLightFor} answers for a missing section.
     */
    public static int skyLightForEmptyColumn(int y, int heightAtColumn) {
        return y >= heightAtColumn ? MAX_LIGHT : 0;
    }
}
