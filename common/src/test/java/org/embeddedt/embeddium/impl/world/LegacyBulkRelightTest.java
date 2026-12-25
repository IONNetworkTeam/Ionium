package org.embeddedt.embeddium.impl.world;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.embeddedt.embeddium.impl.util.PositionUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LegacyBulkRelightTest {
    /** Opacity and emission of the blocks the random worlds are made of: air, stone, water, leaves, torch, glowstone. */
    private static final int[][] BLOCKS = {{0, 0}, {15, 0}, {3, 0}, {1, 0}, {0, 14}, {15, 15}};

    /** A world of 5x5 chunks and 4 sections, small enough to light by brute force. */
    private static final class TestWorld implements LegacyBulkRelight.LightWorld {
        static final int CHUNKS = 5, SECTIONS = 4, WIDTH = CHUNKS * 16, HEIGHT = SECTIONS * 16;

        final byte[] blocks = new byte[WIDTH * WIDTH * HEIGHT];
        final int[] heights = new int[WIDTH * WIDTH];
        byte[] light = new byte[WIDTH * WIDTH * HEIGHT];
        final boolean hasSky;
        final LongOpenHashSet written = new LongOpenHashSet();

        TestWorld(boolean hasSky) {
            this.hasSky = hasSky;
        }

        static int index(int x, int y, int z) {
            return (y * WIDTH + z) * WIDTH + x;
        }

        static boolean inside(int x, int y, int z) {
            return x >= 0 && y >= 0 && z >= 0 && x < WIDTH && y < HEIGHT && z < WIDTH;
        }

        void set(int x, int y, int z, int block, LongOpenHashSet changed) {
            this.blocks[index(x, y, z)] = (byte) block;
            changed.add(PositionUtil.packSection(x >> 4, y >> 4, z >> 4));
        }

        /** Recomputes the heightmap and reports the sections between the old and the new height, as the game code does. */
        void updateHeights(LongOpenHashSet changed) {
            for (int z = 0; z < WIDTH; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    int y = HEIGHT;
                    while (y > 0 && BLOCKS[this.blocks[index(x, y - 1, z)]][0] == 0) {
                        y--;
                    }
                    int old = this.heights[z * WIDTH + x];
                    if (old != y) {
                        this.heights[z * WIDTH + x] = y;
                        for (int s = Math.min(old, y) >> 4; s <= Math.min(Math.max(old, y), HEIGHT - 1) >> 4; s++) {
                            changed.add(PositionUtil.packSection(x >> 4, s, z >> 4));
                        }
                    }
                }
            }
        }

        /** The light every block should have: the vanilla rule applied to the whole world until nothing changes. */
        byte[] bruteForce() {
            byte[] result = new byte[this.light.length];
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int y = 0; y < HEIGHT; y++) {
                    for (int z = 0; z < WIDTH; z++) {
                        for (int x = 0; x < WIDTH; x++) {
                            int[] block = BLOCKS[this.blocks[index(x, y, z)]];
                            int cost = block[0] >= 15 ? (block[1] > 0 ? 1 : 15) : Math.max(1, block[0]);
                            int sky = this.hasSky && y >= this.heights[z * WIDTH + x] ? 15 : 0;
                            int emitted = block[1];
                            for (int side = 0; side < 6; side++) {
                                int nx = x + (side == 0 ? -1 : side == 1 ? 1 : 0);
                                int ny = y + (side == 2 ? -1 : side == 3 ? 1 : 0);
                                int nz = z + (side == 4 ? -1 : side == 5 ? 1 : 0);
                                if (inside(nx, ny, nz)) {
                                    int neighbour = result[index(nx, ny, nz)] & 0xFF;
                                    sky = Math.max(sky, (neighbour >> 4) - cost);
                                    emitted = Math.max(emitted, (neighbour & 15) - cost);
                                }
                            }
                            byte value = (byte) (sky << 4 | emitted);
                            if (value != result[index(x, y, z)]) {
                                result[index(x, y, z)] = value;
                                changed = true;
                            }
                        }
                    }
                }
            }
            return result;
        }

        @Override
        public boolean hasSkyLight() {
            return this.hasSky;
        }

        @Override
        public boolean isLoaded(int sectionX, int sectionY, int sectionZ) {
            return inside(sectionX << 4, sectionY << 4, sectionZ << 4);
        }

        @Override
        public int getHeight(int x, int z) {
            return this.heights[z * WIDTH + x];
        }

        @Override
        public void readBlocks(int sectionX, int sectionY, int sectionZ, byte[] out) {
            for (int i = 0; i < 4096; i++) {
                int[] block = BLOCKS[this.blocks[index((sectionX << 4) + (i & 15), (sectionY << 4) + (i >> 8), (sectionZ << 4) + (i >> 4 & 15))]];
                out[i] = LegacyBulkRelight.packBlock(block[0], block[1]);
            }
        }

        @Override
        public int getLight(int x, int y, int z) {
            return this.light[index(x, y, z)] & 0xFF;
        }

        @Override
        public void writeLight(int sectionX, int sectionY, int sectionZ, byte[] values) {
            this.written.add(PositionUtil.packSection(sectionX, sectionY, sectionZ));
            for (int i = 0; i < 4096; i++) {
                this.light[index((sectionX << 4) + (i & 15), (sectionY << 4) + (i >> 8), (sectionZ << 4) + (i >> 4 & 15))] = values[i];
            }
        }
    }

    private static void fill(TestWorld world, Random random, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                             LongOpenHashSet changed) {
        for (int y = minY; y < maxY; y++) {
            for (int z = minZ; z < maxZ; z++) {
                for (int x = minX; x < maxX; x++) {
                    int roll = random.nextInt(100);
                    int block = roll < 45 ? 0 : roll < 80 ? 1 : roll < 87 ? 2 : roll < 94 ? 3 : roll < 98 ? 0 : roll < 99 ? 4 : 5;
                    world.set(x, y, z, block, changed);
                }
            }
        }
    }

    private static void assertLit(TestWorld world) {
        byte[] expected = world.bruteForce();
        for (int y = 0; y < TestWorld.HEIGHT; y++) {
            for (int z = 0; z < TestWorld.WIDTH; z++) {
                for (int x = 0; x < TestWorld.WIDTH; x++) {
                    int at = TestWorld.index(x, y, z);
                    if (expected[at] != world.light[at]) {
                        assertEquals(expected[at] & 0xFF, world.light[at] & 0xFF, "light at " + x + ", " + y + ", " + z);
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6})
    void lightsPastedAndRemovedBlocksLikeAFullRecompute(long seed) {
        Random random = new Random(seed);
        TestWorld world = new TestWorld(seed % 3 != 0);

        LongOpenHashSet changed = new LongOpenHashSet();
        world.updateHeights(changed);
        world.light = world.bruteForce();

        // terrain over the whole world, then a structure in the air, then a hole through both
        fill(world, random, 0, 0, 0, TestWorld.WIDTH, 12, TestWorld.WIDTH, changed);
        world.updateHeights(changed);
        LegacyBulkRelight.relight(world, changed);
        assertLit(world);

        changed.clear();
        int x = 18 + random.nextInt(20), z = 18 + random.nextInt(20);
        fill(world, random, x, 20, z, x + 20, 45, z + 20, changed);
        world.updateHeights(changed);
        LegacyBulkRelight.relight(world, changed);
        assertLit(world);

        changed.clear();
        for (int y = 2; y < 50; y++) {
            for (int dz = 0; dz < 6; dz++) {
                for (int dx = 0; dx < 6; dx++) {
                    world.set(x + dx, y, z + dz, 0, changed);
                }
            }
        }
        world.updateHeights(changed);
        LegacyBulkRelight.relight(world, changed);
        assertLit(world);
    }

    @Test
    void leavesFarAwaySectionsAlone() {
        TestWorld world = new TestWorld(true);
        LongOpenHashSet changed = new LongOpenHashSet();
        world.set(8, 8, 8, 4, changed);

        LegacyBulkRelight.relight(world, changed);

        assertFalse(world.written.contains(PositionUtil.packSection(2, 0, 0)));
        assertFalse(world.written.contains(PositionUtil.packSection(0, 2, 0)));
    }

    @Test
    void ignoresChunksThatAreNotLoaded() {
        TestWorld world = new TestWorld(true);
        LongOpenHashSet changed = new LongOpenHashSet();
        changed.add(PositionUtil.packSection(40, 1, 40));

        LegacyBulkRelight.relight(world, changed);

        assertEquals(0, world.written.size());
    }

    @Test
    void unpacksSectionPositions() {
        for (int[] pos : new int[][]{{0, 0, 0}, {-1, 15, -1}, {1874999, 3, -1875000}, {-7, 0, 12}}) {
            long key = PositionUtil.packSection(pos[0], pos[1], pos[2]);

            assertEquals(pos[0], PositionUtil.unpackSectionX(key));
            assertEquals(pos[1], PositionUtil.unpackSectionY(key));
            assertEquals(pos[2], PositionUtil.unpackSectionZ(key));
        }
    }
}
