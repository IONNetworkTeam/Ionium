package org.embeddedt.embeddium.impl.world;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.embeddedt.embeddium.impl.util.PositionUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes the light of an area in one go, with the rules of the pre-1.9 clients.
 *
 * <p>Those clients relight after every single block: they take the old light away, spread the new light, and start
 * over with the next block. For a block set by hand that is fine. For a pasted build it touches the same air a few
 * hundred times over. When many blocks change together, all of them can be placed first and lit once.
 *
 * <p>Light reaches at most 15 blocks, so changing a section can only change the light of that section and the ones
 * around it. Their light is thrown away and spread again from the sky, from light sources, and from the untouched
 * light just outside.
 */
public final class LegacyBulkRelight {
    private static final int SECTION_SIZE = 16 * 16 * 16;
    private static final int MAX_LIGHT = LegacyLightRules.MAX_LIGHT;

    /** Offsets by side: west, east, down, up, north, south. The opposite of a side is {@code side ^ 1}. */
    private static final int[] OFFSET_X = {-1, 1, 0, 0, 0, 0};
    private static final int[] OFFSET_Y = {0, 0, -1, 1, 0, 0};
    private static final int[] OFFSET_Z = {0, 0, 0, 0, -1, 1};

    private static final int SIDE_UP = 3;

    /**
     * The world to light. Section arrays are indexed {@code y << 8 | z << 4 | x}; light is packed with sky light in
     * the high and block light in the low four bits.
     */
    public interface LightWorld {
        boolean hasSkyLight();

        /** Whether this section lies in the world and its chunk is there. */
        boolean isLoaded(int sectionX, int sectionY, int sectionZ);

        /** The height from which a column sees the sky. It has to be up to date with the blocks already. */
        int getHeight(int x, int z);

        /** Fills {@code out} with a {@link #packBlock} value for every block of a section. */
        void readBlocks(int sectionX, int sectionY, int sectionZ, byte[] out);

        /** The light stored for a block, only asked for blocks outside the area that is lit again. */
        int getLight(int x, int y, int z);

        void writeLight(int sectionX, int sectionY, int sectionZ, byte[] light);
    }

    private static final class Section {
        final int x, y, z;
        final byte[] blocks = new byte[SECTION_SIZE];
        final byte[] light = new byte[SECTION_SIZE];
        /** Index of the section on each side, or -1 when it is not part of the area. */
        final int[] neighbours = new int[6];

        Section(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private final LightWorld world;
    private final List<Section> sections = new ArrayList<>();
    /** Blocks whose light still has to spread, by light level. An entry is {@code section << 12 | block}. */
    private final IntArrayList[] queues = new IntArrayList[MAX_LIGHT + 1];

    private LegacyBulkRelight(LightWorld world) {
        this.world = world;
        for (int i = 0; i < this.queues.length; i++) {
            this.queues[i] = new IntArrayList();
        }
    }

    /**
     * What light needs to know about a block: how much a light level drops when it enters (at least 1, and 15 stops
     * it) and how much light the block gives off. A solid block that glows lets light in like air, as in vanilla.
     */
    public static byte packBlock(int opacity, int emission) {
        int cost = opacity >= MAX_LIGHT ? (emission > 0 ? 1 : MAX_LIGHT) : Math.max(1, opacity);
        return (byte) (Math.min(emission, MAX_LIGHT) << 4 | cost);
    }

    /**
     * Lights everything the given sections can have an influence on.
     *
     * @param changed sections, as {@link PositionUtil#packSection}, in which a block changed or a column gained or
     *                lost its view of the sky
     */
    public static void relight(LightWorld world, LongSet changed) {
        LegacyBulkRelight relight = new LegacyBulkRelight(world);
        relight.collectSections(changed);
        if (relight.sections.isEmpty()) {
            return;
        }
        if (world.hasSkyLight()) {
            relight.seedSkyLight();
            relight.seedFromOutside(4);
            relight.spread(4);
        }
        relight.seedBlockLight();
        relight.seedFromOutside(0);
        relight.spread(0);
        for (Section section : relight.sections) {
            world.writeLight(section.x, section.y, section.z, section.light);
        }
    }

    private void collectSections(LongSet changed) {
        Long2ReferenceOpenHashMap<Integer> indices = new Long2ReferenceOpenHashMap<>();

        LongIterator iterator = changed.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.nextLong();
            int x = PositionUtil.unpackSectionX(pos), y = PositionUtil.unpackSectionY(pos), z = PositionUtil.unpackSectionZ(pos);
            if (!this.world.isLoaded(x, y, z)) {
                continue;
            }
            for (int i = 0; i < 27; i++) {
                int nx = x + i % 3 - 1, ny = y + i / 3 % 3 - 1, nz = z + i / 9 - 1;
                long key = PositionUtil.packSection(nx, ny, nz);
                if (!indices.containsKey(key) && this.world.isLoaded(nx, ny, nz)) {
                    indices.put(key, Integer.valueOf(this.sections.size()));
                    this.sections.add(new Section(nx, ny, nz));
                }
            }
        }

        for (Section section : this.sections) {
            this.world.readBlocks(section.x, section.y, section.z, section.blocks);
            for (int side = 0; side < 6; side++) {
                Integer neighbour = indices.get(PositionUtil.packSection(section.x + OFFSET_X[side], section.y + OFFSET_Y[side], section.z + OFFSET_Z[side]));
                section.neighbours[side] = neighbour == null ? -1 : neighbour;
            }
        }
    }

    /**
     * Gives full light to everything that sees the sky. Only blocks next to one that does not see it have light to
     * pass on, which keeps the open air out of the queue.
     */
    private void seedSkyLight() {
        int[] heights = new int[18 * 18];
        for (int s = 0; s < this.sections.size(); s++) {
            Section section = this.sections.get(s);
            int minX = section.x << 4, minY = section.y << 4, minZ = section.z << 4;

            for (int z = -1; z <= 16; z++) {
                for (int x = -1; x <= 16; x++) {
                    boolean own = x >= 0 && x < 16 && z >= 0 && z < 16;
                    boolean known = own || this.world.isLoaded(minX + x >> 4, section.y, minZ + z >> 4);
                    heights[(z + 1) * 18 + x + 1] = known ? this.world.getHeight(minX + x, minZ + z) : 0;
                }
            }

            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int at = (z + 1) * 18 + x + 1;
                    int height = heights[at];
                    int around = Math.max(Math.max(heights[at - 1], heights[at + 1]), Math.max(heights[at - 18], heights[at + 18]));
                    for (int y = Math.max(height - minY, 0); y < 16; y++) {
                        int block = y << 8 | z << 4 | x;
                        section.light[block] = (byte) (MAX_LIGHT << 4);
                        if (minY + y < around || minY + y == height) {
                            this.queues[MAX_LIGHT].add(s << 12 | block);
                        }
                    }
                }
            }
        }
    }

    private void seedBlockLight() {
        for (int s = 0; s < this.sections.size(); s++) {
            Section section = this.sections.get(s);
            for (int block = 0; block < SECTION_SIZE; block++) {
                int emission = section.blocks[block] >> 4 & 15;
                if (emission > 0) {
                    section.light[block] |= (byte) emission;
                    this.queues[emission].add(s << 12 | block);
                }
            }
        }
    }

    /** Lets in the light of the blocks that touch the area from outside. That light has not changed. */
    private void seedFromOutside(int shift) {
        for (int s = 0; s < this.sections.size(); s++) {
            Section section = this.sections.get(s);
            for (int side = 0; side < 6; side++) {
                int sx = section.x + OFFSET_X[side], sy = section.y + OFFSET_Y[side], sz = section.z + OFFSET_Z[side];
                if (section.neighbours[side] >= 0 || !this.world.isLoaded(sx, sy, sz)) {
                    continue;
                }
                // the coordinate that is fixed on this face, and the two that run over it
                int edge = (side & 1) == 0 ? 0 : 15;
                for (int a = 0; a < 16; a++) {
                    for (int b = 0; b < 16; b++) {
                        int x = side < 2 ? edge : a;
                        int y = side < 2 ? a : side < 4 ? edge : b;
                        int z = side < 4 ? b : edge;
                        int light = this.world.getLight((section.x << 4) + x + OFFSET_X[side],
                                (section.y << 4) + y + OFFSET_Y[side], (section.z << 4) + z + OFFSET_Z[side]) >> shift & 15;
                        this.raise(s, section, y << 8 | z << 4 | x, light, shift);
                    }
                }
            }
        }
    }

    /** Spreads the queued light, brightest first, so that no block has to be visited again with a higher level. */
    private void spread(int shift) {
        for (int level = MAX_LIGHT; level > 0; level--) {
            IntArrayList queue = this.queues[level];
            // level 1 has nothing left to pass on
            for (int i = 0; level > 1 && i < queue.size(); i++) {
                int entry = queue.getInt(i);
                int s = entry >>> 12, block = entry & 4095;
                Section section = this.sections.get(s);
                if ((section.light[block] >> shift & 15) != level) {
                    continue;
                }
                for (int side = 0; side < 6; side++) {
                    int axis = side < 2 ? 0 : side <= SIDE_UP ? 8 : 4;
                    int coordinate = block >> axis & 15;
                    boolean leaves = coordinate == ((side & 1) == 0 ? 0 : 15);
                    if (!leaves) {
                        this.raise(s, section, (side & 1) == 0 ? block - (1 << axis) : block + (1 << axis), level, shift);
                    } else if (section.neighbours[side] >= 0) {
                        int neighbour = section.neighbours[side];
                        this.raise(neighbour, this.sections.get(neighbour), block ^ 15 << axis, level, shift);
                    }
                }
            }
            queue.clear();
        }
    }

    /** Offers a block the light of a neighbour. */
    private void raise(int index, Section section, int block, int neighbourLight, int shift) {
        int light = neighbourLight - (section.blocks[block] & 15);
        if (light > (section.light[block] >> shift & 15)) {
            section.light[block] = (byte) (section.light[block] & ~(15 << shift) | light << shift);
            this.queues[light].add(index << 12 | block);
        }
    }
}
