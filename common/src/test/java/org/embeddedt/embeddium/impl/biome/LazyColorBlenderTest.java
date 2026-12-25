package org.embeddedt.embeddium.impl.biome;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LazyColorBlenderTest {
    /** A colour that is different for every layer, column and height, and counts how often it is asked for. */
    private static final class Colors implements LazyColorBlender.ColorSource {
        int salt;
        int calls;

        @Override
        public int getColor(int layer, int x, int y, int z) {
            this.calls++;
            return raw(this.salt, layer, x, y, z);
        }

        static int raw(int salt, int layer, int x, int y, int z) {
            int h = salt * 31 + layer;
            h = h * 73856093 ^ x * 19349663 ^ y * 83492791 ^ z * 0x9E3779B1;
            h ^= h >>> 15;
            return h * 0x2C1B3C6D >>> 8;
        }
    }

    /** The blend as Minecraft 1.8 computes it, written out directly. */
    private static int expected(int salt, int layer, int x, int y, int z) {
        int red = 0, green = 0, blue = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int color = Colors.raw(salt, layer, x + dx, y, z + dz);
                red += color >> 16 & 0xFF;
                green += color >> 8 & 0xFF;
                blue += color & 0xFF;
            }
        }
        return red / 9 << 16 | green / 9 << 8 | blue / 9;
    }

    @Test
    void blendsLikeVanillaInsideTheSection() {
        Colors colors = new Colors();
        LazyColorBlender blender = new LazyColorBlender(3, colors);
        Random random = new Random(1);

        for (int section = 0; section < 20; section++) {
            int minX = (random.nextInt(2000) - 1000) * 16, minY = random.nextInt(16) * 16, minZ = (random.nextInt(2000) - 1000) * 16;
            colors.salt = section;
            blender.update(minX, minY, minZ);

            for (int i = 0; i < 3000; i++) {
                int layer = random.nextInt(3);
                int x = minX + random.nextInt(16), y = minY + random.nextInt(16), z = minZ + random.nextInt(16);
                assertEquals(expected(section, layer, x, y, z), blender.getColor(layer, x, y, z));
            }
        }
    }

    @Test
    void answersOutsideTheSectionToo() {
        Colors colors = new Colors();
        LazyColorBlender blender = new LazyColorBlender(2, colors);
        blender.update(32, 64, -48);
        Random random = new Random(2);

        for (int i = 0; i < 2000; i++) {
            int x = 32 + random.nextInt(60) - 22, y = 64 + random.nextInt(60) - 22, z = -48 + random.nextInt(60) - 22;
            assertEquals(expected(0, 1, x, y, z), blender.getColor(1, x, y, z));
        }
    }

    @Test
    void asksForAColumnOncePerHeight() {
        Colors colors = new Colors();
        LazyColorBlender blender = new LazyColorBlender(1, colors);
        blender.update(0, 0, 0);

        // One block needs its nine columns
        blender.getColor(0, 5, 7, 5);
        assertEquals(9, colors.calls);

        // Its neighbour shares six of them, and asking again costs nothing
        blender.getColor(0, 6, 7, 5);
        assertEquals(12, colors.calls);
        blender.getColor(0, 5, 7, 5);
        blender.getColor(0, 6, 7, 5);
        assertEquals(12, colors.calls);

        // A whole height of the section: the 18x18 columns it reaches, each once
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                blender.getColor(0, x, 7, z);
            }
        }
        assertEquals(18 * 18, colors.calls);

        // Another height is separate
        blender.getColor(0, 5, 8, 5);
        assertEquals(18 * 18 + 9, colors.calls);
    }

    @Test
    void forgetsWhenTheSectionChanges() {
        Colors colors = new Colors();
        LazyColorBlender blender = new LazyColorBlender(1, colors);

        blender.update(0, 0, 0);
        int before = blender.getColor(0, 3, 3, 3);

        // The same place again, but the colours of the world have changed in between
        colors.salt = 7;
        blender.update(0, 0, 0);
        int after = blender.getColor(0, 3, 3, 3);

        assertEquals(expected(0, 0, 3, 3, 3), before);
        assertEquals(expected(7, 0, 3, 3, 3), after);
        assertTrue(before != after);
    }
}
