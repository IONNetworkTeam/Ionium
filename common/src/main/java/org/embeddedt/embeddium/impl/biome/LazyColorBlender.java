package org.embeddedt.embeddium.impl.biome;

/**
 * Blended colours for the blocks of one chunk section, worked out on demand. The colour of a block is the average
 * of the colours of the nine columns around it at its height, each channel summed and divided by nine, which is how
 * Minecraft 1.8 blends biome colours. A column is asked for once per height and section, and only when a block near
 * it wants its colour, and the averages are kept as well.
 *
 * Working out all columns of a height in advance costs more than it saves when few blocks of a height are tinted,
 * as with the grass on a slope.
 *
 * Not thread safe; one instance belongs to one worker.
 */
public final class LazyColorBlender {
    /** Gives the colour of one column at one height for a layer; called with world coordinates. */
    @FunctionalInterface
    public interface ColorSource {
        int getColor(int layer, int x, int y, int z);
    }

    // The section and the one block around it that the average reaches
    private static final int EDGE = 18;

    private final ColorSource source;

    // Per layer, made when the layer is first asked for. An entry counts while its stamp is the current one.
    private final int[][] columns;
    private final int[][] columnStamps;
    private final int[][] blended;
    private final int[][] blendedStamps;

    private int stamp;
    private int minX, minY, minZ;

    /**
     * @param layers How many kinds of colour there are (grass, foliage, water); a layer is a number below this
     */
    public LazyColorBlender(int layers, ColorSource source) {
        this.source = source;
        this.columns = new int[layers][];
        this.columnStamps = new int[layers][];
        this.blended = new int[layers][];
        this.blendedStamps = new int[layers][];
    }

    /** Moves to the section whose lowest corner is given, in blocks, and forgets what was kept. */
    public void update(int minX, int minY, int minZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;

        if (++this.stamp == 0) {
            // wrapped around; nothing may look current by accident
            for (int layer = 0; layer < this.columns.length; layer++) {
                this.columns[layer] = null;
                this.blended[layer] = null;
            }
            this.stamp = 1;
        }
    }

    public int getColor(int layer, int x, int y, int z) {
        int localX = x - this.minX;
        int localY = y - this.minY;
        int localZ = z - this.minZ;

        if (((localX | localY | localZ) & ~15) != 0) {
            // Not a block of the section: answered, but nothing is kept for it
            return this.blend(layer, x, y, z, false);
        }

        int[] blended = this.blended[layer];
        if (blended == null) {
            this.columns[layer] = new int[16 * EDGE * EDGE];
            this.columnStamps[layer] = new int[16 * EDGE * EDGE];
            this.blended[layer] = blended = new int[4096];
            this.blendedStamps[layer] = new int[4096];
        }

        int index = (localY << 4 | localZ) << 4 | localX;
        int[] stamps = this.blendedStamps[layer];
        if (stamps[index] != this.stamp) {
            blended[index] = this.blend(layer, x, y, z, true);
            stamps[index] = this.stamp;
        }
        return blended[index];
    }

    private int blend(int layer, int x, int y, int z, boolean kept) {
        int red = 0, green = 0, blue = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int color = kept ? this.column(layer, x + dx, y, z + dz) : this.source.getColor(layer, x + dx, y, z + dz);
                red += (color & 0xFF0000) >> 16;
                green += (color & 0xFF00) >> 8;
                blue += color & 0xFF;
            }
        }
        return (red / 9 & 0xFF) << 16 | (green / 9 & 0xFF) << 8 | blue / 9 & 0xFF;
    }

    // The colour of one column at one height, for a position in the section or right next to it
    private int column(int layer, int x, int y, int z) {
        int index = ((y - this.minY) * EDGE + (z - this.minZ + 1)) * EDGE + (x - this.minX + 1);
        int[] stamps = this.columnStamps[layer];
        int[] columns = this.columns[layer];
        if (stamps[index] != this.stamp) {
            columns[index] = this.source.getColor(layer, x, y, z);
            stamps[index] = this.stamp;
        }
        return columns[index];
    }
}
