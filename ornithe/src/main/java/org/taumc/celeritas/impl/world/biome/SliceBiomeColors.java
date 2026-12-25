package org.taumc.celeritas.impl.world.biome;

//? if >=1.8 {
/*import net.minecraft.util.math.BlockPos;
import org.embeddedt.embeddium.impl.util.position.SectionPos;
import org.taumc.celeritas.impl.world.WorldSlice;

/^*
 * The blended biome colours of the section a slice is built around. Vanilla averages the colour of the nine columns
 * around a tinted block, each of them a biome lookup through the world and a colour computed from noise. Here a
 * column is worked out once per height and only when a block asks for it, and so is the average.
 *
 * Working out all columns of a height in advance, as this did before, costs more than it saves: the surface of a
 * section passes through a given height in a few columns only.
 *
 * The average is the vanilla one, each colour channel summed over the nine columns and divided by nine.
 ^/
public final class SliceBiomeColors {
    // The section and the one block around it that the average reaches
    private static final int EDGE = 18;
    private static final BiomeTint[] TINTS = BiomeTint.values();

    private final WorldSlice slice;
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();

    // Per tint, made when the tint is first asked for. An entry counts while its stamp is the current one.
    private final int[][] columns = new int[TINTS.length][];
    private final int[][] columnStamps = new int[TINTS.length][];
    private final int[][] blended = new int[TINTS.length][];
    private final int[][] blendedStamps = new int[TINTS.length][];

    private int stamp;
    private int minX, minY, minZ;

    public SliceBiomeColors(WorldSlice slice) {
        this.slice = slice;
    }

    /^* Moves the cache to another section and forgets what it held. ^/
    public void update(SectionPos origin) {
        this.minX = origin.minX();
        this.minY = origin.minY();
        this.minZ = origin.minZ();

        if (++this.stamp == 0) {
            // wrapped around; nothing may look current by accident
            for (int tint = 0; tint < TINTS.length; tint++) {
                this.columns[tint] = null;
                this.blended[tint] = null;
            }
            this.stamp = 1;
        }
    }

    public int getColor(BiomeTint tint, int x, int y, int z) {
        int localX = x - this.minX;
        int localY = y - this.minY;
        int localZ = z - this.minZ;

        if (((localX | localY | localZ) & ~15) != 0) {
            // Not a block of the section; nothing in vanilla asks for those, a mod might
            return this.blend(tint, x, y, z, false);
        }

        int ordinal = tint.ordinal();
        int[] blended = this.blended[ordinal];
        if (blended == null) {
            this.columns[ordinal] = new int[16 * EDGE * EDGE];
            this.columnStamps[ordinal] = new int[16 * EDGE * EDGE];
            this.blended[ordinal] = blended = new int[4096];
            this.blendedStamps[ordinal] = new int[4096];
        }

        int index = (localY << 4 | localZ) << 4 | localX;
        int[] stamps = this.blendedStamps[ordinal];
        if (stamps[index] != this.stamp) {
            blended[index] = this.blend(tint, x, y, z, true);
            stamps[index] = this.stamp;
        }
        return blended[index];
    }

    private int blend(BiomeTint tint, int x, int y, int z, boolean cached) {
        int red = 0, green = 0, blue = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int color = cached ? this.column(tint, x + dx, y, z + dz) : this.resolve(tint, x + dx, y, z + dz);
                red += (color & 0xFF0000) >> 16;
                green += (color & 0xFF00) >> 8;
                blue += color & 0xFF;
            }
        }
        return (red / 9 & 0xFF) << 16 | (green / 9 & 0xFF) << 8 | blue / 9 & 0xFF;
    }

    // The colour of one column at one height, for a position in the section or right next to it
    private int column(BiomeTint tint, int x, int y, int z) {
        int ordinal = tint.ordinal();
        int index = ((y - this.minY) * EDGE + (z - this.minZ + 1)) * EDGE + (x - this.minX + 1);
        int[] stamps = this.columnStamps[ordinal];
        int[] columns = this.columns[ordinal];
        if (stamps[index] != this.stamp) {
            columns[index] = this.resolve(tint, x, y, z);
            stamps[index] = this.stamp;
        }
        return columns[index];
    }

    private int resolve(BiomeTint tint, int x, int y, int z) {
        return tint.resolve(this.slice.getBiome(x, y, z), this.cursor.set(x, y, z));
    }
}
*///?}
